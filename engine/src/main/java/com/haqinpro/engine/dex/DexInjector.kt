package com.haqinpro.engine.dex

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction23x
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.MethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ThreeRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableExceptionHandler
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.ImmutableTryBlock
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import java.io.ByteArrayInputStream

/**
 * Injects a single static call into a target class using dexlib2.
 *
 * Design notes:
 *  - The payload lives in its own dex file, so only a type/method reference is added
 *    here; the target dex grows by a few bytes and its method table is untouched.
 *  - The call reuses the `this` register of `onCreate`, so no register is added and no
 *    existing register index has to be rewritten.
 *  - Try/catch blocks and handler addresses are shifted explicitly; debug info for the
 *    rewritten method is dropped rather than mis-addressed.
 */
object DexInjector {

    private const val ACTIVITY_TYPE = "Landroid/app/Activity;"
    private const val APPLICATION_TYPE = "Landroid/app/Application;"
    private const val BUNDLE_TYPE = "Landroid/os/Bundle;"
    private const val ON_CREATE = "onCreate"
    private const val ON_RESUME = "onResume"
    private const val ATTACH_BASE = "attachBaseContext"
    private const val CONTEXT_TYPE = "Landroid/content/Context;"
    private const val ON_CREATE_OPTIONS_MENU = "onCreateOptionsMenu"
    private const val MENU_TYPE = "Landroid/view/Menu;"
    private const val MENU_CONTROLLER = "MenuController"

    data class Result(
        val dex: ByteArray,
        val injectedClasses: List<String>,
        val createdMethods: List<String>,
    )

    fun inject(
        dexBytes: ByteArray,
        hookClass: String,
        targets: Set<String>,
        applicationTargets: Set<String> = emptySet(),
        attachTargets: Set<String> = emptySet(),
        menuTargets: Set<String> = emptySet(),
        resumeTargets: Set<String> = emptySet(),
    ): Result {
        if (targets.isEmpty() && applicationTargets.isEmpty() && attachTargets.isEmpty() &&
            menuTargets.isEmpty() && resumeTargets.isEmpty()
        ) {
            return Result(dexBytes, emptyList(), emptyList())
        }
        val dexFile = try {
            DexBackedDexFile.fromInputStream(Opcodes.getDefault(), ByteArrayInputStream(dexBytes))
        } catch (error: Throwable) {
            throw EngineException.wrap(ErrorCode.DEX_PARSE_FAILED, error, error.message)
        }

        val activityHook = ImmutableMethodReference(hookClass, "run", listOf(ACTIVITY_TYPE), "V")
        val applicationHook = ImmutableMethodReference(hookClass, "runApp", listOf(APPLICATION_TYPE), "V")
        val attachHook = ImmutableMethodReference(hookClass, "attachBase", listOf(ACTIVITY_TYPE), "V")
        val resumeHook = ImmutableMethodReference(hookClass, "runResume", listOf(ACTIVITY_TYPE), "V")
        val menuHook = ImmutableMethodReference(
            hookClass.removeSuffix("Hook;") + MENU_CONTROLLER + ";",
            "inject",
            listOf(ACTIVITY_TYPE, MENU_TYPE),
            "Z",
        )

        val present = dexFile.classes.map { it.type }.toSet()
        val activityTargets = targets.filter { present.contains(it) }.toSet()
        val appTargets = applicationTargets.filter { present.contains(it) }.toSet()
        val attachOnly = attachTargets.filter { present.contains(it) }.toSet() - activityTargets
        val menuOnly = menuTargets.filter { present.contains(it) }.toSet()
        val resumeOnly = resumeTargets.filter { present.contains(it) }.toSet() - activityTargets
        if (activityTargets.isEmpty() && appTargets.isEmpty() && attachOnly.isEmpty() &&
            menuOnly.isEmpty() && resumeOnly.isEmpty()
        ) {
            return Result(dexBytes, emptyList(), emptyList())
        }

        val created = mutableListOf<String>()
        val patched = ArrayList<ClassDef>(dexFile.classes.size)
        for (classDef in dexFile.classes) {
            when {
                classDef.type in activityTargets -> {
                    val withOnCreate = patchClass(classDef, activityHook, Kind.ACTIVITY_ON_CREATE)
                    if (withOnCreate.second) created.add(classDef.type)
                    val withAttach = if (classDef.type in attachOnly) {
                        patchClass(withOnCreate.first, attachHook, Kind.ACTIVITY_ATTACH).first
                    } else {
                        withOnCreate.first
                    }
                    val withResume = if (classDef.type in resumeTargets) {
                        patchClass(withAttach, resumeHook, Kind.ACTIVITY_ON_RESUME).first
                    } else {
                        withAttach
                    }
                    patched.add(withResume)
                }
                classDef.type in appTargets -> {
                    val result = patchClass(classDef, applicationHook, Kind.APPLICATION_ON_CREATE)
                    if (result.second) created.add(classDef.type)
                    patched.add(result.first)
                }
                classDef.type in attachOnly -> {
                    patched.add(patchClass(classDef, attachHook, Kind.ACTIVITY_ATTACH).first)
                }
                classDef.type in resumeOnly -> {
                    patched.add(patchClass(classDef, resumeHook, Kind.ACTIVITY_ON_RESUME).first)
                }
                else -> patched.add(classDef)
            }
        }

        val menuPatched = if (menuOnly.isEmpty()) {
            patched
        } else {
            patched.map { classDef ->
                if (classDef.type in menuOnly) patchMenu(classDef, menuHook) else classDef
            }
        }

        val pool = DexPool(Opcodes.getDefault())
        for (classDef in menuPatched) {
            pool.internClass(classDef)
        }
        val store = MemoryDataStore()
        pool.writeTo(store)
        val output = store.data
        store.close()

        val injected = (activityTargets + appTargets + attachOnly + menuOnly + resumeOnly).toList()
        verify(output, injected, hookClass, menuOnly, resumeTargets.intersect(injected.toSet()))
        return Result(output, injected, created)
    }

