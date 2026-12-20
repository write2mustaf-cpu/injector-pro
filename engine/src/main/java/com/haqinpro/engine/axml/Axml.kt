package com.haqinpro.engine.axml

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.util.Bytes

const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

/** Typed value of a binary XML attribute. */
sealed class AttrValue {
    data class Text(val value: String) : AttrValue()
    data class IntValue(val type: Int, val data: Long) : AttrValue()
    data class Bool(val value: Boolean) : AttrValue()
    data class Reference(val id: Long) : AttrValue()
    data class FloatValue(val value: Float) : AttrValue()
    object Null : AttrValue()

    fun asText(): String = when (this) {
        is Text -> value
        is IntValue -> when (type) {
            TYPE_INT_DEC -> data.toString()
            TYPE_INT_HEX -> "0x" + java.lang.Long.toHexString(data)
            else -> data.toString()
        }
        is Bool -> if (value) "true" else "false"
        is Reference -> "@0x" + java.lang.Long.toHexString(id)
        is FloatValue -> value.toString()
        Null -> ""
    }

    fun asBoolean(fallback: Boolean = false): Boolean = when (this) {
        is Bool -> value
        is Text -> value.equals("true", ignoreCase = true)
        is IntValue -> data != 0L
        else -> fallback
    }

    fun asInt(fallback: Int): Int = when (this) {
        is IntValue -> data.toInt()
        is Text -> value.toIntOrNull() ?: fallback
        is Bool -> if (value) 1 else 0
        else -> fallback
    }

    fun asString(): String? = when (this) {
        is Text -> value
        is IntValue -> data.toString()
        is Bool -> if (value) "true" else "false"
        is Reference -> "@" + java.lang.Long.toHexString(id)
        is FloatValue -> value.toString()
        Null -> null
    }

    companion object {
        const val TYPE_NULL = 0x00
        const val TYPE_REFERENCE = 0x01
        const val TYPE_ATTRIBUTE = 0x02
        const val TYPE_STRING = 0x03
        const val TYPE_FLOAT = 0x04
        const val TYPE_DIMENSION = 0x05
        const val TYPE_FRACTION = 0x06
        const val TYPE_INT_DEC = 0x10
        const val TYPE_INT_HEX = 0x11
        const val TYPE_INT_BOOLEAN = 0x12
    }
}

class XmlAttribute(
    var namespace: String?,
    var name: String,
    var value: AttrValue,
    var resourceId: Int = 0,
)

class XmlElement(
    var name: String,
    var namespace: String? = null,
) {
    val attributes: MutableList<XmlAttribute> = mutableListOf()
    val children: MutableList<XmlElement> = mutableListOf()

    fun attribute(name: String, namespace: String? = ANDROID_NS): XmlAttribute? =
        attributes.firstOrNull { it.name == name && it.namespace == namespace }

    fun android(name: String): AttrValue? = attribute(name, ANDROID_NS)?.value

    fun androidText(name: String): String? = android(name)?.asString()

    fun setAndroid(name: String, value: String): XmlElement {
        val existing = attribute(name, ANDROID_NS)
        if (existing != null) {
            existing.value = AttrValue.Text(value)
        } else {
            attributes.add(XmlAttribute(ANDROID_NS, name, AttrValue.Text(value), AttrIds.of(name)))
        }
        return this
    }

    fun setAndroid(name: String, value: Int, hex: Boolean = false): XmlElement {
        val existing = attribute(name, ANDROID_NS)
        val typed = AttrValue.IntValue(if (hex) AttrValue.TYPE_INT_HEX else AttrValue.TYPE_INT_DEC, value.toLong())
        if (existing != null) {
            existing.value = typed
        } else {
            attributes.add(XmlAttribute(ANDROID_NS, name, typed, AttrIds.of(name)))
        }
        return this
    }

    fun setAndroidBoolean(name: String, value: Boolean): XmlElement {
        val existing = attribute(name, ANDROID_NS)
        val typed = AttrValue.Bool(value)
        if (existing != null) {
            existing.value = typed
        } else {
            attributes.add(XmlAttribute(ANDROID_NS, name, typed, AttrIds.of(name)))
        }
        return this
    }

    fun setPlain(name: String, value: String): XmlElement {
        val existing = attribute(name, null)
        if (existing != null) {
            existing.value = AttrValue.Text(value)
        } else {
            attributes.add(XmlAttribute(null, name, AttrValue.Text(value)))
        }
        return this
    }

    fun removeAndroid(name: String): Boolean =
        attributes.removeAll { it.name == name && it.namespace == ANDROID_NS }

    fun child(tag: String): XmlElement? = children.firstOrNull { it.name == tag }

    fun childrenNamed(tag: String): List<XmlElement> = children.filter { it.name == tag }

    fun requireChild(tag: String, errorCode: ErrorCode = ErrorCode.MANIFEST_UNPARSEABLE): XmlElement =
        child(tag) ?: throw EngineException(errorCode, "الوسم <$tag> غير موجود")

    fun addChild(element: XmlElement): XmlElement {
        children.add(element)
        return element
    }
}

