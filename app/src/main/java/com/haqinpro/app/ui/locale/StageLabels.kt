package com.haqinpro.app.ui.locale

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.haqinpro.app.R
import com.haqinpro.core.model.Stage

/** Stage names live in resources so the project list and the build screen follow the language. */
@Composable
fun stageLabel(stage: Stage): String = stringResource(
    when (stage) {
        Stage.SELECTED -> R.string.stage_selected
        Stage.UNPACKED -> R.string.stage_unpacked
        Stage.ANALYZED -> R.string.stage_analyzed
        Stage.CONFIGURED -> R.string.stage_configured
        Stage.INJECTED -> R.string.stage_injected
        Stage.BUILT -> R.string.stage_built
        Stage.ALIGNED -> R.string.stage_aligned
        Stage.SIGNED -> R.string.stage_signed
        Stage.VERIFIED -> R.string.stage_verified
        Stage.INSTALLED -> R.string.stage_installed
        Stage.FAILED -> R.string.stage_failed
    },
)
