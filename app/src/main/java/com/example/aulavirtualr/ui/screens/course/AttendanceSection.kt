package com.example.aulavirtualr.ui.screens.course

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.model.AttendanceRecord
import com.example.aulavirtualr.data.model.AttendanceStatus
import com.example.aulavirtualr.data.model.AttendanceSummary
import com.example.aulavirtualr.ui.theme.AulaAmber
import com.example.aulavirtualr.ui.theme.AulaGreen
import com.example.aulavirtualr.ui.theme.AulaRed
import com.example.aulavirtualr.ui.theme.AulaSlate
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val attendanceLocale = Locale.forLanguageTag("es-PE")
private val attendanceMonthFormatter =
    DateTimeFormatter.ofPattern("MMMM yyyy", attendanceLocale)
private val attendanceDateFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM", attendanceLocale)

@Composable
fun AttendanceSummaryCard(summary: AttendanceSummary) {
    val risk = when {
        summary.absent > summary.limit -> "Superaste el límite de faltas del 20 %."
        summary.remaining <= 2 -> "Te quedan ${summary.remaining} faltas antes del límite."
        else -> "Vas dentro del límite de faltas."
    }
    val riskColor = when {
        summary.absent > summary.limit -> AulaRed
        summary.remaining <= 2 -> AulaAmber
        else -> AulaGreen
    }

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
            Row(verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Asistencia del total programado",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "%.1f %%".format(summary.percentage),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${summary.absent} faltas",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AulaRed
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                AttendanceStat("Asistencias", summary.present, AulaGreen)
                AttendanceStat("Faltas", summary.absent, AulaRed)
                AttendanceStat("Pendientes", summary.pending, AulaAmber)
            }

            Text(
                text = "${summary.evaluated} sesiones evaluadas · ${summary.scheduled} programadas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Ritmo actual: %.1f %% de las sesiones evaluadas".format(
                    summary.evaluatedPercentage
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${summary.limit} faltas permitidas · te quedan ${summary.remaining}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = riskColor.copy(alpha = 0.14f),
                contentColor = riskColor,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = risk,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            Text(
                text = "El cálculo excluye feriados y clases futuras. Las sesiones pendientes se actualizan cuando el docente toma lista.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AttendanceStat(label: String, value: Int, color: Color) {
    Column {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AttendanceCalendar(
    records: List<AttendanceRecord>,
    modifier: Modifier = Modifier
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val recordsByDate = records.associateBy { it.date }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = month.atDay(1)
                    .format(attendanceMonthFormatter)
                    .replaceFirstChar { it.uppercase(attendanceLocale) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { month = month.minusMonths(1) }) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Mes anterior",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(onClick = { month = YearMonth.now() }) {
                Text("Hoy")
            }
            IconButton(onClick = { month = month.plusMonths(1) }) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = "Mes siguiente",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        val weekDays = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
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

        val firstDay = month.atDay(1)
        val offset = firstDay.dayOfWeek.value - 1
        val daysInMonth = month.lengthOfMonth()
        val rows = (offset + daysInMonth + 6) / 7

        repeat(rows) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(7) { column ->
                    val dayNumber = row * 7 + column - offset + 1
                    if (dayNumber in 1..daysInMonth) {
                        val date = month.atDay(dayNumber)
                        AttendanceDayCell(
                            date = date,
                            record = recordsByDate[date],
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

        AttendanceLegend()
    }
}

@Composable
private fun AttendanceDayCell(
    date: LocalDate,
    record: AttendanceRecord?,
    modifier: Modifier = Modifier
) {
    val status = record?.status
    val background = when (status) {
        AttendanceStatus.PRESENT -> AulaGreen.copy(alpha = 0.18f)
        AttendanceStatus.ABSENT -> AulaRed.copy(alpha = 0.20f)
        AttendanceStatus.PENDING -> AulaAmber.copy(alpha = 0.18f)
        AttendanceStatus.HOLIDAY -> AulaSlate.copy(alpha = 0.14f)
        AttendanceStatus.FUTURE -> MaterialTheme.colorScheme.surfaceVariant
        AttendanceStatus.UNKNOWN, null -> Color.Transparent
    }
    val foreground = when (status) {
        AttendanceStatus.PRESENT -> AulaGreen
        AttendanceStatus.ABSENT -> AulaRed
        AttendanceStatus.PENDING -> AulaAmber
        AttendanceStatus.HOLIDAY -> AulaSlate
        AttendanceStatus.FUTURE -> MaterialTheme.colorScheme.onSurfaceVariant
        AttendanceStatus.UNKNOWN, null -> MaterialTheme.colorScheme.onSurface
    }
    val shape = RoundedCornerShape(10.dp)
    val today = date == LocalDate.now()

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(shape)
            .background(background)
            .then(
                if (today) Modifier.border(1.dp, Color.White, shape)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (today) FontWeight.SemiBold else FontWeight.Normal,
            color = foreground
        )
    }
}

@Composable
private fun AttendanceLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AttendanceLegendItem(AulaGreen, "Asistió")
            AttendanceLegendItem(AulaRed, "Falta")
            AttendanceLegendItem(AulaAmber, "Pendiente")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AttendanceLegendItem(AulaSlate, "Feriado / no dictado")
            AttendanceLegendItem(MaterialTheme.colorScheme.onSurfaceVariant, "Clase futura")
        }
    }
}

@Composable
private fun AttendanceLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AbsenceRow(record: AttendanceRecord) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = record.date.format(attendanceDateFormatter)
                    .replaceFirstChar { it.uppercase(attendanceLocale) },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = AulaRed.copy(alpha = 0.18f),
                contentColor = AulaRed,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "Falta",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}
