package com.conreo.couchytv.ui.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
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
import androidx.compose.foundation.gestures.BringIntoViewSpec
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.AppRepository
import com.conreo.couchytv.data.BuiltinAerials
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.DATE_FORMATS
import com.conreo.couchytv.data.LAYOUT_DOCK
import com.conreo.couchytv.data.LAYOUT_GRID
import com.conreo.couchytv.data.LauncherState
import com.conreo.couchytv.data.NetStatus
import com.conreo.couchytv.data.networkStatusFlow
import com.conreo.couchytv.ui.ACCENTS
import com.conreo.couchytv.ui.AppContextMenu
import com.conreo.couchytv.ui.LiteTvTheme
import com.conreo.couchytv.ui.SettingsSheet
import com.conreo.couchytv.ui.SetupWizard
import com.conreo.couchytv.ui.StatusBar
import com.conreo.couchytv.ui.WALLPAPERS
import com.conreo.couchytv.ui.brush
import com.conreo.couchytv.ui.dimens.CORNER_RADII
import com.conreo.couchytv.ui.dimens.GAP_SIZES
import com.conreo.couchytv.ui.dimens.ICON_SIZES
import com.conreo.couchytv.ui.dimens.LocalCornerRadius
import com.conreo.couchytv.ui.dimens.ScaledUi
import com.conreo.couchytv.ui.dimens.VIDEO_SPEEDS
import com.conreo.couchytv.ui.dimens.edgeMargin
import com.conreo.couchytv.ui.dimens.edgeMarginPadding
import com.conreo.couchytv.ui.dimens.scaledWidthDp
import com.conreo.couchytv.ui.dimens.uiScaleFactor
import com.conreo.couchytv.ui.wallpaper.EXPANDED_DIM
import com.conreo.couchytv.ui.wallpaper.EXPANDED_DIM_ARGB
import com.conreo.couchytv.ui.wallpaper.OVERLAY_HIDDEN
import com.conreo.couchytv.ui.wallpaper.OVERLAY_OPAQUE
import com.conreo.couchytv.ui.wallpaper.ScrimBottom
import com.conreo.couchytv.ui.wallpaper.ScrimFull
import com.conreo.couchytv.ui.wallpaper.ScrimTop
import com.conreo.couchytv.ui.wallpaper.ScrimTopBottom
import com.conreo.couchytv.ui.wallpaper.VideoWallpaper
import com.conreo.couchytv.ui.wallpaper.decodeDownsampled
import com.conreo.couchytv.ui.wallpaper.drawCropped
import com.conreo.couchytv.ui.wallpaper.trustAllHttpClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Unwrap a (possibly wrapped) Context to its host Activity, or null. */
private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalComposeUiApi::class,
)
@Composable
fun LauncherApp(rescanTick: Int) {
    val context = LocalContext.current
    val store = remember { ConfigStore(context.applicationContext) }
    val scope = rememberCoroutineScope()

    // Wait for the persisted config before drawing anything, so the setup
    // wizard never flashes for users who already completed it.
    val stateOrNull by produceState<LauncherState?>(initialValue = null) {
        store.state.collect { value = it }
    }
    // Kick off the app scan on the FIRST composition — concurrent with the
    // DataStore config read, not serialized after it (scan takes no config).
    // Warm relaunches start from the in-memory cache (instant); a fresh scan
    // still runs to pick up changes. Not rendered until past the gates below.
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

    // Mirror the chosen language to SharedPreferences (which attachBaseContext
    // reads synchronously) and recreate the activity when it changes, so the new
    // locale takes effect without a restart.
    val activity = remember(context) { context.findActivity() }
    LaunchedEffect(config.language) {
        if (MainActivity.currentLocalePref(context) != config.language) {
            MainActivity.persistLocale(context, config.language)
            activity?.recreate()
        }
    }
    // The SurfaceView video wallpaper needs a transparent window to show through;
    // every other mode draws an opaque wallpaper, so keep the window opaque then
    // (a transparent window would let whatever is behind the home leak through).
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
                                // Picked an app → VPN button opens it; skipped → hide it.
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

    // Hold the sober loading screen until the launcher can render COMPLETE —
    // every app scanned and every icon decoded.
    val apps = appsOrNull ?: run {
        LoadingScreen()
        return
    }
    // flowOn(IO): the callbackFlow's initial compute() does ConnectivityManager
    // binder calls — keep them off the main thread on the first real frame.
    val net by remember { networkStatusFlow(context).flowOn(Dispatchers.IO) }
        .collectAsStateWithLifecycle(initialValue = NetStatus())

    // Bump on every ON_RESUME so the clock/date refresh immediately after
    // sleep — they normally only tick on minute boundaries via produceState.
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Format with the app's current locale (reflects the language override, and
    // recomposes on change) — not Locale.getDefault(), which the framework can
    // reset, leaving the date stuck in the previous language.
    val locale = ConfigurationCompat
        .getLocales(LocalConfiguration.current)
        .get(0) ?: Locale.getDefault()
    val time by produceState(initialValue = "", config.h24, locale, resumeTick) {
        val fmt = SimpleDateFormat(if (config.h24) "HH:mm" else "h:mm a", locale)
        while (true) {
            value = fmt.format(Date())
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    val date by produceState(initialValue = "", config.dateFormat, locale, resumeTick) {
        val pattern = DATE_FORMATS
            .getOrElse(config.dateFormat) { "" }
        if (pattern.isEmpty()) { value = ""; return@produceState }
        val fmt = SimpleDateFormat(pattern, locale)
        while (true) {
            value = fmt.format(Date())
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }

    // Photo files left behind by profile deletes, undo or restores. Runs once, late and
    // on IO, so it never competes with the first frames.
    LaunchedEffect(Unit) {
        delay(10_000)
        runCatching { store.collectUnusedPhotos() }
    }

    // New installs are auto-added to the FIRST section.
    LaunchedEffect(apps, activeProfileId) {
        if (apps.isEmpty()) return@LaunchedEffect
        val current = apps.map { it.pkg }.toSet()
        try { store.update(recordUndo = false, expectedProfileId = activeProfileId) { cfg ->
            if (cfg.knownApps.isEmpty()) cfg.copy(knownApps = current)
            else {
                val added = current - cfg.knownApps
                if (added.isEmpty() && current == cfg.knownApps) cfg
                else {
                    val first = cfg.categories.first().id
                    cfg.copy(
                        knownApps = current,
                        sections = cfg.sections + added.associateWith { setOf(first) },
                    )
                }
            }
        } } catch (_: IllegalStateException) {
            // A rapid profile switch can finish before a queued scan write.
            // The next profile's effect scans again; never write into the wrong profile.
        }
    }

    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var movePkg by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var wallpaperVersion by remember { mutableIntStateOf(0) }

    // Drop empty sections: an empty row is dead space AND a focus trap that
    // stops D-pad navigation from reaching the section below it.
    val categorized = remember(apps, config) {
        AppRepository.categorize(apps, config).filter { it.second.isNotEmpty() }
    }
    // The dock's flat app list (all sections concatenated, de-duped). Hoisted &
    // remembered so its identity stays stable across recompositions — otherwise a
    // fresh list on every clock tick blocks DockArea from strong-skipping.
    val dockApps = remember(categorized) {
        categorized.flatMap { it.second }.distinctBy { it.pkg }
    }
    val accent = ACCENTS[config.accent.coerceIn(0, ACCENTS.size - 1)]

    // ----- display dimensions: size + spacing drive everything, columns
    // are always derived from available width (never a fixed count) -----
    val cardWidth: Dp = ICON_SIZES[config.iconScale.coerceIn(0, ICON_SIZES.size - 1)]
    val gap: Dp = GAP_SIZES[config.spacing.coerceIn(0, GAP_SIZES.size - 1)]

    // Columns as laid out on screen (mirrors the padding used by GridSection /
    // DockArea) — move mode needs them to shift an icon up/down by a full row.
    val screenW = scaledWidthDp(LocalConfiguration.current.screenWidthDp, uiScale)
    val contentWidth: Dp = screenW.dp - edgeMargin(config.edgeMargin, screenW) * 2
    val gridCols = gridColumns(contentWidth, cardWidth, gap)
    val dockCols = dockRow(contentWidth, cardWidth, gap).first

    var dockExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(config.layout) { if (config.layout != LAYOUT_DOCK) dockExpanded = false }
    LaunchedEffect(activeProfileId) {
        menuFor = null
        movePkg = null
        dockExpanded = false
    }

    // ----- move-mode helpers -----
    fun findMoving(): Triple<Int, List<AppEntry>, Int>? {
        val pkg = movePkg ?: return null
        categorized.forEachIndexed { catIndex, (_, list) ->
            val i = list.indexOfFirst { it.pkg == pkg }
            if (i >= 0) return Triple(catIndex, list, i)
        }
        return null
    }

    fun moveWithinRow(delta: Int) {
        val (catIndex, list, i) = findMoving() ?: return
        val j = i + delta
        if (j < 0 || j >= list.size) return
        val catId = categorized[catIndex].first.id
        val newOrder = list.map { it.pkg }.toMutableList().also { l ->
            val tmp = l[i]; l[i] = l[j]; l[j] = tmp
        }
        scope.launch { store.update { it.copy(order = it.order + (catId to newOrder)) } }
    }

    fun moveAcrossRows(delta: Int) {
        val (catIndex, list, i) = findMoving() ?: return
        val target = catIndex + delta
        if (target < 0 || target >= categorized.size) return
        val pkg = movePkg ?: return
        val app = apps.firstOrNull { it.pkg == pkg } ?: return
        val sourceId = categorized[catIndex].first.id
        val targetId = categorized[target].first.id
        val targetList = categorized[target].second
        if (targetList.any { it.pkg == pkg }) return // already in target section
        val insertAt = i.coerceAtMost(targetList.size)
        val newTargetOrder = targetList.map { it.pkg }.toMutableList().also { it.add(insertAt, pkg) }
        val newSourceOrder = list.map { it.pkg }.filter { it != pkg }
        scope.launch {
            store.update { cfg ->
                val effective = AppRepository.sectionsOf(app, cfg)
                cfg.copy(
                    sections = cfg.sections + (pkg to (effective - sourceId + targetId)),
                    order = cfg.order + (sourceId to newSourceOrder) + (targetId to newTargetOrder),
                )
            }
        }
    }

    // Reorder the moving app within its own section to a new index.
    fun reorderWithin(catIndex: Int, list: List<AppEntry>, from: Int, to: Int) {
        if (from == to) return
        val catId = categorized[catIndex].first.id
        val seq = list.map { it.pkg }.toMutableList()
        val p = seq.removeAt(from)
        seq.add(to.coerceIn(0, seq.size), p)
        scope.launch { store.update { it.copy(order = it.order + (catId to seq)) } }
    }

    // Grid: up/down move by a full row (±cols) inside the section; past the
    // top/bottom edge it hops to the neighbouring section.
    fun moveGridVertical(delta: Int, cols: Int) {
        val (catIndex, list, i) = findMoving() ?: return
        val size = list.size
        if (delta < 0) {
            if (i < cols) moveAcrossRows(-1) else reorderWithin(catIndex, list, i, i - cols)
        } else {
            val lastRowStart = ((size - 1) / cols) * cols
            if (i >= lastRowStart) moveAcrossRows(1)
            else reorderWithin(catIndex, list, i, minOf(i + cols, size - 1))
        }
    }

    // Dock: one flat sequence (all sections concatenated). Moving by [delta]
    // positions may cross a section block, so the moved app is re-homed into
    // its new neighbour's section and every affected order list is rebuilt from
    // the resulting sequence.
    // ponytail: a multi-section app (shown once in the dock) is re-homed only
    // for its displayed section; its other memberships are left as-is.
    fun moveDock(delta: Int) {
        val pkg = movePkg ?: return
        val fi = dockApps.indexOfFirst { it.pkg == pkg }
        if (fi < 0) return
        val target = fi + delta
        if (target < 0 || target >= dockApps.size) return
        val flat = dockApps.map { it.pkg }.toMutableList()
        flat.removeAt(fi)
        flat.add(target, pkg)

        val orderCats = config.categories.map { it.id }
        fun dockCatOf(p: String): String {
            val app = apps.firstOrNull { it.pkg == p } ?: return orderCats.last()
            val secs = AppRepository.sectionsOf(app, config)
            return orderCats.firstOrNull { it in secs } ?: orderCats.last()
        }
        val sourceCat = dockCatOf(pkg)
        val targetCat = flat.getOrNull(target - 1)?.let { dockCatOf(it) }
            ?: flat.getOrNull(target + 1)?.let { dockCatOf(it) }
            ?: sourceCat
        val movedApp = apps.firstOrNull { it.pkg == pkg }

        scope.launch {
            store.update { cfg ->
                val newSections = if (movedApp != null && sourceCat != targetCat) {
                    val eff = AppRepository.sectionsOf(movedApp, cfg)
                    cfg.sections + (pkg to (eff - sourceCat + targetCat))
                } else cfg.sections
                val catOf = { p: String -> if (p == pkg) targetCat else dockCatOf(p) }
                val newOrder = cfg.order.toMutableMap()
                for (cid in orderCats) {
                    val seq = flat.filter { catOf(it) == cid }
                    if (seq.isEmpty()) continue
                    // keep any stored (e.g. hidden) packages not on screen
                    val extras = cfg.order[cid].orEmpty().filter { it !in seq }
                    newOrder[cid] = seq + extras
                }
                cfg.copy(sections = newSections, order = newOrder)
            }
        }
    }

    fun moveHorizontal(delta: Int) =
        if (config.layout == LAYOUT_DOCK) moveDock(delta) else moveWithinRow(delta)

    fun moveVertical(delta: Int) = when (config.layout) {
        LAYOUT_GRID -> moveGridVertical(delta, gridCols)
        LAYOUT_DOCK -> moveDock(if (delta < 0) -dockCols else dockCols)
        else -> moveAcrossRows(delta)
    }

    val moveFocus = remember { FocusRequester() }
    LaunchedEffect(categorized, movePkg) {
        if (movePkg != null) runCatching { moveFocus.requestFocus() }
    }

    // ----- wallpaper: decoded off the main thread, downsampled, cached.
    // A ~100px copy is decoded alongside: upscaled by the GPU it looks
    // blurred, and crossfading it in costs one texture blend per frame
    // instead of a full-screen RenderEffect blur (heavy on TV GPUs). -----
    val wallpaperPair by produceState<Pair<ImageBitmap?, ImageBitmap?>>(
        initialValue = null to null, config.useCustomWallpaper, config.photoId, wallpaperVersion
    ) {
        value = if (!config.useCustomWallpaper) null to null
        else withContext(Dispatchers.IO) {
            val f = store.photoFile(config.photoId)
            if (!f.exists()) null to null
            else runCatching {
                // 1280px is indistinguishable as a scrimmed background but the
                // texture is ~2.3× smaller than 1920 — TV GPUs choke on the
                // first upload of full-res textures. prepareToDraw() moves the
                // upload off the first visible frame.
                val sharp = decodeDownsampled(f, maxWidth = 1280)
                    ?.also { it.prepareToDraw() }?.asImageBitmap()
                // The dock-expanded dim is baked in here, once, so the open grid
                // paints ONE full-screen layer instead of sharp + blur + dim.
                val blurred = decodeDownsampled(f, maxWidth = 96)
                    ?.let { b -> b.copy(b.config ?: Bitmap.Config.RGB_565, true) }
                    ?.also { Canvas(it).drawColor(EXPANDED_DIM_ARGB) }
                    ?.also { it.prepareToDraw() }?.asImageBitmap()
                sharp to blurred
            }.getOrDefault(null to null)
        }
    }
    val (wallpaperSharp, wallpaperBlurred) = wallpaperPair
    val presetBrush = remember(config.wallpaper) {
        WALLPAPERS[config.wallpaper.coerceIn(0, WALLPAPERS.size - 1)].brush()
    }
    // Same gradient with the dock-expanded dim baked in (presets are opaque, so
    // scaling RGB equals black-at-EXPANDED_DIM painted over it).
    val presetBrushDim = remember(config.wallpaper) {
        val keep = 1f - EXPANDED_DIM
        Brush.linearGradient(
            WALLPAPERS[config.wallpaper.coerceIn(0, WALLPAPERS.size - 1)].colors.map {
                Color(it.red * keep, it.green * keep, it.blue * keep, it.alpha)
            }
        )
    }

    // ----- Built-in aerial videos: the manifests ship with the launcher, so
    // there's no external dependency — pick one, rotate every 10 minutes. -----
    val aerialWallpaper by produceState<String?>(
        initialValue = null,
        config.useBuiltinAerials, config.builtinSource, wallpaperVersion,
    ) {
        if (!config.useBuiltinAerials) {
            value = null
            return@produceState
        }
        // NOTE: value is intentionally NOT reset here — when the collection
        // changes, the previous video keeps playing until the new one is
        // picked, instead of flashing back to the preset background.
        val aerials = withContext(Dispatchers.IO) {
            BuiltinAerials.load(context, config.builtinSource)
        }
        if (aerials.isEmpty()) return@produceState
        // Pick one, different from the current so the uri always changes (which
        // drives the fade out→in). The next is chosen when this clip ENDS
        // (onEnded bumps wallpaperVersion, re-running this) — a continuous
        // shuffle. A 10-min safety timer also advances very long clips.
        val current = value
        var next = aerials.random()
        if (aerials.size > 1) while (next == current) next = aerials.random()
        value = next
        delay(10 * 60_000L)
        wallpaperVersion++
    }

    // Aerials stream from a CDN. Right after the TV powers on, the network/DNS
    // isn't up yet, so the first clip fails to load — show the gradient instead
    // of a black screen, and retry: quickly once the network reconnects,
    // otherwise backing off, until a clip streams.
    var aerialError by remember { mutableStateOf(false) }
    LaunchedEffect(aerialError, net.connected) {
        if (!aerialError) return@LaunchedEffect
        delay(if (net.connected) 2500L else 6000L)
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
                .onPreviewKeyEvent { event ->
                    // MENU always opens launcher settings — the only entry point
                    // when the user hides the status bar.
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Menu) {
                        showSettings = true
                        return@onPreviewKeyEvent true
                    }
                    if (movePkg == null) return@onPreviewKeyEvent false
                    // Move mode owns EVERY key event. Ending it must happen on
                    // the KEY-UP: ending on key-down let the release fall
                    // through to the card underneath as a click → app launch.
                    if (event.type == KeyEventType.KeyUp) {
                        when (event.key) {
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter,
                            Key.Back, Key.Escape,
                            -> movePkg = null // drop (or cancel) on release
                            else -> {}
                        }
                        return@onPreviewKeyEvent true
                    }
                    when (event.key) {
                        Key.DirectionLeft -> { moveHorizontal(-1); true }
                        Key.DirectionRight -> { moveHorizontal(1); true }
                        Key.DirectionUp -> { moveVertical(-1); true }
                        Key.DirectionDown -> { moveVertical(1); true }
                        else -> true // swallow select/cancel key-downs too
                    }
                }
        ) {
            // Wallpaper + readability scrim.
            // Priority: built-in aerials > local video > photo > preset.
            val videoSpeed = VIDEO_SPEEDS[config.videoSpeed.coerceIn(0, VIDEO_SPEEDS.size - 1)]
            // Dock-expanded overlay: cheap pseudo-blur (tiny bitmap upscaled)
            // + dim, crossfaded. Fill-rate is the bottleneck on TV GPUs, so the
            // open grid paints ONE pre-dimmed full-screen layer, not stacked
            // ones, and alpha is applied at draw time (no offscreen layer).
            // overlayAlpha is only read inside draw lambdas → no recomposition.
            val overlayAlpha by animateFloatAsState(
                targetValue = if (dockExpanded) 1f else 0f,
                animationSpec = tween(1000),
                label = "dockOverlay",
            )
            val blurredDim = wallpaperBlurred
            val aerial = aerialWallpaper
            // Starting a video wallpaper builds ExoPlayer synchronously on the main
            // thread (~200ms cold on a Chromecast HD), which froze the launch
            // entrance. Hold it until the entrance is over — the same gradient the
            // player shows while buffering is drawn meanwhile, and the clip still
            // fades in. The TLS client is warmed off the main thread in the wait.
            var videoAllowed by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                launch(Dispatchers.IO) { trustAllHttpClient.hashCode() }
                delay(VIDEO_START_DELAY_MS)
                videoAllowed = true
            }
            val playAerial = videoAllowed && aerial != null && net.connected && !aerialError
            val playLocalVideo = videoAllowed && !playAerial &&
                config.useVideoWallpaper && config.videoUri.isNotEmpty()
            if (playAerial && aerial != null) {
                VideoWallpaper(
                    uri = aerial,
                    speed = videoSpeed,
                    loop = false, // play once, then shuffle to the next aerial
                    coverBrush = presetBrush,
                    // Stream failed — a dead clip, or (at power-on) the network
                    // isn't ready yet. Fall back to the gradient and retry via
                    // aerialError, instead of sitting on the gradient cover.
                    onEnded = { wallpaperVersion++ },
                    onError = { aerialError = true },
                )
            } else if (playLocalVideo) {
                VideoWallpaper(uri = config.videoUri, speed = videoSpeed, loop = true, coverBrush = presetBrush)
            } else if (wallpaperSharp != null) {
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val a = overlayAlpha
                        // Fully covered by the opaque blurred copy → skip the sharp one.
                        if (blurredDim == null || a < OVERLAY_OPAQUE) drawCropped(wallpaperSharp, 1f)
                        if (blurredDim != null && a > OVERLAY_HIDDEN) drawCropped(blurredDim, a)
                        else if (a > OVERLAY_HIDDEN) drawRect(Color.Black, alpha = EXPANDED_DIM * a)
                    }
                )
            } else {
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val a = overlayAlpha
                        if (a >= OVERLAY_OPAQUE) {
                            drawRect(presetBrushDim) // one layer when open
                        } else {
                            drawRect(presetBrush)
                            if (a > OVERLAY_HIDDEN) drawRect(Color.Black, alpha = EXPANDED_DIM * a)
                        }
                    }
                )
            }
            // Video wallpapers can't be pre-dimmed: dim them with a draw-time alpha.
            if (playAerial || playLocalVideo) {
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val a = overlayAlpha
                        if (a > OVERLAY_HIDDEN) drawRect(Color.Black, alpha = EXPANDED_DIM * a)
                    }
                )
            }
            when (config.scrimMode) {
                4 -> {} // off
                3 -> Box(Modifier.fillMaxSize().background(ScrimFull))
                2 -> Box(Modifier.fillMaxSize().background(ScrimBottom))
                1 -> Box(Modifier.fillMaxSize().background(ScrimTop))
                else -> Box(Modifier.fillMaxSize().background(ScrimTopBottom))
            }

            // Launch entrance: after the boot logo, wait a beat, then the glass
            // panels slide in (status bar from the top, dock from the bottom) and
            // the icons fade in after.
            var introShown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { delay(450); introShown = true }
            val introTop by animateFloatAsState(
                targetValue = if (introShown) 1f else 0f,
                animationSpec = tween(340, easing = FastOutSlowInEasing),
                label = "introTop",
            )

            // Edge margin: the whole UI (not the wallpaper) moves in from the
            // screen edges on TVs that crop the picture.
            Column(Modifier.fillMaxSize().padding(edgeMarginPadding(config.edgeMargin))) {
                // The status bar sits ABOVE the content, so Up from the top row
                // reaches it — and its height IS the content's top inset (the top
                // padding is a function of the bar's height, nothing hardcoded).
                // When hidden it collapses to an invisible 4dp strip that is still
                // focusable: Up from the top row slides it back into view.
                var statusBarFocused by remember { mutableStateOf(false) }
                val statusBarShown = config.showStatusBar || statusBarFocused
                Box(
                    Modifier
                        .fillMaxWidth()
                        // Shown: as tall as the bar's own content. Hidden: 4dp.
                        .animateContentSize()
                        .then(if (statusBarShown) Modifier else Modifier.height(4.dp))
                        .clipToBounds()
                        .onFocusChanged { statusBarFocused = it.hasFocus }
                        .focusGroup()
                        // Entrance: slide down from the top + fade in.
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
                        apps = dockApps,
                        config = config,
                        accent = accent,
                        movePkg = movePkg,
                        moveFocus = moveFocus,
                        contentWidth = contentWidth,
                        cardWidth = cardWidth,
                        gap = gap,
                        intro = introShown,
                        expanded = dockExpanded,
                        onExpandChange = { dockExpanded = it },
                        onLaunch = { app -> if (movePkg == null) Actions.launchApp(context, app.pkg) },
                        onMenu = { app -> if (movePkg == null) menuFor = app },
                    )
                    else -> {
                        // Magnetic vertical scroll: the focused row is pinned to a
                        // fixed pivot just below the status bar, so the row above
                        // slides off leaving ~15% of its card peeking (like the
                        // dock's row-1 peek) and the target row drops into place and
                        // snaps. Same peek at the bottom. The pivot leaves room for
                        // the section label + a 15%-card sliver above the focused row.
                        val density = LocalDensity.current
                        val cardHeightPx = with(density) { (cardWidth * 9f / 16f).toPx() }
                        val peekPx = cardHeightPx * 0.15f
                        val labelPx = with(density) {
                            if (config.showCategoryNames) 34.dp.toPx() else 0f
                        }
                        val pivotPx = peekPx + labelPx
                        val vPivot = remember(pivotPx) {
                            object : BringIntoViewSpec {
                                override fun calculateScrollDistance(
                                    offset: Float,
                                    size: Float,
                                    containerSize: Float,
                                ): Float = offset - pivotPx
                            }
                        }
                        // Rows crossing the top edge fade out (and back in on the way
                        // down) instead of being hard-clipped by an invisible wall.
                        // Kept to the peek sliver so the focused section's label,
                        // which sits just below it, stays fully readable.
                        val fadePx = peekPx
                        // Hoisted out of drawWithContent: rebuilt inside the draw
                        // lambda it re-allocated a Brush (+ shader) every frame.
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
                                    // Restore the last-focused card when focus returns
                                    // (e.g. coming back down from the status bar).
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
                        items(categorized.size, key = { categorized[it].first.id }) { rowIndex ->
                            val (cat, catApps) = categorized[rowIndex]
                            val isGrid = config.layout == LAYOUT_GRID
                            // One-shot launch entrance (tied to introShown, so it never
                            // replays on scroll/navigation): carousel rows slide in from
                            // alternating sides and decelerate; the grid blooms per-icon
                            // (inside GridSection). The label fades in after either.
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
                                        // Quiet uppercase divider, not competing with
                                        // the icons below it.
                                        text = cat.name.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.6f),
                                        letterSpacing = 1.5.sp,
                                        // Both grid and carousel start their content at
                                        // the 44dp margin, so the label sits above the
                                        // first icon.
                                        modifier = Modifier
                                            .graphicsLayer { alpha = labelAlpha }
                                            .padding(start = 44.dp, bottom = 10.dp),
                                    )
                                }
                                if (isGrid) {
                                    GridSection(
                                        catApps, config, accent, movePkg, moveFocus,
                                        contentWidth, cardWidth, gap, introShown,
                                        onLaunch = { app -> if (movePkg == null) Actions.launchApp(context, app.pkg) },
                                        onMenu = { app -> if (movePkg == null) menuFor = app },
                                    )
                                } else {
                                    CarouselSection(
                                        catApps, config, accent, movePkg, moveFocus,
                                        cardWidth, gap,
                                        onLaunch = { app -> if (movePkg == null) Actions.launchApp(context, app.pkg) },
                                        onMenu = { app -> if (movePkg == null) menuFor = app },
                                    )
                                }
                            }
                        }
                            }
                        }
                    }
                }
            }

            // ----- dialogs -----
            menuFor?.let { app ->
                AppContextMenu(
                    app = app,
                    isHidden = app.pkg in config.hidden,
                    onDismiss = { menuFor = null },
                    onOpen = { menuFor = null; Actions.launchApp(context, app.pkg) },
                    onMove = { menuFor = null; movePkg = app.pkg },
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
                    // Runs on LauncherApp's scope, which survives the dialog
                    // teardown — otherwise the setupDone write gets cancelled.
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
    // Fondu: the couch boot logo fades out over the freshly-drawn launcher.
    // Wait for a real drawn frame (not just first composition) so the fade
    // begins once the heavy first frame is actually on screen — the breathing
    // logo covers that hitch instead of fading out through it.
    var booted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { withFrameNanos {}; withFrameNanos {}; booted = true }
    AnimatedVisibility(
        visible = !booted,
        enter = EnterTransition.None,
        exit = fadeOut(tween(500)),
        modifier = Modifier.fillMaxSize(),
    ) { LoadingScreen() }
    }
}

/** Sober startup screen: dark backdrop + a minimal spinning arc, nothing else. */
@Composable
private fun LoadingScreen() {
    Box(
        Modifier.fillMaxSize().background(Color(0xFF101216)),
        contentAlignment = Alignment.Center,
    ) {
        // The couch logo, gently breathing, instead of a generic spinner.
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

/** Video wallpaper starts after the launch entrance (450ms wait + ~420ms of animation). */
private const val VIDEO_START_DELAY_MS = 1_200L
