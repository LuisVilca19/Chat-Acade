package com.example.aulavirtualr.data

import com.example.aulavirtualr.data.local.db.AcademicDao
import com.example.aulavirtualr.data.local.db.AcademicEntry
import com.example.aulavirtualr.data.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class AcademicCacheTest {
    private val rows = ConcurrentHashMap<Pair<String, String>, AcademicEntry>()
    private val dao = object : AcademicDao {
        override fun observe(owner: String, slot: String) = flowOf(rows[owner to slot])
        override suspend fun read(owner: String, slot: String) = rows[owner to slot]
        override suspend fun put(entry: AcademicEntry) { rows[entry.owner to entry.slot] = entry }
        override suspend fun expire(owner: String) {
            rows.replaceAll { _, row ->
                if (row.owner == owner && !row.slot.startsWith("id/")) row.copy(expires = 0) else row
            }
        }
    }
    private val cache = AcademicCache(dao, "a/1") { true }

    @Test fun offlineRestartAndScope() = runBlocking {
        val task = Activity(1, 3, "c", "Prueba", ActivityType.TAREA, ActivityStatus.PENDIENTE,
            LocalDateTime.of(2026, 12, 17, 13, 0), null)
        val detail = ActivityDetail(task, "Texto", listOf(Resource(1, 1, "Doc", "pdf", 1.0, "ruta")))
        cache.load("detail", 0) { detail }
        val offline = AcademicCache(dao, "a/1") { false }
        assertEquals(detail, offline.load<ActivityDetail>("detail", 0) { error("No debe ir a red") })
        for (scope in listOf("a/2", "b/1")) {
            assertNull(AcademicCache(dao, scope) { true }.local<ActivityDetail>("detail"))
        }
    }

    @Test fun concurrentRefreshAndReuse() = runBlocking {
        val calls = AtomicInteger()
        val results = List(10) {
            async { cache.load("courses", COURSE_TTL) { delay(60); calls.incrementAndGet() } }
        }.awaitAll()
        assertEquals(List(10) { 1 }, results)
        assertEquals(1, cache.load("courses", COURSE_TTL) { calls.incrementAndGet() })
    }

    @Test fun failurePreservesOldValueAndManualRefreshKeepsIds() = runBlocking {
        cache.load("id/c", Long.MAX_VALUE) { 42 }
        cache.load("agenda", FEED_TTL) { 3 }
        cache.invalidate()
        assertEquals(42, cache.load("id/c", Long.MAX_VALUE) { 0 })
        assertEquals(3, cache.load<Int>("agenda", FEED_TTL) { throw IOException() })
        assertTrue("agenda" in cache.failures.value)
        assertEquals(4, cache.load("agenda", FEED_TTL) { 4 })
        assertTrue(cache.failures.value.isEmpty())
    }

    @Test fun oldRequestCannotOverwriteRefresh() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val slow = async { cache.load("agenda", FEED_TTL) { started.complete(Unit); release.await(); 1 } }
        started.await()
        cache.invalidate()
        cache.load("agenda", FEED_TTL) { 2 }
        release.complete(Unit)
        slow.join()
        assertTrue(slow.isCancelled)
        assertEquals(2, cache.local<Int>("agenda"))
    }

    @Test fun priorityBetweenWaitingRequests() = runBlocking {
        val gate = RequestGate(100)
        gate.awaitSlot()
        val order = mutableListOf<Int>()
        listOf(RequestLevel.background, RequestLevel.visible, RequestLevel.user).map { level ->
            launch(level, start = CoroutineStart.UNDISPATCHED) { gate.awaitSlot(); order.add(level.rank) }
        }.joinAll()
        assertEquals(listOf(0, 1, 2), order)
    }
}
