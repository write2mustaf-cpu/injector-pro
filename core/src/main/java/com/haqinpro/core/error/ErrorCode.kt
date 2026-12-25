package com.haqinpro.core.error

/**
 * Stable internal error codes. Every failure surfaced to the user maps to exactly one
 * code, one human Arabic message and one suggested fix. No silent failures.
 */
enum class ErrorCode(val code: String) {
    INPUT_UNREADABLE("HAP-1001"),
    INPUT_NOT_APK("HAP-1002"),
    LOW_STORAGE("HAP-1003"),
    ZIP_CORRUPT("HAP-2001"),
    ZIP_ENCRYPTED("HAP-2002"),
    ZIP_DUPLICATE_ENTRY("HAP-2003"),
    MANIFEST_MISSING("HAP-2004"),
    MANIFEST_UNPARSEABLE("HAP-2005"),
    NO_DEX("HAP-2006"),
    DEX_PARSE_FAILED("HAP-2007"),
    ACTIVITY_NOT_FOUND("HAP-2008"),
    METHOD_LIMIT("HAP-2009"),
    INJECTION_UNSUPPORTED("HAP-2010"),
    PROTECTED_APP("HAP-2011"),
    SPLIT_APK("HAP-2012"),
    ANALYSIS_FAILED("HAP-2013"),
    RESOURCE_PARSE_FAILED("HAP-2015"),
    CLONE_FAILED("HAP-2016"),
    DEX_EDIT_FAILED("HAP-2017"),
    RESTORE_FAILED("HAP-2014"),
    BUILD_FAILED("HAP-3001"),
    ALIGN_FAILED("HAP-3002"),
    SIGN_FAILED("HAP-4001"),
    KEYSTORE_INVALID("HAP-4002"),
    KEYSTORE_WRONG_PASSWORD("HAP-4003"),
    VERIFY_FAILED("HAP-5001"),
    INSTALL_SIGNATURE_MISMATCH("HAP-6001"),
    INSTALL_INSUFFICIENT_STORAGE("HAP-6002"),
    INSTALL_ABI_MISMATCH("HAP-6003"),
    INSTALL_SDK_TOO_LOW("HAP-6004"),
    INSTALL_CORRUPT("HAP-6005"),
    INSTALL_BLOCKED("HAP-6006"),
    INSTALL_UNKNOWN_SOURCES("HAP-6007"),
    INSTALL_USER_CANCELED("HAP-6008"),
    INSTALL_UNKNOWN("HAP-6009"),
    INSTALL_VERSION_DOWNGRADE("HAP-6010"),
    INSTALL_TARGET_SDK_TOO_LOW("HAP-6011"),
    INSTALL_CONFLICT("HAP-6012"),
    PAYLOAD_MISSING("HAP-7001"),
    CONFIG_INVALID("HAP-7002"),
    CANCELLED("HAP-9001"),
    UNKNOWN("HAP-9999");

    val categoryAr: String
        get() = when (code.substring(4, 5)) {
            "1" -> "الملف"
            "2" -> "التحليل والحقن"
            "3" -> "البناء"
            "4" -> "التوقيع"
            "5" -> "التحقق"
            "6" -> "التثبيت"
            "7" -> "الحمولة"
            else -> "عام"
        }
}
