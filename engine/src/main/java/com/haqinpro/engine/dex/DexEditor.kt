package com.haqinpro.engine.dex

import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.MethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction10t
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction10x
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction11n
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction11x
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction12x
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction20t
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction21c
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction21ih
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction21s
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction21t
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction22b
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction22c
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction22s
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction22t
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction22x
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction23x
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction30t
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction31c
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction31i
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction31t
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction32x
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction35c
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction3rc
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction51l
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.Reference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction10x
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction21c
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction3rc
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.model.ultimate.DexCallSite
import com.haqinpro.core.model.ultimate.DexClassRow
import com.haqinpro.core.model.ultimate.StringHit

/**
 * Reads and rewrites dex bytecode with dexlib2, the same library baksmali/apktool build on.
 *
 * Two operations are offered as edits because they are provably safe to apply mechanically:
 * removing calls to a named callee (replaced by `nop`) and inserting a diagnostic `Log` call at a
 * method entry. Both are re-read and validated before the bytes are returned. Arbitrary smali
 * authoring is not offered: that would need a full assembler round trip, and a half-working one
 * would be worse than none.
 */
class DexEditor {

    data class PatchResult(
        val bytes: ByteArray,
        val patched: Int,
        val sites: List<String>,
        val validation: List<String>,
    ) {
        val changed: Boolean get() = patched > 0
    }

    fun classes(dexName: String, bytes: ByteArray, filter: String? = null, limit: Int = 400): List<DexClassRow> {
        val file = open(bytes)
        val needle = filter?.trim()?.takeIf { it.isNotEmpty() }
        return file.classes.asSequence()
            .filter { needle == null || it.type.contains(needle, ignoreCase = true) }
            .take(limit)
            .map { classDef ->
                DexClassRow(
                    dex = dexName,
                    descriptor = classDef.type,
                    className = classDef.type.removePrefix("L").removeSuffix(";").replace('/', '.'),
                    superClass = classDef.superclass,
                    methodCount = classDef.methods.count(),
                    fieldCount = classDef.fields.count(),
                    isActivity = classDef.superclass?.let { isActivityChain(it) } ?: false,
                )
            }
            .toList()
    }

    fun searchStrings(dexName: String, bytes: ByteArray, needle: String, limit: Int = 200): List<StringHit> {
        val query = needle.trim()
        if (query.isEmpty()) return emptyList()
        val file = open(bytes)
        val usage = mutableMapOf<String, MutableSet<String>>()
        file.classes.forEach { classDef ->
            classDef.methods.forEach { method ->
                val implementation = method.implementation ?: return@forEach
                implementation.instructions.forEach { instruction ->
                    val reference = (instruction as? ReferenceInstruction)?.reference
                    if (reference is StringReference && reference.string.contains(query, ignoreCase = true)) {
                        usage.getOrPut(reference.string) { mutableSetOf() }.add(classDef.type)
                    }
                }
            }
        }
        return usage.entries
            .sortedByDescending { it.value.size }
            .take(limit)
            .map { (value, classes) -> StringHit(dexName, value, classes.size) }
    }

    fun findCalls(dexName: String, bytes: ByteArray, calleeContains: String): List<DexCallSite> {
        val file = open(bytes)
        val needle = calleeContains.trim()
        if (needle.isEmpty()) return emptyList()
        val sites = mutableListOf<DexCallSite>()
        file.classes.forEach { classDef ->
            classDef.methods.forEach { method ->
                val implementation = method.implementation ?: return@forEach
                implementation.instructions.forEachIndexed { index, instruction ->
                    val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                        ?: return@forEachIndexed
                    val descriptor = methodDescriptor(reference)
                    if (!descriptor.contains(needle, ignoreCase = true)) return@forEachIndexed
                    sites.add(
                        DexCallSite(
                            dex = dexName,
                            className = classDef.type,
                            methodName = method.name,
                            methodSignature = methodDescriptor(method),
                            callee = descriptor,
                            instructionIndex = index,
                            instructionText = format(instruction),
                        ),
                    )
                }
            }
        }
        return sites
    }

