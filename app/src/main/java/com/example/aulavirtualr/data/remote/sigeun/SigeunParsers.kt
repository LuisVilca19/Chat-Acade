package com.example.aulavirtualr.data.remote.sigeun

import com.example.aulavirtualr.data.buildAttendanceSummary
import com.example.aulavirtualr.data.model.ActivityGrade
import com.example.aulavirtualr.data.model.AttendanceRecord
import com.example.aulavirtualr.data.model.AttendanceStatus
import com.example.aulavirtualr.data.model.AttendanceSummary
import com.example.aulavirtualr.data.model.Participant
import com.example.aulavirtualr.data.model.SubmissionFeedback
import com.example.aulavirtualr.data.model.SubmissionFile
import com.example.aulavirtualr.data.remote.sigeun.dto.AttendanceDayDto
import com.example.aulavirtualr.data.remote.sigeun.dto.GradesResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private fun JsonElement?.asCleanString(): String? =
    (this as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }

private fun JsonElement?.asInt(): Int? =
    (this as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

private fun JsonObject.string(vararg keys: String): String? =
    keys.firstNotNullOfOrNull { key -> this[key].asCleanString() }

private fun JsonObject.int(vararg keys: String): Int? =
    keys.firstNotNullOfOrNull { key -> this[key].asInt() }

fun parseParticipants(json: JsonElement): List<Participant> {
    val array = when (json) {
        is JsonArray -> json
        is JsonObject -> listOf("data", "estudiantes", "alumnos")
            .firstNotNullOfOrNull { key -> json[key] as? JsonArray }
        else -> null
    } ?: return emptyList()

    return array
        .mapIndexedNotNull { index, element ->
            val item = element as? JsonObject ?: return@mapIndexedNotNull null
            val names = item.string("cPersNombre", "cPersNombres", "cEstudNombres", "cEstudNombres_x")
            val paternal = item.string("cPersPaterno", "cEstudApellidos", "cEstudApellidos_x")
            val maternal = item.string("cPersMaterno")
            val code = item.string(
                "cMatricCodUniv",
                "cEstudCodUniv",
                "cCodUniv",
                "cCodigo"
            ).orEmpty()

            val fullName = listOfNotNull(names, paternal, maternal)
                .joinToString(" ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "Estudiante ${code.ifBlank { index + 1 }}" }

            Participant(
                id = item.int("iPersId", "iEstudId") ?: (index + 1),
                fullName = fullName,
                code = code,
                paternalSurname = paternal.orEmpty()
            )
        }
        .distinctBy { it.code.ifBlank { it.id.toString() } }
        .sortedWith(
            compareBy(
                { normalizeForSort(it.paternalSurname) },
                { normalizeForSort(it.fullName) }
            )
        )
}

private fun normalizeForSort(value: String): String =
    java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()

fun parseAttendance(
    courseId: String,
    items: List<AttendanceDayDto>
): AttendanceSummary {
    val records = items.mapNotNull { item ->
        val date = parseSigeunDate(item.dia) ?: return@mapNotNull null
        val status = when (item.estado) {
            0 -> AttendanceStatus.ABSENT
            1 -> AttendanceStatus.PRESENT
            2 -> AttendanceStatus.PENDING
            3 -> AttendanceStatus.HOLIDAY
            4 -> AttendanceStatus.FUTURE
            else -> AttendanceStatus.UNKNOWN
        }
        AttendanceRecord(date = date, status = status)
    }
        .distinctBy { it.date }
        .sortedBy { it.date }

    return buildAttendanceSummary(courseId, records)
}

fun parseGrades(response: GradesResponse): List<ActivityGrade> {
    val headerText = response.box2.firstOrNull()
        ?.get("header_X")
        .asCleanString()
        ?: return emptyList()

    val header = runCatching {
        Json.parseToJsonElement(headerText) as JsonArray
    }.getOrNull() ?: return emptyList()

    val gradeObject = response.box1.firstOrNull()

    return header.mapNotNull { element ->
        val item = element as? JsonObject ?: return@mapNotNull null
        val activityId = item.int("iActividadesId", "id") ?: return@mapNotNull null
        val title = item.string("cActividadesTitulo", "cTitulo", "cNombre")
            ?: "Actividad $activityId"
        val unit = item.int("iUnidad", "iUniSilActId") ?: 0
        val week = item.int("iNumSemana", "iSemSilActId") ?: 0
        val typeId = item.int("iTiposActividadesId")
        val gradeElement = gradeObject?.get(activityId.toString())
        val grade = when (gradeElement) {
            null, is JsonNull -> null
            is JsonPrimitive -> gradeElement.contentOrNull?.takeIf { it.isNotBlank() }
            else -> null
        }

        ActivityGrade(
            activityId = activityId,
            title = title.cleanText(),
            unit = unit,
            week = week,
            grade = grade,
            type = mapActivityType(typeId)
        )
    }.sortedWith(compareBy({ it.unit }, { it.week }, { it.activityId }))
}

fun parseSubmission(json: JsonElement): SubmissionFeedback {
    val data = (json as? JsonObject)?.get("data")
    val item = when (data) {
        is JsonArray -> data.firstOrNull() as? JsonObject
        is JsonObject -> data
        else -> null
    } ?: return SubmissionFeedback(
        grade = null,
        comment = null,
        submittedAt = null,
        files = emptyList()
    )

    val grade = item.string("nActivRptaNotaEval", "nNota", "nNotaTarea")
    val comment = item.string(
        "cObservacion",
        "cComentario",
        "cRetroalimentacion",
        "cFeedback"
    )
    val submittedAt = parseSigeunDateTime(
        item.string("dtActivRptaEval", "dFechaEntrega", "dtEntrega")
    )

    val filesElement = item["json_archivos_respuestas"]
    val filesArray = when (filesElement) {
        is JsonArray -> filesElement
        is JsonPrimitive -> filesElement.contentOrNull?.let { raw ->
            runCatching { Json.parseToJsonElement(raw) as? JsonArray }.getOrNull()
        }
        else -> null
    }

    val files = filesArray?.mapNotNull { element ->
        val file = element as? JsonObject ?: return@mapNotNull null
        SubmissionFile(
            name = file.string("cNombre", "cNombreArchivo", "cArchivoNombre", "nombre")
                ?: "Archivo",
            sizeKb = (file["cPeso"] as? JsonPrimitive)?.contentOrNull
                ?.replace(",", ".")
                ?.toDoubleOrNull() ?: 0.0,
            url = file.string("address", "cRuta", "cArchivoRuta", "url")
        )
    }.orEmpty()

    return SubmissionFeedback(
        grade = grade,
        comment = comment,
        submittedAt = submittedAt,
        files = files
    )
}
