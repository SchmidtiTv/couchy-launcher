package com.conreo.couchytv.ui.settings

import android.view.WindowManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.ui.settings.launcher.LanguageScreen
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import com.conreo.couchytv.Actions
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.ConfigEdit
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.LocalProfile
import com.conreo.couchytv.ui.dimens.ScaledUi
import com.conreo.couchytv.ui.dimens.edgeMarginPadding
import com.conreo.couchytv.ui.dimens.uiScaleFactor
import com.conreo.couchytv.ui.dimens.windowWidthDp
import com.conreo.couchytv.ui.home.statusbar.StatusContent
import com.conreo.couchytv.ui.settings.about.AboutScreen
import com.conreo.couchytv.ui.settings.apps.AppsScreen
import com.conreo.couchytv.ui.settings.categories.CategoriesScreen
import com.conreo.couchytv.ui.settings.display.DisplayScreen
import com.conreo.couchytv.ui.settings.launcher.LauncherSettingsSubscreen
import com.conreo.couchytv.ui.settings.profiles.ProfilesScreen
import com.conreo.couchytv.ui.settings.statusbar.StatusBarScreen
import com.conreo.couchytv.ui.settings.wallpaper.WallpaperScreen
import com.conreo.couchytv.ui.settings.wallpaper.rememberWallpaperPickers
import kotlinx.coroutines.launch

private enum class SettingsScreen(val title: Int, val depth: Int) {
    Main(R.string.settings_title, 0),
    Wallpaper(R.string.item_wallpaper, 1),
    Display(R.string.item_display, 1),
    StatusBar(R.string.item_statusbar, 1),
    Apps(R.string.item_app, 1),
    Categories(R.string.item_sections, 1),
    Profiles(R.string.profiles_title, 1),
    Launcher(R.string.item_launcher_settings, 1),
    Language(R.string.item_language, 2),
    About(R.string.item_about, 1),
}

/** Where the home status pill sits, so the sheet can grow out of it and shrink back into it. */
@Stable
class SheetAnchor {
    /** Set by the pill; read when the sheet opens, so layer-only moves (the intro slide) are included. */
    var pill: LayoutCoordinates? = null
    var radiusPx: Float = 0f

    /** The pill's bounds on screen in px, or null while the pill is not fully shown. */
    val bounds: Rect?
        get() {
            val c = pill?.takeIf { it.isAttached } ?: return null
            if (c.boundsInWindow().height < c.size.height * 0.9f) return null
            return Rect(c.positionOnScreen(), c.size.toSize())
        }

    /** True while the sheet is drawn over the pill; the home screen hides the pill then. */
    var covering by mutableStateOf(false)
}