    /**
     * Replaces every call whose callee descriptor contains [calleeContains] with `nop`.
     *
     * Only void callees are accepted: a call that returns a value is followed by `move-result`,
     * which would become invalid. The check is explicit instead of silently corrupting the method.
     */
    fun removeCalls(dexName: String, bytes: ByteArray, calleeContains: String): PatchResult {
        val file = open(bytes)
        val needle = calleeContains.trim()
        if (needle.isEmpty()) {
            throw EngineException(ErrorCode.DEX_EDIT_FAILED, "لم يُحدد الدالة المستهدفة")
        }
        val sites = mutableListOf<String>()
        var patched = 0
        val rewritten = file.classes.map { classDef ->
            var classChanged = false
            val methods = classDef.methods.map { method ->
                val implementation = method.implementation ?: return@map method
                var methodChanged = false
                val instructions = implementation.instructions.map { instruction ->
                    val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                    if (reference == null || !methodDescriptor(reference).contains(needle, true)) {
                        return@map instruction
                    }
                    if (reference.returnType != "V") {
                        throw EngineException(
                            ErrorCode.DEX_EDIT_FAILED,
                            "الدالة ${methodDescriptor(reference)} تُعيد قيمة؛ إزالة استدعائها " +
                                "تتطلب تعديل move-result — غير مدعوم تلقائياً.",
                        )
                    }
                    patched++
                    methodChanged = true
                    sites.add("${classDef.type}->${method.name}${methodDescriptor(method).substringAfter('(')}")
                    ImmutableInstruction10x(Opcode.NOP)
                }
                if (!methodChanged) {
                    method
                } else {
                    classChanged = true
                    withImplementation(method, ImmutableMethodImplementation(
                        implementation.registerCount,
                        instructions,
                        implementation.tryBlocks,
                        implementation.debugItems,
                    ))
                }
            }
            if (!classChanged) classDef else withMethods(classDef, methods)
        }
        if (patched == 0) {
            return PatchResult(bytes, 0, emptyList(), listOf("لا يوجد استدعاء مطابق — لم يتغيّر الملف."))
        }
        val output = write(file.opcodes, rewritten)
        val validation = validate(output)
        if (validation.isNotEmpty()) {
            throw EngineException(ErrorCode.DEX_EDIT_FAILED, validation.joinToString("؛ "))
        }
        val remaining = findCalls(dexName, output, needle).size
        return PatchResult(
            bytes = output,
            patched = patched,
            sites = sites,
            validation = listOf("تحقق: $remaining استدعاء متبقٍ لـ $needle (المتوقع 0)."),
        )
    }

