package com.haqinpro.app.ui.errors

import android.content.Context
import androidx.annotation.StringRes
import com.haqinpro.app.R
import com.haqinpro.core.error.ErrorCatalog
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.core.error.ErrorInfo

/**
 * Resolves a catalog [ErrorInfo] to localized text. `:core` owns the Arabic wording and cannot see
 * resources, so the UI maps the [ErrorCode] back to strings. An error that carries no code, or a
 * code this build does not know, still shows the generic wording instead of a blank panel.
 */
object ErrorText {

    private data class Strings(
        @StringRes val title: Int,
        @StringRes val message: Int,
        @StringRes val solution: Int,
    )

    private val unknown = Strings(
        R.string.err_unknown_title,
        R.string.err_unknown_message,
        R.string.err_unknown_solution,
    )

    private val table: Map<ErrorCode, Strings> = mapOf(
        ErrorCode.INPUT_UNREADABLE to Strings(R.string.err_input_unreadable_title, R.string.err_input_unreadable_message, R.string.err_input_unreadable_solution),
        ErrorCode.INPUT_NOT_APK to Strings(R.string.err_input_not_apk_title, R.string.err_input_not_apk_message, R.string.err_input_not_apk_solution),
        ErrorCode.LOW_STORAGE to Strings(R.string.err_low_storage_title, R.string.err_low_storage_message, R.string.err_low_storage_solution),
        ErrorCode.ZIP_CORRUPT to Strings(R.string.err_zip_corrupt_title, R.string.err_zip_corrupt_message, R.string.err_zip_corrupt_solution),
        ErrorCode.ZIP_ENCRYPTED to Strings(R.string.err_zip_encrypted_title, R.string.err_zip_encrypted_message, R.string.err_zip_encrypted_solution),
        ErrorCode.ZIP_DUPLICATE_ENTRY to Strings(R.string.err_zip_duplicate_entry_title, R.string.err_zip_duplicate_entry_message, R.string.err_zip_duplicate_entry_solution),
        ErrorCode.MANIFEST_MISSING to Strings(R.string.err_manifest_missing_title, R.string.err_manifest_missing_message, R.string.err_manifest_missing_solution),
        ErrorCode.MANIFEST_UNPARSEABLE to Strings(R.string.err_manifest_unparseable_title, R.string.err_manifest_unparseable_message, R.string.err_manifest_unparseable_solution),
        ErrorCode.NO_DEX to Strings(R.string.err_no_dex_title, R.string.err_no_dex_message, R.string.err_no_dex_solution),
        ErrorCode.DEX_PARSE_FAILED to Strings(R.string.err_dex_parse_failed_title, R.string.err_dex_parse_failed_message, R.string.err_dex_parse_failed_solution),
        ErrorCode.ACTIVITY_NOT_FOUND to Strings(R.string.err_activity_not_found_title, R.string.err_activity_not_found_message, R.string.err_activity_not_found_solution),
        ErrorCode.METHOD_LIMIT to Strings(R.string.err_method_limit_title, R.string.err_method_limit_message, R.string.err_method_limit_solution),
        ErrorCode.INJECTION_UNSUPPORTED to Strings(R.string.err_injection_unsupported_title, R.string.err_injection_unsupported_message, R.string.err_injection_unsupported_solution),
        ErrorCode.PROTECTED_APP to Strings(R.string.err_protected_app_title, R.string.err_protected_app_message, R.string.err_protected_app_solution),
        ErrorCode.SPLIT_APK to Strings(R.string.err_split_apk_title, R.string.err_split_apk_message, R.string.err_split_apk_solution),
        ErrorCode.ANALYSIS_FAILED to Strings(R.string.err_analysis_failed_title, R.string.err_analysis_failed_message, R.string.err_analysis_failed_solution),
        ErrorCode.RESOURCE_PARSE_FAILED to Strings(R.string.err_resource_parse_failed_title, R.string.err_resource_parse_failed_message, R.string.err_resource_parse_failed_solution),
        ErrorCode.CLONE_FAILED to Strings(R.string.err_clone_failed_title, R.string.err_clone_failed_message, R.string.err_clone_failed_solution),
        ErrorCode.DEX_EDIT_FAILED to Strings(R.string.err_dex_edit_failed_title, R.string.err_dex_edit_failed_message, R.string.err_dex_edit_failed_solution),
        ErrorCode.RESTORE_FAILED to Strings(R.string.err_restore_failed_title, R.string.err_restore_failed_message, R.string.err_restore_failed_solution),
        ErrorCode.BUILD_FAILED to Strings(R.string.err_build_failed_title, R.string.err_build_failed_message, R.string.err_build_failed_solution),
        ErrorCode.ALIGN_FAILED to Strings(R.string.err_align_failed_title, R.string.err_align_failed_message, R.string.err_align_failed_solution),
        ErrorCode.SIGN_FAILED to Strings(R.string.err_sign_failed_title, R.string.err_sign_failed_message, R.string.err_sign_failed_solution),
        ErrorCode.KEYSTORE_INVALID to Strings(R.string.err_keystore_invalid_title, R.string.err_keystore_invalid_message, R.string.err_keystore_invalid_solution),
        ErrorCode.KEYSTORE_WRONG_PASSWORD to Strings(R.string.err_keystore_wrong_password_title, R.string.err_keystore_wrong_password_message, R.string.err_keystore_wrong_password_solution),
        ErrorCode.VERIFY_FAILED to Strings(R.string.err_verify_failed_title, R.string.err_verify_failed_message, R.string.err_verify_failed_solution),
        ErrorCode.INSTALL_SIGNATURE_MISMATCH to Strings(R.string.err_install_signature_mismatch_title, R.string.err_install_signature_mismatch_message, R.string.err_install_signature_mismatch_solution),
        ErrorCode.INSTALL_INSUFFICIENT_STORAGE to Strings(R.string.err_install_insufficient_storage_title, R.string.err_install_insufficient_storage_message, R.string.err_install_insufficient_storage_solution),
        ErrorCode.INSTALL_ABI_MISMATCH to Strings(R.string.err_install_abi_mismatch_title, R.string.err_install_abi_mismatch_message, R.string.err_install_abi_mismatch_solution),
        ErrorCode.INSTALL_SDK_TOO_LOW to Strings(R.string.err_install_sdk_too_low_title, R.string.err_install_sdk_too_low_message, R.string.err_install_sdk_too_low_solution),
        ErrorCode.INSTALL_CORRUPT to Strings(R.string.err_install_corrupt_title, R.string.err_install_corrupt_message, R.string.err_install_corrupt_solution),
        ErrorCode.INSTALL_BLOCKED to Strings(R.string.err_install_blocked_title, R.string.err_install_blocked_message, R.string.err_install_blocked_solution),
        ErrorCode.INSTALL_UNKNOWN_SOURCES to Strings(R.string.err_install_unknown_sources_title, R.string.err_install_unknown_sources_message, R.string.err_install_unknown_sources_solution),
        ErrorCode.INSTALL_USER_CANCELED to Strings(R.string.err_install_user_canceled_title, R.string.err_install_user_canceled_message, R.string.err_install_user_canceled_solution),
        ErrorCode.INSTALL_UNKNOWN to Strings(R.string.err_install_unknown_title, R.string.err_install_unknown_message, R.string.err_install_unknown_solution),
        ErrorCode.INSTALL_VERSION_DOWNGRADE to Strings(R.string.err_install_version_downgrade_title, R.string.err_install_version_downgrade_message, R.string.err_install_version_downgrade_solution),
        ErrorCode.INSTALL_TARGET_SDK_TOO_LOW to Strings(R.string.err_install_target_sdk_too_low_title, R.string.err_install_target_sdk_too_low_message, R.string.err_install_target_sdk_too_low_solution),
        ErrorCode.INSTALL_CONFLICT to Strings(R.string.err_install_conflict_title, R.string.err_install_conflict_message, R.string.err_install_conflict_solution),
        ErrorCode.PAYLOAD_MISSING to Strings(R.string.err_payload_missing_title, R.string.err_payload_missing_message, R.string.err_payload_missing_solution),
        ErrorCode.CONFIG_INVALID to Strings(R.string.err_config_invalid_title, R.string.err_config_invalid_message, R.string.err_config_invalid_solution),
        ErrorCode.CANCELLED to Strings(R.string.err_cancelled_title, R.string.err_cancelled_message, R.string.err_cancelled_solution),
        ErrorCode.UNKNOWN to Strings(R.string.err_unknown_title, R.string.err_unknown_message, R.string.err_unknown_solution),
    )

    private fun entry(info: ErrorInfo): Strings =
        info.code.takeIf { it.isNotBlank() }
            ?.let(ErrorCatalog::byCode)
            ?.let(table::get)
            ?: unknown

    fun title(context: Context, info: ErrorInfo): String = context.getString(entry(info).title)
    fun message(context: Context, info: ErrorInfo): String = context.getString(entry(info).message)
    fun solution(context: Context, info: ErrorInfo): String = context.getString(entry(info).solution)
}
