package com.safemode.safekeepingforxc2

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.MapData
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.data.reference.MapGroup
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.linkSpans
import com.safemode.safekeepingforxc2.data.reference.pointsAbout
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ContentFilter
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.MapMemory
import com.safemode.safekeepingforxc2.domain.MapView
import com.safemode.safekeepingforxc2.ui.screens.maps.MapViewport
import com.safemode.safekeepingforxc2.ui.screens.maps.MapsUiState
import com.safemode.safekeepingforxc2.ui.screens.maps.MapsViewModel
import com.safemode.safekeepingforxc2.ui.screens.maps.bounds
import com.safemode.safekeepingforxc2.ui.screens.maps.pick
import com.safemode.safekeepingforxc2.ui.screens.maps.search
import com.safemode.safekeepingforxc2.ui.screens.maps.stacks
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapsTest {
    private val reference = bundledReference()
    private val data = runBlocking { reference.maps() }
    private val points = data.maps.flatMap { it.points }
    private val torna = runBlocking { reference.maps(Campaign.TORNA) }
    private val tornaPoints = torna.maps.flatMap { it.points }

    @Test
    fun `maps are well formed`() {
        assertEquals(76, data.maps.size)
        assertEquals(9, torna.maps.size)
        wellFormed(data)
        wellFormed(torna)
    }

    private fun wellFormed(data: MapData) {
        val points = data.maps.flatMap { it.points }
        assertEquals(data.maps.size, data.maps.map { it.id }.toSet().size)
        assertEquals("two maps read the same", data.maps.size, data.maps.map { it.region to it.name }.toSet().size)
        data.maps.forEach { map ->
            assertTrue("${map.id} has no points", map.points.isNotEmpty())
            val (left, top, right, bottom) = map.art
            assertTrue("${map.id} has a bad picture area", 0f <= left && left < right && right <= 1000f && 0f <= top && top < bottom && bottom <= 1000f)
            assertEquals("${map.id} has a point twice", map.points.size, map.points.toSet().size)
            assertTrue(map.points.all { it.x in 0f..1000f && it.y in 0f..1000f })
        }
        val regions = data.maps.map { it.region }
        assertEquals("a region is split", regions.distinct().size, regions.zipWithNext().count { (a, b) -> a != b } + 1)
        assertEquals(emptySet<String>(), points.map { it.kindId }.toSet() - MapKind.entries.map { it.id }.toSet())
    }

    @Test
    fun `every map has its picture and no picture is left over`() {
        val files = File("src/main/assets/maps").listFiles().orEmpty().map { it.name }.toSet()
        assertEquals((data.maps + torna.maps).map { "${it.id}.webp" }.toSet(), files)
    }

    @Test
    fun `maps hold what the lists count`() = runBlocking {
        val counts = points.groupingBy { it.kind }.eachCount()
        // One Forestry point in Tantal has no known place.
        assertEquals(1033, points.count { it.kind.isCollection })
        assertEquals(reference.items("uniques").size, counts[MapKind.UNIQUE])
        assertEquals(reference.items("salvage").size, counts[MapKind.SALVAGE])
        assertEquals(reference.items("heart_to_hearts").size, counts[MapKind.HEART])
        assertEquals(reference.items("secret_areas").size, counts[MapKind.SECRET])
    }

    @Test
    fun `every shop on a map opens its entry`() = runBlocking {
        val services = points.filter { it.kind.group == MapGroup.SERVICES }
        assertTrue(services.all { it.categoryId == "shops" })
        val shops = reference.items("shops").associateBy { it.id }
        val named = mapOf(MapKind.SHOP to "Shop", MapKind.EXCHANGE to "Exchange", MapKind.REFINERY to "Aux core refining", MapKind.INN to "Inn")
        services.forEach { assertTrue(it.title, shops.getValue(it.itemId!!).location.startsWith(named.getValue(it.kind))) }
        // FrontierNav has no place for the bards, the Land of Challenge or the cafe that moves with the story.
        val unplaced = shops.values.filter { it.maps.isEmpty() }
        assertEquals(12, unplaced.count { it.title.startsWith("Traveling Bard") })
        assertEquals(3, unplaced.count { it.section == "Land of Challenge" })
        assertEquals(16, unplaced.size)
    }

    @Test
    fun `enemies say their level and open their Bestiary entry`() = runBlocking {
        val enemies = points.filter { it.kind == MapKind.ENEMY }
        assertTrue(enemies.size > 3000)
        assertTrue(enemies.all { "Lv. " in it.lines.first() })
        assertTrue(enemies.all { it.categoryId == null || it.categoryId == "bestiary" })
        // Those without an entry are soldiers and the like, who only turn up in quests and the story.
        assertTrue(enemies.count { it.entry != null } > 2700)
        // Checked by hand in the list of unique monsters.
        fun lines(name: String) = enemies.filter { it.name == name }.flatMap { it.lines }
        assertTrue("Only in clear weather" in lines("Sniping Brent"))
        assertTrue("Only in aurora weather" in lines("Jadeite Polly"))
        assertTrue("Only in falling leaves weather" in lines("Soothsayer Gerald"))
        assertTrue("Only in Ether mist weather" in lines("Cloud Sea King Ken"))
    }

    @Test
    fun `the legend keeps each group together`() {
        val groups = MapKind.entries.map { it.group }
        assertEquals(MapGroup.entries, groups.zipWithNext().filter { (a, b) -> a != b }.map { it.second }.let { listOf(groups.first()) + it })
        MapKind.entries.filter { it.group != MapGroup.SERVICES }.forEach { kind ->
            assertTrue(kind.label, (points + tornaPoints).any { it.kind == kind })
        }
    }

    @Test
    fun `Torna's maps hold what its lists count`() = runBlocking {
        val counts = tornaPoints.groupingBy { it.kind }.eachCount()
        assertTrue(tornaPoints.all { it.dlc && it.categoryId?.startsWith("torna_") != false })
        assertTrue(torna.links.all { Campaign.of(it.categoryId) == Campaign.TORNA })
        assertEquals(reference.items("torna_uniques").size, counts[MapKind.UNIQUE])
        val stones = listOf(MapKind.SLATE, MapKind.BARNEY, MapKind.CORE)
        assertEquals(reference.items("torna_secrets").size, stones.sumOf { counts[it] ?: 0 })
        assertEquals("the barrels \"A Rare Sense of Justice\" asks for", 85, counts[MapKind.BARREL])
        val listed = setOf("torna_uniques", "torna_secrets", "torna_collection_points", "torna_locations")
        val unplaced = listed.flatMap { reference.items(it) }.filter { it.maps.isEmpty() }
        // The game marks no place for the camps that are part of another landmark.
        assertEquals(6, unplaced.size)
        assertTrue(unplaced.all { "Camp" in it.title })
    }

    @Test
    fun `every point and name leads to an entry`() = runBlocking {
        val ids = Categories.all.associate { category -> category.id to reference.items(category.id).map { it.id }.toSet() }
        val broken = (points.mapNotNull { it.entry } + data.links + tornaPoints.mapNotNull { it.entry } + torna.links).filter { it.itemId !in ids[it.categoryId].orEmpty() }
        assertEquals(emptyList<EntryLink>(), broken)
        listOf(data, torna).forEach { data ->
            val lines = data.maps.flatMap { it.points }.flatMap { it.lines }.distinct()
            val shown = lines.flatMap { it.linkSpans(data.links) }.map { it.link }.toSet()
            assertEquals(emptySet<EntryLink>(), data.links.toSet() - shown)
        }
    }

    /** An entry's map buttons say how many points they will pick out. */
    @Test
    fun `entries and maps agree`() = runBlocking {
        val maps = (data.maps + torna.maps).associateBy { it.id }
        var spots = 0
        Categories.all.forEach { category ->
            reference.items(category.id).forEach { item ->
                item.maps.forEach { spot ->
                    val map = maps.getValue(spot.mapId)
                    assertEquals("${item.title} on ${map.id}", spot.points, spot.focus(category.id, item.id).let { (if (map in torna.maps) torna else data).pointsAbout(map, it.categoryId, it.itemId).size })
                    spots++
                }
            }
        }
        assertTrue(spots > 1000)
        val unplaced = listOf("locations", "secret_areas", "uniques", "salvage", "heart_to_hearts", "collection_points")
            .flatMap { reference.items(it) }.filter { it.maps.isEmpty() }
        assertEquals(emptyList<String>(), unplaced.map { it.title })
    }

    @Test
    fun `every chest on a map has an entry that says what is in it`() = runBlocking {
        listOf(points to "chests", tornaPoints to "torna_chests").forEach { (points, list) ->
            val chests = points.filter { it.kind == MapKind.TREASURE }
            assertTrue(chests.all { it.categoryId == list && it.canTick })
            val entries = reference.items(list)
            assertEquals(entries.map { it.id }.toSet(), chests.map { it.itemId }.toSet())
            assertTrue(entries.all { it.steps.isNotEmpty() && it.maps.isNotEmpty() })
            assertEquals("two chests share a name", entries.size, entries.map { it.section to it.title }.toSet().size)
        }
    }

    /** These say where in words, so their buttons lead to the place they name. */
    @Test
    fun `entries that name a place lead to it`() = runBlocking {
        suspend fun placed(list: String) = reference.items(list).count { it.maps.isNotEmpty() }
        assertEquals(40, placed("hidden"))
        assertEquals(89, placed("torna_community"))
        assertEquals(58, placed("torna_quests"))
        assertTrue(placed("story") > 50)
        val spot = reference.items("hidden").first { it.title == "Foorara 3" }.maps.single()
        assertEquals("Fusty Fungus Caves (Uraya)", spot.name)
        assertEquals("locations", spot.focus("hidden", "any").categoryId)
    }

    @Test
    fun `a search finds maps, places and what points give`() {
        assertEquals(data.maps.size, data.maps.search("").size)
        assertEquals(listOf("ma05a_f02"), data.maps.search("clear sky beak").map { it.map.id })
        assertEquals(data.maps.search("meaty carrot"), data.maps.search("carrot meaty"))
        assertTrue(data.maps.search("meaty carrot").all { it.matches > 0 && it.map.region == "Gormott Province" })
        assertTrue(data.maps.search("torigoth").any { it.map.name == "Torigoth, Upper Level" })
        assertTrue(data.maps.search("no such thing").isEmpty())
    }

    @Test
    fun `a focus survives its route`() {
        val focus = MapFocus("ma05a_f02", "salvage", "sal_7")
        assertEquals(focus, MapFocus.parse(focus.id))
        assertNull(MapFocus.parse(null))
        assertNull(MapFocus.parse("ma05a_f02"))
    }

    @Test
    fun `the view fits the map, zooms where you pinch and stays on it`() {
        val map = data.maps.first { it.id == "ma05a_f02" }
        val size = Size(1000f, 1600f)
        val view = MapViewport(map.bounds())
        map.points.forEach { point ->
            val at = view.toScreen(point.x, point.y, size)
            assertTrue(at.x in 0f..size.width && at.y in 0f..size.height)
        }

        val point = map.points.first { it.name == "Lyta Oasis" }
        val finger = view.toScreen(point.x, point.y, size)
        view.transform(size, finger, Offset.Zero, 3f)
        assertEquals(0f, (view.toScreen(point.x, point.y, size) - finger).getDistance(), 0.5f)
        view.transform(size, finger, Offset(40f, -25f), 1f)
        assertEquals(0f, (view.toScreen(point.x, point.y, size) - finger - Offset(40f, -25f)).getDistance(), 0.5f)

        view.transform(size, finger, Offset(1e6f, 1e6f), 100f)
        assertEquals(MapViewport.MAX_ZOOM, view.zoom, 0f)
        assertTrue(view.center.x >= map.bounds().left && view.center.y >= map.bounds().top)
        view.reset()
        assertEquals(1f, view.zoom, 0f)
    }

    @Test
    fun `points on one spot are counted together`() {
        val size = Size(1000f, 1600f)
        (data.maps + torna.maps).forEach { map ->
            val view = MapViewport(map.bounds())
            listOf(1f, 3f, 4f).forEach { factor ->
                view.transform(size, Offset(500f, 800f), Offset.Zero, factor)
                val stacks = view.stacks(map.points, size, 20f)
                assertTrue(stacks.all { it.size > 1 })
                assertEquals("a point is in two stacks", stacks.flatten().size, stacks.flatten().toSet().size)
            }
        }
        // A shop someone gives a quest in is on the very same spot from any distance.
        val shared = data.maps.filter { map ->
            MapViewport(map.bounds()).stacks(map.points, size, 20f).any { stack -> stack.map { it.kind }.containsAll(listOf(MapKind.SHOP, MapKind.QUEST)) }
        }
        assertTrue(shared.isNotEmpty())
        assertTrue(MapViewport(data.maps.first().bounds()).stacks(emptyList(), size, 20f).isEmpty())
    }

    @Test
    fun `only points with an entry to tick can be done`() {
        assertTrue(points.filter { it.kind == MapKind.UNIQUE || it.kind == MapKind.SALVAGE }.all { it.canTick })
        assertTrue(points.filter { it.kind in listOf(MapKind.SHOP, MapKind.CLIMB, MapKind.DOOR) }.none { it.canTick })
    }

    /** The sheet stands in for the card, so what only the spot knows has to come along. */
    @Test
    fun `a point's entry is opened with what holds for the spot`() = runBlocking {
        val points = Campaign.entries.flatMap { reference.maps(it).maps }.flatMap { it.points }
        fun first(kind: MapKind) = points.first { it.kind == kind && it.entry != null && it.lines.isNotEmpty() }
        listOf(MapKind.QUEST, MapKind.ENEMY, MapKind.BOTANY, MapKind.BARREL).forEach { assertEquals(first(it).lines, first(it).spotLines) }
        // These have an entry for each place, which says the same.
        MapKind.TOLD_BY_ENTRY.forEach { kind ->
            assertTrue(first(kind).spotLines.isEmpty())
            val shared = points.filter { it.kind == kind && it.entry != null }.groupBy { it.entry }
                .count { (_, spots) -> spots.map { spot -> spot.lines.filterNot { it.startsWith("Only during") } }.toSet().size > 1 }
            assertTrue("$shared entries of kind $kind differ from spot to spot", shared == 0)
        }
    }

    @Test
    fun `each game remembers its last map, and each map where it was left`() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val settings = SettingsRepository(FakeDataStore())
            val checklist = ChecklistRepository(FakeChecklistDao(), FakeCounterDao(), reference, MutableStateFlow(ContentFilter()))
            val memory = MapMemory()
            fun model(campaign: Campaign) = MapsViewModel(campaign, reference, settings, checklist, memory)
            assertNull(settings.lastMap(Campaign.MAIN.mapsId).first())
            model(Campaign.MAIN).setLastMap("ma05a_f02")
            assertEquals("ma05a_f02", settings.lastMap(Campaign.MAIN.mapsId).first())
            assertNull(settings.lastMap(Campaign.TORNA.mapsId).first())

            assertNull(model(Campaign.MAIN).lastView("ma05a_f02"))
            model(Campaign.MAIN).setLastView("ma05a_f02", MapView(300f, 400f, 2.5f))
            // Every visit to the maps has a model of its own.
            assertEquals(MapView(300f, 400f, 2.5f), model(Campaign.MAIN).lastView("ma05a_f02"))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `ticked points can be left off`() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val settings = SettingsRepository(FakeDataStore())
            val checklist = ChecklistRepository(FakeChecklistDao(), FakeCounterDao(), reference, MutableStateFlow(ContentFilter()))
            val model = MapsViewModel(Campaign.MAIN, reference, settings, checklist)
            suspend fun state(ready: (MapsUiState) -> Boolean) = withTimeout(10_000) { model.uiState.first(ready) }
            val chest = reference.items("chests").first()
            assertEquals(chest.title, model.nameOf(MapFocus(chest.maps.first().mapId, "chests", chest.id)))

            val first = points.first { it.kind == MapKind.UNIQUE }
            suspend fun tick(done: Boolean) = checklist.setChecked(first.categoryId!!, first.itemId!!, done)

            tick(true)
            assertTrue(state { first in it.done }.heldBack.isEmpty())
            model.setHideDone(true)
            assertTrue(first in state { it.hideDone && it.heldBack.isNotEmpty() }.heldBack)
            tick(false)
            assertTrue(state { first !in it.done }.heldBack.isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `the legend is kept for each game and in a backup`() = runBlocking {
        val settings = SettingsRepository(FakeDataStore())
        assertEquals(setOf(MapKind.ENEMY), settings.hiddenOnMaps("maps").first())
        settings.setHiddenOnMaps("maps", listOf(MapKind.ENEMY), hidden = false)
        assertEquals("nothing hidden is a choice too", emptySet<MapKind>(), settings.hiddenOnMaps("maps").first())
        settings.setHiddenOnMaps("maps", listOf(MapKind.CLIMB, MapKind.DOOR), hidden = true)
        assertEquals(setOf(MapKind.ENEMY), settings.hiddenOnMaps("torna_maps").first())

        val other = SettingsRepository(FakeDataStore())
        other.restore(settings.snapshot())
        assertEquals(setOf(MapKind.CLIMB, MapKind.DOOR), other.hiddenOnMaps("maps").first())
    }

    @Test
    fun `a tap picks the nearest point within reach`() {
        val map = data.maps.first { it.id == "ma05a_f02" }
        val size = Size(1000f, 1600f)
        val view = MapViewport(map.bounds())
        val tap = map.points.first { it.name == "Spraywater Caverns" }.let { view.toScreen(it.x, it.y, size) }
        assertEquals("Spraywater Caverns", view.pick(tap, map.points, size, reach = 40f)?.name)
        assertNull(view.pick(Offset(-500f, -500f), map.points, size, reach = 40f))
    }
}
