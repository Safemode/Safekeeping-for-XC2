package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ENGAGED_BLADES
import com.safemode.safekeepingforxc2.domain.ItemNeed
import com.safemode.safekeepingforxc2.domain.SkillSpot
import com.safemode.safekeepingforxc2.domain.SkilledBlade
import com.safemode.safekeepingforxc2.domain.chestSpots
import com.safemode.safekeepingforxc2.domain.fieldSkills
import com.safemode.safekeepingforxc2.domain.itemsNeeded
import com.safemode.safekeepingforxc2.domain.mapSpots
import com.safemode.safekeepingforxc2.domain.missionSpots
import com.safemode.safekeepingforxc2.domain.nodeNeeds
import com.safemode.safekeepingforxc2.domain.objectiveNeeds
import com.safemode.safekeepingforxc2.domain.plan
import com.safemode.safekeepingforxc2.domain.recipeNeeds
import com.safemode.safekeepingforxc2.domain.shoppingList
import com.safemode.safekeepingforxc2.domain.skilledBlades
import com.safemode.safekeepingforxc2.ui.screens.planner.PlannerUiState
import com.safemode.safekeepingforxc2.ui.screens.planner.SkillPlannerViewModel
import com.safemode.safekeepingforxc2.ui.screens.planner.SpotKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Field Skill Planner and the Shopping List. */
class PlanningTest {
    private val reference = bundledReference()

    private fun spot(vararg needs: Pair<String, Int>) = SkillSpot("spot", "Spot", "Place", mapOf(*needs))
    private fun blade(name: String, vararg levels: Pair<String, Int>) = SkilledBlade(name, name, mapOf(*levels))

    @Test
    fun `levels add up, and the fewest Blades are taken`() {
        val blades = listOf(blade("A", "Focus" to 2), blade("B", "Focus" to 3, "Leaping" to 1), blade("C", "Leaping" to 3))
        val plan = spot("Focus" to 5, "Leaping" to 1).plan(blades)
        assertTrue(plan.isPossible)
        assertEquals(listOf("B", "A"), plan.team)

        val short = spot("Focus" to 6).plan(blades, others = listOf(blade("D", "Focus" to 1), blade("E", "Botany" to 3)))
        assertEquals(mapOf("Focus" to 1), short.missing)
        assertEquals(listOf("D"), short.couldHelp)
    }

    @Test
    fun `no more Blades are taken than can be engaged`() {
        val many = (1..12).map { blade("Blade $it", "Focus" to 1) }
        val plan = spot("Focus" to 10).plan(many)
        assertEquals(ENGAGED_BLADES, plan.team.size)
        assertEquals(mapOf("Focus" to 1), plan.missing)
    }

    @Test
    fun `the Switch 2 Edition counts every Blade, equipped or not`() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val settings = SettingsRepository(FakeDataStore())
            settings.setPlannerBlades(reference.blades().map { it.id }.toSet())
            settings.setPlannerFullyGrown(true)
            val checklist = ChecklistRepository(FakeChecklistDao(), FakeCounterDao(), reference, settings.contentFilter)
            val planner = SkillPlannerViewModel(reference, checklist, settings)
            suspend fun state(test: (PlannerUiState) -> Boolean) = withTimeout(10_000) { planner.uiState.first { !it.isLoading && test(it) } }

