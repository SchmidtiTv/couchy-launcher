package com.conreo.couchytv.ui.home.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.ui.dimens.CORNER_RADII
import com.conreo.couchytv.ui.dimens.GAP_SIZES
import com.conreo.couchytv.ui.dimens.ICON_SIZES
import com.conreo.couchytv.ui.dimens.edgeMargin
import com.conreo.couchytv.ui.dimens.fitRow
import com.conreo.couchytv.ui.dimens.scaledWidthDp

@Immutable
internal data class HomeMetrics(val cardWidth: Dp, val gap: Dp, val contentWidth: Dp, val corner: Dp) {
    val cardHeight: Dp = cardWidth * 9f / 16f
    val gridCols: Int = gridColumns(contentWidth, cardWidth, gap)
    val dockCols: Int = dockRow(contentWidth, cardWidth, gap).first
}

@Composable
internal fun homeMetrics(config: LauncherConfig, uiScale: Float): HomeMetrics {
    val screenWidth = scaledWidthDp(LocalConfiguration.current.screenWidthDp, uiScale)
    return HomeMetrics(
        cardWidth = ICON_SIZES[config.iconScale.coerceIn(0, ICON_SIZES.size - 1)],
        gap = GAP_SIZES[config.spacing.coerceIn(0, GAP_SIZES.size - 1)],
        contentWidth = screenWidth.dp - edgeMargin(config.edgeMargin, screenWidth) * 2,
        corner = CORNER_RADII[config.cornerRadius.coerceIn(0, CORNER_RADII.size - 1)],
    )
}

internal val GridMargin = 44.dp

internal val DockPanelPadding = 18.dp

internal fun gridColumns(contentWidth: Dp, cardWidth: Dp, gap: Dp): Int =
    fitRow(contentWidth - GridMargin * 2, cardWidth, gap).first

internal fun dockRow(contentWidth: Dp, cardWidth: Dp, gap: Dp): Pair<Int, Dp> =
    fitRow(contentWidth - 80.dp - DockPanelPadding * 2, cardWidth, gap)
