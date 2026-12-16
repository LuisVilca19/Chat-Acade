package com.example.aulavirtualr.data

import com.example.aulavirtualr.data.local.db.AcademicDao
import com.example.aulavirtualr.data.local.db.AcademicEntry
import com.example.aulavirtualr.data.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.time.YearMonth
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

const val COURSE_TTL = 6 * 60 * 60_000L
const val FEED_TTL = 15 * 60_000L
const val DETAIL_TTL = 30 * 60_000L

@Serializable
data class Agenda(val events: List<CalendarEvent>, val week: Week?)

@Serializable
data class CourseWeeks(val items: List<Week>, val current: Int?)

class RequestLevel(val rank: Int) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<RequestLevel> {
        val user = RequestLevel(0)
        val visible = RequestLevel(1)
        val background = RequestLevel(2)
    }
}

// Select at dispatch time so a tap can precede already queued background reads.
class RequestGate(private val interval: Long = 350) {
    private class Ticket(val rank: Int)
    private val queue = mutableListOf<Ticket>()
    private var next = 0L

    suspend fun awaitSlot() {
        val ticket = Ticket(currentCoroutineContext()[RequestLevel]?.rank ?: 0)
        synchronized(queue) { queue.add(ticket) }
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                val wait = synchronized(queue) {
                    val now = System.nanoTime() / 1_000_000
                    if (now >= next && queue.minByOrNull { it.rank } === ticket) {
                        next = now + interval
                        return
                    }
                    (next - now).coerceAtLeast(8)
                }
                delay(wait)
            }
        } finally {
            synchronized(queue) { queue.remove(ticket) }
        }
    }
}

class SharedReads {
    private class Work(val result: Deferred<*>, var users: Int = 0)
    private val pending = mutableMapOf<String, Work>()

    @Suppress("UNCHECKED_CAST")
    suspend fun <T> run(key: String, fetch: suspend () -> T): T {
        val context = currentCoroutineContext().minusKey(Job) + Dispatchers.IO
        val work = synchronized(pending) {
            pending.getOrPut(key) {
                Work(CoroutineScope(context).async(start = CoroutineStart.LAZY) { fetch() })
            }.also { it.users++ }
        }
        return try {
            work.result.await() as T
        } finally {
            synchronized(pending) {
                if (--work.users == 0) {
                    pending.remove(key)
                    work.result.cancel()
                }
            }
        }
    }
}

class AcademicCache(
    val dao: AcademicDao,
    val owner: String,
    val online: () -> Boolean
) {
    val reads = SharedReads()
    val codec = Json { ignoreUnknownKeys = true }
    val agendaKey get() = "agenda/" + YearMonth.now()
    val failures = MutableStateFlow<Set<String>>(emptySet())
    val writeLock = Mutex()
    @Volatile var generation = 0L
    @Volatile var active = true
    fun checkSession() { if (!active) throw CancellationException("Sesión anterior") }

    suspend fun invalidate() = writeLock.withLock {
        generation++
        dao.expire(owner)
    }

    inline fun <reified T> decode(row: AcademicEntry?): T? = row?.let {
        runCatching { codec.decodeFromString<T>(it.payload) }.getOrNull()
    }

    suspend inline fun <reified T> local(slot: String): T? = decode(dao.read(owner, slot))

    suspend inline fun <reified T> save(slot: String, value: T, ttl: Long, epoch: Long) {
        val payload = codec.encodeToString(value)
        writeLock.withLock {
            currentCoroutineContext().ensureActive()
            checkSession()
            if (epoch != generation) throw CancellationException("Lectura sustituida")
            val now = System.currentTimeMillis()
            dao.put(AcademicEntry(owner, slot, payload, now, if (ttl == Long.MAX_VALUE) ttl else now + ttl))
            failures.update { it - slot }
        }
    }

    suspend inline fun <reified T : Any> load(slot: String, ttl: Long, crossinline fetch: suspend () -> T): T {
        checkSession()
        val epoch = generation
        return reads.run("$epoch/$slot") {
            val row = dao.read(owner, slot)
            val old = decode<T>(row)
            if (old != null && row != null && row.expires > System.currentTimeMillis()) return@run old
            try {
                if (!online()) throw IOException("Sin conexión")
                checkSession()
                fetch().also { save(slot, it, ttl, epoch) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                checkSession()
                failures.update { it + slot }
                old ?: throw failure
            }
        }
    }
}
