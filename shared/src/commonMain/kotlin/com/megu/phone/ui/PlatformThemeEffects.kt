package com.megu.phone.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Window-level theme adjustments that only some platforms support. */
@Composable
expect fun PlatformThemeEffects(background: Color)
