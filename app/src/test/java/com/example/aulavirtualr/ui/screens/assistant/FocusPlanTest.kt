package com.example.aulavirtualr.ui.screens.assistant

import org.junit.Assert.*
import org.junit.Test

class FocusPlanTest {
    @Test fun exportReflectsOnlyCurrentSteps() {
        val text = planMarkdown("Proyecto", "17 dic", listOf("Investigar", "Probar"),
            setOf("Investigar", "Obsoleto"), listOf("Verificar fuentes"))
        assertTrue(text.contains("- [x] Investigar\n- [ ] Probar"))
        assertTrue(text.contains("17 dic"))
        assertTrue(text.contains("Verificar fuentes"))
        assertFalse(text.contains("Obsoleto"))
    }

    @Test fun exportOmitsMissingMetadata() {
        val text = planMarkdown("Tarea", "", listOf("Revisar"), emptySet(), emptyList())
        assertFalse(text.contains("Fecha"))
        assertFalse(text.contains("Antes de entregar"))
    }
}
