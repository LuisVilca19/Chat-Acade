package com.example.aulavirtualr.data.remote.sigeun.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class LoginRequest(
    val usuario: String,
    val password: String,
    val modulo: String = "URA_MODAULA"
)

@Serializable
data class LoginResponse(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("token_type") val tokenType: String? = null,
    @SerialName("expires_in") val expiresIn: Long = 0,
    @SerialName("passSameToUser") val passSameToUser: Boolean? = null,
    val perfiles: List<PerfilDto> = emptyList()
)

@Serializable
data class PerfilDto(
    @SerialName("iPerfilModuloId") val iPerfilModuloId: Int? = null,
    @SerialName("iPerfilId") val iPerfilId: Int? = null,
    @SerialName("cPerfilCodigo") val cPerfilCodigo: String? = null,
    @SerialName("cPerfilNombre") val cPerfilNombre: String? = null,
    @SerialName("cModuloCodigo") val cModuloCodigo: String? = null,
    @SerialName("iCredPerfilId") val iCredPerfilId: Int? = null
)

@Serializable
data class TwoFactorResponse(
    val error: Boolean? = null,
    val msg: String? = null,
    val data: TwoFactorData? = null
)

@Serializable
data class TwoFactorData(
    @SerialName("2FA") val twoFactor: Boolean? = null,
    @SerialName("mod2FA") val mod2FA: Int? = null
)

@Serializable
data class ProfileDto(
    @SerialName("iCredId") val iCredId: Int? = null,
    @SerialName("cCredUsuario") val cCredUsuario: String? = null,
    @SerialName("iPersId") val iPersId: JsonElement? = null,
    @SerialName("grl_persona") val persona: PersonaDto? = null,
    val estudiante: List<EstudianteDto> = emptyList()
)

@Serializable
data class PersonaDto(
    @SerialName("cPersNombre") val names: String? = null,
    @SerialName("cPersPaterno") val paternal: String? = null,
    @SerialName("cPersMaterno") val maternal: String? = null,
    @SerialName("cPersDocumento") val document: String? = null
)

@Serializable
data class EstudianteDto(
    @SerialName("iEstudId") val iEstudId: Int? = null,
    @SerialName("cEstudCodUniv") val cEstudCodUniv: String? = null,
    @SerialName("iPersId") val iPersId: JsonElement? = null,
    @SerialName("iCarreraId") val iCarreraId: Int? = null,
    @SerialName("iCurricId") val iCurricId: Int? = null,
    @SerialName("cEstudSemeUlti") val cEstudSemeUlti: String? = null
)

@Serializable
data class SemesterDto(
    @SerialName("iControlCicloAcad") val iControlCicloAcad: Int,
    @SerialName("iControlEstado") val iControlEstado: Int? = null,
    @SerialName("bPregrado") val bPregrado: Int? = null
)

@Serializable
data class CoursesResponse(
    @SerialName("cursos_docente") val cursosDocente: List<CourseDto>? = null,
    @SerialName("cursos_estudiante") val cursosEstudiante: List<CourseDto> = emptyList()
)

@Serializable
data class CourseDto(
    @SerialName("cCurricCursoCod") val code: String? = null,
    @SerialName("cCurricCursoDsc") val name: String? = null,
    @SerialName("iSeccionId") val sectionId: Int? = null,
    @SerialName("iMatricDetCredCurso") val credits: Int? = null,
    @SerialName("iMatricDetHrsTcurso") val hoursTheory: Int? = null,
    @SerialName("iMatricDetHrsPcurso") val hoursPractice: Int? = null,
    @SerialName("iMatricDetId") val enrollmentId: Int? = null,
    @SerialName("cMatricDetSeccion") val section: String? = null,
    @SerialName("iControlCicloAcad") val period: Int? = null,
    @SerialName("iCurricCursoId") val courseId: Int? = null,
    @SerialName("iTotalMatriculados") val participants: Int? = null,
    @SerialName("cDocente") val teacher: String? = null,
    @SerialName("iDocenteId") val teacherId: Int? = null,
    @SerialName("cColorTema") val color: String? = null,
    @SerialName("hashedId") val hashedId: String? = null
)

@Serializable
data class CourseDetailResponse(
    @SerialName("cCurso") val courses: List<CourseDetailDto> = emptyList(),
    @SerialName("cHorarios") val schedules: JsonElement? = null
)

