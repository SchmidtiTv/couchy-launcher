package com.conreo.couchytv.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.LAYOUT_GRID
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.Section
import com.conreo.couchytv.ui.dimens.fitRow
import kotlin.math.hypot

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CarouselSection(
    catApps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    movePkg: String?,
    moveFocus: FocusRequester,
    metrics: HomeMetrics,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    val (cardWidth, gap) = metrics
    val state = rememberLazyListState()
    val padPx = with(LocalDensity.current) { 44.dp.toPx() }
    val pivotSpec = rememberPivotSpec(padPx)
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides pivotSpec
    ) {
        LazyRow(
            state = state,
            contentPadding = PaddingValues(horizontal = 44.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            items(catApps.size, key = { catApps[it].pkg }) { i ->
                val app = catApps[i]
                val moving = app.pkg == movePkg
                AppCard(
                    app = app,
                    isMoving = moving,
                    isHidden = app.pkg in config.hidden,
                    accent = accent,
                    cardWidth = cardWidth,
                    showLabel = config.showAppLabels,
                    modifier = if (moving) Modifier.focusRequester(moveFocus) else Modifier,
                    onLaunch = { onLaunch(app) },
                    onLongPress = { onMenu(app) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun rememberPivotSpec(pivotPx: Float): BringIntoViewSpec = remember(pivotPx) {
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
            offset - pivotPx
    }
}

private val GridMargin = 44.dp

internal fun gridColumns(contentWidth: Dp, cardWidth: Dp, gap: Dp): Int =
    fitRow(contentWidth - GridMargin * 2, cardWidth, gap).first

@Composable
internal fun GridSection(
    catApps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    movePkg: String?,
    moveFocus: FocusRequester,
    metrics: HomeMetrics,
    intro: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = GridMargin, vertical = 8.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        val (cardWidth, gap, contentWidth) = metrics
        val width = contentWidth - GridMargin * 2
        val cols = metrics.gridCols
        val gapUsed = if (cols > 1) (width - cardWidth * cols) / (cols - 1) else 0.dp
        val blockWidth = cardWidth * cols + gapUsed * (cols - 1)
        val rows = catApps.chunked(cols)
        val centerR = (rows.size - 1) / 2f
        val centerC = (cols - 1) / 2f
        val maxDist = hypot(centerC.toDouble(), centerR.toDouble())
            .toFloat().coerceAtLeast(1f)
        Column(
            Modifier.width(blockWidth),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            rows.forEachIndexed { r, rowApps ->
                Row(horizontalArrangement = Arrangement.spacedBy(gapUsed)) {
                    rowApps.forEachIndexed { c, app ->
                        val moving = app.pkg == movePkg
                        val dist = hypot((c - centerC).toDouble(), (r - centerR).toDouble()).toFloat()
                        val bloom by animateFloatAsState(
                            targetValue = if (intro) 1f else 0f,
                            animationSpec = tween(
                                durationMillis = 300,
                                delayMillis = (dist / maxDist * 240f).toInt(),
                                easing = FastOutSlowInEasing,
                            ),
                            label = "bloom",
                        )
                        AppCard(
                            app = app,
                            isMoving = moving,
                            isHidden = app.pkg in config.hidden,
                            accent = accent,
                            cardWidth = cardWidth,
                            showLabel = config.showAppLabels,
                            modifier = (if (moving) Modifier.focusRequester(moveFocus) else Modifier)
                                .graphicsLayer {
                                    alpha = bloom
                                    val s = 0.8f + 0.2f * bloom
                                    scaleX = s
                                    scaleY = s
                                },
                            onLaunch = { onLaunch(app) },
                            onLongPress = { onMenu(app) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun SectionList(
    sections: List<Section>,
    config: LauncherConfig,
    accent: Color,
    movePkg: String?,
    moveFocus: FocusRequester,
    metrics: HomeMetrics,
    intro: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    val density = LocalDensity.current
    val cardHeightPx = with(density) { metrics.cardHeight.toPx() }
    val peekPx = cardHeightPx * 0.15f
    val labelPx = with(density) {
        if (config.showCategoryNames) 34.dp.toPx() else 0f
    }
    val pivotPx = peekPx + labelPx
    val vPivot = rememberPivotSpec(pivotPx)
    val fadePx = peekPx
    val fadeBrush = remember(fadePx) {
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black),
            startY = 0f,
            endY = fadePx,
        )
    }
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides vPivot
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .focusRestorer()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
                },
            contentPadding = PaddingValues(
                top = with(density) { pivotPx.toDp() },
                bottom = with(density) { peekPx.toDp() } + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(sections.size, key = { sections[it].first.id }) { rowIndex ->
                val (cat, catApps) = sections[rowIndex]
                val isGrid = config.layout == LAYOUT_GRID
                val rowEnter by animateFloatAsState(
                    targetValue = if (intro) 1f else 0f,
                    animationSpec = tween(500, easing = LinearOutSlowInEasing),
                    label = "rowEnter",
                )
                val labelAlpha by animateFloatAsState(
                    targetValue = if (intro) 1f else 0f,
                    animationSpec = tween(280, delayMillis = 320),
                    label = "labelFade",
                )
                val slideDir = if (rowIndex % 2 == 0) 1f else -1f
                Column(
                    modifier = if (!isGrid) Modifier.graphicsLayer {
                        translationX = (1f - rowEnter) * slideDir * size.width
                        alpha = rowEnter
                    } else Modifier
                ) {
                    if (config.showCategoryNames) {
                        Text(
                            text = cat.name.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.6f),
                            letterSpacing = 1.5.sp,
                            modifier = Modifier
                                .graphicsLayer { alpha = labelAlpha }
                                .padding(start = 44.dp, bottom = 10.dp),
                        )
                    }
                    if (isGrid) {
                        GridSection(
                            catApps, config, accent, movePkg, moveFocus,
                            metrics, intro,
                            onLaunch = onLaunch,
                            onMenu = onMenu,
                        )
                    } else {
                        CarouselSection(
                            catApps, config, accent, movePkg, moveFocus,
                            metrics,
                            onLaunch = onLaunch,
                            onMenu = onMenu,
                        )
                    }
                }
            }
        }
    }
}
