package com.conreo.couchytv.ui.settings.launcher

import android.os.Environment
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.HomeRedirectService
import com.conreo.couchytv.R
import com.conreo.couchytv.data.ConfigBackup
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.ui.settings.components.CheckMark
import com.conreo.couchytv.ui.settings.components.ConfirmSettingsDialog
import com.conreo.couchytv.ui.settings.components.RestorePreviewDialog
import com.conreo.couchytv.ui.settings.components.SettingsItem
import com.conreo.couchytv.ui.theme.AppIcons
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun LauncherSettingsSubscreen(
    config: LauncherConfig,
    activeProfileId: String,
    store: ConfigStore,
    onBack: () -> Unit,
    onRerunWizard: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var langScreen by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<LauncherConfig?>(null) }
    var restoreOwner by remember { mutableStateOf(activeProfileId) }
    var undoConfirm by remember { mutableStateOf(false) }
    val canUndo by store.canUndo.collectAsStateWithLifecycle(initialValue = false)

    if (langScreen) {
        LanguageScreen(config = config, store = store, onBack = { langScreen = false })
        return
    }

    fun reviewSavedBackup() {
        restoreOwner = activeProfileId
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    File(directory, "CouchyBackup.json").inputStream().use(ConfigBackup::read)
                }.getOrNull()
            }
            if (loaded != null) pendingRestore = loaded
            else Actions.toast(context, context.getString(R.string.saved_backup_unavailable))
        }
    }

    fun saveConfig() {
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    dir.mkdirs()
                    val bytes = ConfigBackup.encode(config).toByteArray(Charsets.UTF_8)
                    val file = AtomicFile(File(dir, "CouchyBackup.json"))
                    val output = file.startWrite()
                    try { output.write(bytes); file.finishWrite(output) }
                    catch (error: Exception) { file.failWrite(output); throw error }
                    // AtomicFile logs some rename failures instead of throwing. Only report
                    // success once the completed file actually contains this configuration.
                    check(file.openRead().use { it.readBytes().contentEquals(bytes) })
                }.isSuccess
            }
            Actions.toast(context, context.getString(if (saved) R.string.backup_saved else R.string.backup_failed))
        }
    }

    val loadPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            ConfigBackup.read(input)
                        }
                    }.getOrNull()
                }
                if (loaded != null) {
                    pendingRestore = loaded
                } else {
                    Actions.toast(context, context.getString(R.string.toast_config_bad))
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.item_launcher_settings),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 12.dp, start = 8.dp),
        )
        SettingsItem(
            selected = false,
            onClick = { langScreen = true },
            headlineContent = { Text(stringResource(R.string.item_language)) },
            supportingContent = { Text(stringResource(R.string.item_language_sub)) },
            leadingContent = { Icon(AppIcons.Language, contentDescription = null) },
        )
        HomeRedirectItem()
        SettingsItem(
            selected = false,
            onClick = { saveConfig() },
            headlineContent = { Text(stringResource(R.string.item_save_config)) },
            supportingContent = { Text(stringResource(R.string.item_save_config_sub)) },
            leadingContent = { Icon(AppIcons.Save, contentDescription = null) },
        )
        SettingsItem(
            selected = false,
            onClick = {
                restoreOwner = activeProfileId
                runCatching { loadPicker.launch(arrayOf("application/json", "*/*")) }.onFailure { Actions.toast(context, context.getString(R.string.toast_no_picker)) }
            },
            headlineContent = { Text(stringResource(R.string.item_load_config)) },
            supportingContent = { Text(stringResource(R.string.item_load_config_sub)) },
            leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
        )
        SettingsItem(
            selected = false,
            onClick = onRerunWizard,
            headlineContent = { Text(stringResource(R.string.rerun_wizard)) },
            supportingContent = { Text(stringResource(R.string.rerun_wizard_sub)) },
            leadingContent = { Icon(AppIcons.Play, contentDescription = null) },
        )
        SettingsItem(
            selected = false, onClick = { reviewSavedBackup() },
            headlineContent = { Text(stringResource(R.string.review_saved_backup)) },
            supportingContent = { Text(stringResource(R.string.review_saved_backup_sub)) },
        )
        SettingsItem(
            selected = false, enabled = canUndo,
            onClick = { undoConfirm = true },
            headlineContent = { Text(stringResource(R.string.undo_settings)) },
            supportingContent = { Text(stringResource(R.string.undo_settings_sub)) },
        )
    }

    pendingRestore?.let { backup ->
        RestorePreviewDialog(backup, onCancel = { pendingRestore = null }, onRestore = { keepWallpaper ->
            scope.launch {
                runCatching { store.restore(backup, keepWallpaper, restoreOwner) }
                    .onSuccess {
                        pendingRestore = null
                        Actions.toast(context, context.getString(R.string.toast_config_loaded))
                    }
                    .onFailure { Actions.toast(context, context.getString(R.string.toast_config_bad)) }
            }
        })
    }
    if (undoConfirm) ConfirmSettingsDialog(
        title = stringResource(R.string.undo_settings), body = stringResource(R.string.undo_settings_sub),
        confirm = stringResource(R.string.undo_settings), onCancel = { undoConfirm = false },
        onConfirm = {
            scope.launch {
                runCatching { store.undo() }
                    .onFailure { Actions.toast(context, context.getString(R.string.toast_config_bad)) }
                undoConfirm = false
            }
        },
    )
}

/**
 * Opens Accessibility settings so the user can switch HomeRedirectService on
 * or off. The checkmark re-reads the real state whenever we come back.
 */
@Composable
private fun HomeRedirectItem() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember { mutableStateOf(HomeRedirectService.isEnabled(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = HomeRedirectService.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    SettingsItem(
        selected = false,
        onClick = { Actions.openAccessibilitySettings(context) },
        headlineContent = { Text(stringResource(R.string.home_redirect)) },
        supportingContent = { Text(stringResource(R.string.home_redirect_sub)) },
        leadingContent = { Icon(AppIcons.Apps, contentDescription = null) },
        trailingContent = { CheckMark(checked = enabled) },
    )
}
