package com.haqinpro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haqinpro.app.data.TemplateRepository
import com.haqinpro.app.ui.StudioViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.ColorChoiceRow
import com.haqinpro.app.ui.components.DialogPreview
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.studio.DialogButtonsTab
import com.haqinpro.app.ui.studio.LockTab
import com.haqinpro.app.ui.studio.PageTab
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.components.StatPill
import com.haqinpro.app.ui.components.parseHexColor
import com.haqinpro.app.ui.shortName
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ButtonAction
import com.haqinpro.core.model.ButtonStyle
import com.haqinpro.core.model.DialogButtonSpec
import com.haqinpro.core.model.DialogSpec
import com.haqinpro.core.model.FabPlacement
import com.haqinpro.core.model.FabShape
import com.haqinpro.core.model.FabSpec
import com.haqinpro.core.model.TargetMode
import com.haqinpro.core.model.TargetSpec
import com.haqinpro.core.model.TriggerFrequency
import com.haqinpro.core.model.TriggerWhen
import com.haqinpro.app.ui.components.HaqinIconButton
import com.haqinpro.app.ui.components.HaqinTextButton
import com.haqinpro.app.ui.components.HaqinChip
import com.haqinpro.app.ui.components.HaqinTabStrip
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.haqinpro.app.ui.components.decodeBase64Image
import com.haqinpro.app.ui.components.encodeImageForPayload

private val SURFACE_COLORS = listOf("#FFFDF8", "#FFFFFF", "#FDF1E7", "#F3F7EC", "#1F1A15")
private val ACCENT_COLORS = listOf("#D9733B", "#6B7F4E", "#B3402F", "#3B6EA5", "#8C5BA8")
private val TEXT_COLORS = listOf("#2B2118", "#4A3B2C", "#FFFFFF")

