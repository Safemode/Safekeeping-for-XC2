package com.safemode.safekeepingforxc2.ui.screens.salvage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.SALVAGE_ID
import com.safemode.safekeepingforxc2.data.reference.SalvagePoint
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.data.reference.hasWords
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.FavoritesRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.domain.SectionState
import com.safemode.safekeepingforxc2.domain.hidingFound
import com.safemode.safekeepingforxc2.domain.sectionStates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SalvageRow(
    val point: SalvagePoint,
    val item: ChecklistItem,
    /** The searched-for things this point gives up, so a hit says why it is one. */
    val matches: List<String> = emptyList()
)

data class SalvageUiState(
    val rows: List<SalvageRow> = emptyList(),
    val foundCount: Int = 0,
    val totalCount: Int = 0,
    val hideFound: Boolean = false,
    val hiddenCount: Int = 0,
    /** The text these rows answer, which can trail what is typed. */
    val query: String = "",
    val areas: Map<String, SectionState> = emptyMap(),
    val closedAreas: Set<String> = emptySet(),
    val isLoading: Boolean = true
)

class SalvageViewModel(
    reference: ReferenceRepository,
    private val repository: ChecklistRepository,
    private val favoritesRepository: FavoritesRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val query = MutableStateFlow("")
    private val keptVisible = MutableStateFlow<Set<String>>(emptySet())

    private val listing = combine(
        reference.observeSalvage(),
        repository.observeChecked(SALVAGE_ID),
        favoritesRepository.observeCategory(SALVAGE_ID),
        settingsRepository.contentFilter
    ) { points, checked, favorites, content ->
        points.filter { (point, _) -> content.includes(point.dlc, ng = false, sw2 = false) }.map { (point, item) ->
            SalvageRow(point, ChecklistItem(item, item.id in checked, item.id in favorites))
        }
    }

    private val display = combine(
        settingsRepository.hideFound(SALVAGE_ID).distinctUntilChanged(),
        keptVisible,
        ::Pair
    )

    val uiState = combine(listing, query, display, settingsRepository.closedSections(SALVAGE_ID)) { rows, text, (hide, kept), closed ->
        val needle = text.foldForSearch()
        val visible = rows
            .filter { it.item.reference.matches(needle) }
            .hidingFound(hide, kept, id = { it.item.id }, isFound = { it.item.isChecked })
        SalvageUiState(
            rows = visible.shown.map { it.copy(matches = it.matchesFor(needle)) },
            foundCount = rows.count { it.item.isChecked },
            totalCount = rows.size,
            hideFound = hide,
            hiddenCount = visible.hiddenCount,
            query = text,
            areas = rows.sectionStates(title = { it.point.area }, id = { it.item.id }, isChecked = { it.item.isChecked }),
            closedAreas = closed,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SalvageUiState())

    private fun SalvageRow.matchesFor(needle: String): List<String> =
        // Two letters match most of a point's stock, which would only be noise.
        if (needle.length < 3) emptyList() else item.reference.steps.filter { it.foldForSearch().hasWords(needle) }

    fun setQuery(value: String) {
        query.value = value
    }

    fun reveal(pointId: String) = keptVisible.update { it + pointId }

    fun setHideFound(hide: Boolean) {
        keptVisible.value = emptySet()
        viewModelScope.launch { settingsRepository.setHideFound(SALVAGE_ID, hide) }
    }

    fun setChecked(pointId: String, checked: Boolean) {
        if (checked) keptVisible.update { it + pointId }
        viewModelScope.launch { repository.setChecked(SALVAGE_ID, pointId, checked) }
    }

    fun setChecked(pointIds: List<String>, checked: Boolean) {
        if (checked) keptVisible.update { it + pointIds }
        viewModelScope.launch { repository.setChecked(SALVAGE_ID, pointIds, checked) }
    }

    fun setAreasOpen(areas: Collection<String>, open: Boolean) {
        viewModelScope.launch { settingsRepository.setSectionsOpen(SALVAGE_ID, areas, open) }
    }

    fun setFavorite(pointId: String, favorite: Boolean) {
        viewModelScope.launch { favoritesRepository.setFavorite(SALVAGE_ID, pointId, favorite) }
    }

    /** Unticks the points that are shown and counted. Those of content that is off in Settings stay. */
    fun reset() {
        viewModelScope.launch {
            repository.setChecked(SALVAGE_ID, listing.first().map { it.item }.filter { it.isChecked }.map { it.id }, false)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                SalvageViewModel(
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.favoritesRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
