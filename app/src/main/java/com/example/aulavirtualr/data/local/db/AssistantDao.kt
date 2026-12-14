package com.example.aulavirtualr.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AssistantDao {

    @Query("SELECT * FROM workspaces ORDER BY pinned DESC, updatedAt DESC")
    fun observeWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces WHERE id = :workspaceId LIMIT 1")
    fun observeWorkspace(workspaceId: String): Flow<WorkspaceEntity?>

    @Query("SELECT * FROM workspaces WHERE id = :workspaceId LIMIT 1")
    suspend fun getWorkspace(workspaceId: String): WorkspaceEntity?

    @Query(
        "SELECT * FROM workspaces WHERE taskId = :taskId " +
            "ORDER BY (SELECT COUNT(*) FROM messages m " +
            "WHERE m.workspaceId = workspaces.id) > 0 DESC, updatedAt DESC LIMIT 1"
    )
    suspend fun findWorkspaceByTask(taskId: Int): WorkspaceEntity?

    @Query("SELECT COUNT(*) FROM messages WHERE workspaceId = :workspaceId")
    suspend fun countMessages(workspaceId: String): Int

    @Query(
        "SELECT * FROM messages WHERE workspaceId = :workspaceId " +
            "AND role = 'user' AND kind = 'TEXT' " +
            "ORDER BY createdAt DESC, id DESC LIMIT 1"
    )
    suspend fun lastUserPrompt(workspaceId: String): MessageEntity?

    @Query("DELETE FROM messages WHERE workspaceId = :workspaceId AND id >= :messageId")
    suspend fun deleteMessagesFrom(workspaceId: String, messageId: Long)

    @Query(
        "UPDATE plan_steps SET kind = 'REVIEW', label = 'Revisar el documento' " +
            "WHERE kind = 'ATTACH'"
    )
    suspend fun migrateAttachSteps()

    @Query(
        "SELECT * FROM messages WHERE workspaceId = :workspaceId " +
            "ORDER BY createdAt ASC, id ASC"
    )
    fun observeMessages(workspaceId: String): Flow<List<MessageEntity>>

    @Query(
        "SELECT * FROM plan_steps WHERE workspaceId = :workspaceId " +
            "ORDER BY position ASC, id ASC"
    )
    fun observePlan(workspaceId: String): Flow<List<PlanStepEntity>>

    @Query(
        "SELECT * FROM ai_questions WHERE workspaceId = :workspaceId " +
            "ORDER BY position ASC, id ASC"
    )
    fun observeQuestions(workspaceId: String): Flow<List<QuestionEntity>>

    @Query(
        "SELECT * FROM ai_questions WHERE workspaceId = :workspaceId " +
            "AND (answer IS NULL OR answer = '') AND skipped = 0 " +
            "ORDER BY position ASC, id ASC LIMIT 1"
    )
    suspend fun nextPendingQuestion(workspaceId: String): QuestionEntity?

    @Query(
        "SELECT COUNT(*) FROM ai_questions WHERE workspaceId = :workspaceId " +
            "AND (answer IS NULL OR answer = '') AND skipped = 0"
    )
    suspend fun countPendingQuestions(workspaceId: String): Int

    @Query(
        "SELECT COUNT(*) FROM ai_questions WHERE workspaceId = :workspaceId " +
            "AND answer IS NOT NULL AND answer != ''"
    )
    suspend fun countAnsweredQuestions(workspaceId: String): Int

    @Query(
        "SELECT * FROM workspace_sections WHERE workspaceId = :workspaceId " +
            "ORDER BY position ASC"
    )
    fun observeSections(workspaceId: String): Flow<List<SectionEntity>>

    @Query(
        "SELECT * FROM workspace_sources WHERE workspaceId = :workspaceId " +
            "ORDER BY position ASC"
    )
    fun observeSources(workspaceId: String): Flow<List<SourceEntity>>

    @Upsert
    suspend fun upsertWorkspace(workspace: WorkspaceEntity)

    @Insert
    suspend fun insertMessage(message: MessageEntity): Long

    @Query("UPDATE workspaces SET updatedAt = :updatedAt WHERE id = :workspaceId")
    suspend fun touch(workspaceId: String, updatedAt: Long)

    @Query("UPDATE workspaces SET stage = :stage, updatedAt = :updatedAt WHERE id = :workspaceId")
    suspend fun updateStage(workspaceId: String, stage: String, updatedAt: Long)

    @Query("UPDATE workspaces SET pdfPath = :path, updatedAt = :updatedAt WHERE id = :workspaceId")
    suspend fun updatePdfPath(workspaceId: String, path: String?, updatedAt: Long)

    @Query("DELETE FROM workspaces WHERE id = :workspaceId")
    suspend fun deleteWorkspace(workspaceId: String)

    @Query("DELETE FROM messages WHERE workspaceId = :workspaceId")
    suspend fun deleteMessages(workspaceId: String)

    @Insert
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Query("DELETE FROM plan_steps WHERE workspaceId = :workspaceId")
    suspend fun deletePlanSteps(workspaceId: String)

    @Insert
    suspend fun insertPlanSteps(steps: List<PlanStepEntity>)

    @Transaction
    suspend fun replacePlanSteps(workspaceId: String, steps: List<PlanStepEntity>) {
        deletePlanSteps(workspaceId)
        if (steps.isNotEmpty()) insertPlanSteps(steps)
    }

    @Query("UPDATE plan_steps SET done = :done WHERE id = :stepId")
    suspend fun updateStepDone(stepId: Long, done: Boolean)

    @Query(
        "UPDATE plan_steps SET done = :done " +
            "WHERE workspaceId = :workspaceId AND kind = :kind"
    )
    suspend fun updateStepsDoneByKind(workspaceId: String, kind: String, done: Boolean)

    @Query(
        "UPDATE plan_steps SET done = :done " +
            "WHERE workspaceId = :workspaceId AND kind = :kind AND label = :label"
    )
    suspend fun updateStepDoneByLabel(
        workspaceId: String,
        kind: String,
        label: String,
        done: Boolean
    )

    @Query("DELETE FROM ai_questions WHERE workspaceId = :workspaceId")
    suspend fun deleteQuestions(workspaceId: String)

    @Insert
    suspend fun insertQuestions(questions: List<QuestionEntity>)

    @Transaction
    suspend fun replaceQuestions(workspaceId: String, questions: List<QuestionEntity>) {
        deleteQuestions(workspaceId)
        if (questions.isNotEmpty()) insertQuestions(questions)
    }

    @Query(
        "UPDATE ai_questions SET answer = :answer, skipped = :skipped, answeredAt = :answeredAt " +
            "WHERE id = :questionId"
    )
    suspend fun answerQuestion(
        questionId: Long,
        answer: String?,
        skipped: Boolean,
        answeredAt: Long?
    )

    @Query(
        "UPDATE ai_questions SET answer = NULL, skipped = 0, answeredAt = NULL " +
            "WHERE id = :questionId"
    )
    suspend fun resetQuestion(questionId: Long)

    @Query("DELETE FROM workspace_sections WHERE workspaceId = :workspaceId")
    suspend fun deleteSections(workspaceId: String)

    @Insert
    suspend fun insertSections(sections: List<SectionEntity>)

    @Transaction
    suspend fun replaceSections(workspaceId: String, sections: List<SectionEntity>) {
        deleteSections(workspaceId)
        if (sections.isNotEmpty()) insertSections(sections)
    }

    @Query("DELETE FROM workspace_sources WHERE workspaceId = :workspaceId")
    suspend fun deleteSources(workspaceId: String)

    @Insert
    suspend fun insertSources(sources: List<SourceEntity>)

    @Transaction
    suspend fun replaceSources(workspaceId: String, sources: List<SourceEntity>) {
        deleteSources(workspaceId)
        if (sources.isNotEmpty()) insertSources(sources)
    }
}
