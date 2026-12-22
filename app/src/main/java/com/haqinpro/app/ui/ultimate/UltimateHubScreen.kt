package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.ultimate.TaskSnapshot

/** Landing page of the Ultimate tools: one card per engine, plus what is running right now. */
@Composable
fun UltimateHubScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    viewModel: UltimateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateSafe()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            GlassTopBar(
                title = stringResource(R.string.hub_title),
                subtitle = stringResource(R.string.hub_subtitle),
                collapsed = true,
                onBack = onBack,
            )
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                HaqinCard {
                    Text(
                        stringResource(R.string.hub_features),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Space.xs))
                    Text(
                        stringResource(R.string.hub_guarantee),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { SectionTitle(stringResource(R.string.hub_engines), Modifier.padding(horizontal = Space.screen)) }
        items(tools) { tool ->
            Box(Modifier.padding(horizontal = Space.screen)) {
                ToolCard(tool = tool, onClick = { onOpen(tool.route) }, accent = MaterialTheme.colorScheme.primary)
            }
        }
        item { SectionTitle(stringResource(R.string.hub_tasks), Modifier.padding(horizontal = Space.screen)) }
        if (state.tasks.isEmpty()) {
            item {
                Box(Modifier.padding(horizontal = Space.screen)) {
                    HaqinCard {
                        Text(
                            stringResource(R.string.hub_no_tasks),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(state.tasks) { task ->
                Box(Modifier.padding(horizontal = Space.screen)) { TaskRow(task) }
            }
        }
    }
}

private data class Tool(
    val route: String,
    val titleRes: Int,
    val descriptionRes: Int,
    val icon: ImageVector,
)

private val tools = listOf(
    Tool(
        route = "ultimate/inspector",
        titleRes = R.string.inspector_title,
        descriptionRes = R.string.hub_card_inspector,
        icon = Icons.Rounded.VerifiedUser,
    ),
    Tool(
        route = "ultimate/manifest",
        titleRes = R.string.manifest_title,
        descriptionRes = R.string.hub_card_manifest,
        icon = Icons.Rounded.Description,
    ),
    Tool(
        route = "ultimate/dex",
        titleRes = R.string.dex_title,
        descriptionRes = R.string.hub_card_dex,
        icon = Icons.Rounded.Memory,
    ),
    Tool(
        route = "ultimate/clone",
        titleRes = R.string.clone_title,
        descriptionRes = R.string.hub_card_clone,
        icon = Icons.Rounded.ContentCopy,
    ),
    Tool(
        route = "ultimate/signature",
        titleRes = R.string.signature_title,
        descriptionRes = R.string.hub_card_signature,
        icon = Icons.Rounded.Security,
    ),
    Tool(
        route = "ultimate/protection",
        titleRes = R.string.protection_title,
        descriptionRes = R.string.hub_card_protection,
        icon = Icons.Rounded.Bolt,
    ),
)

@Composable
private fun ToolCard(tool: Tool, onClick: () -> Unit, accent: androidx.compose.ui.graphics.Color) {
    HaqinCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(tool.icon, contentDescription = null, tint = accent)
            }
            Column(Modifier.weight(1f).padding(start = Space.sm)) {
                Text(stringResource(tool.titleRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(tool.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TaskRow(task: TaskSnapshot) {
    HaqinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (task.status == TaskSnapshot.Status.FAILED) Icons.Rounded.Build else Icons.Rounded.Bolt,
                contentDescription = null,
                tint = when (task.status) {
                    TaskSnapshot.Status.FAILED -> MaterialTheme.colorScheme.error
                    TaskSnapshot.Status.DONE -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                },
            )
            Column(Modifier.weight(1f).padding(start = Space.sm)) {
                Text(task.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOf(
                        task.engine,
                        task.stage.ifBlank { stringResource(R.string.task_starting) },
                        "${task.elapsedMs}ms",
                        if (task.outputBytes > 0) "${task.outputBytes / 1024}KB" else "",
                        task.error ?: "",
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
