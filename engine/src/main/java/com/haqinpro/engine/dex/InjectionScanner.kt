package com.haqinpro.engine.dex

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import java.io.ByteArrayInputStream
import java.io.File

/**
 * Finds payloads injected by earlier runs and removes them.
 *
 * A payload is recognisable by three independent markers, and a match on any of them is
 * reported: the manifest meta-data key (`x.h<token>.inj.CONFIG`), a dex that only contains
 * the payload package, and the `invoke-static` call sites that point at `Hook`.
 */
object InjectionScanner {

    private val PACKAGE_REGEX = Regex("""x\.h([0-9a-f]{16})\.inj""")
    private val DESCRIPTOR_REGEX = Regex("""Lx/h([0-9a-f]{16})/inj/""")
    private val HOOK_METHODS = setOf("run", "runApp", "attachBase")

    private fun packageOf(descriptor: String): String? =
        DESCRIPTOR_REGEX.find(descriptor)?.let { "x.h${it.groupValues[1]}.inj" }

    /** Package of a payload *hook* owner; other payload methods are ignored. */
    private fun hookOwnerPackage(descriptor: String): String? =
        if (descriptor.endsWith("/Hook;")) packageOf(descriptor) else null

    private fun descriptorPrefix(pkg: String): String = "L" + pkg.replace('.', '/') + "/"

    data class Found(
        val packageName: String,
        val token: String,
        val metaKeys: List<String>,
        /** Dex entries that exist only to carry the payload. */
        val payloadDexFiles: List<String>,
        /** Host dex entries that still call the hook. */
        val hookedDexFiles: List<String>,
        val hookCalls: Int,
    ) {
        val summaryAr: String
            get() = buildString {
                append(packageName)
                if (payloadDexFiles.isNotEmpty()) append(" · ${payloadDexFiles.size} dex")
                if (hookCalls > 0) append(" · $hookCalls استدعاء")
            }
    }

    fun scan(manifestMetaKeys: List<String>, dexFiles: List<Pair<String, File>>): List<Found> {
        val metaByPackage = manifestMetaKeys
            .mapNotNull { key -> PACKAGE_REGEX.find(key)?.let { it.value to key } }
            .groupBy({ it.first }, { it.second })

        val payloadDexByPackage = mutableMapOf<String, MutableList<String>>()
        val hookedDexByPackage = mutableMapOf<String, MutableList<String>>()
        val callsByPackage = mutableMapOf<String, Int>()

        for ((name, file) in dexFiles) {
            val info = inspect(file) ?: continue
            info.payloadPackages.forEach { pkg ->
                payloadDexByPackage.getOrPut(pkg) { mutableListOf() }.add(name)
            }
            info.hookCalls.forEach { (pkg, count) ->
                hookedDexByPackage.getOrPut(pkg) { mutableListOf() }.add(name)
                callsByPackage[pkg] = (callsByPackage[pkg] ?: 0) + count
            }
        }

        val packages = buildSet {
            addAll(metaByPackage.keys)
            addAll(payloadDexByPackage.keys)
            addAll(hookedDexByPackage.keys)
        }
        return packages.map { pkg ->
            Found(
                packageName = pkg,
                token = PACKAGE_REGEX.find(pkg)?.groupValues?.get(1) ?: "",
                metaKeys = metaByPackage[pkg].orEmpty(),
                payloadDexFiles = payloadDexByPackage[pkg].orEmpty().distinct(),
                hookedDexFiles = hookedDexByPackage[pkg].orEmpty().distinct(),
                hookCalls = callsByPackage[pkg] ?: 0,
            )
        }.sortedBy { it.packageName }
    }

    private class DexInfo(val payloadPackages: Set<String>, val hookCalls: Map<String, Int>)

    private fun inspect(file: File): DexInfo? = runCatching {
        val dex = DexBackedDexFile.fromInputStream(
            Opcodes.getDefault(), ByteArrayInputStream(file.readBytes())
        )
        val packages = mutableSetOf<String>()
        var hookCalls = 0
        val perPackage = mutableMapOf<String, Int>()
        for (classDef in dex.classes) {
            val owner = packageOf(classDef.type)
            if (owner != null) {
                // The payload calling its own Hook is not a host injection point.
                packages.add(owner)
                continue
            }
            for (method in classDef.methods) {
                val implementation = method.implementation ?: continue
                for (instruction in implementation.instructions) {
                    val reference = (instruction as? ReferenceInstruction)?.reference
                    if (reference !is MethodReference) continue
                    if (reference.name !in HOOK_METHODS) continue
                    val pkg = hookOwnerPackage(reference.definingClass) ?: continue
                    hookCalls++
                    perPackage[pkg] = (perPackage[pkg] ?: 0) + 1
                }
            }
        }
        DexInfo(packages, perPackage)
    }.getOrNull()