@Serializable
data class CourseDetailDto(
    @SerialName("cCurricCursoCod") val code: String? = null,
    @SerialName("cCurricCursoDsc") val name: String? = null,
    @SerialName("iCurricDetHrsTcurso") val hoursTheory: Int? = null,
    @SerialName("iCurricDetHrsPCurso") val hoursPractice: Int? = null,
    @SerialName("nCurricDetCredCurso") val credits: Int? = null,
    @SerialName("cDocente") val teacher: String? = null,
    @SerialName("cSeccion") val section: String? = null,
    @SerialName("iTotMatriculados") val participants: String? = null,
    @SerialName("hasSilabo") val hasSyllabus: Int? = null,
    @SerialName("cCarreraDsc") val career: String? = null,
    @SerialName("iControlCicloAcad") val period: Int? = null,
    @SerialName("iCurricCursoId") val courseId: Int? = null,
    @SerialName("cColorTema") val color: String? = null
)

@Serializable
data class ThemesRequest(
    val code: String,
    val pers: Int
)

@Serializable
data class ThemesResponse(
    val temas: List<ThemeDto> = emptyList(),
    val unidades: JsonElement? = null,
    @SerialName("iCurricCursosDetsGrupoId") val groupId: Int? = null,
    @SerialName("currentWeek") val currentWeek: CurrentWeekDto? = null
)

@Serializable
data class ThemeDto(
    @SerialName("iSecuActId") val id: Int = 0,
    @SerialName("iSemSilActId") val weekNumber: String? = null,
    @SerialName("iUniSilActId") val unitId: Int? = null,
    @SerialName("iSiglaUniSilAct") val unitNumber: Int? = null,
    @SerialName("cUnidad") val unit: String? = null,
    @SerialName("cDesUniSilAct") val unitTitle: String? = null,
    @SerialName("cTema") val topic: String? = null,
    @SerialName("cResultado") val outcome: String? = null,
    @SerialName("cMateriales") val materials: String? = null
)

@Serializable
data class CurrentWeekDto(
    @SerialName("iSemana") val week: Int? = null,
    @SerialName("cUnidad") val unit: String? = null,
    @SerialName("fecha_ini") val start: String? = null,
    @SerialName("fecha_fin") val end: String? = null
)

@Serializable
data class ActivitiesRequest(
    @SerialName("iSecuActId") val weekId: Int,
    val code: String,
    val pers: Int
)

@Serializable
data class ActivitiesResponse(
    val actividades: List<ActivityDto> = emptyList(),
    @SerialName("iCurricCursosDetsGrupoId") val groupId: Int? = null
)

@Serializable
data class ActivityDto(
    @SerialName("cEstadoActividad") val globalStatus: String? = null,
    @SerialName("iPersId") val personId: Int? = null,
    @SerialName("cEstadoActividadEstud") val studentStatus: String? = null,
    @SerialName("iActividadesId") val id: Int = 0,
    @SerialName("cActividadesTitulo") val title: String? = null,
    @SerialName("cActividadesDsc") val descriptionHtml: String? = null,
    @SerialName("dActividadesEntrega") val dueDate: String? = null,
    @SerialName("dActividadesFin") val endDate: String? = null,
    @SerialName("dActividadesPublicacion") val publishedAt: String? = null,
    @SerialName("iTiposActividadesId") val typeId: Int? = null,
    @SerialName("iTipEvaId") val evaluationTypeId: Int? = null,
    @SerialName("iCurricCursoId") val courseId: Int? = null,
    @SerialName("iSecuActId") val weekId: Int? = null,
    @SerialName("iControlCicloAcad") val period: Int? = null,
    @SerialName("cTiposActividadesDsc") val typeName: String? = null
)

@Serializable
data class ActivityDetailDto(
    @SerialName("iActividadesId") val id: Int = 0,
    @SerialName("cActividadesTitulo") val title: String? = null,
    @SerialName("cActividadesDsc") val descriptionHtml: String? = null,
    @SerialName("dActividadesEntrega") val dueDate: String? = null,
    @SerialName("dActividadesFin") val endDate: String? = null,
    @SerialName("dActividadesPublicacion") val publishedAt: String? = null,
    @SerialName("iTiposActividadesId") val typeId: Int? = null,
    @SerialName("iTipEvaId") val evaluationTypeId: Int? = null,
    @SerialName("iCurricCursoId") val courseId: Int? = null,
    @SerialName("iSecuActId") val weekId: Int? = null,
    @SerialName("iControlCicloAcad") val period: Int? = null,
    @SerialName("iCurricCursosDetsGrupoId") val groupId: Int? = null,
    @SerialName("cTipoActividad") val typeName: String? = null,
    val files: List<ResourceDto> = emptyList(),
    val videos: JsonElement? = null,
    val links: JsonElement? = null,
    @SerialName("hashedId") val hashedId: String? = null
)