    private enum class Kind {
        ACTIVITY_ON_CREATE,
        APPLICATION_ON_CREATE,
        ACTIVITY_ATTACH,
        ACTIVITY_ON_RESUME,
    }

    private fun isActivityOnCreate(method: Method): Boolean =
        method.name == ON_CREATE && method.parameterTypes.size == 1 &&
            method.parameterTypes.first().toString() == BUNDLE_TYPE

    private fun isApplicationOnCreate(method: Method): Boolean =
        method.name == ON_CREATE && method.parameterTypes.isEmpty()

    private fun isActivityResume(method: Method): Boolean =
        method.name == ON_RESUME && method.parameterTypes.isEmpty()

    private fun isActivityAttach(method: Method): Boolean =
        method.name == ATTACH_BASE && method.parameterTypes.size == 1 &&
            method.parameterTypes.first().toString() == CONTEXT_TYPE

    private fun patchClass(
        classDef: ClassDef,
        hook: MethodReference,
        kind: Kind,
    ): Pair<ClassDef, Boolean> {
        val predicate: (Method) -> Boolean = when (kind) {
            Kind.ACTIVITY_ON_CREATE -> ::isActivityOnCreate
            Kind.APPLICATION_ON_CREATE -> ::isApplicationOnCreate
            Kind.ACTIVITY_ATTACH -> ::isActivityAttach
            Kind.ACTIVITY_ON_RESUME -> ::isActivityResume
        }
        val existing = classDef.methods.firstOrNull(predicate)
        if (existing == null) {
            if (kind == Kind.ACTIVITY_ATTACH) {
                // attachBaseContext is inherited from Activity; nothing to patch.
                return classDef to false
            }
            if (kind == Kind.ACTIVITY_ON_RESUME) {
                return addLifecycleMethod(classDef, ON_RESUME, hook) to false
            }
            return addOnCreate(classDef, kind == Kind.APPLICATION_ON_CREATE, hook) to true
        }
        val implementation = existing.implementation
            ?: throw EngineException(
                ErrorCode.INJECTION_UNSUPPORTED,
                "onCreate في ${classDef.type} بلا جسم (abstract أو native)"
            )
        val superName = when (kind) {
            Kind.ACTIVITY_ATTACH -> ATTACH_BASE
            Kind.ACTIVITY_ON_RESUME -> ON_RESUME
            else -> ON_CREATE
        }
        val rewritten = insertHook(existing, implementation, hook, superName)

        fun patch(methods: List<Method>): List<Method> = methods.map { method ->
            if (predicate(method)) {
                object : Method by method {
                    override fun getImplementation(): MethodImplementation = rewritten
                }
            } else {
                method
            }
        }

        val patchedClass = object : ClassDef by classDef {
            override fun getDirectMethods(): List<Method> = patch(classDef.directMethods.toList())
            override fun getVirtualMethods(): List<Method> = patch(classDef.virtualMethods.toList())
            override fun getMethods(): List<Method> = getDirectMethods() + getVirtualMethods()
        }
        return patchedClass to false
    }

