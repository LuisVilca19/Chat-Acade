package com.example.aulavirtualr.ui.screens.assistant

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import com.example.aulavirtualr.data.model.ActivityDetail
import com.example.aulavirtualr.data.model.RepositoryFile
import com.example.aulavirtualr.data.remote.ai.AiApi
import com.example.aulavirtualr.data.remote.ai.DraftResult
import com.example.aulavirtualr.data.remote.ai.OutlineResult
import com.example.aulavirtualr.ui.screens.activity.PdfPreviewDialog
import com.example.aulavirtualr.ui.util.formatDueDate
import com.example.aulavirtualr.ui.util.htmlToPlainText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.util.UUID
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.ui.util.relativeDueLabel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val assistantSuggestions = listOf(
    "Analizar consigna",
    "Hacer cronograma",
    "Revisar rúbrica",
    "Preguntas para el docente"
)

private enum class WorkspacePanel { NONE, THREADS, SPEC }

@Serializable
private enum class WorkFormat(val label: String, val enabled: Boolean = true) {
    PDF("PDF"),
    DOCX("DOCX", enabled = false),
    PPTX("PPTX", enabled = false)
}

@Serializable
private enum class DesignBase(val label: String) {
    FORMAL("Formal"),
    CASUAL("Casual")
}

@Serializable
private enum class WorkLength(val label: String) {
    CORTA("Corta"),
    MEDIA("Media"),
    LARGA("Larga")
}

@Serializable
private enum class WorkTone(val label: String) {
    FORMAL("Formal"),
    CASUAL("Casual")
}

@Serializable
private data class WorkSpec(
    val format: WorkFormat = WorkFormat.PDF,
    val requiresSources: Boolean = true,
    val designBase: DesignBase = DesignBase.FORMAL,
    val title: String = "Nuevo trabajo",
    val subtitle: String = "",
    val workType: String = "Informe técnico",
    val course: String = "",
    val teacher: String = "",
    val students: String = "",
    val period: String = "",
    val place: String = "Ilo, Moquegua — Perú",
    val date: String = "",
    val sections: List<String> = listOf(
        "Introducción",
        "Problema y usuario",
        "Objetivos y alcance",
        "Arquitectura",
        "Pruebas",
        "Conclusiones"
    ),
    val length: WorkLength = WorkLength.MEDIA,
    val tone: WorkTone = WorkTone.FORMAL,
    val fileName: String = "Informe",
    val sources: List<String> = listOf("Consigna", "Rúbrica")
)

private data class ThreadSummary(
    val id: String,
    val title: String,
    val course: String,
    val date: String,
    val status: String,
    val pinned: Boolean = false
)

private val sampleThreads = listOf(
    ThreadSummary("1", "PROYECTO FINAL", "IS-723", "17 dic", "Plan", pinned = true),
    ThreadSummary("2", "Informe de laboratorio", "IS-621", "12 dic", "Borrador"),
    ThreadSummary("3", "Ensayo de BI", "IS-622", "10 dic", "PDF"),
    ThreadSummary("4", "Presentación de RA", "IS-625", "8 dic", "Plan")
)

private val specJson = Json { ignoreUnknownKeys = true }

private val PanelSaver = Saver<WorkspacePanel, String>(
    save = { it.name },
    restore = { WorkspacePanel.valueOf(it) }
)

private val WorkSpecSaver = Saver<WorkSpec, String>(
    save = { specJson.encodeToString(WorkSpec.serializer(), it) },
    restore = { specJson.decodeFromString(WorkSpec.serializer(), it) }
)

@Serializable
private data class ChatMessage(
    val id: String,
    val role: String,
    val text: String
)

private val ChatMessagesSaver = Saver<List<ChatMessage>, String>(
    save = { specJson.encodeToString(it) },
    restore = { specJson.decodeFromString(it) }
)

