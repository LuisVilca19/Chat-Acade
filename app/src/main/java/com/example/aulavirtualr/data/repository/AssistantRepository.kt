package com.example.aulavirtualr.data.repository

import com.example.aulavirtualr.data.local.db.AssistantDao
import com.example.aulavirtualr.data.local.db.MessageEntity
import com.example.aulavirtualr.data.local.db.PlanStepEntity
import com.example.aulavirtualr.data.local.db.QuestionEntity
import com.example.aulavirtualr.data.local.db.SectionEntity
import com.example.aulavirtualr.data.local.db.SourceEntity
import com.example.aulavirtualr.data.local.db.WorkspaceEntity
import com.example.aulavirtualr.data.model.AiQuestion
import com.example.aulavirtualr.data.model.AssistantContext
import com.example.aulavirtualr.data.model.ChatMessage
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * Persistencia de los hilos del asistente. La app no depende del servidor
 * para recordar mensajes, ficha, preguntas ni el avance del plan.
 */
class AssistantRepository(
    private val dao: AssistantDao
) {
    private val dateFormat = DateTimeFormatter.ofPattern("d MMM", Locale("es", "PE"))

    fun observeThreads(): Flow<List<ThreadSummary>> =
        dao.observeWorkspaces().map { workspaces ->
            workspaces.map { it.toThreadSummary() }
        }

    fun observeWorkspace(workspaceId: String): Flow<WorkspaceSnapshot?> {
        val core = combine(
            dao.observeWorkspace(workspaceId),
            dao.observeMessages(workspaceId),
            dao.observePlan(workspaceId),
            dao.observeQuestions(workspaceId)
        ) { workspace, messages, plan, questions ->
            CoreSnapshot(workspace, messages, plan, questions)
        }
        val ficha = combine(
            dao.observeSections(workspaceId),
            dao.observeSources(workspaceId)
        ) { sections, sources ->
            sections.map { it.title } to sources.map { it.name }
        }

        return combine(core, ficha) { snapshot, (sections, sources) ->
            val workspace = snapshot.workspace ?: return@combine null
            workspace.toSnapshot(
                messages = snapshot.messages,
                plan = snapshot.plan,
                questions = snapshot.questions,
                sections = sections.ifEmpty { WorkSpec.DEFAULT_SECTIONS },
                sources = sources
            )
        }
    }

    suspend fun getWorkspace(workspaceId: String): WorkspaceEntity? =
        dao.getWorkspace(workspaceId)

    suspend fun findWorkspaceForTask(taskId: Int): WorkspaceEntity? =
        dao.findWorkspaceByTask(taskId)

    suspend fun createWorkspace(
        spec: WorkSpec,
        task: AssistantContext,
        stage: WorkspaceStage = WorkspaceStage.EMPTY
    ): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val workspace = WorkspaceEntity(
            id = id,
            title = spec.title,
            subtitle = spec.subtitle,
            workType = spec.workType,
            courseCode = spec.course.ifBlank { task.courseCode },
            courseName = spec.courseName.ifBlank { task.courseName },
            teacher = spec.teacher.ifBlank { task.teacher },
            students = spec.students,
            period = spec.period,
            place = spec.place,
            date = spec.date,
            fileName = spec.fileName,
            format = spec.format.name,
            designBase = spec.designBase.name,
            requiresSources = spec.requiresSources,
            length = spec.length.name,
            tone = spec.tone.name,
            stage = stage.name,
            taskId = task.taskId,
            taskCourseId = task.courseId,
            taskWeekId = task.weekId,
            taskTitle = task.title,
            taskDescription = task.description,
            taskDueDate = task.dueDateIso,
            taskDueLabel = task.dueDateLabel,
            pdfPath = null,
            pinned = false,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertWorkspace(workspace)
        saveSections(id, spec.sections)
        saveSources(id, spec.sources)
        return id
    }

    suspend fun saveSpec(workspaceId: String, spec: WorkSpec) {
        val workspace = dao.getWorkspace(workspaceId) ?: return
        dao.upsertWorkspace(
            workspace.copy(
                title = spec.title,
                subtitle = spec.subtitle,
                workType = spec.workType,
                courseCode = spec.course,
                courseName = spec.courseName,
                teacher = spec.teacher,
                students = spec.students,
                period = spec.period,
                place = spec.place,
                date = spec.date,
                fileName = spec.fileName,
                format = spec.format.name,
                designBase = spec.designBase.name,
                requiresSources = spec.requiresSources,
                length = spec.length.name,
                tone = spec.tone.name,
                updatedAt = System.currentTimeMillis()
            )
        )
        saveSections(workspaceId, spec.sections)
        saveSources(workspaceId, spec.sources)
    }

    suspend fun bindTask(
        workspaceId: String,
        task: AssistantContext,
        resetTitle: Boolean
    ) {
        val workspace = dao.getWorkspace(workspaceId) ?: return
        val title = if (resetTitle || workspace.title.isBlank() ||
            workspace.title == "Nuevo trabajo"
        ) {
            task.title.ifBlank { workspace.title }
        } else {
            workspace.title
        }
        dao.upsertWorkspace(
            workspace.copy(
                title = title,
                courseCode = task.courseCode.ifBlank { workspace.courseCode },
                courseName = task.courseName.ifBlank { workspace.courseName },
                teacher = task.teacher.ifBlank { workspace.teacher },
                taskId = task.taskId,
                taskCourseId = task.courseId,
                taskWeekId = task.weekId,
                taskTitle = task.title,
                taskDescription = task.description,
                taskDueDate = task.dueDateIso,
                taskDueLabel = task.dueDateLabel,
                updatedAt = System.currentTimeMillis()
            )
        )
        saveSources(workspaceId, task.sources)
    }

    suspend fun updateTaskDetail(
        workspaceId: String,
        description: String,
        sources: List<String>,
        dueDateLabel: String
    ) {
        val workspace = dao.getWorkspace(workspaceId) ?: return
        dao.upsertWorkspace(
            workspace.copy(
                taskDescription = description,
                taskDueLabel = dueDateLabel,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (sources.isNotEmpty()) saveSources(workspaceId, sources)
    }

    suspend fun addMessage(
        workspaceId: String,
        role: MessageRole,
        text: String,
        kind: MessageKind = MessageKind.TEXT
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertMessage(
            MessageEntity(
                workspaceId = workspaceId,
                role = role.wire,
                kind = kind.name,
                text = text,
                createdAt = now
            )
        )
        dao.touch(workspaceId, now)
        return id
    }

    suspend fun clearMessages(workspaceId: String) {
        dao.deleteMessages(workspaceId)
        dao.touch(workspaceId, System.currentTimeMillis())
    }

    suspend fun replacePlan(workspaceId: String, steps: List<PlanStepEntity>) {
        dao.replacePlanSteps(workspaceId, steps)
        dao.touch(workspaceId, System.currentTimeMillis())
    }

    suspend fun toggleStep(stepId: Long, done: Boolean) {
        dao.updateStepDone(stepId, done)
    }

    suspend fun setStepsDoneByKind(
        workspaceId: String,
        kind: PlanStepKind,
        done: Boolean
    ) {
        dao.updateStepsDoneByKind(workspaceId, kind.name, done)
        dao.touch(workspaceId, System.currentTimeMillis())
    }

    suspend fun replaceQuestions(workspaceId: String, questions: List<String>) {
        val now = System.currentTimeMillis()
        dao.replaceQuestions(
            workspaceId,
            questions.mapIndexed { index, text ->
                QuestionEntity(
                    workspaceId = workspaceId,
                    position = index,
                    text = text,
                    answer = null,
                    skipped = false,
                    answeredAt = null
                )
            }
        )
        dao.touch(workspaceId, now)
    }

    suspend fun answerQuestion(questionId: Long, answer: String) {
        dao.answerQuestion(
            questionId = questionId,
            answer = answer,
            skipped = false,
            answeredAt = System.currentTimeMillis()
        )
    }

    suspend fun skipQuestion(questionId: Long) {
        dao.answerQuestion(
            questionId = questionId,
            answer = null,
            skipped = true,
            answeredAt = System.currentTimeMillis()
        )
    }

    suspend fun nextPendingQuestion(workspaceId: String): QuestionEntity? =
        dao.nextPendingQuestion(workspaceId)

    suspend fun countPendingQuestions(workspaceId: String): Int =
        dao.countPendingQuestions(workspaceId)

    suspend fun countAnsweredQuestions(workspaceId: String): Int =
        dao.countAnsweredQuestions(workspaceId)

    suspend fun countMessages(workspaceId: String): Int =
        dao.countMessages(workspaceId)

    suspend fun lastUserPrompt(workspaceId: String): MessageEntity? =
        dao.lastUserPrompt(workspaceId)

    suspend fun deleteMessagesFrom(workspaceId: String, messageId: Long) {
        dao.deleteMessagesFrom(workspaceId, messageId)
        dao.touch(workspaceId, System.currentTimeMillis())
    }

    suspend fun migrateLegacyPlan() {
        dao.migrateAttachSteps()
    }

    suspend fun setStage(workspaceId: String, stage: WorkspaceStage) {
        dao.updateStage(workspaceId, stage.name, System.currentTimeMillis())
    }

    suspend fun setPdfPath(workspaceId: String, path: String?) {
        dao.updatePdfPath(workspaceId, path, System.currentTimeMillis())
    }

    suspend fun deleteIfEmpty(workspaceId: String): Boolean {
        if (dao.countMessages(workspaceId) > 0) return false
        dao.deleteWorkspace(workspaceId)
        return true
    }

    private suspend fun saveSections(workspaceId: String, sections: List<String>) {
        dao.replaceSections(
            workspaceId,
            sections.mapIndexed { index, title -> SectionEntity(workspaceId, index, title) }
        )
    }

    private suspend fun saveSources(workspaceId: String, sources: List<String>) {
        dao.replaceSources(
            workspaceId,
            sources.mapIndexed { index, name -> SourceEntity(workspaceId, index, name) }
        )
    }

    private fun WorkspaceEntity.toThreadSummary(): ThreadSummary {
        val target = Instant.ofEpochMilli(updatedAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return ThreadSummary(
            id = id,
            title = title.ifBlank { taskTitle }.ifBlank { "Nuevo trabajo" },
            course = courseCode.ifBlank { courseName },
            date = dateFormat.format(target),
            stage = stageEnum(stage),
            pinned = pinned,
            updatedAt = updatedAt
        )
    }

    private fun WorkspaceEntity.toSnapshot(
        messages: List<MessageEntity>,
        plan: List<PlanStepEntity>,
        questions: List<QuestionEntity>,
        sections: List<String>,
        sources: List<String>
    ): WorkspaceSnapshot = WorkspaceSnapshot(
        id = id,
        spec = WorkSpec(
            format = enumOr(WorkFormat.entries, format, WorkFormat.PDF),
            requiresSources = requiresSources,
            designBase = enumOr(DesignBase.entries, designBase, DesignBase.FORMAL),
            title = title,
            subtitle = subtitle,
            workType = workType,
            course = courseCode,
            courseName = courseName,
            teacher = teacher,
            students = students,
            period = period,
            place = place,
            date = date,
            sections = sections,
            length = enumOr(WorkLength.entries, length, WorkLength.MEDIA),
            tone = enumOr(WorkTone.entries, tone, WorkTone.FORMAL),
            fileName = fileName,
            sources = sources
        ),
        task = AssistantContext(
            taskId = taskId,
            courseId = taskCourseId,
            weekId = taskWeekId,
            title = taskTitle.ifBlank { title },
            courseCode = courseCode,
            courseName = courseName,
            teacher = teacher,
            dueDateLabel = taskDueLabel,
            dueDateIso = taskDueDate,
            description = taskDescription,
            sources = sources
        ),
        messages = messages.map { message ->
            ChatMessage(
                id = message.id,
                role = MessageRole.entries.firstOrNull { it.wire == message.role }
                    ?: MessageRole.ASSISTANT,
                kind = enumOr(MessageKind.entries, message.kind, MessageKind.TEXT),
                text = message.text,
                createdAt = message.createdAt
            )
        },
        plan = plan.map { step ->
            PlanStep(
                id = step.id,
                position = step.position,
                kind = enumOr(PlanStepKind.entries, step.kind, PlanStepKind.ANALYZE),
                label = step.label,
                done = step.done
            )
        },
        questions = questions.map { question ->
            AiQuestion(
                id = question.id,
                position = question.position,
                text = question.text,
                answer = question.answer,
                skipped = question.skipped
            )
        },
        stage = stageEnum(stage),
        pdfPath = pdfPath,
        updatedAt = updatedAt
    )

    private fun stageEnum(value: String): WorkspaceStage =
        enumOr(WorkspaceStage.entries, value, WorkspaceStage.EMPTY)

    private fun <T : Enum<T>> enumOr(values: List<T>, value: String, fallback: T): T =
        values.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: fallback

    private data class CoreSnapshot(
        val workspace: WorkspaceEntity?,
        val messages: List<MessageEntity>,
        val plan: List<PlanStepEntity>,
        val questions: List<QuestionEntity>
    )
}
