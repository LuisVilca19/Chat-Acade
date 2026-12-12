package com.example.aulavirtualr.data.remote.sigeun

import android.net.Uri
import com.example.aulavirtualr.data.local.TokenStore
import com.example.aulavirtualr.data.remote.sigeun.dto.ActivitiesRequest
import com.example.aulavirtualr.data.remote.sigeun.dto.ActivitiesResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.ActivityDetailDto
import com.example.aulavirtualr.data.remote.sigeun.dto.ActivityTypeDto
import com.example.aulavirtualr.data.remote.sigeun.dto.ApiActionResult
import com.example.aulavirtualr.data.remote.sigeun.dto.AttendanceDayDto
import com.example.aulavirtualr.data.remote.sigeun.dto.CalendarActivityDto
import com.example.aulavirtualr.data.remote.sigeun.dto.CalendarRequest
import com.example.aulavirtualr.data.remote.sigeun.dto.CourseDetailResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.CoursesResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.GradesResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.LoginRequest
import com.example.aulavirtualr.data.remote.sigeun.dto.LoginResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.ProfileDto
import com.example.aulavirtualr.data.remote.sigeun.dto.RepositoryFileDto
import com.example.aulavirtualr.data.remote.sigeun.dto.RespondActivityRequest
import com.example.aulavirtualr.data.remote.sigeun.dto.RepositoryFilesRequest
import com.example.aulavirtualr.data.remote.sigeun.dto.ResourcesResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.SemesterDto
import com.example.aulavirtualr.data.remote.sigeun.dto.TaskAttachmentsResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.ThemesRequest
import com.example.aulavirtualr.data.remote.sigeun.dto.ThemesResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.TwoFactorResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.UpdateTaskClosureRequest
import com.example.aulavirtualr.data.remote.sigeun.dto.UploadFileResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

class SigeunApiException(
    val statusCode: Int,
    message: String
) : Exception(message)

class SessionExpiredException : Exception("La sesión de SIGEUN expiró")

class TwoFactorRequiredException : Exception("La cuenta requiere verificación en dos pasos")

class SigeunApi(private val tokenStore: TokenStore) {

    private val cookieJar = InMemoryCookieJar()

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    private val throttleMutex = Mutex()
    private var lastRequestAt = 0L

