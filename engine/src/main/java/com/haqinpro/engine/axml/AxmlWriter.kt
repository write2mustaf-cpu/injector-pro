package com.haqinpro.engine.axml

import com.haqinpro.core.util.Bytes
import java.io.ByteArrayOutputStream

/**
 * Serializer for binary XML. It rebuilds the string pool and the resource map so that
 * newly added android:* attributes keep their platform resource ids (without which the
 * framework silently ignores them).
 */
object AxmlWriter {

    private const val RES_XML_TYPE = 0x0003
    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180
    private const val RES_XML_START_NAMESPACE_TYPE = 0x0100
    private const val RES_XML_END_NAMESPACE_TYPE = 0x0101
    private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    private const val RES_XML_END_ELEMENT_TYPE = 0x0103

    fun write(document: AxmlDocument): ByteArray {
        val pool = StringPoolBuilder()
        val resourceIds = mutableMapOf<String, Int>()

        fun register(name: String, resourceId: Int) {
            pool.intern(name)
            if (resourceId != 0) {
                val existing = resourceIds[name]
                if (existing == null || existing == 0) resourceIds[name] = resourceId
            }
        }

        for (namespace in document.namespaces) {
            pool.intern(namespace.prefix)
            pool.intern(namespace.uri)
        }

        fun collect(element: XmlElement) {
            pool.intern(element.name)
            element.namespace?.let { pool.intern(it) }
            for (attribute in element.attributes) {
                attribute.namespace?.let { pool.intern(it) }
                val knownId = document.resourceIdOf(attribute.name)
                val resourceId = if (attribute.resourceId != 0) attribute.resourceId else knownId
                register(attribute.name, resourceId)
                when (val value = attribute.value) {
                    is AttrValue.Text -> pool.intern(value.value)
                    else -> Unit
                }
            }
            element.children.forEach { collect(it) }
        }
        collect(document.root)

        val poolBytes = pool.encode()
        val resourceMapBytes = encodeResourceMap(pool, resourceIds)
        val body = ByteArrayOutputStream()

        for (namespace in document.namespaces) {
            body.write(namespaceChunk(RES_XML_START_NAMESPACE_TYPE, pool.indexOf(namespace.prefix), pool.indexOf(namespace.uri)))
        }

        fun emit(element: XmlElement) {
            body.write(startElementChunk(element, pool, resourceIds))
            element.children.forEach { child ->
                if (child.name == "#text") {
                    val text = child.attribute("text", null)?.value?.asText() ?: ""
                    body.write(cdataChunk(pool.intern(text)))
                } else {
                    emit(child)
                }
            }
            body.write(endElementChunk(element, pool))
        }
        emit(document.root)

        for (namespace in document.namespaces.asReversed()) {
            body.write(namespaceChunk(RES_XML_END_NAMESPACE_TYPE, pool.indexOf(namespace.prefix), pool.indexOf(namespace.uri)))
        }

        val bodyBytes = body.toByteArray()
        val headerSize = 8
        val total = headerSize + poolBytes.size + resourceMapBytes.size + bodyBytes.size
        val out = ByteArrayOutputStream(total)
        val header = ByteArray(headerSize)
        Bytes.writeU16LE(header, 0, RES_XML_TYPE)
        Bytes.writeU16LE(header, 2, headerSize)
        Bytes.writeU32LE(header, 4, total)
        out.write(header)
        out.write(poolBytes)
        out.write(resourceMapBytes)
        out.write(bodyBytes)
        return out.toByteArray()
    }

    private fun encodeResourceMap(pool: StringPoolBuilder, resourceIds: Map<String, Int>): ByteArray {
        if (resourceIds.isEmpty()) return ByteArray(0)
        val highest = resourceIds.keys.maxOf { pool.indexOf(it) }
        val count = highest + 1
        val size = 8 + count * 4
        val chunk = ByteArray(size)
        Bytes.writeU16LE(chunk, 0, RES_XML_RESOURCE_MAP_TYPE)
        Bytes.writeU16LE(chunk, 2, 8)
        Bytes.writeU32LE(chunk, 4, size)
        for ((name, id) in resourceIds) {
            val index = pool.indexOf(name)
            if (index in 0 until count) {
                Bytes.writeU32LE(chunk, 8 + index * 4, id)
            }
        }
        return chunk
    }

