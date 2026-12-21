package com.haqinpro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haqinpro.app.data.AppSettings
import com.haqinpro.app.data.TemplateRepository
import com.haqinpro.app.ui.StudioViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.DialogPreview
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinIconButton
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.components.StatPill
import com.haqinpro.app.ui.components.parseHexColor
import com.haqinpro.app.ui.shortName
import com.haqinpro.app.ui.studio.AdvancedBlock
import com.haqinpro.app.ui.studio.ChoiceGroup
import com.haqinpro.app.ui.studio.ColorField
import com.haqinpro.app.ui.studio.DialogButtonsTab
import com.haqinpro.app.ui.studio.DisabledNote
import com.haqinpro.app.ui.studio.EventChainEditor
import com.haqinpro.app.ui.studio.EventScope
import com.haqinpro.app.ui.studio.FlowChipRow
import com.haqinpro.app.ui.studio.ImageField
import com.haqinpro.app.ui.studio.LockTab
import com.haqinpro.app.ui.studio.PageTab
import com.haqinpro.app.ui.studio.SecondsField
import com.haqinpro.app.ui.studio.StudioSection
import com.haqinpro.app.ui.studio.StyleChip
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabPlacement
import com.haqinpro.core.model.FabShape
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TriggerFrequency
import com.haqinpro.core.model.TriggerWhen
import com.haqinpro.core.validation.SpecField
import com.haqinpro.core.validation.SpecIssue
import com.haqinpro.core.validation.SpecValidator
import kotlinx.coroutines.launch

private val SURFACE_COLORS = listOf("#FFFDF8", "#FFFFFF", "#FDF1E7", "#F3F7EC", "#1F1A15")
private val ACCENT_COLORS = listOf("#D9733B", "#6B7F4E", "#B3402F", "#3B6EA5", "#8C5BA8")
private val TEXT_COLORS = listOf("#2B2118", "#4A3B2C", "#FFFFFF")

/** Every collapsible block of the studio, in reading order. */
enum class Section(val title: String) {
    PREVIEW("المعاينة"),
    TARGET("التطبيق الهدف"),
    DIALOG("الدايلوك"),
    BUTTONS("أزرار الدايلوك"),
    EVENTS("الأحداث"),
    TIMING("التوقيت والتكرار"),
    FAB("الزر العائم"),
    LOCK("القفل"),
    PAGE("الصفحة الكاملة"),
    APPEARANCE("المظهر"),
    TEMPLATES("القوالب"),
    BUILD("البناء والتوقيع"),
    LOG("السجل والنسخ"),
    SETTINGS("إعدادات التطبيق"),
}

/** Which section owns an issue, so "ابنِ الآن" can open it and scroll to it. */
fun SpecField.section(): Section = when (this) {
    SpecField.TARGET_ACTIVITIES, SpecField.TARGET_APPLICATION -> Section.TARGET
    SpecField.DIALOG_TEXT, SpecField.DIALOG_IMAGE, SpecField.EXTRA_DIALOG -> Section.DIALOG
    SpecField.DIALOG_BUTTONS -> Section.BUTTONS
    SpecField.LOCK_PASSWORD, SpecField.LOCK_ANSWER -> Section.LOCK
    SpecField.PAGE_TEXT, SpecField.PAGE_IMAGE, SpecField.PAGE_BUTTONS -> Section.PAGE
    SpecField.FAB_VALUE, SpecField.FAB_PLACEMENT -> Section.FAB
}

