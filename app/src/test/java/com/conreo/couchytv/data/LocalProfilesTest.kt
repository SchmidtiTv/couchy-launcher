package com.conreo.couchytv.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class LocalProfilesTest {
    private val home = LauncherConfig(categories = listOf(CategoryCfg("favourites", "Favourites")), setupDone = true,
        sections = mapOf("video.app" to setOf("favourites")), order = mapOf("favourites" to listOf("video.app")),
        layout = LAYOUT_CAROUSEL, wallpaper = 4, spacing = 2, uiScale = 3)

    @Test fun legacyHomeIsAdoptedWithoutWritingOrResettingAnything() {
        val prefs = mutablePreferencesOf()
        ConfigChanges.update(prefs, home, home.copy(iconScale = 2), false)
        val before = prefs.toPreferences()
        assertEquals("default", LocalProfiles.directory(prefs, "Home")!!.activeId)
        assertEquals("Home", LocalProfiles.directory(prefs, "Home")!!.entries.single().name)
        assertEquals(before, prefs)
        assertEquals(home.copy(iconScale = 2), ConfigChanges.current(prefs, home))
    }

    @Test fun creationCopiesPreferencesButDoesNotSwitchHome() {
        val prefs = mutablePreferencesOf()
        val id = LocalProfiles.create(prefs, home, "Home", " Guest ", false)
        val d = LocalProfiles.directory(prefs, "Home")!!
        assertEquals("default", d.activeId)
        assertEquals("Guest", d.entries.last().name)
        assertEquals(home, LocalProfiles.readData(prefs, id)!!.config)
        assertEquals(home, ConfigChanges.current(prefs, home))
        assertNull(LocalProfiles.readData(prefs, id)!!.undo)
    }

    @Test fun easyViewOnlyChangesTheNewCopy() {
        val prefs = mutablePreferencesOf()
        val id = LocalProfiles.create(prefs, home, "Home", "Easy", true)
        val copied = LocalProfiles.readData(prefs, id)!!.config
        assertEquals(LAYOUT_GRID, copied.layout)
        assertEquals(3, copied.iconScale)
        assertEquals(3, copied.spacing)
        assertEquals(home.order, copied.order)
        assertEquals(home.wallpaper, copied.wallpaper)
        assertEquals(home.uiScale, copied.uiScale)
        assertEquals(home, ConfigChanges.current(prefs, home))
    }

    @Test fun switchingKeepsSeparateUndoAndSettingsThroughSerialization() {
        val prefs = mutablePreferencesOf()
        val changedHome = home.copy(spacing = 4)
        ConfigChanges.update(prefs, home, changedHome, true)
        val guest = LocalProfiles.create(prefs, changedHome, "Home", "Guest", false)
        LocalProfiles.switch(prefs, changedHome, "Home", guest)
        assertFalse(ConfigChanges.canUndo(prefs))
        val changedGuest = changedHome.copy(wallpaper = 1, iconScale = 3)
        ConfigChanges.update(prefs, changedHome, changedGuest, true)
        LocalProfiles.switch(prefs, changedGuest, "Home", "default")
        assertEquals(changedHome, ConfigChanges.current(prefs, home))
        assertTrue(ConfigChanges.undo(prefs, changedHome))
        assertEquals(home, ConfigChanges.current(prefs, home))
        LocalProfiles.switch(prefs, home, "Home", guest)
        assertEquals(changedGuest, ConfigChanges.current(prefs, home))
        assertTrue(ConfigChanges.undo(prefs, changedGuest))
        assertEquals(changedHome, ConfigChanges.current(prefs, home))
    }

    @Test fun inactiveAppScanStateIsKeptSoNewInstallsCanBeDetected() {
        val prefs = mutablePreferencesOf()
        val guest = LocalProfiles.create(prefs, home, "Home", "Guest", false)
        LocalProfiles.switch(prefs, home.copy(knownApps = setOf("new.app")), "Home", guest)
        assertEquals(home.knownApps, ConfigChanges.current(prefs, home).knownApps)
        assertTrue(ConfigChanges.current(prefs, home).setupDone)
        LocalProfiles.switch(prefs, home, "Home", "default")
        assertEquals(setOf("new.app"), ConfigChanges.current(prefs, home).knownApps)
    }

    @Test fun renameAndInactiveDeletionKeepCurrentPreferences() {
        val prefs = mutablePreferencesOf()
        val guest = LocalProfiles.create(prefs, home, "Home", "Guest", false)
        LocalProfiles.edit(prefs, "Home", "default", "Family", "\uD83C\uDFE0")
        assertEquals(LocalProfile("default", "Family", "\uD83C\uDFE0"), LocalProfiles.directory(prefs, "Home")!!.entries.first())
        LocalProfiles.delete(prefs, "Home", guest)
        assertEquals(1, LocalProfiles.directory(prefs, "Home")!!.entries.size)
        assertNull(prefs[LocalProfiles.dataKey(guest)])
        assertEquals(home, ConfigChanges.current(prefs, home))
        assertThrows(IllegalArgumentException::class.java) { LocalProfiles.delete(prefs, "Home", "default") }
    }

    @Test fun activeProfileCannotBeDeletedAndUnknownSwitchChangesNothing() {
        val prefs = mutablePreferencesOf()
        val id = LocalProfiles.create(prefs, home, "Home", "Guest", false)
        LocalProfiles.switch(prefs, home, "Home", id)
        val before = prefs.toPreferences()
        assertThrows(IllegalArgumentException::class.java) { LocalProfiles.delete(prefs, "Home", id) }
        assertThrows(IllegalArgumentException::class.java) { LocalProfiles.switch(prefs, home, "Home", "missing") }
        assertEquals(before, prefs)
    }

    @Test fun boundedProfilesAndNamesRejectWithoutMutating() {
        val prefs = mutablePreferencesOf()
        listOf("", " ", "x\ny", "x".repeat(33), "home").forEach { name ->
            assertThrows(IllegalArgumentException::class.java) { LocalProfiles.create(prefs, home, "Home", name, false) }
        }
        repeat(7) { LocalProfiles.create(prefs, home, "Home", "Person $it", false) }
        val before = prefs.toPreferences()
        assertThrows(IllegalArgumentException::class.java) { LocalProfiles.create(prefs, home, "Home", "Extra", false) }
        assertEquals(before, prefs)
    }

    @Test fun avatarsAreStoredAndBounded() {
        val prefs = mutablePreferencesOf()
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66"
        val id = LocalProfiles.create(prefs, home, "Home", "Kids", false, family)
        assertEquals(family, LocalProfiles.directory(prefs, "Home")!!.entries.last().avatar)
        val before = prefs.toPreferences()
        listOf(" x", "a\nb", "x".repeat(33)).forEach { bad ->
            assertThrows(IllegalArgumentException::class.java) { LocalProfiles.edit(prefs, "Home", id, "Kids", bad) }
            assertThrows(IllegalArgumentException::class.java) { LocalProfiles.create(prefs, home, "Home", "Other", false, bad) }
        }
        assertEquals(before, prefs)
        LocalProfiles.edit(prefs, "Home", id, "Kids", "")
        assertEquals("", LocalProfiles.directory(prefs, "Home")!!.entries.last().avatar)
    }

    @Test fun directoryWithoutAvatarsStillLoads() {
        val prefs = mutablePreferencesOf(LocalProfiles.KEY to """{"version":1,"activeId":"default","entries":[{"id":"default","name":"Home"}]}""")
        assertEquals(LocalProfile("default", "Home", ""), LocalProfiles.directory(prefs, "Home")!!.entries.single())
    }

    @Test fun unreadableOrFutureDirectoryIsKeptAndCannotBeOverwritten() {
        listOf("{}", "not json", Json.encodeToString(ProfileDirectory(version = 2, entries = listOf(LocalProfile("default", "Home"))))).forEach { raw ->
            val prefs = mutablePreferencesOf(LocalProfiles.KEY to raw)
            assertNull(LocalProfiles.directory(prefs, "Home"))
            assertThrows(IllegalArgumentException::class.java) { LocalProfiles.create(prefs, home, "Home", "Guest", false) }
            assertEquals(raw, prefs[LocalProfiles.KEY])
            assertEquals(home, ConfigChanges.current(prefs, home))
        }
    }

    @Test fun photosRemainImmutableAcrossCopiesAndUndo() {
        val prefs = mutablePreferencesOf()
        val first = "11111111-1111-1111-1111-111111111111"
        val second = "22222222-2222-2222-2222-222222222222"
        val photoHome = home.copy(useCustomWallpaper = true, photoId = first)
        val guest = LocalProfiles.create(prefs, photoHome, "Home", "Guest", false)
        LocalProfiles.switch(prefs, photoHome, "Home", guest)
        ConfigChanges.update(prefs, photoHome, photoHome.copy(photoId = second), true)
        LocalProfiles.switch(prefs, photoHome.copy(photoId = second), "Home", "default")
        assertEquals(first, ConfigChanges.current(prefs, home).photoId)
        LocalProfiles.switch(prefs, photoHome, "Home", guest)
        assertEquals(second, ConfigChanges.current(prefs, home).photoId)
        assertTrue(ConfigChanges.undo(prefs, photoHome.copy(photoId = second)))
        assertEquals(first, ConfigChanges.current(prefs, home).photoId)
        assertEquals(first, ConfigBackup.forRestore(home, photoHome, true).photoId)
        assertThrows(IllegalArgumentException::class.java) { ConfigBackup.validate(home.copy(photoId = "../../evil")) }
    }

    @Test fun indexStaysReadableWhenOneStoredProfileIsBroken() {
        val prefs = mutablePreferencesOf()
        val guest = LocalProfiles.create(prefs, home, "Home", "Guest", false)
        val other = LocalProfiles.create(prefs, home, "Home", "Other", false)
        val writtenByFutureBuild = prefs[LocalProfiles.dataKey(other)]!!.replace("\"wallpaper\":4", "\"wallpaper\":40")
        prefs[LocalProfiles.dataKey(other)] = writtenByFutureBuild
        assertEquals(3, LocalProfiles.directory(prefs, "Home")!!.entries.size)
        LocalProfiles.switch(prefs, home, "Home", other)
        assertEquals(40, ConfigChanges.current(prefs, home).wallpaper)
        prefs[LocalProfiles.dataKey(guest)] = "not json"
        val before = prefs.toPreferences()
        assertNotNull(LocalProfiles.directory(prefs, "Home"))
        assertThrows(IllegalArgumentException::class.java) { LocalProfiles.switch(prefs, home, "Home", guest) }
        assertEquals(before, prefs)
    }

    @Test fun indexDoesNotCarryProfileSettings() {
        val prefs = mutablePreferencesOf()
        LocalProfiles.create(prefs, home.copy(knownApps = (1..300).map { "app.$it" }.toSet()), "Home", "Guest", false)
        assertTrue(prefs[LocalProfiles.KEY]!!.length < 200)
    }

    @Test fun referencedPhotosCoverActiveUndoAndInactiveProfiles() {
        val prefs = mutablePreferencesOf()
        val a = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
        val b = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"
        val c = "cccccccc-cccc-cccc-cccc-cccccccccccc"
        assertEquals(emptySet<String>(), LocalProfiles.referencedPhotoIds(prefs))
        val withA = home.copy(photoId = a)
        ConfigChanges.update(prefs, home, withA, true)
        val guest = LocalProfiles.create(prefs, withA, "Home", "Guest", false)
        LocalProfiles.switch(prefs, withA, "Home", guest)
        ConfigChanges.update(prefs, withA, withA.copy(photoId = b), true)
        ConfigChanges.update(prefs, withA.copy(photoId = b), withA.copy(photoId = c), true)
        assertEquals(setOf(a, b, c), LocalProfiles.referencedPhotoIds(prefs))
        LocalProfiles.switch(prefs, withA.copy(photoId = c), "Home", "default")
        LocalProfiles.delete(prefs, "Home", guest)
        assertEquals(setOf(a), LocalProfiles.referencedPhotoIds(prefs))
    }

    @Test fun unreadableProfileBlocksPhotoCleanup() {
        val prefs = mutablePreferencesOf()
        val guest = LocalProfiles.create(prefs, home, "Home", "Guest", false)
        prefs[LocalProfiles.dataKey(guest)] = "not json"
        assertNull(LocalProfiles.referencedPhotoIds(prefs))
    }
}
