package com.example.aulavirtualr.data.remote.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.util.concurrent.TimeUnit

data class OutlineResult(
    val summary: String,
    val title: String,
    val subtitle: String,
    val workType: String,
    val designBase: String,
    val requiresSources: Boolean,
    val length: String,
    val tone: String,
    val sections: List<String>,
    val requirements: List<String>,
    val risks: List<String>,
    val questions: List<String>
)

data class DraftSection(
    val title: String,
    val content: String
)

data class DraftResult(
    val sections: List<DraftSection>
)

data class CompileResult(
    val id: String,
    val pdfUrl: String,
    val pdfBytes: Long
)

class AiApiException(
    val statusCode: Int,
    message: String
) : Exception(message)

class AiApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(200, TimeUnit.SECONDS)
        .writeTimeout(200, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var activeCall: Call? = null

    /** Cancela la petición en curso (por ejemplo, al pulsar Detener). */
    fun cancel() {
        activeCall?.cancel()
    }

    private fun execute(request: Request): Response {
        val call = client.newCall(request)
        activeCall = call
        return try {
            call.execute()
        } finally {
            if (activeCall === call) activeCall = null
        }
    }

    suspend fun health(baseUrl: String): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/health")
            .get()
            .build()
        execute(request).use { response -> response.isSuccessful }
    }

    suspend fun outline(
        baseUrl: String,
        token: String,
        body: JsonObject
    ): OutlineResult = withContext(Dispatchers.IO) {
        val payload = postJson(baseUrl, token, "/v1/outline", body)
        val obj = payload.jsonObject
        OutlineResult(
            summary = obj.string("summary").orEmpty(),
            title = obj.string("title").orEmpty(),
            subtitle = obj.string("subtitle").orEmpty(),
            workType = obj.string("workType").orEmpty(),
            designBase = obj.string("designBase") ?: "formal",
            requiresSources = obj.boolean("requiresSources") ?: true,
            length = obj.string("length") ?: "media",
            tone = obj.string("tone") ?: "formal",
            sections = obj.stringList("sections"),
            requirements = obj.stringList("requirements"),
            risks = obj.stringList("risks"),
            questions = obj.stringList("questions")
        )
    }

    suspend fun draft(
        baseUrl: String,
        token: String,
        body: JsonObject
    ): DraftResult = withContext(Dispatchers.IO) {
        val payload = postJson(baseUrl, token, "/v1/draft", body)
        val sections = payload.jsonObject["sections"]?.jsonArray.orEmpty()
        DraftResult(
            sections = sections.mapNotNull { element ->
                val item = element as? JsonObject ?: return@mapNotNull null
                val title = item.string("title").orEmpty()
                val content = item.string("content").orEmpty()
                if (title.isBlank() || content.isBlank()) null else DraftSection(title, content)
            }
        )
    }

    suspend fun compile(
        baseUrl: String,
        token: String,
        body: JsonObject
    ): CompileResult = withContext(Dispatchers.IO) {
        val payload = postJson(baseUrl, token, "/v1/compile", body)
        val obj = payload.jsonObject
        CompileResult(
            id = obj.string("id").orEmpty(),
            pdfUrl = obj.string("pdfUrl").orEmpty(),
            pdfBytes = obj.long("pdfBytes") ?: 0L
        )
    }

    suspend fun download(
        baseUrl: String,
        token: String,
        pdfUrl: String,
        destination: File
    ): File = withContext(Dispatchers.IO) {
        val url = if (pdfUrl.startsWith("http")) {
            pdfUrl
        } else {
            "${baseUrl.trimEnd('/')}/${pdfUrl.trimStart('/')}"
        }
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        execute(request).use { response ->
            if (!response.isSuccessful) {
                throw AiApiException(
                    response.code,
                    "No se pudo descargar el PDF (${response.code})."
                )
            }
            val body = response.body ?: throw AiApiException(502, "El PDF llegó vacío.")
            destination.parentFile?.mkdirs()
            body.byteStream().use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
        }
        destination
    }

    private fun postJson(
        baseUrl: String,
        token: String,
        path: String,
        body: JsonObject
    ): JsonElement {
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}$path")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(mediaType))
            .build()

        execute(request).use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    val obj = json.parseToJsonElement(text).jsonObject
                    obj.string("message") ?: obj.string("error") ?: text
                }.getOrDefault(text)
                throw AiApiException(response.code, message.ifBlank { "Error ${response.code}" })
            }
            return json.parseToJsonElement(text)
        }
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.boolean(key: String): Boolean? =
        this[key]?.jsonPrimitive?.booleanOrNull

    private fun JsonObject.long(key: String): Long? =
        this[key]?.jsonPrimitive?.longOrNull

    private fun JsonObject.stringList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
}
