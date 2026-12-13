package com.conreo.couchytv.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

@Stable
internal class MoveMode {
    var pkg by mutableStateOf<String?>(null)
    val isActive: Boolean get() = pkg != null
    val focus = FocusRequester()

    fun start(pkg: String) { this.pkg = pkg }
    fun stop() { pkg = null }
}

@Composable
internal fun rememberMoveMode() = remember { MoveMode() }

private val dropKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back, Key.Escape)

internal fun Modifier.launcherKeys(
    moveMode: MoveMode,
    onMenuKey: () -> Unit,
    onMove: (pkg: String, dx: Int, dy: Int) -> Unit,
) = onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown && event.key == Key.Menu) {
        onMenuKey()
        return@onPreviewKeyEvent true
    }
    val pkg = moveMode.pkg ?: return@onPreviewKeyEvent false
    if (event.type == KeyEventType.KeyUp) {
        if (event.key in dropKeys) moveMode.stop()
        return@onPreviewKeyEvent true
    }
    when (event.key) {
        Key.DirectionLeft -> onMove(pkg, -1, 0)
        Key.DirectionRight -> onMove(pkg, 1, 0)
        Key.DirectionUp -> onMove(pkg, 0, -1)
        Key.DirectionDown -> onMove(pkg, 0, 1)
    }
    true
}