private fun buildDefaultSpec(
    task: Activity?,
    course: Course?,
    student: String,
    period: Int
): WorkSpec {
    val title = task?.title?.trim()?.takeIf { it.isNotEmpty() } ?: "Nuevo trabajo"
    val date = task?.dueDate?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")).orEmpty()
    val fileName = "Informe_" + title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
    val periodLabel = period.toString().let {
        if (it.length == 5) "${it.take(4)}-${it.last()}" else it
    }
    return WorkSpec(
        title = title,
        course = course?.code.orEmpty(),
        teacher = course?.teacher.orEmpty(),
        students = student,
        period = periodLabel,
        date = date,
        fileName = fileName
    )
}

@Composable
fun AssistantScreen(
    onOpenSpaces: () -> Unit,
    onOpenTask: (Activity) -> Unit
) {
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var prompt by rememberSaveable { mutableStateOf("") }
    var panel by rememberSaveable(stateSaver = PanelSaver) { mutableStateOf(WorkspacePanel.NONE) }

    LaunchedEffect(Unit) {
        RepositoryProvider.dashboard.refresh()
    }

    val now = LocalDateTime.now()
    val pending = dashboard.activities
        .filter { it.type == ActivityType.TAREA && it.status != ActivityStatus.COMPLETO }
        .filter { it.dueDate?.isAfter(now) == true }
        .sortedBy { it.dueDate }
    val contextTask = pending.firstOrNull()
    val contextLoading = dashboard.loading || dashboard.activitiesLoading
    val courseLabels = dashboard.courses.associate { it.id to it.code }
    val contextCourse = dashboard.courses.firstOrNull { it.id == contextTask?.courseId }
    val defaultSpec = remember(contextTask?.id, contextCourse?.id) {
        buildDefaultSpec(
            task = contextTask,
            course = contextCourse,
            student = RepositoryProvider.displayName(),
            period = RepositoryProvider.period()
        )
    }
    var spec by rememberSaveable(stateSaver = WorkSpecSaver) {
        mutableStateOf(defaultSpec)
    }
    var specTouched by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(contextTask?.id, contextCourse?.id) {
        if (!specTouched && contextTask != null) {
            spec = defaultSpec
        }
    }

    var messages by rememberSaveable(stateSaver = ChatMessagesSaver) {
        mutableStateOf(emptyList<ChatMessage>())
    }
    var aiWorking by remember { mutableStateOf(false) }
    var aiStage by remember { mutableStateOf("") }
    var generatedPdf by remember { mutableStateOf<File?>(null) }
    var showPdfPreview by remember { mutableStateOf(false) }
    var confirmAttach by remember { mutableStateOf(false) }
    var confirmComplete by remember { mutableStateOf(false) }
    val aiApi = remember { AiApi() }
    val serverReady = RepositoryProvider.serverUrl().isNotBlank() &&
        RepositoryProvider.serverToken().isNotBlank()

    fun notify(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun addMessage(role: String, text: String) {
        messages = messages + ChatMessage(
            id = UUID.randomUUID().toString(),
            role = role,
            text = text
        )
    }

    fun sessionId(): String =
        "trazo-task-${contextTask?.id ?: spec.title.hashCode()}"

    fun taskJson(detail: ActivityDetail?): JsonObject = buildJsonObject {
        put("course", contextTask?.let { courseLabels[it.courseId] } ?: spec.course)
        put("title", contextTask?.title ?: spec.title)
        put("dueDate", contextTask?.dueDate?.formatDueDate().orEmpty())
        put("description", detail?.descriptionHtml?.htmlToPlainText().orEmpty())
        put("rubric", "")
        putJsonArray("sources") {
            detail?.resources?.forEach { add(JsonPrimitive(it.name)) }
        }
    }

    fun outlineBody(detail: ActivityDetail?, notes: String): JsonObject =
        buildJsonObject {
            put("sessionId", sessionId())
            put("task", taskJson(detail))
            put("notes", notes)
            put("template", spec.designBase.name.lowercase())
        }

    fun draftBody(detail: ActivityDetail?): JsonObject = buildJsonObject {
        put("sessionId", sessionId())
        put("task", taskJson(detail))
        putJsonObject("spec") {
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
                spec.sections.forEach { add(JsonPrimitive(it)) }
            }
            put("requiresSources", spec.requiresSources)
            put("length", spec.length.name.lowercase())
            put("tone", spec.tone.name.lowercase())
            put("template", spec.designBase.name.lowercase())
        }
        putJsonArray("sources") { }
        put("notes", "")
    }

    fun compileBody(draft: DraftResult): JsonObject = buildJsonObject {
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

    fun applyOutline(result: OutlineResult) {
        specTouched = true
        val title = result.title.ifBlank { spec.title }
        spec = spec.copy(
            title = title,
            subtitle = result.subtitle,
            workType = result.workType.ifBlank { spec.workType },
            designBase = DesignBase.entries.firstOrNull {
                it.name.equals(result.designBase, ignoreCase = true)
            } ?: spec.designBase,
            requiresSources = result.requiresSources,
            length = WorkLength.entries.firstOrNull {
                it.name.equals(result.length, ignoreCase = true)
            } ?: spec.length,
            tone = WorkTone.entries.firstOrNull {
                it.name.equals(result.tone, ignoreCase = true)
            } ?: spec.tone,
            sections = result.sections.ifEmpty { spec.sections },
            fileName = "Informe_" + title
                .replace(Regex("[^A-Za-z0-9]+"), "_")
                .trim('_')
        )
    }

    fun sendMessage(text: String) {
        val task = contextTask
        if (task == null) {
            notify("Selecciona una tarea primero.")
            return
        }
        if (!serverReady) {
            notify("Configura el servidor en Ajustes.")
            return
        }
        if (text.isBlank()) {
            notify("Escribe una idea o elige una acción sugerida.")
            return
        }

        addMessage("user", text)
        prompt = ""
        aiWorking = true
        aiStage = "Analizando la consigna..."

        scope.launch {
            try {
                val detail = withContext(Dispatchers.IO) {
                    runCatching {
                        RepositoryProvider.repository.getActivityDetail(task.courseId, task.id)
                    }.getOrNull()
                }
                val result = aiApi.outline(
                    RepositoryProvider.serverUrl(),
                    RepositoryProvider.serverToken(),
                    outlineBody(detail, text)
                )
                applyOutline(result)
                addMessage(
                    "assistant",
                    result.summary.ifBlank { "Estructura generada. Revisa la ficha." }
                )
                notify("Estructura generada")
            } catch (error: Exception) {
                addMessage("assistant", "No pude generar la estructura: ${error.message}")
            } finally {
                aiWorking = false
                aiStage = ""
            }
        }
    }

    fun autocomplete() {
        sendMessage("Autocompleta la ficha con una estructura coherente para esta tarea.")
    }

    fun develop() {
        val task = contextTask
        if (task == null) {
            notify("Selecciona una tarea primero.")
            return
        }
        if (!serverReady) {
            notify("Configura el servidor en Ajustes.")
            return
        }
        if (spec.sections.isEmpty()) {
            notify("Agrega al menos una sección.")
            return
        }

        panel = WorkspacePanel.NONE
        addMessage("user", "Desarrolla el informe con la ficha actual.")
        aiWorking = true
        aiStage = "Redactando secciones..."

        scope.launch {
            try {
                val detail = withContext(Dispatchers.IO) {
                    runCatching {
                        RepositoryProvider.repository.getActivityDetail(task.courseId, task.id)
                    }.getOrNull()
                }
                val baseUrl = RepositoryProvider.serverUrl()
                val token = RepositoryProvider.serverToken()
                val draft = aiApi.draft(baseUrl, token, draftBody(detail))
                if (draft.sections.isEmpty()) {
                    throw IllegalStateException("La IA no devolvió secciones.")
                }
                addMessage("assistant", "Borrador generado: ${draft.sections.size} secciones.")

                aiStage = "Compilando el PDF..."
                val compiled = aiApi.compile(baseUrl, token, compileBody(draft))
                val rawName = spec.fileName.ifBlank { "Informe" }
                val fileName = if (rawName.endsWith(".pdf", ignoreCase = true)) {
                    rawName
                } else {
                    "$rawName.pdf"
                }
                val destination = File(
                    context.cacheDir,
                    "trazo/" + fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                )
                val file = aiApi.download(baseUrl, token, compiled.pdfUrl, destination)
                generatedPdf = file
                addMessage(
                    "assistant",
                    "PDF listo: ${file.name} (${compiled.pdfBytes / 1024} KB)."
                )
                notify("PDF generado")
            } catch (error: Exception) {
                addMessage("assistant", "No pude desarrollar el informe: ${error.message}")
            } finally {
                aiWorking = false
                aiStage = ""
            }
        }
    }

    fun attachPdf(file: File) {
        val task = contextTask ?: return
        aiWorking = true
        aiStage = "Subiendo el PDF a SIGEUN..."

        scope.launch {
            try {
                val repository = RepositoryProvider.repository
                val before = withContext(Dispatchers.IO) {
                    repository.getRepositoryFiles(force = true).map { it.id }.toSet()
                }
                withContext(Dispatchers.IO) {
                    repository.uploadRepositoryFile(file, "application/pdf")
                }

                var uploaded: RepositoryFile? = null
                for (attempt in 0 until 6) {
                    val latest = withContext(Dispatchers.IO) {
                        repository.getRepositoryFiles(force = true)
                    }
                    uploaded = latest.firstOrNull {
                        it.id !in before && it.name.equals(file.name, ignoreCase = true)
                    } ?: latest.firstOrNull { it.id !in before }
                    if (uploaded != null) break
                    delay(1_200)
                }

                val fileRef = uploaded
                    ?: throw IllegalStateException("No se pudo confirmar el PDF en Mis Recursos.")
                val detail = withContext(Dispatchers.IO) {
                    repository.getActivityDetail(task.courseId, task.id)
                }
                val result = withContext(Dispatchers.IO) {
                    repository.respondActivity(task.id, listOf(fileRef), detail?.groupId ?: 0)
                }
                if (!result.success) {
                    throw IllegalStateException(result.message ?: "No se pudo adjuntar el PDF.")
                }

                RepositoryProvider.dashboard.updateActivityStatus(
                    task.id,
                    ActivityStatus.COMPLETO,
                    task.courseId,
                    task.title,
                    task.dueDate
                )
                addMessage("assistant", "PDF adjuntado a la tarea.")
                notify("PDF adjuntado")
            } catch (error: Exception) {
                addMessage("assistant", "No pude adjuntar el PDF: ${error.message}")
            } finally {
                aiWorking = false
                aiStage = ""
            }
        }
    }

    fun markComplete() {
        val task = contextTask ?: return
        aiWorking = true
        aiStage = "Marcando la tarea como terminada..."

        scope.launch {
            try {
                val repository = RepositoryProvider.repository
                val detail = withContext(Dispatchers.IO) {
                    repository.getActivityDetail(task.courseId, task.id)
                }
                val result = withContext(Dispatchers.IO) {
                    repository.updateTaskClosure(task.id, true, detail?.groupId ?: 0)
                }
                if (!result.success) {
                    throw IllegalStateException(result.message ?: "No se pudo cerrar la tarea.")
                }

                RepositoryProvider.dashboard.updateActivityStatus(
                    task.id,
                    ActivityStatus.COMPLETO,
                    task.courseId,
                    task.title,
                    task.dueDate
                )
                addMessage("assistant", "Tarea marcada como terminada.")
                notify("Tarea terminada")
            } catch (error: Exception) {
                addMessage("assistant", "No pude marcar la tarea: ${error.message}")
            } finally {
                aiWorking = false
                aiStage = ""
            }
        }
    }

    BackHandler(enabled = panel != WorkspacePanel.NONE) {
        panel = WorkspacePanel.NONE
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 10.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "assistant-top") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            panel = if (panel == WorkspacePanel.THREADS) {
                                WorkspacePanel.NONE
                            } else {
                                WorkspacePanel.THREADS
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = "Hilos"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ASISTENTE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = spec.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            panel = if (panel == WorkspacePanel.SPEC) {
                                WorkspacePanel.NONE
                            } else {
                                WorkspacePanel.SPEC
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Ficha del trabajo",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item(key = "greeting") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Planifiquemos esta tarea",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Revisa el contexto y elige cómo empezar. El plan se guarda en el espacio.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            item(key = "context") {
                ContextCard(
                    activity = contextTask,
                    courseLabel = contextTask?.let { courseLabels[it.courseId] },
                    loading = contextLoading,
                    onOpenSpaces = onOpenSpaces,
                    onOpenTask = { contextTask?.let(onOpenTask) }
                )
            }

            if (messages.isNotEmpty()) {
                item(key = "messages") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        messages.forEach { message -> ChatBubble(message) }
                    }
                }
            }

            if (aiWorking) {
                item(key = "ai-status") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = aiStage.ifBlank { "Pensando..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "input") {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    placeholder = { Text("Escribe o dicta qué necesitas…") },
                    minLines = 1,
                    maxLines = 4,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                Toast.makeText(
                                    context,
                                    "Próximamente: dictado por voz",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = "Dictar"
                                )
                            }
                            IconButton(
                                enabled = !aiWorking,
                                onClick = {
                                    if (prompt.isBlank()) {
                                        notify("Escribe una idea o elige una acción sugerida.")
                                    } else {
                                        sendMessage(prompt)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Send,
                                    contentDescription = "Enviar",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                )
            }

            item(key = "suggestions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickActionChip(
                            label = assistantSuggestions[0],
                            modifier = Modifier.weight(1f),
                            onClick = { sendMessage(assistantSuggestions[0]) }
                        )
                        QuickActionChip(
                            label = assistantSuggestions[1],
                            modifier = Modifier.weight(1f),
                            onClick = { sendMessage(assistantSuggestions[1]) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickActionChip(
                            label = assistantSuggestions[2],
                            modifier = Modifier.weight(1f),
                            onClick = { sendMessage(assistantSuggestions[2]) }
                        )
                        QuickActionChip(
                            label = assistantSuggestions[3],
                            modifier = Modifier.weight(1f),
                            onClick = { sendMessage(assistantSuggestions[3]) }
                        )
                    }
                }
            }

            item(key = "preview") {
                PlanPreview()
            }

            val currentPdf = generatedPdf
            if (currentPdf != null) {
                item(key = "generated-pdf") {
                    GeneratedPdfCard(
                        file = currentPdf,
                        enabled = !aiWorking,
                        onPreview = { showPdfPreview = true },
                        onAttach = { confirmAttach = true },
                        onComplete = { confirmComplete = true }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = panel != WorkspacePanel.NONE,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { panel = WorkspacePanel.NONE }
            )
        }

        AnimatedVisibility(
            visible = panel == WorkspacePanel.THREADS,
            enter = slideInHorizontally(tween(250)) { -it },
            exit = slideOutHorizontally(tween(200)) { -it },
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            ThreadsPanel(
                threads = sampleThreads,
                currentTitle = spec.title,
                onClose = { panel = WorkspacePanel.NONE },
                onNewThread = {
                    specTouched = true
                    spec = spec.copy(title = "Nuevo trabajo")
                    panel = WorkspacePanel.SPEC
                },
                onSelect = { thread ->
                    specTouched = true
                    spec = spec.copy(title = thread.title, course = thread.course)
                    panel = WorkspacePanel.NONE
                    notify("Hilo cargado: ${thread.title}")
                }
            )
        }

        AnimatedVisibility(
            visible = panel == WorkspacePanel.SPEC,
            enter = slideInHorizontally(tween(250)) { it },
            exit = slideOutHorizontally(tween(200)) { it },
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            SpecPanel(
                spec = spec,
                onSpecChange = {
                    specTouched = true
                    spec = it
                },
                onClose = { panel = WorkspacePanel.NONE },
                onApply = {
                    panel = WorkspacePanel.NONE
                    notify("Ficha actualizada")
                },
                onDevelop = { develop() },
                onAutocomplete = { autocomplete() },
                autocompleteEnabled = serverReady,
                autocompleteLoading = aiWorking
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )

        val pdfForActions = generatedPdf
        if (confirmAttach && pdfForActions != null) {
            AlertDialog(
                onDismissRequest = { confirmAttach = false },
                title = { Text("Adjuntar PDF") },
                text = {
                    Text(
                        "Se subirá ${pdfForActions.name} a Mis Recursos y se adjuntará a la tarea."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmAttach = false
                            attachPdf(pdfForActions)
                        }
                    ) {
                        Text("Adjuntar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmAttach = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        if (confirmComplete) {
            AlertDialog(
                onDismissRequest = { confirmComplete = false },
                title = { Text("Marcar terminada") },
                text = { Text("La tarea se marcará como completada en SIGEUN. ¿Continuar?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmComplete = false
                            markComplete()
                        }
                    ) {
                        Text("Marcar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmComplete = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }

        if (showPdfPreview && pdfForActions != null) {
            PdfPreviewDialog(
                fileName = pdfForActions.name,
                address = "",
                onDismiss = { showPdfPreview = false },
                localFile = pdfForActions
            )
        }
    }
}

@Composable
private fun ContextCard(
    activity: Activity?,
    courseLabel: String?,
    loading: Boolean,
    onOpenSpaces: () -> Unit,
    onOpenTask: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "CONTEXTO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onOpenSpaces) {
                    Text("Cambiar")
                }
            }

            if (activity == null) {
                if (loading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Cargando contexto...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "Selecciona una tarea para dar contexto al asistente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onOpenSpaces,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text("Elegir tarea")
                    }
                }
            } else {
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = activity.dueDate?.relativeDueLabel() ?: "Sin fecha",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = courseLabel ?: activity.courseId,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onOpenTask,
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    Text("Ver consigna")
                }
            }
        }
    }
}

@Composable
private fun ThreadsPanel(
    threads: List<ThreadSummary>,
    currentTitle: String,
    onClose: () -> Unit,
    onNewThread: () -> Unit,
    onSelect: (ThreadSummary) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val panelWidth = if (screenWidth > 600.dp) 360.dp else screenWidth * 0.84f
    val filtered = threads.filter {
        it.title.contains(query, ignoreCase = true) ||
            it.course.contains(query, ignoreCase = true)
    }
    val pinned = filtered.filter { it.pinned }
    val others = filtered.filterNot { it.pinned }

    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(panelWidth),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
        shadowElevation = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Hilos",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
                }
            }

            OutlinedButton(
                onClick = onNewThread,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nuevo hilo")
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                },
                placeholder = { Text("Buscar hilo") }
            )

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (pinned.isNotEmpty()) {
                    item(key = "pinned-header") {
                        ThreadGroupHeader("Fijados")
                    }
                    items(pinned, key = { it.id }) { thread ->
                        ThreadRow(
                            thread = thread,
                            selected = thread.title == currentTitle,
                            onSelect = onSelect
                        )
                    }
                }
                if (others.isNotEmpty()) {
                    item(key = "others-header") {
                        ThreadGroupHeader("Anteriores")
                    }
                    items(others, key = { it.id }) { thread ->
                        ThreadRow(
                            thread = thread,
                            selected = thread.title == currentTitle,
                            onSelect = onSelect
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = "No hay hilos con ese nombre.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun ThreadRow(
    thread: ThreadSummary,
    selected: Boolean,
    onSelect: (ThreadSummary) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(thread) },
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = thread.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                ThreadStatusBadge(thread.status)
            }
            Text(
                text = "${thread.course} · ${thread.date}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ThreadStatusBadge(status: String) {
    val background = when (status) {
        "PDF" -> MaterialTheme.colorScheme.primary
        "Plan" -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val foreground = when (status) {
        "PDF" -> MaterialTheme.colorScheme.onPrimary
        "Plan" -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = background,
        contentColor = foreground,
        shape = RoundedCornerShape(50),
        border = if (status == "Borrador") {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        } else {
            null
        }
    ) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SpecPanel(
    spec: WorkSpec,
    onSpecChange: (WorkSpec) -> Unit,
    onClose: () -> Unit,
    onApply: () -> Unit,
    onDevelop: () -> Unit,
    onAutocomplete: () -> Unit,
    autocompleteEnabled: Boolean,
    autocompleteLoading: Boolean
) {
    var newSection by rememberSaveable { mutableStateOf("") }
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val panelWidth = if (screenWidth > 600.dp) 420.dp else screenWidth * 0.88f

    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .width(panelWidth)
            .imePadding(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
        shadowElevation = 18.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ficha del trabajo",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ajusta los detalles antes de desarrollar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SpecSectionTitle("Entregable")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkFormat.entries.forEach { format ->
                        FilterChip(
                            selected = spec.format == format,
                            onClick = {
                                if (format.enabled) {
                                    onSpecChange(spec.copy(format = format))
                                }
                            },
                            enabled = format.enabled,
                            label = {
                                Text(
                                    if (format.enabled) format.label else "${format.label} · pronto"
                                )
                            }
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = if (spec.requiresSources) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (spec.requiresSources) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (spec.requiresSources) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FormatQuote,
                                contentDescription = null,
                                tint = if (spec.requiresSources) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "¿Requiere fuentes?",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (spec.requiresSources) {
                                    "Sí · citas y referencias"
                                } else {
                                    "No · sin citas"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (spec.requiresSources) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Switch(
                            checked = spec.requiresSources,
                            onCheckedChange = { onSpecChange(spec.copy(requiresSources = it)) },
                            thumbContent = if (spec.requiresSources) {
                                {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                }

                SpecSectionTitle("Base del diseño")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DesignBase.entries.forEach { base ->
                        FilterChip(
                            selected = spec.designBase == base,
                            onClick = { onSpecChange(spec.copy(designBase = base)) },
                            label = { Text(base.label) }
                        )
                    }
                }

                SpecSectionTitle("Datos de portada")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpecField("Título", spec.title) { onSpecChange(spec.copy(title = it)) }
                        SpecField("Subtítulo", spec.subtitle) {
                            onSpecChange(spec.copy(subtitle = it))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpecField(
                                label = "Tipo de trabajo",
                                value = spec.workType,
                                modifier = Modifier.weight(1.2f)
                            ) { onSpecChange(spec.copy(workType = it)) }
                            SpecField(
                                label = "Curso",
                                value = spec.course,
                                modifier = Modifier.weight(0.8f)
                            ) { onSpecChange(spec.copy(course = it)) }
                        }
                        SpecField("Docente", spec.teacher) { onSpecChange(spec.copy(teacher = it)) }
                        SpecField("Estudiante(s)", spec.students) {
                            onSpecChange(spec.copy(students = it))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpecField(
                                label = "Periodo",
                                value = spec.period,
                                modifier = Modifier.weight(0.8f)
                            ) { onSpecChange(spec.copy(period = it)) }
                            SpecField(
                                label = "Fecha",
                                value = spec.date,
                                modifier = Modifier.weight(1.2f)
                            ) { onSpecChange(spec.copy(date = it)) }
                        }
                        SpecField("Lugar", spec.place) { onSpecChange(spec.copy(place = it)) }
                    }
                }

                SpecSectionTitle("Estructura")
                spec.sections.forEachIndexed { index, section ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(22.dp)
                        )
                        Text(
                            text = section,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                onSpecChange(
                                    spec.copy(
                                        sections = spec.sections.toMutableList().also {
                                            it.removeAt(index)
                                        }
                                    )
                                )
                            }
                        ) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = "Quitar sección",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newSection,
                        onValueChange = { newSection = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        placeholder = { Text("Nueva sección") }
                    )
                    IconButton(
                        onClick = {
                            val section = newSection.trim()
                            if (section.isNotEmpty()) {
                                onSpecChange(spec.copy(sections = spec.sections + section))
                                newSection = ""
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Agregar sección")
                    }
                }

                SpecSectionTitle("Detalles")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkLength.entries.forEach { length ->
                        FilterChip(
                            selected = spec.length == length,
                            onClick = { onSpecChange(spec.copy(length = length)) },
                            label = { Text(length.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkTone.entries.forEach { tone ->
                        FilterChip(
                            selected = spec.tone == tone,
                            onClick = { onSpecChange(spec.copy(tone = tone)) },
                            label = { Text(tone.label) }
                        )
                    }
                }
                SpecField("Nombre del archivo", spec.fileName) {
                    onSpecChange(spec.copy(fileName = it))
                }

                SpecSectionTitle("Fuentes adjuntas")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    spec.sources.forEach { source ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = source,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Se enviarán la consigna y la rúbrica de la tarea.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onAutocomplete,
                    enabled = autocompleteEnabled && !autocompleteLoading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                ) {
                    if (autocompleteLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (autocompleteLoading) "Generando..." else "Autocompletar con IA"
                    )
                }
                Text(
                    text = if (autocompleteEnabled) {
                        "La IA completará la ficha con la consigna."
                    } else {
                        "Configura el servidor en Ajustes para usar la IA."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Aplicar guarda los ajustes · Desarrollar genera el documento",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onApply,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Aplicar")
                    }
                    Button(
                        onClick = onDevelop,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small,
                        enabled = spec.title.isNotBlank() && spec.sections.isNotEmpty()
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Desarrollar")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun SpecField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        textStyle = MaterialTheme.typography.bodyMedium
    )
}

@Composable
private fun QuickActionChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.88f),
            shape = MaterialTheme.shapes.medium,
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            contentColor = if (isUser) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            border = if (isUser) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            }
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun GeneratedPdfCard(
    file: File,
    enabled: Boolean,
    onPreview: () -> Unit,
    onAttach: () -> Unit,
    onComplete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Documento generado",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPreview,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("Ver PDF")
                }
                Button(
                    onClick = onAttach,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    enabled = enabled
                ) {
                    Text("Adjuntar")
                }
            }
            TextButton(
                onClick = onComplete,
                enabled = enabled,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Marcar terminada")
            }
        }
    }
}

@Composable
private fun PlanPreview() {
    val items = listOf(
        "Requisitos de la consigna" to true,
        "Cronograma desde la fecha de entrega" to true,
        "Checklist de entregables" to false,
        "Preguntas para el docente" to false
    )
    val done = items.count { it.second }
    val total = items.size
    val progress = done.toFloat() / total

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Vista previa del plan",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "$done de $total",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )

            items.forEach { (label, isDone) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isDone) {
                            Icons.Outlined.CheckCircle
                        } else {
                            Icons.Outlined.Circle
                        },
                        contentDescription = null,
                        tint = if (isDone) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            OutlinedButton(
                onClick = { },
                enabled = false,
                shape = MaterialTheme.shapes.small
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Exportar .md")
            }

            Text(
                text = if (done == total) {
                    "Listo para exportar."
                } else {
                    "La exportación se habilita cuando el plan esté completo."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
