package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.SALVAGE_ID
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.SPOILER_BAR
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.ui.navigation.listCategories
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What "Hide story spoilers" takes out, run on the bundled data. */
class SpoilerTest {

    private val reached = MutableStateFlow<Int?>(null)
    private val reference = ReferenceRepository(
        readAsset = { File("src/main/assets/data/$it.json").readText() },
        storyReached = reached
    )

    private fun items(categoryId: String): List<ReferenceItem> =
        runBlocking { reference.observeItems(categoryId).first() }

    private fun String.inData(): Boolean = foldForSearch().let { name ->
        listCategories.filterNot { it.id.startsWith("torna_") }.any { category -> items(category.id).any { name in it.searchText } }
    }

    @Test
    fun nothingIsHiddenWhileTheSettingIsOff() = runBlocking {
        listCategories.forEach { assertEquals(it.id, reference.items(it.id), items(it.id)) }
        Campaign.entries.forEach { assertEquals(reference.maps(it), reference.observeMaps(it).first()) }
    }

    @Test
    fun aNameIsBlankedEverywhereUntilItsChapter() {
        reached.value = 3
        assertFalse("Mythra".inData())
        assertFalse("Land of Morytha".inData())
        reached.value = 4
        assertTrue("Mythra".inData())
        assertFalse("Land of Morytha".inData())
        reached.value = 8
        assertTrue("Land of Morytha".inData())
        assertFalse("Artifice Aion".inData())
        reached.value = 10
        assertTrue("Artifice Aion".inData())
    }

    @Test
    fun laterStoryStepsSayOnlyWhenTheyShow() {
        reached.value = 5
        val whole = runBlocking { reference.items(Categories.story.id) }
        items(Categories.story.id).zip(whole).forEach { (shown, item) ->
            assertEquals(item.id, shown.id)
            if (item.chapter!! <= 5) {
                assertEquals(item.steps.size, shown.steps.size)
                assertFalse(item.title, shown.title.startsWith(SPOILER_BAR + SPOILER_BAR))
            } else {
                assertEquals(SPOILER_BAR + SPOILER_BAR, shown.title)
                assertTrue(shown.steps.isEmpty() && shown.facts.isEmpty() && shown.links.isEmpty() && shown.maps.isEmpty())
                assertTrue(shown.detail, "hidden until" in shown.detail)
                assertFalse(shown.section!!, ":" in shown.section)
            }
        }
    }

    @Test
    fun hidingNeverDropsAnEntryOrChangesItsId() {
        reached.value = 1
        listCategories.forEach { category ->
            assertEquals(category.id, runBlocking { reference.items(category.id) }.map { it.id }, items(category.id).map { it.id })
        }
        runBlocking {
            Campaign.entries.forEach { campaign ->
                assertEquals(reference.bladeCharts(campaign).flatMap { it.nodeIds }, reference.observeBladeCharts(campaign).first().flatMap { it.nodeIds })
                assertEquals(reference.driverCharts(campaign).map { it.id }, reference.observeDriverCharts(campaign).first().map { it.id })
            }
            assertEquals(reference.salvagePoints().map { it.id }, reference.observeSalvage().first().map { it.first.id })
        }
        assertEquals(runBlocking { reference.salvagePoints() }.size, items(SALVAGE_ID).size)
    }

    @Test
    fun aHiddenBladeAndPlaceAreGoneFromChartsAndMaps() = runBlocking {
        reached.value = 6
        val nia = reference.observeBlades(Campaign.MAIN).first().single { it.id == "bl_1011" }
        assertEquals(SPOILER_BAR, nia.name)
        assertEquals(SPOILER_BAR, nia.weapon)
        val maps = reference.observeMaps(Campaign.MAIN).first().maps
        assertTrue(maps.none { "Morytha" in it.region && it.region.startsWith("Land") })
        assertTrue(maps.any { it.region == "Kingdom of Uraya" })
        // An entry can only point at a map that is still there.
        val foes = maps.flatMap { it.points }.filter { it.kind == MapKind.ENEMY }
        assertTrue(foes.any { it.name == SPOILER_BAR } && foes.any { it.name == "Sniping Brent" })
        listOf("Akhos", "Patroka", "Mikhail").forEach { boss -> assertTrue(boss, foes.none { boss in it.title || it.lines.any { line -> boss in line } }) }
        val shown = maps.map { it.id }.toSet()
        listCategories.filterNot { it.id.startsWith("torna_") }.forEach { category ->
            items(category.id).forEach { item -> item.maps.forEach { assertTrue("${item.id} ${it.mapId}", it.mapId in shown) } }
        }

        reached.value = 7
        assertNotEquals(SPOILER_BAR, reference.observeBlades(Campaign.MAIN).first().single { it.id == "bl_1011" }.name)
    }

    @Test
    fun theEndOfTornaStaysHiddenAfterTheMainStory() {
        reached.value = 11
        val story = items("torna_story")
        assertTrue(story.takeLast(3).all { it.title.startsWith(SPOILER_BAR) })
        assertFalse(story.first().title.startsWith(SPOILER_BAR))
    }
}
