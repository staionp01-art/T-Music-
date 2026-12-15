package com.tmusic.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun main() = application {
    val state = rememberWindowState(width = 1100.dp, height = 720.dp)
    Window(
        onCloseRequest = { Player.shutdown(); exitApplication() },
        title = "T Music",
        state = state,
        icon = painterResource("tm.png"),
        onKeyEvent = { e ->
            if (e.type != KeyEventType.KeyDown) false else when (e.key) {
                Key.Spacebar, Key.MediaPlayPause -> { Player.toggle(); true }
                Key.MediaNext -> { Player.next(); true }
                Key.MediaPrevious -> { Player.previous(); true }
                else -> false
            }
        }
    ) {
        LaunchedEffect(Unit) { window.minimumSize = java.awt.Dimension(420, 560) }
        App()
    }
}