class XmlNamespace(val prefix: String, val uri: String)

class AxmlDocument(
    val strings: List<String>,
    val resourceMap: List<Int>,
    val namespaces: List<XmlNamespace>,
    val root: XmlElement,
) {
    fun resourceIdOf(name: String): Int {
        val index = strings.indexOf(name)
        return if (index in resourceMap.indices) resourceMap[index] else AttrIds.of(name)
    }
}

/** Well known android:* attribute resource ids, needed when new attributes are added. */
object AttrIds {
    private val table = mapOf(
        "theme" to 0x01010000,
        "label" to 0x01010001,
        "icon" to 0x01010002,
        "name" to 0x01010003,
        "permission" to 0x01010006,
        "readPermission" to 0x01010007,
        "writePermission" to 0x01010008,
        "protectionLevel" to 0x01010009,
        "permissionGroup" to 0x0101000a,
        "sharedUserId" to 0x0101000b,
        "hasCode" to 0x0101000c,
        "enabled" to 0x0101000e,
        "debuggable" to 0x0101000f,
        "exported" to 0x01010010,
        "process" to 0x01010011,
        "taskAffinity" to 0x01010012,
        "multiprocess" to 0x01010013,
        "finishOnTaskLaunch" to 0x01010014,
        "clearTaskOnLaunch" to 0x01010015,
        "stateNotNeeded" to 0x01010016,
        "excludeFromRecents" to 0x01010017,
        "authorities" to 0x01010018,
        "syncable" to 0x01010019,
        "initOrder" to 0x0101001a,
        "grantUriPermissions" to 0x0101001b,
        "priority" to 0x0101001c,
        "launchMode" to 0x0101001d,
        "screenOrientation" to 0x0101001e,
        "configChanges" to 0x0101001f,
        "description" to 0x01010020,
        "targetPackage" to 0x01010021,
        "handleProfiling" to 0x01010022,
        "functionalTest" to 0x01010023,
        "value" to 0x01010024,
        "resource" to 0x01010025,
        "mimeType" to 0x01010026,
        "scheme" to 0x01010027,
        "host" to 0x01010028,
        "port" to 0x01010029,
        "path" to 0x0101002a,
        "pathPrefix" to 0x0101002b,
        "pathPattern" to 0x0101002c,
        "allowBackup" to 0x01010280,
        "versionCode" to 0x0101021b,
        "versionName" to 0x0101021c,
        "minSdkVersion" to 0x0101020c,
        "targetSdkVersion" to 0x01010270,
        "maxSdkVersion" to 0x01010271,
        "installLocation" to 0x010102b7,
        "largeHeap" to 0x0101020d,
        "extractNativeLibs" to 0x010104ea,
        "usesCleartextTraffic" to 0x010104ec,
        "parentActivityName" to 0x010103a7,
        "isSplitRequired" to 0x01010591,
        "fullBackupContent" to 0x010104eb,
        "networkSecurityConfig" to 0x01010527,
        "requestLegacyExternalStorage" to 0x01010603,
        "preserveLegacyExternalStorage" to 0x01010604,
        "debuggable_app" to 0x0101000f,
        "supportsRtl" to 0x010103af,
        "hardwareAccelerated" to 0x010102d3,
        "noHistory" to 0x0101022d,
        "allowTaskReparenting" to 0x01010204,
        "alwaysRetainTaskState" to 0x01010203,
        "windowSoftInputMode" to 0x0101022b,
        "foregroundServiceType" to 0x01010599,
        "directBootAware" to 0x01010505,
    )

