package com.safemode.safekeepingforxc2.ui.screens.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.BladeChart
import com.safemode.safekeepingforxc2.data.reference.BladeInfo
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.SPOILER_BAR
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.FavoritesRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ShoppingEntry
import com.safemode.safekeepingforxc2.domain.nodeNeeds
import com.safemode.safekeepingforxc2.domain.objectiveNeeds
import com.safemode.safekeepingforxc2.domain.opensIn
import com.safemode.safekeepingforxc2.domain.recipeNeeds
import com.safemode.safekeepingforxc2.domain.shoppingList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the list is made up from. */
enum class ShoppingSource(val label: String) {
    QUESTS("Quests open now"),
    STARRED("Starred"),
    CHARTS("Affinity Charts")
}

data class ShoppingUiState(
    val campaign: Campaign = Campaign.MAIN,
    val sources: Set<ShoppingSource> = setOf(ShoppingSource.QUESTS, ShoppingSource.STARRED),
    val chapter: StoryChapter = StoryChapter.ONE,
    val entries: List<ShoppingEntry> = emptyList(),
    /** Torna, with the Expansion Pass turned off in Settings. */
    val isSwitchedOff: Boolean = false,
    val isLoading: Boolean = true
) {
    val leftCount: Int get() = entries.count { !it.isGot }
}

/** Adds up the items that unfinished quests, starred quests and recipes, and affinity charts ask for. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListViewModel(
    private val reference: ReferenceRepository,
    private val checklist: ChecklistRepository,
    favorites: FavoritesRepository,
    private val settings: SettingsRepository
) : ViewModel() {

    private data class Choice(
        val campaign: Campaign = Campaign.MAIN,
        val sources: Set<ShoppingSource> = setOf(ShoppingSource.QUESTS, ShoppingSource.STARRED)
    )

    /** What one game's needs are read from. */
    private class Books(
        val campaign: Campaign,
        val lists: Map<String, List<ReferenceItem>>,
        val blades: List<BladeInfo>,
        val charts: List<BladeChart>
    ) {
        private val items = lists.filterKeys { it !in questLists(campaign) + recipeLists(campaign) }
            .mapValues { (_, entries) -> entries.associateBy { it.id } }

        fun item(categoryId: String, id: String) = items[categoryId]?.get(id)
    }

    private class Progress(
        val checked: Map<String, Set<String>>,
        val counts: Map<String, Int>,
        val starred: Map<String, Set<String>>
    )

    private val choice = MutableStateFlow(Choice())

    private fun books(campaign: Campaign): Flow<Books> {
        val ids = (questLists(campaign) + recipeLists(campaign) + itemLists(campaign)).distinct()
        return combine(
            reference.observeItems(ids),
            reference.observeBlades(campaign),
            reference.observeBladeCharts(campaign)
        ) { lists, blades, charts -> Books(campaign, ids.zip(lists).toMap(), blades, charts) }
    }

    private val starred = combine(
        (questLists(Campaign.MAIN) + questLists(Campaign.TORNA) + recipeLists(Campaign.TORNA))
            .map { list -> favorites.observeCategory(list) }
    ) { sets -> (questLists(Campaign.MAIN) + questLists(Campaign.TORNA) + recipeLists(Campaign.TORNA)).zip(sets.toList()).toMap() }

    private val progress = choice.flatMapLatest { chosen ->
        combine(
            checklist.observeCheckedByCategory(),
            checklist.observeCounts(chosen.campaign.affinityChartsId),
            starred
        ) { checked, counts, starred -> Progress(checked, counts, starred) }
    }

    private val books = choice.flatMapLatest { books(it.campaign) }

    private val chapter = combine(settings.storyReached, settings.playChapter, ::Pair)

    val uiState = combine(
        combine(choice, books, ::Pair),
        progress,
        settings.contentFilter,
        chapter,
        settings.gotItems
    ) { (choice, books), progress, filter, (reached, picked), got ->
        // Two sources can be a game apart for a moment after a switch.
        val campaign = books.campaign
        val done = progress.checked
        val now = StoryChapter.of(reached ?: picked) ?: StoryChapter.of(
            reference.items(Categories.story.id).filter { it.id in done[Categories.story.id].orEmpty() }.maxOfOrNull { it.chapter ?: 1 }
        ) ?: StoryChapter.ONE

        fun unfinished(list: String) = books.lists.getValue(list).filter {
            it.hiddenUntil == null && it.id !in done[list].orEmpty() && filter.includes(it.dlc, it.ng, it.sw2)
        }

        val quests = questLists(campaign).flatMap { list ->
            unfinished(list).filter { quest ->
                val isOpen = campaign == Campaign.TORNA || quest.opensIn(list) <= now.number
                ShoppingSource.QUESTS in choice.sources && isOpen ||
                    ShoppingSource.STARRED in choice.sources && quest.id in progress.starred[list].orEmpty()
            }.flatMap { it.objectiveNeeds(list) }
        }
        val recipes = if (ShoppingSource.STARRED !in choice.sources) emptyList() else recipeLists(campaign).flatMap { list ->
            unfinished(list).filter { it.id in progress.starred[list].orEmpty() }.flatMap { it.recipeNeeds(list) }
        }
        val charts = if (ShoppingSource.CHARTS !in choice.sources) emptyList() else {
            val charts = books.charts.associateBy { it.id }
            // Torna's Blades are with you from the start.
            books.blades.filter { it.name != SPOILER_BAR && filter.includes(it.dlc, it.ng, it.sw2) }
                .filter { campaign == Campaign.TORNA || it.id in done[Categories.rareBlades.id].orEmpty() }
                .flatMap { blade ->
                    charts[blade.id]?.nodeNeeds(blade.name, campaign.affinityChartsId, done[campaign.affinityChartsId].orEmpty(), progress.counts).orEmpty()
                }
        }
        ShoppingUiState(
            campaign = choice.campaign,
            sources = choice.sources,
            chapter = now,
            entries = shoppingList(quests + recipes + charts, item = { books.item(it.categoryId, it.itemId) }, got = got),
            isSwitchedOff = choice.campaign == Campaign.TORNA && !filter.expansionPass,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShoppingUiState())

    fun setCampaign(campaign: Campaign) = choice.update { it.copy(campaign = campaign) }

    fun toggle(source: ShoppingSource) =
        choice.update { it.copy(sources = if (source in it.sources) it.sources - source else it.sources + source) }

    fun setGot(entry: ShoppingEntry, got: Boolean) {
        viewModelScope.launch { settings.setGotItem(entry.key, entry.needs.map { it.key }.toSet(), got) }
    }

    companion object {
        private fun questLists(campaign: Campaign): List<String> = with(Categories) {
            if (campaign == Campaign.TORNA) listOf(tornaQuests.id) else listOf(sideQuests.id, bladeQuests.id, expansionQuests.id)
        }

        private fun recipeLists(campaign: Campaign): List<String> =
            if (campaign == Campaign.TORNA) listOf(Categories.tornaCrafting.id) else emptyList()

        private fun itemLists(campaign: Campaign): List<String> = with(Categories) {
            if (campaign == Campaign.TORNA) {
                listOf(tornaCollectibles, tornaPouchItems, tornaAccessories, tornaCoreChips, tornaAuxCores)
            } else {
                listOf(collectibles, treasures, pouchItems, accessories, coreChips, miscItems, auxCores, poppiParts)
            }.map { it.id }
        }

        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                ShoppingListViewModel(
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.favoritesRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
