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
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.data.reference.pointsMatching
import com.safemode.safekeepingforxc2.data.repository.ContentFilter
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** A map in the list. [matches] counts the points a search found on it, 0 when only its name matched. */
data class MapRow(val map: GameMap, val matches: Int)

data class MapsUiState(
    /** Every map, without the points Settings leaves out. */
    val data: MapData = MapData(emptyList(), emptyList()),
    val rows: List<MapRow> = emptyList(),
    val isLoading: Boolean = true
)

class MapsViewModel(
    campaign: Campaign,
    reference: ReferenceRepository,
    contentFilter: Flow<ContentFilter>
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** The kinds switched off, for every map alike. */
    private val _hidden = MutableStateFlow(emptySet<MapKind>())
    val hidden: StateFlow<Set<MapKind>> = _hidden.asStateFlow()

    private val data = combine(flow { emit(reference.maps(campaign)) }, contentFilter) { all, content ->
        all.copy(
            maps = all.maps.map { map ->
                map.copy(points = map.points.filter { content.includes(it.dlc, it.ng, it.sw2) })
            }.filter { it.points.isNotEmpty() }
        )
    }

    val uiState = combine(data, query) { data, text ->
        MapsUiState(data, rows = data.maps.search(text.foldForSearch()), isLoading = false)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MapsUiState())

    fun setQuery(value: String) {
        _query.value = value
    }

    fun toggle(kind: MapKind) = _hidden.update { if (kind in it) it - kind else it + kind }

    fun setHidden(kinds: Collection<MapKind>, hidden: Boolean) =
        _hidden.update { if (hidden) it + kinds else it - kinds.toSet() }

    companion object {
        fun factory(campaign: Campaign) = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                MapsViewModel(campaign, app.container.referenceRepository, app.container.settingsRepository.contentFilter)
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
            val named = needle in "${map.region} ${map.name}".foldForSearch()
            if (matches > 0 || named) MapRow(map, matches) else null
        }
    }
