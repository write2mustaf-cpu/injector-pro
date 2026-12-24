package com.haqinpro.security.detect

import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId

/**
 * Instrumentation frameworks: Xposed/LSPosed surface as classes, Frida and Substrate as mapped
 * libraries, and APK patchers leave their own artifacts. Any of them can rewrite our checks at
 * runtime, which is why they raise the environment to at least "guarded".
 */
class HookCheck : SecurityCheck {
    override val layer = SecurityLayer.HOOK

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> = buildList {
        environment.hookFrameworks.forEach { framework ->
            val id = if (framework in PATCHERS) ThreatId.HOOK_PATCHER_ARTIFACT else ThreatId.HOOK_FRAMEWORK_CLASS
            add(Finding(id, severity = if (id == ThreatId.HOOK_PATCHER_ARTIFACT) Severity.MEDIUM else Severity.HIGH, evidence = framework))
        }
        environment.mappedHookLibraries.forEach { library ->
            add(Finding(ThreatId.HOOK_LIBRARY_MAPPED, Severity.HIGH, evidence = library))
        }
    }

    companion object {
        /** Tokens searched for in `/proc/self/maps`; matched case-insensitively. */
        val MAPPED_TOKENS = listOf(
            "frida-agent",
            "frida-gadget",
            "libfrida",
            "gum-js-loop",
            "gmain",
            "libsubstrate",
            "substrate",
            "libxposed",
            "liblspd",
            "lspatch",
            "lsposed",
            "libriru",
            "libzygisk",
            "zygisk",
            "libepic",
            "libpine",
            "sandhook",
            "libdobby",
            "libwhale",
        )

        /** Artifacts that only appear when an APK was patched before install. */
        val PATCHERS = setOf("lspatch", "apkpatcher", "npatch", "mt-manager")
    }
}