@Composable
fun StudioScreen(
    projectId: String,
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onBuild: () -> Unit,
) {
    val spec by viewModel.spec.collectAsStateSafe()
    val report by viewModel.report.collectAsStateSafe()
    val templates by viewModel.templatesList.collectAsStateSafe()
    val message by viewModel.message.collectAsStateSafe()
    var tab by remember { mutableIntStateOf(0) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(projectId) { viewModel.load(projectId) }
    LaunchedEffect(message) {
        if (message != null) {
            kotlinx.coroutines.delay(2_000)
            viewModel.consumeMessage()
        }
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
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 150.dp),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            item {
                Box(
                    Modifier
                        .padding(horizontal = Space.screen)
                        .fillMaxWidth()
                        .height(360.dp),
                ) {
                    DialogPreview(spec, Modifier.fillMaxSize())
                }
            }
            item {
                Row(
                    Modifier
                        .padding(horizontal = Space.screen)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    StatPill(
                        if (spec.dialog != null) "الدايلوك: ${spec.dialog!!.buttons.size} أزرار" else "الدايلوك: معطّل",
                        "",
                    )
                    StatPill(if (spec.fab.enabled) "الزر العائم: مفعّل" else "الزر العائم: معطّل", "")
                    StatPill(spec.target.mode.labelAr(), "")
                }
            }
            item {
                HaqinTabStrip(
                    labels = listOf("الدايلوك", "الأزرار", "الزر", "القفل", "الصفحة", "الهدف", "القوالب"),
                    selectedIndex = tab,
                    onSelect = { tab = it },
                )
            }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    when (tab) {
                        0 -> DialogTab(spec, viewModel)
                        1 -> DialogButtonsTab(spec, viewModel::update)
                        2 -> FabTab(spec, viewModel)
                        3 -> LockTab(spec, viewModel::update)
                        4 -> PageTab(spec, viewModel::update)
                        5 -> TargetTab(spec, report?.activities?.map { it.name to it.isLauncher } ?: emptyList(), viewModel)
                        else -> TemplatesTab(
                            templates = templates,
                            onApply = viewModel::applyTemplate,
                            onSave = { showTemplateDialog = true },
                        )
                    }
                }
            }
            if (message != null) {
                item {
                    Box(Modifier.padding(horizontal = Space.screen)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(Space.sm),
                        ) {
                            Text(message!!, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (errorText != null) {
                item {
                    Box(Modifier.padding(horizontal = Space.screen)) {
                        ErrorPanel(
                            title = "لا يمكن البدء",
                            message = errorText!!,
                            solution = "عدّل الإعدادات ثم أعد المحاولة.",
                        )
                    }
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(Space.screen),
        ) {
            HaqinPrimaryButton(
                text = "ابنِ الآن",
                onClick = {
                    viewModel.startBuild(
                        projectId,
                        onStarted = {
                            errorText = null
                            onBuild()
                        },
                        onError = { errorText = it.messageAr },
                    )
                },
                modifier = Modifier.fillMaxWidth(),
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

private fun TargetMode.labelAr(): String = when (this) {
    TargetMode.LAUNCHER -> "الشاشة الرئيسية"
    TargetMode.APPLICATION -> "التطبيق كامل"
    TargetMode.SPECIFIC -> "شاشة محددة"
    TargetMode.ALL -> "كل الشاشات"
}

@Composable
private fun DialogTab(spec: com.haqinpro.core.model.InjectionSpec, viewModel: StudioViewModel) {
    val dialog = spec.dialog ?: DialogSpec()
    var enabled by remember(spec.dialog != null) { mutableStateOf(spec.dialog != null) }

    SwitchRow("إظهار الدايلوك", enabled) { value ->
        enabled = value
        viewModel.update {
            it.copy(dialog = if (value) (it.dialog ?: DialogSpec()) else null)
        }
    }
    if (!enabled) {
        Spacer(Modifier.height(Space.sm))
        Text(
            "الدايلوك معطّل. يمكنك الاعتماد على الزر العائم فقط.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Spacer(Modifier.height(Space.sm))
    OutlinedTextField(
        value = dialog.title,
        onValueChange = { value -> viewModel.update { it.copy(dialog = dialog.copy(title = value)) } },
        label = { Text("العنوان") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    Spacer(Modifier.height(Space.xs))
    OutlinedTextField(
        value = dialog.message,
        onValueChange = { value -> viewModel.update { it.copy(dialog = dialog.copy(message = value)) } },
        label = { Text("النص") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3,
    )
    Spacer(Modifier.height(Space.xs))
    OutlinedTextField(
        value = dialog.iconEmoji,
        onValueChange = { value ->
            viewModel.update { it.copy(dialog = dialog.copy(iconEmoji = value.take(2))) }
        },
        label = { Text("أيقونة (إيموجي)") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    Spacer(Modifier.height(Space.sm))
    val context = LocalContext.current
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            val encoded = encodeImageForPayload(context, uri)
            if (encoded != null) {
                viewModel.update { it.copy(dialog = dialog.copy(imageBase64 = encoded)) }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("صورة علوية", style = MaterialTheme.typography.bodyMedium)
            Text(
                if (dialog.imageBase64.isBlank()) "اختياري — تُضغط الصورة قبل دمجها" else "صورة مضافة (${dialog.imageBase64.length / 1024} كيلوبايت)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HaqinSecondaryButton("اختيار صورة", { pickImage.launch("image/*") })
        if (dialog.imageBase64.isNotBlank()) {
            Spacer(Modifier.width(Space.xs))
            HaqinSecondaryButton("إزالة", {
                viewModel.update { it.copy(dialog = dialog.copy(imageBase64 = "")) }
            })
        }
    }
    decodeBase64Image(dialog.imageBase64)?.let { image ->
        Spacer(Modifier.height(Space.xs))
        Image(
            bitmap = image,
            contentDescription = "معاينة الصورة",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(14.dp)),
        )
    }

    Spacer(Modifier.height(Space.md))
    ColorChoiceRow(
        "لون الخلفية",
        dialog.backgroundColor,
        SURFACE_COLORS,
    ) { hex -> viewModel.update { it.copy(dialog = dialog.copy(backgroundColor = hex)) } }
    Spacer(Modifier.height(Space.sm))
    ColorChoiceRow(
        "اللون الأساسي",
        dialog.accentColor,
        ACCENT_COLORS,
    ) { hex -> viewModel.update { it.copy(dialog = dialog.copy(accentColor = hex)) } }
    Spacer(Modifier.height(Space.sm))
    ColorChoiceRow(
        "لون النص",
        dialog.textColor,
        TEXT_COLORS,
    ) { hex -> viewModel.update { it.copy(dialog = dialog.copy(textColor = hex)) } }

    Spacer(Modifier.height(Space.md))
    SliderRow("حواف البطاقة", dialog.cornerRadiusDp, 0f..40f) { value ->
        viewModel.update { it.copy(dialog = dialog.copy(cornerRadiusDp = value)) }
    }
    SliderRow("حجم الخط", dialog.textSizeSp, 12f..24f) { value ->
        viewModel.update { it.copy(dialog = dialog.copy(textSizeSp = value)) }
    }
    SliderRow("الظل", dialog.elevationDp, 0f..24f) { value ->
        viewModel.update { it.copy(dialog = dialog.copy(elevationDp = value)) }
    }

    Spacer(Modifier.height(Space.md))
    SwitchRow("قابل للإغلاق بالخلف", dialog.cancelable) { value ->
        viewModel.update { it.copy(dialog = dialog.copy(cancelable = value)) }
    }
    SwitchRow("خيار «لا تعرض مجدداً»", dialog.showDontShowAgain) { value ->
        viewModel.update { it.copy(dialog = dialog.copy(showDontShowAgain = value)) }
    }

    Spacer(Modifier.height(Space.md))
    SectionTitle("أزرار الدايلوك (${dialog.buttons.size}/3)")
    Spacer(Modifier.height(Space.xxs))
    Text(
        "تُدار الأزرار وسلاسل أحداثها من تبويب «الأزرار»: إغلاق، رابط، اتصال، نسخ، فتح تطبيق، " +
            "تأجيل، شاشة داخلية، Broadcast، مشاركة، تقييم، خروج، وشرطي.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (dialog.buttons.isNotEmpty()) {
        Spacer(Modifier.height(Space.xs))
        dialog.buttons.take(3).forEachIndexed { index, button ->
            Text(
                "${index + 1}. ${button.label.ifBlank { "زر" }} · ${button.chain().size} حدث",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    Spacer(Modifier.height(Space.md))
    SectionTitle("التوقيت والتكرار")
    Spacer(Modifier.height(Space.xs))
    ChipGroup(
        options = TriggerWhen.entries.map { it to when (it) {
            TriggerWhen.OPEN -> "عند فتح الشاشة"
            TriggerWhen.APP_OPEN -> "عند فتح التطبيق"
            TriggerWhen.EXIT -> "عند الخروج"
        } },
        selected = dialog.whenTrigger,
    ) { value -> viewModel.update { it.copy(dialog = dialog.copy(whenTrigger = value)) } }
    Spacer(Modifier.height(Space.xs))
    ChipGroup(
        options = TriggerFrequency.entries.map { it to when (it) {
            TriggerFrequency.EVERY -> "كل مرة"
            TriggerFrequency.FIRST -> "أول مرة"
            TriggerFrequency.EVERY_N -> "كل N مرات"
            TriggerFrequency.PER_VERSION -> "مرة لكل إصدار"
        } },
        selected = dialog.frequency,
    ) { value -> viewModel.update { it.copy(dialog = dialog.copy(frequency = value)) } }
    if (dialog.frequency == TriggerFrequency.EVERY_N) {
        SliderRow("كل كم مرة", dialog.everyN, 2f..10f) { value ->
            viewModel.update { it.copy(dialog = dialog.copy(everyN = value)) }
        }
    }
    SliderRow("تأخير العرض (ثانية)", dialog.delaySeconds, 0f..10f) { value ->
        viewModel.update { it.copy(dialog = dialog.copy(delaySeconds = value)) }
    }
}

@Composable
private fun ButtonEditor(
    button: DialogButtonSpec,
    onChange: (DialogButtonSpec) -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    HaqinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = button.label,
                onValueChange = { onChange(button.copy(label = it)) },
                label = { Text("نص الزر") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            HaqinIconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "حذف")
            }
        }
        Spacer(Modifier.height(Space.xs))
        Box {
            HaqinChip(
                text = actionLabel(button.action),
                selected = false,
                onClick = { menuOpen = true },
                leadingIcon = Icons.Rounded.Bolt,
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                ButtonAction.entries.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(actionLabel(action)) },
                        onClick = {
                            menuOpen = false
                            onChange(button.copy(action = action))
                        },
                    )
                }
            }
        }
        if (needsValue(button.action)) {
            Spacer(Modifier.height(Space.xs))
            OutlinedTextField(
                value = button.value,
                onValueChange = { onChange(button.copy(value = it)) },
                label = { Text(valueHint(button.action)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(Space.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("زر أساسي", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(Space.xs))
            Switch(
                checked = button.style == ButtonStyle.PRIMARY,
                onCheckedChange = {
                    onChange(button.copy(style = if (it) ButtonStyle.PRIMARY else ButtonStyle.SECONDARY))
                },
            )
        }
    }
}

@Composable
private fun FabTab(spec: com.haqinpro.core.model.InjectionSpec, viewModel: StudioViewModel) {
    val fab = spec.fab
    SwitchRow("تفعيل الزر العائم", fab.enabled) { value ->
        viewModel.update { it.copy(fab = fab.copy(enabled = value)) }
    }
    if (!fab.enabled) {
        Spacer(Modifier.height(Space.sm))
        Text(
            "الزر العائم يُضاف فوق واجهة التطبيق ويمكن سحبه.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Spacer(Modifier.height(Space.sm))
    SectionTitle("الموضع")
    Spacer(Modifier.height(Space.xs))
    ChipGroup(
        options = FabPlacement.entries.map { it to when (it) {
            FabPlacement.OVERLAY -> "عائم قابل للسحب"
            FabPlacement.INLINE -> "داخل الواجهة"
            FabPlacement.MENU -> "عنصر قائمة"
        } },
        selected = fab.placement,
    ) { value -> viewModel.update { it.copy(fab = fab.copy(placement = value)) } }
    Spacer(Modifier.height(Space.sm))
    SectionTitle("الشكل")
    Spacer(Modifier.height(Space.xs))
    ChipGroup(
        options = FabShape.entries.map { it to when (it) {
            FabShape.CIRCLE -> "دائري"
            FabShape.ROUNDED -> "مدوّر"
            FabShape.SQUARE -> "مربع"
        } },
        selected = fab.shape,
    ) { value -> viewModel.update { it.copy(fab = fab.copy(shape = value)) } }
    Spacer(Modifier.height(Space.sm))
    ColorChoiceRow("اللون", fab.color, ACCENT_COLORS) { hex ->
        viewModel.update { it.copy(fab = fab.copy(color = hex)) }
    }
    Spacer(Modifier.height(Space.sm))
    OutlinedTextField(
        value = fab.iconEmoji,
        onValueChange = { text ->
            viewModel.update { it.copy(fab = fab.copy(iconEmoji = text.take(2))) }
        },
        label = { Text("الأيقونة (إيموجي)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (fab.placement == FabPlacement.INLINE || fab.placement == FabPlacement.MENU) {
        Spacer(Modifier.height(Space.sm))
        OutlinedTextField(
            value = fab.label,
            onValueChange = { text ->
                viewModel.update { it.copy(fab = fab.copy(label = text.take(40))) }
            },
            label = { Text(if (fab.placement == FabPlacement.MENU) "نص العنصر في القائمة" else "نص الزر") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (fab.placement == FabPlacement.MENU) {
        Spacer(Modifier.height(Space.xs))
        Text(
            "يظهر العنصر في قائمة النقاط الثلاث أعلى الشاشة، ويحتاج أن يستخدم التطبيق شريط أدوات.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    SliderRow("الشفافية", fab.alpha, 30f..100f) { value ->
        viewModel.update { it.copy(fab = fab.copy(alpha = value)) }
    }
    if (fab.placement == FabPlacement.OVERLAY) {
        SliderRow("الموضع الأفقي", (fab.positionX * 100f).toInt(), 2f..92f) { value ->
            viewModel.update { it.copy(fab = fab.copy(positionX = value / 100f)) }
        }
        SliderRow("الموضع الرأسي", (fab.positionY * 100f).toInt(), 2f..92f) { value ->
            viewModel.update { it.copy(fab = fab.copy(positionY = value / 100f)) }
        }
    }
    Spacer(Modifier.height(Space.sm))
    SectionTitle("عند الضغط")
    Spacer(Modifier.height(Space.xs))
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        HaqinChip(
            text = actionLabel(fab.action),
            selected = false,
            onClick = { menuOpen = true },
            leadingIcon = Icons.Rounded.Bolt,
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            ButtonAction.entries.forEach { action ->
                DropdownMenuItem(
                    text = { Text(actionLabel(action)) },
                    onClick = {
                        menuOpen = false
                        viewModel.update { it.copy(fab = fab.copy(action = action)) }
                    },
                )
            }
        }
    }
    if (needsValue(fab.action)) {
        Spacer(Modifier.height(Space.xs))
        OutlinedTextField(
            value = fab.value,
            onValueChange = { text ->
                viewModel.update { it.copy(fab = fab.copy(value = text)) }
            },
            label = { Text(valueHint(fab.action)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TargetTab(
    spec: com.haqinpro.core.model.InjectionSpec,
    activities: List<Pair<String, Boolean>>,
    viewModel: StudioViewModel,
) {
    val target = spec.target
    SectionTitle("أين يعمل الحقن؟")
    Spacer(Modifier.height(Space.xs))
    ChipGroup(
        options = TargetMode.entries.map { it to when (it) {
            TargetMode.LAUNCHER -> "الشاشة الرئيسية"
            TargetMode.APPLICATION -> "التطبيق كامل"
            TargetMode.SPECIFIC -> "شاشات محددة"
            TargetMode.ALL -> "كل الشاشات"
        } },
        selected = target.mode,
    ) { value ->
        viewModel.update { it.copy(target = target.copy(mode = value)) }
    }
    if (target.mode == TargetMode.SPECIFIC) {
        Spacer(Modifier.height(Space.sm))
        Text(
            "اختر شاشة واحدة أو أكثر:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.xs))
        activities.take(40).forEach { (name, isLauncher) ->
            val selected = target.activities.contains(name)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface
                    )
                    .clickable {
                        val list = target.activities.toMutableList()
                        if (selected) list.remove(name) else list.add(name)
                        viewModel.update { it.copy(target = target.copy(activities = list)) }
                    }
                    .padding(horizontal = Space.sm, vertical = Space.xs),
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
                if (isLauncher) {
                    Text("رئيسية", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
    if (target.mode == TargetMode.APPLICATION) {
        Spacer(Modifier.height(Space.sm))
        Text(
            "يُحقن في Application class — يظهر الدايلوك عند فتح التطبيق من أي مكان.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Spacer(Modifier.height(Space.md))
    SectionTitle("الحقن الموجود مسبقاً")
    Spacer(Modifier.height(Space.xxs))
    Text(
        "يُفحص التطبيق قبل الحقن عن حمولة سابقة (بصمة x.h…​.inj في manifest وdex). " +
            "إن وُجدت، اختر الإزالة لتنظيف الكود والموارد المرتبطة، أو أضف فوقها.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SwitchRow("إزالة الحقن السابق قبل الحقن الجديد", target.removePrevious) { value ->
        viewModel.update { it.copy(target = it.target.copy(removePrevious = value)) }
    }
    Spacer(Modifier.height(Space.xs))
    Text(
        "تنبيه: إعادة التوقيع تغيّر بصمة الحزمة، لذا ستحتاج إلى إلغاء تثبيت النسخة الأصلية قبل تثبيت المعدّلة.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
    )
}

@Composable
private fun TemplatesTab(
    templates: List<TemplateRepository.Template>,
    onApply: (TemplateRepository.Template) -> Unit,
    onSave: () -> Unit,
) {
    SectionTitle("القوالب الجاهزة")
    Spacer(Modifier.height(Space.xs))
    if (templates.isEmpty()) {
        Text(
            "لا توجد قوالب بعد.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    templates.forEach { template ->
        HaqinCard(onClick = { onApply(template) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(template.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        template.spec.summaryAr(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    if (template.builtIn) "جاهز" else "مخصص",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.height(Space.xs))
    }
    Spacer(Modifier.height(Space.sm))
    HaqinSecondaryButton("حفظ الإعدادات الحالية كقالب", onSave, Modifier.fillMaxWidth())
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(label: String, value: Int, range: ClosedFloatingPointRange<Float>, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            Text(value.toString(), style = MaterialTheme.typography.labelMedium)
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onChange(it.toInt()) },
            valueRange = range,
        )
    }
}

@Composable
private fun <T> ChipGroup(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        options.forEach { (value, label) ->
            HaqinChip(text = label, selected = value == selected, onClick = { onSelect(value) })
        }
    }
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
    ButtonAction.SHARE, ButtonAction.ACTIVITY -> true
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
