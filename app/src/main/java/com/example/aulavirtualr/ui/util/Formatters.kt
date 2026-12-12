package com.example.aulavirtualr.ui.util

import android.text.Html
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val dueFormatter = DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a", Locale.forLanguageTag("es-PE"))
private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-PE"))

fun LocalDateTime.formatDueDate(): String = format(dueFormatter)

fun LocalDate.formatShortDate(): String = format(shortDateFormatter)

fun LocalDateTime.relativeDueLabel(): String {
    val now = LocalDateTime.now()
    val days = ChronoUnit.DAYS.between(now.toLocalDate(), toLocalDate())
    return when {
        isBefore(now) -> "Vencida"
        days == 0L -> "Vence hoy"
        days == 1L -> "Vence mañana"
        else -> "Vence en $days días"
    }
}

@Suppress("DEPRECATION")
fun String.htmlToPlainText(): String {
    if (isBlank()) return ""
    return Html.fromHtml(this, Html.FROM_HTML_MODE_LEGACY).toString().trim()
}
