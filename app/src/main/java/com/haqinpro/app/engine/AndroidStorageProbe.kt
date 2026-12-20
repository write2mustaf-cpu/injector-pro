package com.haqinpro.app.engine

import android.content.Context
import android.os.Build
import android.os.StatFs
import android.os.storage.StorageManager
import com.haqinpro.core.util.StorageProbe
import java.io.File

/**
 * Reports how much space a workspace may use. On Android 8+ this asks the platform for the
 * allocatable bytes, so cached files the system is willing to evict are counted; older releases
 * fall back to the free blocks of the underlying filesystem.
 */
class AndroidStorageProbe(private val context: Context) : StorageProbe {

    override fun availableBytes(directory: File): Long {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val allocatable = runCatching {
                val manager = context.getSystemService(StorageManager::class.java)
                manager.getAllocatableBytes(manager.getUuidForPath(directory))
            }.getOrNull()
            if (allocatable != null) return allocatable
        }
        return runCatching { StatFs(directory.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
    }
}
