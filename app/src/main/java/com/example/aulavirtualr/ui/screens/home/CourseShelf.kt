package com.example.aulavirtualr.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.model.Course

@Composable
internal fun LibraryLinks(resources: () -> Unit, spaces: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LibraryLink("Mis recursos", Icons.Outlined.FolderOpen, resources, Modifier.weight(1.15f))
        LibraryLink("Espacios", Icons.Outlined.SpaceDashboard, spaces, Modifier.weight(1f))
    }
}

@Composable
private fun LibraryLink(label: String, icon: ImageVector, open: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = open, modifier = modifier.fillMaxHeight(), shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = colors.secondary, modifier = Modifier.size(23.dp))
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(Icons.Outlined.ChevronRight, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun CourseShelf(courses: List<Course>, open: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        val columns = (maxWidth / 164.dp).toInt().coerceIn(1, 4)
        val colors = MaterialTheme.colorScheme
        val palette = listOf(colors.primary, colors.secondary, lerp(colors.primary, colors.secondary, .48f))
        val sharedColor = courses.map { it.color }.distinct().size == 1
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            courses.chunked(columns).forEachIndexed { row, group ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    group.forEachIndexed { column, course ->
                        val accent = if (sharedColor) palette[(row + column) % palette.size] else Color(course.color)
                        CourseTile(course, accent, Modifier.weight(1f).fillMaxHeight()) { open(course.id) }
                    }
                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun CourseTile(course: Course, accent: Color, modifier: Modifier, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = lerp(colors.onSurface, accent, .28f)
    Surface(
        onClick = open,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = lerp(colors.surface, accent, .15f),
        contentColor = ink
    ) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                repeat(4) { i ->
                    drawCircle(ink.copy(alpha = .08f), (36 + i * 12).dp.toPx(),
                        Offset(size.width - 20.dp.toPx(), 10.dp.toPx()), style = Stroke(2.dp.toPx()))
                }
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.School, null, Modifier.size(32.dp)
                        .background(colors.surface.copy(alpha = .8f), CircleShape).padding(6.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(course.code, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Outlined.ArrowForward, null, Modifier.size(18.dp))
                }
                Text(course.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    minLines = 3, maxLines = 3, overflow = TextOverflow.Ellipsis)
                val details = listOfNotNull(
                    course.section.takeIf { it.isNotBlank() }?.let { "Sección $it" },
                    course.credits.takeIf { it > 0 }?.let { if (it == 1) "1 crédito" else "$it créditos" }
                )
                Text(details.joinToString("  ·  ").ifBlank { course.teacher.ifBlank { "Ver curso" } },
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
