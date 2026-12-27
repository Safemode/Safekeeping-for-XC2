package com.safemode.safekeepingforxc2.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.data.reference.hasWords
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.ui.navigation.listCategories
import com.safemode.safekeepingforxc2.ui.navigation.trackedDestinations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryProgress(
    val route: String,
    val label: String,
    val foundCount: Int,
    val totalCount: Int
) {
    val fraction: Float get() = if (totalCount == 0) 0f else foundCount.toFloat() / totalCount
    val isComplete: Boolean get() = totalCount > 0 && foundCount == totalCount
}

/**
 * [categories] is the full set of cards in the player's chosen order, hidden ones included, so the
 * edit screen can show and reorder everything at once. Normal display and the summary counts use
 * [visibleCategories]: a hidden list contributes nothing to "X of Y across N lists".
 *
 * [loaded] is false only for the seed value shown before the saved order and the lists have been
 * read. The screen waits for it rather than drawing the default order and then reshuffling.
 */
data class HomeUiState(
    val categories: List<CategoryProgress> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val loaded: Boolean = false
) {
    val visibleCategories: List<CategoryProgress> get() = categories.filterNot { it.route in hidden }
    val totalFound: Int get() = visibleCategories.sumOf { it.foundCount }
    val totalItems: Int get() = visibleCategories.sumOf { it.totalCount }
}

/** One hit from the global search, with the list it lives in so a tap can go there. */
data class SearchResult(val categoryId: String, val categoryLabel: String, val item: ChecklistItem)

/** What the search found. [query] is the text these results answer, which can trail what is typed. */
data class SearchResults(
    val query: String = "",
    val shown: List<SearchResult> = emptyList(),
    /** Every match, including the ones past the limit for each list. */
    val total: Int = 0,
    val perCategory: Map<String, Int> = emptyMap()
)

class HomeViewModel(
    reference: ReferenceRepository,
    repository: ChecklistRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    /** Every list with its entries, loaded once. Only collected while the search is on screen. */
    private val searchable = reference.observeItems(listCategories.map { it.id }).map { listCategories.zip(it) }

    /**
     * Searches every list, then marks what has been done, so "where is this thing" also answers
     * "have I got it" without opening the list.
     */
    val results = combine(
        _query,
        searchable,
        repository.observeCheckedByCategory(),
        settingsRepository.contentFilter
    ) { raw, lists, checkedByCategory, filter ->
        val needle = raw.foldForSearch()
        if (needle.isEmpty()) return@combine SearchResults()
        val shown = mutableListOf<SearchResult>()
        val perCategory = LinkedHashMap<String, Int>()
        lists.forEach { (category, items) ->
            val hits = items
                .filter { filter.includes(it.dlc, it.ng, it.sw2) && it.matches(needle) }
                .titleFirst(needle)
            if (hits.isEmpty()) return@forEach
            perCategory[category.label] = hits.size
            val checked = checkedByCategory[category.id].orEmpty()
            hits.take(MAX_RESULTS_PER_LIST).mapTo(shown) {
                val item = ChecklistItem(it, it.id in checked, matchReason = it.matchReason(needle))
                SearchResult(category.id, category.label, item)
            }
        }
        SearchResults(raw.trim(), shown, perCategory.values.sum(), perCategory)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())

    fun setQuery(value: String) {
        _query.value = value
    }

    val uiState = combine(
        repository.observeProgress(trackedDestinations.map { it.route }),
        settingsRepository.homeOrder.distinctUntilChanged(),
        settingsRepository.homeHidden.distinctUntilChanged()
    ) { counts, order, hidden ->
        val cards = trackedDestinations.zip(counts) { destination, count ->
            CategoryProgress(destination.route, destination.label, count.found, count.total)
        }
            // A list the content switches empty out drops off Home rather than sitting at 0 / 0.
            .filter { it.totalCount > 0 }
        HomeUiState(categories = orderCards(cards, order), hidden = hidden, loaded = true)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Persists the arrangement. Called once, on leaving edit mode, not on every drag. */
    fun setHomeLayout(order: List<String>, hidden: Set<String>) {
        viewModelScope.launch {
            settingsRepository.setHomeOrder(order)
            settingsRepository.setHomeHidden(hidden)
        }
    }

    companion object {
        /**
         * Puts [cards] into the player's saved [order]. A card the order doesn't mention - a list
         * added in an update - goes at the end, in the order [cards] already had. An empty [order]
         * means the player never reordered, so the natural order stands.
         */
        internal fun orderCards(cards: List<CategoryProgress>, order: List<String>): List<CategoryProgress> {
            if (order.isEmpty()) return cards
            val position = order.withIndex().associate { (index, route) -> route to index }
            return cards.sortedBy { position[it.route] ?: Int.MAX_VALUE }
        }

        /** Entries named by the query come before entries that only mention it. */
        internal fun List<ReferenceItem>.titleFirst(needle: String): List<ReferenceItem> =
            partition { it.title.foldForSearch().hasWords(needle) }.let { (named, mentioned) -> named + mentioned }

        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                HomeViewModel(
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}

/** Enough to find the one you want. The rest are a tap away in the list itself. */
private const val MAX_RESULTS_PER_LIST = 25
