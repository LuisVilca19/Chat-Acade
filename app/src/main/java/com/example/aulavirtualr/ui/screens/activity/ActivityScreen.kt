package com.example.aulavirtualr.ui.screens.activity

import com.example.aulavirtualr.data.LoadTrace
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState

import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import kotlinx.coroutines.ensureActive
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.ActivityDetail
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.RepositoryFile
import com.example.aulavirtualr.data.model.Resource
import com.example.aulavirtualr.data.model.TaskAttachment
import com.example.aulavirtualr.data.model.TaskAttachments
import com.example.aulavirtualr.ui.components.ConfettiOverlay
import com.example.aulavirtualr.ui.components.EmptyState
import com.example.aulavirtualr.ui.components.StatusChip
import com.example.aulavirtualr.ui.util.formatDueDate
import com.example.aulavirtualr.ui.util.htmlToPlainText
import com.example.aulavirtualr.ui.util.icon
import com.example.aulavirtualr.ui.util.uploadPickedFile
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    courseId: String,
    activityId: Int,
    previewTitle: String,
    resolveDue: String,
    onBack: () -> Unit
) {
    val repository = RepositoryProvider.repository
    var detail by remember { mutableStateOf<ActivityDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val listState = rememberLazyListState()

    val online by RepositoryProvider.online.collectAsState()
    var resourcesPending by remember { mutableStateOf(false) }
    var resourceFailure by remember { mutableStateOf(false) }
    var savedOnly by remember { mutableStateOf(false) }
    var taskAttachments by remember { mutableStateOf<TaskAttachments?>(null) }
    var attachmentsLoading by remember { mutableStateOf(false) }
    var attachmentsError by remember { mutableStateOf<String?>(null) }
    var repositoryFiles by remember { mutableStateOf<List<RepositoryFile>>(emptyList()) }
    var repositoryLoading by remember { mutableStateOf(false) }
    var repositoryError by remember { mutableStateOf<String?>(null) }
    var uploadingNewFile by remember { mutableStateOf(false) }
    var uploadMessage by remember { mutableStateOf<String?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var repositoryQuery by remember { mutableStateOf("") }
    var showRepositoryPicker by remember { mutableStateOf(false) }
    var selectedFileIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var showSubmitConfirmation by remember { mutableStateOf(false) }
    var showCloseConfirmation by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<TaskAttachment?>(null) }
    var previewAttachment by remember { mutableStateOf<TaskAttachment?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var showConfetti by remember { mutableStateOf(false) }

    val newFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            uploadingNewFile = true
            uploadMessage = null
            uploadError = null
            try {
                val file = uploadPickedFile(
                    context = context,
                    uri = uri,
                    repository = repository,
                    existingIds = repositoryFiles.map { it.id }.toSet()
                )
                repositoryFiles = (listOf(file) + repositoryFiles)
                    .distinctBy { it.id }
                selectedFileIds = selectedFileIds + file.id
                repositoryError = null
                uploadMessage = "Subido y seleccionado: ${file.name}"
            } catch (exception: Exception) {
                uploadError = exception.message ?: "No se pudo subir el archivo."
            } finally {
                uploadingNewFile = false
            }
        }
    }

    fun applyTaskAttachments(current: TaskAttachments) {
        taskAttachments = current
        val activity = detail?.activity ?: return
        val checked = when {
            current.attachments.isNotEmpty() || current.isClosed -> ActivityStatus.COMPLETO
            activity.status == ActivityStatus.COMPLETO -> ActivityStatus.NO_ENTREGADO
            else -> activity.status
        }
        detail = detail?.copy(activity = activity.copy(status = checked))
        repository.cacheActivityStatus(activity.id, checked, activity.courseId, activity.title, activity.dueDate)
        RepositoryProvider.dashboard.updateActivityStatus(activity.id, checked, activity.courseId, activity.title, activity.dueDate)
    }

    fun refreshAttachments() {
        val activity = detail?.activity ?: return
        attachmentsLoading = true
        attachmentsError = null
        scope.launch {
            try {
                applyTaskAttachments(repository.getTaskAttachments(activity.id))
            } catch (exception: Exception) {
                attachmentsError = exception.message
                    ?: "No se pudo cargar el estado de la entrega."
            } finally {
                attachmentsLoading = false
            }
        }
    }

    fun openRepositoryPicker() {
        showRepositoryPicker = true
        selectedFileIds = emptySet()
        repositoryLoading = true
        repositoryError = null
        uploadMessage = null
        uploadError = null
        repositoryQuery = ""
        scope.launch {
            try {
                repositoryFiles = repository.getRepositoryFiles()
            } catch (exception: Exception) {
                repositoryError = exception.message
                    ?: "No se pudieron cargar los archivos de Mis Recursos."
            } finally {
                repositoryLoading = false
            }
        }
    }

    fun submitSelectedFiles() {
        val activity = detail?.activity ?: return
        val files = repositoryFiles.filter { it.id in selectedFileIds }
        if (files.isEmpty()) {
            actionError = "Selecciona al menos un archivo."
            return
        }
        showSubmitConfirmation = true
    }

    fun confirmSubmit() {
        val activity = detail?.activity ?: return
        val files = repositoryFiles.filter { it.id in selectedFileIds }
        if (files.isEmpty()) return
        if (submitting) return
        showSubmitConfirmation = false
        submitting = true
        scope.launch {
            actionError = null
            actionMessage = null
            try {
                val result = repository.respondActivity(
                    activityId = activity.id,
                    files = files,
                    groupId = detail?.groupId ?: 0
                )
                if (!result.success) {
                    throw IllegalStateException(
                        result.message ?: "No se pudo registrar la entrega."
                    )
                }

                var verified: TaskAttachments? = null
                for (attempt in 0 until 6) {
                    val current = repository.getTaskAttachments(activity.id)
                    val found = current.attachments.any { attachment ->
                        files.any { file ->
                            attachment.fileId == file.id.toString() ||
                                attachment.name.equals(file.name, ignoreCase = true)
                        }
                    }
                    if (found) {
                        verified = current
                        break
                    }
                    delay(1_000)
                }

                if (verified == null) {
                    throw IllegalStateException(
                        "El servidor respondió, pero no se pudo confirmar el archivo. " +
                            "Revisa el aula antes de volver a intentarlo."
                    )
                }

                taskAttachments = verified
                val deliveredActivity = activity.copy(status = ActivityStatus.COMPLETO)
                detail = detail?.copy(activity = deliveredActivity)
                repository.cacheActivityStatus(
                    activityId = activity.id,
                    status = ActivityStatus.COMPLETO,
                    courseId = activity.courseId,
                    title = activity.title,
                    dueDate = activity.dueDate
                )
                RepositoryProvider.dashboard.updateActivityStatus(
                    activityId = activity.id,
                    status = ActivityStatus.COMPLETO,
                    courseId = activity.courseId,
                    title = activity.title,
                    dueDate = activity.dueDate
                )
                showRepositoryPicker = false
                selectedFileIds = emptySet()
                actionMessage = result.message ?: "Entrega registrada."
                showConfetti = true
            } catch (exception: Exception) {
                showRepositoryPicker = false
                actionError = exception.message ?: "No se pudo registrar la entrega."
            } finally {
                submitting = false
            }
        }
    }

    fun confirmClose() {
        val activity = detail?.activity ?: return
        if (submitting) return
        showCloseConfirmation = false
        submitting = true
        scope.launch {
            actionError = null
            actionMessage = null
            try {
                val result = repository.updateTaskClosure(
                    activityId = activity.id,
                    close = true,
                    groupId = detail?.groupId ?: 0
                )
                if (!result.success) {
                    throw IllegalStateException(
                        result.message ?: "No se pudo marcar la tarea como completada."
                    )
                }

                var verified: TaskAttachments? = null
                for (attempt in 0 until 6) {
                    val current = repository.getTaskAttachments(activity.id)
                    if (current.isClosed) {
                        verified = current
                        break
                    }
                    delay(1_000)
                }

                if (verified == null) {
                    throw IllegalStateException(
                        "El servidor respondió, pero no se pudo confirmar el cierre."
                    )
                }

                taskAttachments = verified
                val closedActivity = activity.copy(status = ActivityStatus.COMPLETO)
                detail = detail?.copy(activity = closedActivity)
                repository.cacheActivityStatus(
                    activityId = activity.id,
                    status = ActivityStatus.COMPLETO,
                    courseId = activity.courseId,
                    title = activity.title,
                    dueDate = activity.dueDate
                )
                RepositoryProvider.dashboard.updateActivityStatus(
                    activityId = activity.id,
                    status = ActivityStatus.COMPLETO,
                    courseId = activity.courseId,
                    title = activity.title,
                    dueDate = activity.dueDate
                )
                actionMessage = result.message ?: "Tarea marcada como completada."
            } catch (exception: Exception) {
                actionError = exception.message
                    ?: "No se pudo marcar la tarea como completada."
            } finally {
                submitting = false
            }
        }
    }

    fun confirmRemove(attachment: TaskAttachment) {
        pendingRemove = null
        scope.launch {
            submitting = true
            actionError = null
            actionMessage = null
            try {
                val snapshot = repository.getTaskAttachments(attachment.activityId)
                check(!snapshot.isClosed && snapshot.attachments.any { it.attachmentId == attachment.attachmentId }) {
                    "La entrega cambió. Actualiza la vista."
                }
                val result = repository.deleteTaskFile(attachment.attachmentId)
                if (!result.success) {
                    throw IllegalStateException(
                        result.message ?: "No se pudo quitar el archivo de la tarea."
                    )
                }

                var verified: TaskAttachments? = null
                for (attempt in 0 until 6) {
                    val current = repository.getTaskAttachments(attachment.activityId)
                    val stillThere = current.attachments.any {
                        it.attachmentId == attachment.attachmentId
                    }
                    if (!stillThere) {
                        verified = current
                        break
                    }
                    delay(1_000)
                }

                if (verified == null) {
                    throw IllegalStateException(
                        "El servidor respondió, pero el archivo sigue apareciendo en la tarea."
                    )
                }

                taskAttachments = verified
                if (verified.attachments.isEmpty()) {
                    val activity = detail?.activity
                    if (activity != null) {
                        val reverted = activity.copy(status = ActivityStatus.PENDIENTE)
                        detail = detail?.copy(activity = reverted)
                        repository.cacheActivityStatus(
                            activityId = activity.id,
                            status = ActivityStatus.PENDIENTE,
                            courseId = activity.courseId,
                            title = activity.title,
                            dueDate = activity.dueDate
                        )
                        RepositoryProvider.dashboard.updateActivityStatus(
                            activityId = activity.id,
                            status = ActivityStatus.PENDIENTE,
                            courseId = activity.courseId,
                            title = activity.title,
                            dueDate = activity.dueDate
                        )
                    }
                }
                actionMessage = result.message ?: "Archivo quitado de la tarea."
            } catch (exception: Exception) {
                actionError = exception.message
                    ?: "No se pudo quitar el archivo de la tarea."
            } finally {
                submitting = false
            }
        }
    }

    LaunchedEffect(detail?.activity?.id, detail?.activity?.type, online) {
        if (!online) {
            attachmentsLoading = false
            attachmentsError = "Sin conexión. Entrega sin verificar."
            return@LaunchedEffect
        }
        val activity = detail?.activity ?: return@LaunchedEffect
        if (activity.type != ActivityType.TAREA) return@LaunchedEffect
        attachmentsLoading = true
        attachmentsError = null
        try {
            applyTaskAttachments(repository.getTaskAttachments(activity.id))
        } catch (exception: Exception) {
            attachmentsError = exception.message
                ?: "No se pudo cargar el estado de la entrega."
        } finally {
            attachmentsLoading = false
        }
    }

    LoadTrace.Frame("tap")
    if (detail != null) LoadTrace.Frame("detail")
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(courseId, activityId, previewTitle, resolveDue, attempt, online) {
        loading = true
        error = null
        resourceFailure = false
        try {
            // Los identificadores del calendario pueden diferir de los del curso.
            val resolved = if (resolveDue.isNotBlank()) {
                repository.resolveActivityId(courseId, previewTitle, java.time.LocalDateTime.parse(resolveDue))
            } else activityId
            if (resolved == null) {
                error = "No se encontró la actividad en el curso. Inténtalo de nuevo."
                return@LaunchedEffect
            }
            val cache = RepositoryProvider.local
            val slot = "detail/$courseId/$resolved"
            val stored = cache?.local<ActivityDetail>(slot)
            if (stored != null && detail == null) {
                detail = stored
                savedOnly = true
            }
            val real = repository as? com.example.aulavirtualr.data.repository.SigeunAulaRepository
            val loaded = real?.getHeader(courseId, resolved) ?: repository.getActivityDetail(courseId, resolved)
            coroutineContext.ensureActive()
            savedOnly = !online || cache?.failures?.value?.contains(slot) == true
            if (loaded == null) error = "La actividad no está disponible en este momento."
            if (loaded != null) {
                val verified = taskAttachments?.let { detail?.activity?.status }
                detail = if (verified != null) loaded.copy(activity = loaded.activity.copy(status = verified)) else loaded
                if (real != null && loaded.resources.isEmpty()) {
                    resourcesPending = true
                    val resourceSlot = "resources/$courseId/$resolved"
                    cache?.local<List<Resource>>(resourceSlot)?.let { detail = detail?.copy(resources = it) }
                    val files = real.additionalResources(courseId, resolved)
                    detail = detail?.copy(resources = files)
                    if (cache?.failures?.value?.contains(resourceSlot) == true) savedOnly = true
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            resourceFailure = resourcesPending
            error = "Comprueba tu conexión y vuelve a intentarlo."
        } finally {
            resourcesPending = false
            loading = false
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Text(
                        text = detail?.activity?.type?.label ?: "Actividad",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            val current = detail
            when {
            loading && current == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text(previewTitle.ifBlank { "Actividad" }, style = MaterialTheme.typography.titleLarge)
                        if (resolveDue.isNotBlank()) Text(java.time.LocalDateTime.parse(resolveDue)
                            .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm")))
                        androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        listOf("Tu trabajo", "Instrucciones", "Recursos").forEach { label ->
                            Text(label, style = MaterialTheme.typography.titleMedium)
                            repeat(if (label == "Instrucciones") 3 else 1) { line ->
                                Box(Modifier.fillMaxWidth(1f - line * .16f).height(16.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small))
                            }
                        }
                    }
                }
            }

            error != null && current == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyState(
                            icon = Icons.Outlined.Warning,
                            title = "No se pudo cargar la actividad",
                            message = error
                        )
                        TextButton(onClick = { attempt++ }) { Text("Reintentar") }
                    }
                }
            }

            current == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        icon = Icons.Outlined.Warning,
                        title = "Actividad no encontrada",
                        message = "No se encontró la actividad solicitada."
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (savedOnly || !online || error != null) item {
                        Text(if (!online) "Sin conexión · Copia guardada" else "Mostrando la copia guardada",
                            style = MaterialTheme.typography.labelMedium)
                    }
                    item { ActivityHeader(current) }

                    if (current.activity.type == ActivityType.TAREA) {
                        item {
                            TaskWorkCard(
                                attachments = taskAttachments,
                                loading = attachmentsLoading,
                                error = attachmentsError,
                                actionMessage = actionMessage,
                                actionError = actionError,
                                submitting = submitting || !online || attachmentsLoading || attachmentsError != null || taskAttachments == null,
                                onAttach = { openRepositoryPicker() },
                                onMarkComplete = { showCloseConfirmation = true },
                                onRemove = { pendingRemove = it },
                                onPreview = { previewAttachment = it },
                                onRetry = { refreshAttachments() }
                            )
                        }
                    }

                    item { Box(Modifier.animateContentSize()) { InstructionsCard(current.descriptionHtml) } }

                    if (resourcesPending && current.resources.isEmpty()) item {
                        androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (resourceFailure) item {
                        Text("Recursos sin actualizar")
                        TextButton(enabled = online, onClick = { attempt++ }) { Text("Reintentar") }
                    }
                    if (current.resources.isNotEmpty()) {
                        item {
                            ResourcesCard(
                                resources = current.resources,
                                onOpen = { resource ->
                                    val url = "https://sigeun.unam.edu.pe/storage/${resource.address}"
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        )
                                    } catch (_: ActivityNotFoundException) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "No se pudo abrir el archivo."
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }

                    item { AiCard() }
                }
            }
        }
        ConfettiOverlay(
            visible = showConfetti,
            onFinished = { showConfetti = false },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        }
    }

    if (showRepositoryPicker) {
        AlertDialog(
            onDismissRequest = {
                if (!submitting) showRepositoryPicker = false
            },
            title = { Text("Mis Recursos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Puedes subir uno nuevo ahora mismo o elegir uno ya existente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { newFilePicker.launch(arrayOf("*/*")) },
                        enabled = online && !uploadingNewFile && !submitting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (uploadingNewFile) "Subiendo..." else "Subir archivo nuevo"
                        )
                    }
                    if (uploadingNewFile) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Subiendo y verificando en Mis Recursos...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    uploadMessage?.let { success ->
                        Text(
                            text = success,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    uploadError?.let { failure ->
                        Text(
                            text = failure,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    when {
                        repositoryLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        repositoryError != null -> {
                            Text(
                                text = repositoryError.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                            TextButton(onClick = { openRepositoryPicker() }) {
                                Text("Reintentar")
                            }
                        }

                        repositoryFiles.isEmpty() -> {
                            Text(
                                text = "No tienes archivos en Mis Recursos. " +
                                    "Primero sube uno desde Inicio → Mis Recursos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        else -> {
                            val filteredFiles = if (repositoryQuery.isBlank()) {
                                repositoryFiles
                            } else {
                                repositoryFiles.filter {
                                    it.name.contains(repositoryQuery, ignoreCase = true)
                                }
                            }
                            OutlinedTextField(
                                value = repositoryQuery,
                                onValueChange = { repositoryQuery = it },
                                label = { Text("Buscar archivo") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = null
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (filteredFiles.isEmpty()) {
                                Text(
                                    text = "No hay archivos que coincidan con “$repositoryQuery”.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                LazyColumn(modifier = Modifier.height(360.dp)) {
                                    items(filteredFiles, key = { it.id }) { file ->
                                        val selected = file.id in selectedFileIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedFileIds = if (selected) {
                                                        selectedFileIds - file.id
                                                    } else {
                                                        selectedFileIds + file.id
                                                    }
                                                }
                                                .padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = selected,
                                                onCheckedChange = { checked ->
                                                    selectedFileIds = if (checked) {
                                                        selectedFileIds + file.id
                                                    } else {
                                                        selectedFileIds - file.id
                                                    }
                                                }
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = file.name,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${file.type.uppercase(Locale.getDefault())} · " +
                                                        String.format(
                                                            Locale.getDefault(),
                                                            "%.0f KB",
                                                            file.sizeKb
                                                        ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (selectedFileIds.isNotEmpty()) {
                        Text(
                            text = "${selectedFileIds.size} archivo(s) seleccionado(s).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { submitSelectedFiles() },
                    enabled = online && selectedFileIds.isNotEmpty() &&
                        !repositoryLoading &&
                        !submitting
                ) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!submitting) showRepositoryPicker = false },
                    enabled = !submitting
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showSubmitConfirmation) {
        AlertDialog(
            onDismissRequest = {
                if (!submitting) showSubmitConfirmation = false
            },
            title = { Text("Confirmar entrega") },
            text = {
                Text(
                    "Se adjuntarán ${selectedFileIds.size} archivo(s) y se registrará " +
                        "la entrega. Esto equivale a pulsar “Añadir” en el aula. " +
                        "¿Continuar?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { confirmSubmit() },
                    enabled = !submitting
                ) {
                    Text("Añadir y entregar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!submitting) showSubmitConfirmation = false },
                    enabled = !submitting
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showCloseConfirmation) {
        AlertDialog(
            onDismissRequest = {
                if (!submitting) showCloseConfirmation = false
            },
            title = { Text("Marcar como completada") },
            text = {
                Text(
                    "Esto marcará la tarea como completada. El aula puede impedir " +
                        "cambios posteriores. ¿Continuar?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { confirmClose() },
                    enabled = !submitting
                ) {
                    Text("Marcar completada")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!submitting) showCloseConfirmation = false },
                    enabled = !submitting
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    previewAttachment?.let { attachment ->
        PdfPreviewDialog(
            fileName = attachment.name,
            address = attachment.address,
            onDismiss = { previewAttachment = null }
        )
    }

    pendingRemove?.let { attachment ->
        AlertDialog(
            onDismissRequest = {
                if (!submitting) pendingRemove = null
            },
            title = { Text("Quitar archivo") },
            text = {
                Text(
                    "Se quitará “${attachment.name}” de la tarea. " +
                        "El archivo seguirá en Mis Recursos. ¿Continuar?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { confirmRemove(attachment) },
                    enabled = !submitting
                ) {
                    Text("Quitar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!submitting) pendingRemove = null },
                    enabled = !submitting
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun TaskWorkCard(
    attachments: TaskAttachments?,
    loading: Boolean,
    error: String?,
    actionMessage: String?,
    actionError: String?,
    submitting: Boolean,
    onAttach: () -> Unit,
    onMarkComplete: () -> Unit,
    onRemove: (TaskAttachment) -> Unit,
    onPreview: (TaskAttachment) -> Unit,
    onRetry: () -> Unit
) {
    val files = attachments?.attachments.orEmpty()
    val closed = attachments?.isClosed == true

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Tu Trabajo",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            when {
                loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Revisando entrega...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                error != null -> {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(onClick = onRetry) {
                        Text("Reintentar")
                    }
                }

                files.isEmpty() -> {
                    Text(
                        text = "Aún no has adjuntado archivos a esta tarea.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    files.forEach { attachment ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attachment.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                attachment.evaluatedAt?.let { date ->
                                    Text(
                                        text = date.formatDueDate(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (attachment.name.contains(".pdf", ignoreCase = true) ||
                                attachment.address.contains(".pdf", ignoreCase = true)
                            ) {
                                TextButton(
                                    onClick = { onPreview(attachment) },
                                    enabled = !submitting
                                ) {
                                    Text("Ver")
                                }
                            }
                            if (!closed) {
                                TextButton(
                                    onClick = { onRemove(attachment) },
                                    enabled = !submitting
                                ) {
                                    Text("Quitar")
                                }
                            }
                        }
                    }
                }
            }

            if (actionMessage != null) {
                Text(
                    text = actionMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (actionError != null) {
                Text(
                    text = actionError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (!loading && error == null) {
                if (closed) {
                    Text(
                        text = "Tarea marcada como completada. Si necesitas cambiarla, hazlo desde el aula.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    OutlinedButton(
                        onClick = onAttach,
                        enabled = !submitting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Adjuntar desde Mis Recursos")
                    }
                    if (files.isNotEmpty()) {
                        Button(
                            onClick = onMarkComplete,
                            enabled = !submitting,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Marcar como tarea completada")
                        }
                    }
                }
                if (!closed) {
                    Text(
                        text = if (files.isNotEmpty()) {
                            "La entrega ya está registrada; el cierre es un paso aparte."
                        } else {
                            "Añadir un archivo registra la entrega. No es una vista previa."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityHeader(detail: ActivityDetail) {
    val activity = detail.activity
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = activity.type.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = activity.type.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                StatusChip(activity.status)
            }

            Text(
                text = activity.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Entrega: ${activity.dueDate?.formatDueDate() ?: "Sin fecha"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            activity.publishedAt?.let { published ->
                Text(
                    text = "Publicado: ${published.formatDueDate()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InstructionsCard(descriptionHtml: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Instrucciones",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = descriptionHtml.htmlToPlainText().ifBlank { "Sin instrucciones registradas." },
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
private fun ResourcesCard(
    resources: List<Resource>,
    onOpen: (Resource) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Recursos",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            resources.forEach { resource ->
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = resource.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${resource.type.uppercase(Locale.getDefault())} · ${
                                String.format(Locale.getDefault(), "%.1f", resource.sizeKb)
                            } KB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(enabled = RepositoryProvider.online.collectAsState().value, onClick = { onOpen(resource) }) {
                        Text("Abrir")
                    }
                }
            }
        }
    }
}

@Composable
private fun AiCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Asistente IA",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = "Analiza la consigna, extrae requisitos y propone un esquema de trabajo. Se activará al configurar el backend.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Button(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Analizar con IA")
            }
        }
    }
}