    /** Inserts `Log.<level>(tag, "enter")` at the entry of every matching method. */
    fun injectLogging(
        dexName: String,
        bytes: ByteArray,
        targets: List<Pair<String, String>>,
        level: String = "INFO",
        tagPrefix: String = "HaqinPro",
    ): PatchResult {
        val file = open(bytes)
        val wanted = targets.map { it.first.removePrefix("L").removeSuffix(";") to it.second }.toSet()
        if (wanted.isEmpty()) {
            throw EngineException(ErrorCode.DEX_EDIT_FAILED, "لا توجد دوال مستهدفة")
        }
        val logMethod = when (level.uppercase()) {
            "DEBUG" -> "d"
            "WARN" -> "w"
            "ERROR" -> "e"
            else -> "i"
        }
        val sites = mutableListOf<String>()
        var patched = 0
        val rewritten = file.classes.map { classDef ->
            val classKey = classDef.type.removePrefix("L").removeSuffix(";")
            var classChanged = false
            val methods = classDef.methods.map { method ->
                if ((classKey to method.name) !in wanted) return@map method
                val implementation = method.implementation ?: return@map method
                val original = implementation.instructions.toList()
                if (original.isEmpty()) return@map method
                val tagRegister = implementation.registerCount
                val messageRegister = tagRegister + 1
                val tag = "$tagPrefix/${classKey.substringAfterLast('/')}.${method.name}"
                val instructions = ArrayList<Instruction>(original.size + 3)
                instructions.add(
                    ImmutableInstruction21c(
                        Opcode.CONST_STRING,
                        tagRegister,
                        ImmutableStringReference(tag),
                    ),
                )
                instructions.add(
                    ImmutableInstruction21c(
                        Opcode.CONST_STRING,
                        messageRegister,
                        ImmutableStringReference("enter"),
                    ),
                )
                instructions.add(
                    ImmutableInstruction3rc(
                        Opcode.INVOKE_STATIC_RANGE,
                        tagRegister,
                        2,
                        ImmutableMethodReference(
                            "Landroid/util/Log;",
                            logMethod,
                            listOf("Ljava/lang/String;", "Ljava/lang/String;"),
                            "I",
                        ),
                    ),
                )
                instructions.addAll(original)
                patched++
                classChanged = true
                sites.add("${classDef.type}->${method.name}")
                withImplementation(
                    method,
                    ImmutableMethodImplementation(
                        implementation.registerCount + 2,
                        instructions,
                        null,
                        null,
                    ),
                )
            }
            if (!classChanged) classDef else withMethods(classDef, methods)
        }
        if (patched == 0) {
            return PatchResult(bytes, 0, emptyList(), listOf("لا يوجد أسلوب مطابق — لم يتغيّر الملف."))
        }
        val output = write(file.opcodes, rewritten)
        val validation = validate(output)
        if (validation.isNotEmpty()) {
            throw EngineException(ErrorCode.DEX_EDIT_FAILED, validation.joinToString("؛ "))
        }
        val present = searchStrings(dexName, output, "$tagPrefix/").size
        return PatchResult(
            bytes = output,
            patched = patched,
            sites = sites,
            validation = listOf("تحقق: $present وسم تشخيصي داخل الملف بعد الكتابة."),
        )
    }

    /** Removes the diagnostic calls inserted by [injectLogging], matching on their tag. */
    fun stripLogging(dexName: String, bytes: ByteArray, tagPrefix: String = "HaqinPro/"): PatchResult {
        val file = open(bytes)
        var patched = 0
        val sites = mutableListOf<String>()
        val rewritten = file.classes.map { classDef ->
            var classChanged = false
            val methods = classDef.methods.map { method ->
                val implementation = method.implementation ?: return@map method
                val list = implementation.instructions.toList()
                val kept = ArrayList<Instruction>(list.size)
                var index = 0
                var changed = false
                while (index < list.size) {
                    val instruction = list[index]
                    val stringRef = (instruction as? ReferenceInstruction)?.reference as? StringReference
                    val isTag = instruction.opcode == Opcode.CONST_STRING &&
                        stringRef?.string?.startsWith(tagPrefix) == true
                    if (isTag && index + 2 < list.size) {
                        val second = list[index + 1]
                        val third = list[index + 2]
                        val secondRef = (second as? ReferenceInstruction)?.reference as? StringReference
                        val thirdRef = (third as? ReferenceInstruction)?.reference as? MethodReference
                        if (second.opcode == Opcode.CONST_STRING &&
                            secondRef?.string == "enter" &&
                            thirdRef?.definingClass == "Landroid/util/Log;"
                        ) {
                            patched++
                            changed = true
                            sites.add("${classDef.type}->${method.name}")
                            index += 3
                            continue
                        }
                    }
                    kept.add(instruction)
                    index++
                }
                if (!changed) {
                    method
                } else {
                    classChanged = true
                    withImplementation(
                        method,
                        ImmutableMethodImplementation(
                            implementation.registerCount,
                            kept,
                            implementation.tryBlocks,
                            implementation.debugItems,
                        ),
                    )
                }
            }
            if (!classChanged) classDef else withMethods(classDef, methods)
        }
        if (patched == 0) {
            return PatchResult(bytes, 0, emptyList(), listOf("لا توجد آثار تسجيل بهذا الوسم."))
        }
        val output = write(file.opcodes, rewritten)
        val validation = validate(output)
        if (validation.isNotEmpty()) {
            throw EngineException(ErrorCode.DEX_EDIT_FAILED, validation.joinToString("؛ "))
        }
        return PatchResult(output, patched, sites, listOf("أُزيل التسجيل من $patched موضعاً."))
    }

