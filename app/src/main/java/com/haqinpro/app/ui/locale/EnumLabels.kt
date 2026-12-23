package com.haqinpro.app.ui.locale

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.haqinpro.app.R
import com.haqinpro.core.model.ActivityKind
import com.haqinpro.core.model.Confidence
import com.haqinpro.core.model.EventType
import com.haqinpro.core.model.ultimate.CloneSpec

/** `:core` enums carry Arabic labels for logs and JSON; the UI asks here so it can follow the language. */
@Composable
fun eventTypeLabel(type: EventType): String = stringResource(
    when (type) {
        EventType.CLOSE -> R.string.event_type_close
        EventType.URL -> R.string.event_type_url
        EventType.PACKAGE -> R.string.event_type_package
        EventType.CALL -> R.string.event_type_call
        EventType.COPY -> R.string.event_type_copy
        EventType.SHARE -> R.string.event_type_share
        EventType.RATE -> R.string.event_type_rate
        EventType.ACTIVITY -> R.string.event_type_activity
        EventType.BROADCAST -> R.string.event_type_broadcast
        EventType.DELAY -> R.string.event_type_delay
        EventType.SAVE -> R.string.event_type_save
        EventType.DIALOG -> R.string.event_type_dialog
        EventType.CONDITION -> R.string.event_type_condition
        EventType.TOAST -> R.string.event_type_toast
        EventType.EXIT -> R.string.event_type_exit
        EventType.SNOOZE -> R.string.event_type_snooze
    },
)

@Composable
fun confidenceLabel(confidence: Confidence): String = stringResource(
    when (confidence) {
        Confidence.HIGH -> R.string.confidence_high
        Confidence.MEDIUM -> R.string.confidence_medium
        Confidence.LOW -> R.string.confidence_low
    },
)

@Composable
fun activityKindLabel(kind: ActivityKind): String = stringResource(
    when (kind) {
        ActivityKind.PLAIN -> R.string.activity_kind_plain
        ActivityKind.APPCOMPAT -> R.string.activity_kind_appcompat
        ActivityKind.FRAGMENT_ACTIVITY -> R.string.activity_kind_fragment_activity
        ActivityKind.COMPONENT_ACTIVITY -> R.string.activity_kind_component_activity
        ActivityKind.COMPOSE -> R.string.activity_kind_compose
        ActivityKind.UNKNOWN -> R.string.activity_kind_unknown
    },
)

@Composable
fun installLocationLabel(location: CloneSpec.InstallLocation): String = stringResource(
    when (location) {
        CloneSpec.InstallLocation.AUTO -> R.string.install_location_auto
        CloneSpec.InstallLocation.INTERNAL -> R.string.install_location_internal
        CloneSpec.InstallLocation.PREFER_EXTERNAL -> R.string.install_location_prefer_external
    },
)
