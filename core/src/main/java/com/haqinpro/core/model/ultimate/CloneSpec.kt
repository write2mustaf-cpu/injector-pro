package com.haqinpro.core.model.ultimate

/** Identity changes applied to produce an independent copy of an application. */
data class CloneSpec(
    val packageName: String,
    val appLabel: String? = null,
    val versionCode: Long? = null,
    val versionName: String? = null,
    val minSdk: Int? = null,
    val targetSdk: Int? = null,
    val installLocation: InstallLocation? = null,
    val iconPng: ByteArray? = null,
    val debuggable: Boolean? = null,
    val allowBackup: Boolean? = null,
) {
    enum class InstallLocation(val manifestValue: String, val labelAr: String) {
        AUTO("auto", "تلقائي (النظام يقرر)"),
        INTERNAL("internalOnly", "الذاكرة الداخلية فقط"),
        PREFER_EXTERNAL("preferExternal", "تفضيل الخارجية"),
    }

    fun issues(currentPackage: String): List<String> = buildList {
        if (!PACKAGE_PATTERN.matches(packageName)) {
            add("اسم الحزمة غير صالح: يجب حرفان على الأقل، ثم نقاط وحروف/أرقام/شرطة سفلية (مثل com.owner.app).")
        }
        if (packageName.split('.').size < 2) {
            add("اسم الحزمة يجب أن يحتوي نقطة واحدة على الأقل.")
        }
        if (packageName == currentPackage) {
            add("اسم الحزمة مطابق للأصل — لن ينتج نسخة مستقلة.")
        }
        if (versionCode != null && versionCode < 1) {
            add("versionCode يجب أن يكون 1 أو أكبر.")
        }
        if (versionName != null && versionName.isBlank()) {
            add("versionName لا يمكن أن يكون فارغاً.")
        }
        if (minSdk != null && minSdk < 21) {
            add("minSdk أقل من 21 غير مدعوم: الحمولة والتوقيع الحديث يحتاجان 21+.")
        }
        if (minSdk != null && targetSdk != null && targetSdk < minSdk) {
            add("targetSdk أصغر من minSdk — سيُرفض التثبيت.")
        }
        if (appLabel != null && appLabel.isBlank()) {
            add("اسم التطبيق لا يمكن أن يكون فارغاً.")
        }
        if (appLabel != null && appLabel.length > 80) {
            add("اسم التطبيق أطول من 80 حرفاً — قد لا يظهر كاملاً على المشغّل.")
        }
        if (iconPng != null && iconPng.size > 4 * 1024 * 1024) {
            add("الأيقونة أكبر من 4 ميغابايت.")
        }
    }

    companion object {
        val PACKAGE_PATTERN = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
    }
}
