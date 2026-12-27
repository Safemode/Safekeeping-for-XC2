package com.safemode.safekeepingforxc2.ui.screens.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.DriverChart
import com.safemode.safekeepingforxc2.data.reference.DriverSkill
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SkillState(val id: String, val skill: DriverSkill, val isLearned: Boolean)

/** One Driver's skills and the SP they come to. */
data class DriverState(val id: String, val name: String, val skills: List<SkillState>) {
    val learnedCount: Int get() = skills.count { it.isLearned }
    val spentSp: Int get() = skills.filter { it.isLearned }.sumOf { it.skill.sp }
    val totalSp: Int get() = skills.sumOf { it.skill.sp }
    val remainingSp: Int get() = totalSp - spentSp
}

data class DriverChartsUiState(
    val drivers: List<DriverState> = emptyList(),
    /** The columns the player has closed, for every Driver alike. */
    val closedSections: Set<String> = emptySet(),
    val isLoading: Boolean = true
)

class DriverChartsViewModel(
    private val campaign: Campaign,
    reference: ReferenceRepository,
    private val repository: ChecklistRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    /** Where the ticks are kept. */
    private val routeId = campaign.driverChartsId

    val uiState = combine(
        reference.observeDriverCharts(campaign),
        repository.observeChecked(routeId),
        settingsRepository.contentFilter,
        settingsRepository.closedSections(routeId)
    ) { charts, learned, content, closed ->
        DriverChartsUiState(
            drivers = charts.filter { campaign == Campaign.MAIN || content.expansionPass }
                .map { driverState(it, learned, includeSecondPage = content.newGamePlus) },
            closedSections = closed,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DriverChartsUiState())

    fun setLearned(skillId: String, learned: Boolean) {
        viewModelScope.launch { repository.setChecked(routeId, skillId, learned) }
    }

    fun setLearned(skillIds: List<String>, learned: Boolean) {
        viewModelScope.launch { repository.setChecked(routeId, skillIds, learned) }
    }

    fun setSectionsOpen(sections: Collection<String>, open: Boolean) {
        viewModelScope.launch { settingsRepository.setSectionsOpen(routeId, sections, open) }
    }

    fun reset(driver: DriverState) {
        viewModelScope.launch { repository.clearItems(routeId, driver.skills.map { it.id }) }
    }

    companion object {
        fun factory(campaign: Campaign) = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                DriverChartsViewModel(
                    campaign,
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}

internal fun driverState(chart: DriverChart, learned: Set<String>, includeSecondPage: Boolean) = DriverState(
    id = chart.id,
    name = chart.name,
    skills = chart.skills
        .filter { includeSecondPage || it.round == 1 }
        .sortedWith(compareBy({ it.round }, { it.col }, { it.row }))
        .map { skill -> chart.skillId(skill).let { SkillState(it, skill, it in learned) } }
)
