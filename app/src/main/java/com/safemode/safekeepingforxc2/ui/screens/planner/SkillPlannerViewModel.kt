package com.safemode.safekeepingforxc2.ui.screens.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.AFFINITY_CHARTS_ID
import com.safemode.safekeepingforxc2.data.reference.BladeChart
import com.safemode.safekeepingforxc2.data.reference.BladeInfo
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.SPOILER_BAR
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ENGAGED_BLADES
import com.safemode.safekeepingforxc2.domain.SkillPlan
import com.safemode.safekeepingforxc2.domain.SkillSpot
import com.safemode.safekeepingforxc2.domain.chestSpots
import com.safemode.safekeepingforxc2.domain.mapSpots
import com.safemode.safekeepingforxc2.domain.missionSpots
import com.safemode.safekeepingforxc2.domain.plan
import com.safemode.safekeepingforxc2.domain.skilledBlades
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SpotKind(val label: String) {
    CHESTS("Treasure chests"),
    SPOTS("Field skill spots"),
    MISSIONS("Merc Missions")
}

data class PlannerBlade(val id: String, val name: String, val isPicked: Boolean)

data class PlannerUiState(
    val kind: SpotKind = SpotKind.CHESTS,
    val blades: List<PlannerBlade> = emptyList(),
    /** Whether the Blades were picked here, rather than being the ones ticked in Rare Blades. */
    val isCustom: Boolean = false,
    /** Counts the levels the Blades can reach, not the ones they have. */
    val fullyGrown: Boolean = false,
    /** Whether Blades help without being equipped, as in the Switch 2 Edition. */
    val countsEveryBlade: Boolean = false,
    val possible: List<SkillPlan> = emptyList(),
    val short: List<SkillPlan> = emptyList(),
    val isLoading: Boolean = true
) {
    val pickedCount: Int get() = blades.count { it.isPicked }
}

/** Which chests, spots and Merc Missions a player's Blades can open between them, and what they lack for the rest. */
class SkillPlannerViewModel(
    reference: ReferenceRepository,
    checklist: ChecklistRepository,
    private val settings: SettingsRepository
) : ViewModel() {

    private val kind = MutableStateFlow(SpotKind.CHESTS)

    private data class Spots(val byKind: Map<SpotKind, List<SkillSpot>>)

    private data class Roster(val blades: List<BladeInfo>, val charts: List<BladeChart>, val isSwitch2: Boolean)

    private val spots = combine(
        reference.observeItems(listOf(CHESTS, MISSIONS)),
        reference.observeMaps(Campaign.MAIN),
        settings.contentFilter
    ) { (chests, missions), maps, filter ->
        Spots(
            mapOf(
                SpotKind.CHESTS to chestSpots(chests, CHESTS),
                SpotKind.SPOTS to mapSpots(maps, Categories.fieldSkills.id),
                SpotKind.MISSIONS to missionSpots(missions.filter { filter.includes(it.dlc, it.ng, it.sw2) }, MISSIONS)
            )
        )
    }

    private val roster = combine(
        reference.observeBlades(Campaign.MAIN),
        reference.observeBladeCharts(Campaign.MAIN),
        settings.contentFilter
    ) { blades, charts, filter ->
        // A Blade whose name is still a spoiler is no help as a suggestion.
        val known = blades.filter { it.name != SPOILER_BAR && filter.includes(it.dlc, it.ng, it.sw2) }.sortedBy { it.name }
        Roster(known, charts, filter.switch2)
    }

    val uiState = combine(
        spots,
        roster,
        checklist.observeCheckedByCategory(),
        settings.skillPlanner,
        kind
    ) { spots, (blades, charts, isSwitch2), checked, planner, kind ->
        val awakened = checked[Categories.rareBlades.id].orEmpty()
        val picked = planner.bladeIds ?: awakened
        val unlocked = if (planner.fullyGrown) null else checked[AFFINITY_CHARTS_ID].orEmpty()
        val (mine, others) = blades.partition { it.id in picked }
        val team = skilledBlades(mine, charts, unlocked)
        // What a Blade yet to join could do for the player is what it can grow into.
        val rest = skilledBlades(others, charts, null)
        // Blades still have to be sent on a mission.
        val countsEveryBlade = isSwitch2 && kind != SpotKind.MISSIONS
        val limit = if (countsEveryBlade) Int.MAX_VALUE else ENGAGED_BLADES
        val plans = spots.byKind.getValue(kind)
            .filterNot { it.itemId != null && it.itemId in checked[it.categoryId].orEmpty() }
            .map { it.plan(team, rest, limit) }
        val (possible, short) = plans.partition { it.isPossible }
        PlannerUiState(
            kind = kind,
            blades = blades.map { PlannerBlade(it.id, it.name, it.id in picked) },
            isCustom = planner.bladeIds != null,
            fullyGrown = planner.fullyGrown,
            countsEveryBlade = countsEveryBlade,
            possible = possible,
            short = short.sortedBy { it.missing.values.sum() },
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlannerUiState())

    fun setKind(value: SpotKind) {
        kind.value = value
    }

    /** Null goes back to the Blades ticked in Rare Blades. */
    fun setBlades(ids: Set<String>?) {
        viewModelScope.launch { settings.setPlannerBlades(ids) }
    }

    fun setFullyGrown(on: Boolean) {
        viewModelScope.launch { settings.setPlannerFullyGrown(on) }
    }

    companion object {
        private val CHESTS = Categories.chests.id
        private val MISSIONS = Categories.mercMissions.id

        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                SkillPlannerViewModel(
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
