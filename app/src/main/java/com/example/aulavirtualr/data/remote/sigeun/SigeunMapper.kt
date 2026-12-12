package com.example.aulavirtualr.data.remote.sigeun

import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityDetail
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.RepositoryFile
import com.example.aulavirtualr.data.model.Resource
import com.example.aulavirtualr.data.model.TaskAttachment
import com.example.aulavirtualr.data.model.TaskAttachments
import com.example.aulavirtualr.data.model.Week
import com.example.aulavirtualr.data.remote.sigeun.dto.ActivityDetailDto
import com.example.aulavirtualr.data.remote.sigeun.dto.ActivityDto
import com.example.aulavirtualr.data.remote.sigeun.dto.CourseDetailDto
import com.example.aulavirtualr.data.remote.sigeun.dto.CourseDto
import com.example.aulavirtualr.data.remote.sigeun.dto.CurrentWeekDto
import com.example.aulavirtualr.data.remote.sigeun.dto.ProfileDto
import com.example.aulavirtualr.data.remote.sigeun.dto.RepositoryFileDto
import com.example.aulavirtualr.data.remote.sigeun.dto.ResourceDto
import com.example.aulavirtualr.data.remote.sigeun.dto.TaskAttachmentsResponse
import com.example.aulavirtualr.data.remote.sigeun.dto.ThemeDto
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val DEFAULT_COLOR = 0xFF1E3A8AL

private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss[.SSS]")
private val uploadDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

fun String?.cleanText(): String =
    this
        ?.replace('\u00A0', ' ')
        ?.trim()
        ?.replace(Regex("\\s+"), " ")
        .orEmpty()

fun String?.cleanCode(): String = this?.trim().orEmpty()

fun parseSigeunColor(value: String?): Long {
    val raw = value?.trim()?.removePrefix("#") ?: return DEFAULT_COLOR
    return runCatching {
        val parsed = raw.toLong(16)
        if (raw.length <= 6) 0xFF000000L or parsed else parsed
    }.getOrDefault(DEFAULT_COLOR)
}

fun parseSigeunDateTime(value: String?): LocalDateTime? =
    value
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { LocalDateTime.parse(it, dateTimeFormatter) }.getOrNull() }

fun parseSigeunDate(value: String?): LocalDate? =
    value
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

fun JsonElement?.asIntOrNull(): Int? = when (this) {
    null, is JsonNull -> null
    is JsonPrimitive -> content.toIntOrNull()
    else -> null
}

fun ProfileDto.persIdInt(): Int? =
    iPersId.asIntOrNull() ?: estudiante.firstOrNull()?.iPersId.asIntOrNull()

fun CourseDto.toDomain(defaultPeriod: Int = 20262): Course = Course(
    id = hashedId.cleanCode(),
    code = code.cleanText(),
    name = name.cleanText(),
    teacher = teacher.cleanText(),
    section = section.cleanText(),
    period = (period ?: defaultPeriod).toString(),
    participants = participants ?: 0,
    credits = credits ?: 0,
    hoursTheory = hoursTheory ?: 0,
    hoursPractice = hoursPractice ?: 0,
    color = parseSigeunColor(color),
    curricCursoId = courseId,
    rawCode = code.orEmpty()
)

fun CourseDetailDto.toDomain(courseId: String, fallback: Course? = null): Course {
    val parsedParticipants = participants
        ?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }
        ?: 0

    return Course(
        id = courseId,
        code = code.cleanText().ifBlank { fallback?.code.orEmpty() },
        name = name.cleanText().ifBlank { fallback?.name.orEmpty() },
        teacher = teacher.cleanText().ifBlank { fallback?.teacher.orEmpty() },
        section = section.cleanText().ifBlank { fallback?.section.orEmpty() },
        period = (period ?: fallback?.period?.toIntOrNull() ?: 20262).toString(),
        participants = parsedParticipants.takeIf { it > 0 } ?: fallback?.participants ?: 0,
        credits = credits ?: fallback?.credits ?: 0,
        hoursTheory = hoursTheory ?: fallback?.hoursTheory ?: 0,
        hoursPractice = hoursPractice ?: fallback?.hoursPractice ?: 0,
        color = parseSigeunColor(color).takeIf { !color.isNullOrBlank() }
            ?: fallback?.color
            ?: DEFAULT_COLOR,
        curricCursoId = this.courseId ?: fallback?.curricCursoId,
        rawCode = this.code.orEmpty().ifBlank { fallback?.rawCode.orEmpty() }
    )
}

