package com.conreo.couchytv.ui.home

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
import com.conreo.couchytv.ui.AppCard
import com.conreo.couchytv.ui.SmoothCornerShape
import com.conreo.couchytv.ui.dimens.LocalCornerRadius
import com.conreo.couchytv.ui.dimens.dockPanelRadius
import com.conreo.couchytv.ui.dimens.fitRow

/* ----- dock: floating glass panel with one row; Down = full grid over blurred bg ----- */

private val DockPanelPadding = 18.dp

/** Icons per dock row and the gap between them, for a content area [contentWidth] wide. */
internal fun dockRow(contentWidth: Dp, cardWidth: Dp, gap: Dp): Pair<Int, Dp> =
    fitRow(contentWidth - 80.dp - DockPanelPadding * 2, cardWidth, gap)

@Composable
internal fun DockArea(
    modifier: Modifier,
    apps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    movePkg: String?,
    moveFocus: FocusRequester,
    contentWidth: Dp,
    cardWidth: Dp,
    gap: Dp,
    intro: Boolean,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    val dockFocus = remember { FocusRequester() }
    val gridFocus = remember { FocusRequester() }
    // Back closes the open grid (returns to the dock); when closed it falls
    // through to the activity's no-op, so Back never exits the home screen.
    BackHandler(enabled = expanded) { onExpandChange(false) }
    // Which dock column the user pressed Down from, so the grid opens focused on
    // that column of the 2nd row — pressing Down moves down, not back to icon #1.
    var expandFromCol by remember { mutableIntStateOf(0) }
    // Not gated on `intro`: the dock is composed (near-invisible) before the
    // entrance, so focusing it now moves the one-time cost of the first focus
    // (tv-material scale/glow/border setup, ~170ms cold on a Chromecast HD)
    // into the pre-intro pause instead of the first animation frame.
    LaunchedEffect(expanded) {
        // Claim focus over the first few frames (not after a delay): otherwise the
        // focus, briefly orphaned when the old row's node leaves, snaps to the first
        // focusable — the status-bar VPN icon — and flashes selected before we grab it.
        val target = if (expanded) gridFocus else dockFocus
        repeat(4) {
            withFrameNanos {}
            runCatching { target.requestFocus() }
        }
    }

    // Size + spacing define how many icons the dock holds; the SAME count
    // becomes the grid's columns when unfolded, and both states are centered
    // with the same column math — so icons never shift horizontally.
    Box(modifier) {
        val (cols, gapUsed) = dockRow(contentWidth, cardWidth, gap)
        val cardHeight = cardWidth * 9f / 16f
        val rows = apps.chunked(cols)
        // The grid opens focused on row 0, same column as the dock icon we came
        // from (row 0 is those same icons) — focus stays put, it doesn't jump down.
        val targetRow = 0
        val targetCol = expandFromCol.coerceIn(0, (rows.getOrNull(targetRow)?.size ?: 1) - 1)
        // Fixed block width shared by every row: complete rows are centered,
        // and a partial LAST row stays left-aligned with the columns above.
        val blockWidth = cardWidth * cols + gapUsed * (cols - 1)
        val peekH = cardHeight * 0.22f
        // Distance between the grid's row-0 spot (top, 24dp pad) and the dock's
        // row-0 spot (bottom): the grid slides straight out of / back into the
        // dock icons, so the same icons read as one set rising and sinking.
        val dockRowTopPx = with(LocalDensity.current) { (peekH + cardHeight + 52.dp).toPx() }
        val dockRise = { fullHeight: Int -> (fullHeight - dockRowTopPx).toInt().coerceAtLeast(0) }
        // Row spacing morphs from a wide "dock" gap down to the tight grid gap as
        // it opens (rows start far apart, like the dock, then draw together), and
        // back out on close.
        // Launch entrance. The dock is composed — and drawn once, near-invisible
        // (see introFade) — from the very first frame, so building the cards,
        // uploading textures and compiling GPU shaders all happen during the
        // pre-intro pause instead of stalling the first animation frames.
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
            // Glass panel + row-0 icons, DISSOCIATED so they animate apart: the
            // frosted panel slides DOWN and fades out; the icons fade and drift
            // UP (toward the grid), while the grid rises them into position.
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
            // Teaser: the tops of the 2nd row's cards peeking at the bottom edge.
            // Fades in in SYNC with the dock icons (same delay), so the peek never
            // appears before row 0 on collapse.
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
            // The grid slides straight out of the dock (row 0 aligned with the
            // dock icons) and sinks back into it — one continuous set of icons,
            // ease-in-out (S-curve). Fades in fast so it covers the dock row
            // cleanly instead of double-exposing.
            enter = fadeIn(tween(150)) +
                slideInVertically(tween(340, easing = FastOutSlowInEasing), dockRise),
            // Closing: sink back into the dock (S-curve) and only fade out at the
            // very end, so the grid stays solid the whole way down.
            exit = fadeOut(tween(120, delayMillis = 240)) +
                slideOutVertically(tween(340, easing = FastOutSlowInEasing), dockRise),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Panel is gone; ALL icons over the blurred wallpaper, same column
            // count and same centering as the dock. Up from row 0 returns.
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
                                        // No Up handler: Up from row 0 falls through to
                                        // the status bar. The grid closes with Back.
                                        modifier = when {
                                            moving -> Modifier.focusRequester(moveFocus)
                                            r == targetRow && c == targetCol -> Modifier.focusRequester(gridFocus)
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

/**
 * The dock's frosted-glass panel with its row-0 icons — DISSOCIATED so they
 * animate independently on expand: the frosted background slides DOWN and fades
 * out fast, while the icons fade and drift UP as the grid rises them into place.
 * Kept in its own (non-Column) composable so AnimatedVisibility resolves to the
 * plain overload, and so LocalCornerRadius updates the corners live.
 */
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
        // Frosted background — its exit is the exact mirror of its enter: rises
        // up + fades in on close, sinks down + fades out on open (same 300ms fade
        // / 500ms S-curve slide, just reversed).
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
        // Icons — on OPEN they vanish almost instantly (the rising grid takes
        // over); on CLOSE they wait for the grid to sink back before fading in.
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

/**
 * One second-row peek strip: the top slice of a card. It's its OWN composable
 * (not inline) so reading LocalCornerRadius here gives it an independent
 * recomposition scope — roundness changes update it live, exactly like AppCard.
 */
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
                // full card height, parent clips to peekH → only the top slice shows.
                modifier = Modifier.width(cardWidth).height(cardHeight),
            )
        }
    }
}
