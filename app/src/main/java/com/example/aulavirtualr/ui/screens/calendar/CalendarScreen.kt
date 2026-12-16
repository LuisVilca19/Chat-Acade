package com.example.aulavirtualr.ui.screens.calendar

import com.example.aulavirtualr.ui.navigation.AulaBackButton
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.CalendarEvent
import com.example.aulavirtualr.ui.components.EmptyState
import com.example.aulavirtualr.ui.theme.AulaAmber
import com.example.aulavirtualr.ui.theme.AulaBlue
import com.example.aulavirtualr.ui.theme.AulaGreen
import com.example.aulavirtualr.ui.theme.AulaRed
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

private val spanishLocale = Locale.forLanguageTag("es-PE")
private val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", spanishLocale)
private val dayFormatter = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", spanishLocale)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", spanishLocale)

@Composable
fun CalendarScreen(onBack: () -> Unit, onEventClick: (String, Int) -> Unit) {
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selectedDateKey by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val month = runCatching { YearMonth.parse(monthKey) }.getOrDefault(YearMonth.now())
    val selectedDate = runCatching { LocalDate.parse(selectedDateKey) }
        .getOrDefault(LocalDate.now())
    var resolvingEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        RepositoryProvider.dashboard.refresh()
    }

    val events = dashboard.calendarEvents
    val loading = dashboard.loading
    val error = dashboard.error

    val context = LocalContext.current
    val checking = dashboard.activitiesLoading || dashboard.syncingStatuses
    val eventsByDate = remember(events) { events.groupBy { it.dueDate.toLocalDate() } }
    val nextDate = remember(eventsByDate, selectedDate) {
        eventsByDate.keys.filter { it > selectedDate }.minOrNull()
    }
    val selectedEvents = eventsByDate[selectedDate].orEmpty().sortedBy { it.dueDate }

    fun moveMonth(delta: Long) {
        val target = month.plusMonths(delta)
        monthKey = target.toString()
        selectedDateKey = if (target == YearMonth.now()) {
            LocalDate.now().toString()
        } else {
            target.atDay(1).toString()
        }
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AulaBackButton(onBack)
                Text(
                    text = month.atDay(1)
                        .format(monthFormatter)
                        .replaceFirstChar { it.uppercase(spanishLocale) },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { moveMonth(-1) }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Mes anterior",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(onClick = {
                    monthKey = YearMonth.now().toString()
                    selectedDateKey = LocalDate.now().toString()
                }) {
                    Text("Hoy")
                }
                IconButton(onClick = { moveMonth(1) }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = "Mes siguiente",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (loading || checking) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (loading) "Cargando el mes…" else "Verificando entregas con SIGEUN…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (error != null) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Warning,
                    title = "No se pudo cargar el calendario",
                    message = error
                )
                TextButton(onClick = { RepositoryProvider.dashboard.refresh(force = true) }) { Text("Reintentar") }
            }
        }

        if (error == null) {
            item {
                MonthGrid(
                    month = month,
                    selectedDate = selectedDate,
                    eventsByDate = eventsByDate,
                    onSelectDate = { selectedDateKey = it.toString() }
                )
            }

            item { CalendarLegend() }

            item {
                Text(
                    text = selectedDate
                        .format(dayFormatter)
                        .replaceFirstChar { it.uppercase(spanishLocale) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (selectedEvents.isEmpty()) {
                item {
                    Text(
                        text = when {
                            loading || dashboard.activitiesLoading -> "Buscando actividades para este día…"
                            month < YearMonth.now().minusMonths(3) || month > YearMonth.now().plusMonths(2) ->
                                "Este mes está fuera del periodo consultado."
                            else -> "Sin actividades registradas para este día."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (nextDate != null) item {
                    TextButton(onClick = {
                        monthKey = YearMonth.from(nextDate).toString()
                        selectedDateKey = nextDate.toString()
                    }) {
                        Text("Siguiente fecha con actividades · " + nextDate.format(DateTimeFormatter.ofPattern("d MMM", spanishLocale)))
                    }
                }
            } else {
                items(selectedEvents) { event ->
                    CalendarEventCard(
                        event = event,
                        resolving = resolvingEvent == event,
                        onClick = {
                            if (resolvingEvent == null) {
                                scope.launch {
                                    resolvingEvent = event
                                    val activityId = runCatching {
                                        RepositoryProvider.repository.resolveActivityId(
                                            courseId = event.courseId,
                                            title = event.title,
                                            dueDate = event.dueDate
                                        )
                                    }.getOrNull()
                                    resolvingEvent = null
                                    if (activityId != null) {
                                        onEventClick(event.courseId, activityId)
                                    } else {
                                        android.widget.Toast.makeText(context, "No se pudo abrir la actividad. Vuelve a intentarlo.", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    eventsByDate: Map<LocalDate, List<CalendarEvent>>,
    onSelectDate: (LocalDate) -> Unit
) {
    val weekDays = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    val firstDay = month.atDay(1)
    val offset = firstDay.dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val rows = (offset + daysInMonth + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            weekDays.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        repeat(rows) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val dayNumber = row * 7 + column - offset + 1
                    if (dayNumber in 1..daysInMonth) {
                        val date = month.atDay(dayNumber)
                        DayCell(
                            date = date,
                            selected = date == selectedDate,
                            today = date == LocalDate.now(),
                            events = eventsByDate[date].orEmpty(),
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    selected: Boolean,
    today: Boolean,
    events: List<CalendarEvent>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val base = modifier
        .aspectRatio(1f)
        .padding(2.dp)
        .clip(shape)
        .clickable(onClick = onClick)

    val fill by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(140), label = "Día seleccionado"
    )
    val decorated = if (today && !selected) base.border(1.dp, MaterialTheme.colorScheme.onSurface, shape) else base

    Box(
        modifier = decorated.background(fill),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected || today) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                events.take(3).forEach { event ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(eventDotColor(event))
                    )
                }
                if (events.size > 3) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            LegendItem(AulaAmber, "Pendiente")
            LegendItem(AulaGreen, "Entregado")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            LegendItem(AulaRed, "Vencido")
            LegendItem(AulaBlue, "Examen pendiente")
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CalendarEventCard(
    event: CalendarEvent,
    resolving: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = event.dueDate.format(timeFormatter),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(eventDotColor(event))
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "${event.courseCode} · ${event.courseName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${event.type.label} · ${eventStatusLabel(event)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.width(8.dp))
            if (resolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

internal enum class CalendarStatus(val label: String, val color: Color) {
    SUBMITTED("Entregado", AulaGreen),
    OVERDUE("Vencido", AulaRed),
    EXAM("Examen pendiente", AulaBlue),
    PENDING("Pendiente", AulaAmber)
}

internal fun calendarStatus(event: CalendarEvent, now: LocalDateTime): CalendarStatus = when {
    event.status == ActivityStatus.COMPLETO -> CalendarStatus.SUBMITTED
    event.status == ActivityStatus.VENCIDO || !event.dueDate.isAfter(now) -> CalendarStatus.OVERDUE
    event.type == ActivityType.EXAMEN -> CalendarStatus.EXAM
    else -> CalendarStatus.PENDING
}

private fun eventDotColor(event: CalendarEvent) = calendarStatus(event, LocalDateTime.now()).color

private fun eventStatusLabel(event: CalendarEvent) = calendarStatus(event, LocalDateTime.now()).label