fun ThemeDto.toDomain(currentWeek: CurrentWeekDto?): Week {
    val weekNumber = weekNumber?.toIntOrNull() ?: 0
    val isCurrent = currentWeek?.week == weekNumber

    return Week(
        id = id,
        number = weekNumber,
        unit = unit.cleanText(),
        unitTitle = unitTitle.cleanText(),
        topic = topic.cleanText(),
        outcome = outcome.cleanText(),
        startDate = if (isCurrent) parseSigeunDate(currentWeek?.start) else null,
        endDate = if (isCurrent) parseSigeunDate(currentWeek?.end) else null
    )
}

fun ActivityDto.toDomain(courseId: String): Activity = Activity(
    id = id,
    weekId = weekId ?: 0,
    courseId = courseId,
    title = title.cleanText(),
    type = mapActivityType(typeId),
    status = mapActivityStatus(studentStatus),
    dueDate = parseSigeunDateTime(dueDate),
    publishedAt = parseSigeunDateTime(publishedAt),
    hasResources = mapActivityType(typeId) == ActivityType.TAREA ||
        mapActivityType(typeId) == ActivityType.MATERIAL
)

fun ActivityDetailDto.toDomain(
    courseId: String,
    status: ActivityStatus
): Activity {
    val type = mapActivityType(typeId)
    return Activity(
        id = id,
        weekId = weekId ?: 0,
        courseId = courseId,
        title = title.cleanText(),
        type = type,
        status = status,
        dueDate = parseSigeunDateTime(dueDate),
        publishedAt = parseSigeunDateTime(publishedAt),
        hasResources = files.isNotEmpty()
    )
}

fun ResourceDto.toDomain(activityId: Int): Resource = Resource(
    id = activityResourceId ?: fileId ?: 0,
    activityId = this.activityId ?: activityId,
    name = name.cleanText(),
    type = type.cleanText(),
    sizeKb = sizeKb?.replace(",", ".")?.toDoubleOrNull() ?: 0.0,
    address = address.cleanCode()
)

fun RepositoryFileDto.toDomain(): RepositoryFile = RepositoryFile(
    id = fileId,
    name = name.cleanText(),
    type = type.cleanText(),
    sizeKb = sizeKb?.replace(",", ".")?.toDoubleOrNull() ?: 0.0,
    address = address.cleanCode(),
    uploadedAt = parseSigeunDateTime(uploadedAt),
    personId = personId,
    active = (active ?: 1) == 1,
    programId = programId,
    location = location,
    category = category
)

fun RepositoryFile.toDto(): RepositoryFileDto = RepositoryFileDto(
    fileId = id,
    name = name,
    type = type,
    sizeKb = sizeKb.toString(),
    address = address,
    uploadedAt = uploadedAt?.format(uploadDateTimeFormatter),
    location = location,
    category = category,
    personId = personId,
    active = if (active) 1 else 0,
    programId = programId,
    select = true
)

fun TaskAttachmentsResponse.toDomain(): TaskAttachments {
    val attachments = data.mapNotNull { dto ->
        if (dto.attachmentId <= 0) return@mapNotNull null
        TaskAttachment(
            activityId = dto.activityId,
            responseId = dto.responseId,
            closureState = dto.closureState,
            attachmentId = dto.attachmentId,
            fileId = dto.fileId,
            name = dto.name.cleanText(),
            address = dto.address.cleanCode(),
            grade = dto.grade.cleanText().ifBlank { null },
            comment = dto.comment.cleanText().ifBlank { null },
            evaluatedAt = parseSigeunDateTime(dto.evaluatedAt),
            filesCount = dto.files
        )
    }
    return TaskAttachments(
        attachments = attachments,
        closureState = data.firstOrNull()?.closureState
    )
}

fun mapActivityType(typeId: Int?): ActivityType = when (typeId) {
    1 -> ActivityType.TAREA
    2 -> ActivityType.EXAMEN
    4 -> ActivityType.FORO
    5 -> ActivityType.MATERIAL
    else -> ActivityType.OTRO
}

fun mapActivityStatus(value: String?): ActivityStatus = when (value.cleanText().uppercase()) {
    "COMPLETO" -> ActivityStatus.COMPLETO
    "NO ENTREGADO" -> ActivityStatus.NO_ENTREGADO
    "VENCIDO" -> ActivityStatus.VENCIDO
    else -> ActivityStatus.PENDIENTE
}

fun mapActivityTypeName(value: String?): ActivityType = when (value.cleanText().uppercase()) {
    "TAREA" -> ActivityType.TAREA
    "EVALUACIÓN/CUESTIONARIO", "EVALUACION/CUESTIONARIO" -> ActivityType.EXAMEN
    "FORO" -> ActivityType.FORO
    "MATERIAL" -> ActivityType.MATERIAL
    else -> ActivityType.OTRO
}
