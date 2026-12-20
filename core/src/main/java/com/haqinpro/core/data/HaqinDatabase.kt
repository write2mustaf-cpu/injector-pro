package com.haqinpro.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class, StageEventEntity::class, TemplateEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class HaqinDatabase : RoomDatabase() {

    abstract fun projectDao(): ProjectDao
    abstract fun stageEventDao(): StageEventDao
    abstract fun templateDao(): TemplateDao

    companion object {
        fun build(context: Context): HaqinDatabase =
            Room.databaseBuilder(context, HaqinDatabase::class.java, "haqin.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
