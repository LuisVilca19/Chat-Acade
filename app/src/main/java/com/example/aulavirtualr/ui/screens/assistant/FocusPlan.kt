package com.example.aulavirtualr.ui.screens.assistant

import android.content.Intent
import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.local.db.TrazoDatabase
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.WorkspaceStage
import com.example.aulavirtualr.ui.components.ConfettiOverlay
import kotlinx.coroutines.delay

@Composable
fun taskStage(activity: Activity): String {
    val context = LocalContext.current
    val flow = remember { TrazoDatabase.get(context.applicationContext).assistantDao().observeWorkspaces() }
    val threads by flow.collectAsState(initial = emptyList())
    val thread = threads.filter { it.taskId == activity.id && it.taskCourseId == activity.courseId }
        .maxByOrNull { it.updatedAt }
    return WorkspaceStage.entries.find { it.name == thread?.stage && it != WorkspaceStage.EMPTY }
        ?.label ?: "Planificar"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FocusPlan(state: AssistantUiState) {
    val id = state.workspaceId ?: return
    val context = LocalContext.current
    val store = remember(id) { FocusStore(context, id) }
    val requirements = remember(store) { store.read("requirements") }
    val risks = remember(store) { store.read("risks") }
    val base = requirements.ifEmpty { state.spec.sections.map { "Desarrollar · $it" } }
    var extra by remember { mutableStateOf(store.read("extra")) }
    var done by remember { mutableStateOf(store.read("done").toSet()) }
    val steps = (base + extra).distinct()
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    if (steps.isEmpty()) return
    val next = steps.firstOrNull { it !in done }
    val count = steps.count { it in done }
    val progress by animateFloatAsState(count.toFloat() / steps.size, label = "Avance personal")
    var open by rememberSaveable { mutableStateOf(false) }
    var celebrate by remember { mutableStateOf(false) }
    var newStep by rememberSaveable { mutableStateOf("") }
    var elapsed by rememberSaveable { mutableLongStateOf(0L) }
    var start by rememberSaveable { mutableLongStateOf(-1L) }
    val colors = MaterialTheme.colorScheme

    Surface(onClick = { open = true }, shape = MaterialTheme.shapes.medium,
        color = colors.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mi plan de trabajo", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("$count / ${steps.size}   →", style = MaterialTheme.typography.labelLarge)
            }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                color = colors.secondary, trackColor = colors.onSecondaryContainer.copy(alpha = .12f))
            Text(next ?: "Plan completado · Revisar", maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall)
        }
    }
    if (!open) return
    editing?.let { old ->
        var draft by rememberSaveable(old) { mutableStateOf(old) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Editar paso propio") },
            text = { OutlinedTextField(draft, { draft = it.take(240) }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = draft.isNotBlank() && draft.trim() !in steps, onClick = {
                    extra = extra.map { if (it == old) draft.trim() else it }
                    store.write("extra", extra)
                    done = done - old
                    store.write("done", done.toList())
                    editing = null
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancelar") } }
        )
    }
    ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberModalBottomSheetState(true),
        containerColor = colors.surface) {
        Box {
            LazyColumn(Modifier.fillMaxWidth().imePadding(), contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(state.spec.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = {
                            val text = planMarkdown(state.spec.title, state.task.dueDateLabel, steps, done, risks)
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                            context.startActivity(Intent.createChooser(send, "Compartir plan"))
                        }) { Icon(Icons.Outlined.Share, "Compartir plan en Markdown") }
                    }
                    Text("Avance personal · $count de ${steps.size} · Sin cambios en SIGEUN",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                item {
                    Surface(shape = MaterialTheme.shapes.large, color = colors.secondaryContainer) {
                        Column(Modifier.fillMaxWidth().animateContentSize().padding(18.dp)) {
                            Text(if (next == null) "PLAN COMPLETADO" else "AHORA", style = MaterialTheme.typography.labelMedium)
                            AnimatedContent(next, transitionSpec = {
                                (fadeIn() + slideInVertically { it / 3 }) togetherWith
                                    (fadeOut() + slideOutVertically { -it / 3 })
                            }, label = "Siguiente paso") {
                                Text(it ?: "Revisa tu trabajo antes de entregarlo", style = MaterialTheme.typography.titleMedium)
                            }
                            FocusClock(start, elapsed) {
                                if (start < 0) start = SystemClock.elapsedRealtime()
                                else {
                                    elapsed += SystemClock.elapsedRealtime() - start
                                    start = -1
                                }
                            }
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = colors.secondary)
                        }
                    }
                }
                item {
                    Text(if (requirements.isEmpty()) "Pasos sugeridos según tu ficha" else "Requisitos y pasos",
                        style = MaterialTheme.typography.titleSmall)
                }
                itemsIndexed(steps, key = { _, step -> step }) { index, step ->
                    val checked = step in done
                    val tint by animateColorAsState(if (checked) colors.onSurfaceVariant else colors.onSurface, label = "Paso")
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox) {
                        done = if (it) done + step else done - step
                        store.write("done", done.toList())
                        if (it && steps.all { name -> name in done }) {
                            celebrate = true
                            if (start >= 0) elapsed += SystemClock.elapsedRealtime() - start
                            start = -1
                        }
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked, null)
                        Text("${index + 1}. $step", Modifier.weight(1f).padding(start = 12.dp), color = tint)
                        if (step !in base) {
                            IconButton(onClick = { editing = step }) {
                                Icon(Icons.Outlined.Edit, "Editar paso ${index + 1}")
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(newStep, { newStep = it.take(240) }, Modifier.fillMaxWidth(),
                        label = { Text("Añadir un paso propio") }, singleLine = true,
                        trailingIcon = {
                            TextButton(enabled = newStep.isNotBlank() && newStep.trim() !in steps, onClick = {
                                extra = extra + newStep.trim()
                                store.write("extra", extra)
                                newStep = ""
                            }) { Text("Añadir") }
                        })
                }
                if (risks.isNotEmpty()) item {
                    Text("Antes de entregar", style = MaterialTheme.typography.titleMedium)
                    risks.forEach { Text("• $it", Modifier.padding(vertical = 4.dp)) }
                }
                item { TextButton(onClick = { open = false }) { Text("Volver al asistente") } }
            }
            ConfettiOverlay(visible = celebrate, onFinished = { celebrate = false }, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
private fun FocusClock(start: Long, elapsed: Long, onToggle: () -> Unit) {
    var now by remember(start) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(start) {
        while (start >= 0) {
            now = SystemClock.elapsedRealtime()
            delay(1000)
        }
    }
    val seconds = (elapsed + if (start >= 0) now - start else 0L) / 1000
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("%02d:%02d".format(seconds / 60, seconds % 60), style = MaterialTheme.typography.headlineSmall)
        TextButton(onClick = onToggle) { Text(if (start >= 0) "Pausar" else "Iniciar enfoque") }
    }
}
