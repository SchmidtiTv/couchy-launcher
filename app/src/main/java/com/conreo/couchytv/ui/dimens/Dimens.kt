package com.conreo.couchytv.ui.dimens

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Icon size steps (card width) — 5 levels for fine control. */
val ICON_SIZES = listOf(120.dp, 150.dp, 190.dp, 230.dp, 270.dp)

/** Spacing steps between cards — 5 levels. */
val GAP_SIZES = listOf(4.dp, 10.dp, 16.dp, 24.dp, 32.dp)
/** Video wallpaper playback speeds (index stored in config.videoSpeed). */
val VIDEO_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f)
/** Icon corner roundness steps (index stored in config.cornerRadius). */
val CORNER_RADII = listOf(0.dp, 4.dp, 10.dp, 18.dp, 28.dp)

/** Corner radius of the dock's glass panel: a bit rounder than the icons it holds. */
fun dockPanelRadius(iconCorner: Dp): Dp = iconCorner + 14.dp

/** Corner radius of the status pill (config.statusBarCorner): 0 mirrors the
 *  dock panel, 1..5 pick a fixed step from [CORNER_RADII]. */
fun statusPillRadius(index: Int, iconCorner: Dp): Dp =
    if (index <= 0) dockPanelRadius(iconCorner)
    else CORNER_RADII[(index - 1).coerceIn(0, CORNER_RADII.size - 1)]
/** Manual whole-UI scale steps (config.uiScale 1..5). <1 = more compact. */
val UI_SCALES = listOf(0.75f, 0.9f, 1.0f, 1.15f, 1.3f)

/** The effective UI scale: 0 = Auto (compact high-DPI TVs down to ~1200dp of
 *  width so every device reads the same, never enlarging roomy ones); 1..5 pick
 *  a fixed value from [UI_SCALES]. */
fun uiScaleFactor(index: Int, screenWidthDp: Int): Float =
    if (index <= 0) (screenWidthDp / 1200f).coerceIn(0.6f, 1.0f)
    else UI_SCALES[(index - 1).coerceIn(0, UI_SCALES.size - 1)]

/** Screen edge margin steps (config.edgeMargin 0..5): share of the screen kept
 *  free on every side. TVs that overscan crop a percentage of the picture, so
 *  the margin is a percentage too: left/right of the width, top/bottom of the
 *  height. */
val EDGE_MARGINS = listOf(0f, 0.01f, 0.02f, 0.03f, 0.04f, 0.05f)

/** Padding that keeps UI inside the part of the screen the TV actually shows.
 *  Reads the (scaled) Configuration, so it matches the current [ScaledUi]. */
@Composable
fun edgeMarginPadding(index: Int): androidx.compose.foundation.layout.PaddingValues {
    val share = EDGE_MARGINS[index.coerceIn(0, EDGE_MARGINS.size - 1)]
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val h = (cfg.screenWidthDp * share).dp
    val v = (cfg.screenHeightDp * share).dp
    return androidx.compose.foundation.layout.PaddingValues(horizontal = h, vertical = v)
}

/** Global text boost (sp only, not dp): 1 = off. Raise to enlarge every label
 *  without touching icons or layout. */
const val FONT_BOOST = 1f

/** Renders [content] at [scale]× the device density — one knob shrinks/grows
 *  every dp and sp uniformly (icons, text, settings, wizard). Also rescales the
 *  Configuration so width-derived layout (dock/grid columns) stays correct. */
@Composable
fun ScaledUi(scale: Float, content: @Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalDensity.current
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val scaledCfg = remember(cfg, scale) {
        android.content.res.Configuration(cfg).apply {
            screenWidthDp = (cfg.screenWidthDp / scale).toInt()
            screenHeightDp = (cfg.screenHeightDp / scale).toInt()
            smallestScreenWidthDp = (cfg.smallestScreenWidthDp / scale).toInt()
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides
            androidx.compose.ui.unit.Density(base.density * scale, base.fontScale * FONT_BOOST),
        androidx.compose.ui.platform.LocalConfiguration provides scaledCfg,
    ) { content() }
}
// compositionLocalOf (not static): roundness changes at runtime and must
// recompose every reader, including those inside subcompositions like the
// dock's BoxWithConstraints (its 2nd-row peek) — static wouldn't reach them.
val LocalCornerRadius = androidx.compose.runtime.compositionLocalOf { 10.dp }

/**
 * How many full-size cards fit in [available] width, and the spacing to use.
 * Icons NEVER shrink: if the requested gap doesn't fit, the gap is squeezed
 * instead so every icon keeps its exact size.
 */
fun fitRow(available: Dp, cardWidth: Dp, gap: Dp): Pair<Int, Dp> {
    val cols = (((available + gap) / (cardWidth + gap)).toInt()).coerceAtLeast(1)
    val leftover = available - cardWidth * cols
    val used = if (cols > 1 && leftover > 0.dp) {
        val spread = leftover / (cols - 1)
        if (spread < gap) spread else gap
    } else 0.dp
    return cols to used
}