@Composable
fun SettingsSheet(
    config: LauncherConfig,
    activeProfileId: String,
    apps: List<AppEntry>,
    store: ConfigStore,
    anchor: SheetAnchor,
    onDismiss: () -> Unit,
    onWallpaperChanged: () -> Unit,
    onRerunWizard: () -> Unit,
    time: String,
    date: String,
    profile: LocalProfile?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(SettingsScreen.Main) }
    val stockHome = remember { Actions.stockHome(context) }
    val pickers = rememberWallpaperPickers(store, activeProfileId, onWallpaperChanged)
    val edit: (ConfigEdit) -> Unit = { transform -> scope.launch { store.update(transform = transform) } }
    val uiScale = uiScaleFactor(config.uiScale, windowWidthDp())

    // The sheet grows out of the pill when it is shown; otherwise it slides in from the right.
    val from = remember { anchor.bounds }
    val fromRadius = remember { anchor.radiusPx }
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // The dialog window can take a frame or two to show; at progress 0 it looks exactly like the pill,
        // so the pill is hidden only once the sheet is surely on screen.
        withFrameNanos {}
        withFrameNanos {}
        anchor.covering = true
        progress.animateTo(1f, tween(OpenMs, easing = FastOutSlowInEasing))
    }
    DisposableEffect(anchor) { onDispose { anchor.covering = false } }
    val close = {
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(0f, tween(CloseMs, easing = FastOutSlowInEasing))
                anchor.covering = false
                onDismiss()
            }
        }
    }
    val contentAlpha = { if (from == null) 1f else ((progress.value - 0.4f) / 0.6f).coerceIn(0f, 1f) }

    Dialog(
        onDismissRequest = {
            screen = when (screen) {
                SettingsScreen.Main -> { close(); SettingsScreen.Main }
                SettingsScreen.Language -> SettingsScreen.Launcher
                else -> SettingsScreen.Main
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        FillDialogWindow()
        ScaledUi(uiScale * SheetScale) {
        val edge = edgeMarginPadding(config.edgeMargin)
        val layoutDir = LocalLayoutDirection.current
        var origin by remember { mutableStateOf(Offset.Zero) }
        val geometry = remember { SheetGeometry() }
        Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }) {
            Surface(
                shape = RectangleShape,
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .layout { measurable, constraints ->
                        // Laid out once at its final size; the morph below only changes the clip.
                        val gap = SheetGap.roundToPx()
                        val right = from?.let { (it.right - origin.x).roundToInt() }
                            ?: (constraints.maxWidth - edge.calculateEndPadding(layoutDir).roundToPx() - gap)
                        val top = from?.let { (it.top - origin.y).roundToInt() }
                            ?: (edge.calculateTopPadding().roundToPx() + gap)
                        val bottom = constraints.maxHeight - edge.calculateBottomPadding().roundToPx() - gap
                        val width = SheetWidth.roundToPx()
                        val left = right - width
                        geometry.start = from?.translate(-origin.x - left, -origin.y - top)
                        geometry.cornerPx = SheetCorner.toPx()
                        geometry.slidePx = (width + gap + edge.calculateEndPadding(layoutDir).roundToPx()).toFloat()
                        val placeable = measurable.measure(Constraints.fixed(width, (bottom - top).coerceAtLeast(0)))
                        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(left, top) }
                    }
                    .graphicsLayer {
                        val t = progress.value
                        val start = geometry.start
                        clip = true
                        if (start == null) {
                            translationX = (1f - t) * geometry.slidePx
                            shape = MorphShape(Rect(Offset.Zero, size), geometry.cornerPx)
                        } else {
                            shape = MorphShape(
                                lerp(start, Rect(Offset.Zero, size), t),
                                lerp(fromRadius, geometry.cornerPx, t),
                            )
                        }
                    },
            ) {
                Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Crossfade(
                        targetState = screen.title,
                        animationSpec = tween(200),
                        label = "sheetTitle",
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 28.dp)
                            .graphicsLayer { alpha = contentAlpha() },
                    ) { title ->
                        Text(
                            stringResource(title),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Drawn at the home screen's scale. It has more room than in the pill; while the sheet
                    // is still pill-sized it is shifted back onto the pill's content, so the morph starts seamlessly.
                    ScaledUi(1f / SheetScale) {
                        StatusContent(
                            time = time,
                            date = date,
                            profile = profile,
                            modifier = Modifier
                                .graphicsLayer {
                                    if (from != null) {
                                        val k = 1f - progress.value
                                        translationX = k * (HeaderPadEnd - PillPad).toPx()
                                        translationY = -k * (HeaderPadVertical - PillPad).toPx()
                                    }
                                }
                                .padding(start = 16.dp, end = HeaderPadEnd, top = HeaderPadVertical, bottom = HeaderPadVertical),
                        )
                    }
                }
                AnimatedContent(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = contentAlpha() },
                    targetState = screen,
                    transitionSpec = {
                        val dir = if (targetState.depth > initialState.depth) 1 else -1
                        (slideInHorizontally(tween(260)) { w -> dir * w } +
                            fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally(tween(260)) { w -> -dir * w } +
                                fadeOut(tween(260)))
                    },
                    label = "settingsScreen",
                ) { target ->
                when (target) {
                    SettingsScreen.Main -> MainScreen(
                        onWallpaper = { screen = SettingsScreen.Wallpaper },
                        onDisplay = { screen = SettingsScreen.Display },
                        onStatusBar = { screen = SettingsScreen.StatusBar },
                        onApps = { screen = SettingsScreen.Apps },
                        onCategories = { screen = SettingsScreen.Categories },
                        onProfiles = { screen = SettingsScreen.Profiles },
                        onWifi = { Actions.openNetworkSettings(context) },
                        onBluetooth = { Actions.openBluetoothSettings(context) },
                        showVpn = config.showVpnButton,
                        onVpn = {
                            if (config.vpnApp.isNotEmpty()) Actions.launchApp(context, config.vpnApp)
                            else Actions.openVpnSettings(context)
                        },
                        onLauncher = { screen = SettingsScreen.Launcher },
                        onAndroidSettings = { Actions.openSystemSettings(context) },
                        // Leaves Couchy right away, so no closing animation.
                        onStockHome = stockHome?.let { home -> { onDismiss(); Actions.openStockHome(context, home) } },
                        onAbout = { screen = SettingsScreen.About },
                    )
                    SettingsScreen.Wallpaper -> WallpaperScreen(
                        config = config,
                        onEdit = edit,
                        onPickPhoto = pickers.pickPhoto,
                        onPickVideo = pickers.pickVideo,
                    )
                    SettingsScreen.Display -> DisplayScreen(
                        config = config,
                        store = store,
                        onBack = { screen = SettingsScreen.Main },
                    )
                    SettingsScreen.StatusBar -> StatusBarScreen(
                        config = config,
                        store = store,
                        onBack = { screen = SettingsScreen.Main },
                    )
                    SettingsScreen.Apps -> AppsScreen(
                        apps = apps,
                        config = config,
                        onBack = { screen = SettingsScreen.Main },
                        onEdit = edit,
                    )
                    SettingsScreen.Categories -> CategoriesScreen(
                        config = config,
                        apps = apps,
                        store = store,
                        onBack = { screen = SettingsScreen.Main },
                    )
                    SettingsScreen.About -> AboutScreen(
                        onBack = { screen = SettingsScreen.Main },
                    )
                    SettingsScreen.Profiles -> ProfilesScreen(store, onSwitched = close)
                    SettingsScreen.Launcher -> LauncherSettingsSubscreen(
                        config = config,
                        activeProfileId = activeProfileId,
                        apps = apps,
                        store = store,
                        onBack = { screen = SettingsScreen.Main },
                        onLanguage = { screen = SettingsScreen.Language },
                        onRerunWizard = onRerunWizard,
                    )
                    SettingsScreen.Language -> LanguageScreen(
                        config = config,
                        store = store,
                        onBack = { screen = SettingsScreen.Launcher },
                    )
                }
                }
                }
            }
        }
        }
    }
}

private class SheetGeometry {
    /** The pill's rect relative to the sheet's final bounds, or null to slide in instead. */
    var start: Rect? = null
    var cornerPx = 0f
    var slidePx = 0f
}

private class MorphShape(private val rect: Rect, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(rect, CornerRadius(radius)))
}

@Composable
private fun FillDialogWindow() {
    val dialogView = LocalView.current
    SideEffect {
        (dialogView.parent as? DialogWindowProvider)?.window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            // The sheet animates itself; the system's dialog fade would play on top of it.
            setWindowAnimations(0)
        }
    }
}

private const val OpenMs = 320
private const val CloseMs = 260

private val SheetWidth = 440.dp

/** Padding around the header's clock and avatar, at the home screen's scale; [PillPad] is the pill's. */
private val HeaderPadEnd = 16.dp
private val HeaderPadVertical = 12.dp
private val PillPad = 4.dp
private val SheetCorner = 16.dp

/** The sheet is drawn smaller than the home screen so more settings fit. */
private const val SheetScale = 0.8f

/** Space between the settings sheet and the screen edges, on top of the edge margin. */
private val SheetGap = 14.dp