@Composable
fun StudioScreen(
    projectId: String,
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onBuild: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenLog: () -> Unit = {},
) {
    val spec by viewModel.spec.collectAsStateSafe()
    val report by viewModel.report.collectAsStateSafe()
    val templates by viewModel.templatesList.collectAsStateSafe()
    val settings by viewModel.appSettings.collectAsStateSafe()
    val message by viewModel.message.collectAsStateSafe()
    val project by viewModel.project.collectAsStateSafe()

    val issues = remember(spec, report) { SpecValidator.validate(spec, report) }
    val blocking = remember(issues) { SpecValidator.blockers(issues) }

    val expanded: SnapshotStateMap<Section, Boolean> = remember {
        mutableStateMapOf(Section.PREVIEW to true, Section.TARGET to true, Section.DIALOG to true)
    }
    val listState: LazyListState = rememberLazyListState()

    var showTemplateDialog by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf("") }
    var jumpTarget by remember { mutableStateOf<Section?>(null) }

    LaunchedEffect(projectId) { viewModel.load(projectId) }
    LaunchedEffect(message) {
        if (message != null) {
            kotlinx.coroutines.delay(2_600)
            viewModel.consumeMessage()
        }
    }
    LaunchedEffect(jumpTarget) {
        val target = jumpTarget ?: return@LaunchedEffect
        expanded[target] = true
        listState.animateScrollToItem(Section.entries.indexOf(target) + 1)
        jumpTarget = null
    }

    fun focus(field: SpecField) {
        jumpTarget = field.section()
    }

    fun errorsOf(section: Section): List<String> =
        issues.filter { it.field.section() == section && it.blocking }.map { it.messageAr }.distinct()

    fun expand(section: Section) {
        expanded[section] = true
    }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "استوديو الحقن",
            subtitle = spec.name,
            collapsed = true,
            onBack = onBack,
            actions = {
                HaqinIconButton(onClick = { showTemplateDialog = true }) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = "حفظ كقالب")
                }
            },
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 120.dp, top = Space.xs),
            verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            item(key = "preview") {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        DialogPreview(spec, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(Space.xs))
                    FlowChipRow {
                        StatPill(if (spec.dialog != null) "دايلوك · ${spec.dialog!!.buttons.size} أزرار" else "دايلوك معطّل", "")
                        StatPill(if (spec.fab.enabled) "زر مفعّل" else "زر معطّل", "")
                        StatPill(if (spec.lock.enabled) "قفل" else "بلا قفل", "")
                        StatPill(if (spec.page.enabled) "صفحة" else "بلا صفحة", "")
                    }
                }
            }

            item(key = "target") {
                SectionShell(Section.TARGET, expanded, errorsOf(Section.TARGET)) {
                    StudioSection(
                        title = Section.TARGET.title,
                        summary = targetSummary(spec, project?.packageName, report?.versionName),
                        icon = Icons.Rounded.PhoneAndroid,
                        expanded = expanded[Section.TARGET] == true,
                        onExpandedChange = { expanded[Section.TARGET] = it },
                        errors = errorsOf(Section.TARGET),
                        testTag = "section_target",
                    ) {
                        TargetSection(spec, report, viewModel)
                    }
                }
            }

            item(key = "dialog") {
                SectionShell(Section.DIALOG, expanded, errorsOf(Section.DIALOG)) {
                    StudioSection(
                        title = Section.DIALOG.title,
                        summary = if (spec.dialog == null) "معطّل — لا تظهر أي نافذة"
                        else dialogSummary(spec.dialog!!),
                        icon = Icons.Rounded.Description,
                        expanded = expanded[Section.DIALOG] == true,
                        onExpandedChange = { expanded[Section.DIALOG] = it },
                        errors = errorsOf(Section.DIALOG),
                        switch = {
                            Switch(
                                checked = spec.dialog != null,
                                onCheckedChange = { on ->
                                    viewModel.update {
                                        it.copy(dialog = if (on) (it.dialog ?: DialogSpec()) else null)
                                    }
                                    if (on) expand(Section.DIALOG)
                                },
                                modifier = Modifier.testTag("dialog_switch"),
                            )
                        },
                    ) {
                        if (spec.dialog == null) {
                            DisabledNote(
                                "الدايلوك معطّل: لا يُحقن أي كود عرض. فعّله من المفتاح أعلى القسم، " +
                                    "أو استخدم الزر العائم/القفل/الصفحة كبديل.",
                            )
                        } else {
                            DialogSection(spec, viewModel, issues)
                        }
                    }
                }
            }

            item(key = "buttons") {
                SectionShell(Section.BUTTONS, expanded, errorsOf(Section.BUTTONS)) {
                    StudioSection(
                        title = Section.BUTTONS.title,
                        summary = if (spec.dialog == null) "تحتاج دايلوك مفعّلاً"
                        else "${spec.dialog!!.buttons.size} من 3 أزرار · ${dialogChainEvents(spec)} حدثاً",
                        icon = Icons.Rounded.AdsClick,
                        expanded = expanded[Section.BUTTONS] == true,
                        onExpandedChange = { expanded[Section.BUTTONS] = it },
                        errors = errorsOf(Section.BUTTONS),
                    ) {
                        if (spec.dialog == null) {
                            DisabledNote("فعّل الدايلوك أولاً — لا معنى لأزرار بلا نافذة.")
                        } else {
                            DialogButtonsTab(
                                spec = spec,
                                update = viewModel::update,
                                onOpenEvents = {
                                    expanded[Section.EVENTS] = true
                                    jumpTarget = Section.EVENTS
                                },
                            )
                        }
                    }
                }
            }

            item(key = "events") {
                SectionShell(Section.EVENTS, expanded, errorsOf(Section.EVENTS)) {
                    StudioSection(
                        title = Section.EVENTS.title,
                        summary = if (spec.dialog == null) "تحتاج دايلوك مفعّلاً"
                        else "${dialogChainEvents(spec)} حدثاً على ${spec.dialog!!.buttons.size} أزرار",
                        icon = Icons.Rounded.Bolt,
                        expanded = expanded[Section.EVENTS] == true,
                        onExpandedChange = { expanded[Section.EVENTS] = it },
                        errors = errorsOf(Section.EVENTS),
                    ) {
                        EventsSection(spec, viewModel)
                    }
                }
            }

            item(key = "timing") {
                SectionShell(Section.TIMING, expanded, emptyList()) {
                    StudioSection(
                        title = Section.TIMING.title,
                        summary = spec.dialog?.let { dialog ->
                            "${whenLabel(dialog.whenTrigger)} · ${frequencyLabel(dialog)} · تأخير ${dialog.delaySeconds}ث"
                        } ?: "تحتاج دايلوك مفعّلاً",
                        icon = Icons.Rounded.Schedule,
                        expanded = expanded[Section.TIMING] == true,
                        onExpandedChange = { expanded[Section.TIMING] = it },
                    ) {
                        if (spec.dialog == null) {
                            DisabledNote("التوقيت يخصّ الدايلوك؛ فعّله أولاً لتعديل متى يظهر.")
                        } else {
                            TimingSection(spec, viewModel)
                        }
                    }
                }
            }

            item(key = "fab") {
                SectionShell(Section.FAB, expanded, errorsOf(Section.FAB)) {
                    StudioSection(
                        title = Section.FAB.title,
                        summary = if (!spec.fab.enabled) "معطّل"
                        else "${placementLabel(spec.fab.placement)} · ${spec.fab.iconEmoji} · شفافية ${spec.fab.alpha}%",
                        icon = Icons.Rounded.SmartToy,
                        expanded = expanded[Section.FAB] == true,
                        onExpandedChange = { expanded[Section.FAB] = it },
                        errors = errorsOf(Section.FAB),
                        switch = {
                            Switch(
                                checked = spec.fab.enabled,
                                onCheckedChange = { on ->
                                    viewModel.update { it.copy(fab = it.fab.copy(enabled = on)) }
                                    if (on) expanded[Section.FAB] = true
                                },
                                modifier = Modifier.testTag("fab_switch"),
                            )
                        },
                    ) {
                        FabSection(spec, viewModel, issues)
                    }
                }
            }

            item(key = "lock") {
                SectionShell(Section.LOCK, expanded, errorsOf(Section.LOCK)) {
                    StudioSection(
                        title = Section.LOCK.title,
                        summary = if (!spec.lock.enabled) "معطّل"
                        else "مفعّل · ${if (spec.lock.mode.name == "SESSION") "مرة لكل جلسة" else "كل فتح"} · " +
                            "${spec.lock.maxAttempts} محاولات",
                        icon = Icons.Rounded.Lock,
                        expanded = expanded[Section.LOCK] == true,
                        onExpandedChange = { expanded[Section.LOCK] = it },
                        errors = errorsOf(Section.LOCK),
                        switch = {
                            Switch(
                                checked = spec.lock.enabled,
                                onCheckedChange = { on ->
                                    viewModel.update { it.copy(lock = it.lock.copy(enabled = on)) }
                                    if (on) expanded[Section.LOCK] = true
                                },
                                modifier = Modifier.testTag("lock_switch_top"),
                            )
                        },
                    ) {
                        LockTab(spec, viewModel::update, issues = issues)
                    }
                }
            }

            item(key = "page") {
                SectionShell(Section.PAGE, expanded, errorsOf(Section.PAGE)) {
                    StudioSection(
                        title = Section.PAGE.title,
                        summary = if (!spec.page.enabled) "معطّلة"
                        else "${spec.page.title.ifBlank { "بلا عنوان" }} · ${spec.page.buttons.size} أزرار",
                        icon = Icons.Rounded.Checklist,
                        expanded = expanded[Section.PAGE] == true,
                        onExpandedChange = { expanded[Section.PAGE] = it },
                        errors = errorsOf(Section.PAGE),
                        switch = {
                            Switch(
                                checked = spec.page.enabled,
                                onCheckedChange = { on ->
                                    viewModel.update { it.copy(page = it.page.copy(enabled = on)) }
                                    if (on) expanded[Section.PAGE] = true
                                },
                                modifier = Modifier.testTag("page_switch_top"),
                            )
                        },
                    ) {
                        PageTab(spec, viewModel::update, issues = issues)
                    }
                }
            }

            item(key = "appearance") {
                StudioSection(
                    title = Section.APPEARANCE.title,
                    summary = "ثيمات جاهزة تُطبّق الألوان على الدايلوك والصفحة والقفل والزر",
                    icon = Icons.Rounded.Palette,
                    expanded = expanded[Section.APPEARANCE] == true,
                    onExpandedChange = { expanded[Section.APPEARANCE] = it },
                    modifier = Modifier.padding(horizontal = Space.screen),
                ) {
                    AppearanceSection(spec, viewModel)
                }
            }

            item(key = "templates") {
                StudioSection(
                    title = Section.TEMPLATES.title,
                    summary = "${templates.size} قالب · حفظ/تطبيق/حذف/تصدير/استيراد",
                    icon = Icons.Rounded.Bookmark,
                    expanded = expanded[Section.TEMPLATES] == true,
                    onExpandedChange = { expanded[Section.TEMPLATES] = it },
                    modifier = Modifier.padding(horizontal = Space.screen),
                ) {
                    TemplatesSection(
                        templates = templates,
                        onApply = viewModel::applyTemplate,
                        onDelete = viewModel::deleteTemplate,
                        onSave = { showTemplateDialog = true },
                        exportJson = viewModel::exportTemplates,
                        importJson = viewModel::importTemplates,
                        onRestoreBuiltIns = viewModel::restoreBuiltInTemplates,
                    )
                }
            }

            item(key = "build") {
                StudioSection(
                    title = Section.BUILD.title,
                    summary = buildSummary(spec, settings),
                    icon = Icons.Rounded.Build,
                    expanded = expanded[Section.BUILD] == true,
                    onExpandedChange = { expanded[Section.BUILD] = it },
                    modifier = Modifier.padding(horizontal = Space.screen),
                ) {
                    BuildSection(spec, viewModel, settings)
                }
            }

            item(key = "log") {
                StudioSection(
                    title = Section.LOG.title,
                    summary = "السجل الكامل، النسخة الأصلية، تنظيف الملفات المؤقتة",
                    icon = Icons.Rounded.Info,
                    expanded = expanded[Section.LOG] == true,
                    onExpandedChange = { expanded[Section.LOG] = it },
                    modifier = Modifier.padding(horizontal = Space.screen),
                ) {
                    LogSection(projectId, viewModel, onOpenLog)
                }
            }

            item(key = "settings") {
                StudioSection(
                    title = Section.SETTINGS.title,
                    summary = "اللغة، المظهر، مجلد الحفظ، المفاتيح",
                    icon = Icons.Rounded.Settings,
                    expanded = expanded[Section.SETTINGS] == true,
                    onExpandedChange = { expanded[Section.SETTINGS] = it },
                    modifier = Modifier.padding(horizontal = Space.screen),
                ) {
                    Text(
                        "اللغة: ${if (settings.language == "ar") "العربية" else "English"} · " +
                            "المظهر: ${settings.theme.name.lowercase()} · " +
                            "بناء سريع: ${if (settings.quickTest) "مفعّل" else "متوقف"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HaqinSecondaryButton("فتح إعدادات التطبيق", onOpenSettings, Modifier.fillMaxWidth())
                    DisabledNote(
                        "مجلد الحفظ واللغة والمظهر تُدار من شاشة الإعدادات؛ هذه الشاشة تعرض ملخّصها " +
                            "فقط لتجنّب نسختين متعارضتين من نفس الإعداد.",
                    )
                }
            }

            if (blocking.isNotEmpty()) {
                item(key = "blockers") {
                    Box(Modifier.padding(horizontal = Space.screen)) {
                        BlockerCard(blocking) { issue -> focus(issue.field) }
                    }
                }
            }
        }

        val currentMessage = message
        if (currentMessage != null) {
            Box(Modifier.padding(horizontal = Space.screen)) {
                Snackbar(shape = RoundedCornerShape(18.dp)) { Text(currentMessage) }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.screen, vertical = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (blocking.isEmpty()) "جاهز للبناء" else "${blocking.size} مشكلة تمنع البناء",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (blocking.isEmpty()) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
                Text(
                    if (blocking.isEmpty()) "يُبنى ويُوقَّع ويُتحقق تلقائياً"
                    else blocking.first().messageAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(Space.sm))
            HaqinPrimaryButton(
                text = "ابنِ الآن",
                onClick = {
                    if (blocking.isNotEmpty()) {
                        focus(blocking.first().field)
                    } else {
                        viewModel.startBuild(
                            projectId,
                            onStarted = { onBuild() },
                            onError = { viewModel.pushMessage("${it.titleAr}: ${it.messageAr}") },
                        )
                    }
                },
                modifier = Modifier
                    .width(170.dp)
                    .testTag("build_now"),
            )
        }
    }

    if (showTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            title = { Text("حفظ كقالب") },
            text = {
                OutlinedTextField(
                    value = templateName,
                    onValueChange = { templateName = it },
                    label = { Text("اسم القالب") },
                    singleLine = true,
                )
            },
            confirmButton = {
                HaqinTextButton(onClick = {
                    viewModel.saveAsTemplate(templateName)
                    templateName = ""
                    showTemplateDialog = false
                }) { Text("حفظ") }
            },
            dismissButton = {
                HaqinTextButton(onClick = { showTemplateDialog = false }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun SectionShell(
    section: Section,
    expanded: SnapshotStateMap<Section, Boolean>,
    errors: List<String>,
    content: @Composable () -> Unit,
) {
    // Any section that receives an error opens itself, so the message is never hidden.
    LaunchedEffect(errors) {
        if (errors.isNotEmpty()) expanded[section] = true
    }
    Box(Modifier.padding(horizontal = Space.screen)) { content() }
}

@Composable
private fun BlockerCard(blockers: List<SpecIssue>, onJump: (SpecIssue) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(
            "${blockers.size} مشكلة تمنع البناء",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        blockers.forEach { issue ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(issue.messageAr, style = MaterialTheme.typography.bodySmall)
                    Text(
                        issue.hintAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HaqinTextButton(onClick = { onJump(issue) }) { Text("اذهب") }
            }
        }
    }
}

// ------------------------------------------------------------------ sections

@Composable
private fun TargetSection(spec: InjectionSpec, report: AnalysisReport?, viewModel: StudioViewModel) {
    val target = spec.target
    val activities = report?.activities?.map { it.name to it.isLauncher } ?: emptyList()

    Text(
        listOfNotNull(
            report?.packageName,
            report?.versionName?.let { "إصدار $it" },
            report?.minSdk?.let { "minSdk $it" },
            report?.targetSdk?.let { "targetSdk $it" },
            report?.dexFiles?.let { "${it.size} dex" },
            report?.abis?.takeIf { it.isNotEmpty() }?.joinToString(", "),
        ).joinToString(" · ").ifBlank { "لم يُحلّل الملف بعد" },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Space.xs))
    ChoiceGroup(
        options = TargetMode.entries.map { it to modeLabel(it) },
        selected = target.mode,
    ) { value -> viewModel.update { it.copy(target = it.target.copy(mode = value)) } }

    if (target.mode == TargetMode.SPECIFIC) {
        Spacer(Modifier.height(Space.xs))
        Text("اختر شاشة أو أكثر (${target.activities.size} مختارة):", style = MaterialTheme.typography.labelMedium)
        activities.take(40).forEach { (name, isLauncher) ->
            val selected = target.activities.contains(name)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                    .padding(start = Space.sm, end = Space.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(shortName(name), style = MaterialTheme.typography.titleSmall)
                    Text(
                        name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isLauncher) Text("رئيسية", style = MaterialTheme.typography.labelSmall)
                HaqinTextButton(onClick = {
                    val list = target.activities.toMutableList()
                    if (selected) list.remove(name) else list.add(name)
                    viewModel.update { it.copy(target = it.target.copy(activities = list)) }
                }) { Text(if (selected) "إزالة" else "إضافة") }
            }
        }
        if (activities.isEmpty()) {
            DisabledNote("لا شاشات معروفة — أعد تحليل ملف APK أولاً لقراءة الـ manifest.")
        }
    }

    if (target.mode == TargetMode.APPLICATION) {
        DisabledNote(
            "يُحقن في كائن Application: يظهر الأثر عند فتح التطبيق من أي شاشة، لكن عنصر القائمة " +
                "(MENU) غير متاح في هذا الوضع لأن Application بلا قائمة.",
        )
    }

    Spacer(Modifier.height(Space.xs))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("إزالة الحقن السابق قبل الحقن الجديد", style = MaterialTheme.typography.bodyMedium)
            Text(
                "يُفحص الـ manifest وdex عن بصمة سابقة فيُنظَّف الكود المرتبط بها أولاً.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = target.removePrevious,
            onCheckedChange = { value ->
                viewModel.update { it.copy(target = it.target.copy(removePrevious = value)) }
            },
        )
    }
    Text(
        "إعادة التوقيع تغيّر بصمة الحزمة: ستحتاج إلغاء تثبيت النسخة الأصلية قبل تثبيت المعدّلة.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun DialogSection(spec: InjectionSpec, viewModel: StudioViewModel, issues: List<SpecIssue>) {
    val dialog = spec.dialog ?: return
    var advanced by remember { mutableStateOf(false) }
    var newDialogTitle by remember { mutableStateOf("") }
    val textIssue = issues.firstOrNull { it.field == SpecField.DIALOG_TEXT && it.blocking }
    val imageIssue = issues.firstOrNull { it.field == SpecField.DIALOG_IMAGE }

    fun write(transform: (DialogSpec) -> DialogSpec) {
        viewModel.update { current -> current.copy(dialog = current.dialog?.let(transform)) }
    }

    OutlinedTextField(
        value = dialog.title,
        onValueChange = { value -> write { it.copy(title = value) } },
        label = { Text("العنوان") },
        singleLine = true,
        isError = textIssue != null,
        supportingText = {
            Text(textIssue?.let { "${it.messageAr} — ${it.hintAr}" } ?: "يظهر بخط عريض أعلى النافذة")
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_title"),
    )
    OutlinedTextField(
        value = dialog.message,
        onValueChange = { value -> write { it.copy(message = value) } },
        label = { Text("النص") },
        minLines = 3,
        isError = textIssue != null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_message"),
    )
    OutlinedTextField(
        value = dialog.iconEmoji,
        onValueChange = { value -> write { it.copy(iconEmoji = value.take(2)) } },
        label = { Text("أيقونة (إيموجي)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    ImageField(
        label = "صورة علوية",
        value = dialog.imageBase64,
        error = imageIssue?.let { "${it.messageAr} — ${it.hintAr}" },
    ) { encoded -> write { it.copy(imageBase64 = encoded) } }

    ColorField("لون الخلفية", dialog.backgroundColor, SURFACE_COLORS) { hex ->
        write { it.copy(backgroundColor = hex) }
    }
    ColorField("اللون الأساسي", dialog.accentColor, ACCENT_COLORS) { hex ->
        write { it.copy(accentColor = hex) }
    }
    ColorField("لون النص", dialog.textColor, TEXT_COLORS) { hex -> write { it.copy(textColor = hex) } }

    SecondsField("حواف البطاقة", dialog.cornerRadiusDp, 0..40, suffix = "dp") { value ->
        write { it.copy(cornerRadiusDp = value) }
    }
    SecondsField("حجم الخط", dialog.textSizeSp, 12..28, suffix = "sp") { value ->
        write { it.copy(textSizeSp = value) }
    }
    SecondsField("الظل", dialog.elevationDp, 0..24, suffix = "dp") { value ->
        write { it.copy(elevationDp = value) }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("قابل للإغلاق بالضغط خارجه", style = MaterialTheme.typography.bodyMedium)
            Text(
                if (dialog.cancelable) "الضغط خارج البطاقة أو زر الرجوع يغلقها"
                else "لا تُغلق إلا بزر — مفيد للرسائل الإلزامية",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = dialog.cancelable,
            onCheckedChange = { value -> write { it.copy(cancelable = value) } },
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("خيار «لا تعرض مجدداً»", style = MaterialTheme.typography.bodyMedium)
            Text(
                if (dialog.cancelable) "يُخفى الخيار إن كانت النافذة غير قابلة للإغلاق"
                else "معطّل: النافذة إلزامية ولا معنى لخيار الإخفاء",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = dialog.showDontShowAgain && dialog.cancelable,
            enabled = dialog.cancelable,
            onCheckedChange = { value -> write { it.copy(showDontShowAgain = value) } },
        )
    }

    AdvancedBlock(expanded = advanced, onToggle = { advanced = !advanced }) {
        SectionTitle("دايلوكات إضافية (${spec.extraDialogs.size})")
        Text(
            "تُفتح عبر حدث «إطلاق دايلوك آخر» بترتيبها (الدايلوك الأساسي رقم 0).",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        spec.extraDialogs.forEachIndexed { index, extra ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = extra.title,
                    onValueChange = { value ->
                        viewModel.update { current ->
                            val list = current.extraDialogs.toMutableList()
                            list[index] = extra.copy(title = value)
                            current.copy(extraDialogs = list)
                        }
                    },
                    label = { Text("عنوان الدايلوك ${index + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                HaqinIconButton(onClick = {
                    viewModel.update { current ->
                        current.copy(extraDialogs = current.extraDialogs.filterIndexed { i, _ -> i != index })
                    }
                }) { Icon(Icons.Rounded.Delete, contentDescription = "حذف الدايلوك") }
            }
            OutlinedTextField(
                value = extra.message,
                onValueChange = { value ->
                    viewModel.update { current ->
                        val list = current.extraDialogs.toMutableList()
                        list[index] = extra.copy(message = value)
                        current.copy(extraDialogs = list)
                    }
                },
                label = { Text("نص الدايلوك ${index + 1}") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newDialogTitle,
                onValueChange = { newDialogTitle = it },
                label = { Text("عنوان دايلوك جديد") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            HaqinTextButton(onClick = {
                if (newDialogTitle.isNotBlank()) {
                    viewModel.update {
                        it.copy(extraDialogs = it.extraDialogs + DialogSpec(title = newDialogTitle))
                    }
                    newDialogTitle = ""
                }
            }) { Text("+ إضافة") }
        }
    }
}

@Composable
private fun EventsSection(spec: InjectionSpec, viewModel: StudioViewModel) {
    val dialog = spec.dialog
    if (dialog == null) {
        DisabledNote("فعّل الدايلوك أولاً؛ الأحداث مرتبطة بأزراره.")
        return
    }
    if (dialog.buttons.isEmpty()) {
        DisabledNote("لا أزرار بعد. أضف زراً من قسم «أزرار الدايلوك» ثم ارجع هنا لبناء سلسلة أحداثه.")
        return
    }
    val dialogs = spec.dialogChain().size
    dialog.buttons.forEachIndexed { index, button ->
        Text("${index + 1}. ${button.label.ifBlank { "زر بلا نص" }}", style = MaterialTheme.typography.titleSmall)
        EventChainEditor(
            title = "أحداث النقرة",
            events = button.chain(),
            onChange = { events ->
                viewModel.update { current ->
                    val d = current.dialog ?: return@update current
                    val list = d.buttons.toMutableList()
                    list[index] = button.copy(events = events)
                    current.copy(dialog = d.copy(buttons = list))
                }
            },
            dialogCount = dialogs,
            scope = EventScope.DIALOG,
            addLabel = "إضافة حدث للنقرة",
        )
        EventChainEditor(
            title = "أحداث النقرة المطوّلة",
            events = button.longEvents,
            onChange = { events ->
                viewModel.update { current ->
                    val d = current.dialog ?: return@update current
                    val list = d.buttons.toMutableList()
                    list[index] = button.copy(longEvents = events)
                    current.copy(dialog = d.copy(buttons = list))
                }
            },
            dialogCount = dialogs,
            scope = EventScope.DIALOG,
            addLabel = "إضافة حدث للنقرة المطوّلة",
        )
        Spacer(Modifier.height(Space.xs))
    }
}

@Composable
private fun TimingSection(spec: InjectionSpec, viewModel: StudioViewModel) {
    val dialog = spec.dialog ?: return

    fun write(transform: (DialogSpec) -> DialogSpec) {
        viewModel.update { current -> current.copy(dialog = current.dialog?.let(transform)) }
    }

    Text("متى يظهر", style = MaterialTheme.typography.labelLarge)
    ChoiceGroup(
        options = TriggerWhen.entries.map { it to whenLabel(it) },
        selected = dialog.whenTrigger,
    ) { value -> write { it.copy(whenTrigger = value) } }

    Spacer(Modifier.height(Space.xs))
    Text("كم مرة", style = MaterialTheme.typography.labelLarge)
    ChoiceGroup(
        options = TriggerFrequency.entries.map { it to frequencyLabel(it) },
        selected = dialog.frequency,
    ) { value -> write { it.copy(frequency = value) } }

    if (dialog.frequency == TriggerFrequency.EVERY_N) {
        SecondsField("كل كم مرة", dialog.everyN, 2..20, suffix = "مرة") { value ->
            write { it.copy(everyN = value) }
        }
    } else {
        DisabledNote(
            when (dialog.frequency) {
                TriggerFrequency.FIRST -> "يظهر مرة واحدة فقط ثم يُسجَّل في SharedPreferences."
                TriggerFrequency.PER_VERSION -> "يعود الظهور عند كل إصدار جديد من التطبيق الهدف."
                else -> "يظهر في كل مرة يحقّق فيها الشرط."
            },
        )
    }
    SecondsField("تأخير العرض", dialog.delaySeconds, 0..30, suffix = "ثانية") { value ->
        write { it.copy(delaySeconds = value) }
    }
}

@Composable
private fun FabSection(spec: InjectionSpec, viewModel: StudioViewModel, issues: List<SpecIssue>) {
    val fab = spec.fab
    var advanced by remember { mutableStateOf(false) }
    val valueIssue = issues.firstOrNull { it.field == SpecField.FAB_VALUE }
    val placementIssue = issues.firstOrNull { it.field == SpecField.FAB_PLACEMENT }

    fun write(transform: (FabSpec) -> FabSpec) {
        viewModel.update { current -> current.copy(fab = transform(current.fab)) }
    }

    if (!fab.enabled) {
        DisabledNote("الزر معطّل: لا يُحقن أي View في التطبيق الهدف. فعّله من المفتاح أعلى القسم.")
        return
    }
    Text("الموضع", style = MaterialTheme.typography.labelLarge)
    ChoiceGroup(
        options = FabPlacement.entries.map { it to placementLabel(it) },
        selected = fab.placement,
    ) { value -> write { it.copy(placement = value) } }
    placementIssue?.let {
        Text(
            "${it.messageAr} — ${it.hintAr}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (fab.placement == FabPlacement.MENU) {
        DisabledNote(
            "عنصر القائمة يظهر في قائمة النقاط الثلاث ويحتاج ActionBar أو Toolbar في التطبيق الهدف؛ " +
                "بلا شريط أدوات لن يظهر العنصر.",
        )
    }

    Text("الشكل", style = MaterialTheme.typography.labelLarge)
    ChoiceGroup(
        options = FabShape.entries.map { it to shapeLabel(it) },
        selected = fab.shape,
    ) { value -> write { it.copy(shape = value) } }

    ColorField("اللون", fab.color, ACCENT_COLORS) { hex -> write { it.copy(color = hex) } }
    OutlinedTextField(
        value = fab.iconEmoji,
        onValueChange = { text -> write { it.copy(iconEmoji = text.take(2)) } },
        label = { Text("الأيقونة (إيموجي)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (fab.placement != FabPlacement.OVERLAY) {
        OutlinedTextField(
            value = fab.label,
            onValueChange = { text -> write { it.copy(label = text.take(40)) } },
            label = { Text(if (fab.placement == FabPlacement.MENU) "نص العنصر" else "نص الزر") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        DisabledNote("نص الزر غير مستخدم في الوضع العائم — الزر أيقونة فقط. اختر «داخل الواجهة» لإظهار نص.")
    }

    SecondsField("الشفافية", fab.alpha, 30..100, suffix = "%") { value -> write { it.copy(alpha = value) } }
    if (fab.placement == FabPlacement.OVERLAY) {
        SecondsField("الموضع الأفقي", (fab.positionX * 100).toInt(), 2..92, suffix = "%") { value ->
            write { it.copy(positionX = value / 100f) }
        }
        SecondsField("الموضع الرأسي", (fab.positionY * 100).toInt(), 2..92, suffix = "%") { value ->
            write { it.copy(positionY = value / 100f) }
        }
    } else {
        DisabledNote("الموضع الرقمي يخصّ الزر العائم القابل للسحب فقط.")
    }

    Spacer(Modifier.height(Space.xs))
    Text("عند الضغط", style = MaterialTheme.typography.labelLarge)
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        StyleChip(text = actionLabel(fab.action), selected = true) { menuOpen = true }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            ButtonAction.entries.forEach { action ->
                DropdownMenuItem(
                    text = { Text(actionLabel(action)) },
                    onClick = {
                        menuOpen = false
                        write { it.copy(action = action) }
                    },
                )
            }
        }
    }
    if (needsValue(fab.action)) {
        OutlinedTextField(
            value = fab.value,
            onValueChange = { text -> write { it.copy(value = text) } },
            label = { Text(valueHint(fab.action)) },
            singleLine = true,
            isError = valueIssue != null,
            supportingText = { valueIssue?.let { Text("${it.messageAr} — ${it.hintAr}") } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    AdvancedBlock(expanded = advanced, onToggle = { advanced = !advanced }) {
        Text(
            "الزر يُضاف برمجياً إلى android.R.id.content مع حماية من الحقن المزدوج، ويتذكر موضعه " +
                "في SharedPreferences بعد السحب.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppearanceSection(spec: InjectionSpec, viewModel: StudioViewModel) {
    val themes = listOf(
        "كريمي دافئ" to Triple("#FFFDF8", "#2B2118", "#D9733B"),
        "ليلي عميق" to Triple("#1F1A15", "#F3E9DA", "#D9733B"),
        "أخضر زيتوني" to Triple("#F3F7EC", "#2B2118", "#6B7F4E"),
        "أزرق هادئ" to Triple("#F2F6FB", "#1F2A37", "#3B6EA5"),
        "أحمر ترابي" to Triple("#FBF1ED", "#2B2118", "#B3402F"),
    )
    Text(
        "اختر ثيماً فيُطبَّق على الدايلوك والصفحة والقفل والزر معاً؛ التغيير يُكتب في المشروع فوراً.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    themes.forEach { (name, colors) ->
        val (bg, text, accent) = colors
        val selected = spec.dialog?.backgroundColor.equals(bg, ignoreCase = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(34.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(parseHexColor(bg, Color.White)),
            )
            Spacer(Modifier.width(Space.xs))
            Box(
                Modifier
                    .width(14.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(parseHexColor(accent, Color.Gray)),
            )
            Spacer(Modifier.width(Space.xs))
            Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            HaqinTextButton(onClick = {
                viewModel.update { current ->
                    current.copy(
                        dialog = current.dialog?.copy(
                            backgroundColor = bg,
                            textColor = text,
                            accentColor = accent,
                        ),
                        page = current.page.copy(
                            backgroundColor = bg,
                            textColor = text,
                            accentColor = accent,
                        ),
                        lock = current.lock.copy(
                            backgroundColor = if (bg == "#1F1A15") "#221B14" else bg,
                            textColor = text,
                            accentColor = accent,
                        ),
                        fab = current.fab.copy(color = accent),
                    )
                }
                viewModel.pushMessage("طُبّق ثيم «$name»")
            }) { Text(if (selected) "مطبَّق" else "تطبيق") }
        }
    }
    DisabledNote(
        "الثيم هنا يخصّ العناصر المحقونة فقط. مظهر تطبيق حاقن برو نفسه يُضبط من شاشة الإعدادات " +
            "(فاتح/داكن/تلقائي).",
    )
}

@Composable
private fun TemplatesSection(
    templates: List<TemplateRepository.Template>,
    onApply: (TemplateRepository.Template) -> Unit,
    onDelete: (String) -> Unit,
    onSave: () -> Unit,
    exportJson: () -> String,
    importJson: (String) -> Unit,
    onRestoreBuiltIns: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(exportJson().toByteArray())
                    }
                }
            }
        }
    }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (raw != null) importJson(raw)
            }
        }
    }

    if (templates.isEmpty()) {
        Text("لا قوالب بعد.", style = MaterialTheme.typography.bodySmall)
    }
    templates.forEach { template ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(template.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    template.spec.summaryAr(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HaqinTextButton(onClick = { onApply(template) }) { Text("تطبيق") }
            if (!template.builtIn) {
                HaqinIconButton(onClick = { onDelete(template.id) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "حذف القالب")
                }
            }
        }
    }
    Spacer(Modifier.height(Space.xs))
    FlowChipRow {
        StyleChip("حفظ الحالي كقالب", selected = false, onClick = onSave)
        StyleChip("تصدير JSON", selected = false) { exportLauncher.launch("haqin-templates.json") }
        StyleChip("استيراد JSON", selected = false) { importLauncher.launch("application/json") }
        StyleChip("استعادة القوالب المدمجة", selected = false) { onRestoreBuiltIns() }
    }
    DisabledNote("القوالب المدمجة لا تُحذف. التطبيق يستبدل إعدادات الحقن ويُبقي اسم المشروع وهدفه.")
}

@Composable
private fun BuildSection(spec: InjectionSpec, viewModel: StudioViewModel, settings: AppSettings) {
    OutlinedTextField(
        value = spec.name,
        onValueChange = { name ->
            viewModel.update { it.copy(name = name.take(48)) }
            viewModel.saveSpec()
        },
        label = { Text("اسم الملف الناتج") },
        singleLine = true,
        supportingText = { Text("يُحفظ الملف بصيغة <الاسم>-<بادئة المشروع>-signed.apk") },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        if (settings.defaultKeyPath == null) "المفتاح: الافتراضي المرفق داخل مساحة التطبيق"
        else "المفتاح: ${settings.defaultKeyAlias ?: "الافتراضي"} · " +
            settings.defaultKeyPath.substringAfterLast('/'),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text("مخططات التوقيع", style = MaterialTheme.typography.labelLarge)
    SignRow("v1 (JAR) — لازم لأندرويد 6 وأقدم", settings.signV1) { on ->
        viewModel.setSignSchemes(on, settings.signV2, settings.signV3)
    }
    SignRow("v2 (APK Signature Scheme)", settings.signV2) { on ->
        viewModel.setSignSchemes(settings.signV1, on, settings.signV3)
    }
    SignRow("v3 (تدوير المفاتيح)", settings.signV3) { on ->
        viewModel.setSignSchemes(settings.signV1, settings.signV2, on)
    }
    DisabledNote(
        "v2 مفعّل دائماً كحد أدنى (يُفرض عند إيقاف الجميع). الترتيب محاذاة ثم توقيع، " +
            "ويُتحقق من الحزمة الناتجة قبل عرضها.",
    )
}

@Composable
private fun SignRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LogSection(projectId: String, viewModel: StudioViewModel, onOpenLog: () -> Unit) {
    FlowChipRow {
        StyleChip("فتح السجل الكامل", selected = false, onClick = onOpenLog)
        StyleChip("استعادة النسخة الأصلية", selected = false) { viewModel.restoreOriginal(projectId) }
        StyleChip("تنظيف الملفات المؤقتة", selected = false) { viewModel.clearTemp(projectId) }
    }
    DisabledNote(
        "الاستعادة تنسخ original.apk إلى مجلد المخرجات دون المساس بالمشروع؛ والتنظيف يحذف مجلد " +
            "العمل ويُبقي النسخة الأصلية وملف التحليل.",
    )
}

// ------------------------------------------------------------------ helpers

private fun targetSummary(spec: InjectionSpec, packageName: String?, versionName: String?): String =
    buildString {
        append(modeLabel(spec.target.mode))
        if (spec.target.mode == TargetMode.SPECIFIC) append(" · ${spec.target.activities.size} شاشة")
        if (packageName != null) append(" · $packageName")
        if (versionName != null) append(" · $versionName")
    }

private fun dialogSummary(dialog: DialogSpec): String =
    "${dialog.title.ifBlank { dialog.message.take(24).ifBlank { "بلا نص" } }} · ${dialog.buttons.size} أزرار · ${dialog.cornerRadiusDp}dp"

private fun dialogChainEvents(spec: InjectionSpec): Int =
    spec.dialog?.buttons?.sumOf { it.chain().size + it.longEvents.size } ?: 0

private fun buildSummary(spec: InjectionSpec, settings: AppSettings): String =
    "${spec.name} · v1 ${settings.signV1.tick()} · v2 ${settings.signV2.tick()} · v3 ${settings.signV3.tick()}"

private fun Boolean.tick(): String = if (this) "✓" else "✗"

private fun modeLabel(mode: TargetMode): String = when (mode) {
    TargetMode.LAUNCHER -> "الشاشة الرئيسية"
    TargetMode.APPLICATION -> "التطبيق كامل"
    TargetMode.SPECIFIC -> "شاشات محددة"
    TargetMode.ALL -> "كل الشاشات"
}

private fun whenLabel(whenTrigger: TriggerWhen): String = when (whenTrigger) {
    TriggerWhen.OPEN -> "عند فتح الشاشة"
    TriggerWhen.APP_OPEN -> "عند فتح التطبيق"
    TriggerWhen.EXIT -> "عند الخروج"
}

private fun frequencyLabel(frequency: TriggerFrequency): String = when (frequency) {
    TriggerFrequency.EVERY -> "كل مرة"
    TriggerFrequency.FIRST -> "أول مرة"
    TriggerFrequency.EVERY_N -> "كل N مرات"
    TriggerFrequency.PER_VERSION -> "مرة لكل إصدار"
}

private fun frequencyLabel(dialog: DialogSpec): String =
    if (dialog.frequency == TriggerFrequency.EVERY_N) "كل ${dialog.everyN} مرات"
    else frequencyLabel(dialog.frequency)

private fun placementLabel(placement: FabPlacement): String = when (placement) {
    FabPlacement.OVERLAY -> "عائم قابل للسحب"
    FabPlacement.INLINE -> "داخل الواجهة"
    FabPlacement.MENU -> "عنصر قائمة"
}

private fun shapeLabel(shape: FabShape): String = when (shape) {
    FabShape.CIRCLE -> "دائري"
    FabShape.ROUNDED -> "مدوّر"
    FabShape.SQUARE -> "مربع"
}

private fun actionLabel(action: ButtonAction): String = when (action) {
    ButtonAction.DISMISS -> "إغلاق"
    ButtonAction.URL -> "فتح رابط"
    ButtonAction.TELEGRAM -> "تيليجرام"
    ButtonAction.WHATSAPP -> "واتساب"
    ButtonAction.SHARE -> "مشاركة"
    ButtonAction.RATE -> "تقييم التطبيق"
    ButtonAction.ACTIVITY -> "فتح شاشة"
    ButtonAction.EXIT -> "إغلاق التطبيق"
}

private fun needsValue(action: ButtonAction): Boolean = when (action) {
    ButtonAction.URL, ButtonAction.TELEGRAM, ButtonAction.WHATSAPP,
    ButtonAction.SHARE, ButtonAction.ACTIVITY,
    -> true
    else -> false
}

private fun valueHint(action: ButtonAction): String = when (action) {
    ButtonAction.URL -> "https://…"
    ButtonAction.TELEGRAM -> "https://t.me/username"
    ButtonAction.WHATSAPP -> "9665xxxxxxxx"
    ButtonAction.SHARE -> "نص المشاركة"
    ButtonAction.ACTIVITY -> "com.example.TargetActivity"
    else -> "القيمة"
}
