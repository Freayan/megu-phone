package com.megu.desktop

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.megu.phone.data.DesktopAppData
import com.megu.phone.data.Sync
import com.megu.phone.ui.DesktopPlayerDialogHost
import com.megu.phone.ui.MeguApp
import com.megu.phone.ui.MeguTheme
import java.awt.Dimension

fun main() {
    DesktopAppData.init()
    Sync.pullInBackground()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Megu",
            state = rememberWindowState(size = DpSize(1100.dp, 720.dp)),
        ) {
            window.minimumSize = Dimension(900, 600)
            MeguTheme {
                DesktopPlayerDialogHost { MeguApp() }
            }
        }
    }
}