    private fun namespaceChunk(type: Int, prefixIndex: Int, uriIndex: Int): ByteArray {
        val chunk = ByteArray(24)
        Bytes.writeU16LE(chunk, 0, type)
        Bytes.writeU16LE(chunk, 2, 16)
        Bytes.writeU32LE(chunk, 4, 24)
        Bytes.writeU32LE(chunk, 8, 0xFFFFFFFFL)
        Bytes.writeU32LE(chunk, 12, 0xFFFFFFFFL)
        Bytes.writeU32LE(chunk, 16, prefixIndex)
        Bytes.writeU32LE(chunk, 20, uriIndex)
        return chunk
    }

    private fun startElementChunk(
        element: XmlElement,
        pool: StringPoolBuilder,
        resourceIds: Map<String, Int>,
    ): ByteArray {
        val attributes = element.attributes
        val chunk = ByteArray(36 + attributes.size * 20)
        Bytes.writeU16LE(chunk, 0, RES_XML_START_ELEMENT_TYPE)
        Bytes.writeU16LE(chunk, 2, 16)
        Bytes.writeU32LE(chunk, 4, chunk.size)
        Bytes.writeU32LE(chunk, 8, 0xFFFFFFFFL)
        Bytes.writeU32LE(chunk, 12, 0xFFFFFFFFL)
        Bytes.writeU32LE(chunk, 16, (element.namespace?.let { pool.indexOf(it).toLong() } ?: 0xFFFFFFFFL))
        Bytes.writeU32LE(chunk, 20, pool.indexOf(element.name))
        Bytes.writeU16LE(chunk, 24, 20)
        Bytes.writeU16LE(chunk, 26, 20)
        Bytes.writeU16LE(chunk, 28, attributes.size)
        Bytes.writeU16LE(chunk, 30, 0)
        Bytes.writeU16LE(chunk, 32, 0)
        Bytes.writeU16LE(chunk, 34, 0)

        var offset = 36
        for (attribute in attributes) {
            val nsIndex = attribute.namespace?.let { pool.indexOf(it) } ?: -1
            val nameIndex = pool.indexOf(attribute.name)
            val value = attribute.value
            var rawIndex = -1
            var dataType: Int
            var data: Long
            when (value) {
                is AttrValue.Text -> {
                    rawIndex = pool.indexOf(value.value)
                    dataType = AttrValue.TYPE_STRING
                    data = rawIndex.toLong()
                }
                is AttrValue.Bool -> {
                    dataType = AttrValue.TYPE_INT_BOOLEAN
                    data = if (value.value) 0xFFFFFFFFL else 0L
                }
                is AttrValue.IntValue -> {
                    dataType = value.type
                    data = value.data
                }
                is AttrValue.Reference -> {
                    dataType = AttrValue.TYPE_REFERENCE
                    data = value.id
                }
                is AttrValue.FloatValue -> {
                    dataType = AttrValue.TYPE_FLOAT
                    data = java.lang.Float.floatToIntBits(value.value).toLong() and 0xFFFFFFFFL
                }
                AttrValue.Null -> {
                    dataType = AttrValue.TYPE_NULL
                    data = 0
                }
            }
            Bytes.writeU32LE(chunk, offset, if (nsIndex >= 0) nsIndex.toLong() else 0xFFFFFFFFL)
            Bytes.writeU32LE(chunk, offset + 4, nameIndex)
            Bytes.writeU32LE(chunk, offset + 8, if (rawIndex >= 0) rawIndex.toLong() else 0xFFFFFFFFL)
            Bytes.writeU16LE(chunk, offset + 12, 8)
            chunk[offset + 14] = 0
            chunk[offset + 15] = dataType.toByte()
            Bytes.writeU32LE(chunk, offset + 16, data)
            offset += 20
        }
        return chunk
    }

