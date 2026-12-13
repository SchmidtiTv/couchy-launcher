package com.conreo.couchytv.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppArrangement
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LAYOUT_DOCK
import com.conreo.couchytv.data.hasVideoWallpaper
import com.conreo.couchytv.data.withHiddenToggled
import com.conreo.couchytv.ui.dimens.LocalCornerRadius
import com.conreo.couchytv.ui.dimens.ScaledUi
import com.conreo.couchytv.ui.dimens.edgeMargin
import com.conreo.couchytv.ui.dimens.edgeMarginPadding
import com.conreo.couchytv.ui.dimens.uiScaleFactor
import com.conreo.couchytv.ui.dimens.windowWidthDp
import com.conreo.couchytv.ui.home.dock.DockArea
import com.conreo.couchytv.ui.home.layout.awaitFrames
import com.conreo.couchytv.ui.home.layout.homeMetrics
import com.conreo.couchytv.ui.home.menu.AppContextMenu
import com.conreo.couchytv.ui.home.sections.SectionList
import com.conreo.couchytv.ui.home.statusbar.StatusBar
import com.conreo.couchytv.ui.home.statusbar.StatusBarSlot
import com.conreo.couchytv.ui.home.statusbar.rememberClock
import com.conreo.couchytv.ui.settings.SettingsSheet
import com.conreo.couchytv.ui.setup.FirstRunSetup
import com.conreo.couchytv.ui.theme.ACCENTS
import com.conreo.couchytv.ui.theme.LiteTvTheme
import com.conreo.couchytv.ui.wallpaper.Wallpaper
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LauncherApp(rescanTick: Int) {
    val context = LocalContext.current
    val store = remember { ConfigStore(context.applicationContext) }
    val scope = rememberCoroutineScope()

    val loadedState = rememberLauncherState(store)
    val scannedApps = rememberInstalledApps(rescanTick)
    val state = loadedState ?: return LoadingScreen()
    val config = state.config
    val activeProfileId = state.activeProfileId

    val uiScale = uiScaleFactor(config.uiScale, windowWidthDp())

    SystemEffects(language = config.language, transparentWindow = config.hasVideoWallpaper)

    if (!config.setupDone) return FirstRunSetup(store, uiScale)

    val apps = scannedApps ?: return LoadingScreen()
    val net = rememberNetStatus()

    val clock = rememberClock(config.h24, config.dateFormat)

    StoreHousekeeping(store, apps, activeProfileId)

    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    val moveMode = rememberMoveMode()
    var showSettings by remember { mutableStateOf(false) }
    var wallpaperReloads by remember { mutableIntStateOf(0) }

    val arrangement = remember(apps, config) { AppArrangement(config, apps) }
    val accent = ACCENTS[config.accent.coerceIn(0, ACCENTS.size - 1)]

    val metrics = homeMetrics(config, uiScale)

    var dockExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(config.layout) { if (config.layout != LAYOUT_DOCK) dockExpanded = false }
    LaunchedEffect(activeProfileId) {
        menuFor = null
        moveMode.stop()
        dockExpanded = false
    }

    val launchApp = { app: AppEntry -> if (!moveMode.isActive) Actions.launchApp(context, app.pkg) }
    val openMenu = { app: AppEntry -> if (!moveMode.isActive) menuFor = app }
    LaunchedEffect(arrangement, moveMode.pkg) {
        if (moveMode.isActive) runCatching { moveMode.focus.requestFocus() }
    }

    Box(Modifier.fillMaxSize()) {
    ScaledUi(uiScale) {
    CompositionLocalProvider(LocalCornerRadius provides metrics.corner) {
    LiteTvTheme(accent = accent) {
        Box(
            Modifier
                .fillMaxSize()
                .launcherKeys(moveMode, onMenuKey = { showSettings = true }) { pkg, dx, dy ->
                    val edit = arrangement.move(pkg, dx, dy, metrics.gridCols, metrics.dockCols)
                    if (edit != null) scope.launch { store.update(transform = edit) }
                }
        ) {
            Wallpaper(store, config, online = net.connected, dimmed = dockExpanded, reloads = wallpaperReloads)

            var introShown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(450.milliseconds); introShown = true }
            val introTop by animateFloatAsState(
                targetValue = if (introShown) 1f else 0f,
                animationSpec = tween(340, easing = FastOutSlowInEasing),
                label = "introTop",
            )

            val activeProfile = state.profiles?.entries?.find { it.id == activeProfileId }
            val pillAlpha by animateFloatAsState(
                targetValue = if (showSettings) 0f else 1f,
                animationSpec = tween(200),
                label = "pillAlpha",
            )

            Column(Modifier.fillMaxSize().padding(edgeMarginPadding(config.edgeMargin))) {
                StatusBarSlot(alwaysShown = config.showStatusBar, intro = { introTop }) {
                    // The settings sheet shows the same content as its header, so the pill fades out underneath it.
                    Box(Modifier.graphicsLayer { alpha = pillAlpha }) {
                        StatusBar(
                            time = clock.time,
                            date = clock.date,
                            profile = activeProfile,
                            glass = config.statusBarGlass,
                            cornerIndex = config.statusBarCorner,
                            onClick = { showSettings = true },
                        )
                    }
                }
                when (config.layout) {
                    LAYOUT_DOCK -> DockArea(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        apps = arrangement.dock,
                        config = config,
                        accent = accent,
                        movePkg = moveMode.pkg,
                        moveFocus = moveMode.focus,
                        metrics = metrics,
                        intro = introShown,
                        expanded = dockExpanded,
                        onExpandChange = { dockExpanded = it },
                        onLaunch = launchApp,
                        onMenu = openMenu,
                    )
                    else -> SectionList(
                        sections = arrangement.sections,
                        config = config,
                        accent = accent,
                        movePkg = moveMode.pkg,
                        moveFocus = moveMode.focus,
                        metrics = metrics,
                        intro = introShown,
                        onLaunch = launchApp,
                        onMenu = openMenu,
                    )
                }
            }

            menuFor?.let { app ->
                AppContextMenu(
                    app = app,
                    isHidden = app.pkg in config.hidden,
                    onDismiss = { menuFor = null },
                    onOpen = { menuFor = null; Actions.launchApp(context, app.pkg) },
                    onMove = { menuFor = null; moveMode.start(app.pkg) },
                    onToggleHide = {
                        menuFor = null
                        scope.launch { store.update { it.withHiddenToggled(app.pkg) } }
                    },
                    onAppInfo = { menuFor = null; Actions.openAppInfo(context, app.pkg) },
                    onClose = { menuFor = null; Actions.close(context, app.pkg) },
                    onUninstall = { menuFor = null; Actions.uninstall(context, app.pkg) },
                )
            }

            if (showSettings) {
                SettingsSheet(
                    config = config,
                    activeProfileId = activeProfileId,
                    apps = apps,
                    store = store,
                    onDismiss = { showSettings = false },
                    onWallpaperChanged = { wallpaperReloads++ },
                    onRerunWizard = {
                        showSettings = false
                        scope.launch { store.update { it.copy(setupDone = false) } }
                    },
                    time = clock.time,
                    date = clock.date,
                    profile = activeProfile,
                )
            }
        }
    }
    }
    }
    var booted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { awaitFrames(2); booted = true }
    AnimatedVisibility(
        visible = !booted,
        enter = EnterTransition.None,
        exit = fadeOut(tween(500)),
        modifier = Modifier.fillMaxSize(),
    ) { LoadingScreen() }
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        Modifier.fillMaxSize().background(Color(0xFF101216)),
        contentAlignment = Alignment.Center,
    ) {
        val transition = rememberInfiniteTransition(label = "load")
        val scale by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                tween(950, easing = FastOutSlowInEasing),
                RepeatMode.Reverse,
            ),
            label = "pulse",
        )
        Image(
            painter = painterResource(R.drawable.ic_couch),
            contentDescription = null,
            modifier = Modifier
                .size(88.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }
}
