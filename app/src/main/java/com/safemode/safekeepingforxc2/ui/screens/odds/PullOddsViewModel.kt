package com.safemode.safekeepingforxc2.ui.screens.odds

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.SAVE_GROUPS
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.CoreCrystal
import com.safemode.safekeepingforxc2.domain.Idea
import com.safemode.safekeepingforxc2.domain.countTelling
import com.safemode.safekeepingforxc2.domain.groupChances
import com.safemode.safekeepingforxc2.domain.pullOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A Blade in the likely order. Chances are from 0 to 1. */
data class LikelyBlade(
    val id: String,
    val name: String,
    val element: String?,
    val next: Double,
    val perCrystal: Double,
    val isPity: Boolean,
    val isFound: Boolean,
    /** The Idea whose boosters help it. */
    val idea: Idea? = null
)

data class PullOddsUiState(
    /** The group the player picked, from 1 to 5, or null while it is worked out from their Blades. */
    val pickedGroup: Int? = null,
    /** The chance of each group, from the player's Blades. */
    val groupChances: List<Double> = emptyList(),
    /** How many of the player's Blades say something about the group, and how many there are. */
    val telling: Int = 0,
    val tellingTotal: Int = 0,
    val crystal: CoreCrystal = CoreCrystal.COMMON,
    /** The Idea that counts for the crystal, or null to leave Ideas out. */
    val idea: Idea? = null,
    val ideaLevel: Int = Idea.MAX_LEVEL,
    /** Whether the order is for a new save file, with the Blades already found in it too. */
    val fromStart: Boolean = false,
    val newGamePlus: Boolean = false,
    /** Off when New Game Plus is off in Settings, which leaves nothing to choose. */
    val offersNewGamePlus: Boolean = false,
    val blades: List<LikelyBlade> = emptyList(),
    val isLoading: Boolean = true
) {
    val likelyGroup: Int get() = groupChances.indices.maxBy { groupChances[it] } + 1
}

/** Which save group a player is likely in, going by the rare Blades they have, and which Blades should come next. */
class PullOddsViewModel(
    reference: ReferenceRepository,
    checklist: ChecklistRepository,
    private val settings: SettingsRepository
) : ViewModel() {

    private data class View(
        val crystal: CoreCrystal = CoreCrystal.COMMON,
        val idea: Idea? = null,
        val ideaLevel: Int = Idea.MAX_LEVEL,
        val fromStart: Boolean = false
    )

    private val view = MutableStateFlow(View())

    val uiState = combine(
        reference.observeItems(Categories.rareBlades.id),
        checklist.observeCheckedByCategory(),
        settings.pullPlan,
        settings.contentFilter,
        view
    ) { entries, checked, plan, filter, view ->
        val odds = reference.pullOdds()
        val byId = entries.associateBy { it.id }
        val owned = checked[Categories.rareBlades.id].orEmpty()
        val worked = odds.groupChances(owned)
        val groups = plan.group?.let { group -> List(SAVE_GROUPS) { if (it == group - 1) 1.0 else 0.0 } } ?: worked
        val order = odds.pullOrder(
            owned = if (view.fromStart) emptySet() else owned,
            groups = groups,
            crystal = view.crystal,
            later = plan.newGamePlus && filter.newGamePlus,
            switch2 = filter.switch2,
            helped = view.idea?.let { idea -> entries.filter { Idea.of(it.section) == idea }.map { it.id }.toSet() }.orEmpty(),
            ideaLevel = view.ideaLevel
        )
        PullOddsUiState(
            pickedGroup = plan.group,
            groupChances = worked,
            telling = odds.countTelling(owned),
            tellingTotal = odds.blades.count { !it.later },
            crystal = view.crystal,
            idea = view.idea,
            ideaLevel = view.ideaLevel,
            fromStart = view.fromStart,
            newGamePlus = plan.newGamePlus,
            offersNewGamePlus = filter.newGamePlus,
            blades = order.mapNotNull { chance ->
                val entry = byId[chance.id] ?: return@mapNotNull null
                LikelyBlade(
                    id = chance.id,
                    name = entry.title,
                    element = entry.section,
                    next = chance.next,
                    perCrystal = chance.perCrystal,
                    isPity = chance.pity >= 0.5,
                    isFound = chance.id in owned,
                    idea = Idea.of(entry.section)
                )
            },
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PullOddsUiState())

    /** Null goes back to working the group out. */
    fun setGroup(group: Int?) {
        viewModelScope.launch { settings.setPullGroup(group) }
    }

    fun setNewGamePlus(on: Boolean) {
        viewModelScope.launch { settings.setPullNewGamePlus(on) }
    }

    fun setCrystal(crystal: CoreCrystal) {
        view.value = view.value.copy(crystal = crystal)
    }

    /** Null leaves Ideas out of the odds. */
    fun setIdea(idea: Idea?) {
        view.value = view.value.copy(idea = idea)
    }

    fun setIdeaLevel(level: Int) {
        view.value = view.value.copy(ideaLevel = level.coerceIn(0, Idea.MAX_BOOSTED))
    }

    fun setFromStart(on: Boolean) {
        view.value = view.value.copy(fromStart = on)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                PullOddsViewModel(
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