    private fun endElementChunk(element: XmlElement, pool: StringPoolBuilder): ByteArray {
        val chunk = ByteArray(24)
        Bytes.writeU16LE(chunk, 0, RES_XML_END_ELEMENT_TYPE)
        Bytes.writeU16LE(chunk, 2, 16)
        Bytes.writeU32LE(chunk, 4, 24)
        Bytes.writeU32LE(chunk, 8, 0xFFFFFFFFL)
        Bytes.writeU32LE(chunk, 12, 0xFFFFFFFFL)
        Bytes.writeU32LE(chunk, 16, (element.namespace?.let { pool.indexOf(it).toLong() } ?: 0xFFFFFFFFL))
        Bytes.writeU32LE(chunk, 20, pool.indexOf(element.name))
        return chunk
    }

    private fun cdataChunk(textIndex: Int): ByteArray {
        val chunk = ByteArray(28)
        Bytes.writeU16LE(chunk, 0, 0x0104)
        Bytes.writeU16LE(chunk, 2, 16)
        Bytes.writeU32LE(chunk, 4, 28)
        Bytes.writeU32LE(chunk, 8, 0xFFFFFFFFL)
        Bytes.writeU32LE(chunk, 12, 0xFFFFFFFFL)
        Bytes.writeU32LE(chunk, 16, textIndex)
        Bytes.writeU16LE(chunk, 20, 8)
        chunk[22] = 0
        chunk[23] = 0
        Bytes.writeU32LE(chunk, 24, 0)
        return chunk
    }

    private class StringPoolBuilder {
        private val values = mutableListOf<String>()
        private val index = HashMap<String, Int>()

        fun intern(value: String): Int {
            val existing = index[value]
            if (existing != null) return existing
            val next = values.size
            values.add(value)
            index[value] = next
            return next
        }

        fun indexOf(value: String): Int = index[value] ?: -1

        fun encode(): ByteArray {
            val data = ByteArrayOutputStream()
            val offsets = IntArray(values.size)
            for (i in values.indices) {
                offsets[i] = data.size()
                val encoded = values[i].toByteArray(Charsets.UTF_16LE)
                val units = encoded.size / 2
                if (units <= 0x7FFF) {
                    data.write(units and 0xFF)
                    data.write((units ushr 8) and 0xFF)
                } else {
                    data.write(0x80 or ((units ushr 24) and 0x7F))
                    data.write((units ushr 16) and 0xFF)
                    data.write((units ushr 8) and 0xFF)
                    data.write(units and 0xFF)
                }
                data.write(encoded)
                data.write(0)
                data.write(0)
            }
            while (data.size() % 4 != 0) data.write(0)
            val dataBytes = data.toByteArray()

            val headerSize = 28
            val stringsStart = headerSize + values.size * 4
            val totalSize = stringsStart + dataBytes.size
            val chunk = ByteArray(totalSize)
            Bytes.writeU16LE(chunk, 0, RES_STRING_POOL_TYPE)
            Bytes.writeU16LE(chunk, 2, headerSize)
            Bytes.writeU32LE(chunk, 4, totalSize)
            Bytes.writeU32LE(chunk, 8, values.size)
            Bytes.writeU32LE(chunk, 12, 0)
            // UTF-16 pool: identical to what aapt2 emits, which keeps every consumer happy.
            Bytes.writeU32LE(chunk, 16, 0)
            Bytes.writeU32LE(chunk, 20, stringsStart)
            Bytes.writeU32LE(chunk, 24, 0)
            for (i in offsets.indices) {
                Bytes.writeU32LE(chunk, headerSize + i * 4, offsets[i])
            }
            System.arraycopy(dataBytes, 0, chunk, stringsStart, dataBytes.size)
            return chunk
        }
    }
}
