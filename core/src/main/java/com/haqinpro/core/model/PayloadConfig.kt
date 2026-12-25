package com.haqinpro.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import com.haqinpro.core.util.JsonCodec

/**
 * The exact JSON contract consumed by the injected runtime (`:payload`).
 * Keys are short on purpose: this string travels inside AndroidManifest meta-data,
 * and a compact document keeps the manifest write cheap and the parse trivial.
 */
@Serializable
data class PayloadConfig(
    val v: Int = 2,
    val pkg: String,
    val dlg: PayloadDialog? = null,
    /** Extra dialogs addressable by the `DIALOG` event, index 1..n. */
    val xd: List<PayloadDialog> = emptyList(),
    val btn: PayloadFab? = null,
    val lock: PayloadLock? = null,
    val page: PayloadPage? = null,
    val onOpen: Boolean = false,
    val onExit: Boolean = false,
    val onResume: Boolean = false,
    val onBackground: Boolean = false,
    val targets: List<String> = emptyList(),
) {
    fun toJson(): String = JsonCodec.json.encodeToString(this)

    companion object {
        const val META_SUFFIX = ".CONFIG"
        const val PLACEHOLDER_PACKAGE = "x.h0000000000000000.inj"
        const val PAGE_ACTIVITY = "PageActivity"
        /** Application subclass shipped with the payload for hosts that declare none. */
        const val PAYLOAD_APPLICATION = "App"

        fun decode(raw: String): PayloadConfig? =
            runCatching { JsonCodec.json.decodeFromString<PayloadConfig>(raw) }.getOrNull()

        fun build(
            spec: InjectionSpec,
            payloadPackage: String,
            targets: List<String>,
        ): PayloadConfig {
            val dialogs = spec.dialogChain()
            val primary = spec.dialog?.let { encodeDialog(it) }
            val extras = spec.extraDialogs.map { encodeDialog(it) }
            val fab = spec.fab.takeIf { it.enabled }?.let { f ->
                PayloadFab(
                    md = f.placement.name,
                    sh = f.shape.name,
                    c = f.color,
                    ic = f.iconEmoji,
                    lb = f.label,
                    al = f.alpha,
                    x = f.positionX,
                    y = f.positionY,
                    a = f.action.name,
                    v = f.value,
                )
            }
            return PayloadConfig(
                pkg = payloadPackage,
                dlg = primary,
                xd = extras,
                btn = fab,
                lock = spec.lock.takeIf { it.enabled && it.hasPassword }?.let { encodeLock(it) },
                page = spec.page.takeIf { it.enabled }?.let { encodePage(it) },
                onOpen = spec.dialog?.whenTrigger == TriggerWhen.APP_OPEN,
                onExit = spec.dialog?.whenTrigger == TriggerWhen.EXIT,
                onResume = spec.dialog?.whenTrigger == TriggerWhen.RESUME,
                onBackground = spec.dialog?.whenTrigger == TriggerWhen.BACKGROUND,
                targets = targets,
            ).also { require(dialogs.isNotEmpty()) }
        }

        private fun encodeDialog(d: DialogSpec) = PayloadDialog(
            t = d.title,
            m = d.message,
            ic = d.iconEmoji,
            img = d.imageBase64,
            bg = d.backgroundColor,
            fg = d.textColor,
            ac = d.accentColor,
            cr = d.cornerRadiusDp,
            el = d.elevationDp,
            fs = d.textSizeSp,
            cc = d.cancelable,
            dna = d.showDontShowAgain,
            b = d.buttons.take(3).map { b ->
                PayloadDialogButton(
                    l = b.label,
                    a = b.action.name,
                    v = b.value,
                    s = if (b.style == ButtonStyle.PRIMARY) 1 else 0,
                    ev = b.events.map(::encodeEvent),
                    lv = b.longEvents.map(::encodeEvent),
                )
            },
            w = d.whenTrigger.name,
            f = d.frequency.name,
            n = d.everyN,
            dl = d.delaySeconds,
        )

        private fun encodeEvent(e: EventSpec): PayloadEvent = PayloadEvent(
            t = e.type.name,
            v = e.value,
            v2 = e.value2,
            k = e.key,
            th = e.then.map(::encodeEvent),
            el = e.otherwise.map(::encodeEvent),
        )

        private fun encodeLock(l: LockSpec) = PayloadLock(
            mode = l.mode.name,
            t = l.title,
            st = l.subtitle,
            ic = l.iconEmoji,
            it = l.inputType.name,
            bg = l.backgroundColor,
            fg = l.textColor,
            ac = l.accentColor,
            salt = l.salt,
            ver = l.verifier,
            iter = l.iterations,
            max = l.maxAttempts,
            steps = l.lockoutStepsSeconds,
            ex = l.exitAfterAttempts,
            bio = l.biometric,
            fq = l.forgotQuestion,
            fs = l.forgotAnswerSalt,
            fv = l.forgotAnswerVerifier,
            fu = l.forgotUrl,
            err = l.errorText,
            rem = l.remainingTemplate,
        )

        private fun encodePage(p: PageSpec) = PayloadPage(
            t = p.title,
            m = p.message,
            img = p.imageBase64,
            bg = p.backgroundColor,
            fg = p.textColor,
            ac = p.accentColor,
            b = p.buttons.take(6).map { b ->
                PayloadDialogButton(
                    l = b.label,
                    a = b.action.name,
                    v = b.value,
                    s = if (b.style == ButtonStyle.PRIMARY) 1 else 0,
                    ev = b.events.map(::encodeEvent),
                    lv = b.longEvents.map(::encodeEvent),
                )
            },
            on = p.openOnLaunch,
        )
    }
}

