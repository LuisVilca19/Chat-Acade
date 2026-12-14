package com.example.aulavirtualr.ui.screens.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.model.DesignBase
import com.example.aulavirtualr.data.model.ThreadSummary
import com.example.aulavirtualr.data.model.WorkFormat
import com.example.aulavirtualr.data.model.WorkLength
import com.example.aulavirtualr.data.model.WorkSpec
import com.example.aulavirtualr.data.model.WorkTone

@Composable
fun ThreadsPanel(
    threads: List<ThreadSummary>,
    currentId: String?,
    onClose: () -> Unit,
    onNewThread: () -> Unit,
    onSelect: (String) -> Unit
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
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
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
                            selected = thread.id == currentId,
                            onSelect = onSelect
                        )
                    }
                }
                if (others.isNotEmpty()) {
                    item(key = "others-header") {
                        ThreadGroupHeader("Recientes")
                    }
                    items(others, key = { it.id }) { thread ->
                        ThreadRow(
                            thread = thread,
                            selected = thread.id == currentId,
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
    onSelect: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(thread.id) },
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
                StageBadge(thread.stage)
            }
            Text(
                text = listOfNotNull(
                    thread.course.takeIf { it.isNotBlank() },
                    thread.date.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SpecPanel(
    spec: WorkSpec,
    onSpecChange: (WorkSpec) -> Unit,
    onClose: () -> Unit,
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
                        text = "Los cambios se guardan automáticamente",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )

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
                                    if (format.enabled) {
                                        format.label
                                    } else {
                                        "${format.label} · pronto"
                                    }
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
                            onCheckedChange = {
                                onSpecChange(spec.copy(requiresSources = it))
                            },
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
                        SpecField("Título", spec.title) {
                            onSpecChange(spec.copy(title = it))
                        }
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
                                label = "Código",
                                value = spec.course,
                                modifier = Modifier.weight(0.8f)
                            ) { onSpecChange(spec.copy(course = it)) }
                        }
                        SpecField("Nombre del curso", spec.courseName) {
                            onSpecChange(spec.copy(courseName = it))
                        }
                        SpecField("Docente", spec.teacher) {
                            onSpecChange(spec.copy(teacher = it))
                        }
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
                        SpecField("Lugar", spec.place) {
                            onSpecChange(spec.copy(place = it))
                        }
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
                                onSpecChange(
                                    spec.copy(sections = spec.sections + section)
                                )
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

                SpecSectionTitle("Fuentes")
                if (spec.sources.isEmpty()) {
                    Text(
                        text = "Se usarán los recursos de la consigna al desarrollar.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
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
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 5.dp
                                    )
                                )
                            }
                        }
                    }
                }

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
                        if (autocompleteLoading) "Generando…" else "Autocompletar con IA"
                    )
                }
                Text(
                    text = if (autocompleteEnabled) {
                        "La IA reescribe la ficha a partir de la consigna."
                    } else {
                        "Configura el servidor en Ajustes para usar la IA."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDevelop,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    enabled = spec.title.isNotBlank() && spec.sections.isNotEmpty()
                ) {
                    Icon(
                        Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Desarrollar el informe")
                }
                Text(
                    text = "Redacta las secciones y compila el PDF.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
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
