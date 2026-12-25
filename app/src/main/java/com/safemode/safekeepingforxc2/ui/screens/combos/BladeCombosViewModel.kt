package com.safemode.safekeepingforxc2.ui.screens.combos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.ComboRoute
import com.safemode.safekeepingforxc2.data.reference.Element
import com.safemode.safekeepingforxc2.data.reference.possibleWith
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** The routes that finish on one element, and so seal the same thing. */
data class ComboGroup(val finisher: String, val seal: String?, val routes: List<ComboRoute>)

data class BladeCombosUiState(
    val team: Set<String> = emptySet(),
    val groups: List<ComboGroup> = emptyList(),
    val routeCount: Int = 0,
    val isLoading: Boolean = true
)

class BladeCombosViewModel(reference: ReferenceRepository) : ViewModel() {

    private val team = MutableStateFlow<Set<String>>(emptySet())

    val uiState = combine(flow { emit(reference.comboRoutes()) }, team) { routes, team ->
        val possible = routes.possibleWith(team)
        val byFinisher = possible.groupBy { it.elements.last() }
        BladeCombosUiState(
            team = team,
            groups = Element.entries.mapNotNull { element ->
                byFinisher[element.label]?.let { ComboGroup(element.label, it.first().seal, it) }
            },
            routeCount = possible.size,
            isLoading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BladeCombosUiState())

    fun toggle(element: String) = team.update { if (element in it) it - element else it + element }

    fun clear() {
        team.value = emptySet()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                BladeCombosViewModel(app.container.referenceRepository)
            }
        }
    }
}
