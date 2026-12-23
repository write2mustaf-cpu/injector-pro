package com.haqinpro.engine.axml

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode

data class ManifestActivity(
    val element: XmlElement,
    val name: String,
    val fullName: String,
    val isLauncher: Boolean,
    val exported: Boolean,
    val hasIntentFilter: Boolean,
)

/**
 * Typed, mutable view over AndroidManifest.xml. All mutations are applied to the
 * binary XML tree and serialized back with [AxmlWriter].
 */
class AndroidManifest(val document: AxmlDocument) {

    val root: XmlElement = document.root

    val packageName: String = root.attribute("package", null)?.value?.asString()
        ?: throw EngineException(ErrorCode.MANIFEST_UNPARSEABLE, "لا يوجد اسم حزمة")

    val versionCode: Long = root.android("versionCode")?.let { value ->
        when (value) {
            is AttrValue.IntValue -> value.data
            else -> value.asString()?.toLongOrNull() ?: 0L
        }
    } ?: 0L

    val versionName: String = root.androidText("versionName") ?: ""

    // `<manifest split="config.arm64_v8a">` is a plain attribute; some tools add the android
    // namespace, so both spellings are accepted.
    private val splitAttribute = root.attribute("split", null) ?: root.attribute("split", ANDROID_NS)
    val isSplit: Boolean = splitAttribute != null

    val splitName: String? = splitAttribute?.value?.asString()

    val usesSdk: XmlElement? = root.child("uses-sdk")
    val minSdk: Int = usesSdk?.android("minSdkVersion")?.asInt(1) ?: 1
    val targetSdk: Int = usesSdk?.android("targetSdkVersion")?.asInt(minSdk) ?: minSdk

    val application: XmlElement = root.child("application")
        ?: throw EngineException(ErrorCode.MANIFEST_UNPARSEABLE, "لا يوجد وسم <application>")

    val applicationClassName: String? = application.androidText("name")?.let { qualify(it) }

    val extractNativeLibs: Boolean = application.android("extractNativeLibs")?.asBoolean(true) ?: true

    val permissions: List<String> = root.childrenNamed("uses-permission")
        .mapNotNull { it.androidText("name") }

    val activities: List<ManifestActivity> = application.childrenNamed("activity").map { element ->
        val rawName = element.androidText("name") ?: ""
        val filters = element.childrenNamed("intent-filter")
        val actions = filters.flatMap { it.childrenNamed("action") }
            .mapNotNull { it.androidText("name") }
        val categories = filters.flatMap { it.childrenNamed("category") }
            .mapNotNull { it.androidText("name") }
        val launcher = actions.contains("android.intent.action.MAIN") &&
            categories.contains("android.intent.category.LAUNCHER")
        ManifestActivity(
            element = element,
            name = rawName,
            fullName = qualify(rawName),
            isLauncher = launcher,
            exported = element.android("exported")?.asBoolean(false) ?: false,
            hasIntentFilter = filters.isNotEmpty(),
        )
    }

    val services: Int get() = application.childrenNamed("service").size
    val receivers: Int get() = application.childrenNamed("receiver").size
    val providers: Int get() = application.childrenNamed("provider").size

    fun qualify(name: String): String = when {
        name.startsWith(".") -> packageName + name
        !name.contains(".") -> "$packageName.$name"
        else -> name
    }

    fun addMetaData(name: String, value: String) {
        val existing = application.childrenNamed("meta-data")
            .firstOrNull { it.androidText("name") == name }
        if (existing != null) {
            existing.setAndroid("value", value)
            return
        }
        val element = XmlElement("meta-data")
        element.setAndroid("name", name)
        element.setAndroid("value", value)
        application.addChild(element)
    }

    fun removeMetaData(name: String) {
        application.children.removeAll {
            it.name == "meta-data" && it.androidText("name") == name
        }
    }

    /** Declares an internal component (the injected page activity). */
    fun addActivity(fullName: String, exported: Boolean = false) {
        if (findActivity(fullName) != null) return
        val element = XmlElement("activity")
        element.setAndroid("name", fullName)
        element.setAndroidBoolean("exported", exported)
        application.addChild(element)
    }

    fun removeActivity(fullName: String) {
        application.children.removeAll {
            it.name == "activity" && (
                it.androidText("name") == fullName ||
                    (it.androidText("name")?.let { raw -> qualify(raw) } == fullName)
                )
        }
    }

    fun addPermission(name: String) {
        if (permissions.contains(name)) return
        val element = XmlElement("uses-permission")
        element.setAndroid("name", name)
        val index = root.children.indexOfLast { it.name == "uses-permission" }
        if (index >= 0) {
            root.children.add(index + 1, element)
        } else {
            root.children.add(0, element)
        }
    }

    fun removePermissions(predicate: (String) -> Boolean) {
        root.children.removeAll {
            it.name == "uses-permission" && it.androidText("name")?.let(predicate) == true
        }
    }

    /** Removes every meta-data entry whose name matches, used when stripping a payload. */
    fun removeMetaDataWhere(predicate: (String) -> Boolean) {
        application.children.removeAll {
            it.name == "meta-data" && it.androidText("name")?.let(predicate) == true
        }
    }

    fun metaDataNames(): List<String> =
        application.childrenNamed("meta-data").mapNotNull { it.androidText("name") }

    /** name -> value of every application meta-data entry that carries a value. */
    fun metaData(): Map<String, String> = application.childrenNamed("meta-data")
        .mapNotNull { element ->
            val name = element.androidText("name") ?: return@mapNotNull null
            val value = element.androidText("value")
                ?: element.androidText("resource")?.let { "@$it" }
                ?: return@mapNotNull null
            name to value
        }
        .toMap()

    fun setExtractNativeLibs(value: Boolean) {
        application.setAndroidBoolean("extractNativeLibs", value)
    }

    fun setApplicationName(name: String) {
        application.setAndroid("name", name)
    }

    fun findActivity(fullName: String): ManifestActivity? =
        activities.firstOrNull { it.fullName == fullName || it.name == fullName }

    fun toBytes(): ByteArray = AxmlWriter.write(document)

    fun toXmlString(): String = buildString { appendElement(root, 0, this) }

    private fun appendElement(element: XmlElement, depth: Int, out: StringBuilder) {
        val indent = "  ".repeat(depth)
        out.append(indent).append('<').append(element.name)
        for (attribute in element.attributes) {
            val prefix = if (attribute.namespace == ANDROID_NS) "android:" else ""
            val value = attribute.value.asText().replace("\"", "&quot;")
            out.append(' ').append(prefix).append(attribute.name).append("=\"").append(value).append('"')
        }
        if (element.children.isEmpty()) {
            out.append(" />\n")
            return
        }
        out.append(">\n")
        for (child in element.children) {
            if (child.name == "#text") {
                val text = child.attribute("text", null)?.value?.asText() ?: ""
                out.append(indent).append("  ").append(text).append('\n')
            } else {
                appendElement(child, depth + 1, out)
            }
        }
        out.append(indent).append("</").append(element.name).append(">\n")
    }

    companion object {
        fun parse(bytes: ByteArray): AndroidManifest = AndroidManifest(AxmlParser.parse(bytes))
    }
}
