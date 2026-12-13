package com.conreo.couchytv.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.conreo.couchytv.R
import java.io.File
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import androidx.compose.runtime.Immutable

@Serializable
data class CategoryCfg(
    val id: String,
    val name: String,
)

@Immutable
@Serializable
data class LauncherConfig(
    val categories: List<CategoryCfg> = listOf(
        CategoryCfg("streaming", "Streaming"),
        CategoryCfg("games", "Games"),
        CategoryCfg("music", "Music"),
        CategoryCfg("apps", "Apps"),
    ),
    val sections: Map<String, Set<String>> = emptyMap(),
    val order: Map<String, List<String>> = emptyMap(),
    val hidden: Set<String> = emptySet(),
    val knownApps: Set<String> = emptySet(),
    val wallpaper: Int = 1,
    val useCustomWallpaper: Boolean = false,
    val photoId: String = "",
    val videoUri: String = "",
    val useVideoWallpaper: Boolean = false,
    val useBuiltinAerials: Boolean = false,
    val builtinSource: Int = 0,
    val videoSpeed: Int = 3,
    val accent: Int = 0,
    val h24: Boolean = true,
    val showHidden: Boolean = false,
    val setupDone: Boolean = false,
    val showStatusBar: Boolean = true,
    val vpnApp: String = "",
    val showVpnButton: Boolean = true,
    val statusBarGlass: Boolean = true,
    val statusBarCorner: Int = 0,
    val dateFormat: Int = 0,
    val scrimMode: Int = SCRIM_TOP,
    val showCategoryNames: Boolean = true,
    val showAppLabels: Boolean = true,
    val spacing: Int = 1,
    val iconScale: Int = 1,
    val cornerRadius: Int = 3,
    val uiScale: Int = 0,
    val edgeMargin: Int = 0,
    val language: String = "",
    val layout: Int = LAYOUT_DOCK,
)

val LauncherConfig.hasVideoWallpaper: Boolean
    get() = useBuiltinAerials || (useVideoWallpaper && videoUri.isNotEmpty())

fun LauncherConfig.withPresetWallpaper(index: Int) =
    copy(wallpaper = index, useCustomWallpaper = false, useVideoWallpaper = false, useBuiltinAerials = false)

fun LauncherConfig.withPhotoWallpaper(photoId: String) =
    copy(photoId = photoId, useCustomWallpaper = true, useVideoWallpaper = false, useBuiltinAerials = false)

fun LauncherConfig.withVideoWallpaper(uri: String) =
    copy(videoUri = uri, useVideoWallpaper = true, useCustomWallpaper = false, useBuiltinAerials = false)

fun LauncherConfig.withBuiltinAerials() =
    copy(useBuiltinAerials = true, useVideoWallpaper = false, useCustomWallpaper = false)

const val LAYOUT_CAROUSEL = 0
const val LAYOUT_GRID = 1
const val LAYOUT_DOCK = 2

const val SCRIM_TOP_BOTTOM = 0
const val SCRIM_TOP = 1
const val SCRIM_BOTTOM = 2
const val SCRIM_FULL = 3
const val SCRIM_OFF = 4

val DATE_FORMATS = listOf("", "EEE d", "EEE d MMM", "d MMM yyyy", "dd/MM", "MM/dd", "yyyy-MM-dd")

val LANGUAGES = listOf(
    "",
    "zh", "es", "ja", "de", "fr",
    "pt", "ru", "ko", "ar", "it",
    "tr", "pl", "nl", "hi", "th", "in", "vi",
)

private val Context.dataStore by preferencesDataStore(name = "launcher")

class ConfigStore(private val context: Context) {
    private fun homeName() = context.getString(R.string.profile_home)

    val state: Flow<LauncherState> = context.dataStore.data.map { prefs ->
        LauncherState(ConfigChanges.current(prefs, initialConfig()), LocalProfiles.directory(prefs, homeName()))
    }.flowOn(Dispatchers.Default).distinctUntilChanged()
    val flow: Flow<LauncherConfig> = state.map { it.config }.distinctUntilChanged()

