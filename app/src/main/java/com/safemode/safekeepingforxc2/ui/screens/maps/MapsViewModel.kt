package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.GameMap
import com.safemode.safekeepingforxc2.data.reference.MapData
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.data.reference.hasWords
import com.safemode.safekeepingforxc2.data.reference.pointsMatching
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.MapMemory
import com.safemode.safekeepingforxc2.domain.MapView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A map in the list. [matches] counts the points a search found on it, 0 when only its name matched. */
data class MapRow(val map: GameMap, val matches: Int)

data class MapsUiState(
    /** Every map, without the points Settings leaves out. */
    val data: MapData = MapData(emptyList(), emptyList()),
    val rows: List<MapRow> = emptyList(),
    /** Every point whose entry is ticked. */
    val done: Set<MapPoint> = emptySet(),
    /** The ones of them kept off the maps. Empty while that is switched off. */
    val heldBack: Set<MapPoint> = emptySet(),
    val hideDone: Boolean = false,
    /** The regions the player has closed. A search shows them open. */
    val closedRegions: Set<String> = emptySet(),
    val isSearching: Boolean = false,
    val isLoading: Boolean = true
)

class MapsViewModel(
    campaign: Campaign,
    private val reference: ReferenceRepository,
    private val settingsRepository: SettingsRepository,
    repository: ChecklistRepository,
    private val memory: MapMemory = MapMemory()
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** What the setting is saved under, and the closed regions. */
    private val listId = campaign.mapsId

    /** The kinds switched off, for every map alike. */
    val hidden: StateFlow<Set<MapKind>> = settingsRepository.hiddenOnMaps(listId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapKind.HIDDEN_AT_FIRST)

    private val data = combine(reference.observeMaps(campaign), settingsRepository.contentFilter) { all, content ->
        all.copy(
            maps = all.maps.map { map ->
                map.copy(points = map.points.filter { content.includes(it.dlc, it.ng, it.sw2) })
            }.filter { it.points.isNotEmpty() }
        )
    }

    private val done = combine(data, repository.observeCheckedByCategory()) { data, checked ->
        data.maps.flatMap { map -> map.points.filter { it.canTick && it.itemId in checked[it.categoryId].orEmpty() } }.toSet()
    }

    private val progress = combine(
        done,
        settingsRepository.hideFound(listId).distinctUntilChanged()
    ) { done, hide ->
        Triple(done, hide, if (hide) done else emptySet())
    }

    val uiState = combine(
        data,
        query,
        settingsRepository.closedSections(listId),
        progress
    ) { data, text, closed, (done, hideDone, heldBack) ->
        val needle = text.foldForSearch()
        MapsUiState(
            data = data,
            rows = data.maps.search(needle),
            done = done,
            heldBack = heldBack,
            hideDone = hideDone,
            closedRegions = closed,
            isSearching = needle.isNotEmpty(),
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapsUiState())

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setRegionsOpen(regions: Collection<String>, open: Boolean) {
        viewModelScope.launch { settingsRepository.setSectionsOpen(listId, regions, open) }
    }

    fun toggle(kind: MapKind) = setHidden(listOf(kind), kind !in hidden.value)

    fun setHidden(kinds: Collection<MapKind>, hidden: Boolean) {
        viewModelScope.launch { settingsRepository.setHiddenOnMaps(listId, kinds, hidden) }
    }

    /** Notes [mapId] as the one the map button opens. */
    fun setLastMap(mapId: String) {
        viewModelScope.launch { settingsRepository.setLastMap(listId, mapId) }
    }

    /** Where [mapId] was left, or null when it hasn't been open since the app was started. */
    fun lastView(mapId: String): MapView? = memory[mapId]

    fun setLastView(mapId: String, view: MapView) {
        memory[mapId] = view
    }

    /** What the entry a link came from is called. */
    suspend fun nameOf(focus: MapFocus): String? =
        reference.observeItems(focus.categoryId).first().firstOrNull { it.id == focus.itemId }?.title

    fun setHideDone(hide: Boolean) {
        viewModelScope.launch { settingsRepository.setHideFound(listId, hide) }
    }

    companion object {
        fun factory(campaign: Campaign) = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                MapsViewModel(
                    campaign,
                    app.container.referenceRepository,
                    app.container.settingsRepository,
                    app.container.checklistRepository,
                    app.container.mapMemory
                )
            }
        }
    }
}

internal fun List<GameMap>.search(needle: String): List<MapRow> =
    if (needle.isEmpty()) {
        map { MapRow(it, 0) }
    } else {
        mapNotNull { map ->
            val matches = map.pointsMatching(needle).size
            val named = "${map.region} ${map.name}".foldForSearch().hasWords(needle)
            if (matches > 0 || named) MapRow(map, matches) else null
        }
    }
