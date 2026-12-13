package com.conreo.couchytv.ui.home.statusbar

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.LocalProfile
import com.conreo.couchytv.ui.dimens.LocalCornerRadius
import com.conreo.couchytv.ui.dimens.statusPillRadius
import com.conreo.couchytv.ui.home.layout.PREWARM_ALPHA
import com.conreo.couchytv.ui.settings.SheetAnchor
import com.conreo.couchytv.ui.settings.profiles.ProfileAvatar
import com.conreo.couchytv.ui.theme.SmoothCornerShape

private val StatusBarInset = 14.dp
private val AvatarSize = 40.dp
private val GlassColor = Color.White.copy(alpha = 0.06f).compositeOver(Color(0xB3121418))

/** Clock, date and the active profile's avatar in one pill; the whole pill is the button that opens Settings. */
@Composable
fun StatusBar(
    time: String,
    date: String,
    profile: LocalProfile?,
    glass: Boolean,
    cornerIndex: Int,
    anchor: SheetAnchor,
    onClick: () -> Unit,
) {
    val radius = statusPillRadius(cornerIndex, LocalCornerRadius.current)
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    val shape = if (glass) SmoothCornerShape(radius) else RoundedCornerShape(50)
    val settingsLabel = stringResource(R.string.cd_settings)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = StatusBarInset, end = StatusBarInset),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            onClick = onClick,
            // The settings sheet grows out of the pill and draws the same content while open, so the pill hides then.
            modifier = Modifier
                .onGloballyPositioned {
                    anchor.pill = it
                    anchor.radiusPx = if (glass) radiusPx else it.size.height / 2f
                }
                .graphicsLayer { alpha = if (anchor.covering) 0f else 1f },
            shape = ClickableSurfaceDefaults.shape(shape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = if (glass) GlassColor else Color.Transparent,
                focusedContainerColor = Color.White.copy(alpha = 0.22f),
                contentColor = Color.White,
                focusedContentColor = Color.White,
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        ) {
            StatusContent(
                time = time,
                date = date,
                profile = profile,
                modifier = Modifier
                    .clearAndSetSemantics { contentDescription = settingsLabel }
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            )
        }
    }
}

/** Date, clock and avatar: the pill's content, also shown as the settings sheet's header. */
@Composable
fun StatusContent(time: String, date: String, profile: LocalProfile?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (date.isNotEmpty()) {
            Text(
                text = date,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = Color.White.copy(alpha = 0.75f),
            )
        }
        Text(
            text = time,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = Color.White,
        )
        ProfileAvatar(
            name = profile?.name.orEmpty(),
            avatar = profile?.avatar.orEmpty(),
            size = AvatarSize,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
internal fun StatusBarSlot(alwaysShown: Boolean, intro: () -> Float, content: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .animateContentSize()
            .then(if (alwaysShown || focused) Modifier else Modifier.height(4.dp))
            .clipToBounds()
            .onFocusChanged { focused = it.hasFocus }
            .focusGroup()
            .graphicsLayer {
                val progress = intro()
                translationY = (progress - 1f) * size.height
                alpha = progress.coerceAtLeast(PREWARM_ALPHA)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
    ) {
        content()
    }
}
