package com.haqinpro.core.model.ultimate

/** One class in one dex, as the browser shows it. */
data class DexClassRow(
    val dex: String,
    val descriptor: String,
    val className: String,
    val superClass: String?,
    val methodCount: Int,
    val fieldCount: Int,
    val isActivity: Boolean,
)

/** A method reference inside a call site. */
data class DexCallSite(
    val dex: String,
    val className: String,
    val methodName: String,
    val methodSignature: String,
    val callee: String,
    val instructionIndex: Int,
    val instructionText: String,
)

data class StringHit(
    val dex: String,
    val value: String,
    val usedByClasses: Int,
)

data class SmaliDocument(
    val dex: String,
    val className: String,
    val text: String,
)

data class DexSummary(
    val dexFiles: List<String>,
    val classCount: Int,
    val methodCount: Int,
    val fieldCount: Int,
    val stringCount: Int,
)

/** Which methods receive diagnostic logging, and at which level. */
data class LogInjectionSpec(
    val level: String = "INFO",
    val targets: List<LogTarget> = emptyList(),
) {
    data class LogTarget(val className: String, val methodName: String)
}

data class LogInjectionResult(
    val dexWritten: List<String>,
    val methodsPatched: Int,
    val sites: List<String>,
)
