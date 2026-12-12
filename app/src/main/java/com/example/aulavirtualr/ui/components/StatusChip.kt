package com.example.aulavirtualr.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.ui.theme.AulaAmber
import com.example.aulavirtualr.ui.theme.AulaAmberDark
import com.example.aulavirtualr.ui.theme.AulaGreen
import com.example.aulavirtualr.ui.theme.AulaGreenDark
import com.example.aulavirtualr.ui.theme.AulaRed
import com.example.aulavirtualr.ui.theme.AulaRedDark
import com.example.aulavirtualr.ui.theme.AulaSlate
import com.example.aulavirtualr.ui.theme.AulaSlateDark

@Composable
fun StatusChip(
    status: ActivityStatus,
    modifier: Modifier = Modifier
) {
    val (background, foreground) = when (status) {
        ActivityStatus.COMPLETO -> AulaGreenDark to AulaGreen
        ActivityStatus.NO_ENTREGADO -> AulaRedDark to AulaRed
        ActivityStatus.VENCIDO -> AulaSlateDark to AulaSlate
        ActivityStatus.PENDIENTE -> AulaAmberDark to AulaAmber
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
