package com.example.aulavirtualr.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkspaceEntity::class,
        SectionEntity::class,
        SourceEntity::class,
        MessageEntity::class,
        PlanStepEntity::class,
        QuestionEntity::class,
        AcademicEntry::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TrazoDatabase : RoomDatabase() {

    abstract fun academicDao(): AcademicDao
    abstract fun assistantDao(): AssistantDao

    companion object {
        @Volatile
        private var instance: TrazoDatabase? = null

        fun get(context: Context): TrazoDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrazoDatabase::class.java,
                    "trazo.db"
                ).addMigrations(academicMigration).build().also { instance = it }
            }
    }
}
