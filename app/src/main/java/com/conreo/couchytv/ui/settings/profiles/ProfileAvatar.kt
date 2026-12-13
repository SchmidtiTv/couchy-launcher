package com.conreo.couchytv.ui.settings.profiles

import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.children
import androidx.emoji2.emojipicker.EmojiPickerView
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.ui.settings.components.initialFocus
import com.conreo.couchytv.ui.theme.AppIcons

private val gradients = listOf(
    0xFFFF8A65 to 0xFFD81B60,
    0xFF4FC3F7 to 0xFF3949AB,
    0xFF81C784 to 0xFF00897B,
    0xFFFFD54F to 0xFFF4511E,
    0xFFBA68C8 to 0xFF5E35B1,
    0xFF4DD0E1 to 0xFF43A047,
    0xFFF06292 to 0xFF8E24AA,
    0xFF90A4AE to 0xFF37474F,
)

/** The profile's emoji (or its name's first letter) on a gradient picked from the emoji or name. */
@Composable
internal fun ProfileAvatar(name: String, avatar: String, size: Dp, modifier: Modifier = Modifier) {
    val seed = avatar.ifEmpty { name }
    val (start, end) = gradients[Math.floorMod(seed.hashCode(), gradients.size)]
    val label = avatar.ifEmpty { if (name.isEmpty()) "" else name.substring(0, name.offsetByCodePoints(0, 1)).uppercase() }
    val fontSize = with(LocalDensity.current) { (size * if (avatar.isEmpty()) 0.45f else 0.55f).toSp() }
    Box(
        modifier.size(size).background(Brush.linearGradient(listOf(Color(start), Color(end))), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (label.isEmpty()) Icon(AppIcons.Profiles, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
        else Text(label, style = TextStyle(color = Color.White, fontSize = fontSize, lineHeight = fontSize, fontWeight = FontWeight.SemiBold))
    }
}

/** The large, round avatar at the top of the profile dialog; grows and gets a ring when focused. */
@Composable
internal fun AvatarButton(name: String, avatar: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick, enabled = enabled, modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), inset = 4.dp, shape = CircleShape)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
    ) {
        ProfileAvatar(name, avatar, 104.dp)
    }
}

/** The emoji picker, shown in place of the profile form inside the same dialog. */
@Composable
internal fun EmojiPickerPanel(current: String, onPick: (String) -> Unit, onCancel: () -> Unit) {
    val pick by rememberUpdatedState(onPick)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.profile_avatar), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        AndroidView(
            factory = { context ->
                EmojiPickerView(ContextThemeWrapper(context, R.style.Theme_LiteTV_EmojiPicker)).apply {
                    emojiGridColumns = 8
                    setOnEmojiPickedListener { pick(it.emoji) }
                    focusFirstEmoji()
                }
            },
            modifier = Modifier.fillMaxWidth().height(300.dp).focusRequester(initialFocus()),
        )
        Spacer(Modifier.height(20.dp))
        DialogButtons(
            cancel = stringResource(android.R.string.cancel), onCancel = onCancel,
            confirm = stringResource(R.string.profile_avatar_none).takeIf { current.isNotEmpty() }, onConfirm = { pick("") },
        )
    }
}

/** Moves focus from the category bar to the first emoji once the grid has laid out. */
private fun EmojiPickerView.focusFirstEmoji(attempt: Int = 0) {
    postDelayed({
        // Category tabs are focusable FrameLayouts; emojis are the only focusable leaf views.
        val first = descendants().firstOrNull { it.isFocusable && it !is ViewGroup }
        if (first != null) first.requestFocus() else if (attempt < 20) focusFirstEmoji(attempt + 1)
    }, 50)
}

private fun View.descendants(): Sequence<View> = sequence {
    yield(this@descendants)
    if (this@descendants is ViewGroup) children.forEach { yieldAll(it.descendants()) }
}

/** Two equal-width buttons side by side; the confirm button is left out when [confirm] is null. */
@Composable
internal fun DialogButtons(
    cancel: String, onCancel: () -> Unit, confirm: String?, onConfirm: () -> Unit,
    cancelEnabled: Boolean = true, confirmEnabled: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onCancel, enabled = cancelEnabled, modifier = Modifier.weight(1f)) {
            Text(cancel, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        if (confirm != null) Button(onClick = onConfirm, enabled = confirmEnabled, modifier = Modifier.weight(1f)) {
            Text(confirm, Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
    }
}
