package com.haqinpro.engine.dex

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ActivityKind
import com.haqinpro.core.model.Confidence
import com.haqinpro.core.model.DexInfo
import com.haqinpro.core.util.Bytes
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.ClassDef
import java.io.ByteArrayInputStream
import java.io.File

/** Header level facts about a dex file, read without parsing the whole structure. */
object DexHeaders {

    private const val HEADER_SIZE = 112

    fun info(name: String, bytes: ByteArray): DexInfo {
        if (bytes.size < HEADER_SIZE) {
            throw EngineException(ErrorCode.DEX_PARSE_FAILED, "$name أصغر من ترويسة dex")
        }
        if (bytes[0] != 'd'.code.toByte() || bytes[1] != 'e'.code.toByte() ||
            bytes[2] != 'x'.code.toByte() || bytes[3] != '\n'.code.toByte()
        ) {
            throw EngineException(ErrorCode.DEX_PARSE_FAILED, "$name ليس ملف dex")
        }
        val methodCount = Bytes.readU32LE(bytes, 88).toInt()
        val classCount = Bytes.readU32LE(bytes, 96).toInt()
        if (methodCount < 0 || methodCount > 0xFFFF) {
            throw EngineException(ErrorCode.DEX_PARSE_FAILED, "$name يحتوي عدد دوال غير صالح")
        }
        return DexInfo(
            name = name,
            classCount = classCount,
            methodCount = methodCount,
            sizeBytes = bytes.size.toLong(),
        )
    }

    fun info(name: String, file: File): DexInfo = info(name, file.readBytes())
}

/**
 * Whole application class index (descriptor -> superclass descriptor), built once per
 * analysis and used for inheritance based decisions instead of guessing from names.
 */
class ClassIndex(private val supers: Map<String, String?>) {

    fun superOf(descriptor: String): String? = supers[descriptor]

    fun chain(descriptor: String, maxDepth: Int = 64): List<String> {
        val result = ArrayList<String>()
        var current: String? = descriptor
        var depth = 0
        while (current != null && depth < maxDepth) {
            if (result.contains(current)) break
            result.add(current)
            current = supers[current]
            depth++
        }
        return result
    }

    fun kindOf(descriptor: String): ActivityKind {
        val chain = chain(descriptor)
        return when {
            chain.any { it == "Landroidx/appcompat/app/AppCompatActivity;" } -> ActivityKind.APPCOMPAT
            chain.any { it == "Landroidx/fragment/app/FragmentActivity;" } -> ActivityKind.FRAGMENT_ACTIVITY
            chain.any { it == "Landroidx/activity/ComponentActivity;" } -> ActivityKind.COMPONENT_ACTIVITY
            chain.any { it == "Landroid/app/Activity;" } -> ActivityKind.PLAIN
            chain.any { it == "Landroid/app/ListActivity;" } -> ActivityKind.PLAIN
            chain.any { it == "Landroid/app/TabActivity;" } -> ActivityKind.PLAIN
            chain.any { it == "Landroid/app/ExpandableListActivity;" } -> ActivityKind.PLAIN
            chain.any { it == "Landroid/app/NativeActivity;" } -> ActivityKind.PLAIN
            chain.isEmpty() -> ActivityKind.UNKNOWN
            else -> ActivityKind.UNKNOWN
        }
    }

    fun confidenceFor(descriptor: String, hasOnCreate: Boolean): Pair<Confidence, String> = when {
        hasOnCreate -> Confidence.HIGH to "الشاشة تعرّف onCreate، الحقن مباشر وآمن."
        kindOf(descriptor) != ActivityKind.UNKNOWN ->
            Confidence.MEDIUM to "onCreate غير معرّفة هنا، ستُنشأ تلقائياً مع استدعاء super الصحيح."
        else -> Confidence.LOW to "لم يتم التعرف على سلسلة الوراثة، قد يحتاج الحقن لمحاولة إضافية."
    }

    companion object {
        val EMPTY = ClassIndex(emptyMap())
    }
}

object DexAnalyzer {

    fun descriptorOf(className: String): String =
        "L" + className.replace('.', '/') + ";"

    fun classNameOf(descriptor: String): String =
        descriptor.removePrefix("L").removeSuffix(";").replace('/', '.')

    fun openDex(bytes: ByteArray): DexBackedDexFile = try {
        DexBackedDexFile.fromInputStream(Opcodes.getDefault(), ByteArrayInputStream(bytes))
    } catch (error: Throwable) {
        throw EngineException.wrap(ErrorCode.DEX_PARSE_FAILED, error, error.message)
    }

    /** Builds the class index by streaming one dex file at a time. */
    fun buildIndex(files: List<Pair<String, File>>): ClassIndex {
        val supers = HashMap<String, String?>(4096)
        for ((name, file) in files) {
            val bytes = try {
                file.readBytes()
            } catch (error: Throwable) {
                throw EngineException.wrap(ErrorCode.DEX_PARSE_FAILED, error, name)
            }
            val dex = openDex(bytes)
            for (classDef in dex.classes) {
                supers[classDef.type] = classDef.superclass
            }
        }
        return ClassIndex(supers)
    }

    fun classDefs(file: File): List<ClassDef> {
        val dex = openDex(file.readBytes())
        return dex.classes.toList()
    }

    fun findClassDef(file: File, descriptor: String): ClassDef? {
        val dex = openDex(file.readBytes())
        return dex.classes.firstOrNull { it.type == descriptor }
    }

    fun hasOnCreate(file: File, descriptor: String): Boolean {
        val classDef = findClassDef(file, descriptor) ?: return false
        return classDef.methods.any { method ->
            method.name == "onCreate" && method.parameterTypes.size == 1 &&
                method.parameterTypes.first() == "Landroid/os/Bundle;"
        }
    }

    fun isComposeActivity(file: File, descriptor: String): Boolean {
        val classDef = findClassDef(file, descriptor) ?: return false
        return classDef.methods.any { method ->
            method.parameterTypes.any { it == "Landroidx/compose/runtime/Composer;" } ||
                method.returnType == "Landroidx/compose/runtime/Composer;"
        }
    }

    fun isFinalClass(file: File, descriptor: String): Boolean {
        val classDef = findClassDef(file, descriptor) ?: return false
        return classDef.accessFlags and 0x10 != 0
    }

    fun containsClass(file: File, descriptor: String): Boolean =
        findClassDef(file, descriptor) != null
}
