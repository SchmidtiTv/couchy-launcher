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
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.ConfigEdit
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.ui.dimens.ScaledUi
import com.conreo.couchytv.ui.dimens.edgeMarginPadding
import com.conreo.couchytv.ui.dimens.uiScaleFactor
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

/**
 * Settings panel built entirely from focusable rows and buttons — every
 * element is reachable with the D-pad alone. Text entry only ever happens
 * inside a dedicated dialog (opened with the pencil button).
 */
@Composable
fun SettingsSheet(
    config: LauncherConfig,
    activeProfileId: String,
    apps: List<AppEntry>,
    store: ConfigStore,
    onDismiss: () -> Unit,
    onWallpaperChanged: () -> Unit,
    onRerunWizard: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(SettingsScreen.Main) }
    val pickers = rememberWallpaperPickers(store, activeProfileId, onWallpaperChanged)
    val edit: (ConfigEdit) -> Unit = { transform -> scope.launch { store.update(transform = transform) } }

    Dialog(
        onDismissRequest = {
            if (screen != SettingsScreen.Main) screen = SettingsScreen.Main else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Force the dialog window to fill the screen — Compose dialogs otherwise
        // keep a small platform margin, so the panel wouldn't sit flush against
        // the right edge.
        val dialogView = LocalView.current
        SideEffect {
            ((dialogView.parent as? DialogWindowProvider)?.window)
                ?.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                )
        }
        // A Dialog spawns its own window that re-provides the platform density,
        // so the launcher's ScaledUi doesn't reach here — re-apply it. The
        // dialog's LocalConfiguration is the real (unscaled) device width.
        ScaledUi(uiScaleFactor(config.uiScale, LocalConfiguration.current.screenWidthDp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .width(440.dp)
                    .fillMaxHeight(),
            ) {
                // Slide left when entering a sub-screen, right when going back
                // to Main (the root); cross-fade so it never looks abrupt.
                // The panel stays flush with the screen edge; its content moves
                // in by the edge margin so a cropping TV doesn't cut it off.
                val edge = edgeMarginPadding(config.edgeMargin)
                val layoutDir = LocalLayoutDirection.current
                AnimatedContent(
                    modifier = Modifier.padding(
                        top = edge.calculateTopPadding(),
                        bottom = edge.calculateBottomPadding(),
                        end = edge.calculateRightPadding(layoutDir),
                    ),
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
                        onLauncher = { screen = SettingsScreen.Launcher },
                        onAndroidSettings = { Actions.openSystemSettings(context) },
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
                        apps = apps,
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
