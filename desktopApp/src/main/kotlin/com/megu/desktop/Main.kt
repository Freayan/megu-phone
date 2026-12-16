package com.megu.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension

/** Opens one window titled "Megu". The real app replaces [MeguDesktopPlaceholder] later. */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Megu",
        state = rememberWindowState(size = DpSize(1100.dp, 720.dp)),
    ) {
        window.minimumSize = Dimension(900, 600)
        MeguDesktopPlaceholder()
    }
}

@Composable
private fun MeguDesktopPlaceholder() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Megu", style = MaterialTheme.typography.displayMedium)
                Text("Desktop port in progress", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
