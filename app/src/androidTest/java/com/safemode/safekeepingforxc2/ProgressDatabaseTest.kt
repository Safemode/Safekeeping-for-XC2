package com.safemode.safekeepingforxc2

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.data.local.Xc2Database
import com.safemode.safekeepingforxc2.data.repository.BackupRepository
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ContentFilter
import com.safemode.safekeepingforxc2.data.repository.FavoritesRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The queries and the backup against a real SQLite, which the unit tests' fakes only imitate. */
@RunWith(AndroidJUnit4::class)
class ProgressDatabaseTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, Xc2Database::class.java).build()
    private val settingsFile = File(context.cacheDir, "test-${System.nanoTime()}.preferences_pb")
    private val settings = SettingsRepository(PreferenceDataStoreFactory.create { settingsFile })
    private val reference = ReferenceRepository(readAsset = { name ->
        context.assets.open("data/$name.json").bufferedReader().use { it.readText() }
    })
    private val checklists = ChecklistRepository(
        database.checklistProgressDao(), database.counterDao(), reference, flowOf(ContentFilter())
    )
    private val favorites = FavoritesRepository(database.favoriteDao())
    private val backup = BackupRepository(
        inTransaction = { block -> database.withTransaction { block() } },
        checklistDao = database.checklistProgressDao(),
        counterDao = database.counterDao(),
        favoriteDao = database.favoriteDao(),
        settingsRepository = settings,
        appVersion = "test",
        appVersionCode = 1
    )

    @After
    fun close() {
        database.close()
        settingsFile.delete()
    }

    @Test
    fun aWholeChartCanBeUnlockedAndReset() = runBlocking {
        val chart = reference.bladeCharts().first()
        checklists.setChecked("affinity_charts", chart.nodeIds, true)
        checklists.setCount("affinity_charts", chart.nodeIds.last(), 2, target = 5)
        assertEquals(chart.nodeIds.size - 1, checklists.observeChecked("affinity_charts").first().size)

        checklists.clearItems("affinity_charts", chart.nodeIds)
        assertTrue(checklists.observeChecked("affinity_charts").first().isEmpty())
        assertTrue(checklists.observeCounts("affinity_charts").first().isEmpty())
    }

    @Test
    fun aBackupSurvivesAResetAndRestore() = runBlocking {
        checklists.setChecked("uniques", "um_32", true)
        checklists.setCount("affinity_charts", "bl_1018/sp1_2", 3, target = 5)
        favorites.setFavorite("deeds", "deed_82", true)
        settings.setNewGamePlus(false)
        settings.setSwitch2(false)
        val file = backup.exportJson()

        backup.clearAllProgress()
        settings.setNewGamePlus(true)
        settings.setSwitch2(true)
        assertTrue(checklists.observeChecked("uniques").first().isEmpty())

        val counts = backup.restoreJson(file).getOrThrow()
        assertEquals(1, counts.checkedItems)
        assertEquals(setOf("um_32"), checklists.observeChecked("uniques").first())
        assertEquals(mapOf("bl_1018/sp1_2" to 3), checklists.observeCounts("affinity_charts").first())
        assertEquals(setOf("deed_82"), favorites.observeCategory("deeds").first())
        assertEquals(false, settings.newGamePlus.first())
        assertEquals(false, settings.switch2.first())
    }
}
