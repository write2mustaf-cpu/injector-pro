package com.haqinpro.app.ui.studio

import com.haqinpro.app.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.haqinpro.app.ui.theme.Space
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.LockInputType
import com.haqinpro.core.model.LockMode
import com.haqinpro.core.model.LockSpec
import com.haqinpro.core.validation.SpecField
import com.haqinpro.core.validation.SpecIssue
import com.haqinpro.core.security.PasswordHash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LockTab(
    spec: InjectionSpec,
    update: ((InjectionSpec) -> InjectionSpec) -> Unit,
    issues: List<SpecIssue> = emptyList(),
) {
    val lock = spec.lock
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var advanced by remember { mutableStateOf(false) }
    val passwordIssue = issues.firstOrNull { it.field == SpecField.LOCK_PASSWORD && it.blocking }
    val answerIssue = issues.firstOrNull { it.field == SpecField.LOCK_ANSWER }

    fun write(transform: (LockSpec) -> LockSpec) {
        update { current -> current.copy(lock = transform(current.lock)) }
    }

    fun deriveAndStore(secret: String, forAnswer: Boolean) {
        if (secret.isBlank()) return
        busy = true
        scope.launch {
            val salt = PasswordHash.newSalt()
            val verifier = withContext(Dispatchers.Default) {
                PasswordHash.derive(secret, salt, lock.iterations)
            }
            busy = false
            if (forAnswer) {
                write { it.copy(forgotAnswerSalt = salt, forgotAnswerVerifier = verifier) }
            } else {
                write { it.copy(salt = salt, verifier = verifier) }
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.lock_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = lock.enabled,
                onCheckedChange = { value -> write { it.copy(enabled = value) } },
                modifier = Modifier.testTag("lock_switch"),
            )
        }

        if (!lock.enabled) {
            Text(
                stringResource(R.string.lock_off_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.sm),
            )
            return@Column
        }

        Spacer(Modifier.height(Space.xs))
        Text(stringResource(R.string.lock_field_mode), style = MaterialTheme.typography.labelLarge)
        FlowChipRow {
            StyleChip(stringResource(R.string.studio_once_per_session), lock.mode == LockMode.SESSION) {
                write { it.copy(mode = LockMode.SESSION) }
            }
            StyleChip(stringResource(R.string.lock_mode_permanent), lock.mode == LockMode.ALWAYS) {
                write { it.copy(mode = LockMode.ALWAYS) }
            }
        }

        Text(stringResource(R.string.lock_field_input), style = MaterialTheme.typography.labelLarge)
        FlowChipRow {
            StyleChip(stringResource(R.string.lock_input_digits), lock.inputType == LockInputType.NUMERIC) {
                write { it.copy(inputType = LockInputType.NUMERIC) }
            }
            StyleChip(stringResource(R.string.lock_input_text), lock.inputType == LockInputType.TEXT) {
                write { it.copy(inputType = LockInputType.TEXT) }
            }
            StyleChip(stringResource(R.string.lock_input_pattern), lock.inputType == LockInputType.PATTERN) {
                write { it.copy(inputType = LockInputType.PATTERN) }
            }
        }

        OutlinedTextField(
            value = lock.title,
            onValueChange = { value -> write { it.copy(title = value) } },
            label = { Text(stringResource(R.string.lock_field_title)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = lock.subtitle,
            onValueChange = { value -> write { it.copy(subtitle = value) } },
            label = { Text(stringResource(R.string.lock_field_subtitle)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = password,
            onValueChange = { value ->
                password = value
                deriveAndStore(value, forAnswer = false)
            },
            label = { Text(if (lock.hasPassword) stringResource(R.string.lock_field_password_new) else stringResource(R.string.lock_field_password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (lock.inputType == LockInputType.NUMERIC) KeyboardType.NumberPassword
                else KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            isError = passwordIssue != null && !lock.hasPassword,
            supportingText = {
                Text(
                    when {
                        busy -> stringResource(R.string.lock_encrypting)
                        passwordIssue != null && !lock.hasPassword ->
                            passwordIssue.titleAndHint(context)
                        lock.hasPassword -> stringResource(R.string.lock_pbkdf2_note, lock.iterations)
                        else -> stringResource(R.string.lock_password_hint)
                    }
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("lock_password"),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.lock_field_attempts), style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(
                        R.string.lock_ladder_summary,
                        lock.lockoutStepsSeconds.joinToString(" → ") {
                            context.getString(R.string.lock_ladder_step, it)
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Stepper(
                value = lock.maxAttempts,
                range = 2..10,
                onChange = { value -> write { it.copy(maxAttempts = value) } },
                testTag = "lock_attempts",
            )
        }

        OutlinedTextField(
            value = lock.lockoutStepsSeconds.joinToString(","),
            onValueChange = { raw ->
                val steps = raw.split(',', '،')
                    .mapNotNull { it.trim().toIntOrNull()?.coerceIn(0, 3600) }
                write { it.copy(lockoutStepsSeconds = steps.ifEmpty { listOf(5) }) }
            },
            label = { Text(stringResource(R.string.lock_field_ladder)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.lock_exit_after_attempts), modifier = Modifier.weight(1f))
            Switch(
                checked = lock.exitAfterAttempts,
                onCheckedChange = { value -> write { it.copy(exitAfterAttempts = value) } },
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.lock_biometric), modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.lock_biometric_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = lock.biometric,
                onCheckedChange = { value -> write { it.copy(biometric = value) } },
            )
        }

        OutlinedTextField(
            value = lock.errorText,
            onValueChange = { value -> write { it.copy(errorText = value) } },
            label = { Text(stringResource(R.string.lock_field_error)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = lock.remainingTemplate,
            onValueChange = { value -> write { it.copy(remainingTemplate = value) } },
            label = { Text(stringResource(R.string.lock_field_attempts_text)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(Space.sm))
        Text(stringResource(R.string.lock_forgot), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = lock.forgotQuestion,
            onValueChange = { value -> write { it.copy(forgotQuestion = value) } },
            label = { Text(stringResource(R.string.lock_field_question)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = answer,
            onValueChange = { value ->
                answer = value
                deriveAndStore(value, forAnswer = true)
            },
            label = { Text(if (lock.hasForgotAnswer) stringResource(R.string.lock_field_answer_new) else stringResource(R.string.lock_field_answer)) },
            singleLine = true,
            isError = answerIssue != null && !lock.hasForgotAnswer,
            supportingText = { answerIssue?.let { Text(it.titleAndHint(context)) } },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = lock.forgotUrl,
            onValueChange = { value -> write { it.copy(forgotUrl = value) } },
            label = { Text(stringResource(R.string.lock_field_support)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(Space.xs))
        AdvancedBlock(expanded = advanced, onToggle = { advanced = !advanced }) {
            ColorField(
                label = stringResource(R.string.lock_field_background),
                value = lock.backgroundColor,
                presets = listOf("#221B14", "#1F1A15", "#FFFFFF", "#FBF6EC"),
            ) { hex -> write { it.copy(backgroundColor = hex) } }
            ColorField(
                label = stringResource(R.string.lock_field_text),
                value = lock.textColor,
                presets = listOf("#FFFDF8", "#2B2118", "#C4B4A1"),
            ) { hex -> write { it.copy(textColor = hex) } }
            ColorField(
                label = stringResource(R.string.lock_field_accent),
                value = lock.accentColor,
                presets = listOf("#D9733B", "#6B7F4E", "#B3402F", "#3B6EA5"),
            ) { hex -> write { it.copy(accentColor = hex) } }
            OutlinedTextField(
                value = lock.iconEmoji,
                onValueChange = { value -> write { it.copy(iconEmoji = value.take(2)) } },
                label = { Text(stringResource(R.string.lock_field_icon)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = lock.iterations.toString(),
                onValueChange = { raw ->
                    raw.filter { it.isDigit() }.toIntOrNull()?.let { value ->
                        write { it.copy(iterations = value.coerceIn(10_000, 600_000)) }
                    }
                },
                label = { Text(stringResource(R.string.lock_field_iterations)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun Stepper(
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    testTag: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        HaqinActionButton(
            text = "−",
            onClick = { onChange((value - 1).coerceIn(range.first, range.last)) },
            enabled = value > range.first,
            modifier = Modifier.height(40.dp).testTag("${testTag}_minus"),
        )
        Text(
            value.toString(),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag(testTag),
        )
        HaqinActionButton(
            text = "+",
            onClick = { onChange((value + 1).coerceIn(range.first, range.last)) },
            enabled = value < range.last,
            modifier = Modifier.height(40.dp).testTag("${testTag}_plus"),
        )
    }
}