    fun of(name: String): Int = table[name] ?: 0
}

/**
 * Parser for Android's binary XML (AXML). The parser is tolerant: unknown chunks are
 * skipped, malformed attributes are dropped, and only a truly unreadable document
 * raises [ErrorCode.MANIFEST_UNPARSEABLE].
 */
object AxmlParser {

    private const val RES_XML_TYPE = 0x0003
    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180
    private const val RES_XML_START_NAMESPACE_TYPE = 0x0100
    private const val RES_XML_END_NAMESPACE_TYPE = 0x0101
    private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    private const val RES_XML_END_ELEMENT_TYPE = 0x0103
    private const val RES_XML_CDATA_TYPE = 0x0104

    fun parse(bytes: ByteArray): AxmlDocument {
        try {
            return parseInternal(bytes)
        } catch (error: EngineException) {
            throw error
        } catch (error: Throwable) {
            throw EngineException.wrap(ErrorCode.MANIFEST_UNPARSEABLE, error, error.message)
        }
    }

    private fun parseInternal(bytes: ByteArray): AxmlDocument {
        if (bytes.size < 8) throw EngineException(ErrorCode.MANIFEST_UNPARSEABLE, "ملف صغير جداً")
        val type = Bytes.readU16LE(bytes, 0)
        if (type != RES_XML_TYPE) {
            throw EngineException(ErrorCode.MANIFEST_UNPARSEABLE, "ليس ملف XML ثنائي (type=$type)")
        }
        val headerSize = Bytes.readU16LE(bytes, 2)
        val totalSize = Bytes.readU32LE(bytes, 4).toInt().let {
            if (it <= 0 || it > bytes.size) bytes.size else it
        }

        var strings: List<String> = emptyList()
        var resourceMap: List<Int> = emptyList()
        val namespaces = mutableListOf<XmlNamespace>()
        val stack = ArrayDeque<XmlElement>()
        var root: XmlElement? = null

        var offset = headerSize
        while (offset + 8 <= totalSize) {
            val chunkType = Bytes.readU16LE(bytes, offset)
            val chunkHeader = Bytes.readU16LE(bytes, offset + 2)
            val chunkSize = Bytes.readU32LE(bytes, offset + 4).toInt()
            if (chunkSize <= 0 || offset + chunkSize > bytes.size) break

            when (chunkType) {
                RES_STRING_POOL_TYPE -> strings = readStringPool(bytes, offset)
                RES_XML_RESOURCE_MAP_TYPE -> {
                    val count = (chunkSize - chunkHeader) / 4
                    resourceMap = (0 until count).map {
                        Bytes.readU32LE(bytes, offset + chunkHeader + it * 4).toInt()
                    }
                }
                RES_XML_START_NAMESPACE_TYPE -> {
                    val prefix = stringAt(strings, Bytes.readU32LE(bytes, offset + 16).toInt())
                    val uri = stringAt(strings, Bytes.readU32LE(bytes, offset + 20).toInt())
                    if (uri.isNotEmpty()) namespaces.add(XmlNamespace(prefix, uri))
                }
                RES_XML_END_NAMESPACE_TYPE -> Unit
                RES_XML_START_ELEMENT_TYPE -> {
                    val element = readElement(bytes, offset, chunkHeader, strings)
                    if (stack.isEmpty()) {
                        if (root == null) root = element
                    } else {
                        stack.last().children.add(element)
                    }
                    stack.addLast(element)
                }
                RES_XML_END_ELEMENT_TYPE -> {
                    if (stack.isNotEmpty()) stack.removeLast()
                }
                RES_XML_CDATA_TYPE -> {
                    val text = stringAt(strings, Bytes.readU32LE(bytes, offset + 16).toInt())
                    if (text.isNotEmpty() && stack.isNotEmpty()) {
                        val holder = XmlElement("#text")
                        holder.setPlain("text", text)
                        stack.last().children.add(holder)
                    }
                }
                else -> Unit
            }
            offset += chunkSize
        }

        val documentRoot = root
            ?: throw EngineException(ErrorCode.MANIFEST_UNPARSEABLE, "لا يوجد عنصر جذر")
        return AxmlDocument(strings, resourceMap, namespaces, documentRoot)
    }

