package com.haqinpro.app.ui.ultimate

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.haqinpro.app.R
import com.haqinpro.core.model.ultimate.ProtectionLevel

/**
 * The engine ships Arabic titles for its levels because core has no resources. The UI shows the
 * same levels in the language the user picked, so it maps each level to its own string.
 */
fun ProtectionLevel.labelRes(): Int = when (this) {
    ProtectionLevel.NONE -> R.string.protection_level_none
    ProtectionLevel.LIGHT -> R.string.protection_level_light
    ProtectionLevel.STANDARD -> R.string.protection_level_standard
    ProtectionLevel.HARDENED -> R.string.protection_level_hardened
}

/** What the level actually does, one resource per bullet, in reading order. */
fun ProtectionLevel.operations(): List<Int> = when (this) {
    ProtectionLevel.NONE -> listOf(R.string.protection_op_none_1)
    ProtectionLevel.LIGHT -> listOf(
        R.string.protection_op_light_1,
        R.string.protection_op_light_2,
        R.string.protection_op_light_3,
    )
    ProtectionLevel.STANDARD -> listOf(
        R.string.protection_op_standard_1,
        R.string.protection_op_standard_2,
        R.string.protection_op_standard_3,
    )
    ProtectionLevel.HARDENED -> listOf(
        R.string.protection_op_hardened_1,
        R.string.protection_op_hardened_2,
        R.string.protection_op_hardened_3,
    )
}

@Composable
fun ProtectionLevel.label(): String = stringResource(labelRes())
