package com.haqinpro.core.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object ProjectStatus {
    const val ACTIVE = "ACTIVE"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val ARCHIVED = "ARCHIVED"
}

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val inputPath: String,
    val outputPath: String?,
    val stage: String,
    val status: String,
    val specJson: String,
    val analysisJson: String,
    val errorCode: String?,
    val errorMessage: String?,
    val inputSize: Long,
    val outputSize: Long,
    val iconPath: String?,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "stage_events",
    indices = [Index("projectId"), Index("timestamp")],
)
data class StageEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: String,
    val stage: String,
    val status: String,
    val message: String,
    val detail: String?,
    val timestamp: Long,
    val durationMs: Long,
)

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val json: String,
    val builtIn: Boolean,
    val createdAt: Long,
)
