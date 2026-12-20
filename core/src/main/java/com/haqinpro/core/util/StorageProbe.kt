package com.haqinpro.core.util

import java.io.File

/**
 * Supplies the free space available for a workspace directory.
 *
 * Kept as an interface so the Android layer can ask the platform how much space it can really
 * reclaim (`StorageManager`), while plain JVM tests can supply a fixed value.
 */
fun interface StorageProbe {
    fun availableBytes(directory: File): Long
}