    private fun readElement(
        bytes: ByteArray,
        chunkStart: Int,
        chunkHeader: Int,
        strings: List<String>,
    ): XmlElement {
        val nsIndex = Bytes.readU32LE(bytes, chunkStart + 16).toInt()
        val nameIndex = Bytes.readU32LE(bytes, chunkStart + 20).toInt()
        val attributeStart = Bytes.readU16LE(bytes, chunkStart + 24)
        val attributeSize = Bytes.readU16LE(bytes, chunkStart + 26).let { if (it < 20) 20 else it }
        val attributeCount = Bytes.readU16LE(bytes, chunkStart + 28)

        val element = XmlElement(
            name = stringAt(strings, nameIndex),
            namespace = stringAt(strings, nsIndex).ifEmpty { null },
        )
        val resolvedStart = if (attributeStart >= 20) attributeStart else 20
        val attributeOffset = chunkStart + 16 + resolvedStart
        for (i in 0 until attributeCount) {
            val entry = attributeOffset + i * attributeSize
            if (entry + 20 > bytes.size) break
            val attrNs = stringAt(strings, Bytes.readU32LE(bytes, entry).toInt()).ifEmpty { null }
            val attrName = stringAt(strings, Bytes.readU32LE(bytes, entry + 4).toInt())
            val rawIndex = Bytes.readU32LE(bytes, entry + 8).toInt()
            val dataType = bytes[entry + 15].toInt() and 0xFF
            val data = Bytes.readU32LE(bytes, entry + 16)
            val rawText = stringAt(strings, rawIndex)
            val value = when (dataType) {
                AttrValue.TYPE_STRING -> AttrValue.Text(rawText)
                AttrValue.TYPE_INT_BOOLEAN -> AttrValue.Bool(data != 0L)
                AttrValue.TYPE_REFERENCE -> AttrValue.Reference(data)
                AttrValue.TYPE_FLOAT -> AttrValue.FloatValue(java.lang.Float.intBitsToFloat(data.toInt()))
                AttrValue.TYPE_NULL -> AttrValue.Null
                else -> AttrValue.IntValue(dataType, data)
            }
            element.attributes.add(XmlAttribute(attrNs, attrName, value))
        }
        return element
    }

    fun readStringPool(bytes: ByteArray, chunkStart: Int): List<String> {
        val chunkHeader = Bytes.readU16LE(bytes, chunkStart + 2)
        val stringCount = Bytes.readU32LE(bytes, chunkStart + 8).toInt()
        val flags = Bytes.readU32LE(bytes, chunkStart + 16).toInt()
        val stringsStart = Bytes.readU32LE(bytes, chunkStart + 20).toInt()
        val utf8 = flags and (1 shl 8) != 0
        val result = ArrayList<String>(stringCount)
        for (i in 0 until stringCount) {
            val offsetIndex = chunkStart + chunkHeader + i * 4
            if (offsetIndex + 4 > bytes.size) break
            var position = chunkStart + stringsStart + Bytes.readU32LE(bytes, offsetIndex).toInt()
            if (position < 0 || position >= bytes.size) {
                result.add("")
                continue
            }
            if (utf8) {
                var length = bytes[position].toInt() and 0xFF
                position++
                if (length and 0x80 != 0) {
                    length = ((length and 0x7F) shl 8) or (bytes[position].toInt() and 0xFF)
                    position++
                }
                if (position + length > bytes.size) {
                    result.add("")
                    continue
                }
                result.add(String(bytes, position, length, Charsets.UTF_8))
            } else {
                var length = Bytes.readU16LE(bytes, position)
                position += 2
                if (length and 0x8000 != 0) {
                    length = ((length and 0x7FFF) shl 16) or Bytes.readU16LE(bytes, position)
                    position += 2
                }
                val byteLength = minOf(length * 2, bytes.size - position)
                result.add(String(bytes, position, byteLength, Charsets.UTF_16LE))
            }
        }
        return result
    }

    private fun stringAt(strings: List<String>, index: Int): String =
        if (index in strings.indices) strings[index] else ""
}
