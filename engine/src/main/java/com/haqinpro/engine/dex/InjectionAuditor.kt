package com.haqinpro.engine.dex

import com.haqinpro.core.model.PayloadConfig
import com.haqinpro.engine.zip.ZipArchive
import java.io.File
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** Where one planned hook landed in the delivered package, if at all. */
data class AuditEntry(
    val target: String,
    val dex: String?,
    val hooked: Boolean,
)

/**
 * Proof that the injection survived the whole pipeline.
 *
 * Every earlier check inspects an intermediate: the in-memory dex after patching, the manifest
 * before repacking, the signature after signing. This one reopens the **final** file, finds the
 * payload class and confirms each planned target still calls it — the only check that can catch a
 * builder that dropped the added dex or replaced the wrong one.
 */
data class InjectionAudit(
    val payloadDex: String?,
    val entries: List<AuditEntry>,
    val metaKeys: List<String>,
    /** The settings the runtime will actually read, decoded from the delivered payload. */
    val config: PayloadConfig? = null,
    val configIssue: String? = null,
    /** False when protection encrypts the settings, so plaintext is not expected. */
    val configRequired: Boolean = true,
) {
    val missing: List<AuditEntry> get() = entries.filter { !it.hooked }
    val ok: Boolean
        get() = payloadDex != null && missing.isEmpty() && configIssue == null &&
            (!configRequired || config != null)

    fun summaryAr(): String = when {
        payloadDex == null -> "لم يُعثر على حمولة الحقن في الحزمة النهائية"
        configIssue != null -> configIssue
        config == null && configRequired -> "لم يُعثر على إعدادات الحمولة داخل $payloadDex"
        missing.isNotEmpty() -> "الحقن مفقود في ${missing.size} من ${entries.size}: " +
            missing.joinToString("، ") { DexAnalyzer.classNameOf(it.target) }
        else -> "الحقن مؤكد في ${entries.size} هدفاً داخل $payloadDex"
    }
}

class InjectionAuditor {

    fun audit(
        apk: File,
        targets: Collection<String>,
        hookClass: String,
        expectedPackage: String? = null,
        configRequired: Boolean = true,
    ): InjectionAudit {
        // Callers pass either a descriptor (`Lx/y/Hook;`) or a dotted name.
        val hookDescriptor = if (hookClass.startsWith("L") && hookClass.endsWith(";")) {
            hookClass
        } else {
            DexAnalyzer.descriptorOf(hookClass)
        }
        val planned = targets.filter { it.isNotBlank() }.map(::descriptor).distinct()
        var payloadDex: String? = null
        var config: PayloadConfig? = null
        val found = mutableMapOf<String, AuditEntry>()
        var metaData: Map<String, String> = emptyMap()

        ZipArchive.open(apk).use { archive ->
            val manifest = archive.entry("AndroidManifest.xml")
            if (manifest != null) {
                metaData = runCatching {
                    com.haqinpro.engine.axml.AndroidManifest.parse(archive.read(manifest)).metaData()
                }.getOrDefault(emptyMap())
            }
            val dexEntries = archive.entries.filter { it.name.matches(DEX_NAME) }.sortedBy { it.name }
            for (entry in dexEntries) {
                val bytes = runCatching { archive.read(entry) }.getOrNull() ?: continue
                val dex = runCatching { DexAnalyzer.openDex(bytes) }.getOrNull() ?: continue
                if (payloadDex == null && dex.classes.any { it.type == hookDescriptor }) {
                    payloadDex = entry.name
                    config = runCatching { findConfig(bytes) }.getOrNull()
                        ?: metaData.entries
                            .firstOrNull { it.key.endsWith(PayloadConfig.META_SUFFIX) }
                            ?.let { PayloadConfig.decode(it.value) }
                }
                for (classDef in dex.classes) {
                    if (classDef.type !in planned) continue
                    found[classDef.type] = AuditEntry(
                        target = classDef.type,
                        dex = entry.name,
                        hooked = callsHook(classDef, hookDescriptor),
                    )
                }
            }
        }

        val entries = planned.map { target ->
            found[target] ?: AuditEntry(target = target, dex = null, hooked = false)
        }
        return InjectionAudit(
            payloadDex = payloadDex,
            entries = entries,
            metaKeys = metaData.keys.toList(),
            config = config,
            configIssue = configIssue(config, expectedPackage, planned, configRequired),
            configRequired = configRequired,
        )
    }

    /**
     * The settings are one JSON string constant in the payload dex. Scanning the raw bytes avoids
     * depending on the string table layout and works for obfuscated payloads too.
     */
    private fun findConfig(dex: ByteArray): PayloadConfig? {
        val text = String(dex, Charsets.ISO_8859_1)
        var from = 0
        while (true) {
            val start = text.indexOf(CONFIG_START, from)
            if (start < 0) return null
            val end = jsonEnd(text, start)
            if (end > start) {
                val json = String(
                    text.substring(start, end + 1).toByteArray(Charsets.ISO_8859_1),
                    Charsets.UTF_8,
                )
                PayloadConfig.decode(json)?.let { return it }
            }
            from = start + 1
        }
    }

    /** Walks the object counting braces, skipping the ones inside string literals. */
    private fun jsonEnd(text: String, start: Int): Int {
        var depth = 0
        var inString = false
        var escaped = false
        for (index in start until text.length) {
            val char = text[index]
            when {
                escaped -> escaped = false
                char == '\\' && inString -> escaped = true
                char == '"' -> inString = !inString
                inString -> Unit
                char == '{' -> depth++
                char == '}' -> {
                    depth--
                    if (depth == 0) return index
                }
            }
        }
        return -1
    }

    /**
     * The payload reads its settings from one embedded JSON string; if that string is stale, the
     * dialog the user configured never appears even though every other check passes.
     */
    private fun configIssue(
        config: PayloadConfig?,
        expectedPackage: String?,
        planned: List<String>,
        configRequired: Boolean,
    ): String? {
        if (config == null) return null
        if (expectedPackage != null && config.pkg != expectedPackage) {
            return "إعدادات الحمولة لحزمة أخرى: ${config.pkg} بدل $expectedPackage"
        }
        if (planned.isNotEmpty()) {
            val configured = config.targets.map(::descriptor).toSet()
            val unexpected = configured - planned.toSet()
            if (configured.isEmpty()) return "إعدادات الحمولة لا تستهدف أي شاشة"
            if (unexpected.isNotEmpty()) {
                return "إعدادات الحمولة تستهدف شاشات غير مخطَّطة: " +
                    unexpected.joinToString("، ") { DexAnalyzer.classNameOf(it) }
            }
        }
        return null
    }

    private fun descriptor(name: String): String =
        if (name.startsWith("L") && name.endsWith(";")) name else DexAnalyzer.descriptorOf(name)

    /** Any surviving call into the payload counts: targets differ (onCreate, menu, attach). */
    private fun callsHook(classDef: ClassDef, hookDescriptor: String): Boolean =
        classDef.methods.any { method ->
            val implementation = method.implementation ?: return@any false
            implementation.instructions.any { instruction ->
                if (instruction !is ReferenceInstruction) return@any false
                val reference = instruction.reference
                reference is MethodReference && reference.definingClass == hookDescriptor
            }
        }

    private companion object {
        val DEX_NAME = Regex("""classes\d*\.dex""")
        const val CONFIG_START = "{\"v\":" 
    }
}
