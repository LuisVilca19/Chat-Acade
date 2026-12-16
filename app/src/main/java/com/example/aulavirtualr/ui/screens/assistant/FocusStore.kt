package com.example.aulavirtualr.ui.screens.assistant

import android.content.Context
import org.json.JSONArray

internal class FocusStore(context: Context, id: String) {
    private val prefs = context.getSharedPreferences("focus_$id", Context.MODE_PRIVATE)

    fun update(requirements: List<String>, risks: List<String>) {
        prefs.edit().putString("requirements", JSONArray(requirements).toString())
            .putString("risks", JSONArray(risks).toString()).apply()
    }

    fun read(key: String): List<String> {
        val data = JSONArray(prefs.getString(key, "[]"))
        return List(data.length()) { data.getString(it).trim() }.filter { it.isNotBlank() }.distinct()
    }

    fun write(key: String, items: List<String>) {
        prefs.edit().putString(key, JSONArray(items).toString()).apply()
    }
}

internal fun planMarkdown(title: String, due: String, steps: List<String>, done: Set<String>, risks: List<String>) =
    buildString {
        appendLine("# $title")
        if (due.isNotBlank()) appendLine("Fecha de entrega · $due")
        appendLine("\n## Plan de trabajo")
        steps.forEach { appendLine("- [${if (it in done) "x" else " "}] $it") }
        if (risks.isNotEmpty()) {
            appendLine("\n## Antes de entregar")
            risks.forEach { appendLine("- $it") }
        }
    }
