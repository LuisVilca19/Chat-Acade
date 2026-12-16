package com.example.aulavirtualr.ui.screens.assistant

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.local.db.PlanStepEntity
import com.example.aulavirtualr.data.local.db.TrazoDatabase
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.AiQuestion
import com.example.aulavirtualr.data.model.AssistantContext
import com.example.aulavirtualr.data.model.ChatMessage
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.DesignBase
import com.example.aulavirtualr.data.model.MessageKind
import com.example.aulavirtualr.data.model.MessageRole
import com.example.aulavirtualr.data.model.PlanStep
import com.example.aulavirtualr.data.model.PlanStepKind
import com.example.aulavirtualr.data.model.ThreadSummary
import com.example.aulavirtualr.data.model.WorkFormat
import com.example.aulavirtualr.data.model.WorkLength
import com.example.aulavirtualr.data.model.WorkSpec
import com.example.aulavirtualr.data.model.WorkTone
import com.example.aulavirtualr.data.model.WorkspaceSnapshot
import com.example.aulavirtualr.data.model.WorkspaceStage
import com.example.aulavirtualr.data.remote.ai.AiApi
import com.example.aulavirtualr.data.remote.ai.DraftResult
import com.example.aulavirtualr.data.repository.AssistantRepository
import com.example.aulavirtualr.ui.util.formatDueDate
import com.example.aulavirtualr.ui.util.htmlToPlainText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.time.format.DateTimeFormatter

data class AssistantUiState(
    val workspaceId: String? = null,
    val spec: WorkSpec = WorkSpec(),
    val task: AssistantContext = AssistantContext(),
    val messages: List<ChatMessage> = emptyList(),
    val plan: List<PlanStep> = emptyList(),
    val questions: List<AiQuestion> = emptyList(),
    val stage: WorkspaceStage = WorkspaceStage.EMPTY,
    val pdfPath: String? = null,
    val threads: List<ThreadSummary> = emptyList(),
    val working: Boolean = false,
    val stoppable: Boolean = false,
    val workLabel: String = "",
    val serverReady: Boolean = false,
    val contextLoading: Boolean = false
) {
    val activeQuestion: AiQuestion?
        get() = questions.firstOrNull { it.pending }

    val answeredQuestions: List<AiQuestion>
        get() = questions.filter { !it.answer.isNullOrBlank() }

    val hasConversation: Boolean
        get() = messages.isNotEmpty() || stage != WorkspaceStage.EMPTY

    val planDone: Int get() = plan.count { it.done }
    val planTotal: Int get() = plan.size
}

private data class TransientState(
    val working: Boolean = false,
    val stoppable: Boolean = false,
    val label: String = "",
    val serverReady: Boolean = false,
    val contextLoading: Boolean = false
)

/**
 * Orquesta el flujo del asistente y lo persiste en SQLite (Room).
 *
 * El servidor es stateless: aquí se guardan los mensajes, la ficha, las
 * preguntas, el plan y la ruta del PDF para retomar el hilo al cerrar la app.
 */
