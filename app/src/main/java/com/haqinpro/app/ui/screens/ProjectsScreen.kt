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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.ui.ProjectsViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.EmptyState
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.ui.theme.haqinPalette
import com.haqinpro.core.model.Stage
import com.haqinpro.core.util.Formatters
import com.haqinpro.app.ui.components.HaqinIconButton
import com.haqinpro.app.ui.components.HaqinTextButton
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close

@Composable
fun ProjectsScreen(
    viewModel: ProjectsViewModel,
    onOpen: (ProjectEntity) -> Unit,
    onNewProject: () -> Unit,
    onBatch: (List<String>) -> Unit = {},
) {
    val projects by viewModel.list.collectAsStateSafe()
    val selected by viewModel.selected.collectAsStateSafe()
    val storage by viewModel.storageBytes.collectAsStateSafe()
    val orphans by viewModel.orphans.collectAsStateSafe()
    val message by viewModel.message.collectAsStateSafe()

    LaunchedEffect(message) {
        if (message != null) {
            kotlinx.coroutines.delay(2_600)
            viewModel.consumeMessage()
        }
    }
    var pendingDelete by remember { mutableStateOf<ProjectEntity?>(null) }

    // Sizes are read from disk, so refresh whenever the project list changes or after a delete.
    LaunchedEffect(projects.size) { viewModel.refreshStorage() }

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = if (selected.isEmpty()) "المشاريع" else "${selected.size} محدد",
            subtitle = if (selected.isEmpty()) {
                "${projects.size} مشروع · اضغط مطولاً لتحديد عدة مشاريع"
            } else {
                "الإعدادات تُنسخ من أول مشروع محدد"
            },
            collapsed = true,
            actions = {
                if (selected.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HaqinIconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "إلغاء التحديد",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HaqinPrimaryButton(
                            text = "تعديل دفعة",
                            onClick = {
                                val ids = projects.map { it.id }.filter { it in selected }
                                viewModel.clearSelection()
                                onBatch(ids)
                            },
                            enabled = selected.size >= 2,
                        )
                    }
                }
            },
        )
        if (projects.isEmpty()) {
            EmptyState(
                Icons.Rounded.FolderOpen,
                "لا مشاريع بعد",
                "ابدأ باختيار تطبيق مثبت أو ملف APK لتعديله.",
                action = { HaqinPrimaryButton("ابدأ التعديل", onNewProject) },
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(Space.screen, bottom = 120.dp),
            ) {
                item(key = "storage") {
                    HaqinCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("المساحة المستخدمة", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    storage?.let { "${Formatters.bytes(it)} داخل مساحة التطبيق (مجلدات العمل والحزم الناتجة)" }
                                        ?: "جارٍ الحساب…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HaqinTextButton(onClick = { viewModel.refreshStorage() }) { Text("تحديث") }
                        }
                    }
                }
                if (orphans.count > 0) item(key = "orphans") {
                    HaqinCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("بقايا محاولات فاشلة", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${orphans.count} مجلد بلا مشروع · ${Formatters.bytes(orphans.bytes)} — " +
                                        "لم يكتمل إنشاء مشاريعها، ولا شيء سيحذفها تلقائياً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HaqinTextButton(onClick = { viewModel.cleanOrphans() }) { Text("تنظيف") }
                        }
                    }
                }
                items(projects, key = { it.id }) { project ->
                    Box(Modifier.padding(vertical = 4.dp)) {
                        ProjectCard(
                            project = project,
                            selected = project.id in selected,
                            onClick = {
                                if (selected.isEmpty()) onOpen(project) else viewModel.toggleSelection(project.id)
                            },
                            onLongClick = { viewModel.toggleSelection(project.id) },
                            onDelete = { pendingDelete = project },
                        )
                    }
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

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف المشروع") },
            text = { Text("سيُحذف المشروع وملفاته المؤقتة ونسخته الناتجة. لا يمكن التراجع.") },
            confirmButton = {
                HaqinTextButton(onClick = {
                    viewModel.delete(toDelete)
                    pendingDelete = null
                }) { Text("حذف") }
            },
            dismissButton = {
                HaqinTextButton(onClick = { pendingDelete = null }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun ProjectCard(
    project: ProjectEntity,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = haqinPalette()
    val stage = Stage.fromName(project.stage)
    val (badgeColor, badgeTextColor) = when (stage) {
        Stage.FAILED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        Stage.INSTALLED, Stage.VERIFIED -> palette.successContainer to palette.onSuccessContainer
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    HaqinCard(
        onClick = onClick,
        onLongClick = onLongClick,
        selected = selected,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (selected) Icons.Rounded.Check else Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    project.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    project.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(badgeColor)
                            .padding(horizontal = Space.xs, vertical = 2.dp),
                    ) {
                        Text(
                            stage.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeTextColor,
                        )
                    }
                    Spacer(Modifier.width(Space.xs))
                    Text(
                        Formatters.timestamp(project.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HaqinIconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "حذف",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