@Serializable
data class PayloadDialog(
    val t: String = "",
    val m: String = "",
    val ic: String = "",
    val img: String = "",
    val bg: String = "#FFFDF8",
    val fg: String = "#2B2118",
    val ac: String = "#D9733B",
    val cr: Int = 24,
    val el: Int = 12,
    val fs: Int = 16,
    val cc: Boolean = true,
    val dna: Boolean = false,
    val b: List<PayloadDialogButton> = emptyList(),
    val w: String = "OPEN",
    val f: String = "EVERY",
    val n: Int = 3,
    val dl: Int = 0,
)

@Serializable
data class PayloadDialogButton(
    val l: String = "",
    val a: String = "DISMISS",
    val v: String = "",
    val s: Int = 0,
    /** Tap chain. Empty means "use [a]/[v]". */
    val ev: List<PayloadEvent> = emptyList(),
    /** Long-press chain. */
    val lv: List<PayloadEvent> = emptyList(),
)

@Serializable
data class PayloadEvent(
    val t: String = "CLOSE",
    val v: String = "",
    val v2: String = "",
    val k: String = "",
    val th: List<PayloadEvent> = emptyList(),
    val el: List<PayloadEvent> = emptyList(),
)

@Serializable
data class PayloadFab(
    val md: String = "OVERLAY",
    val sh: String = "CIRCLE",
    val c: String = "#D9733B",
    val ic: String = "★",
    val lb: String = "",
    val al: Int = 100,
    val x: Float = 0.86f,
    val y: Float = 0.8f,
    val a: String = "DISMISS",
    val v: String = "",
)

@Serializable
data class PayloadLock(
    val mode: String = "SESSION",
    val t: String = "قفل التطبيق",
    val st: String = "",
    val ic: String = "🔒",
    val it: String = "NUMERIC",
    val bg: String = "#221B14",
    val fg: String = "#FFFDF8",
    val ac: String = "#D9733B",
    val salt: String = "",
    val ver: String = "",
    val iter: Int = 120_000,
    val max: Int = 5,
    val steps: List<Int> = listOf(5, 30, 60),
    val ex: Boolean = false,
    val bio: Boolean = false,
    val fq: String = "",
    val fs: String = "",
    val fv: String = "",
    val fu: String = "",
    val err: String = "كلمة المرور غير صحيحة",
    val rem: String = "المحاولات المتبقية: {n}",
)

@Serializable
data class PayloadPage(
    val t: String = "",
    val m: String = "",
    val img: String = "",
    val bg: String = "#FBF6EC",
    val fg: String = "#2B2118",
    val ac: String = "#D9733B",
    val b: List<PayloadDialogButton> = emptyList(),
    val on: Boolean = true,
)
