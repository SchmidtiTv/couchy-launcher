package com.conreo.couchytv.ui.home.statusbar

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.NetStatus
import com.conreo.couchytv.ui.dimens.LocalCornerRadius
import com.conreo.couchytv.ui.dimens.statusPillRadius
import com.conreo.couchytv.ui.home.layout.PREWARM_ALPHA
import com.conreo.couchytv.ui.theme.AppIcons
import com.conreo.couchytv.ui.theme.SmoothCornerShape

private val StatusBarInset = 14.dp

@Composable
fun StatusBar(
    net: NetStatus,
    time: String,
    date: String,
    showVpn: Boolean,
    glass: Boolean,
    cornerIndex: Int,
    onVpnClick: () -> Unit,
    onNetworkClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val cluster = if (glass) {
        Modifier
            .clip(SmoothCornerShape(statusPillRadius(cornerIndex, LocalCornerRadius.current)))
            .background(Color(0xB3121418))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
    } else Modifier

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = StatusBarInset, end = StatusBarInset),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier = cluster,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showVpn) {
                StatusIcon(
                    icon = AppIcons.Vpn,
                    active = net.vpn,
                    contentDescription = stringResource(R.string.cd_vpn),
                    onClick = onVpnClick,
                )
            }
            StatusIcon(
                icon = when {
                    net.ethernet -> AppIcons.Ethernet
                    net.wifi -> AppIcons.Wifi
                    else -> AppIcons.WifiOff
                },
                active = net.connected,
                contentDescription = stringResource(R.string.cd_network),
                onClick = onNetworkClick,
            )
            StatusIcon(
                icon = AppIcons.Gear,
                active = true,
                contentDescription = stringResource(R.string.cd_settings),
                onClick = onSettingsClick,
            )
            if (date.isNotEmpty()) {
                Text(
                    text = date,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            Text(
                 text = time,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = Color.White,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}

@Composable
private fun StatusIcon(
    icon: ImageVector,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.White.copy(alpha = 0.22f),
            contentColor = Color.White,
            focusedContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.18f),
    ) {
        Box(Modifier.height(40.dp).width(52.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = if (active) 0.95f else 0.35f),
                modifier = Modifier.size(22.dp),
            )
        }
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
