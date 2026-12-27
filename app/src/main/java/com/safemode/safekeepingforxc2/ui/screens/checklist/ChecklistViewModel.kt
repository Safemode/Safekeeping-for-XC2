package com.safemode.safekeepingforxc2.ui.screens.checklist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.ChecklistCategory
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.FavoritesRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.domain.SectionState
import com.safemode.safekeepingforxc2.domain.hidingFound
import com.safemode.safekeepingforxc2.domain.sectionStates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChecklistUiState(
    /** What the list renders: narrowed by the search, less what [hideFound] holds back. */
    val visibleItems: List<ChecklistItem> = emptyList(),
    /** Whether found items are kept out of view. Only ever true on a list that tracks progress. */
    val hideFound: Boolean = false,
    /** How many found items matching the search are out of view because of [hideFound]. */
    val hiddenCount: Int = 0,
    val query: String = "",
    val foundCount: Int = 0,
    val totalCount: Int = 0,
    val sort: ChecklistSort = ChecklistSort.GROUPED,
    /** Whether any entry names something that can be opened from it. */
    val hasLinks: Boolean = false,
    /** Whether the entries' icons tell any of them apart. */
    val showIcons: Boolean = false,
    /** Every section of the list as it is ordered, with what is ticked in it. */
    val sections: Map<String, SectionState> = emptyMap(),
    /** The titles of the sections the player has closed. A search looks inside them all the same. */
    val closedSections: Set<String> = emptySet(),
    val isLoading: Boolean = true
) {
    val isSearching: Boolean get() = query.isNotBlank()

    /** The content switches in Settings have taken every entry out. */
    val isSwitchedOff: Boolean get() = !isLoading && totalCount == 0
}

/** How the list is being looked at, folded into one flow so the main combine stays small. */
private data class ChecklistDisplay(val sort: ChecklistSort, val hideFound: Boolean, val kept: Set<String>)

/** Drives any [ChecklistCategory]: they differ only in their data, so they share one ViewModel. */
class ChecklistViewModel(
    reference: ReferenceRepository,
    private val repository: ChecklistRepository,
    private val settingsRepository: SettingsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val category: ChecklistCategory
) : ViewModel() {

    private val query = MutableStateFlow("")

    private val listing: Flow<List<ChecklistItem>> = combine(
        reference.observeItems(category.id),
        repository.observeChecked(category.id),
        favoritesRepository.observeCategory(category.id),
        settingsRepository.contentFilter
    ) { items, checked, favorites, filter ->
        items.filter { filter.includes(it.dlc, it.ng, it.sw2) }
            .map { ChecklistItem(it, isChecked = it.id in checked, isFavorite = it.id in favorites) }
    }

    private val sort: Flow<ChecklistSort> = settingsRepository.checklistSort(category.id)
        .map { ChecklistSort.fromStored(it, category) }
        // DataStore republishes on every write, so without this an unrelated setting changing
        // would rebuild the whole list.
        .distinctUntilChanged()

    /** Remembered per list, like the sort. A lookup list has nothing to find, so never reads one. */
    private val hideFound: Flow<Boolean> =
        if (category.trackProgress) settingsRepository.hideFound(category.id).distinctUntilChanged() else flowOf(false)

    /**
     * Found items that stay on screen while [hideFound] is on: the ones ticked on this visit and the
     * one a link opened the list on. Scoped to this ViewModel, so leaving the list lets them go.
     */
    private val keptVisible = MutableStateFlow<Set<String>>(emptySet())

    private val display = combine(sort, hideFound, keptVisible, ::ChecklistDisplay)

    /** Sorted before the search is applied, so typing only filters. */
    private val ordered = combine(listing, display) { items, display -> items.inOrder(display.sort) to display }

    val uiState = combine(ordered, query, settingsRepository.closedSections(category.id)) { (items, display), text, closed ->
        val needle = text.foldForSearch()
        val visible = items
            .filter { it.reference.matches(needle) }
            .hidingFound(display.hideFound, display.kept, id = { it.id }, isFound = { it.isChecked })
        ChecklistUiState(
            visibleItems = if (needle.isEmpty()) {
                visible.shown
            } else {
                visible.shown.map { it.copy(matchReason = it.reference.matchReason(needle)) }
            },
            hideFound = display.hideFound,
            hiddenCount = visible.hiddenCount,
            query = text,
            // Counted from the whole list: searching narrows what you see, not what you've done.
            foundCount = items.count { it.isChecked },
            totalCount = items.size,
            sort = display.sort,
            hasLinks = items.any { it.reference.links.isNotEmpty() },
            showIcons = items.asSequence().mapNotNull { it.reference.icon }.distinct().take(2).count() == 2,
            sections = items.sectionStates(title = { it.section }, id = { it.id }, isChecked = { it.isChecked }),
            closedSections = closed,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChecklistUiState(sort = ChecklistSort.defaultFor(category))
    )

    /** The typed text itself, which the field shows without waiting for the list to be filtered. */
    val queryText = query

    /** Turning it either way starts afresh, including what was ticked a moment ago. */
    fun setHideFound(hide: Boolean) {
        if (!category.trackProgress) return
        keptVisible.value = emptySet()
        viewModelScope.launch { settingsRepository.setHideFound(category.id, hide) }
    }

    /** Keeps [itemId] on screen while found items are hidden, for a link that opens the list on it. */
    fun reveal(itemId: String) = keptVisible.update { it + itemId }

    fun setSort(sort: ChecklistSort) {
        viewModelScope.launch { settingsRepository.setChecklistSort(category.id, sort.name) }
    }

    fun setQuery(value: String) {
        query.value = value
    }

    /**
     * Writes to the database and lets Room's Flow push the change back. One source of truth, so the
     * checkbox can never disagree with what was saved.
     */
    fun setChecked(itemId: String, checked: Boolean) {
        // Stays in view until the list is left, even while found items are hidden, so a tick never
        // pulls the row out from under the thumb.
        if (checked) keptVisible.update { it + itemId }
        viewModelScope.launch { repository.setChecked(category.id, itemId, checked) }
    }

    /** Ticks or unticks a whole section. What was ticked stays in view, as with a single tick. */
    fun setChecked(itemIds: List<String>, checked: Boolean) {
        if (checked) keptVisible.update { it + itemIds }
        viewModelScope.launch { repository.setChecked(category.id, itemIds, checked) }
    }

    fun setSectionsOpen(sections: Collection<String>, open: Boolean) {
        viewModelScope.launch { settingsRepository.setSectionsOpen(category.id, sections, open) }
    }

    fun setFavorite(itemId: String, favorite: Boolean) {
        viewModelScope.launch { favoritesRepository.setFavorite(category.id, itemId, favorite) }
    }

    /**
     * Unticks this list only, as far as it is shown and counted: ticks in content that is off in Settings stay. The
     * caller confirms with the player first - this can't be undone.
     */
    fun resetCategory() {
        viewModelScope.launch {
            repository.setChecked(category.id, listing.first().filter { it.isChecked }.map { it.id }, false)
        }
    }

    companion object {
        fun factory(category: ChecklistCategory) = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                ChecklistViewModel(
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.settingsRepository,
                    app.container.favoritesRepository,
                    category
                )
            }
        }
    }
}
