package com.haqinpro.core.validation

import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.EventSpec
import com.haqinpro.core.model.EventType
import com.haqinpro.core.model.FabPlacement
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.legacyEvents

/** Where an issue belongs, so the editor can expand the right section and focus the field. */
enum class SpecField {
    TARGET_ACTIVITIES,
    TARGET_APPLICATION,
    DIALOG_TEXT,
    DIALOG_IMAGE,
    DIALOG_BUTTONS,
    LOCK_PASSWORD,
    LOCK_ANSWER,
    PAGE_TEXT,
    PAGE_IMAGE,
    PAGE_BUTTONS,
    FAB_VALUE,
    FAB_PLACEMENT,
    EXTRA_DIALOG,
}

/**
 * One actionable finding. [hintAr] always explains *why* and what to type, so the editor never
 * shows a bare red field.
 */
data class SpecIssue(
    val field: SpecField,
    val messageAr: String,
    val hintAr: String,
    val blocking: Boolean = true,
)

/**
 * Validates a spec the same way the pipeline does, but before any work starts. The pipeline
 * keeps its own guards: this is the editor's early-warning layer, not a replacement.
 */
object SpecValidator {

    private val packageRegex = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    private val classRegex = Regex("^[A-Za-z_][\\w$]*(\\.[A-Za-z_][\\w$]*)+$")
    private val urlRegex = Regex("^(https?|tg|mailto|tel):\\S+$")

    /** 1.5 MB of base64 is ~1.1 MB of bytes: enough for a banner, far below dex limits. */
    const val MAX_IMAGE_BASE64 = 1_500_000

    fun validate(spec: InjectionSpec, analysis: AnalysisReport? = null): List<SpecIssue> {
        val issues = mutableListOf<SpecIssue>()

        if (spec.dialog == null && !spec.fab.enabled && !spec.lock.enabled && !spec.page.enabled) {
            issues += SpecIssue(
                SpecField.DIALOG_TEXT,
                "لا يوجد شيء للحقن",
                "فعّل الدايلوك أو الزر العائم أو القفل أو الصفحة — بدونها لن يتغيّر التطبيق.",
            )
        }

        when (spec.target.mode) {
            TargetMode.SPECIFIC -> if (spec.target.activities.isEmpty()) {
                issues += SpecIssue(
                    SpecField.TARGET_ACTIVITIES,
                    "لم تختر أي شاشة",
                    "اختر شاشة واحدة على الأقل، أو بدّل إلى «الشاشة الرئيسية» أو «كل الشاشات».",
                )
            }
            TargetMode.APPLICATION -> if (analysis != null && analysis.applicationClass == null) {
                issues += SpecIssue(
                    SpecField.TARGET_APPLICATION,
                    "التطبيق لا يعرّف Application خاصة",
                    "اختر «الشاشة الرئيسية» بدلاً من «التطبيق كامل» — لا يوجد كائن Application للحقن فيه.",
                )
            }
            else -> Unit
        }

        spec.dialog?.let { dialog ->
            if (dialog.title.isBlank() && dialog.message.isBlank()) {
                issues += SpecIssue(
                    SpecField.DIALOG_TEXT,
                    "الدايلوك بلا عنوان أو نص",
                    "اكتب عنواناً أو نصاً على الأقل؛ الدايلوك الفارغ يظهر كبطاقة بيضاء بلا معنى.",
                )
            }
            if (dialog.imageBase64.length > MAX_IMAGE_BASE64) {
                issues += SpecIssue(
                    SpecField.DIALOG_IMAGE,
                    "الصورة أكبر من الحد المسموح",
                    "اختر صورة أصغر (أقل من 1.1 م.ب) — الصورة تُدمج داخل dex وتضخّم الحزمة.",
                )
            }
            if (dialog.buttons.size > 3) {
                issues += SpecIssue(
                    SpecField.DIALOG_BUTTONS,
                    "الحد الأقصى ثلاثة أزرار",
                    "احذف زراً أو انقل أحداثه إلى سلسلة النقرة لزر موجود.",
                )
            }
            validateButtons(dialog.buttons, SpecField.DIALOG_BUTTONS, issues)
        }

        spec.extraDialogs.forEachIndexed { index, dialog ->
            if (dialog.title.isBlank() && dialog.message.isBlank()) {
                issues += SpecIssue(
                    SpecField.EXTRA_DIALOG,
                    "الدايلوك الإضافي ${index + 1} بلا عنوان أو نص",
                    "افتح «إعدادات متقدمة» في قسم الدايلوك واكتب له عنواناً أو نصاً، أو احذفه.",
                )
            }
            validateButtons(dialog.buttons, SpecField.DIALOG_BUTTONS, issues)
        }

        if (spec.fab.enabled) {
            val fab = spec.fab
            if (fab.placement == FabPlacement.MENU && spec.target.mode == TargetMode.APPLICATION) {
                issues += SpecIssue(
                    SpecField.FAB_PLACEMENT,
                    "عنصر القائمة يحتاج شاشة",
                    "اختر «عائم» أو «داخل الواجهة»، أو بدّل الهدف إلى شاشة محددة — Application لا يملك قائمة.",
                )
            }
            if (needsValue(fab.action) && fab.value.isBlank()) {
                issues += SpecIssue(
                    SpecField.FAB_VALUE,
                    "الزر العائم بلا قيمة لإجراءه",
                    "اكتب ${actionHint(fab.action)} وإلا فالضغط لا يفعل شيئاً.",
                )
            }
        }

        if (spec.lock.enabled) {
            if (!spec.lock.hasPassword) {
                issues += SpecIssue(
                    SpecField.LOCK_PASSWORD,
                    "القفل مفعّل بلا كلمة مرور",
                    "اكتب كلمة المرور في حقلها — تُخزَّن كبصمة PBKDF2 مع salt، لا كنص صريح.",
                )
            }
            if (spec.lock.iterations < 10_000) {
                issues += SpecIssue(
                    SpecField.LOCK_PASSWORD,
                    "عدد دورات PBKDF2 منخفض جداً",
                    "استخدم 100000 دورة على الأقل؛ القيمة الحالية ${spec.lock.iterations} تُضعف البصمة.",
                    blocking = false,
                )
            }
            if (spec.lock.forgotQuestion.isNotBlank() && !spec.lock.hasForgotAnswer) {
                issues += SpecIssue(
                    SpecField.LOCK_ANSWER,
                    "سؤال الأمان بلا جواب",
                    "اكتب الجواب ليُخزَّن كبصمة، أو أفرغ السؤال — سؤال بلا جواب لا يمكن التحقق منه.",
                    blocking = false,
                )
            }
        }

        if (spec.page.enabled) {
            if (spec.page.title.isBlank() && spec.page.message.isBlank()) {
                issues += SpecIssue(
                    SpecField.PAGE_TEXT,
                    "الصفحة بلا عنوان أو نص",
                    "اكتب عنواناً أو نصاً للصفحة؛ الصفحة الفارغة تظهر بيضاء.",
                )
            }
            if (spec.page.imageBase64.length > MAX_IMAGE_BASE64) {
                issues += SpecIssue(
                    SpecField.PAGE_IMAGE,
                    "صورة الصفحة أكبر من الحد المسموح",
                    "اختر صورة أصغر (أقل من 1.1 م.ب).",
                )
            }
            if (spec.page.buttons.isEmpty()) {
                issues += SpecIssue(
                    SpecField.PAGE_BUTTONS,
                    "الصفحة بلا أزرار",
                    "أضف زر «متابعة» على الأقل؛ بدون زر لا يمكن الخروج من الصفحة.",
                )
            }
            validateButtons(spec.page.buttons, SpecField.PAGE_BUTTONS, issues)
        }

        return issues
    }