            assertTrue(state { it.countsEveryBlade }.possible.isNotEmpty())
            planner.setKind(SpotKind.MISSIONS)
            assertFalse("a mission still has to be given its Blades", state { it.kind == SpotKind.MISSIONS }.countsEveryBlade)
            planner.setKind(SpotKind.CHESTS)
            settings.setSwitch2(false)
            val original = state { it.kind == SpotKind.CHESTS && !it.countsEveryBlade }
            assertTrue((original.possible + original.short).all { it.team.size <= ENGAGED_BLADES })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a Blade has the levels its chart has unlocked`() = runBlocking {
        val mythra = reference.bladeCharts().first { it.id == "bl_1002" }
        assertEquals(mapOf("Light Mastery" to 1, "Girls' Talk" to 1), mythra.fieldSkills(emptySet()))
        val focus = mythra.columns.first { it.name == "Focus" }
        assertEquals(1, mythra.fieldSkills(setOf(mythra.nodeId(focus, focus.nodes.first())))["Focus"])
        assertEquals(setOf("Light Mastery", "Focus", "Girls' Talk"), mythra.fieldSkills(null).keys)
    }

    /** Every skill a spot names has to be one some Blade has, or the names don't match up. */
    @Test
    fun `everything that asks for a skill is understood`() = runBlocking {
        val skills = skilledBlades(reference.blades(), reference.bladeCharts(), null).flatMap { it.levels.keys }.toSet()
        val chests = chestSpots(reference.items("chests"), "chests")
        assertEquals(reference.items("chests").count { it.tag == "Field skill" }, chests.size)
        val vault = chests.first { it.needs.size == 4 }
        assertEquals(mapOf("Lockpicking" to 12, "Ancient Wisdom" to 6, "Superstrength" to 12, "Keen Eye" to 6), vault.needs)
        val spots = mapSpots(reference.maps(), "field_skills")
        assertTrue(spots.size > 100 && spots.all { it.focus != null })
        val unknown = (chests + spots).flatMap { it.needs.keys }.toSet() - skills
        assertEquals(emptySet<String>(), unknown)
        assertEquals(276, missionSpots(reference.items("merc_missions"), "merc_missions").size)
    }

    @Test
    fun `a line says how many of an item it asks for`() {
        val bolt = EntryLink("Fancy Bolt", "collectibles", "c1")
        val tea = EntryLink("Jenerossi Tea", "pouch_items", "p1")
        val foe = EntryLink("Rip Volff", "bestiary", "e1")
        val links = listOf(bolt, tea, foe)
        assertEquals(listOf(bolt to 12), "Collect 12x Fancy Bolt (from Rip Volff)".itemsNeeded(links))
        assertEquals(listOf(tea to 1, bolt to 3), "Bring Jenerossi Tea and 3x Fancy Bolt".itemsNeeded(links))
        assertTrue("Give her a dish: Jenerossi Tea or Fancy Bolt".itemsNeeded(links).isEmpty())
        assertTrue("Optional: gather Fancy Bolt".itemsNeeded(links).isEmpty())
    }

    @Test
    fun `needs for one item are added up`() = runBlocking {
        val items = reference.items("collectibles").associateBy { it.id }
        val needs = listOf("quests_side", "quests_blade", "quests_dlc").flatMap { list -> reference.items(list).flatMap { it.objectiveNeeds(list) } }
        val list = shoppingList(needs, { items[it.itemId] }, emptyMap())
        assertEquals(needs.sumOf { it.count }, list.sumOf { it.total })
        assertTrue(list.size > 40)
        assertTrue(list.filter { it.link.categoryId == "collectibles" }.all { it.from.isNotEmpty() })

        // Up to 1.12.2 a tick was kept as a count.
        val first = list.first()
        assertTrue(shoppingList(needs, { items[it.itemId] }, mapOf(first.key to setOf("${first.total}"))).last().isGot)
        assertFalse("more is asked for now", shoppingList(needs, { items[it.itemId] }, mapOf(first.key to setOf("${first.total - 1}"))).first { it.key == first.key }.isGot)
    }

    @Test
    fun `an item ticked for one quest isn't there for the next`() = runTest {
        val tea = EntryLink("Jenerossi Tea", "pouch_items", "p1")
        val one = ItemNeed(tea, 5, "First", "quests_side", "q1")
        val two = ItemNeed(tea, 3, "Second", "quests_side", "q2")
        val settings = SettingsRepository(FakeDataStore())
        suspend fun isGot(vararg needs: ItemNeed) = shoppingList(needs.toList(), { null }, settings.gotItems.first()).single().isGot

        settings.setGotItem("pouch_items/p1", setOf(one.key), got = true)
        assertTrue(isGot(one))
        assertFalse("the second asks for more", isGot(one, two))
        assertFalse("the first took them", isGot(two))

        settings.setGotItem("pouch_items/p1", setOf(one.key, two.key), got = true)
        assertTrue(isGot(one, two) && isGot(two))
        settings.setGotItem("pouch_items/p1", setOf(two.key), got = false)
        assertTrue(isGot(one) && !isGot(two))
        settings.setGotItem("pouch_items/p1", setOf(one.key), got = false)
        assertTrue(settings.gotItems.first().isEmpty())
    }

    @Test
    fun `recipes and locked nodes ask for items`() = runBlocking {
        val charm = reference.items("torna_crafting").first { it.title == "Batwing Charm" }.recipeNeeds("torna_crafting")
        assertEquals(listOf("Vinegar Leaf" to 4, "Panda Pansy" to 3, "Bat Hinge" to 1), charm.map { it.item.name to it.count })

        val charts = reference.bladeCharts()
        val chart = charts.first { it.nodeNeeds("Blade", "affinity_charts", emptySet(), emptyMap()).isNotEmpty() }
        val all = chart.nodeNeeds("Blade", "affinity_charts", emptySet(), emptyMap())
        assertTrue(all.all { it.sourceId == chart.id })
        assertTrue(chart.nodeNeeds("Blade", "affinity_charts", chart.nodeIds.toSet(), emptyMap()).isEmpty())
        assertTrue(reference.bladeCharts(Campaign.TORNA).isNotEmpty())
    }

    @Test
    fun `picked Blades and items in hand are kept and backed up`() = runTest {
        val settings = SettingsRepository(FakeDataStore())
        assertNull(settings.skillPlanner.first().bladeIds)
        settings.setPlannerBlades(emptySet())
        assertEquals("none picked is a choice too", emptySet<String>(), settings.skillPlanner.first().bladeIds)
        settings.setPlannerBlades(setOf("bl_1001", "bl_1002"))
        settings.setPlannerFullyGrown(true)
        settings.setGotItem("collectibles/c1", setOf("quests_side/q1", "affinity_charts/bl_1001"), got = true)
        settings.setGotItem("collectibles/c2", setOf("quests_side/q1"), got = true)
        settings.setGotItem("collectibles/c2", setOf("quests_side/q1"), got = false)

        val other = SettingsRepository(FakeDataStore())
        other.restore(settings.snapshot())
        assertEquals(SettingsRepository.SkillPlanner(setOf("bl_1001", "bl_1002"), true), other.skillPlanner.first())
        assertEquals(mapOf("collectibles/c1" to setOf("quests_side/q1", "affinity_charts/bl_1001")), other.gotItems.first())
    }
}