    /** Adds the hook call right after the super.onCreate(...) call. */
    private fun insertHook(
        method: Method,
        implementation: MethodImplementation,
        hook: MethodReference,
        superName: String = ON_CREATE,
    ): MethodImplementation {
        val instructions = implementation.instructions.toList()
        if (instructions.isEmpty()) {
            throw EngineException(ErrorCode.INJECTION_UNSUPPORTED, "onCreate فارغة في ${method.definingClass}")
        }
        val insCount = method.parameterTypes.size + 1
        val thisRegister = implementation.registerCount - insCount
        if (thisRegister < 0) {
            throw EngineException(ErrorCode.INJECTION_UNSUPPORTED, "عدد سجلات غير صالح في ${method.definingClass}")
        }

        var superIndex = -1
        var thisInSuper = thisRegister
        for (index in instructions.indices) {
            val instruction = instructions[index]
            if (instruction.opcode != Opcode.INVOKE_SUPER && instruction.opcode != Opcode.INVOKE_SUPER_RANGE) {
                continue
            }
            if (instruction !is ReferenceInstruction) continue
            val reference = instruction.reference
            if (reference is MethodReference && reference.name == superName) {
                superIndex = index
                thisInSuper = firstRegisterOf(instruction, thisRegister)
                break
            }
        }
        val insertAt = if (superIndex >= 0) superIndex + 1 else 0
        val insertAddress = addressOf(instructions, insertAt)
        val hookInstruction = buildInvoke(hook, thisInSuper)
        val delta = hookInstruction.codeUnits

        val newInstructions = ArrayList<Instruction>(instructions.size + 1)
        newInstructions.addAll(instructions.subList(0, insertAt))
        newInstructions.add(hookInstruction)
        newInstructions.addAll(instructions.subList(insertAt, instructions.size))

        val newTryBlocks = implementation.tryBlocks.map { block ->
            var start = block.startCodeAddress
            var count = block.codeUnitCount
            if (start >= insertAddress) {
                start += delta
            } else if (start + count > insertAddress) {
                count += delta
            }
            val handlers = block.exceptionHandlers.map { handler ->
                val address = handler.handlerCodeAddress
                ImmutableExceptionHandler(
                    handler.exceptionType,
                    if (address >= insertAddress) address + delta else address,
                )
            }
            ImmutableTryBlock(start, count, handlers)
        }

        return ImmutableMethodImplementation(
            implementation.registerCount,
            newInstructions,
            newTryBlocks,
            emptyList(),
        )
    }

    private fun firstRegisterOf(instruction: Instruction, fallback: Int): Int = when (instruction) {
        is FiveRegisterInstruction -> instruction.registerC
        is ThreeRegisterInstruction -> instruction.registerC
        is RegisterRangeInstruction -> instruction.startRegister
        else -> fallback
    }

