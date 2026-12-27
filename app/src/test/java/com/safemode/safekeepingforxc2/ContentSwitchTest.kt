package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.SALVAGE_ID
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.FavoritesRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.ui.screens.checklist.ChecklistViewModel
import com.safemode.safekeepingforxc2.ui.screens.favorites.FavoritesViewModel
import com.safemode.safekeepingforxc2.ui.screens.salvage.SalvageViewModel
import com.safemode.safekeepingforxc2.ui.screens.shopping.ShoppingListViewModel
import com.safemode.safekeepingforxc2.ui.screens.shopping.ShoppingSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Content that is off in Settings is neither shown nor counted, and what was ticked in it is left alone. */
class ContentSwitchTest {
    private val reference = bundledReference()
    private val settings = SettingsRepository(FakeDataStore())
    private val checklist = ChecklistRepository(FakeChecklistDao(), FakeCounterDao(), reference, settings.contentFilter)
    private val favorites = FavoritesRepository(FakeFavoriteDao())

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun <T> Flow<T>.until(test: (T) -> Boolean): T = withTimeout(20_000) { first(test) }

    @Test
    fun `favorites leave it out`() = runBlocking {
        favorites.setFavorite("quests_dlc", reference.items("quests_dlc").first().id, true)
        val model = FavoritesViewModel(favorites, checklist, reference, settings)
        assertEquals(1, model.uiState.until { !it.isLoading }.totalCount)

        settings.setExpansionPass(false)
        assertEquals(1, model.uiState.until { it.isEmpty }.switchedOffCount)
        settings.setExpansionPass(true)
        assertEquals(0, model.uiState.until { !it.isEmpty }.switchedOffCount)
    }

    @Test
    fun `the shopping list leaves out its Blades`() = runBlocking {
        reference.blades().filter { it.dlc || it.sw2 }.forEach { checklist.setChecked(Categories.rareBlades.id, it.id, true) }
        val model = ShoppingListViewModel(reference, checklist, favorites, settings)
        listOf(ShoppingSource.QUESTS, ShoppingSource.STARRED, ShoppingSource.CHARTS).forEach(model::toggle)
        assertTrue(model.uiState.until { !it.isLoading && it.sources == setOf(ShoppingSource.CHARTS) }.entries.isNotEmpty())

        settings.setSwitch2(false)
        settings.setExpansionPass(false)
        assertTrue(!model.uiState.until { it.entries.isEmpty() }.isSwitchedOff)
        model.setCampaign(Campaign.TORNA)
        assertTrue(model.uiState.until { it.campaign == Campaign.TORNA }.let { it.isSwitchedOff && it.entries.isEmpty() })

        settings.setExpansionPass(true)
        assertTrue(!model.uiState.until { it.entries.isNotEmpty() }.isSwitchedOff)
    }

    @Test
    fun `resetting a list leaves its ticks`() = runBlocking {
        suspend fun ticked(list: String) = checklist.observeChecked(list).first()
        val missions = reference.items("merc_missions")
        val salvage = reference.items(SALVAGE_ID)
        checklist.setChecked("merc_missions", missions.map { it.id }, true)
        checklist.setChecked(SALVAGE_ID, salvage.map { it.id }, true)
        settings.setExpansionPass(false)

        val list = ChecklistViewModel(reference, checklist, settings, favorites, Categories.mercMissions)
        assertEquals(missions.count { !it.dlc }, list.uiState.until { !it.isLoading }.foundCount)
        list.resetCategory()
        list.uiState.until { it.foundCount == 0 }
        assertEquals(missions.filter { it.dlc }.map { it.id }.toSet(), ticked("merc_missions"))

        val guide = SalvageViewModel(reference, checklist, favorites, settings)
        guide.uiState.until { !it.isLoading && it.foundCount > 0 }
        guide.reset()
        guide.uiState.until { it.foundCount == 0 }
        assertEquals(salvage.filter { it.dlc }.map { it.id }.toSet(), ticked(SALVAGE_ID))
    }

    /** Every search takes its words in any order. */
    @Test
    fun `words can be searched in any order`() = runBlocking {
        val salvage = SalvageViewModel(reference, checklist, favorites, settings)
        suspend fun gives(query: String): List<String> {
            salvage.setQuery(query)
            return salvage.uiState.until { !it.isLoading && it.query == query }.rows.flatMap { it.matches }
        }
        val name = salvage.uiState.until { !it.isLoading }.rows.flatMap { it.item.reference.steps }.first { it.split(' ').size == 2 }
        assertTrue(gives(name).isNotEmpty())
        assertEquals(gives(name), gives(name.split(' ').reversed().joinToString(" ")))
    }
}
