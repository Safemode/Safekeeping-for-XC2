package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.PullOdds
import com.safemode.safekeepingforxc2.data.reference.SAVE_GROUPS
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.CoreCrystal
import com.safemode.safekeepingforxc2.domain.PullChance
import com.safemode.safekeepingforxc2.domain.countTelling
import com.safemode.safekeepingforxc2.domain.groupChances
import com.safemode.safekeepingforxc2.domain.pullOrder
import com.safemode.safekeepingforxc2.ui.screens.odds.PullOddsUiState
import com.safemode.safekeepingforxc2.ui.screens.odds.PullOddsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rare Blade Odds. */
class PullOddsTest {
    private val reference = bundledReference()
    private val odds: PullOdds = runBlocking { reference.pullOdds() }
    private val ids = runBlocking { reference.items(Categories.rareBlades.id) }.associate { it.title to it.id }
    private val names = ids.entries.associate { (name, id) -> id to name }
    private val standard = odds.blades.filterNot { it.later }.map { it.id }.toSet()

    private fun ids(vararg blades: String) = blades.map { ids.getValue(it) }.toSet()
    private fun only(group: Int) = List(SAVE_GROUPS) { if (it == group - 1) 1.0 else 0.0 }
    private fun order(
        owned: Set<String> = emptySet(),
        groups: List<Double> = only(1),
        crystal: CoreCrystal = CoreCrystal.COMMON,
        later: Boolean = false,
        switch2: Boolean = false
    ): List<PullChance> = odds.pullOrder(owned, groups, crystal, later, switch2)

    @Test
    fun `the data covers every group and every Blade in it`() {
        assertEquals(20, standard.size)
        assertEquals(27, odds.blades.size)
        assertTrue(odds.blades.all { it.odds.size == SAVE_GROUPS && it.id in names })
        assertEquals(List(SAVE_GROUPS) { 3 }, odds.pity.map { it.size })
        // Every group but the first gets the pity Blades meant for the one before.
        assertEquals(odds.pity[0], odds.pity[1])
        assertEquals(ids("Kora", "Nim", "Finch"), odds.pity[4].toSet())
        odds.found.forEach { group ->
            assertEquals(standard.size - 1, group.size)
            group.forEachIndexed { index, rates ->
                assertEquals(standard.size, rates.size)
                assertTrue(rates.all { it > 0 && it < 1 })
                assertEquals("the first ${index + 1} are ${index + 1} Blades", index + 1.0, rates.sum(), 0.05)
            }
        }
    }

    @Test
    fun `the Blades a player has give the group away`() {
        // Two players' reports, whose missing Blades fit one group each:
        // https://www.resetera.com/threads/xenoblade-chronicles-2-rare-blade-drop-rate-datamined.25171/page-2
        val fifth = odds.groupChances(standard - ids("Dagas", "Agate", "Floren", "Electra", "Ursula"))
        assertTrue("$fifth", fifth[4] > 0.9)
        val second = odds.groupChances(
            ids("Godfrey", "Agate", "Boreas", "Kora", "Azami", "Nim", "Electra", "Zenobia", "Floren", "KOS-MOS", "Dahlia")
        )
        assertTrue("$second", second[1] > 0.9)
        assertEquals(1.0, second.sum(), 1e-9)
    }

    @Test
    fun `nothing and everything say nothing about the group`() {
        val even = List(SAVE_GROUPS) { 0.2 }
        assertEquals(even, odds.groupChances(emptySet()))
        assertEquals(even, odds.groupChances(standard))
        // Blades with a source of their own don't count, nor do the New Game Plus ones.
        assertEquals(even, odds.groupChances(ids("Pyra", "Roc", "Vess", "T-elos")))
        assertEquals(1, odds.countTelling(ids("Pyra", "Godfrey", "Perdido")))
    }

    @Test
    fun `pity Blades come early, and found ones drop out`() {
        // Agate has some of the lowest odds in group 1, but pity gives her sooner or later.
        val all = order()
        assertEquals(20, all.size)
        assertEquals(1.0, all.sumOf { it.next }, 1e-9)
        assertEquals("Godfrey", names[all.first().id])
        val agate = all.single { it.id == ids.getValue("Agate") }
        val zenobia = all.single { it.id == ids.getValue("Zenobia") }
        assertTrue(agate.next > zenobia.next * 2)
        assertEquals(1.0, agate.pity, 0.0)

        val left = order(owned = ids("Godfrey", "Boreas"))
        assertEquals(18, left.size)
        assertEquals("the only pity Blade left", "Agate", names[left.first().id])
        assertEquals(emptyList<PullChance>(), order(owned = standard))
    }

    @Test
    fun `the crystal, New Game Plus and the Switch 2 Edition count`() {
        fun List<PullChance>.of(name: String) = single { it.id == ids.getValue(name) }.perCrystal
        assertTrue(order(crystal = CoreCrystal.LEGENDARY).of("Perun") > order(crystal = CoreCrystal.RARE).of("Perun"))
        assertTrue(order(crystal = CoreCrystal.RARE).of("Perun") > order().of("Perun") * 4)
        assertEquals(27, order(later = true).size)
        assertEquals("T-elos", names[order(groups = only(5), crystal = CoreCrystal.LEGENDARY, later = true, owned = odds.pity[4].toSet()).first().id])
        assertEquals(5.0, order(switch2 = true).of("KOS-MOS") / order().of("KOS-MOS"), 0.1)
    }

    @Test
    fun `a picked group is kept, and the ticked Blades are followed`() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val settings = SettingsRepository(FakeDataStore())
            val checklist = ChecklistRepository(FakeChecklistDao(), FakeCounterDao(), reference, settings.contentFilter)
            val screen = PullOddsViewModel(reference, checklist, settings)
            suspend fun state(test: (PullOddsUiState) -> Boolean) = withTimeout(10_000) { screen.uiState.first { !it.isLoading && test(it) } }

            assertEquals(0, state { true }.telling)
            ids("Kora", "Nim", "Finch").forEach { checklist.setChecked(Categories.rareBlades.id, it, true) }
            val worked = state { it.telling == 3 }
            assertEquals(5, worked.likelyGroup)
            assertEquals(17, worked.blades.size)
            assertFalse(worked.blades.any { it.isFound })

            screen.setFromStart(true)
            assertEquals(3, state { it.fromStart }.blades.count { it.isFound })
            screen.setGroup(2)
            assertEquals("Godfrey", state { it.pickedGroup == 2 }.blades.first { it.isPity && it.name == "Godfrey" }.name)
            assertEquals(2, settings.pullPlan.first().group)
            screen.setGroup(null)
            assertEquals(5, state { it.pickedGroup == null }.likelyGroup)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
