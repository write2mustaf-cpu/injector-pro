package com.haqinpro.app.ui.screens

import com.haqinpro.app.R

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import com.haqinpro.app.ui.studio.hint
import com.haqinpro.app.ui.studio.title
import com.haqinpro.app.ui.studio.titleAndHint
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
import com.haqinpro.app.ui.errors.ErrorText

private val SURFACE_COLORS = listOf("#FFFDF8", "#FFFFFF", "#FDF1E7", "#F3F7EC", "#1F1A15")
private val ACCENT_COLORS = listOf("#D9733B", "#6B7F4E", "#B3402F", "#3B6EA5", "#8C5BA8")
private val TEXT_COLORS = listOf("#2B2118", "#4A3B2C", "#FFFFFF")

/** Every collapsible block of the studio, in reading order. */
enum class Section(val titleRes: Int) {
    PREVIEW(R.string.studio_section_preview),
    TARGET(R.string.studio_section_target),
    DIALOG(R.string.studio_section_dialog),
    BUTTONS(R.string.studio_section_buttons),
    EVENTS(R.string.studio_section_events),
    TIMING(R.string.studio_section_timing),
    FAB(R.string.studio_section_fab),
    LOCK(R.string.studio_section_lock),
    PAGE(R.string.studio_section_page),
    APPEARANCE(R.string.studio_section_appearance),
    TEMPLATES(R.string.studio_section_templates),
    BUILD(R.string.studio_section_build),
    LOG(R.string.studio_section_log),
}

/** Resolved on every composition, so section titles follow the chosen language. */
@Composable
fun Section.title(): String = stringResource(titleRes)