    private suspend fun throttle() {
        throttleMutex.withLock {
            val now = System.currentTimeMillis()
            val wait = 350L - (now - lastRequestAt)
            if (wait > 0) delay(wait)
            lastRequestAt = System.currentTimeMillis()
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }

    suspend fun checkTwoFactor(usuario: String, password: String): TwoFactorResponse =
        post(
            path = "auth/loginTwoFactorAuthentication",
            body = LoginRequest(usuario = usuario, password = password),
            authenticated = false,
            treatServerErrorAsSession = false
        )

    suspend fun login(
        usuario: String,
        password: String,
        modulo: String = "URA_MODAULA"
    ): LoginResponse =
        post(
            path = "auth/login",
            body = LoginRequest(usuario = usuario, password = password, modulo = modulo),
            authenticated = false,
            treatServerErrorAsSession = false
        )

    suspend fun getProfile(): ProfileDto = get("obtenerInfoCredencial")

    suspend fun getSemesters(): List<SemesterDto> = get("getSemestres")

    suspend fun getCourses(dni: String, period: Int): CoursesResponse =
        get("aulaVirtual/obtenerCursos/${Uri.encode(dni)}/$period")

    suspend fun getCourseDetail(hashedId: String): CourseDetailResponse =
        get("aulaVirtual/obtenerDatosCurso/${Uri.encode(hashedId)}")

    suspend fun getThemes(code: String, pers: Int): ThemesResponse =
        post("aulaVirtual/obtenerTemasCursoEst", ThemesRequest(code = code, pers = pers))

    suspend fun getActivities(weekId: Int, code: String, pers: Int): ActivitiesResponse =
        post(
            "aulaVirtual/obtenerActividadesTemaCursoEst",
            ActivitiesRequest(weekId = weekId, code = code, pers = pers)
        )

    suspend fun getAttendance(
        studentCode: String,
        courseCode: String,
        period: Int
    ): List<AttendanceDayDto> =
        get(
            path = "ura/estudiante/getAsistenciaEstudianteCurso/" +
                "${Uri.encode(studentCode)}/${Uri.encode(courseCode)}/$period",
            tokenOverride = tokenStore.studentToken() ?: tokenStore.token(),
            extraHeaders = mapOf(
                "Accept" to "application/json, text/plain, */*",
                "Content-Type" to "application/json",
                "Referer" to "https://sigeun.unam.edu.pe/modulos/modestudiante/",
                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                    "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/157.0.0.0 Safari/537.36"
            )
        )

    suspend fun getParticipants(courseId: String): kotlinx.serialization.json.JsonElement =
        get("aulaVirtual/obtenerEstudiantes/${Uri.encode(courseId)}")

    suspend fun getGrades(courseId: String, persId: Int): GradesResponse =
        get("aulaVirtual/actividades/matrisNotas/${Uri.encode(courseId)}/$persId")

    suspend fun getSubmission(activityId: Int, persId: Int): kotlinx.serialization.json.JsonElement =
        get("aulaVirtual/tareas/getTareasActividad/$activityId/$persId")

    suspend fun getTaskAttachments(
        activityId: Int,
        persId: Int
    ): TaskAttachmentsResponse =
        get("aulaVirtual/tareas/getTareasActividad/$activityId/$persId")

    suspend fun respondActivity(
        activityId: Int,
        estudId: Int,
        persId: Int,
        files: List<RepositoryFileDto>,
        groupId: Int
    ): ApiActionResult =
        post(
            path = "aulaVirtual/tareas/responderActividad",
            body = RespondActivityRequest(
                actividadId = activityId,
                estudId = estudId,
                persId = persId,
                archivo = files,
                iGrupoId = groupId
            )
        )

    suspend fun updateTaskClosure(
        activityId: Int,
        estudId: Int,
        persId: Int,
        close: Boolean,
        groupId: Int
    ): ApiActionResult =
        post(
            path = "aulaVirtual/tareas/actualizarEstadoActividadRespuesta",
            body = UpdateTaskClosureRequest(
                actividadId = activityId,
                estudId = estudId,
                persId = persId,
                estadoCierre = if (close) 1 else 0,
                grupo = groupId
            )
        )

    suspend fun deleteTaskFile(attachmentId: Int): ApiActionResult {
        val request = Request.Builder()
            .url(BASE_URL + "aulaVirtual/tareas/deleteFile/$attachmentId")
            .delete()
            .withHeaders(authenticated = true)
            .build()
        val text = executeRaw(request)
        return try {
            json.decodeFromString(text)
        } catch (error: Exception) {
            throw SigeunApiException(
                200,
                "Respuesta inválida al quitar el archivo: ${error.message}"
            )
        }
    }

    suspend fun downloadStorageFile(address: String, destination: File): File =
        withContext(Dispatchers.IO) {
            val url = "https://sigeun.unam.edu.pe/storage/" +
                address.trimStart('/')

            fun request(withAuth: Boolean): Request =
                Request.Builder()
                    .url(url)
                    .get()
                    .apply {
                        if (withAuth) {
                            tokenStore.token()?.let { header("Authorization", "Bearer $it") }
                        }
                    }
                    .build()

            var response = client.newCall(request(true)).execute()
            if (response.code in listOf(401, 403)) {
                response.close()
                response = client.newCall(request(false)).execute()
            }

            response.use { result ->
                if (!result.isSuccessful) {
                    throw SigeunApiException(
                        result.code,
                        "No se pudo descargar el archivo."
                    )
                }
                destination.parentFile?.mkdirs()
                result.body.byteStream().use { input ->
                    destination.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            destination
        }

    suspend fun getActivityDetail(activityId: Int): ActivityDetailDto =
        get("aulaVirtual/actividades/obtenerDetallesActividad/$activityId")

    suspend fun getResources(activityId: Int): ResourcesResponse =
        get("aulaVirtual/actividades/obtenerRecursosActividad/$activityId")

    suspend fun getRepositoryFiles(persId: Int): List<RepositoryFileDto> =
        post(
            path = "aulaVirtual/files/obtenerArchivos",
            body = RepositoryFilesRequest(id = persId, url = null)
        )

    suspend fun uploadRepositoryFile(
        persId: Int,
        file: File,
        mediaType: String
    ): UploadFileResponse {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "archivos",
                file.name,
                file.asRequestBody(mediaType.toMediaType())
            )
            .addFormDataPart("IdPerson", persId.toString())
            .addFormDataPart("url", "")
            .build()

        val request = Request.Builder()
            .url(BASE_URL + "aulaVirtual/files/subirArchivos")
            .post(multipart)
            .withHeaders(
                authenticated = true,
                extraHeaders = mapOf(
                    "Accept" to "application/json, text/plain, */*",
                    "Referer" to "https://sigeun.unam.edu.pe/modulos/modaulavirtual/",
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/157.0.0.0 Safari/537.36"
                )
            )
            .build()

        val text = executeRaw(request)
        return try {
            json.decodeFromString(text)
        } catch (error: Exception) {
            throw SigeunApiException(
                200,
                "Respuesta de subida inválida: ${error.message}"
            )
        }
    }

    suspend fun getActivityTypes(): List<ActivityTypeDto> =
        get("aulaVirtual/actividades/obtenerTiposActividad")

    suspend fun getCalendarActivities(
        year: Int,
        month: Int,
        persId: Int,
        period: Int
    ): List<CalendarActivityDto> {
        val text = postRaw(
            path = "aulaVirtual/calendario/actividades",
            body = CalendarRequest(
                iAnio = year,
                iMes = month,
                iPersId = persId,
                iControlCicloAcad = period
            )
        )
        return try {
            json.decodeFromString(text)
        } catch (error: Exception) {
            throw SigeunApiException(200, "Calendario inválido: ${error.message}")
        }
    }

    private fun Request.Builder.withHeaders(
        authenticated: Boolean,
        tokenOverride: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): Request.Builder {
        header("Accept", "application/json")
        header("User-Agent", "AulaVirtualApp/0.1 (Android)")
        if (authenticated) {
            (tokenOverride ?: tokenStore.token())?.let {
                header("Authorization", "Bearer $it")
            }
            cookieJar.xsrfToken()?.let { token ->
                header("x-xsrf-token", token)
            }
        }
        extraHeaders.forEach { (name, value) -> header(name, value) }
        return this
    }

    private suspend inline fun <reified T> get(
        path: String,
        authenticated: Boolean = true,
        treatServerErrorAsSession: Boolean = true,
        tokenOverride: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): T {
        val request = Request.Builder()
            .url(BASE_URL + path)
            .get()
            .withHeaders(authenticated, tokenOverride, extraHeaders)
            .build()
        return execute(request, treatServerErrorAsSession)
    }

    private suspend inline fun <reified B> postRaw(
        path: String,
        body: B,
        authenticated: Boolean = true
    ): String {
        val payload = json.encodeToString(body)
        val request = Request.Builder()
            .url(BASE_URL + path)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .withHeaders(authenticated)
            .build()
        return executeRaw(request)
    }

    private suspend fun executeRaw(request: Request): String = withContext(Dispatchers.IO) {
        var attempt = 0
        while (true) {
            throttle()
            val response = client.newCall(request).execute()
            try {
                val text = response.body.string()
                if (response.code == 429 && attempt < 2) {
                    attempt++
                    delay(800L * attempt)
                    continue
                }
                if (!response.isSuccessful) {
                    android.util.Log.w(
                        "SigeunApi",
                        "HTTP ${response.code} ${request.method} ${request.url}"
                    )
                    if (response.code in listOf(401, 403)) {
                        throw SessionExpiredException()
                    }
                    throw SigeunApiException(
                        statusCode = response.code,
                        message = text.take(300).ifBlank { "Error ${response.code}" }
                    )
                }
                return@withContext text
            } finally {
                response.close()
            }
        }
        @Suppress("UNREACHABLE_CODE")
        error("unreachable")
    }

    private suspend inline fun <reified B, reified T> post(
        path: String,
        body: B,
        authenticated: Boolean = true,
        treatServerErrorAsSession: Boolean = true
    ): T {
        val payload = json.encodeToString(body)
        val request = Request.Builder()
            .url(BASE_URL + path)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .withHeaders(authenticated)
            .build()
        return execute(request, treatServerErrorAsSession)
    }

    private suspend inline fun <reified T> execute(
        request: Request,
        treatServerErrorAsSession: Boolean
    ): T = withContext(Dispatchers.IO) {
        var attempt = 0
        while (true) {
            throttle()
            val response = client.newCall(request).execute()
            try {
                val text = response.body.string()
                if (response.code == 429 && attempt < 2) {
                    attempt++
                    delay(800L * attempt)
                    continue
                }
                if (!response.isSuccessful) {
                    android.util.Log.w(
                        "SigeunApi",
                        "HTTP ${response.code} ${request.method} ${request.url}"
                    )
                    if (treatServerErrorAsSession && response.code in listOf(401, 403)) {
                        throw SessionExpiredException()
                    }
                    throw SigeunApiException(
                        statusCode = response.code,
                        message = text.take(300).ifBlank { "Error ${response.code}" }
                    )
                }
                return@withContext try {
                    json.decodeFromString<T>(text)
                } catch (error: Exception) {
                    throw SigeunApiException(
                        statusCode = response.code,
                        message = "Respuesta inválida: ${error.message}"
                    )
                }
            } finally {
                response.close()
            }
        }
        @Suppress("UNREACHABLE_CODE")
        error("unreachable")
    }

    private companion object {
        const val BASE_URL = "https://sigeun.unam.edu.pe/api/"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

private class InMemoryCookieJar : CookieJar {
    private val cookies = mutableMapOf<String, Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { cookie ->
            if (cookie.expiresAt < System.currentTimeMillis()) {
                this.cookies.remove(cookie.name)
            } else {
                this.cookies[cookie.name] = cookie
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        cookies.values.filter { it.matches(url) }

    fun xsrfToken(): String? {
        val raw = cookies["XSRF-TOKEN"]?.value ?: return null
        return runCatching {
            java.net.URLDecoder.decode(raw, Charsets.UTF_8.name())
        }.getOrDefault(raw)
    }
}