    /**
     * Replaces every hook call with NOPs of the same width so addresses, try blocks and
     * debug info stay valid. Returns only the dex files that actually changed.
     */
    fun strip(dexFiles: List<Pair<String, File>>, packages: Set<String>): Map<String, ByteArray> {
        val out = mutableMapOf<String, ByteArray>()
        for ((name, file) in dexFiles) {
            val stripped = stripFile(file, packages) ?: continue
            out[name] = stripped
        }
        return out
    }

    private fun stripFile(file: File, packages: Set<String>): ByteArray? {
        val dex = try {
            DexBackedDexFile.fromInputStream(
                Opcodes.getDefault(), ByteArrayInputStream(file.readBytes())
            )
        } catch (error: Throwable) {
            return null
        }
        var changed = false
        val classes = ArrayList<ClassDef>(dex.classes.size)
        for (classDef in dex.classes) {
            if (packages.any { classDef.type.startsWith(descriptorPrefix(it)) }) {
                // Payload classes are dropped entirely; the dex entry itself is removed later.
                changed = true
                continue
            }
            val patched = stripClass(classDef, packages) ?: classDef
            if (patched !== classDef) changed = true
            classes.add(patched)
        }
        if (!changed) return null
        return try {
            val pool = DexPool(Opcodes.getDefault())
            classes.forEach { pool.internClass(it) }
            val store = MemoryDataStore()
            pool.writeTo(store)
            val bytes = store.data
            store.close()
            bytes
        } catch (error: Throwable) {
            throw EngineException.wrap(ErrorCode.DEX_PARSE_FAILED, error, file.name)
        }
    }

    private fun stripClass(classDef: ClassDef, packages: Set<String>): ClassDef? {
        var changed = false

        fun patchMethod(method: Method): Method {
            val implementation = method.implementation ?: return method
            val instructions = implementation.instructions.toList()
            val rewritten = ArrayList<Instruction>(instructions.size)
            var hit = false
            for (instruction in instructions) {
                val reference = (instruction as? ReferenceInstruction)?.reference
                val isHook = reference is MethodReference &&
                    reference.name in HOOK_METHODS &&
                    hookOwnerPackage(reference.definingClass)?.let { packages.contains(it) } == true
                if (isHook && instruction.codeUnits == 3) {
                    hit = true
                    repeat(3) { rewritten.add(BuilderInstruction10x(Opcode.NOP)) }
                } else {
                    rewritten.add(instruction)
                }
            }
            if (!hit) return method
            val rebuilt = ImmutableMethodImplementation(
                implementation.registerCount,
                rewritten,
                implementation.tryBlocks.toList(),
                implementation.debugItems?.toList().orEmpty(),
            )
            return object : Method by method {
                override fun getImplementation() = rebuilt
            }
        }

        fun patch(methods: List<Method>): List<Method> = methods.map { method ->
            val patched = patchMethod(method)
            if (patched !== method) changed = true
            patched
        }

        val direct = patch(classDef.directMethods.toList())
        val virtual = patch(classDef.virtualMethods.toList())
        if (!changed) return null
        return object : ClassDef by classDef {
            override fun getDirectMethods() = direct
            override fun getVirtualMethods() = virtual
            override fun getMethods() = direct + virtual
        }
    }

    /** True when the dex only carries payload classes (safe to delete from the archive). */
    fun isPayloadOnly(file: File): Boolean = runCatching {
        val dex = DexBackedDexFile.fromInputStream(
            Opcodes.getDefault(), ByteArrayInputStream(file.readBytes())
        )
        val classes = dex.classes.map { it.type }
        classes.isNotEmpty() && classes.all { packageOf(it) != null }
    }.getOrDefault(false)

    fun packagesIn(bytes: ByteArray): Set<String> = runCatching {
        val dex = DexBackedDexFile.fromInputStream(
            Opcodes.getDefault(), ByteArrayInputStream(bytes)
        )
        dex.classes.mapNotNull { packageOf(it.type) }.toSet()
    }.getOrDefault(emptySet())
}
