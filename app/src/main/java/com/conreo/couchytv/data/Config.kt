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
    /** package -> section ids the user assigned (an app may be in several) */
    val sections: Map<String, Set<String>> = emptyMap(),
    /** category id -> explicit package order */
    val order: Map<String, List<String>> = emptyMap(),
    val hidden: Set<String> = emptySet(),
    /** packages seen on the last scan — new installs are auto-added to the first section */
    val knownApps: Set<String> = emptySet(),
    val wallpaper: Int = 1, // Aurora
    val useCustomWallpaper: Boolean = false,
    /** Empty keeps the legacy wallpaper.jpg; new photos use immutable, shared-safe file IDs. */
    val photoId: String = "",
    /** video wallpaper: persisted content-URI of a local video, looped muted */
    val videoUri: String = "",
    val useVideoWallpaper: Boolean = false,
    /** built-in aerials source */
    val useBuiltinAerials: Boolean = false,
    /** which built-in collection (index into BuiltinAerials.SOURCES; 0 = all) */
    val builtinSource: Int = 0,
    /** video wallpaper playback speed: index into VIDEO_SPEEDS */
    val videoSpeed: Int = 3, // 1x
    val accent: Int = 0,
    val h24: Boolean = true,
    val showHidden: Boolean = false,
    val setupDone: Boolean = false,
    // ----- status bar -----
    val showStatusBar: Boolean = true,
    /** package of the app the VPN icon opens; empty = system VPN settings */
    val vpnApp: String = "",
    val showVpnButton: Boolean = true,
    /** wrap the status-bar icons in the same glass panel as dock mode */
    val statusBarGlass: Boolean = true,
    /** status pill corners: 0 = same as the dock panel, 1..5 = CORNER_RADII[0..4] */
    val statusBarCorner: Int = 0, // Same as dock
    /** index into DATE_FORMATS; 0 = no date shown */
    val dateFormat: Int = 0,
    // ----- display options -----
    /** wallpaper dimming: one of the SCRIM_* modes */
    val scrimMode: Int = SCRIM_TOP,
    val showCategoryNames: Boolean = true,
    val showAppLabels: Boolean = true,
    /** spacing step 0..4 (see GAP_SIZES) */
    val spacing: Int = 1, // Small
    /** icon size step 0..4 (see ICON_SIZES) */
    val iconScale: Int = 1, // Small
    /** icon/panel corner roundness step 0..4 (see CORNER_RADII) */
    val cornerRadius: Int = 3, // Large
    /** UI scale: 0 = Auto (compact high-DPI TVs), 1..5 = fixed (see UI_SCALES) */
    val uiScale: Int = 0, // Auto
    /** extra margin for TVs that crop the picture edges (overscan): index into EDGE_MARGINS */
    val edgeMargin: Int = 0, // Off
    /** language code (e.g. "fr", "de"); empty = system default */
    val language: String = "",
    /** 0 = carousel (fixed selection), 1 = grid, 2 = dock */
    val layout: Int = 2, // Dock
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

/** Status bar date formats (SimpleDateFormat patterns); index 0 = off. */
val DATE_FORMATS = listOf("", "EEE d", "EEE d MMM", "d MMM yyyy", "dd/MM", "MM/dd", "yyyy-MM-dd")

/** Sorted by user base — the display name is localized in the UI via string resource. */
val LANGUAGES = listOf(
    "",     // system default
    "zh", "es", "ja", "de", "fr",   // tier 1
    "pt", "ru", "ko", "ar", "it",   // tier 2
    "tr", "pl", "nl", "hi", "th", "in", "vi", // tier 3
)

private val Context.dataStore by preferencesDataStore(name = "launcher")

class ConfigStore(private val context: Context) {

    private fun homeName() = context.getString(R.string.profile_home)

    // Decoding runs off the main thread; collectors in composition would otherwise parse
    // JSON on Main for every settings write (each move-mode step, each display option).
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
            // An unreadable profile index falls back to Home, exactly like LauncherState does,
            // so app scans and wallpaper picks keep working instead of failing every time.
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

    suspend fun createProfile(name: String, easyView: Boolean) {
        context.dataStore.edit { prefs -> LocalProfiles.create(prefs, ConfigChanges.current(prefs, initialConfig()), homeName(), name, easyView) }
    }

    suspend fun switchProfile(id: String) {
        context.dataStore.edit { prefs -> LocalProfiles.switch(prefs, ConfigChanges.current(prefs, initialConfig()), homeName(), id) }
    }

    suspend fun renameProfile(id: String, name: String) {
        context.dataStore.edit { prefs -> LocalProfiles.rename(prefs, homeName(), id, name) }
    }

    suspend fun deleteProfile(id: String) {
        context.dataStore.edit { prefs -> LocalProfiles.delete(prefs, homeName(), id) }
        collectUnusedPhotos()
    }

    private fun activeId(prefs: androidx.datastore.preferences.core.Preferences) =
        LocalProfiles.directory(prefs, homeName())?.activeId ?: LocalProfiles.DEFAULT_ID

    /** A new photo file for the wallpaper; its ID stays reserved until [releasePhoto]. */
    fun newPhotoFile(): Pair<String, File> {
        val id = java.util.UUID.randomUUID().toString()
        pendingPhotos += id
        return id to photoFile(id)
    }

    fun releasePhoto(id: String) {
        pendingPhotos -= id
    }

    /**
     * Deletes wallpaper-<uuid>.jpg files no profile, undo point or pick in progress refers to.
     * The legacy wallpaper.jpg is never touched. Order matters: list files, then snapshot the
     * reservations, then read the settings, so a pick that commits meanwhile is always seen.
     */
    suspend fun collectUnusedPhotos() = withContext(Dispatchers.IO) {
        gcLock.withLock {
            val files = context.filesDir.listFiles { f -> PHOTO_FILE.matches(f.name) }.orEmpty()
            if (files.isEmpty()) return@withLock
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
