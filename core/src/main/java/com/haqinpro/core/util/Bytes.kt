package com.haqinpro.core.util

object Bytes {

    fun readU16LE(data: ByteArray, offset: Int): Int =
        (data[offset].toInt() and 0xFF) or ((data[offset + 1].toInt() and 0xFF) shl 8)

    fun readU32LE(data: ByteArray, offset: Int): Long =
        (data[offset].toLong() and 0xFF) or
            ((data[offset + 1].toLong() and 0xFF) shl 8) or
            ((data[offset + 2].toLong() and 0xFF) shl 16) or
            ((data[offset + 3].toLong() and 0xFF) shl 24)

    fun readS32LE(data: ByteArray, offset: Int): Int = readU32LE(data, offset).toInt()

    fun writeU16LE(data: ByteArray, offset: Int, value: Int) {
        data[offset] = (value and 0xFF).toByte()
        data[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    fun writeU32LE(data: ByteArray, offset: Int, value: Long) {
        data[offset] = (value and 0xFF).toByte()
        data[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        data[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        data[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    fun writeU32LE(data: ByteArray, offset: Int, value: Int) = writeU32LE(data, offset, value.toLong() and 0xFFFFFFFFL)

    /** Grows [array] to at least [size] bytes, preserving content. */
    fun grow(array: ByteArray, size: Int): ByteArray =
        if (array.size >= size) array else array.copyOf(size)
}
