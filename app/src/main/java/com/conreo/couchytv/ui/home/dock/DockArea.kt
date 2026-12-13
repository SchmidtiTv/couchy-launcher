package com.conreo.couchytv.ui.home.dock

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.ui.dimens.LocalCornerRadius
import com.conreo.couchytv.ui.dimens.dockPanelRadius
import com.conreo.couchytv.ui.home.card.AppCard
import com.conreo.couchytv.ui.home.layout.DockPanelPadding
import com.conreo.couchytv.ui.home.layout.HomeMetrics
import com.conreo.couchytv.ui.home.layout.dockRow
import com.conreo.couchytv.ui.home.layout.introFade
import com.conreo.couchytv.ui.theme.SmoothCornerShape

@Composable
internal fun DockArea(
    modifier: Modifier,
    apps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    movePkg: String?,
    moveFocus: FocusRequester,
    metrics: HomeMetrics,
    intro: Boolean,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    val dockFocus = remember { FocusRequester() }
    val gridFocus = remember { FocusRequester() }
    BackHandler(enabled = expanded) { onExpandChange(false) }
    var expandFromCol by remember { mutableIntStateOf(0) }
    LaunchedEffect(expanded) {
        val target = if (expanded) gridFocus else dockFocus
        repeat(4) {
            withFrameNanos {}
            runCatching { target.requestFocus() }
        }
    }

    Box(modifier) {
        val (cardWidth, gap, contentWidth) = metrics
        val (cols, gapUsed) = dockRow(contentWidth, cardWidth, gap)
        val cardHeight = metrics.cardHeight
        val rows = apps.chunked(cols)
        val targetCol = expandFromCol.coerceIn(0, (rows.firstOrNull()?.size ?: 1) - 1)
        val blockWidth = cardWidth * cols + gapUsed * (cols - 1)
        val peekH = cardHeight * 0.22f
        val dockRowTopPx = with(LocalDensity.current) { (peekH + cardHeight + 52.dp).toPx() }
        val dockRise = { fullHeight: Int -> (fullHeight - dockRowTopPx).toInt().coerceAtLeast(0) }
        val panelIntro by animateFloatAsState(
            targetValue = if (intro) 1f else 0f,
            animationSpec = tween(340, easing = FastOutSlowInEasing),
            label = "panelIntro",
        )
        val iconsIntro by animateFloatAsState(
            targetValue = if (intro) 1f else 0f,
            animationSpec = tween(200, delayMillis = 220),
            label = "iconsIntro",
        )
        val rowGap by animateDpAsState(
            targetValue = if (expanded) gap else gap + cardHeight * 0.35f,
            animationSpec = tween(340, easing = FastOutSlowInEasing),
            label = "rowGap",
        )

        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                DockGlassPanel(
                    visible = !expanded,
                    panelIntro = { panelIntro },
                    iconsIntro = { iconsIntro },
                    rowApps = rows.firstOrNull().orEmpty(),
                    config = config,
                    accent = accent,
                    movePkg = movePkg,
                    moveFocus = moveFocus,
                    dockFocus = dockFocus,
                    cardWidth = cardWidth,
                    gapUsed = gapUsed,
                    innerPadding = DockPanelPadding,
                    onExpandFrom = { i -> expandFromCol = i; onExpandChange(true) },
                    onLaunch = onLaunch,
                    onMenu = onMenu,
                )
            }
            AnimatedVisibility(
                visible = !expanded && rows.size > 1,
                enter = fadeIn(tween(200, delayMillis = 220)),
                exit = fadeOut(tween(200)),
            ) {
                Box(
                    Modifier.fillMaxWidth().introFade({ iconsIntro }),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gapUsed)) {
                        rows.getOrNull(1).orEmpty().forEach { app ->
                            PeekStrip(app, cardWidth, cardHeight, peekH)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(150)) +
                slideInVertically(tween(340, easing = FastOutSlowInEasing), dockRise),
            exit = fadeOut(tween(120, delayMillis = 240)) +
                slideOutVertically(tween(340, easing = FastOutSlowInEasing), dockRise),
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(rowGap),
            ) {
                items(rows.size, key = { rows.getOrNull(it)?.firstOrNull()?.pkg ?: "row$it" }) { r ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.width(blockWidth)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(gapUsed)) {
                                rows[r].forEachIndexed { c, app ->
                                    val moving = app.pkg == movePkg
                                    AppCard(
                                        app = app,
                                        isMoving = moving,
                                        isHidden = app.pkg in config.hidden,
                                        accent = accent,
                                        cardWidth = cardWidth,
                                        showLabel = config.showAppLabels,
                                        modifier = when {
                                            moving -> Modifier.focusRequester(moveFocus)
                                            r == 0 && c == targetCol -> Modifier.focusRequester(gridFocus)
                                            else -> Modifier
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
        }
    }
}

@Composable
private fun DockGlassPanel(
    visible: Boolean,
    panelIntro: () -> Float,
    iconsIntro: () -> Float,
    rowApps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    movePkg: String?,
    moveFocus: FocusRequester,
    dockFocus: FocusRequester,
    cardWidth: Dp,
    gapUsed: Dp,
    innerPadding: Dp,
    onExpandFrom: (Int) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    Box(contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(300)) +
                slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it },
            exit = fadeOut(tween(300)) +
                slideOutVertically(tween(340, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.matchParentSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .introFade(panelIntro, slideUp = true)
                    .clip(SmoothCornerShape(dockPanelRadius(LocalCornerRadius.current)))
                    .background(Color(0xB3121418))
                    .background(Color.White.copy(alpha = 0.06f))
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200, delayMillis = 220)),
            exit = fadeOut(tween(90)),
        ) {
            Row(
                Modifier.introFade(iconsIntro).padding(innerPadding),
                horizontalArrangement = Arrangement.spacedBy(gapUsed),
            ) {
                rowApps.forEachIndexed { i, app ->
                    val moving = app.pkg == movePkg
                    AppCard(
                        app = app,
                        isMoving = moving,
                        isHidden = app.pkg in config.hidden,
                        accent = accent,
                        cardWidth = cardWidth,
                        showLabel = config.showAppLabels,
                        modifier = (when {
                            moving -> Modifier.focusRequester(moveFocus)
                            i == 0 -> Modifier.focusRequester(dockFocus)
                            else -> Modifier
                        }).onPreviewKeyEvent { e ->
                            if (movePkg == null &&
                                e.type == KeyEventType.KeyDown &&
                                e.key == Key.DirectionDown
                            ) { onExpandFrom(i); true } else false
                        },
                        onLaunch = { onLaunch(app) },
                        onLongPress = { onMenu(app) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PeekStrip(app: AppEntry, cardWidth: Dp, cardHeight: Dp, peekH: Dp) {
    val corner = LocalCornerRadius.current
    Box(
        Modifier
            .width(cardWidth)
            .height(peekH)
            .clip(RoundedCornerShape(topStart = corner, topEnd = corner))
            .background(app.tile),
    ) {
        if (app.banner != null) {
            Image(
                bitmap = app.banner,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.width(cardWidth).height(cardHeight),
            )
        }
    }
}
