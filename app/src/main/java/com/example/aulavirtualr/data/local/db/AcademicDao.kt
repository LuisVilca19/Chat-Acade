package com.example.aulavirtualr.data.local.db

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "academic_cache", primaryKeys = ["owner", "slot"])
data class AcademicEntry(
    val owner: String,
    val slot: String,
    val payload: String,
    val saved: Long,
    val expires: Long
)

@Dao
interface AcademicDao {
    @Query("SELECT * FROM academic_cache WHERE owner = :owner AND slot = :slot")
    fun observe(owner: String, slot: String): Flow<AcademicEntry?>

    @Query("SELECT * FROM academic_cache WHERE owner = :owner AND slot = :slot")
    suspend fun read(owner: String, slot: String): AcademicEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: AcademicEntry)

    @Query("UPDATE academic_cache SET expires=0 WHERE owner=:owner AND slot NOT LIKE 'id/%'")
    suspend fun expire(owner: String)
}

val academicMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS academic_cache (
            owner TEXT NOT NULL, slot TEXT NOT NULL, payload TEXT NOT NULL,
            saved INTEGER NOT NULL, expires INTEGER NOT NULL, PRIMARY KEY(owner, slot))""")
    }
}
