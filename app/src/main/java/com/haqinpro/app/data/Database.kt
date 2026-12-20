package com.haqinpro.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val inputPath: String,
    val outputPath: String?,
    val stage: String,
    val specJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val errorCode: String? = null,
    val errorDetail: String? = null,
    val signatureSha256: String? = null,
)

@Entity(tableName = "stage_events")
data class StageEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val stage: String,
    val status: String,
    val message: String?,
    val detail: String?,
    val timestamp: Long,
)

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val specJson: String,
    val builtIn: Boolean = false,
    val createdAt: Long,
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeProject(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun project(id: String): ProjectEntity?

    @Insert
    suspend fun insert(project: ProjectEntity)

    @Query(
        "UPDATE projects SET stage = :stage, updatedAt = :updatedAt, outputPath = :outputPath, " +
            "errorCode = :errorCode, errorDetail = :errorDetail WHERE id = :id"
    )
    suspend fun updateStage(
        id: String,
        stage: String,
        updatedAt: Long,
        outputPath: String?,
        errorCode: String?,
        errorDetail: String?,
    )

    @Query("UPDATE projects SET name = :name, specJson = :specJson, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSpec(id: String, name: String, specJson: String, updatedAt: Long)

    @Query("UPDATE projects SET signatureSha256 = :sha WHERE id = :id")
    suspend fun updateSignature(id: String, sha: String?)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: String)

    @Insert
    suspend fun insertEvent(event: StageEventEntity)

    @Query("SELECT * FROM stage_events WHERE projectId = :projectId ORDER BY timestamp ASC, id ASC")
    fun observeEvents(projectId: String): Flow<List<StageEventEntity>>

    @Query("DELETE FROM stage_events WHERE projectId = :projectId")
    suspend fun clearEvents(projectId: String)
}

@Dao
interface TemplateDao {
    @Query("SELECT * FROM templates ORDER BY builtIn DESC, createdAt ASC")
    fun observeTemplates(): Flow<List<TemplateEntity>>

    @Insert
    suspend fun insert(template: TemplateEntity)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM templates")
    suspend fun count(): Int
}

@Database(
    entities = [ProjectEntity::class, StageEventEntity::class, TemplateEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class HaqinDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun templateDao(): TemplateDao
}
