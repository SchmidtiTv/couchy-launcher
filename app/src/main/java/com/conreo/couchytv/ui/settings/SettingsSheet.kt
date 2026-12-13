package com.conreo.couchytv.ui.settings

import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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

private enum class SettingsScreen { Main, Wallpaper, Display, StatusBar, Apps, Categories, Profiles, Launcher, About }

@Composable
fun SettingsSheet(
    config: LauncherConfig,
    activeProfileId: String,
    apps: List<AppEntry>,
    store: ConfigStore,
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

    Dialog(
        onDismissRequest = {
            if (screen != SettingsScreen.Main) screen = SettingsScreen.Main else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        FillDialogWindow()
        ScaledUi(uiScale * SheetScale) {
        val edge = edgeMarginPadding(config.edgeMargin)
        val layoutDir = LocalLayoutDirection.current
        Box(
            Modifier
                .fillMaxSize()
                .padding(
                    top = edge.calculateTopPadding() + SheetGap,
                    bottom = edge.calculateBottomPadding() + SheetGap,
                    end = edge.calculateEndPadding(layoutDir) + SheetGap,
                ),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .width(440.dp)
                    .fillMaxHeight(),
            ) {
                Column {
                StatusContent(
                    time = time,
                    date = date,
                    profile = profile,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 16.dp, end = 16.dp),
                )
                AnimatedContent(
                    modifier = Modifier.weight(1f),
                    targetState = screen,
                    transitionSpec = {
                        val forward = targetState != SettingsScreen.Main
                        val dir = if (forward) 1 else -1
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
                    SettingsScreen.Profiles -> ProfilesScreen(store, onSwitched = onDismiss)
                    SettingsScreen.Launcher -> LauncherSettingsSubscreen(
                        config = config,
                        activeProfileId = activeProfileId,
                        apps = apps,
                        store = store,
                        onBack = { screen = SettingsScreen.Main },
                        onRerunWizard = onRerunWizard,
                    )
                }
                }
                }
            }
        }
        }
    }
}

@Composable
private fun FillDialogWindow() {
    val dialogView = LocalView.current
    SideEffect {
        (dialogView.parent as? DialogWindowProvider)?.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
        )
    }
}

/** The sheet is drawn smaller than the home screen so more settings fit. */
private const val SheetScale = 0.8f

/** Space between the settings sheet and the screen edges, on top of the edge margin. */
private val SheetGap = 14.dp
