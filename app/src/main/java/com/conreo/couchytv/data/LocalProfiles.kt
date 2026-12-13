package com.conreo.couchytv.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** One entry of the small profile index: only what the UI needs on every recomposition. */
@Serializable
data class LocalProfile(val id: String, val name: String)

@Serializable
data class ProfileDirectory(val version: Int = 1, val activeId: String = "default", val entries: List<LocalProfile>)

/** Settings of an inactive profile, stored under its own key and only decoded when switching to it. */
@Serializable
internal data class ProfileData(val config: LauncherConfig, val undo: LauncherConfig? = null)

data class LauncherState(val config: LauncherConfig, val profiles: ProfileDirectory?) {
    val activeProfileId: String get() = profiles?.activeId ?: LocalProfiles.DEFAULT_ID
}

/**
 * The active profile lives in the original config/undo keys, so old installs stay compatible.
 * The index (ids + names) is tiny and read on every DataStore emission; each inactive profile's
 * settings sit in their own key and are only decoded on switch. All changes share one DataStore edit.
 */
internal object LocalProfiles {
    const val MAX_PROFILES = 8
    const val DEFAULT_ID = "default"
    val KEY = stringPreferencesKey("profiles_index")
    private const val DATA_PREFIX = "profile_data_"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val idPattern = Regex("default|[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")

    fun dataKey(id: String) = stringPreferencesKey(DATA_PREFIX + id)

    private fun save(prefs: MutablePreferences, directory: ProfileDirectory) {
        prefs[KEY] = json.encodeToString(directory)
    }

    /** Null means the index exists but cannot be read; it is then left untouched. */
    fun directory(prefs: Preferences, homeName: String): ProfileDirectory? {
        val raw = prefs[KEY] ?: return ProfileDirectory(entries = listOf(LocalProfile(DEFAULT_ID, homeName)))
        return runCatching {
            json.decodeFromString<ProfileDirectory>(raw).also { d ->
                require(d.version == 1 && d.entries.size in 1..MAX_PROFILES)
                require(d.entries.map { it.id }.toSet().size == d.entries.size)
                require(d.entries.any { it.id == DEFAULT_ID } && d.entries.any { it.id == d.activeId })
                require(d.entries.map { it.name.lowercase(Locale.ROOT) }.toSet().size == d.entries.size)
                d.entries.forEach { p ->
                    require(p.id.matches(idPattern) && validName(p.name))
                    // Presence only: decoding every profile here would run on each settings change.
                    if (p.id != d.activeId) require(prefs.contains(dataKey(p.id)))
                }
            }
        }.getOrNull()
    }

    fun validName(name: String) = name == name.trim() && name.isNotEmpty() && name.length <= 32 && name.none { it.isISOControl() }

    fun readData(prefs: Preferences, id: String): ProfileData? =
        prefs[dataKey(id)]?.let { runCatching { json.decodeFromString<ProfileData>(it) }.getOrNull() }

    private fun writeData(prefs: MutablePreferences, id: String, data: ProfileData) {
        prefs[dataKey(id)] = json.encodeToString(data)
    }

    fun create(prefs: MutablePreferences, current: LauncherConfig, homeName: String, name: String, easyView: Boolean): String {
        val d = requireNotNull(directory(prefs, homeName))
        require(d.entries.size < MAX_PROFILES)
        val clean = name.trim()
        require(validName(clean) && d.entries.none { it.name.equals(clean, ignoreCase = true) })
        val id = UUID.randomUUID().toString()
        val copy = if (easyView) current.copy(layout = LAYOUT_GRID, iconScale = 3, spacing = 3, showAppLabels = true, showCategoryNames = true) else current
        writeData(prefs, id, ProfileData(copy))
        save(prefs, d.copy(entries = d.entries + LocalProfile(id, clean)))
        return id
    }

    fun switch(prefs: MutablePreferences, current: LauncherConfig, homeName: String, targetId: String) {
        val d = requireNotNull(directory(prefs, homeName))
        if (targetId == d.activeId) return
        require(d.entries.any { it.id == targetId })
        val target = requireNotNull(readData(prefs, targetId))
        writeData(prefs, d.activeId, ProfileData(current, ConfigChanges.undoConfig(prefs)))
        prefs.remove(dataKey(targetId))
        save(prefs, d.copy(activeId = targetId))
        ConfigChanges.replaceForProfile(prefs, target.config.copy(setupDone = current.setupDone), target.undo)
    }

    fun rename(prefs: MutablePreferences, homeName: String, id: String, name: String) {
        val d = requireNotNull(directory(prefs, homeName))
        val clean = name.trim()
        require(d.entries.any { it.id == id } && validName(clean))
        require(d.entries.none { it.id != id && it.name.equals(clean, ignoreCase = true) })
        save(prefs, d.copy(entries = d.entries.map { if (it.id == id) it.copy(name = clean) else it }))
    }

    fun delete(prefs: MutablePreferences, homeName: String, id: String) {
        val d = requireNotNull(directory(prefs, homeName))
        require(id != DEFAULT_ID && id != d.activeId && d.entries.any { it.id == id })
        save(prefs, d.copy(entries = d.entries.filterNot { it.id == id }))
        prefs.remove(dataKey(id))
    }

    /**
     * Photo IDs any profile or undo point can still show, or null when a stored profile
     * cannot be read: then nothing may be deleted, because its references are unknown.
     */
    fun referencedPhotoIds(prefs: Preferences): Set<String>? {
        val ids = mutableSetOf<String>()
        listOfNotNull(prefs[ConfigChanges.CONFIG], ConfigChanges.rawUndo(prefs)).forEach { raw ->
            ids += ConfigChanges.decode(raw)?.photoId ?: return null
        }
        prefs.asMap().keys.filter { it.name.startsWith(DATA_PREFIX) }.forEach { key ->
            val data = readData(prefs, key.name.removePrefix(DATA_PREFIX)) ?: return null
            ids += data.config.photoId
            data.undo?.let { ids += it.photoId }
        }
        return ids - ""
    }
}
