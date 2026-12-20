package com.haqinpro.core.model

/**
 * Explicit state machine of a project. Every transition is persisted, so a failed
 * transition leaves the previous state intact and the project can be resumed.
 */
enum class Stage(val order: Int, val labelAr: String) {
    SELECTED(0, "تم الاختيار"),
    UNPACKED(1, "تم فك الحزمة"),
    ANALYZED(2, "تم التحليل"),
    CONFIGURED(3, "تم الضبط"),
    INJECTED(4, "تم الحقن"),
    BUILT(5, "تم البناء"),
    ALIGNED(6, "تمت المحاذاة"),
    SIGNED(7, "تم التوقيع"),
    VERIFIED(8, "تم التحقق"),
    INSTALLED(9, "تم التثبيت"),
    FAILED(-1, "فشل");

    val isTerminal: Boolean get() = this == INSTALLED || this == FAILED

    companion object {
        fun fromName(name: String?): Stage =
            entries.firstOrNull { it.name == name } ?: SELECTED
    }
}

enum class StageStatus { STARTED, SUCCEEDED, FAILED, SKIPPED }
