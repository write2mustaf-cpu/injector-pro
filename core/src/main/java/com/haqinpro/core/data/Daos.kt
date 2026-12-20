package com.haqinpro.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query("SELECT * FROM projects WHERE status != 'ARCHIVED' ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE status != 'ARCHIVED' ORDER BY updatedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observe(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun get(id: String): ProjectEntity?

    @Upsert
    suspend fun upsert(project: ProjectEntity)

    @Query("UPDATE projects SET stage = :stage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStage(id: String, stage: String, updatedAt: Long)

    @Query("UPDATE projects SET status = :status, errorCode = :errorCode, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, errorCode: String?, errorMessage: String?, updatedAt: Long)

    @Query("UPDATE projects SET outputPath = :outputPath, outputSize = :outputSize, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateOutput(id: String, outputPath: String?, outputSize: Long, updatedAt: Long)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int
}

@Dao
interface StageEventDao {

    @Query("SELECT * FROM stage_events WHERE projectId = :projectId ORDER BY timestamp ASC, id ASC")
    fun observe(projectId: String): Flow<List<StageEventEntity>>

    @Query("SELECT * FROM stage_events WHERE projectId = :projectId ORDER BY timestamp ASC, id ASC")
    suspend fun list(projectId: String): List<StageEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: StageEventEntity)

    @Query("DELETE FROM stage_events WHERE projectId = :projectId")
    suspend fun clear(projectId: String)
}

@Dao
interface TemplateDao {

    @Query("SELECT * FROM templates ORDER BY builtIn DESC, createdAt DESC")
    fun observeAll(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates ORDER BY builtIn DESC, createdAt DESC")
    suspend fun list(): List<TemplateEntity>

    @Upsert
    suspend fun upsert(template: TemplateEntity)

    @Query("DELETE FROM templates WHERE id = :id AND builtIn = 0")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM templates")
    suspend fun count(): Int
}