    val canUndo: Flow<Boolean> = context.dataStore.data.map(ConfigChanges::canUndo)
        .flowOn(Dispatchers.Default).distinctUntilChanged()

    private fun initialConfig() = LauncherConfig(categories = defaultCategories(context))

    private fun defaultCategories(ctx: Context) = listOf(
        CategoryCfg("streaming", ctx.getString(R.string.cat_streaming)),
        CategoryCfg("games", ctx.getString(R.string.cat_games)),
        CategoryCfg("music", ctx.getString(R.string.cat_music)),
        CategoryCfg("apps", ctx.getString(R.string.cat_apps)),
    )

    suspend fun update(recordUndo: Boolean = true, expectedProfileId: String? = null, transform: (LauncherConfig) -> LauncherConfig) {
        context.dataStore.edit { prefs ->
            if (expectedProfileId != null) check(activeId(prefs) == expectedProfileId)
            val current = ConfigChanges.current(prefs, initialConfig())
            ConfigChanges.update(prefs, current, transform(current), recordUndo)
        }
    }

    suspend fun addNewApps(installed: Set<String>, profileId: String) {
        try {
            update(recordUndo = false, expectedProfileId = profileId) { it.withNewApps(installed) }
        } catch (_: IllegalStateException) {
        }
    }

    suspend fun restore(backup: LauncherConfig, keepWallpaper: Boolean, expectedProfileId: String? = null) = update(expectedProfileId = expectedProfileId) {
        ConfigBackup.forRestore(backup, it, keepWallpaper)
    }

    suspend fun undo(): Boolean {
        var restored = false
        context.dataStore.edit { prefs -> restored = ConfigChanges.undo(prefs, ConfigChanges.current(prefs, initialConfig())) }
        return restored
    }

    suspend fun createProfile(name: String, avatar: String, easyView: Boolean) {
        context.dataStore.edit { prefs -> LocalProfiles.create(prefs, ConfigChanges.current(prefs, initialConfig()), homeName(), name, easyView, avatar) }
    }

    suspend fun switchProfile(id: String) {
        context.dataStore.edit { prefs -> LocalProfiles.switch(prefs, ConfigChanges.current(prefs, initialConfig()), homeName(), id) }
    }

    suspend fun editProfile(id: String, name: String, avatar: String) {
        context.dataStore.edit { prefs -> LocalProfiles.edit(prefs, homeName(), id, name, avatar) }
    }

    suspend fun deleteProfile(id: String) {
        context.dataStore.edit { prefs -> LocalProfiles.delete(prefs, homeName(), id) }
        collectUnusedPhotos()
    }

    private fun activeId(prefs: androidx.datastore.preferences.core.Preferences) =
        LocalProfiles.directory(prefs, homeName())?.activeId ?: LocalProfiles.DEFAULT_ID

    fun newPhotoFile(): Pair<String, File> {
        val id = java.util.UUID.randomUUID().toString()
        pendingPhotos += id
        return id to photoFile(id)
    }

    fun releasePhoto(id: String) {
        pendingPhotos -= id
    }

    suspend fun collectUnusedPhotos() = withContext(Dispatchers.IO) {
        gcLock.withLock {
            val files = context.filesDir.listFiles { f -> PHOTO_FILE.matches(f.name) }.orEmpty()
            if (files.isEmpty()) return@withLock
            // Order matters: files, then reservations, then settings, so a pick committing meanwhile is seen.
            val reserved = synchronized(pendingPhotos) { pendingPhotos.toSet() }
            val used = LocalProfiles.referencedPhotoIds(context.dataStore.data.first()) ?: return@withLock
            files.forEach { f ->
                val id = PHOTO_FILE.matchEntire(f.name)!!.groupValues[1]
                if (id !in used && id !in reserved) f.delete()
            }
        }
    }

    fun photoFile(id: String) = File(context.filesDir, if (id.isEmpty()) "wallpaper.jpg" else "wallpaper-$id.jpg")

    private companion object {
        val PHOTO_FILE = Regex("wallpaper-([a-f0-9-]{36})\\.jpg")
        val pendingPhotos: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
        val gcLock = Mutex()
    }
}