    private fun buildInvoke(hook: MethodReference, register: Int): Instruction =
        if (register > 15) {
            BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, register, 1, hook)
        } else {
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, register, 0, 0, 0, 0, hook)
        }

    private fun addressOf(instructions: List<Instruction>, index: Int): Int {
        var address = 0
        for (i in 0 until index) {
            address += instructions[i].codeUnits
        }
        return address
    }

    /** Creates a missing onCreate that calls super and then the hook. */
    private fun addOnCreate(classDef: ClassDef, isApplication: Boolean, hook: MethodReference): ClassDef {
        val superType = classDef.superclass
            ?: throw EngineException(ErrorCode.INJECTION_UNSUPPORTED, "لا يوجد أب للفئة ${classDef.type}")
        val parameterTypes = if (isApplication) emptyList() else listOf(BUNDLE_TYPE)
        val superMethod = ImmutableMethodReference(superType, ON_CREATE, parameterTypes, "V")

        val registers = if (isApplication) 1 else 2
        val instructions = mutableListOf<Instruction>()
        instructions.add(
            if (registers == 1) {
                BuilderInstruction35c(Opcode.INVOKE_SUPER, 1, 0, 0, 0, 0, 0, superMethod)
            } else {
                BuilderInstruction35c(Opcode.INVOKE_SUPER, 2, 0, 1, 0, 0, 0, superMethod)
            }
        )
        instructions.add(buildInvoke(hook, 0))
        instructions.add(BuilderInstruction10x(Opcode.RETURN_VOID))
        val implementation = ImmutableMethodImplementation(registers, instructions, emptyList(), emptyList())

        val parameters = if (isApplication) {
            emptyList()
        } else {
            listOf(ImmutableMethodParameter(BUNDLE_TYPE, emptySet(), "savedInstanceState"))
        }
        val newMethod = ImmutableMethod(
            classDef.type,
            ON_CREATE,
            parameters,
            "V",
            0x1,
            emptySet(),
            emptySet(),
            implementation,
        )
        return object : ClassDef by classDef {
            override fun getDirectMethods(): List<Method> = classDef.directMethods.toList()
            override fun getVirtualMethods(): List<Method> = classDef.virtualMethods.toList() + newMethod
            override fun getMethods(): List<Method> =
                classDef.directMethods.toList() + classDef.virtualMethods.toList() + newMethod
        }
    }

    /** Creates a missing lifecycle method (no arguments) that calls super and then the hook. */
    private fun addLifecycleMethod(
        classDef: ClassDef,
        name: String,
        hook: MethodReference,
    ): ClassDef {
        val superType = classDef.superclass
            ?: throw EngineException(ErrorCode.INJECTION_UNSUPPORTED, "لا يوجد أب للفئة ${classDef.type}")
        val superMethod = ImmutableMethodReference(superType, name, emptyList(), "V")
        val instructions = listOf<Instruction>(
            BuilderInstruction35c(Opcode.INVOKE_SUPER, 1, 0, 0, 0, 0, 0, superMethod),
            buildInvoke(hook, 0),
            BuilderInstruction10x(Opcode.RETURN_VOID),
        )
        val implementation = ImmutableMethodImplementation(1, instructions, emptyList(), emptyList())
        val newMethod = ImmutableMethod(
            classDef.type,
            name,
            emptyList(),
            "V",
            0x1,
            emptySet(),
            emptySet(),
            implementation,
        )
        return object : ClassDef by classDef {
            override fun getDirectMethods(): List<Method> = classDef.directMethods.toList()
            override fun getVirtualMethods(): List<Method> = classDef.virtualMethods.toList() + newMethod
            override fun getMethods(): List<Method> =
                classDef.directMethods.toList() + classDef.virtualMethods.toList() + newMethod
        }
    }

    private fun isMoveResult(opcode: Opcode): Boolean =
        opcode == Opcode.MOVE_RESULT ||
            opcode == Opcode.MOVE_RESULT_WIDE ||
            opcode == Opcode.MOVE_RESULT_OBJECT

    private fun isOnCreateOptionsMenu(method: Method): Boolean =
        method.name == ON_CREATE_OPTIONS_MENU && method.parameterTypes.size == 1 &&
            method.parameterTypes.first().toString() == MENU_TYPE

    /** Adds (or creates) `onCreateOptionsMenu` so the payload can append its menu entry. */
    private fun patchMenu(classDef: ClassDef, hook: MethodReference): ClassDef {
        val existing = classDef.methods.firstOrNull(::isOnCreateOptionsMenu)
        if (existing == null) {
            return addOnCreateOptionsMenu(classDef, hook)
        }
        val implementation = existing.implementation
            ?: throw EngineException(
                ErrorCode.INJECTION_UNSUPPORTED,
                "onCreateOptionsMenu في ${classDef.type} بلا جسم (abstract أو native)"
            )
        val rewritten = insertMenuHook(existing, implementation, hook)
        return object : ClassDef by classDef {
            override fun getDirectMethods(): List<Method> = replace(classDef.directMethods.toList(), rewritten)
            override fun getVirtualMethods(): List<Method> = replace(classDef.virtualMethods.toList(), rewritten)
            override fun getMethods(): List<Method> = getDirectMethods() + getVirtualMethods()
        }
    }

    private fun replace(methods: List<Method>, rewritten: MethodImplementation): List<Method> =
        methods.map { method ->
            if (isOnCreateOptionsMenu(method)) {
                object : Method by method {
                    override fun getImplementation(): MethodImplementation = rewritten
                }
            } else {
                method
            }
        }

    /**
     * Inserts the menu hook after the host's own `super.onCreateOptionsMenu(...)` and keeps the
     * host's return value: a fresh local register receives our boolean, so nothing is overwritten.
     */
    private fun insertMenuHook(
        method: Method,
        implementation: MethodImplementation,
        hook: MethodReference,
    ): MethodImplementation {
        val instructions = implementation.instructions.toList()
        if (instructions.isEmpty()) {
            throw EngineException(
                ErrorCode.INJECTION_UNSUPPORTED,
                "onCreateOptionsMenu فارغة في ${method.definingClass}"
            )
        }
        val insCount = method.parameterTypes.size + 1
        val thisRegister = implementation.registerCount - insCount
        if (thisRegister < 0) {
            throw EngineException(ErrorCode.INJECTION_UNSUPPORTED, "عدد سجلات غير صالح في ${method.definingClass}")
        }

        var superIndex = -1
        var thisInSuper = thisRegister
        for (index in instructions.indices) {
            val instruction = instructions[index]
            if (instruction.opcode != Opcode.INVOKE_SUPER && instruction.opcode != Opcode.INVOKE_SUPER_RANGE) {
                continue
            }
            val reference = (instruction as? ReferenceInstruction)?.reference
            if (reference is MethodReference && reference.name == ON_CREATE_OPTIONS_MENU) {
                superIndex = index
                thisInSuper = firstRegisterOf(instruction, thisRegister)
                break
            }
        }
        var insertAt = if (superIndex >= 0) superIndex + 1 else 0
        // Never split invoke-super from its move-result, otherwise the host's result is lost
        // and the verifier sees two move-result instructions in a row.
        if (insertAt < instructions.size && isMoveResult(instructions[insertAt].opcode)) {
            insertAt++
        }
        val insertAddress = addressOf(instructions, insertAt)
        val resultRegister = implementation.registerCount
        val invoke = buildInvokeWithResult(hook, thisInSuper)
        val moveResult = BuilderInstruction11x(Opcode.MOVE_RESULT, resultRegister)
        val delta = invoke.codeUnits + moveResult.codeUnits

        val newInstructions = ArrayList<Instruction>(instructions.size + 2)
        newInstructions.addAll(instructions.subList(0, insertAt))
        newInstructions.add(invoke)
        newInstructions.add(moveResult)
        newInstructions.addAll(instructions.subList(insertAt, instructions.size))

        val newTryBlocks = implementation.tryBlocks.map { block ->
            var start = block.startCodeAddress
            var count = block.codeUnitCount
            if (start >= insertAddress) {
                start += delta
            } else if (start + count > insertAddress) {
                count += delta
            }
            val handlers = block.exceptionHandlers.map { handler ->
                val address = handler.handlerCodeAddress
                ImmutableExceptionHandler(
                    handler.exceptionType,
                    if (address >= insertAddress) address + delta else address,
                )
            }
            ImmutableTryBlock(start, count, handlers)
        }

        return ImmutableMethodImplementation(
            implementation.registerCount + 1,
            newInstructions,
            newTryBlocks,
            emptyList(),
        )
    }

    /** Creates `onCreateOptionsMenu` when the activity inherits it: super || payload. */
    private fun addOnCreateOptionsMenu(classDef: ClassDef, hook: MethodReference): ClassDef {
        val superType = classDef.superclass
            ?: throw EngineException(ErrorCode.INJECTION_UNSUPPORTED, "لا يوجد أب للفئة ${classDef.type}")
        val superMethod = ImmutableMethodReference(superType, ON_CREATE_OPTIONS_MENU, listOf(MENU_TYPE), "Z")
        val registers = 4 // v0, v1 locals; p0 = v2, p1 = v3
        val instructions = listOf(
            BuilderInstruction35c(Opcode.INVOKE_SUPER, 2, 2, 3, 0, 0, 0, superMethod),
            BuilderInstruction11x(Opcode.MOVE_RESULT, 0),
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 2, 3, 0, 0, 0, hook),
            BuilderInstruction11x(Opcode.MOVE_RESULT, 1),
            BuilderInstruction23x(Opcode.OR_INT, 0, 0, 1),
            BuilderInstruction11x(Opcode.RETURN, 0),
        )
        val implementation = ImmutableMethodImplementation(registers, instructions, emptyList(), emptyList())
        val newMethod = ImmutableMethod(
            classDef.type,
            ON_CREATE_OPTIONS_MENU,
            listOf(ImmutableMethodParameter(MENU_TYPE, emptySet(), "menu")),
            "Z",
            0x1,
            emptySet(),
            emptySet(),
            implementation,
        )
        return object : ClassDef by classDef {
            override fun getDirectMethods(): List<Method> = classDef.directMethods.toList()
            override fun getVirtualMethods(): List<Method> = classDef.virtualMethods.toList() + newMethod
            override fun getMethods(): List<Method> =
                classDef.directMethods.toList() + classDef.virtualMethods.toList() + newMethod
        }
    }

    private fun buildInvokeWithResult(hook: MethodReference, register: Int): Instruction =
        if (register > 14) {
            BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, register, 2, hook)
        } else {
            BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, register, register + 1, 0, 0, 0, hook)
        }

    /** Re-parses the produced dex and checks the hook call really is there. */
    fun verify(
        dex: ByteArray,
        targets: List<String>,
        hookClass: String,
        menuTargets: Set<String> = emptySet(),
        resumeTargets: Set<String> = emptySet(),
    ) {
        val file = try {
            DexBackedDexFile.fromInputStream(Opcodes.getDefault(), ByteArrayInputStream(dex))
        } catch (error: Throwable) {
            throw EngineException.wrap(ErrorCode.BUILD_FAILED, error, "dex الناتج غير صالح")
        }
        for (target in targets) {
            val classDef = file.classes.firstOrNull { it.type == target }
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "الفئة $target اختفت بعد الحقن")
            val method = classDef.methods.firstOrNull { it.name == ON_CREATE }
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "onCreate مفقودة في $target")
            val implementation = method.implementation
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "onCreate بلا جسم في $target")
            val found = implementation.instructions.any { instruction ->
                instruction is ReferenceInstruction &&
                    (instruction.opcode == Opcode.INVOKE_STATIC ||
                        instruction.opcode == Opcode.INVOKE_STATIC_RANGE) &&
                    (instruction.reference as? MethodReference)?.definingClass == hookClass
            }
            if (!found) {
                throw EngineException(ErrorCode.BUILD_FAILED, "لم يتم العثور على استدعاء الحمولة في $target")
            }
        }
        for (target in resumeTargets) {
            val classDef = file.classes.firstOrNull { it.type == target }
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "الفئة $target اختفت بعد الحقن")
            val method = classDef.methods.firstOrNull(::isActivityResume)
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "onResume مفقودة في $target")
            val implementation = method.implementation
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "onResume بلا جسم في $target")
            val found = implementation.instructions.any { instruction ->
                instruction is ReferenceInstruction &&
                    (instruction.reference as? MethodReference)?.name == "runResume" &&
                    (instruction.reference as? MethodReference)?.definingClass == hookClass
            }
            if (!found) {
                throw EngineException(ErrorCode.BUILD_FAILED, "لم يُضف استدعاء onResume في $target")
            }
        }
        if (menuTargets.isEmpty()) return
        val menuClass = hookClass.removeSuffix("Hook;") + MENU_CONTROLLER + ";"
        for (target in menuTargets) {
            val classDef = file.classes.firstOrNull { it.type == target }
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "الفئة $target اختفت بعد الحقن")
            val method = classDef.methods.firstOrNull(::isOnCreateOptionsMenu)
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "onCreateOptionsMenu مفقودة في $target")
            val implementation = method.implementation
                ?: throw EngineException(ErrorCode.BUILD_FAILED, "onCreateOptionsMenu بلا جسم في $target")
            val found = implementation.instructions.any { instruction ->
                instruction is ReferenceInstruction &&
                    (instruction.reference as? MethodReference)?.definingClass == menuClass
            }
            if (!found) {
                throw EngineException(ErrorCode.BUILD_FAILED, "لم يُضف استدعاء القائمة في $target")
            }
        }
    }

    /** True when the dex has room for more method and type references. */
    fun hasMethodRoom(dexBytes: ByteArray, extra: Int = 8): Boolean {
        if (dexBytes.size < 112) return false
        val methods = com.haqinpro.core.util.Bytes.readU32LE(dexBytes, 88).toInt()
        val types = com.haqinpro.core.util.Bytes.readU32LE(dexBytes, 64).toInt()
        return methods + extra < 0xFFFF && types + extra < 0xFFFF
    }
}