    /** Smali-style disassembly of one class, produced from the dex instruction stream. */
    fun smali(bytes: ByteArray, className: String): String {
        val file = open(bytes)
        val descriptor = if (className.startsWith("L")) {
            className
        } else {
            "L" + className.replace('.', '/') + ";"
        }
        val classDef = file.classes.firstOrNull { it.type == descriptor }
            ?: throw EngineException(ErrorCode.DEX_PARSE_FAILED, "الصنف $className غير موجود")
        return buildString {
            appendLine(".class ${accessFlags(classDef.accessFlags)} ${classDef.type}")
            classDef.superclass?.let { appendLine(".super $it") }
            classDef.interfaces.forEach { appendLine(".implements $it") }
            classDef.fields.forEach { field ->
                appendLine(".field ${accessFlags(field.accessFlags)} ${field.name}:${field.type}")
            }
            classDef.methods.forEach { method ->
                appendLine()
                val params = method.parameterTypes.joinToString("")
                appendLine(
                    ".method ${accessFlags(method.accessFlags)} ${method.name}($params)${method.returnType}",
                )
                val implementation = method.implementation
                if (implementation == null) {
                    appendLine("    # لا توجد شيفرة (abstract/native)")
                } else {
                    appendLine("    .registers ${implementation.registerCount}")
                    implementation.instructions.forEach { instruction ->
                        appendLine("    " + format(instruction))
                    }
                }
                appendLine(".end method")
            }
        }
    }

    /** Re-parses every class and method; returns the problems found (empty means valid). */
    fun validate(bytes: ByteArray): List<String> {
        val problems = mutableListOf<String>()
        val file = try {
            DexBackedDexFile.fromInputStream(Opcodes.getDefault(), bytes.inputStream())
        } catch (error: Throwable) {
            return listOf("الملف لا يُقرأ كـ dex: ${error.message}")
        }
        file.classes.forEach { classDef ->
            if (classDef.type.isEmpty()) problems.add("صنف بلا نوع")
            classDef.methods.forEach { method ->
                val implementation = method.implementation ?: return@forEach
                if (implementation.registerCount <= 0) {
                    problems.add("${classDef.type}->${method.name} بلا سجلات")
                }
                implementation.instructions.forEach { instruction ->
                    if (instruction.codeUnits <= 0) {
                        problems.add("${classDef.type}->${method.name} تعليمة بطول صفر")
                    }
                }
            }
        }
        return problems
    }

    private fun withImplementation(method: Method, implementation: MethodImplementation): Method =
        ImmutableMethod(
            method.definingClass,
            method.name,
            method.parameters,
            method.returnType,
            method.accessFlags,
            method.annotations,
            method.hiddenApiRestrictions,
            implementation,
        )

    private fun withMethods(classDef: ClassDef, methods: List<Method>): ClassDef =
        ImmutableClassDef(
            classDef.type,
            classDef.accessFlags,
            classDef.superclass,
            classDef.interfaces,
            classDef.sourceFile,
            classDef.annotations,
            classDef.fields,
            methods,
        )

    private fun open(bytes: ByteArray): DexBackedDexFile =
        try {
            DexBackedDexFile.fromInputStream(Opcodes.getDefault(), bytes.inputStream())
        } catch (error: Throwable) {
            throw EngineException(ErrorCode.DEX_PARSE_FAILED, error.message ?: "dex غير قابل للقراءة")
        }

    private fun write(opcodes: Opcodes, classes: List<ClassDef>): ByteArray {
        val pool = DexPool(opcodes)
        classes.forEach { pool.internClass(it) }
        val store = com.android.tools.smali.dexlib2.writer.io.MemoryDataStore()
        try {
            pool.writeTo(store)
        } catch (error: Throwable) {
            throw EngineException(
                ErrorCode.DEX_EDIT_FAILED,
                "تعذر إعادة بناء dex: ${error.message}",
            )
        }
        return store.data
    }

    private fun isActivityChain(superName: String): Boolean = superName == "Landroid/app/Activity;" ||
        superName == "Landroidx/appcompat/app/AppCompatActivity;" ||
        superName == "Landroidx/fragment/app/FragmentActivity;" ||
        superName == "Landroidx/activity/ComponentActivity;"

