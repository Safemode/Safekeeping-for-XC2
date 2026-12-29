package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.backup.BackupCodec
import com.safemode.safekeepingforxc2.data.backup.BackupFile
import com.safemode.safekeepingforxc2.data.local.ChecklistProgressEntity
import com.safemode.safekeepingforxc2.data.local.CounterEntity
import com.safemode.safekeepingforxc2.data.local.FavoriteEntity
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.reference.ThemePreference
import com.safemode.safekeepingforxc2.data.repository.BackupRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {

    /** One install of the app, database and settings together. */
    private class Install {
        val checklists = FakeChecklistDao()
        val counters = FakeCounterDao()
        val favorites = FakeFavoriteDao()
        val settings = SettingsRepository(FakeDataStore())
        val backup = BackupRepository(
            inTransaction = { it() },
            checklistDao = checklists,
            counterDao = counters,
            favoriteDao = favorites,
            settingsRepository = settings,
            appVersion = "1.0.0",
            appVersionCode = 1
        )
    }

    @Test
    fun `a backup restores everything on another install`() = runTest {
        val old = Install().apply {
            checklists.upsert(ChecklistProgressEntity("uniques", "um_32", true, 10))
            checklists.upsert(ChecklistProgressEntity("uniques", "um_33", false, 11))
            counters.upsert(CounterEntity("affinity_charts", "bl_1018/sp1_2", 3, 12))
            favorites.upsert(FavoriteEntity("deeds", "deed_82", 13))
            settings.setTheme(ThemePreference.MIDNIGHT)
            settings.setExpansionPass(false)
            settings.setShowMap(false)
            settings.setHomeOrder(listOf("uniques", "story"))
            settings.setHideFound("uniques", true)
            settings.setSectionsOpen("uniques", listOf("Argentum Trade Guild", "Gormott Province"), open = false)
            settings.setStoryReached(StoryChapter.FIVE)
            settings.setChecklistSort("uniques", "LEVEL")
            settings.setPullGroup(4)
            settings.setPullNewGamePlus(true)
        }
        val new = Install().apply {
            checklists.upsert(ChecklistProgressEntity("story", "story_01_01", true, 1))
        }

        val counts = new.backup.restoreJson(old.backup.exportJson()).getOrThrow()

        assertEquals(1, counts.checkedItems)
        assertEquals(1, counts.counters)
        assertEquals(1, counts.favorites)
        assertTrue(counts.settingsRestored)
        // Replaced, not merged: what the new install had is gone.
        assertEquals(old.checklists.rows.value, new.checklists.rows.value)
        assertEquals(old.counters.rows.value, new.counters.rows.value)
        assertEquals(old.favorites.rows.value, new.favorites.rows.value)
        assertEquals(old.settings.snapshot(), new.settings.snapshot())
        assertEquals(ThemePreference.MIDNIGHT, new.settings.theme.first())
        assertFalse(new.settings.contentFilter.first().expansionPass)
        assertFalse(new.settings.showMap.first())
        assertEquals(SettingsRepository.PullPlan(group = 4, newGamePlus = true), new.settings.pullPlan.first())
    }

    @Test
    fun `restoring leaves nothing of what was there before`() = runTest {
        val empty = Install().backup.exportJson()
        val install = Install().apply {
            settings.setGotItem("collectibles/c1", setOf("quests_side/q1"), got = true)
            settings.setPlannerBlades(setOf("bl_1001"))
            settings.setPlannerFullyGrown(true)
            settings.setTheme(ThemePreference.DARK)
            settings.setStoryReached(StoryChapter.FIVE)
        }
        assertTrue(install.backup.restoreJson(empty).getOrThrow().settingsRestored)
        // Showing spoilers can't be taken back, so only a backup that says so turns them on.
        assertEquals(SettingsRepository.Snapshot(storyReached = 5), install.settings.snapshot())

        val off = Install().apply { settings.setStoryReached(null) }.backup.exportJson()
        install.backup.restoreJson(off)
        assertNull(install.settings.storyReached.first())
    }

    @Test
    fun `a backup without settings keeps the ones there but not the shopping ticks`() = runTest {
        val install = Install().apply {
            settings.setTheme(ThemePreference.DARK)
            settings.setGotItem("collectibles/c1", setOf("quests_side/q1"), got = true)
        }
        assertTrue(install.backup.restoreJson("""{"format":"safekeeping-for-xc2-backup","version":1}""").isSuccess)
        assertEquals(ThemePreference.DARK, install.settings.theme.first())
        assertTrue(install.settings.gotItems.first().isEmpty())
    }

    @Test
    fun `a file that is not a backup is refused and changes nothing`() = runTest {
        val install = Install().apply { checklists.upsert(ChecklistProgressEntity("story", "a", true, 1)) }

        listOf("", "hello", "{}", "[]", """{"format":"safekeeping-for-ffx-backup","version":1}""").forEach {
            assertTrue(it, install.backup.restoreJson(it).isFailure)
        }
        assertEquals(1, install.checklists.rows.value.size)
    }

    @Test
    fun `a backup from a newer version says so`() {
        val newer = BackupCodec.encode(BackupFile(version = 2))
        assertTrue(BackupCodec.decode(newer).exceptionOrNull()?.message.orEmpty().contains("newer version"))
    }

    @Test
    fun `an unknown theme is skipped rather than failing the restore`() = runTest {
        val install = Install()
        val json = """{"format":"safekeeping-for-xc2-backup","version":1,"settings":{"theme":"NEON","showHelp":false}}"""
        assertTrue(install.backup.restoreJson(json).isSuccess)
        assertEquals(ThemePreference.DEFAULT, install.settings.theme.first())
        assertFalse(install.settings.showHelp.first())
    }

    @Test
    fun `clearing progress keeps the settings`() = runTest {
        val install = Install().apply {
            checklists.upsert(ChecklistProgressEntity("story", "a", true, 1))
            counters.upsert(CounterEntity("affinity_charts", "b", 1, 1))
            favorites.upsert(FavoriteEntity("story", "a", 1))
            settings.setTheme(ThemePreference.DARK)
            settings.setGotItem("collectibles/c1", setOf("quests_side/q1"), got = true)
        }
        install.backup.clearAllProgress()
        assertTrue(install.settings.gotItems.first().isEmpty())
        assertTrue(install.checklists.rows.value.isEmpty())
        assertTrue(install.counters.rows.value.isEmpty())
        assertTrue(install.favorites.rows.value.isEmpty())
        assertEquals(ThemePreference.DARK, install.settings.theme.first())
    }
}
