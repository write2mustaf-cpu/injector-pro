package com.haqinpro.engine

import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.EventSpec
import com.haqinpro.core.model.EventType
import com.haqinpro.core.model.FabShape
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.LockInputType
import com.haqinpro.core.model.LockMode
import com.haqinpro.core.model.LockSpec
import com.haqinpro.core.model.PageSpec
import com.haqinpro.core.model.PayloadConfig
import com.haqinpro.core.model.TriggerFrequency
import com.haqinpro.core.model.TriggerWhen

/**
 * The single source of the JSON used by `ConfigContractTest`.
 *
 * That test lives in the payload package so it can call the real parser that ships inside the APK;
 * this object feeds it exactly what the pipeline would write for a fully populated spec.
 */
object ConfigJsonFixture {

    const val PAYLOAD_PACKAGE = "x.hdeadbeefdeadbeef.inj"
    const val TARGET = "com.demo.MainActivity"
    const val TITLE = "عنوان تجريبي"
    const val MESSAGE = "نص الرسالة\nسطر ثانٍ"
    const val ICON = "🎉"
    const val BG = "#112233"
    const val FG = "#445566"
    const val ACCENT = "#778899"
    const val CORNER = 19
    const val ELEVATION = 7
    const val TEXT_SIZE = 21
    const val EVERY_N = 4
    const val DELAY = 3
    const val BUTTON_URL = "https://example.com/promo"
    const val BUTTON_LABEL = "افتح الرابط"
    const val FAB_LABEL = "قائمة"
    const val FAB_VALUE = "com.demo.Target"
    const val FAB_X = 0.25f
    const val FAB_Y = 0.75f
    const val LOCK_SALT = "c2FsdA=="
    const val LOCK_VERIFIER = "dmVyaWZpZXI="
    const val LOCK_ITERATIONS = 90_000
    const val PAGE_TITLE = "صفحة الترحيب"

    @JvmStatic
    fun spec(): InjectionSpec = InjectionSpec(
        name = "عقد",
        dialog = DialogSpec(
            title = TITLE,
            message = MESSAGE,
            iconEmoji = ICON,
            backgroundColor = BG,
            textColor = FG,
            accentColor = ACCENT,
            cornerRadiusDp = CORNER,
            elevationDp = ELEVATION,
            textSizeSp = TEXT_SIZE,
            cancelable = false,
            showDontShowAgain = true,
            whenTrigger = TriggerWhen.EXIT,
            frequency = TriggerFrequency.EVERY_N,
            everyN = EVERY_N,
            delaySeconds = DELAY,
            buttons = listOf(
                DialogButtonSpec(
                    label = BUTTON_LABEL,
                    action = ButtonAction.URL,
                    value = BUTTON_URL,
                    style = ButtonStyle.PRIMARY,
                    events = listOf(EventSpec(type = EventType.URL, value = BUTTON_URL)),
                ),
            ),
        ),
        extraDialogs = listOf(DialogSpec(title = "ثانوي", message = "نص ثانوي")),
        fab = FabSpec(
            enabled = true,
            shape = FabShape.ROUNDED,
            label = FAB_LABEL,
            action = ButtonAction.ACTIVITY,
            value = FAB_VALUE,
            positionX = FAB_X,
            positionY = FAB_Y,
            alpha = 64,
        ),
        lock = LockSpec(
            enabled = true,
            mode = LockMode.ALWAYS,
            inputType = LockInputType.TEXT,
            salt = LOCK_SALT,
            verifier = LOCK_VERIFIER,
            iterations = LOCK_ITERATIONS,
            biometric = true,
        ),
        page = PageSpec(enabled = true, title = PAGE_TITLE),
    )

    @JvmStatic
    fun json(): String = PayloadConfig.build(spec(), PAYLOAD_PACKAGE, listOf(TARGET)).toJson()
}
