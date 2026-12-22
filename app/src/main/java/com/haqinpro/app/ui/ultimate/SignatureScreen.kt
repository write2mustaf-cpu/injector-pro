package com.haqinpro.app.ui.ultimate

import com.haqinpro.app.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.hilt.navigation.compose.hiltViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.GlassTopBar
import com.haqinpro.app.ui.components.HaqinCard
import com.haqinpro.app.ui.components.HaqinPrimaryButton
import com.haqinpro.app.ui.components.HaqinSecondaryButton
import com.haqinpro.app.ui.components.SectionTitle
import com.haqinpro.app.ui.theme.Space
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What is signed into a package, and whether it can replace an installed copy. */
@Composable
fun SignatureScreen(
    onBack: () -> Unit,
    viewModel: UltimateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateSafe()
    val context = LocalContext.current
    val inspection = state.signature

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        item {
            GlassTopBar(
                title = stringResource(R.string.signature_title),
                subtitle = stringResource(R.string.signature_subtitle),
                collapsed = true,
                onBack = onBack,
            )
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                ApkSourceCard(
                    file = state.file,
                    busy = state.busy,
                    onPick = { viewModel.load(it) },
                    onUseLastOutput = lastOutput(context)?.let { file -> { viewModel.loadFile(file) } },
                )
                Spacer(Modifier.height(Space.sm))
                HaqinPrimaryButton(
                    text = stringResource(R.string.signature_read),
                    onClick = { viewModel.readSignature() },
                    enabled = state.file != null && !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.xs))
                HaqinSecondaryButton(
                    text = stringResource(R.string.signature_compare),
                    onClick = {
                        val installed = state.file
                        val candidate = lastOutput(context)
                        if (installed != null && candidate != null) {
                            viewModel.compareWith(installed, candidate)
                        }
                    },
                    enabled = state.file != null && !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.sm))
                BusyStrip(state.busy, state.status)
                Spacer(Modifier.height(Space.sm))
                FailureCard(state.error, state.errorDetail, onDismiss = { viewModel.clearError() })
            }
        }
        if (inspection != null) {
            item {
                Column(Modifier.padding(horizontal = Space.screen)) {
                    SectionTitle(stringResource(R.string.inspector_schemes))
                    HaqinCard {
                        Text(
                            buildList {
                                if (inspection.v1) add("v1 (JAR)")
                                if (inspection.v2) add("v2 (APK Signature Scheme)")
                                if (inspection.v3) add("v3 (key rotation)")
                                if (isEmpty()) add(stringResource(R.string.signature_none))
                            }.joinToString(" + "),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(Space.xs))
                        Text(
                            if (inspection.signed) {
                                stringResource(R.string.signature_signed)
                            } else {
                                stringResource(R.string.signature_unsigned)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (inspection.signed) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }
                }
            }
            inspection.certificates.forEach { certificate ->
                item {
                    Column(Modifier.padding(horizontal = Space.screen)) {
                        SectionTitle(stringResource(R.string.inspector_certificate))
                        HaqinCard {
                            Text(certificate.subject, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                certificate.issuer,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(Space.xs))
                            Text(
                                stringResource(R.string.signature_validity, date(certificate.validFrom), date(certificate.validTo)),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                certificate.algorithm + if (certificate.selfSigned) stringResource(R.string.signature_self_signed) else "",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(Space.xs))
                            Text(
                                certificate.sha256,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
            if (inspection.problems.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = Space.screen)) {
                        NotesCard(stringResource(R.string.signature_notes), inspection.problems)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Space.screen)) {
                NotesCard(stringResource(R.string.signature_compare_result), state.notes)
            }
        }
    }
}

private fun date(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
