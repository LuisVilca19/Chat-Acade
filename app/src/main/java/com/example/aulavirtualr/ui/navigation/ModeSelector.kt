package com.example.aulavirtualr.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun ModeSelector(assistant: Boolean, onSwitch: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (open) 180f else 0f, label = "Selector de espacio")
    val colors = MaterialTheme.colorScheme
    Box {
        Surface(
            onClick = { open = true },
            shape = MaterialTheme.shapes.small,
            color = colors.surfaceVariant.copy(alpha = if (open) 1f else .68f)
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (assistant) "Asistente" else "Aula Virtual",
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Outlined.KeyboardArrowDown, "Cambiar espacio",
                    Modifier.size(20.dp).rotate(rotation), tint = colors.onSurfaceVariant)
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.width(300.dp),
            shape = MaterialTheme.shapes.large,
            containerColor = colors.surface,
            tonalElevation = 0.dp
        ) {
            for (isAssistant in listOf(true, false)) {
                val active = isAssistant == assistant
                DropdownMenuItem(
                    modifier = Modifier.semantics { selected = active },
                    onClick = {
                        open = false
                        if (!active) onSwitch()
                    },
                    text = {
                        Column(Modifier.padding(vertical = 10.dp)) {
                            Text(if (isAssistant) "Asistente" else "Aula Virtual",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(if (isAssistant) "Planifica y desarrolla tus trabajos" else "Consulta cursos, tareas y fechas",
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    },
                    trailingIcon = {
                        if (active) Icon(Icons.Outlined.Check, null, tint = colors.secondary)
                    }
                )
            }
        }
    }
}

@Composable
internal fun SpaceHeader(assistant: Boolean, switch: () -> Unit, calendar: () -> Unit, settings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { ModeSelector(assistant, switch) }
        IconButton(onClick = calendar) { Icon(Icons.Outlined.CalendarMonth, "Calendario") }
        IconButton(onClick = settings) { Icon(Icons.Outlined.Settings, "Ajustes") }
    }
}
