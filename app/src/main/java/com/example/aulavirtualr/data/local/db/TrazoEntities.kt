package com.example.aulavirtualr.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Hilo de trabajo del asistente. Guarda la ficha completa, la tarea de SIGEUN
 * asociada y el estado del flujo para poder retomarlo al cerrar la app.
 */
@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val workType: String,
    val courseCode: String,
    val courseName: String,
    val teacher: String,
    val students: String,
    val period: String,
    val place: String,
    val date: String,
    val fileName: String,
    val format: String,
    val designBase: String,
    val requiresSources: Boolean,
    val length: String,
    val tone: String,
    val stage: String,
    val taskId: Int?,
    val taskCourseId: String,
    val taskWeekId: Int,
    val taskTitle: String,
    val taskDescription: String,
    val taskDueDate: String?,
    val taskDueLabel: String,
    val pdfPath: String?,
    val pinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "workspace_sections",
    primaryKeys = ["workspaceId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class SectionEntity(
    val workspaceId: String,
    val position: Int,
    val title: String
)

@Entity(
    tableName = "workspace_sources",
    primaryKeys = ["workspaceId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class SourceEntity(
    val workspaceId: String,
    val position: Int,
    val name: String
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workspaceId")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workspaceId: String,
    val role: String,
    val kind: String,
    val text: String,
    val createdAt: Long
)

@Entity(
    tableName = "plan_steps",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workspaceId")]
)
data class PlanStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workspaceId: String,
    val position: Int,
    val kind: String,
    val label: String,
    val done: Boolean,
    val createdAt: Long
)

@Entity(
    tableName = "ai_questions",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("workspaceId")]
)
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workspaceId: String,
    val position: Int,
    val text: String,
    val answer: String?,
    val skipped: Boolean,
    val answeredAt: Long?
)
