package com.haqinpro.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.haqinpro.app.BuildConfig
import com.haqinpro.app.R
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.ui.components.FeatureCard
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space

@Composable
fun HomeScreen(
    projects: List<ProjectEntity>,
    onStart: () -> Unit,
    onProjects: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onUltimate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val collapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 24
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        item {
            GlassTopBar(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.home_topbar_subtitle),
                collapsed = collapsed,
                actions = {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }
        item { HeroSection(onStart = onStart, onProjects = onProjects) }
        item { Spacer(Modifier.height(Space.xl)) }
        item { Spacer(Modifier.height(Space.xl)) }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle(stringResource(R.string.home_features_title))
                Spacer(Modifier.height(Space.md))
                Row(
                    Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    FeatureCard(
                        Icons.Rounded.Bolt,
                        stringResource(R.string.feature_safe_title),
                        Modifier.weight(1f).fillMaxHeight(),
                    )
                    FeatureCard(
                        Icons.Rounded.Verified,
                        stringResource(R.string.feature_sign_title),
                        Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                Spacer(Modifier.height(Space.sm))
                Row(
                    Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    FeatureCard(
                        Icons.Rounded.Lock,
                        stringResource(R.string.feature_privacy_title),
                        Modifier.weight(1f).fillMaxHeight(),
                    )
                    FeatureCard(
                        Icons.Rounded.Tune,
                        stringResource(R.string.feature_control_title),
                        Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle(stringResource(R.string.home_advanced_title))
                Spacer(Modifier.height(Space.sm))
                HaqinCard(onClick = onUltimate) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(Modifier.weight(1f).padding(start = Space.sm)) {
                            Text(
                                stringResource(R.string.home_advanced_card_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                stringResource(R.string.home_advanced_card_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }
        }
        if (projects.isNotEmpty()) {
            item { Spacer(Modifier.height(Space.xl)) }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(
                        stringResource(R.string.home_recent_projects),
                        action = stringResource(R.string.action_all),
                        onAction = onProjects,
                    )
                    Spacer(Modifier.height(Space.sm))
                }
            }
            items(projects.take(3), key = { it.id }) { project ->
                Box(Modifier.padding(horizontal = Space.screen, vertical = Space.xxs)) {
                    ProjectRow(project, onClick = { onOpenProject(project) })
                }
            }
        }
    }
}

@Composable
private fun HeroSection(onStart: () -> Unit, onProjects: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen)
            .padding(top = Space.xs),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                // A minimum, not a fixed height: the Russian and Turkish headlines need more room.
                .heightIn(min = 330.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.surface,
                        )
                    )
                ),
        ) {
            // Decorative rings, pure Compose, no images.
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 40.dp, y = (-30).dp)
                    .size(180.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-50).dp, y = 40.dp)
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f))
            )
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 8 },
            ) {
                Column(Modifier.padding(Space.lg)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                            .padding(horizontal = Space.sm, vertical = Space.xxs),
                    ) {
                        Icon(
                            Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(Space.xxs))
                        Text(
                            stringResource(R.string.home_badge, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(Space.md))
                    Text(
                        stringResource(R.string.home_hero_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(Space.sm))
                    Text(
                        stringResource(R.string.home_hero_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.lg))
                    // Stacked, full width: side by side they clip the Russian and Turkish labels.
                    HaqinPrimaryButton(
                        stringResource(R.string.home_cta_start),
                        onStart,
                        Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Space.xs))
                    HaqinSecondaryButton(
                        stringResource(R.string.home_cta_projects),
                        onProjects,
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectRow(project: ProjectEntity, onClick: () -> Unit) {
    HaqinCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(Space.sm))
            Column(Modifier.weight(1f)) {
                Text(project.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${project.packageName} · ${project.stage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
