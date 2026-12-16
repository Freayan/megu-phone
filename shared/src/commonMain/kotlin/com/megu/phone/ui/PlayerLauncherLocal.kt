package com.megu.phone.ui

import androidx.compose.runtime.staticCompositionLocalOf

val LocalPlayerLauncher = staticCompositionLocalOf<PlayerLauncher> {
    error("PlayerLauncher was not provided by the platform host")
}
