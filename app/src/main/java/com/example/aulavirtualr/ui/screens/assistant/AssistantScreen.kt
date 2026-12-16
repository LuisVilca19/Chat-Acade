package com.example.aulavirtualr.ui.screens.assistant

import com.example.aulavirtualr.ui.navigation.ModeSelector
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.WorkspaceStage
import com.example.aulavirtualr.ui.components.AssistantBackgroundLottie
import com.example.aulavirtualr.ui.components.ConfettiOverlay
import com.example.aulavirtualr.ui.screens.activity.PdfPreviewDialog
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDateTime

private enum class WorkspacePanel { NONE, THREADS, SPEC }

@Composable
fun AssistantScreen(
    onOpenAula: () -> Unit,
    onOpenCalendar: () -> Unit,
    requestedTask: Activity?,
    onConsumed: () -> Unit,
    onOpenSpaces: () -> Unit,
    onOpenTask: (Activity) -> Unit
) {
    val viewModel: AssistantViewModel = viewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var panel by rememberSaveable { mutableStateOf(WorkspacePanel.NONE) }
    var composerText by rememberSaveable { mutableStateOf("") }
    var consignaExpanded by rememberSaveable { mutableStateOf(false) }
    var planExpanded by rememberSaveable { mutableStateOf(false) }
    var showTaskPicker by rememberSaveable { mutableStateOf(false) }
    var showAttachSheet by rememberSaveable { mutableStateOf(false) }
    var showPdfPreview by rememberSaveable { mutableStateOf(false) }
    var confirmAttach by rememberSaveable { mutableStateOf(false) }
    var confirmComplete by rememberSaveable { mutableStateOf(false) }
    var attachUnderstood by rememberSaveable { mutableStateOf(false) }
    var completeUnderstood by rememberSaveable { mutableStateOf(false) }
    var showConfetti by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { RepositoryProvider.dashboard.refresh() }
    LaunchedEffect(Unit) {
        viewModel.noticeFlow.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(Unit) {
        viewModel.restoredFlow.collect { text ->
            composerText = text
            panel = WorkspacePanel.NONE
        }
    }
    LaunchedEffect(Unit) {
        viewModel.celebrationFlow.collect { showConfetti = true }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSettings()
    }

    val now = LocalDateTime.now()
    val pendingTasks = dashboard.activities
        .filter { it.type == ActivityType.TAREA && it.status != ActivityStatus.COMPLETO }
        .filter { it.dueDate?.isAfter(now) == true }
        .sortedBy { it.dueDate }
    val defaultTask = pendingTasks.firstOrNull()
    val defaultCourse = dashboard.courses.firstOrNull { it.id == defaultTask?.courseId }
    val courseLabels = dashboard.courses.associate { it.id to it.code }

    LaunchedEffect(requestedTask, defaultTask?.id, defaultCourse?.id) {
        if (requestedTask != null) {
            viewModel.resumeTask(requestedTask, dashboard.courses.firstOrNull { it.id == requestedTask.courseId })
            onConsumed()
            return@LaunchedEffect
        }
        if (defaultTask != null && defaultCourse != null) {
            viewModel.bindDefaultTask(defaultTask, defaultCourse)
        }
    }

    LaunchedEffect(state.workspaceId) {
        composerText = ""
        consignaExpanded = false
    }
    LaunchedEffect(
        state.plan.size,
        state.workspaceId,
        state.activeQuestion?.id,
        state.stage,
        state.working
    ) {
        planExpanded = false
    }

    val pdfFile = remember(state.pdfPath) {
        state.pdfPath?.let { path -> File(path).takeIf { it.exists() } }
    }

    fun notify(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun submit() {
        if (!RepositoryProvider.online.value) { notify("Sin conexión"); return }
        val text = composerText.trim()
        if (text.isEmpty()) return
        if (!state.task.attached) {
            showTaskPicker = true
            return
        }
        if (!state.serverReady) {
            notify("Configura el servidor en Ajustes.")
            return
        }
        composerText = ""
        viewModel.send(text)
    }

    fun pickTask(activity: Activity) {
        val course = dashboard.courses.firstOrNull { it.id == activity.courseId }
        viewModel.bindTask(activity, course)
    }

    BackHandler(
        enabled = panel != WorkspacePanel.NONE ||
            showAttachSheet || showTaskPicker || showPdfPreview
    ) {
        when {
            panel != WorkspacePanel.NONE -> panel = WorkspacePanel.NONE
            showAttachSheet -> showAttachSheet = false
            showTaskPicker -> showTaskPicker = false
            showPdfPreview -> showPdfPreview = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AssistantTopBar(
                onOpenAula = onOpenAula,
                onOpenCalendar = onOpenCalendar,
                onOpenThreads = {
                    panel = if (panel == WorkspacePanel.THREADS) {
                        WorkspacePanel.NONE
                    } else {
                        WorkspacePanel.THREADS
                    }
                },
                onOpenSpec = {
                    panel = if (panel == WorkspacePanel.SPEC) {
                        WorkspacePanel.NONE
                    } else {
                        WorkspacePanel.SPEC
                    }
                }
            )

            AnimatedContent(
                targetState = state.hasConversation,
                transitionSpec = {
                    (
                        fadeIn(tween(280)) +
                            androidx.compose.animation.slideInVertically(tween(280)) { it / 14 }
                        ) togetherWith fadeOut(tween(160))
                },
                label = "assistantState"
            ) { hasConversation ->
                if (hasConversation) {
                    ConversationContent(
                        state = state,
                        pdfFile = pdfFile,
                        planExpanded = planExpanded,
                        onTogglePlan = { planExpanded = !planExpanded },
                        onDevelop = viewModel::develop,
                        consignaExpanded = consignaExpanded,
                        onToggleConsigna = { consignaExpanded = !consignaExpanded },
                        onAttachTask = { showTaskPicker = true },
                        onOpenTask = {
                            val taskId = state.task.taskId ?: return@ConversationContent
                            val activity = dashboard.activities.firstOrNull {
                                it.id == taskId && it.courseId == state.task.courseId
                            }
                            if (activity != null) onOpenTask(activity)
                        },
                        onAnswer = viewModel::answerQuestion,
                        onSkipQuestion = viewModel::skipQuestion,
                        onUndoPrompt = viewModel::undoLastPrompt,
                        onStop = viewModel::stop,
                        onPreviewPdf = { showPdfPreview = true },
                        onPlanningDone = viewModel::markPlanningDone,
                        onAttachPdf = {
                            attachUnderstood = false
                            confirmAttach = true
                        },
                        onComplete = {
                            completeUnderstood = false
                            confirmComplete = true
                        },
                        composerText = composerText,
                        onComposerChange = { composerText = it },
                        onSubmit = ::submit,
                        onPlus = { showAttachSheet = true },
                        onMic = {
                            Toast.makeText(
                                context,
                                "Próximamente: dictado por voz",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                } else {
                    EmptyContent(
                        state = state,
                        composerText = composerText,
                        onComposerChange = { composerText = it },
                        onSubmit = ::submit,
                        onPlus = { showAttachSheet = true },
                        onMic = {
                            Toast.makeText(
                                context,
                                "Próximamente: dictado por voz",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onAnalyze = {
                            if (state.task.attached) {
                                viewModel.send(
                                    "Analiza la consigna y propón el plan del informe."
                                )
                            } else {
                                showTaskPicker = true
                            }
                        },
                        onAttachProject = { showTaskPicker = true }
                    )
                }
            }
        }

        ThreadsPanelOverlay(
            visible = panel == WorkspacePanel.THREADS,
            state = state,
            onClose = { panel = WorkspacePanel.NONE },
            onNewThread = {
                panel = WorkspacePanel.NONE
                viewModel.newThread()
            },
            onSelect = { threadId ->
                panel = WorkspacePanel.NONE
                viewModel.openThread(threadId)
            }
        )

        SpecPanelOverlay(
            visible = panel == WorkspacePanel.SPEC,
            spec = state.spec,
            serverReady = state.serverReady,
            busy = state.working,
            onChange = viewModel::saveSpec,
            onClose = { panel = WorkspacePanel.NONE },
            onDevelop = {
                panel = WorkspacePanel.NONE
                viewModel.develop()
            },
            onAutocomplete = {
                if (!state.task.attached) {
                    notify("Adjunta una tarea para usar la IA.")
                } else {
                    panel = WorkspacePanel.NONE
                    viewModel.send(
                        "Autocompleta la ficha con una estructura coherente para esta tarea."
                    )
                }
            }
        )

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
        )

        ConfettiOverlay(
            visible = showConfetti,
            onFinished = { showConfetti = false },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        if (showTaskPicker) {
            TaskPickerDialog(
                tasks = pendingTasks,
                courseLabels = courseLabels,
                onDismiss = { showTaskPicker = false },
                onSelect = { activity ->
                    showTaskPicker = false
                    pickTask(activity)
                },
                onOpenSpaces = {
                    showTaskPicker = false
                    onOpenSpaces()
                }
            )
        }

        if (showAttachSheet) {
            AttachmentSheet(
                onDismiss = { showAttachSheet = false },
                onPickTask = {
                    showAttachSheet = false
                    showTaskPicker = true
                },
                onShowConsigna = {
                    showAttachSheet = false
                    consignaExpanded = true
                },
                onComingSoon = {
                    showAttachSheet = false
                    notify("Próximamente")
                }
            )
        }

        if (confirmAttach && pdfFile != null) {
            AlertDialog(
                onDismissRequest = {
                    confirmAttach = false
                    attachUnderstood = false
                },
                title = { Text("Adjuntar PDF") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Se subirá ${pdfFile.name} a Mis Recursos y se adjuntará " +
                                "como entrega de la tarea. Es una acción real en SIGEUN."
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = attachUnderstood,
                                onCheckedChange = { attachUnderstood = it }
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Entiendo que se subirá y entregará el PDF en SIGEUN.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = RepositoryProvider.online.collectAsState().value && attachUnderstood && !state.working,
                        onClick = {
                            confirmAttach = false
                            attachUnderstood = false
                            viewModel.attachPdf()
                        }
                    ) {
                        Text("Adjuntar")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            confirmAttach = false
                            attachUnderstood = false
                        }
                    ) {
                        Text("Cancelar")
                    }
                }
            )
        }

        if (confirmComplete) {
            AlertDialog(
                onDismissRequest = {
                    confirmComplete = false
                    completeUnderstood = false
                },
                title = { Text("Marcar terminada") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "La tarea se cerrará como completada en SIGEUN. " +
                                "Esta acción no se puede deshacer desde Trazo."
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = completeUnderstood,
                                onCheckedChange = { completeUnderstood = it }
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Entiendo que se cerrará la tarea en SIGEUN.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = RepositoryProvider.online.collectAsState().value && completeUnderstood && !state.working,
                        onClick = {
                            confirmComplete = false
                            completeUnderstood = false
                            viewModel.markComplete()
                        }
                    ) {
                        Text("Marcar")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            confirmComplete = false
                            completeUnderstood = false
                        }
                    ) {
                        Text("Cancelar")
                    }
                }
            )
        }

        if (showPdfPreview && pdfFile != null) {
            PdfPreviewDialog(
                fileName = pdfFile.name,
                address = "",
                onDismiss = { showPdfPreview = false },
                localFile = pdfFile
            )
        }
    }
}

@Composable
private fun AssistantTopBar(
    onOpenAula: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenThreads: () -> Unit,
    onOpenSpec: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            ModeSelector(assistant = true, onSwitch = onOpenAula)
        }
        IconButton(onClick = onOpenCalendar) {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = "Calendario")
        }
        IconButton(onClick = onOpenSpec) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Ajustes",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun EmptyContent(
    state: AssistantUiState,
    composerText: String,
    onComposerChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onPlus: () -> Unit,
    onMic: () -> Unit,
    onAnalyze: () -> Unit,
    onAttachProject: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AssistantBackgroundLottie(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.92f)
                .aspectRatio(1f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.secondary,
                            MaterialTheme.colorScheme.tertiary
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = "¿Qué vamos a desarrollar?",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Convierte tu consigna en pasos concretos. " +
                "Avanza a tu ritmo y comparte tu plan.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(Modifier.height(26.dp))

        Composer(
            value = composerText,
            onValueChange = onComposerChange,
            onSend = onSubmit,
            onPlus = onPlus,
            onMic = onMic,
            working = state.working,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionPill(
                label = "Analizar consigna",
                icon = Icons.Outlined.AutoAwesome
            ) { onAnalyze() }
            ActionPill(
                label = if (state.task.attached) "Cambiar proyecto" else "Adjuntar proyecto",
                icon = Icons.Outlined.AttachFile
            ) { onAttachProject() }
        }

        if (state.task.attached) {
            Spacer(Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Text(
                    text = "Se usará: ${state.task.title}" +
                        state.task.courseLabel.takeIf { it.isNotBlank() }
                            ?.let { " · $it" }
                            .orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
    }
}

@Composable
private fun ActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        shape = RoundedCornerShape(50),
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            leadingIconContentColor = MaterialTheme.colorScheme.secondary
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    )
}

@Composable
private fun ConversationContent(
    state: AssistantUiState,
    pdfFile: File?,
    planExpanded: Boolean,
    onTogglePlan: () -> Unit,
    onDevelop: () -> Unit,
    consignaExpanded: Boolean,
    onToggleConsigna: () -> Unit,
    onAttachTask: () -> Unit,
    onOpenTask: () -> Unit,
    onAnswer: (String) -> Unit,
    onSkipQuestion: () -> Unit,
    onUndoPrompt: () -> Unit,
    onStop: () -> Unit,
    onPreviewPdf: () -> Unit,
    onPlanningDone: () -> Unit,
    onAttachPdf: () -> Unit,
    onComplete: () -> Unit,
    composerText: String,
    onComposerChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onPlus: () -> Unit,
    onMic: () -> Unit
) {
    val listState = rememberLazyListState()

    val undoableId = if (
        (state.working && !state.stoppable) ||
        state.stage == WorkspaceStage.PDF_READY ||
        state.stage == WorkspaceStage.DONE
    ) {
        null
    } else {
        state.messages
            .lastOrNull {
                it.role == com.example.aulavirtualr.data.model.MessageRole.USER &&
                    it.kind == com.example.aulavirtualr.data.model.MessageKind.TEXT
            }
            ?.id
    }

    LaunchedEffect(state.messages.size, state.working, pdfFile?.path) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ProjectCard(
            state = state,
            expanded = consignaExpanded,
            onToggleExpanded = onToggleConsigna,
            onAttachTask = onAttachTask,
            onOpenTask = onOpenTask,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                top = 12.dp,
                end = 16.dp,
                bottom = 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.messages, key = { it.id }) { message ->
                ChatBubble(
                    message = message,
                    canUndo = message.id == undoableId,
                    onUndo = onUndoPrompt
                )
            }

            if (state.working) {
                item(key = "working") {
                    WorkingRow(
                        label = state.workLabel,
                        stoppable = state.stoppable,
                        onStop = onStop
                    )
                }
            }

            if (pdfFile != null) {
                item(key = "pdf") {
                    PdfDocumentCard(
                        file = pdfFile,
                        canComplete = state.task.attached && !state.working && RepositoryProvider.online.collectAsState().value,
                        planningDone = state.stage == WorkspaceStage.DONE,
                        onPreview = onPreviewPdf,
                        onPlanningDone = onPlanningDone,
                        onAttach = onAttachPdf,
                        onComplete = onComplete
                    )
                }
            }

            item(key = "tail") { Spacer(Modifier.height(2.dp)) }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.activeQuestion?.let { question ->
                QuestionCard(
                    question = question,
                    index = state.questions.indexOf(question) + 1,
                    total = state.questions.size,
                    onAnswer = onAnswer,
                    onSkip = onSkipQuestion
                )
            }

            if (state.plan.isNotEmpty()) {
                if (!state.working && state.activeQuestion == null) {
                    androidx.compose.runtime.key(state.workspaceId) { FocusPlan(state) }
                }
                PlanCard(
                    steps = state.plan,
                    expanded = planExpanded,
                    canDevelop = RepositoryProvider.online.collectAsState().value && state.stage == WorkspaceStage.PLAN_READY &&
                        state.activeQuestion == null &&
                        !state.working,
                    working = state.working,
                    onToggle = onTogglePlan,
                    onDevelop = onDevelop
                )
            }

            Composer(
                value = composerText,
                onValueChange = onComposerChange,
                onSend = onSubmit,
                onPlus = onPlus,
                onMic = onMic,
                working = state.working,
                stoppable = state.stoppable,
                onStop = onStop,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun BoxScope.ThreadsPanelOverlay(
    visible: Boolean,
    state: AssistantUiState,
    onClose: () -> Unit,
    onNewThread: () -> Unit,
    onSelect: (String) -> Unit
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable { onClose() }
        )
    }

    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(tween(250)) { -it },
        exit = slideOutHorizontally(tween(200)) { -it },
        modifier = Modifier.align(Alignment.CenterStart)
    ) {
        ThreadsPanel(
            threads = state.threads,
            currentId = state.workspaceId,
            onClose = onClose,
            onNewThread = onNewThread,
            onSelect = onSelect
        )
    }
}

@Composable
private fun BoxScope.SpecPanelOverlay(
    visible: Boolean,
    spec: com.example.aulavirtualr.data.model.WorkSpec,
    serverReady: Boolean,
    busy: Boolean,
    onChange: (com.example.aulavirtualr.data.model.WorkSpec) -> Unit,
    onClose: () -> Unit,
    onDevelop: () -> Unit,
    onAutocomplete: () -> Unit
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable { onClose() }
        )
    }

    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(tween(250)) { it },
        exit = slideOutHorizontally(tween(200)) { it },
        modifier = Modifier.align(Alignment.CenterEnd)
    ) {
        SpecPanel(
            spec = spec,
            onSpecChange = onChange,
            onClose = onClose,
            onDevelop = onDevelop,
            onAutocomplete = onAutocomplete,
            autocompleteEnabled = serverReady && !busy,
            autocompleteLoading = busy
        )
    }
}
