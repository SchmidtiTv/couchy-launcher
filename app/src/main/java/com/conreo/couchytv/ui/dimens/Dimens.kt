package com.conreo.couchytv.ui.dimens

import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val ICON_SIZES = listOf(120.dp, 150.dp, 190.dp, 230.dp, 270.dp)

val GAP_SIZES = listOf(4.dp, 10.dp, 16.dp, 24.dp, 32.dp)

val VIDEO_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f)

val CORNER_RADII = listOf(0.dp, 4.dp, 10.dp, 18.dp, 28.dp)

fun dockPanelRadius(iconCorner: Dp): Dp = iconCorner + 14.dp

fun statusPillRadius(index: Int, iconCorner: Dp): Dp =
    if (index <= 0) dockPanelRadius(iconCorner)
    else CORNER_RADII[(index - 1).coerceIn(0, CORNER_RADII.size - 1)]

val UI_SCALES = listOf(0.75f, 0.9f, 1.0f, 1.15f, 1.3f)

fun uiScaleFactor(index: Int, screenWidthDp: Int): Float =
    if (index <= 0) (screenWidthDp / 1200f).coerceIn(0.6f, 1.0f)
    else UI_SCALES[(index - 1).coerceIn(0, UI_SCALES.size - 1)]

val EDGE_MARGINS = listOf(0f, 0.01f, 0.02f, 0.03f, 0.04f, 0.05f)

@Composable
fun edgeMarginPadding(index: Int): PaddingValues {
    val cfg = LocalConfiguration.current
    return PaddingValues(
        horizontal = edgeMargin(index, cfg.screenWidthDp),
        vertical = edgeMargin(index, cfg.screenHeightDp),
    )
}

fun edgeMargin(index: Int, extentDp: Int): Dp =
    (extentDp * EDGE_MARGINS[index.coerceIn(0, EDGE_MARGINS.size - 1)]).dp

fun scaledWidthDp(widthDp: Int, scale: Float): Int = (widthDp / scale).toInt()

const val FONT_BOOST = 1f

@Composable
fun ScaledUi(scale: Float, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    val cfg = LocalConfiguration.current
    val scaledCfg = remember(cfg, scale) {
        Configuration(cfg).apply {
            screenWidthDp = scaledWidthDp(cfg.screenWidthDp, scale)
            screenHeightDp = (cfg.screenHeightDp / scale).toInt()
            smallestScreenWidthDp = (cfg.smallestScreenWidthDp / scale).toInt()
        }
    }
    CompositionLocalProvider(
        LocalDensity provides
            Density(base.density * scale, base.fontScale * FONT_BOOST),
        LocalConfiguration provides scaledCfg,
    ) { content() }
}

val LocalCornerRadius = compositionLocalOf { 10.dp }

fun fitRow(available: Dp, cardWidth: Dp, gap: Dp): Pair<Int, Dp> {
    val cols = (((available + gap) / (cardWidth + gap)).toInt()).coerceAtLeast(1)
    val leftover = available - cardWidth * cols
    val used = if (cols > 1 && leftover > 0.dp) {
        val spread = leftover / (cols - 1)
        if (spread < gap) spread else gap
    } else 0.dp
    return cols to used
}
