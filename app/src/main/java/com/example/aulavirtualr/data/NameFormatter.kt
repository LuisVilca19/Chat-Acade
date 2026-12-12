package com.example.aulavirtualr.data

private val nameParticles = setOf("de", "del", "la", "las", "los", "y", "e")

fun String.toDisplayName(): String {
    val words = trim()
        .replace(Regex("\\s+"), " ")
        .split(" ")
        .filter { it.isNotBlank() }

    return words.mapIndexed { index, word ->
        val lower = word.lowercase()
        if (index > 0 && lower in nameParticles) {
            lower
        } else {
            lower.replaceFirstChar { it.uppercase() }
        }
    }.joinToString(" ")
}