@Serializable
data class ResourceDto(
    @SerialName("iActividadesRecId") val activityResourceId: Int? = null,
    @SerialName("iActividadesId") val activityId: Int? = null,
    @SerialName("iArchivoId") val fileId: Int? = null,
    @SerialName("cNombre") val name: String? = null,
    @SerialName("cTipo") val type: String? = null,
    @SerialName("cPeso") val sizeKb: String? = null,
    val address: String? = null
)

@Serializable
data class ResourcesResponse(
    val files: List<ResourceDto> = emptyList(),
    val videos: JsonElement? = null,
    val links: JsonElement? = null
)

@Serializable
data class ActivityTypeDto(
    @SerialName("iTiposActividadesId") val id: Int = 0,
    @SerialName("cTiposActividadesDsc") val name: String? = null
)

@Serializable
data class AttendanceDayDto(
    val dia: String? = null,
    val estado: Int? = null
)

@Serializable
data class GradesResponse(
    @SerialName("box1") val box1: List<JsonObject> = emptyList(),
    @SerialName("box2") val box2: List<JsonObject> = emptyList()
)

@Serializable
data class CalendarRequest(
    val iAnio: Int,
    val iMes: Int,
    val iPersId: Int,
    val iControlCicloAcad: Int
)

@Serializable
data class RepositoryFilesRequest(
    val id: Int,
    val url: String? = null
)

@Serializable
data class RepositoryFileDto(
    @SerialName("iArchivoId") val fileId: Int = 0,
    @SerialName("cNombre") val name: String? = null,
    @SerialName("cTipo") val type: String? = null,
    @SerialName("cPeso") val sizeKb: String? = null,
    @SerialName("address") val address: String? = null,
    @SerialName("dFechaSubida") val uploadedAt: String? = null,
    @SerialName("cUbicacion") val location: String? = null,
    @SerialName("iCategoria") val category: Int? = null,
    @SerialName("iPersId") val personId: Int? = null,
    @SerialName("bEstadoActivo") val active: Int? = null,
    @SerialName("iProgramasAcadId") val programId: Int? = null,
    val select: Boolean = true
)

@Serializable
data class UploadFileResponse(
    val file: String? = null
)

@Serializable
data class TaskAttachmentsResponse(
    val validated: Boolean = false,
    val mensaje: String? = null,
    val data: List<TaskAttachmentDto> = emptyList(),
    @SerialName("tipoTarea") val taskTypes: JsonElement? = null
)

@Serializable
data class TaskAttachmentDto(
    @SerialName("iActividadesId") val activityId: Int = 0,
    @SerialName("iActivRptaId") val responseId: Int? = null,
    @SerialName("iActivRptaEstadoCierre") val closureState: Int? = null,
    @SerialName("dtActivRptaEval") val evaluatedAt: String? = null,
    @SerialName("nActivRptaNotaEval") val grade: String? = null,
    @SerialName("cObservacion") val comment: String? = null,
    @SerialName("cActRespArchArchivo") val fileId: String? = null,
    @SerialName("iActRespArchId") val attachmentId: Int = 0,
    @SerialName("cNombre") val name: String? = null,
    val address: String? = null,
    val files: Int? = null,
    @SerialName("cNombres") val studentName: String? = null
)

@Serializable
data class RespondActivityRequest(
    val actividadId: Int,
    val estudId: Int,
    val persId: Int,
    val archivo: List<RepositoryFileDto>,
    val iGrupoId: Int = 0
)

@Serializable
data class UpdateTaskClosureRequest(
    val actividadId: Int,
    val estudId: Int,
    val persId: Int,
    val estadoCierre: Int,
    val grupo: Int = 0
)

@Serializable
data class ApiActionResult(
    val validated: Boolean = false,
    val mensaje: String? = null,
    val data: JsonElement? = null
)

@Serializable
data class CalendarActivityDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("cActividadesTitulo") val title: String? = null,
    @SerialName("cCurso") val courseName: String? = null,
    @SerialName("cTiposActividadesDsc") val typeName: String? = null,
    @SerialName("iTiposActividadesId") val typeId: Int? = null,
    @SerialName("dActividadesEntrega") val dueDate: String? = null,
    @SerialName("dActividadesPublicacion") val publishedAt: String? = null,
    @SerialName("cActividadesDsc") val descriptionHtml: String? = null,
    @SerialName("cEstadoActividadEstud") val studentStatus: String? = null,
    @SerialName("iCurricCursoId") val curricCursoId: Int? = null,
    @SerialName("hashedId") val hashedId: String? = null,
    @SerialName("iControlCicloAcad") val period: Int? = null
)
