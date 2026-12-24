package com.haqinpro.buildtools

import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * Replaces string literals loaded in a method body with their encrypted form plus a call to the
 * runtime decoder. `invokedynamic` bootstrap arguments, field constants and annotation values are
 * left alone: they have to stay compile-time constants.
 */
class StringEncryptingClassVisitor(
    next: ClassVisitor,
    private val key: ByteArray,
    private val helperOwner: String = DEFAULT_HELPER,
    private val minLength: Int = DEFAULT_MIN_LENGTH,
) : ClassVisitor(Opcodes.ASM9, next) {

    override fun visitMethod(
        access: Int,
        name: String,
        descriptor: String,
        signature: String?,
        exceptions: Array<out String>?,
    ): MethodVisitor {
        val delegate = super.visitMethod(access, name, descriptor, signature, exceptions)
        return object : MethodVisitor(Opcodes.ASM9, delegate) {
            override fun visitLdcInsn(value: Any?) {
                if (value is String && value.length >= minLength) {
                    super.visitLdcInsn(StringCipherCodec.encode(value, key))
                    super.visitMethodInsn(
                        Opcodes.INVOKESTATIC,
                        helperOwner,
                        DECODE_METHOD,
                        "(Ljava/lang/String;)Ljava/lang/String;",
                        false,
                    )
                } else {
                    super.visitLdcInsn(value)
                }
            }
        }
    }

    companion object {
        const val DEFAULT_HELPER = "com/haqinpro/strings/StringCipher"
        const val DECODE_METHOD = "d"
        const val DEFAULT_MIN_LENGTH = 3
    }
}
