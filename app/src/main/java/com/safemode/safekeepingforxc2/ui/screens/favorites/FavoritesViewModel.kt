package com.safemode.safekeepingforxc2.ui.screens.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.FavoritesRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.ui.navigation.listCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A starred entry together with the list it came from. */
data class FavoriteEntry(
    val categoryId: String,
    val categoryLabel: String,
    val item: ChecklistItem,
    /** When it was starred, which the "Recently added" order reads. */
    val addedAt: Long,
    /** False for an entry of a lookup list, which has nothing to tick. */
    val canTick: Boolean = false
)

data class FavoritesUiState(
    val entries: List<FavoriteEntry> = emptyList(),
    /** How many are left out, being part of content that is off in Settings. */
    val switchedOffCount: Int = 0,
    val sort: FavoritesSort = FavoritesSort.DEFAULT,
    /** The names of the lists the player has closed here. */
    val closedLists: Set<String> = emptySet(),
    val isLoading: Boolean = true
) {
    val totalCount: Int get() = entries.size
    val isEmpty: Boolean get() = !isLoading && entries.isEmpty()
}

class FavoritesViewModel(
    private val favoritesRepository: FavoritesRepository,
    private val checklistRepository: ChecklistRepository,
    private val reference: ReferenceRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val sort = settingsRepository.checklistSort(FAVORITES_SORT_KEY)
        .map { FavoritesSort.fromStored(it) }
        .distinctUntilChanged()

    /**
     * Starred keys looked back up in the lists that own them, in drawer order. Only the lists with
     * something starred are read. A key that no longer resolves is skipped rather than shown blank.
     */
    val uiState = combine(
        favoritesRepository.observeAll(),
        checklistRepository.observeCheckedByCategory(),
        sort,
        // Which spoilers are hidden decides what the entries say, so a change has to run this again.
        combine(settingsRepository.contentFilter, settingsRepository.storyReached) { filter, _ -> filter },
        settingsRepository.closedSections(FAVORITES_SORT_KEY)
    ) { favorites, checked, sort, filter, closed ->
        val byCategory = favorites.groupBy { it.categoryId }
        val entries = listCategories.flatMap { category ->
            val starred = byCategory[category.id] ?: return@flatMap emptyList()
            val items = reference.observeItems(category.id).first().associateBy { it.id }
            val ticked = checked[category.id].orEmpty()
            starred.mapNotNull { favorite ->
                items[favorite.itemId]?.let { item ->
                    FavoriteEntry(
                        categoryId = category.id,
                        categoryLabel = category.label,
                        item = ChecklistItem(item, isChecked = item.id in ticked, isFavorite = true),
                        addedAt = favorite.createdAt,
                        canTick = category.trackProgress
                    )
                }
            }
        }
        val (shown, switchedOff) = entries.partition { entry -> entry.item.reference.let { filter.includes(it.dlc, it.ng, it.sw2) } }
        FavoritesUiState(entries = shown.inOrder(sort), switchedOffCount = switchedOff.size, sort = sort, closedLists = closed, isLoading = false)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesUiState())

    fun setFavorite(categoryId: String, itemId: String, favorite: Boolean) {
        viewModelScope.launch { favoritesRepository.setFavorite(categoryId, itemId, favorite) }
    }

    fun setChecked(entry: FavoriteEntry, checked: Boolean) {
        if (!entry.canTick) return
        viewModelScope.launch { checklistRepository.setChecked(entry.categoryId, entry.item.id, checked) }
    }

    fun setListsOpen(labels: Collection<String>, open: Boolean) {
        viewModelScope.launch { settingsRepository.setSectionsOpen(FAVORITES_SORT_KEY, labels, open) }
    }

    fun setSort(sort: FavoritesSort) {
        viewModelScope.launch { settingsRepository.setChecklistSort(FAVORITES_SORT_KEY, sort.name) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                FavoritesViewModel(
                    app.container.favoritesRepository,
                    app.container.checklistRepository,
                    app.container.referenceRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
