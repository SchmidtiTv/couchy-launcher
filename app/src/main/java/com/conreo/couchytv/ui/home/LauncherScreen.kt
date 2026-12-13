package com.conreo.couchytv.ui.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.MainActivity
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppArrangement
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.AppRepository
import com.conreo.couchytv.data.BuiltinAerials
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.DATE_FORMATS
import com.conreo.couchytv.data.LAYOUT_DOCK
import com.conreo.couchytv.data.LAYOUT_GRID
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.LauncherState
import com.conreo.couchytv.data.NetStatus
import com.conreo.couchytv.data.networkStatusFlow
import com.conreo.couchytv.ui.dimens.CORNER_RADII
import com.conreo.couchytv.ui.dimens.GAP_SIZES
import com.conreo.couchytv.ui.dimens.ICON_SIZES
import com.conreo.couchytv.ui.dimens.LocalCornerRadius
import com.conreo.couchytv.ui.dimens.ScaledUi
import com.conreo.couchytv.ui.dimens.edgeMargin
import com.conreo.couchytv.ui.dimens.edgeMarginPadding
import com.conreo.couchytv.ui.dimens.scaledWidthDp
import com.conreo.couchytv.ui.dimens.uiScaleFactor
import com.conreo.couchytv.ui.settings.SettingsSheet
import com.conreo.couchytv.ui.setup.SetupWizard
import com.conreo.couchytv.ui.theme.ACCENTS
import com.conreo.couchytv.ui.theme.LiteTvTheme
import com.conreo.couchytv.ui.theme.brush
import com.conreo.couchytv.ui.wallpaper.WallpaperBackground
import com.conreo.couchytv.ui.wallpaper.photoWallpaper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun LauncherApp(rescanTick: Int) {
    val context = LocalContext.current
    val store = remember { ConfigStore(context.applicationContext) }
    val scope = rememberCoroutineScope()

    val stateOrNull by produceState<LauncherState?>(initialValue = null) {
        store.state.collect { value = it }
    }
    val appsOrNull by produceState(initialValue = AppRepository.memoryCache, rescanTick) {
        value = withContext(Dispatchers.Default) { AppRepository.scan(context.applicationContext) }
    }
    val state = stateOrNull ?: run {
        LoadingScreen()
        return
    }
    val config = state.config
    val activeProfileId = state.activeProfileId

    val uiScale = uiScaleFactor(
        config.uiScale,
        LocalConfiguration.current.screenWidthDp,
    )

    val activity = remember(context) { context.findActivity() }
    LaunchedEffect(config.language) {
        if (MainActivity.currentLocalePref(context) != config.language) {
            MainActivity.persistLocale(context, config.language)
            activity?.recreate()
        }
    }
    val videoWallpaper = config.useBuiltinAerials ||
        (config.useVideoWallpaper && config.videoUri.isNotEmpty())
    LaunchedEffect(activity, videoWallpaper) {
        activity?.window?.setBackgroundDrawable(
            if (videoWallpaper) null
            else ColorDrawable(Color.Black.toArgb())
        )
    }

    if (!config.setupDone) {
        ScaledUi(uiScale) {
            LiteTvTheme(accent = ACCENTS[0]) {
                SetupWizard(
                    onDone = {
                        scope.launch { store.update { it.copy(setupDone = true) } }
                    },
                    onVpnChosen = { pkg ->
                        scope.launch {
                            store.update {
                                if (pkg == null) it.copy(showVpnButton = false, vpnApp = "")
                                else it.copy(showVpnButton = true, vpnApp = pkg)
                            }
                        }
                    },
                )
            }
        }
        return
    }

    val apps = appsOrNull ?: run {
        LoadingScreen()
        return
    }
    val net by remember { networkStatusFlow(context).flowOn(Dispatchers.IO) }
        .collectAsStateWithLifecycle(initialValue = NetStatus())

    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locale = ConfigurationCompat
        .getLocales(LocalConfiguration.current)
        .get(0) ?: Locale.getDefault()
    val time = minuteText(if (config.h24) "HH:mm" else "h:mm a", locale, resumeTick)
    val date = minuteText(DATE_FORMATS.getOrElse(config.dateFormat) { "" }, locale, resumeTick)

    LaunchedEffect(Unit) {
        delay(10.seconds)
        runCatching { store.collectUnusedPhotos() }
    }

    LaunchedEffect(apps, activeProfileId) {
        if (apps.isEmpty()) return@LaunchedEffect
        val installed = apps.map { it.pkg }.toSet()
        store.updateUnlessProfileSwitched(activeProfileId) { it.withNewApps(installed) }
    }

    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    val moveMode = rememberMoveMode()
    var showSettings by remember { mutableStateOf(false) }
    var wallpaperVersion by remember { mutableIntStateOf(0) }

    val arrangement = remember(apps, config) { AppArrangement(config, apps) }
    val accent = ACCENTS[config.accent.coerceIn(0, ACCENTS.size - 1)]

    val cardWidth: Dp = ICON_SIZES[config.iconScale.coerceIn(0, ICON_SIZES.size - 1)]
    val gap: Dp = GAP_SIZES[config.spacing.coerceIn(0, GAP_SIZES.size - 1)]

    val screenW = scaledWidthDp(LocalConfiguration.current.screenWidthDp, uiScale)
    val contentWidth: Dp = screenW.dp - edgeMargin(config.edgeMargin, screenW) * 2
    val gridCols = gridColumns(contentWidth, cardWidth, gap)
    val dockCols = dockRow(contentWidth, cardWidth, gap).first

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

    val (wallpaperSharp, wallpaperBlurred) = photoWallpaper(
        store, config.useCustomWallpaper, config.photoId, wallpaperVersion,
    )
    val aerialWallpaper by produceState<String?>(
        initialValue = null,
        config.useBuiltinAerials, config.builtinSource, wallpaperVersion,
    ) {
        if (!config.useBuiltinAerials) {
            value = null
            return@produceState
        }
        val aerials = withContext(Dispatchers.IO) {
            BuiltinAerials.load(context, config.builtinSource)
        }
        if (aerials.isEmpty()) return@produceState
        val current = value
        var next = aerials.random()
        if (aerials.size > 1) while (next == current) next = aerials.random()
        value = next
        delay(10.minutes)
        wallpaperVersion++
    }

    var aerialError by remember { mutableStateOf(false) }
    LaunchedEffect(aerialError, net.connected) {
        if (!aerialError) return@LaunchedEffect
        delay(if (net.connected) 2.5.seconds else 6.seconds)
        aerialError = false
        wallpaperVersion++
    }

    val corner: Dp = CORNER_RADII[config.cornerRadius.coerceIn(0, CORNER_RADII.size - 1)]
    Box(Modifier.fillMaxSize()) {
    ScaledUi(uiScale) {
    CompositionLocalProvider(LocalCornerRadius provides corner) {
    LiteTvTheme(accent = accent) {
        Box(
            Modifier
                .fillMaxSize()
                .launcherKeys(moveMode, onMenuKey = { showSettings = true }) { pkg, dx, dy ->
                    val edit = arrangement.move(pkg, dx, dy, gridCols, dockCols)
                    if (edit != null) scope.launch { store.update(transform = edit) }
                }
        ) {
            WallpaperBackground(
                config = config,
                aerial = aerialWallpaper,
                online = net.connected,
                aerialFailed = aerialError,
                sharp = wallpaperSharp,
                blurred = wallpaperBlurred,
                dimmed = dockExpanded,
                onAerialEnded = { wallpaperVersion++ },
                onAerialError = { aerialError = true },
            )

            var introShown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(450.milliseconds); introShown = true }
            val introTop by animateFloatAsState(
                targetValue = if (introShown) 1f else 0f,
                animationSpec = tween(340, easing = FastOutSlowInEasing),
                label = "introTop",
            )

            Column(Modifier.fillMaxSize().padding(edgeMarginPadding(config.edgeMargin))) {
                var statusBarFocused by remember { mutableStateOf(false) }
                val statusBarShown = config.showStatusBar || statusBarFocused
                Box(
                    Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                        .then(if (statusBarShown) Modifier else Modifier.height(4.dp))
                        .clipToBounds()
                        .onFocusChanged { statusBarFocused = it.hasFocus }
                        .focusGroup()
                        .graphicsLayer {
                            translationY = (introTop - 1f) * size.height
                            alpha = introTop.coerceAtLeast(PREWARM_ALPHA)
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                ) {
                    StatusBar(
                        net = net,
                        time = time,
                        date = date,
                        showVpn = config.showVpnButton,
                        glass = config.statusBarGlass,
                        cornerIndex = config.statusBarCorner,
                        onVpnClick = {
                            if (config.vpnApp.isNotEmpty()) Actions.launchApp(context, config.vpnApp)
                            else Actions.openVpnSettings(context)
                        },
                        onNetworkClick = { Actions.openNetworkSettings(context) },
                        onSettingsClick = { showSettings = true },
                    )
                }
                when (config.layout) {
                    LAYOUT_DOCK -> DockArea(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        apps = arrangement.dock,
                        config = config,
                        accent = accent,
                        movePkg = moveMode.pkg,
                        moveFocus = moveMode.focus,
                        contentWidth = contentWidth,
                        cardWidth = cardWidth,
                        gap = gap,
                        intro = introShown,
                        expanded = dockExpanded,
                        onExpandChange = { dockExpanded = it },
                        onLaunch = launchApp,
                        onMenu = openMenu,
                    )
                    else -> {
                        val density = LocalDensity.current
                        val cardHeightPx = with(density) { (cardWidth * 9f / 16f).toPx() }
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
                        items(arrangement.sections.size, key = { arrangement.sections[it].first.id }) { rowIndex ->
                            val (cat, catApps) = arrangement.sections[rowIndex]
                            val isGrid = config.layout == LAYOUT_GRID
                            val rowEnter by animateFloatAsState(
                                targetValue = if (introShown) 1f else 0f,
                                animationSpec = tween(500, easing = LinearOutSlowInEasing),
                                label = "rowEnter",
                            )
                            val labelAlpha by animateFloatAsState(
                                targetValue = if (introShown) 1f else 0f,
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
                                        catApps, config, accent, moveMode.pkg, moveMode.focus,
                                        contentWidth, cardWidth, gap, introShown,
                                        onLaunch = launchApp,
                                        onMenu = openMenu,
                                    )
                                } else {
                                    CarouselSection(
                                        catApps, config, accent, moveMode.pkg, moveMode.focus,
                                        cardWidth, gap,
                                        onLaunch = launchApp,
                                        onMenu = openMenu,
                                    )
                                }
                            }
                        }
                            }
                        }
                    }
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
                        scope.launch {
                            store.update {
                                it.copy(
                                    hidden = if (app.pkg in it.hidden) it.hidden - app.pkg
                                    else it.hidden + app.pkg
                                )
                            }
                        }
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
                    onWallpaperChanged = { wallpaperVersion++ },
                    onRerunWizard = {
                        showSettings = false
                        scope.launch { store.update { it.copy(setupDone = false) } }
                    },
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

private fun untilNextMinute(): Duration =
    1.minutes - (System.currentTimeMillis() % 60_000).milliseconds + 50.milliseconds

private fun LauncherConfig.withNewApps(installed: Set<String>): LauncherConfig {
    if (knownApps.isEmpty()) return copy(knownApps = installed)
    if (installed == knownApps) return this
    val firstSection = categories.first().id
    val added = installed - knownApps
    return copy(knownApps = installed, sections = sections + added.associateWith { setOf(firstSection) })
}

private suspend fun ConfigStore.updateUnlessProfileSwitched(
    profileId: String,
    transform: (LauncherConfig) -> LauncherConfig,
) {
    try {
        update(recordUndo = false, expectedProfileId = profileId, transform = transform)
    } catch (_: IllegalStateException) {
    }
}

@Composable
private fun minuteText(pattern: String, locale: Locale, refresh: Int): String {
    val text by produceState(initialValue = "", pattern, locale, refresh) {
        if (pattern.isEmpty()) { value = ""; return@produceState }
        val fmt = SimpleDateFormat(pattern, locale)
        while (true) {
            value = fmt.format(Date())
            delay(untilNextMinute())
        }
    }
    return text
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
