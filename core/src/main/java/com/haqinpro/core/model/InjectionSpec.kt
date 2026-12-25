package com.haqinpro.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class TargetMode {
    @SerialName("LAUNCHER") LAUNCHER,
    @SerialName("APPLICATION") APPLICATION,
    @SerialName("SPECIFIC") SPECIFIC,
    @SerialName("ALL") ALL,
}

@Serializable
enum class TriggerWhen {
    @SerialName("OPEN") OPEN,
    @SerialName("APP_OPEN") APP_OPEN,
    @SerialName("RESUME") RESUME,
    @SerialName("BACKGROUND") BACKGROUND,
    @SerialName("EXIT") EXIT,
}

@Serializable
enum class TriggerFrequency {
    @SerialName("EVERY") EVERY,
    @SerialName("FIRST") FIRST,
    @SerialName("EVERY_N") EVERY_N,
    @SerialName("PER_VERSION") PER_VERSION,
    @SerialName("PER_DAY") PER_DAY,
    @SerialName("PER_SESSION") PER_SESSION,
}

@Serializable
enum class ButtonAction {
    @SerialName("DISMISS") DISMISS,
    @SerialName("URL") URL,
    @SerialName("TELEGRAM") TELEGRAM,
    @SerialName("WHATSAPP") WHATSAPP,
    @SerialName("SHARE") SHARE,
    @SerialName("RATE") RATE,
    @SerialName("ACTIVITY") ACTIVITY,
    @SerialName("EXIT") EXIT,
}

@Serializable
enum class ButtonStyle { @SerialName("PRIMARY") PRIMARY, @SerialName("SECONDARY") SECONDARY }

@Serializable
enum class FabShape { @SerialName("CIRCLE") CIRCLE, @SerialName("ROUNDED") ROUNDED, @SerialName("SQUARE") SQUARE }

@Serializable
data class DialogButtonSpec(
    val label: String = "",
    val action: ButtonAction = ButtonAction.DISMISS,
    val value: String = "",
    val style: ButtonStyle = ButtonStyle.SECONDARY,
    /** Ordered chain executed on tap. When empty the legacy [action] is used. */
    val events: List<EventSpec> = emptyList(),
    /** Separate chain executed on long press. */
    val longEvents: List<EventSpec> = emptyList(),
) {
    fun chain(): List<EventSpec> = events.ifEmpty { legacyEvents(action, value) }
}

@Serializable
data class DialogSpec(
    val title: String = "",
    val message: String = "",
    val iconEmoji: String = "",
    val imageBase64: String = "",
    val backgroundColor: String = "#FFFDF8",
    val textColor: String = "#2B2118",
    val accentColor: String = "#D9733B",
    val cornerRadiusDp: Int = 24,
    val elevationDp: Int = 12,
    val textSizeSp: Int = 16,
    val cancelable: Boolean = true,
    val showDontShowAgain: Boolean = false,
    val buttons: List<DialogButtonSpec> = defaultButtons(),
    val whenTrigger: TriggerWhen = TriggerWhen.OPEN,
    val frequency: TriggerFrequency = TriggerFrequency.EVERY,
    val everyN: Int = 3,
    val delaySeconds: Int = 0,
) {
    companion object {
        fun defaultButtons() = listOf(
            DialogButtonSpec("حسناً", ButtonAction.DISMISS, "", ButtonStyle.PRIMARY),
            DialogButtonSpec("لاحقاً", ButtonAction.DISMISS, "", ButtonStyle.SECONDARY),
        )
    }
}

@Serializable
enum class FabPlacement {
    /** Draggable overlay pinned above the activity content. */
    @SerialName("OVERLAY") OVERLAY,

    /** Real button anchored at the bottom of the activity content. */
    @SerialName("INLINE") INLINE,

    /** Entry in the activity options menu; needs an ActionBar or a Toolbar host. */
    @SerialName("MENU") MENU,
}

@Serializable
data class FabSpec(
    val enabled: Boolean = false,
    val placement: FabPlacement = FabPlacement.OVERLAY,
    val shape: FabShape = FabShape.CIRCLE,
    val color: String = "#D9733B",
    val iconEmoji: String = "★",
    /** Text shown next to the icon in the inline placement. */
    val label: String = "",
    val alpha: Int = 100,
    val positionX: Float = 0.86f,
    val positionY: Float = 0.80f,
    val action: ButtonAction = ButtonAction.DISMISS,
    val value: String = "",
)

@Serializable
data class TargetSpec(
    val mode: TargetMode = TargetMode.LAUNCHER,
    val activities: List<String> = emptyList(),
    /** Strip a payload injected by an earlier run before injecting again. */
    val removePrevious: Boolean = false,
)

@Serializable
data class InjectionSpec(
    val version: Int = 2,
    val name: String = "حقن جديد",
    val target: TargetSpec = TargetSpec(),
    val dialog: DialogSpec? = DialogSpec(),
    /** Extra dialogs reachable through the "launch another dialog" event (index 1..n). */
    val extraDialogs: List<DialogSpec> = emptyList(),
    val fab: FabSpec = FabSpec(),
    val lock: LockSpec = LockSpec(),
    val page: PageSpec = PageSpec(),
) {
    /** Dialogs addressed by the runtime: index 0 is the primary dialog. */
    fun dialogChain(): List<DialogSpec> =
        (listOfNotNull(dialog) + extraDialogs).ifEmpty { listOf(DialogSpec()) }

    fun isEmpty(): Boolean =
        dialog == null && !fab.enabled && !lock.enabled && !page.enabled

    fun summaryAr(): String {
        val parts = mutableListOf<String>()
        if (dialog != null) parts += "دايلوك"
        if (extraDialogs.isNotEmpty()) parts += "+${extraDialogs.size} دايلوك"
        if (fab.enabled) parts += "زر عائم"
        if (lock.enabled) parts += "قفل"
        if (page.enabled) parts += "صفحة"
        if (parts.isEmpty()) parts += "لا شيء"
        return parts.joinToString(" + ")
    }
}