class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AssistantRepository(
        TrazoDatabase.get(application).assistantDao()
    )
    private val aiApi = AiApi()

    private val activeId = MutableStateFlow<String?>(null)
    private val transient = MutableStateFlow(
        TransientState(serverReady = isServerReady())
    )

    private val notices = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val noticeFlow = notices.asSharedFlow()

    private val restored = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val restoredFlow = restored.asSharedFlow()

    private val celebrations = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val celebrationFlow = celebrations.asSharedFlow()

    private var workJob: Job? = null
    private var sigeunActionInFlight = false

    init {
        viewModelScope.launch { repository.migrateLegacyPlan() }
    }

    private val snapshotFlow = activeId.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.observeWorkspace(id)
    }

    val uiState: StateFlow<AssistantUiState> = combine(
        repository.observeThreads(),
        snapshotFlow,
        transient
    ) { threads, snapshot, state ->
        AssistantUiState(
            workspaceId = snapshot?.id,
            spec = snapshot?.spec ?: WorkSpec(),
            task = snapshot?.task ?: AssistantContext(),
            messages = snapshot?.messages.orEmpty(),
            plan = snapshot?.plan.orEmpty(),
            questions = snapshot?.questions.orEmpty(),
            stage = snapshot?.stage ?: WorkspaceStage.EMPTY,
            pdfPath = snapshot?.pdfPath,
            threads = threads,
            working = state.working,
            stoppable = state.stoppable,
            workLabel = state.label,
            serverReady = state.serverReady,
            contextLoading = state.contextLoading
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AssistantUiState(serverReady = isServerReady())
    )

    fun refreshSettings() {
        transient.update { it.copy(serverReady = isServerReady()) }
    }

    /**
     * Se llama al entrar por primera vez al asistente. Si el estudiante ya
     * tenía un hilo activo, no lo cambia.
     */
    fun bindDefaultTask(activity: Activity, course: Course?) {
        if (activeId.value != null) {
            val current = uiState.value
            val workspaceId = current.workspaceId ?: return
            if (current.task.taskId == activity.id &&
                current.messages.isEmpty() &&
                current.stage == WorkspaceStage.EMPTY
            ) {
                viewModelScope.launch {
                    repository.bindTask(
                        workspaceId,
                        contextOf(activity, course),
                        resetTitle = true
                    )
                }
            }
            return
        }
        resumeTask(activity, course)
    }

    fun resumeTask(activity: Activity, course: Course?) {
        if (transient.value.working) {
            notices.tryEmit("Espera a que termine la operación actual.")
            return
        }
        viewModelScope.launch {
            val existing = repository.findWorkspaceForTask(activity.id)
                ?.takeIf { it.taskCourseId == activity.courseId }
            val id = existing?.id ?: repository.createWorkspace(
                spec = defaultSpec(activity, course),
                task = contextOf(activity, course)
            )
            activeId.value = id
            refreshDetail(id, contextOf(activity, course))
        }
    }

    /** Acción explícita "Adjuntar proyecto": ata la tarea elegida al hilo. */
    fun bindTask(activity: Activity, course: Course?) {
        if (transient.value.working) return
        viewModelScope.launch {
            val currentId = activeId.value
            val current = uiState.value
            val context = contextOf(activity, course)
            val canReuse = currentId != null &&
                current.messages.isEmpty() &&
                current.stage == WorkspaceStage.EMPTY

            val id = if (canReuse) {
                repository.bindTask(currentId, context, resetTitle = true)
                currentId
            } else {
                if (currentId != null && current.messages.isEmpty()) {
                    repository.deleteIfEmpty(currentId)
                }
                repository.createWorkspace(
                    spec = defaultSpec(activity, course),
                    task = context
                )
            }
            activeId.value = id
            refreshDetail(id, context)
            notices.tryEmit("Proyecto adjuntado: ${activity.title}")
        }
    }

    fun newThread() {
        if (transient.value.working) return
        viewModelScope.launch {
            val current = uiState.value
            activeId.value?.let { repository.deleteIfEmpty(it) }

            val task = current.task
            val spec = if (task.attached) {
                current.spec.copy(
                    title = "Nuevo trabajo",
                    subtitle = "",
                    sections = WorkSpec.DEFAULT_SECTIONS,
                    fileName = "Informe"
                )
            } else {
                WorkSpec()
            }
            val id = repository.createWorkspace(spec = spec, task = task)
            activeId.value = id
        }
    }

    fun openThread(threadId: String) {
        if (threadId == activeId.value || transient.value.working) return
        viewModelScope.launch {
            val snapshot = repository.observeWorkspace(threadId).first() ?: return@launch
            activeId.value = threadId
            if (snapshot.task.attached) refreshDetail(threadId, snapshot.task)
        }
    }

    fun saveSpec(spec: WorkSpec) {
        val id = activeId.value ?: return
        viewModelScope.launch {
            repository.saveSpec(id, spec)
        }
    }

    fun send(text: String) {
        val id = activeId.value
        if (id == null) {
            notices.tryEmit("Adjunta una tarea de SIGEUN para empezar.")
            return
        }
        val state = uiState.value
        if (state.working) return
        if (!isServerReady()) {
            notices.tryEmit("Configura el servidor en Ajustes.")
            return
        }
        if (!state.task.attached) {
            notices.tryEmit("Adjunta una tarea de SIGEUN para empezar.")
            return
        }
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        workJob = viewModelScope.launch {
            transient.update {
                it.copy(
                    working = true,
                    stoppable = true,
                    label = "Analizando la consigna…"
                )
            }
            repository.addMessage(id, MessageRole.USER, trimmed)
            repository.setStage(id, WorkspaceStage.PLANNING)
            try {
                val result = aiApi.outline(
                    RepositoryProvider.serverUrl(),
                    RepositoryProvider.serverToken(),
                    outlineBody(
                        state,
                        if (state.answeredQuestions.isEmpty()) {
                            trimmed
                        } else {
                            "$trimmed\n\n${questionNotes(state)}"
                        }
                    )
                )
                applyOutline(id, state, result)
                notices.tryEmit("Estructura generada")
            } catch (error: Exception) {
                ensureActive()
                repository.addMessage(
                    id,
                    MessageRole.ASSISTANT,
                    "No pude analizar la consigna: ${error.friendly()}"
                )
                repository.setStage(
                    id,
                    if (uiState.value.plan.isEmpty()) {
                        WorkspaceStage.EMPTY
                    } else {
                        WorkspaceStage.PLAN_READY
                    }
                )
            } finally {
                workJob = null
                transient.update {
                    it.copy(working = false, stoppable = false, label = "")
                }
            }
        }
    }

    fun answerQuestion(text: String) {
        val state = uiState.value
        val id = state.workspaceId ?: return
        val question = state.activeQuestion ?: return
        val answer = text.trim()
        if (answer.isEmpty()) return

        viewModelScope.launch {
            repository.answerQuestion(question.id, answer)
            repository.addMessage(id, MessageRole.USER, answer, MessageKind.ANSWER)
            advanceQuestions(id)
        }
    }

    fun skipQuestion() {
        val state = uiState.value
        val id = state.workspaceId ?: return
        val question = state.activeQuestion ?: return

        viewModelScope.launch {
            repository.skipQuestion(question.id)
            repository.addMessage(
                id,
                MessageRole.SYSTEM,
                "Pregunta omitida: ${question.text}"
            )
            advanceQuestions(id)
        }
    }

    /** Detiene la generación en curso y libera la llamada HTTP. */
    fun stop() {
        if (!transient.value.stoppable) return
        viewModelScope.launch {
            stopWork()
            val id = activeId.value ?: return@launch
            val state = uiState.value
            repository.setStage(
                id,
                when {
                    state.pdfPath != null -> WorkspaceStage.PDF_READY
                    state.plan.isNotEmpty() -> WorkspaceStage.PLAN_READY
                    else -> WorkspaceStage.EMPTY
                }
            )
            repository.addMessage(
                id,
                MessageRole.SYSTEM,
                "Generación detenida."
            )
        }
    }

    /**
     * Deshacer del último mensaje escrito por el estudiante: lo quita del
     * chat junto con sus respuestas y devuelve el texto al composer.
     */
    fun undoLastPrompt() {
        if (transient.value.working && !transient.value.stoppable) {
            notices.tryEmit("Espera a que termine la acción de SIGEUN.")
            return
        }
        viewModelScope.launch {
            if (transient.value.working) stopWork()
            val id = activeId.value ?: return@launch
            val last = repository.lastUserPrompt(id) ?: return@launch

            repository.deleteMessagesFrom(id, last.id)
            repository.replacePlan(id, emptyList())
            repository.replaceQuestions(id, emptyList())
            repository.setPdfPath(id, null)

            val remaining = repository.countMessages(id)
            repository.setStage(
                id,
                if (remaining == 0) WorkspaceStage.EMPTY else WorkspaceStage.PLANNING
            )
            restored.emit(last.text)
            notices.tryEmit("Mensaje recuperado para editar")
        }
    }

    /** Cierra la planificación localmente, sin tocar SIGEUN. */
    fun markPlanningDone() {
        val id = activeId.value ?: return
        if (transient.value.working) return
        viewModelScope.launch {
            repository.setStepsDoneByKind(id, PlanStepKind.REVIEW, true)
            repository.setStage(id, WorkspaceStage.DONE)
            repository.addMessage(
                id,
                MessageRole.SYSTEM,
                "Planificación lista. El PDF queda como documento de trabajo."
            )
            notices.tryEmit("Planificación lista")
        }
    }

    private suspend fun stopWork() {
        val job = workJob ?: return
        workJob = null
        job.cancel()
        aiApi.cancel()
        job.join()
        transient.update {
            it.copy(working = false, stoppable = false, label = "")
        }
    }

    fun develop() {
        val state = uiState.value
        val id = state.workspaceId ?: return
        if (state.working) return
        if (!isServerReady()) {
            notices.tryEmit("Configura el servidor en Ajustes.")
            return
        }
        if (state.spec.sections.isEmpty()) {
            notices.tryEmit("Agrega al menos una sección en la ficha.")
            return
        }
        if (state.spec.title.isBlank()) {
            notices.tryEmit("Escribe el título del trabajo en la ficha.")
            return
        }

        workJob = viewModelScope.launch {
            transient.update {
                it.copy(
                    working = true,
                    stoppable = true,
                    label = "Redactando secciones…"
                )
            }
            repository.setStage(id, WorkspaceStage.DRAFTING)
            try {
                val draft = aiApi.draft(
                    RepositoryProvider.serverUrl(),
                    RepositoryProvider.serverToken(),
                    draftBody(state)
                )
                if (draft.sections.isEmpty()) {
                    throw IllegalStateException("La IA no devolvió secciones.")
                }
                repository.addMessage(
                    id,
                    MessageRole.ASSISTANT,
                    "Borrador generado: ${draft.sections.size} secciones."
                )

                transient.update { it.copy(label = "Compilando el PDF…") }
                val compiled = aiApi.compile(
                    RepositoryProvider.serverUrl(),
                    RepositoryProvider.serverToken(),
                    compileBody(state.spec, draft)
                )

                val destination = pdfDestination(state.spec.fileName)
                val file = aiApi.download(
                    RepositoryProvider.serverUrl(),
                    RepositoryProvider.serverToken(),
                    compiled.pdfUrl,
                    destination
                )
                repository.setStepsDoneByKind(id, PlanStepKind.REDACT, true)
                repository.setStepsDoneByKind(id, PlanStepKind.COMPILE, true)
                repository.setPdfPath(id, file.absolutePath)
                repository.setStage(id, WorkspaceStage.PDF_READY)
                repository.addMessage(
                    id,
                    MessageRole.ASSISTANT,
                    "Documento listo: ${file.name} (${compiled.pdfBytes / 1024} KB)."
                )
                notices.tryEmit("Documento generado")
            } catch (error: Exception) {
                ensureActive()
                repository.addMessage(
                    id,
                    MessageRole.ASSISTANT,
                    "No pude desarrollar el informe: ${error.friendly()}"
                )
                repository.setStage(
                    id,
                    if (uiState.value.pdfPath != null) {
                        WorkspaceStage.PDF_READY
                    } else {
                        WorkspaceStage.PLAN_READY
                    }
                )
            } finally {
                workJob = null
                transient.update {
                    it.copy(working = false, stoppable = false, label = "")
                }
            }
        }
    }

    fun attachPdf() {
        val state = uiState.value
        val id = state.workspaceId ?: return
        val task = state.task
        val file = state.pdfPath?.let { File(it) }
        if (task.taskId == null || file == null || !file.exists()) {
            notices.tryEmit("Genera el PDF antes de adjuntarlo.")
            return
        }
        if (state.working || sigeunActionInFlight) return

        // Se marca de forma síncrona para que un doble toque no lance dos subidas.
        sigeunActionInFlight = true
        transient.update {
            it.copy(
                working = true,
                stoppable = false,
                label = "Subiendo el PDF a SIGEUN…"
            )
        }

        workJob = viewModelScope.launch {
            var uploadedName: String? = null
            try {
                val activity = task.toActivity()
                val repo = RepositoryProvider.repository
                val before = withContext(Dispatchers.IO) {
                    repo.getRepositoryFiles(force = true).map { it.id }.toSet()
                }
                withContext(Dispatchers.IO) {
                    repo.uploadRepositoryFile(file, "application/pdf")
                }

                var uploaded: com.example.aulavirtualr.data.model.RepositoryFile? = null
                for (attempt in 0 until 6) {
                    val latest = withContext(Dispatchers.IO) {
                        repo.getRepositoryFiles(force = true)
                    }
                    uploaded = latest.firstOrNull {
                        it.id !in before && it.name.equals(file.name, ignoreCase = true)
                    } ?: latest.firstOrNull { it.id !in before }
                    if (uploaded != null) break
                    delay(1_200)
                }

                val fileRef = uploaded
                    ?: throw IllegalStateException(
                        "No se pudo confirmar el PDF en Mis Recursos."
                    )
                uploadedName = fileRef.name
                val detail = withContext(Dispatchers.IO) {
                    repo.getActivityDetail(activity.courseId, activity.id)
                }
                val result = withContext(Dispatchers.IO) {
                    repo.respondActivity(
                        activity.id,
                        listOf(fileRef),
                        detail?.groupId ?: 0
                    )
                }
                if (!result.success) {
                    throw IllegalStateException(
                        result.message ?: "No se pudo adjuntar el PDF."
                    )
                }

                RepositoryProvider.dashboard.updateActivityStatus(
                    activity.id,
                    ActivityStatus.COMPLETO,
                    activity.courseId,
                    activity.title,
                    activity.dueDate
                )
                repository.addMessage(
                    id,
                    MessageRole.ASSISTANT,
                    "PDF adjuntado a la tarea."
                )
                notices.tryEmit("PDF adjuntado")
                celebrations.tryEmit(Unit)
            } catch (error: Exception) {
                ensureActive()
                val uploadedNote = uploadedName?.let {
                    "El PDF quedó en Mis Recursos ($it), pero SIGEUN no registró la entrega. "
                }.orEmpty()
                repository.addMessage(
                    id,
                    MessageRole.ASSISTANT,
                    "No pude adjuntar el PDF. $uploadedNote${error.friendly()}"
                )
            } finally {
                sigeunActionInFlight = false
                workJob = null
                transient.update {
                    it.copy(working = false, stoppable = false, label = "")
                }
            }
        }
    }

    fun markComplete() {
        val state = uiState.value
        val id = state.workspaceId ?: return
        val task = state.task
        if (task.taskId == null) {
            notices.tryEmit("Adjunta una tarea de SIGEUN primero.")
            return
        }
        if (state.working || sigeunActionInFlight) return

        sigeunActionInFlight = true
        transient.update {
            it.copy(
                working = true,
                stoppable = false,
                label = "Marcando la tarea…"
            )
        }

        workJob = viewModelScope.launch {
            try {
                val activity = task.toActivity()
                val repo = RepositoryProvider.repository
                val detail = withContext(Dispatchers.IO) {
                    repo.getActivityDetail(activity.courseId, activity.id)
                }
                val result = withContext(Dispatchers.IO) {
                    repo.updateTaskClosure(activity.id, true, detail?.groupId ?: 0)
                }
                if (!result.success) {
                    throw IllegalStateException(
                        result.message ?: "No se pudo cerrar la tarea."
                    )
                }

                RepositoryProvider.dashboard.updateActivityStatus(
                    activity.id,
                    ActivityStatus.COMPLETO,
                    activity.courseId,
                    activity.title,
                    activity.dueDate
                )
                repository.addMessage(
                    id,
                    MessageRole.ASSISTANT,
                    "Tarea marcada como terminada."
                )
                notices.tryEmit("Tarea terminada")
            } catch (error: Exception) {
                ensureActive()
                repository.addMessage(
                    id,
                    MessageRole.ASSISTANT,
                    "No pude marcar la tarea: ${error.friendly()}"
                )
            } finally {
                sigeunActionInFlight = false
                workJob = null
                transient.update {
                    it.copy(working = false, stoppable = false, label = "")
                }
            }
        }
    }

    private suspend fun applyOutline(
        workspaceId: String,
        state: AssistantUiState,
        result: com.example.aulavirtualr.data.remote.ai.OutlineResult
    ) {
        val title = result.title.ifBlank {
            state.spec.title.ifBlank { state.task.title }
        }
        val spec = state.spec.copy(
            title = title,
            subtitle = result.subtitle,
            workType = result.workType.ifBlank { state.spec.workType },
            designBase = enumOr(
                DesignBase.entries,
                result.designBase,
                state.spec.designBase
            ),
            requiresSources = result.requiresSources,
            length = enumOr(WorkLength.entries, result.length, state.spec.length),
            tone = enumOr(WorkTone.entries, result.tone, state.spec.tone),
            sections = result.sections.ifEmpty { state.spec.sections },
            course = state.spec.course.ifBlank { state.task.courseCode },
            courseName = state.spec.courseName.ifBlank { state.task.courseName },
            teacher = state.spec.teacher.ifBlank { state.task.teacher },
            fileName = "Informe_" + title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
        )

        repository.saveSpec(workspaceId, spec)
        FocusStore(getApplication<Application>(), workspaceId).update(result.requirements, result.risks)
        repository.replacePlan(
            workspaceId,
            buildPlan(workspaceId, hasQuestions = result.questions.isNotEmpty())
        )
        repository.replaceQuestions(workspaceId, result.questions)
        repository.setStage(workspaceId, WorkspaceStage.PLAN_READY)
        repository.addMessage(
            workspaceId,
            MessageRole.ASSISTANT,
            result.summary.ifBlank {
                "Listo. Revisa la ficha y las preguntas antes de desarrollar."
            }
        )

        result.questions.firstOrNull()?.let { question ->
            repository.addMessage(
                workspaceId,
                MessageRole.ASSISTANT,
                question,
                MessageKind.QUESTION
            )
        }
    }

    private suspend fun advanceQuestions(workspaceId: String) {
        val pending = repository.countPendingQuestions(workspaceId)
        if (pending == 0) {
            repository.setStepsDoneByKind(workspaceId, PlanStepKind.QUESTIONS, true)
            val answered = repository.countAnsweredQuestions(workspaceId)
            val message = if (answered == 0) {
                "Omitiste todas las preguntas. Puedo continuar con la información " +
                    "disponible, pero el informe será más general. Revisa el plan y " +
                    "pulsa “Desarrollar el informe”."
            } else {
                "Gracias, ya tengo lo necesario. Revisa el plan y pulsa " +
                    "“Desarrollar el informe”."
            }
            repository.addMessage(
                workspaceId,
                MessageRole.ASSISTANT,
                message
            )
            return
        }

        val next = repository.nextPendingQuestion(workspaceId) ?: return
        repository.addMessage(
            workspaceId,
            MessageRole.ASSISTANT,
            next.text,
            MessageKind.QUESTION
        )
    }

    private suspend fun refreshDetail(
        workspaceId: String,
        task: AssistantContext
    ) {
        val taskId = task.taskId ?: return
        transient.update { it.copy(contextLoading = true) }
        try {
            val detail = withContext(Dispatchers.IO) {
                RepositoryProvider.repository.getActivityDetail(task.courseId, taskId)
            }
            if (detail != null) {
                repository.updateTaskDetail(
                    workspaceId = workspaceId,
                    description = detail.descriptionHtml.htmlToPlainText(),
                    sources = detail.resources.map { it.name },
                    dueDateLabel = task.dueDateLabel
                )
            }
        } catch (_: Exception) {
            // Sin conexión o sesión vencida: la consigna se puede ver en SIGEUN.
        } finally {
            transient.update { it.copy(contextLoading = false) }
        }
    }

    private fun buildPlan(
        workspaceId: String,
        hasQuestions: Boolean
    ): List<PlanStepEntity> {
        val now = System.currentTimeMillis()
        val steps = buildList {
            add(PlanStepKind.ANALYZE to "Analizar la consigna")
            add(PlanStepKind.SPEC to "Revisar la ficha del trabajo")
            if (hasQuestions) {
                add(PlanStepKind.QUESTIONS to "Revisar las preguntas de la IA")
            }
            add(PlanStepKind.REDACT to "Redactar las secciones")
            add(PlanStepKind.COMPILE to "Compilar el PDF")
            add(PlanStepKind.REVIEW to "Revisar el documento")
        }
        return steps.mapIndexed { index, (kind, label) ->
            PlanStepEntity(
                workspaceId = workspaceId,
                position = index,
                kind = kind.name,
                label = label,
                done = kind == PlanStepKind.ANALYZE || kind == PlanStepKind.SPEC,
                createdAt = now
            )
        }
    }

    private fun pdfDestination(fileName: String): File {
        val raw = fileName.ifBlank { "Informe" }
        val name = if (raw.endsWith(".pdf", ignoreCase = true)) raw else "$raw.pdf"
        val directory = File(getApplication<Application>().cacheDir, "trazo")
        directory.mkdirs()
        return File(directory, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
    }

    private fun defaultSpec(activity: Activity, course: Course?): WorkSpec {
        val title = activity.title.trim().ifBlank { "Nuevo trabajo" }
        val fileName = "Informe_" + title
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
        return WorkSpec(
            title = title,
            course = course?.code.orEmpty(),
            courseName = course?.name.orEmpty(),
            teacher = course?.teacher.orEmpty(),
            students = RepositoryProvider.displayName(),
            period = periodLabel(RepositoryProvider.period()),
            date = activity.dueDate
                ?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                .orEmpty(),
            fileName = fileName,
            sections = WorkSpec.DEFAULT_SECTIONS
        )
    }

    private fun contextOf(activity: Activity, course: Course?): AssistantContext =
        AssistantContext(
            taskId = activity.id,
            courseId = activity.courseId,
            weekId = activity.weekId,
            title = activity.title,
            courseCode = course?.code.orEmpty(),
            courseName = course?.name.orEmpty(),
            teacher = course?.teacher.orEmpty(),
            dueDateLabel = activity.dueDate?.formatDueDate().orEmpty(),
            dueDateIso = activity.dueDate?.toString(),
            description = "",
            sources = emptyList()
        )

    private fun periodLabel(period: Int): String {
        val text = period.toString()
        return if (text.length == 5) "${text.take(4)}-${text.last()}" else text
    }

    private fun AssistantContext.toActivity(): Activity = Activity(
        id = taskId ?: 0,
        weekId = weekId,
        courseId = courseId,
        title = title,
        type = ActivityType.TAREA,
        status = ActivityStatus.PENDIENTE,
        dueDate = dueDate,
        publishedAt = null
    )

    private fun taskJson(state: AssistantUiState): JsonObject = buildJsonObject {
        put("course", state.task.courseLabel)
        put("title", state.task.title.ifBlank { state.spec.title })
        put("dueDate", state.task.dueDateLabel)
        put("description", state.task.description)
        put("rubric", "")
        putJsonArray("sources") {
            state.task.sources.forEach { add(JsonPrimitive(it)) }
        }
    }

    private fun outlineBody(state: AssistantUiState, notes: String): JsonObject =
        buildJsonObject {
            put("sessionId", sessionId(state))
            put("task", taskJson(state))
            put("notes", notes)
            put("template", state.spec.designBase.name.lowercase())
        }

    private fun draftBody(state: AssistantUiState): JsonObject = buildJsonObject {
        put("sessionId", sessionId(state))
        put("task", taskJson(state))
        putJsonObject("spec") {
            put("title", state.spec.title)
            put("subtitle", state.spec.subtitle)
            put("workType", state.spec.workType)
            put("course", state.spec.course)
            put("teacher", state.spec.teacher)
            put("students", state.spec.students)
            put("period", state.spec.period)
            put("place", state.spec.place)
            put("date", state.spec.date)
            putJsonArray("sections") {
                state.spec.sections.forEach { add(JsonPrimitive(it)) }
            }
            put("requiresSources", state.spec.requiresSources)
            put("length", state.spec.length.name.lowercase())
            put("tone", state.spec.tone.name.lowercase())
            put("template", state.spec.designBase.name.lowercase())
        }
        putJsonArray("sources") {
            // El servidor espera objetos {name, text}. Solo tenemos los nombres
            // de los recursos, así que no inventamos el contenido.
            (state.task.sources + state.spec.sources)
                .distinct()
                .take(10)
                .forEach { name ->
                    add(
                        buildJsonObject {
                            put("name", name)
                            put("text", "")
                        }
                    )
                }
        }
        put("notes", questionNotes(state))
    }

    private fun compileBody(spec: WorkSpec, draft: DraftResult): JsonObject =
        buildJsonObject {
            put("template", spec.designBase.name.lowercase())
            put("title", spec.title)
            put("subtitle", spec.subtitle)
            put("workType", spec.workType)
            put("course", spec.course)
            put("teacher", spec.teacher)
            put("students", spec.students)
            put("period", spec.period)
            put("place", spec.place)
            put("date", spec.date)
            putJsonArray("sections") {
                draft.sections.forEach { section ->
                    add(
                        buildJsonObject {
                            put("title", section.title)
                            put("content", section.content)
                        }
                    )
                }
            }
        }

    private fun questionNotes(state: AssistantUiState): String =
        state.answeredQuestions.joinToString("\n\n") { question ->
            "Pregunta: ${question.text}\nRespuesta: ${question.answer}"
        }

    private fun sessionId(state: AssistantUiState): String =
        "trazo-task-${state.task.taskId ?: state.workspaceId.orEmpty()}"

    private fun isServerReady(): Boolean =
        RepositoryProvider.serverUrl().isNotBlank() &&
            RepositoryProvider.serverToken().isNotBlank()

    private fun Exception.friendly(): String {
        val message = message.orEmpty()
        return if (message.isBlank()) "intenta de nuevo." else message
    }

    private fun <T : Enum<T>> enumOr(values: List<T>, value: String, fallback: T): T =
        values.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: fallback
}
