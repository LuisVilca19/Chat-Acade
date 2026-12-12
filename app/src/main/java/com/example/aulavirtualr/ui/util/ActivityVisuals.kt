package com.example.aulavirtualr.ui.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.aulavirtualr.data.model.ActivityType

fun ActivityType.icon(): ImageVector = when (this) {
    ActivityType.TAREA -> Icons.AutoMirrored.Outlined.Assignment
    ActivityType.MATERIAL -> Icons.Outlined.Description
    ActivityType.FORO -> Icons.Outlined.Forum
    ActivityType.EXAMEN -> Icons.Outlined.Quiz
    ActivityType.OTRO -> Icons.Outlined.Event
}
