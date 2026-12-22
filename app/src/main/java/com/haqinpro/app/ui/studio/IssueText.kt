package com.haqinpro.app.ui.studio

import android.content.Context
import com.haqinpro.app.R
import com.haqinpro.core.validation.SpecIssue

/**
 * The validator lives in `:core`, which has no resources, so it ships each finding with a stable
 * code. The editor resolves that code here and falls back to the core text for findings that have
 * no translation yet — a missing key degrades to Arabic, never to a blank field.
 */
private val titles: Map<String, Int> = mapOf(
    "EMPTY_SPEC" to R.string.issue_empty_spec,
    "NO_TARGET_ACTIVITIES" to R.string.issue_no_target_activities,
    "NO_APPLICATION_CLASS" to R.string.issue_no_application_class,
    "DIALOG_EMPTY" to R.string.issue_dialog_empty,
    "DIALOG_IMAGE_TOO_LARGE" to R.string.issue_dialog_image_too_large,
    "DIALOG_TOO_MANY_BUTTONS" to R.string.issue_dialog_too_many_buttons,
    "EXTRA_DIALOG_EMPTY" to R.string.issue_extra_dialog_empty,
    "FAB_LIST_NEEDS_SCREEN" to R.string.issue_fab_list_needs_screen,
    "FAB_NO_VALUE" to R.string.issue_fab_no_value,
    "LOCK_NO_PASSWORD" to R.string.issue_lock_no_password,
    "LOCK_WEAK_ITERATIONS" to R.string.issue_lock_weak_iterations,
    "LOCK_ANSWER_EMPTY" to R.string.issue_lock_answer_empty,
    "PAGE_EMPTY" to R.string.issue_page_empty,
    "PAGE_IMAGE_TOO_LARGE" to R.string.issue_page_image_too_large,
    "PAGE_NO_BUTTONS" to R.string.issue_page_no_buttons,
    "BUTTON_NO_TEXT" to R.string.issue_button_no_text,
    "BUTTON_BAD_URL" to R.string.issue_button_bad_url,
    "BUTTON_BAD_PACKAGE" to R.string.issue_button_bad_package,
    "BUTTON_BAD_ACTIVITY" to R.string.issue_button_bad_activity,
    "BUTTON_BAD_DELAY" to R.string.issue_button_bad_delay,
    "BUTTON_BAD_COOLDOWN" to R.string.issue_button_bad_cooldown,
)

private val hints: Map<String, Int> = mapOf(
    "EMPTY_SPEC" to R.string.issue_empty_spec_hint,
    "NO_TARGET_ACTIVITIES" to R.string.issue_no_target_activities_hint,
    "NO_APPLICATION_CLASS" to R.string.issue_no_application_class_hint,
    "DIALOG_EMPTY" to R.string.issue_dialog_empty_hint,
    "DIALOG_IMAGE_TOO_LARGE" to R.string.issue_dialog_image_too_large_hint,
    "DIALOG_TOO_MANY_BUTTONS" to R.string.issue_dialog_too_many_buttons_hint,
    "EXTRA_DIALOG_EMPTY" to R.string.issue_extra_dialog_empty_hint,
    "FAB_LIST_NEEDS_SCREEN" to R.string.issue_fab_list_needs_screen_hint,
    "FAB_NO_VALUE" to R.string.issue_fab_no_value_hint,
    "LOCK_NO_PASSWORD" to R.string.issue_lock_no_password_hint,
    "LOCK_WEAK_ITERATIONS" to R.string.issue_lock_weak_iterations_hint,
    "LOCK_ANSWER_EMPTY" to R.string.issue_lock_answer_empty_hint,
    "PAGE_EMPTY" to R.string.issue_page_empty_hint,
    "PAGE_IMAGE_TOO_LARGE" to R.string.issue_page_image_too_large_hint,
    "PAGE_NO_BUTTONS" to R.string.issue_page_no_buttons_hint,
    "BUTTON_NO_TEXT" to R.string.issue_button_no_text_hint,
    "BUTTON_BAD_URL" to R.string.issue_button_bad_url_hint,
    "BUTTON_BAD_PACKAGE" to R.string.issue_button_bad_package_hint,
    "BUTTON_BAD_ACTIVITY" to R.string.issue_button_bad_activity_hint,
    "BUTTON_BAD_DELAY" to R.string.issue_button_bad_delay_hint,
    "BUTTON_BAD_COOLDOWN" to R.string.issue_button_bad_cooldown_hint,
)

fun SpecIssue.title(context: Context): String =
    titles[code]?.let { context.getString(it, detail) } ?: messageAr

fun SpecIssue.hint(context: Context): String =
    hints[code]?.let { context.getString(it, detail) } ?: hintAr

fun SpecIssue.titleAndHint(context: Context): String = "${title(context)} — ${hint(context)}"
