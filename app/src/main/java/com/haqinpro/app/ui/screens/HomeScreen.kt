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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.ui.components.AccordionItem
import com.haqinpro.app.ui.components.FeatureCard
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.components.StepCard
import com.haqinpro.app.ui.theme.Space

@Composable
fun HomeScreen(
    projects: List<ProjectEntity>,
    onStart: () -> Unit,
    onProjects: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onHelp: () -> Unit,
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
                title = "حاقن برو",
                subtitle = "استوديو الحقن والتوقيع",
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
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle("كيف يعمل")
                Spacer(Modifier.height(Space.md))
                StepCard(
                    0,
                    "اختر التطبيق",
                    "من التطبيقات المثبتة أو من ملف APK/APKS/XAPK على جهازك.",
                )
                Spacer(Modifier.height(Space.md))
                StepCard(
                    1,
                    "صمّم الحقن",
                    "دايلوك أو زر عائم، مع معاينة حية مطابقة للنتيجة النهائية.",
                )
                Spacer(Modifier.height(Space.md))
                StepCard(
                    2,
                    "ابنِ وثبّت",
                    "حقن، إعادة بناء، محاذاة، توقيع، تحقق، ثم تثبيت بخطوات واضحة.",
                )
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle("المميزات")
                Spacer(Modifier.height(Space.md))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    FeatureCard(
                        Icons.Rounded.Bolt,
                        "حقن آمن",
                        "حمولة مستقلة بلا اعتماديات، مع حماية من الانهيار.",
                        Modifier.weight(1f),
                    )
                    FeatureCard(
                        Icons.Rounded.Verified,
                        "توقيع موثوق",
                        "v1 و v2 و v3 مع تحقق نهائي قبل التسليم.",
                        Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Space.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    FeatureCard(
                        Icons.Rounded.Lock,
                        "خصوصية كاملة",
                        "بلا إنترنت، بلا تتبّع، كل شيء على جهازك.",
                        Modifier.weight(1f),
                    )
                    FeatureCard(
                        Icons.Rounded.Tune,
                        "تحكم دقيق",
                        "شروط العرض والتكرار والأزرار والإجراءات.",
                        Modifier.weight(1f),
                    )
                }
            }
        }
        if (projects.isNotEmpty()) {
            item { Spacer(Modifier.height(Space.xl)) }
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle("آخر المشاريع", action = "الكل", onAction = onProjects)
                    Spacer(Modifier.height(Space.sm))
                }
            }
            items(projects.take(3), key = { it.id }) { project ->
                Box(Modifier.padding(horizontal = Space.screen, vertical = Space.xxs)) {
                    ProjectRow(project, onClick = { onOpenProject(project) })
                }
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                SectionTitle("الأسئلة الشائعة")
                Spacer(Modifier.height(Space.sm))
                AccordionItem(
                    "هل أحتاج إنترنت؟",
                    "لا. كل العمليات تتم محلياً: التحليل، الحقن، البناء، التوقيع والتحقق.",
                    initiallyExpanded = true,
                )
                Spacer(Modifier.height(Space.xs))
                AccordionItem(
                    "لماذا يطلب حذف النسخة الأصلية؟",
                    "لأن التوقيع يتغيّر. إن كان التطبيق الأصلي موقّعاً بمفتاح مختلف، سيطلب النظام حذفه أولاً — وهذا يعني فقدان بياناته.",
                )
                Spacer(Modifier.height(Space.xs))
                AccordionItem(
                    "هل تعمل الحماية مثل Jiagu؟",
                    "بعض الحمايات تشفّر الكود وتمنع التعديل. المحلل يحذّرك قبل البدء بدل أن يفشل بصمت.",
                )
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
        item { Footer(onHelp = onHelp) }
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
                .height(330.dp)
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
                            "إصدار 1.0 · يعمل بالكامل دون إنترنت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(Space.md))
                    Text(
                        "أضف لمستك\nعلى تطبيقك",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(Space.sm))
                    Text(
                        "دايلوك أنيق وزر عائم، بحقن آمن وتوقيع موثوق — كل ذلك على جهازك.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.lg))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HaqinPrimaryButton("ابدأ التعديل", onStart)
                        Spacer(Modifier.width(Space.sm))
                        HaqinSecondaryButton("المشاريع", onProjects)
                    }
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

@Composable
private fun Footer(onHelp: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(Space.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(Space.xs))
            Text("حاقن برو", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            "أداة محلية لتعديل التطبيقات التي تملكها. لا بيانات تُرسل خارج الجهاز.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Space.sm))
        Text(
            "المساعدة والتشخيص",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onHelp)
                .padding(horizontal = Space.sm, vertical = Space.xs),
        )
    }
}