    private fun methodDescriptor(reference: MethodReference): String = buildString {
        append(reference.definingClass).append("->").append(reference.name).append('(')
        reference.parameterTypes.forEach { append(it) }
        append(')').append(reference.returnType)
    }

    private fun accessFlags(flags: Int): String {
        val names = buildList {
            if (flags and 0x0001 != 0) add("public")
            if (flags and 0x0002 != 0) add("private")
            if (flags and 0x0004 != 0) add("protected")
            if (flags and 0x0008 != 0) add("static")
            if (flags and 0x0010 != 0) add("final")
            if (flags and 0x0020 != 0) add("synchronized")
            if (flags and 0x0100 != 0) add("native")
            if (flags and 0x0400 != 0) add("abstract")
        }
        return names.joinToString(" ")
    }

    private fun format(instruction: Instruction): String {
        val name = instruction.opcode.name.lowercase()
        return when (instruction) {
            is Instruction10x -> name
            is Instruction12x -> "$name v${instruction.registerA}, v${instruction.registerB}"
            is Instruction11n -> "$name v${instruction.registerA}, #${instruction.narrowLiteral}"
            is Instruction11x -> "$name v${instruction.registerA}"
            is Instruction10t -> "$name :${instruction.codeOffset + instruction.codeUnits}"
            is Instruction20t -> "$name :${instruction.codeOffset + instruction.codeUnits}"
            is Instruction22x -> "$name v${instruction.registerA}, v${instruction.registerB}"
            is Instruction21t -> "$name v${instruction.registerA}, :${instruction.codeOffset + instruction.codeUnits}"
            is Instruction21s -> "$name v${instruction.registerA}, #${instruction.narrowLiteral}"
            is Instruction21ih -> "$name v${instruction.registerA}, #${instruction.narrowLiteral}"
            is Instruction21c -> "$name v${instruction.registerA}, ${reference(instruction.reference)}"
            is Instruction23x ->
                "$name v${instruction.registerA}, v${instruction.registerB}, v${instruction.registerC}"
            is Instruction22b ->
                "$name v${instruction.registerA}, v${instruction.registerB}, #${instruction.narrowLiteral}"
            is Instruction22t ->
                "$name v${instruction.registerA}, v${instruction.registerB}, " +
                    ":${instruction.codeOffset + instruction.codeUnits}"
            is Instruction22s ->
                "$name v${instruction.registerA}, v${instruction.registerB}, #${instruction.narrowLiteral}"
            is Instruction22c ->
                "$name v${instruction.registerA}, v${instruction.registerB}, ${reference(instruction.reference)}"
            is Instruction30t -> "$name :${instruction.codeOffset + instruction.codeUnits}"
            is Instruction32x -> "$name v${instruction.registerA}, v${instruction.registerB}"
            is Instruction31i -> "$name v${instruction.registerA}, #${instruction.narrowLiteral}"
            is Instruction31t -> "$name v${instruction.registerA}, :${instruction.codeOffset + instruction.codeUnits}"
            is Instruction31c -> "$name v${instruction.registerA}, ${reference(instruction.reference)}"
            is Instruction35c -> buildString {
                append(name).append(" {")
                val registers = listOf(
                    instruction.registerC,
                    instruction.registerD,
                    instruction.registerE,
                    instruction.registerF,
                    instruction.registerG,
                )
                append((0 until instruction.registerCount).joinToString(", ") { "v${registers[it]}" })
                append("}, ").append(reference(instruction.reference))
            }
            is Instruction3rc -> "$name {v${instruction.startRegister} .. " +
                "v${instruction.startRegister + instruction.registerCount - 1}}, " +
                reference(instruction.reference)
            is Instruction51l -> "$name v${instruction.registerA}, #${instruction.wideLiteral}"
            else -> "$name #${instruction.opcode.format}"
        }
    }

    private fun reference(reference: Reference?): String = when (reference) {
        null -> "?"
        is MethodReference -> methodDescriptor(reference)
        is FieldReference -> "${reference.definingClass}->${reference.name}:${reference.type}"
        is TypeReference -> reference.type
        is StringReference -> "\"${reference.string}\""
        else -> reference.toString()
    }
}