/** Which section owns an issue, so the build button can open it and scroll to it. */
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
    val context = LocalContext.current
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
        issues.filter { it.field.section() == section && it.blocking }
            .map { it.title(context) }
            .distinct()

    fun expand(section: Section) {
        expanded[section] = true
    }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = stringResource(R.string.studio_title),
            subtitle = spec.name,
            collapsed = true,
            onBack = onBack,
            actions = {
                HaqinIconButton(onClick = { showTemplateDialog = true }) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = stringResource(R.string.studio_save_as_template))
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
                        StatPill(
                            if (spec.dialog != null) {
                                stringResource(R.string.studio_dialog_pill_buttons, spec.dialog!!.buttons.size)
                            } else {
                                stringResource(R.string.studio_dialog_off)
                            },
                            "",
                        )
                        StatPill(if (spec.fab.enabled) stringResource(R.string.studio_fab_on) else stringResource(R.string.studio_fab_off), "")
                        StatPill(
                            if (spec.lock.enabled) stringResource(R.string.studio_section_lock)
                            else stringResource(R.string.studio_no_lock),
                            "",
                        )
                        StatPill(
                            if (spec.page.enabled) stringResource(R.string.studio_page)
                            else stringResource(R.string.studio_no_page),
                            "",
                        )
                    }
                }
            }

            item(key = "target") {
                SectionShell(Section.TARGET, expanded, errorsOf(Section.TARGET)) {
                    StudioSection(
                        title = Section.TARGET.title(),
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
                        title = Section.DIALOG.title(),
                        summary = if (spec.dialog == null) stringResource(R.string.studio_dialog_off_summary)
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
                                stringResource(R.string.studio_dialog_off_note_1) + " " +
                                    stringResource(R.string.studio_dialog_off_note_2),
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
                        title = Section.BUTTONS.title(),
                        summary = if (spec.dialog == null) stringResource(R.string.studio_needs_dialog)
                        else stringResource(
                            R.string.studio_buttons_summary,
                            spec.dialog!!.buttons.size,
                            dialogChainEvents(spec),
                        ),
                        icon = Icons.Rounded.AdsClick,
                        expanded = expanded[Section.BUTTONS] == true,
                        onExpandedChange = { expanded[Section.BUTTONS] = it },
                        errors = errorsOf(Section.BUTTONS),
                    ) {
                        if (spec.dialog == null) {
                            DisabledNote(stringResource(R.string.studio_enable_dialog_first))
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
                        title = Section.EVENTS.title(),
                        summary = if (spec.dialog == null) stringResource(R.string.studio_needs_dialog)
                        else stringResource(
                            R.string.studio_events_summary,
                            dialogChainEvents(spec),
                            spec.dialog!!.buttons.size,
                        ),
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
                        title = Section.TIMING.title(),
                        summary = spec.dialog?.let { dialog ->
                            stringResource(
                                R.string.studio_timing_summary,
                                whenLabel(dialog.whenTrigger),
                                frequencyLabel(dialog),
                                dialog.delaySeconds,
                            )
                        } ?: stringResource(R.string.studio_needs_dialog),
                        icon = Icons.Rounded.Schedule,
                        expanded = expanded[Section.TIMING] == true,
                        onExpandedChange = { expanded[Section.TIMING] = it },
                    ) {
                        if (spec.dialog == null) {
                            DisabledNote(stringResource(R.string.studio_timing_needs_dialog))
                        } else {
                            TimingSection(spec, viewModel)
                        }
                    }
                }
            }

            item(key = "fab") {
                SectionShell(Section.FAB, expanded, errorsOf(Section.FAB)) {
                    StudioSection(
                        title = Section.FAB.title(),
                        summary = if (!spec.fab.enabled) stringResource(R.string.studio_state_off)
                        else stringResource(
                            R.string.studio_fab_summary,
                            placementLabel(spec.fab.placement),
                            spec.fab.iconEmoji,
                            spec.fab.alpha,
                        ),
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
                        title = Section.LOCK.title(),
                        summary = if (!spec.lock.enabled) stringResource(R.string.studio_state_off)
                        else stringResource(
                            R.string.studio_lock_summary,
                            if (spec.lock.mode.name == "SESSION") {
                                stringResource(R.string.studio_once_per_session)
                            } else {
                                stringResource(R.string.studio_every_open)
                            },
                            spec.lock.maxAttempts,
                        ),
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
                        title = Section.PAGE.title(),
                        summary = if (!spec.page.enabled) stringResource(R.string.studio_state_off)
                        else stringResource(
                            R.string.studio_page_summary,
                            spec.page.title.ifBlank { stringResource(R.string.studio_untitled) },
                            spec.page.buttons.size,
                        ),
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
                    title = Section.APPEARANCE.title(),
                    summary = stringResource(R.string.studio_themes_summary),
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
                    title = Section.TEMPLATES.title(),
                    summary = stringResource(R.string.studio_templates_summary, templates.size),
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
                    title = Section.BUILD.title(),
                    summary = buildSummary(spec, settings),
                    icon = Icons.Rounded.Build,
                    expanded = expanded[Section.BUILD] == true,
                    onExpandedChange = { expanded[Section.BUILD] = it },
                    modifier = Modifier.padding(horizontal = Space.screen),
                ) {
                    BuildSection(spec, viewModel, settings, onOpenSettings)
                }
            }

            item(key = "log") {
                StudioSection(
                    title = Section.LOG.title(),
                    summary = stringResource(R.string.studio_log_summary),
                    icon = Icons.Rounded.Info,
                    expanded = expanded[Section.LOG] == true,
                    onExpandedChange = { expanded[Section.LOG] = it },
                    modifier = Modifier.padding(horizontal = Space.screen),
                ) {
                    LogSection(projectId, viewModel, onOpenLog)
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
                    if (blocking.isEmpty()) {
                        stringResource(R.string.studio_ready_to_build)
                    } else {
                        pluralStringResource(R.plurals.studio_blocking_summary, blocking.size, blocking.size)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (blocking.isEmpty()) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
                Text(
                    if (blocking.isEmpty()) stringResource(R.string.studio_build_hint)
                    else blocking.first().title(context),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(Space.sm))
            HaqinPrimaryButton(
                text = stringResource(R.string.studio_build_now),
                onClick = {
                    if (blocking.isNotEmpty()) {
                        focus(blocking.first().field)
                    } else {
                        viewModel.startBuild(
                            projectId,
                            onStarted = { onBuild() },
                            onError = { info ->
                                viewModel.pushMessage("${ErrorText.title(context, info)}: ${ErrorText.message(context, info)}")
                            },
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
            title = { Text(stringResource(R.string.studio_save_as_template)) },
            text = {
                OutlinedTextField(
                    value = templateName,
                    onValueChange = { templateName = it },
                    label = { Text(stringResource(R.string.studio_template_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                HaqinTextButton(onClick = {
                    viewModel.saveAsTemplate(templateName)
                    templateName = ""
                    showTemplateDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                HaqinTextButton(onClick = { showTemplateDialog = false }) { Text(stringResource(R.string.action_cancel)) }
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
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(
            pluralStringResource(R.plurals.studio_blocking_summary, blockers.size, blockers.size),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
        blockers.forEach { issue ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(issue.title(context), style = MaterialTheme.typography.bodySmall)
                    Text(
                        issue.hint(context),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HaqinTextButton(onClick = { onJump(issue) }) { Text(stringResource(R.string.action_go)) }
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
            report?.versionName?.let { stringResource(R.string.studio_version_label, it) },
            report?.minSdk?.let { "minSdk $it" },
            report?.targetSdk?.let { "targetSdk $it" },
            report?.dexFiles?.let { "${it.size} dex" },
            report?.abis?.takeIf { it.isNotEmpty() }?.joinToString(", "),
        ).joinToString(" · ").ifBlank { stringResource(R.string.studio_not_analysed) },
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
        Text(
            stringResource(R.string.studio_pick_screens, target.activities.size),
            style = MaterialTheme.typography.labelMedium,
        )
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
                if (isLauncher) Text(stringResource(R.string.analysis_launcher), style = MaterialTheme.typography.labelSmall)
                HaqinTextButton(onClick = {
                    val list = target.activities.toMutableList()
                    if (selected) list.remove(name) else list.add(name)
                    viewModel.update { it.copy(target = it.target.copy(activities = list)) }
                }) { Text(if (selected) stringResource(R.string.action_remove) else stringResource(R.string.action_add)) }
            }
        }
        if (activities.isEmpty()) {
            DisabledNote(stringResource(R.string.studio_no_screens))
        }
    }

    if (target.mode == TargetMode.APPLICATION) {
        DisabledNote(
            stringResource(R.string.studio_application_note_1) + " " +
                stringResource(R.string.studio_application_note_2),
        )
    }

    Spacer(Modifier.height(Space.xs))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.studio_remove_previous), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.studio_remove_previous_note),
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
        stringResource(R.string.studio_resign_note),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun DialogSection(spec: InjectionSpec, viewModel: StudioViewModel, issues: List<SpecIssue>) {
    val context = LocalContext.current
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
        label = { Text(stringResource(R.string.studio_field_title)) },
        singleLine = true,
        isError = textIssue != null,
        supportingText = {
            Text(textIssue?.let { it.titleAndHint(context) } ?: stringResource(R.string.studio_field_title_hint))
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_title"),
    )
    OutlinedTextField(
        value = dialog.message,
        onValueChange = { value -> write { it.copy(message = value) } },
        label = { Text(stringResource(R.string.studio_field_text)) },
        minLines = 3,
        isError = textIssue != null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dialog_message"),
    )
    OutlinedTextField(
        value = dialog.iconEmoji,
        onValueChange = { value -> write { it.copy(iconEmoji = value.take(2)) } },
        label = { Text(stringResource(R.string.studio_field_icon)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    ImageField(
        label = stringResource(R.string.studio_field_header_image),
        value = dialog.imageBase64,
        error = imageIssue?.let { it.titleAndHint(context) },
    ) { encoded -> write { it.copy(imageBase64 = encoded) } }

    ColorField(stringResource(R.string.studio_field_background), dialog.backgroundColor, SURFACE_COLORS) { hex ->
        write { it.copy(backgroundColor = hex) }
    }
    ColorField(stringResource(R.string.studio_field_accent), dialog.accentColor, ACCENT_COLORS) { hex ->
        write { it.copy(accentColor = hex) }
    }
    ColorField(stringResource(R.string.studio_field_text_color), dialog.textColor, TEXT_COLORS) { hex -> write { it.copy(textColor = hex) } }

    SecondsField(stringResource(R.string.studio_field_corners), dialog.cornerRadiusDp, 0..40, suffix = "dp") { value ->
        write { it.copy(cornerRadiusDp = value) }
    }
    SecondsField(stringResource(R.string.studio_field_font_size), dialog.textSizeSp, 12..28, suffix = "sp") { value ->
        write { it.copy(textSizeSp = value) }
    }
    SecondsField(stringResource(R.string.studio_field_shadow), dialog.elevationDp, 0..24, suffix = "dp") { value ->
        write { it.copy(elevationDp = value) }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.studio_cancelable_on), style = MaterialTheme.typography.bodyMedium)
            Text(
                if (dialog.cancelable) stringResource(R.string.studio_cancelable_hint_on)
                else stringResource(R.string.studio_cancelable_hint_off),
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
            Text(stringResource(R.string.studio_dna_option), style = MaterialTheme.typography.bodyMedium)
            Text(
                if (dialog.cancelable) stringResource(R.string.studio_dna_hint)
                else stringResource(R.string.studio_dna_off),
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
        SectionTitle(stringResource(R.string.studio_extra_dialogs, spec.extraDialogs.size))
        Text(
            stringResource(R.string.studio_chain_note),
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
                    label = { Text(stringResource(R.string.studio_extra_dialog_title, index + 1)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                HaqinIconButton(onClick = {
                    viewModel.update { current ->
                        current.copy(extraDialogs = current.extraDialogs.filterIndexed { i, _ -> i != index })
                    }
                }) { Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.studio_delete_dialog)) }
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
                label = { Text(stringResource(R.string.studio_extra_dialog_text, index + 1)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newDialogTitle,
                onValueChange = { newDialogTitle = it },
                label = { Text(stringResource(R.string.studio_new_dialog_title)) },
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
            }) { Text(stringResource(R.string.studio_add_prefix)) }
        }
    }
}

@Composable
private fun EventsSection(spec: InjectionSpec, viewModel: StudioViewModel) {
    val dialog = spec.dialog
    if (dialog == null) {
        DisabledNote(stringResource(R.string.studio_events_need_dialog))
        return
    }
    if (dialog.buttons.isEmpty()) {
        DisabledNote(stringResource(R.string.studio_events_no_buttons))
        return
    }
    val dialogs = spec.dialogChain().size
    dialog.buttons.forEachIndexed { index, button ->
        Text("${index + 1}. ${button.label.ifBlank { stringResource(R.string.studio_button_no_text) }}", style = MaterialTheme.typography.titleSmall)
        EventChainEditor(
            title = stringResource(R.string.studio_tap_events),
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
            addLabel = stringResource(R.string.studio_add_tap_event),
        )
        EventChainEditor(
            title = stringResource(R.string.studio_long_events),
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
            addLabel = stringResource(R.string.studio_add_long_event),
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

    Text(stringResource(R.string.studio_field_when), style = MaterialTheme.typography.labelLarge)
    ChoiceGroup(
        options = TriggerWhen.entries.map { it to whenLabel(it) },
        selected = dialog.whenTrigger,
    ) { value -> write { it.copy(whenTrigger = value) } }

    Spacer(Modifier.height(Space.xs))
    Text(stringResource(R.string.studio_field_frequency), style = MaterialTheme.typography.labelLarge)
    ChoiceGroup(
        options = TriggerFrequency.entries.map { it to frequencyLabel(it) },
        selected = dialog.frequency,
    ) { value -> write { it.copy(frequency = value) } }

    if (dialog.frequency == TriggerFrequency.EVERY_N) {
        SecondsField(stringResource(R.string.studio_field_every_n), dialog.everyN, 2..20, suffix = stringResource(R.string.studio_unit_times)) { value ->
            write { it.copy(everyN = value) }
        }
    } else {
        DisabledNote(
            when (dialog.frequency) {
                TriggerFrequency.FIRST -> stringResource(R.string.studio_freq_first_note)
                TriggerFrequency.PER_VERSION -> stringResource(R.string.studio_freq_version_note)
                TriggerFrequency.PER_DAY -> stringResource(R.string.studio_freq_day_note)
                TriggerFrequency.PER_SESSION -> stringResource(R.string.studio_freq_session_note)
                else -> stringResource(R.string.studio_freq_every_note)
            },
        )
    }
    SecondsField(stringResource(R.string.studio_field_delay), dialog.delaySeconds, 0..30, suffix = stringResource(R.string.studio_unit_seconds)) { value ->
        write { it.copy(delaySeconds = value) }
    }
}

@Composable
private fun FabSection(spec: InjectionSpec, viewModel: StudioViewModel, issues: List<SpecIssue>) {
    val context = LocalContext.current
    val fab = spec.fab
    var advanced by remember { mutableStateOf(false) }
    val valueIssue = issues.firstOrNull { it.field == SpecField.FAB_VALUE }
    val placementIssue = issues.firstOrNull { it.field == SpecField.FAB_PLACEMENT }

    fun write(transform: (FabSpec) -> FabSpec) {
        viewModel.update { current -> current.copy(fab = transform(current.fab)) }
    }

    if (!fab.enabled) {
        DisabledNote(stringResource(R.string.studio_fab_off_note))
        return
    }
    Text(stringResource(R.string.studio_field_placement), style = MaterialTheme.typography.labelLarge)
    ChoiceGroup(
        options = FabPlacement.entries.map { it to placementLabel(it) },
        selected = fab.placement,
    ) { value -> write { it.copy(placement = value) } }
    placementIssue?.let {
        Text(
            it.titleAndHint(context),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (fab.placement == FabPlacement.MENU) {
        DisabledNote(
            stringResource(R.string.studio_menu_note_1) + " " +
                stringResource(R.string.studio_menu_note_2),
        )
    }

    Text(stringResource(R.string.studio_field_shape), style = MaterialTheme.typography.labelLarge)
    ChoiceGroup(
        options = FabShape.entries.map { it to shapeLabel(it) },
        selected = fab.shape,
    ) { value -> write { it.copy(shape = value) } }

    ColorField(stringResource(R.string.studio_field_color), fab.color, ACCENT_COLORS) { hex -> write { it.copy(color = hex) } }
    OutlinedTextField(
        value = fab.iconEmoji,
        onValueChange = { text -> write { it.copy(iconEmoji = text.take(2)) } },
        label = { Text(stringResource(R.string.studio_field_fab_icon)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (fab.placement != FabPlacement.OVERLAY) {
        OutlinedTextField(
            value = fab.label,
            onValueChange = { text -> write { it.copy(label = text.take(40)) } },
            label = { Text(if (fab.placement == FabPlacement.MENU) stringResource(R.string.studio_field_menu_text) else stringResource(R.string.studio_field_button_text)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        DisabledNote(stringResource(R.string.studio_fab_text_unused))
    }

    SecondsField(stringResource(R.string.studio_field_opacity), fab.alpha, 30..100, suffix = "%") { value -> write { it.copy(alpha = value) } }
    if (fab.placement == FabPlacement.OVERLAY) {
        SecondsField(stringResource(R.string.studio_field_x), (fab.positionX * 100).toInt(), 2..92, suffix = "%") { value ->
            write { it.copy(positionX = value / 100f) }
        }
        SecondsField(stringResource(R.string.studio_field_y), (fab.positionY * 100).toInt(), 2..92, suffix = "%") { value ->
            write { it.copy(positionY = value / 100f) }
        }
    } else {
        DisabledNote(stringResource(R.string.studio_fab_position_note))
    }

    Spacer(Modifier.height(Space.xs))
    Text(stringResource(R.string.studio_field_on_press), style = MaterialTheme.typography.labelLarge)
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
            supportingText = { valueIssue?.let { Text(it.titleAndHint(context)) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    AdvancedBlock(expanded = advanced, onToggle = { advanced = !advanced }) {
        Text(
            stringResource(R.string.studio_fab_note_1) + " " +
                stringResource(R.string.studio_fab_note_2),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppearanceSection(spec: InjectionSpec, viewModel: StudioViewModel) {
    val context = LocalContext.current
    val themes = listOf(
        stringResource(R.string.theme_cream) to Triple("#FFFDF8", "#2B2118", "#D9733B"),
        stringResource(R.string.theme_night) to Triple("#1F1A15", "#F3E9DA", "#D9733B"),
        stringResource(R.string.theme_olive) to Triple("#F3F7EC", "#2B2118", "#6B7F4E"),
        stringResource(R.string.theme_blue) to Triple("#F2F6FB", "#1F2A37", "#3B6EA5"),
        stringResource(R.string.theme_earth) to Triple("#FBF1ED", "#2B2118", "#B3402F"),
    )
    Text(
        stringResource(R.string.studio_theme_note),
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
                viewModel.pushMessage(context.getString(R.string.studio_theme_applied_toast, name))
            }) { Text(if (selected) stringResource(R.string.studio_theme_applied) else stringResource(R.string.action_apply)) }
        }
    }
    DisabledNote(
        stringResource(R.string.studio_theme_scope_1) + " " +
            stringResource(R.string.studio_theme_scope_2),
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
    val context = LocalContext.current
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
        Text(stringResource(R.string.studio_no_templates), style = MaterialTheme.typography.bodySmall)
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
            HaqinTextButton(onClick = { onApply(template) }) { Text(stringResource(R.string.action_apply)) }
            if (!template.builtIn) {
                HaqinIconButton(onClick = { onDelete(template.id) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.studio_delete_template))
                }
            }
        }
    }
    Spacer(Modifier.height(Space.xs))
    FlowChipRow {
        StyleChip(stringResource(R.string.studio_save_current_template), selected = false, onClick = onSave)
        StyleChip(stringResource(R.string.studio_export_json), selected = false) { exportLauncher.launch("haqin-templates.json") }
        StyleChip(stringResource(R.string.studio_import_json), selected = false) { importLauncher.launch("application/json") }
        StyleChip(stringResource(R.string.studio_restore_builtin), selected = false) { onRestoreBuiltIns() }
    }
    DisabledNote(stringResource(R.string.studio_builtin_note))
}

@Composable
private fun BuildSection(
    spec: InjectionSpec,
    viewModel: StudioViewModel,
    settings: AppSettings,
    onOpenSettings: () -> Unit,
) {
    OutlinedTextField(
        value = spec.name,
        onValueChange = { name ->
            viewModel.update { it.copy(name = name.take(48)) }
            viewModel.saveSpec()
        },
        label = { Text(stringResource(R.string.studio_field_output_name)) },
        singleLine = true,
        supportingText = { Text(stringResource(R.string.studio_output_name_note)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        if (settings.defaultKeyPath == null) stringResource(R.string.studio_key_default)
        else stringResource(
            R.string.studio_key_summary,
            settings.defaultKeyAlias ?: stringResource(R.string.studio_key_default_alias),
            settings.defaultKeyPath.substringAfterLast('/'),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        stringResource(R.string.studio_schemes_summary, signSchemeSummary(settings)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    HaqinTextButton(onClick = onOpenSettings) { Text(stringResource(R.string.studio_edit_schemes)) }
    DisabledNote(
        stringResource(R.string.studio_sign_note_1) + " " +
            stringResource(R.string.studio_sign_note_2),
    )
}

@Composable
private fun signSchemeSummary(settings: AppSettings): String =
    listOfNotNull(
        "v1".takeIf { settings.signV1 },
        "v2".takeIf { settings.signV2 },
        "v3".takeIf { settings.signV3 },
    ).joinToString(" + ").ifEmpty { stringResource(R.string.studio_v2_minimum) }

@Composable
private fun LogSection(projectId: String, viewModel: StudioViewModel, onOpenLog: () -> Unit) {
    FlowChipRow {
        StyleChip(stringResource(R.string.studio_open_full_log), selected = false, onClick = onOpenLog)
        StyleChip(stringResource(R.string.result_restore), selected = false) { viewModel.restoreOriginal(projectId) }
        StyleChip(stringResource(R.string.studio_clean_temp), selected = false) { viewModel.clearTemp(projectId) }
    }
    DisabledNote(
        stringResource(R.string.studio_restore_note_1) + " " +
            stringResource(R.string.studio_restore_note_2),
    )
}

// ------------------------------------------------------------------ helpers

@Composable
private fun targetSummary(spec: InjectionSpec, packageName: String?, versionName: String?): String =
    buildString {
        append(modeLabel(spec.target.mode))
        if (spec.target.mode == TargetMode.SPECIFIC) {
            append(" · " + stringResource(R.string.studio_screen_count, spec.target.activities.size))
        }
        if (packageName != null) append(" · $packageName")
        if (versionName != null) append(" · $versionName")
    }

@Composable
private fun dialogSummary(dialog: DialogSpec): String =
    stringResource(
        R.string.studio_dialog_summary,
        dialog.title.ifBlank {
            dialog.message.take(24).ifBlank { stringResource(R.string.studio_no_text) }
        },
        dialog.buttons.size,
        dialog.cornerRadiusDp,
    )

private fun dialogChainEvents(spec: InjectionSpec): Int =
    spec.dialog?.buttons?.sumOf { it.chain().size + it.longEvents.size } ?: 0

@Composable
private fun buildSummary(spec: InjectionSpec, settings: AppSettings): String =
    "${spec.name} · v1 ${settings.signV1.tick()} · v2 ${settings.signV2.tick()} · v3 ${settings.signV3.tick()}"

private fun Boolean.tick(): String = if (this) "✓" else "✗"

@Composable
private fun modeLabel(mode: TargetMode): String = when (mode) {
    TargetMode.LAUNCHER -> stringResource(R.string.target_mode_launcher)
    TargetMode.APPLICATION -> stringResource(R.string.target_mode_application)
    TargetMode.SPECIFIC -> stringResource(R.string.target_mode_specific)
    TargetMode.ALL -> stringResource(R.string.target_mode_all)
}

@Composable
private fun whenLabel(whenTrigger: TriggerWhen): String = when (whenTrigger) {
    TriggerWhen.OPEN -> stringResource(R.string.when_open)
    TriggerWhen.APP_OPEN -> stringResource(R.string.when_app_open)
    TriggerWhen.RESUME -> stringResource(R.string.when_resume)
    TriggerWhen.BACKGROUND -> stringResource(R.string.when_background)
    TriggerWhen.EXIT -> stringResource(R.string.when_exit)
}

@Composable
private fun frequencyLabel(frequency: TriggerFrequency): String = when (frequency) {
    TriggerFrequency.EVERY -> stringResource(R.string.freq_every)
    TriggerFrequency.FIRST -> stringResource(R.string.freq_first)
    TriggerFrequency.EVERY_N -> stringResource(R.string.freq_every_n)
    TriggerFrequency.PER_VERSION -> stringResource(R.string.freq_per_version)
    TriggerFrequency.PER_DAY -> stringResource(R.string.freq_per_day)
    TriggerFrequency.PER_SESSION -> stringResource(R.string.freq_per_session)
}

@Composable
private fun frequencyLabel(dialog: DialogSpec): String =
    if (dialog.frequency == TriggerFrequency.EVERY_N) {
        stringResource(R.string.studio_freq_every_n_value, dialog.everyN)
    }
    else frequencyLabel(dialog.frequency)

@Composable
private fun placementLabel(placement: FabPlacement): String = when (placement) {
    FabPlacement.OVERLAY -> stringResource(R.string.placement_overlay)
    FabPlacement.INLINE -> stringResource(R.string.placement_inline)
    FabPlacement.MENU -> stringResource(R.string.placement_menu)
}

@Composable
private fun shapeLabel(shape: FabShape): String = when (shape) {
    FabShape.CIRCLE -> stringResource(R.string.shape_circle)
    FabShape.ROUNDED -> stringResource(R.string.shape_rounded)
    FabShape.SQUARE -> stringResource(R.string.shape_square)
}

@Composable
private fun actionLabel(action: ButtonAction): String = when (action) {
    ButtonAction.DISMISS -> stringResource(R.string.action_dismiss)
    ButtonAction.URL -> stringResource(R.string.action_open_url)
    ButtonAction.TELEGRAM -> stringResource(R.string.action_telegram)
    ButtonAction.WHATSAPP -> stringResource(R.string.action_whatsapp)
    ButtonAction.SHARE -> stringResource(R.string.button_text_share)
    ButtonAction.RATE -> stringResource(R.string.action_rate)
    ButtonAction.ACTIVITY -> stringResource(R.string.action_open_activity)
    ButtonAction.EXIT -> stringResource(R.string.action_exit_app)
}

private fun needsValue(action: ButtonAction): Boolean = when (action) {
    ButtonAction.URL, ButtonAction.TELEGRAM, ButtonAction.WHATSAPP,
    ButtonAction.SHARE, ButtonAction.ACTIVITY,
    -> true
    else -> false
}

@Composable
private fun valueHint(action: ButtonAction): String = when (action) {
    ButtonAction.URL -> "https://…"
    ButtonAction.TELEGRAM -> "https://t.me/username"
    ButtonAction.WHATSAPP -> "9665xxxxxxxx"
    ButtonAction.SHARE -> stringResource(R.string.action_share_text)
    ButtonAction.ACTIVITY -> "com.example.TargetActivity"
    else -> stringResource(R.string.action_value)
}
