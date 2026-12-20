package com.haqinpro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haqinpro.app.engine.BatchItem
import com.haqinpro.app.engine.BatchState
import com.haqinpro.app.engine.BatchStatus
import com.haqinpro.app.ui.BatchViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.app.ui.theme.haqinPalette

@Composable
fun BatchScreen(
    viewModel: BatchViewModel,
    projectIds: List<String>,
    onBack: () -> Unit,
    onOpenResult: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateSafe()
    val batch by viewModel.batch.collectAsStateSafe()

    Column(Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "تعديل دفعة",
            subtitle = when {
                batch.items.isEmpty() -> "${projectIds.size} مشروع"
                batch.finished -> "انتهت: ${batch.succeeded}/${batch.items.size} ناجح"
                else -> "جارٍ ${batch.completed + 1} من ${batch.items.size}"
            },
            collapsed = true,
            onBack = onBack,
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(Space.screen),
        ) {
            HaqinCard {
                Text("إعدادات مشتركة", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(Space.xxs))
                Text(
                    state.template?.let {
                        "تُنسخ إعدادات «${it.name}» على كل المشاريع المحددة ثم تُبنى بالتتابع."
                    } ?: "لم تُحدد مشاريع.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (batch.items.isNotEmpty()) {
                    Spacer(Modifier.height(Space.sm))
                    val progress = if (batch.items.isEmpty()) 0f
                    else batch.completed.toFloat() / batch.items.size
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
            }

            if (state.error != null) {
                Spacer(Modifier.height(Space.md))
                ErrorPanel(
                    title = state.error!!.titleAr,
                    message = state.error!!.messageAr,
                    solution = state.error!!.solutionAr,
                    code = state.error!!.code,
                )
            }

            Spacer(Modifier.height(Space.md))
            batch.items.forEach { item ->
                BatchRow(item, onOpen = { item.output?.let { onOpenResult(item.projectId) } })
                Spacer(Modifier.height(Space.xs))
            }

            if (batch.finished) {
                Spacer(Modifier.height(Space.md))
                HaqinPrimaryButton(
                    text = "عرض المشاريع",
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (batch.running) {
                Spacer(Modifier.height(Space.md))
                HaqinSecondaryButton(
                    text = "إيقاف الدفعة",
                    onClick = { viewModel.cancel() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun BatchRow(item: BatchItem, onOpen: () -> Unit) {
    val palette = haqinPalette()
    HaqinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        when (item.status) {
                            BatchStatus.DONE -> palette.successContainer
                            BatchStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
                            BatchStatus.RUNNING -> MaterialTheme.colorScheme.primaryContainer
                            BatchStatus.QUEUED -> MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when (item.status) {
                    BatchStatus.DONE -> Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = palette.onSuccessContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    BatchStatus.FAILED -> Icon(
                        Icons.Rounded.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    BatchStatus.RUNNING -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    BatchStatus.QUEUED -> Icon(
                        Icons.Rounded.HourglassEmpty,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when (item.status) {
                        BatchStatus.QUEUED -> "في الانتظار"
                        BatchStatus.RUNNING -> "جارٍ البناء…"
                        BatchStatus.DONE -> "تم التوقيع والتحقق"
                        BatchStatus.FAILED -> item.error?.titleAr ?: "فشل"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (item.status) {
                        BatchStatus.FAILED -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                if (item.status == BatchStatus.FAILED && item.error != null) {
                    Text(
                        item.error.solutionAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.status == BatchStatus.DONE) {
                Spacer(Modifier.width(Space.xs))
                HaqinSecondaryButton("فتح", onOpen)
            }
        }
    }
}
