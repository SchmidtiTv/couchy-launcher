package com.conreo.couchytv.ui.settings.wallpaper

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.withPhotoWallpaper
import com.conreo.couchytv.data.withVideoWallpaper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
internal class WallpaperPickers(val pickPhoto: () -> Unit, val pickVideo: () -> Unit)

@Composable
internal fun rememberWallpaperPickers(
    store: ConfigStore,
    activeProfileId: String,
    onWallpaperChanged: () -> Unit,
): WallpaperPickers {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var mediaOwner by rememberSaveable { mutableStateOf(activeProfileId) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            if (store.importPhoto(context, uri, mediaOwner)) onWallpaperChanged()
            else Actions.toast(context, resources.getString(R.string.profile_action_failed))
            store.collectUnusedPhotos()
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            scope.launch {
                runCatching { store.update(expectedProfileId = mediaOwner) { it.withVideoWallpaper(uri.toString()) } }
                    .onFailure { Actions.toast(context, resources.getString(R.string.profile_action_failed)) }
            }
        }
    }
    return WallpaperPickers(
        pickPhoto = {
            mediaOwner = activeProfileId
            context.openDocumentPicker(photoPicker, "image/*")
        },
        pickVideo = {
            mediaOwner = activeProfileId
            context.openDocumentPicker(videoPicker, "video/*")
        },
    )
}

private fun Context.openDocumentPicker(picker: ManagedActivityResultLauncher<Array<String>, Uri?>, mimeType: String) {
    runCatching { picker.launch(arrayOf(mimeType)) }
        .onFailure { Actions.toast(this, getString(R.string.toast_no_picker)) }
}

private suspend fun ConfigStore.importPhoto(context: Context, uri: Uri, profileId: String): Boolean {
    val (photoId, file) = newPhotoFile()
    try {
        return runCatching {
            withContext(Dispatchers.IO) {
                requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    file.outputStream().use { out -> input.copyTo(out) }
                }
            }
            update(expectedProfileId = profileId) { it.withPhotoWallpaper(photoId) }
        }.onFailure {
            if (it is CancellationException) throw it
            withContext(Dispatchers.IO) { file.delete() }
        }.isSuccess
    } finally {
        releasePhoto(photoId)
    }
}