    fun blockers(issues: List<SpecIssue>): List<SpecIssue> = issues.filter { it.blocking }

    private fun validateButtons(
        buttons: List<DialogButtonSpec>,
        field: SpecField,
        issues: MutableList<SpecIssue>,
    ) {
        buttons.forEachIndexed { index, button ->
            if (button.label.isBlank()) {
                issues += SpecIssue(
                    field,
                    "الزر ${index + 1} بلا نص",
                    "اكتب نصاً قصيراً يوضّح نتيجة الضغط، مثل «حسناً» أو «لاحقاً».",
                    blocking = false,
                )
            }
            val chain = button.events.ifEmpty { legacyEvents(button.action, button.value) }
            validateChain(chain, field, issues)
            validateChain(button.longEvents, field, issues)
        }
    }

    private fun validateChain(
        events: List<EventSpec>,
        field: SpecField,
        issues: MutableList<SpecIssue>,
    ) {
        events.forEach { event ->
            when (event.type) {
                EventType.URL -> if (!urlRegex.matches(event.value.trim())) {
                    issues += SpecIssue(
                        field,
                        "رابط غير صالح: ${event.value.ifBlank { "(فارغ)" }}",
                        "اكتب رابطاً يبدأ بـ https:// أو tg: أو mailto: — غير ذلك لا يُفتح على الجهاز.",
                    )
                }
                EventType.PACKAGE -> if (!packageRegex.matches(event.value.trim())) {
                    issues += SpecIssue(
                        field,
                        "اسم حزمة غير صالح: ${event.value.ifBlank { "(فارغ)" }}",
                        "اكتب الحزمة بصيغة com.company.app بدون مسافات.",
                    )
                }
                EventType.ACTIVITY -> if (!classRegex.matches(event.value.trim())) {
                    issues += SpecIssue(
                        field,
                        "اسم شاشة غير صالح: ${event.value.ifBlank { "(فارغ)" }}",
                        "اكتب الاسم الكامل للكلاس مثل com.app.SettingsActivity.",
                    )
                }
                EventType.DELAY -> if (event.value.trim().toLongOrNull()?.let { it in 0..600_000 } != true) {
                    issues += SpecIssue(
                        field,
                        "مدة التأخير غير صالحة",
                        "اكتب عدداً بالملي ثانية بين 0 و600000 (ثانية واحدة = 1000).",
                    )
                }
                EventType.SNOOZE -> if (event.value.trim().toIntOrNull()?.let { it in 1..86_400 } != true) {
                    issues += SpecIssue(
                        field,
                        "مدة التأجيل غير صالحة",
                        "اكتب عدداً بالثواني بين 1 و86400.",
                    )
                }
                EventType.CONDITION -> {
                    validateChain(event.then, field, issues)
                    validateChain(event.otherwise, field, issues)
                }
                else -> Unit
            }
        }
    }

    private fun needsValue(action: ButtonAction): Boolean = when (action) {
        ButtonAction.URL, ButtonAction.TELEGRAM, ButtonAction.WHATSAPP,
        ButtonAction.SHARE, ButtonAction.ACTIVITY,
        -> true
        else -> false
    }

    private fun actionHint(action: ButtonAction): String = when (action) {
        ButtonAction.URL -> "الرابط الكامل (https://…)"
        ButtonAction.TELEGRAM -> "اسم المستخدم أو الرابط"
        ButtonAction.WHATSAPP -> "رقم الواتساب بالصيغة الدولية"
        ButtonAction.SHARE -> "نص المشاركة"
        ButtonAction.ACTIVITY -> "اسم الشاشة الكامل"
        else -> "القيمة"
    }
}
