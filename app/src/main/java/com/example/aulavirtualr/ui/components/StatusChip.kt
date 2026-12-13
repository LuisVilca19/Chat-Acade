package com.example.aulavirtualr.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.ui.theme.LocalDarkTheme

/**
 * Chip de estado con contraste alto en ambos temas.
 * Los contenedores son suaves y el texto tiene el peso visual necesario
 * para leerse de un vistazo, sin depender de colores oscuros saturados.
 */
@Composable
fun StatusChip(
    status: ActivityStatus,
    modifier: Modifier = Modifier
) {
    val dark = LocalDarkTheme.current
    val (background, foreground) = when (status) {
        ActivityStatus.COMPLETO -> if (dark) {
            Color(0xFF0F2E1D) to Color(0xFF4ADE80)
        } else {
            Color(0xFFDCFCE7) to Color(0xFF166534)
        }

        ActivityStatus.NO_ENTREGADO -> if (dark) {
            Color(0xFF3B0D0D) to Color(0xFFFCA5A5)
        } else {
            Color(0xFFFEE2E2) to Color(0xFF991B1B)
        }

        ActivityStatus.VENCIDO -> if (dark) {
            Color(0xFF232A3A) to Color(0xFFA9B0C2)
        } else {
            Color(0xFFE8EAF4) to Color(0xFF4A4F6A)
        }

        ActivityStatus.PENDIENTE -> if (dark) {
            Color(0xFF3A2607) to Color(0xFFFBBF24)
        } else {
            Color(0xFFFEF3C7) to Color(0xFF92400E)
        }
    }

    Surface(
        color = background,
        contentColor = foreground,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
