package com.example.aulavirtualr.data.model

import java.time.LocalDateTime

/** Formatos de entrega que el servidor puede compilar. */
enum class WorkFormat(val label: String, val enabled: Boolean = true) {
    PDF("PDF"),
    DOCX("DOCX", enabled = false),
    PPTX("PPTX", enabled = false)
}

enum class DesignBase(val label: String) {
    FORMAL("Formal"),
    CASUAL("Casual")
}

enum class WorkLength(val label: String) {
    CORTA("Corta"),
    MEDIA("Media"),
    LARGA("Larga")
}

enum class WorkTone(val label: String) {
    FORMAL("Formal"),
    CASUAL("Casual")
}

/** Ficha editable que viaja al servidor para redactar y compilar el PDF. */
data class WorkSpec(
    val format: WorkFormat = WorkFormat.PDF,
    val requiresSources: Boolean = true,
    val designBase: DesignBase = DesignBase.FORMAL,
    val title: String = "Nuevo trabajo",
    val subtitle: String = "",
    val workType: String = "Informe técnico",
    val course: String = "",
    val courseName: String = "",
    val teacher: String = "",
    val students: String = "",
    val period: String = "",
    val place: String = "Ilo, Moquegua — Perú",
    val date: String = "",
    val sections: List<String> = DEFAULT_SECTIONS,
    val length: WorkLength = WorkLength.MEDIA,
    val tone: WorkTone = WorkTone.FORMAL,
    val fileName: String = "Informe",
    val sources: List<String> = emptyList()
) {
    companion object {
        val DEFAULT_SECTIONS = listOf(
            "Introducción",
            "Problema y usuario",
            "Objetivos y alcance",
            "Arquitectura",
            "Pruebas",
            "Conclusiones"
        )
    }
}

/** Etapa del flujo del asistente. Se persiste junto con el hilo. */
enum class WorkspaceStage(val label: String) {
    EMPTY("Sin empezar"),
    PLANNING("Planeando"),
    PLAN_READY("Plan listo"),
    DRAFTING("Redactando"),
    PDF_READY("Documento listo"),
    DONE("Planificación lista")
}

enum class MessageRole(val wire: String) {
    USER("user"),
    ASSISTANT("assistant"),
    SYSTEM("system")
}

enum class MessageKind {
    TEXT,
    QUESTION,
    ANSWER
}

data class ChatMessage(
    val id: Long,
    val role: MessageRole,
    val text: String,
    val kind: MessageKind,
    val createdAt: Long = 0L
)

enum class PlanStepKind {
    ANALYZE,
    SPEC,
    QUESTIONS,
    REDACT,
    COMPILE,
    REVIEW,
    ATTACH
}

data class PlanStep(
    val id: Long,
    val position: Int,
    val kind: PlanStepKind,
    val label: String,
    val done: Boolean
)

data class AiQuestion(
    val id: Long,
    val position: Int,
    val text: String,
    val answer: String?,
    val skipped: Boolean
) {
    val pending: Boolean get() = answer.isNullOrBlank() && !skipped
}

/** Tarea de SIGEUN a la que se ata el hilo (no se sube nada al adjuntar contexto). */
data class AssistantContext(
    val taskId: Int? = null,
    val courseId: String = "",
    val weekId: Int = 0,
    val title: String = "",
    val courseCode: String = "",
    val courseName: String = "",
    val teacher: String = "",
    val dueDateLabel: String = "",
    val dueDateIso: String? = null,
    val description: String = "",
    val sources: List<String> = emptyList()
) {
    val attached: Boolean get() = taskId != null
    val courseLabel: String
        get() = when {
            courseCode.isNotBlank() && courseName.isNotBlank() -> "$courseCode · $courseName"
            courseCode.isNotBlank() -> courseCode
            else -> courseName
        }
    val dueDate: LocalDateTime?
        get() = dueDateIso?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
}

data class ThreadSummary(
    val id: String,
    val title: String,
    val course: String,
    val date: String,
    val stage: WorkspaceStage,
    val pinned: Boolean,
    val updatedAt: Long
)

/** Todo lo que la pantalla necesita de un hilo, reconstruido desde SQLite. */
data class WorkspaceSnapshot(
    val id: String,
    val spec: WorkSpec,
    val task: AssistantContext,
    val messages: List<ChatMessage>,
    val plan: List<PlanStep>,
    val questions: List<AiQuestion>,
    val stage: WorkspaceStage,
    val pdfPath: String?,
    val updatedAt: Long
) {
    val activeQuestion: AiQuestion?
        get() = questions.firstOrNull { it.pending }

    val hasConversation: Boolean
        get() = messages.isNotEmpty() || stage != WorkspaceStage.EMPTY
}

/** Resultado de la IA que no vive en una tabla propia. */
data class OutlineDraft(
    val summary: String,
    val title: String,
    val subtitle: String,
    val workType: String,
    val designBase: DesignBase,
    val requiresSources: Boolean,
    val length: WorkLength,
    val tone: WorkTone,
    val sections: List<String>,
    val requirements: List<String>,
    val risks: List<String>,
    val questions: List<String>
)
