package com.haqinpro.buildtools

import com.android.build.api.instrumentation.AsmClassVisitorFactory
import com.android.build.api.instrumentation.ClassContext
import com.android.build.api.instrumentation.ClassData
import com.android.build.api.instrumentation.InstrumentationParameters
import org.gradle.api.provider.Property
import org.objectweb.asm.ClassVisitor

/**
 * Applies [StringEncryptingClassVisitor] to this project's own classes only: instrumenting
 * AndroidX, Kotlin and Google libraries would multiply the dex for no gain, since their literals
 * are not ours to hide.
 */
abstract class StringEncryptingVisitorFactory :
    AsmClassVisitorFactory<StringEncryptingVisitorFactory.Parameters> {

    interface Parameters : InstrumentationParameters {
        @get:org.gradle.api.tasks.Input
        val keyHex: Property<String>
    }

    override fun isInstrumentable(classData: ClassData): Boolean {
        // AGP reports the name in internal form, but tolerate the dotted form so a change in the
        // API does not silently disable the protection.
        val name = classData.className.replace('.', '/')
        if (!name.startsWith(OWN_PACKAGE)) return false
        if (name.startsWith(HELPER_PREFIX)) return false
        // Generated dependency-graph code declares class names as string constants that R8 rewrites
        // through -identifiernamestring. Replacing them with a call hides the value from R8 and
        // breaks the lookup at runtime, so those classes stay untouched.
        return GENERATED_MARKERS.none { marker -> name.contains(marker) }
    }

    override fun createClassVisitor(
        classContext: ClassContext,
        nextClassVisitor: ClassVisitor,
    ): ClassVisitor = StringEncryptingClassVisitor(
        next = nextClassVisitor,
        key = StringCipherCodec.decodeHex(parameters.get().keyHex.get()),
    )

    private companion object {
        const val OWN_PACKAGE = "com/haqinpro/"
        const val HELPER_PREFIX = "com/haqinpro/strings/"
        val GENERATED_MARKERS = listOf(
            "_HiltModules",
            "_LazyMapKey",
            "Hilt_",
            "_HiltComponents_",
            "_Factory",
            "_MembersInjector",
        )
    }
}
