package com.haqinpro.buildtools

import com.android.build.api.instrumentation.FramesComputationMode
import com.android.build.api.instrumentation.InstrumentationScope
import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.Variant
import org.gradle.api.Project

/**
 * Registers the literal transform for one Android module. Every module that ships code into the
 * APK has to call this: AGP instruments a module's own classes in that module's pipeline, so the
 * app alone would leave `:core`, `:engine` and `:security` untouched.
 */
fun Project.encryptStringLiterals(keyHex: String) {
    val components = extensions.getByType(AndroidComponentsExtension::class.java)
    components.onVariants { variant: Variant ->
        variant.instrumentation.transformClassesWith(
            StringEncryptingVisitorFactory::class.java,
            InstrumentationScope.PROJECT,
        ) { parameters -> parameters.keyHex.set(keyHex) }
        variant.instrumentation.setAsmFramesComputationMode(
            FramesComputationMode.COMPUTE_FRAMES_FOR_INSTRUMENTED_METHODS,
        )
    }
}
