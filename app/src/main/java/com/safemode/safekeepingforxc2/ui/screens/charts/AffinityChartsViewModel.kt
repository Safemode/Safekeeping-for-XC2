package com.safemode.safekeepingforxc2.ui.screens.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.BladeChart
import com.safemode.safekeepingforxc2.data.reference.BladeInfo
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ChartColumn
import com.safemode.safekeepingforxc2.data.reference.ChartNode
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.data.reference.hasWords
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ProgressCount
import com.safemode.safekeepingforxc2.ui.components.SortOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A Blade in the list of charts. */
data class BladeRow(
    val blade: BladeInfo,
    val progress: ProgressCount,
    /** Ticked in the Rare Blades list. */
    val isAwakened: Boolean,
    /** The requirements that matched the search, when it was one of those and not the name. */
    val matchingRequirements: List<String> = emptyList()
)

/** One node with where the player is on it. */
data class NodeState(
    val id: String,
    val column: ChartColumn,
    val node: ChartNode,
    val isUnlocked: Boolean,
    val count: Int
)

data class ChartState(val blade: BladeInfo, val nodes: List<NodeState>, val progress: ProgressCount)

data class AffinityChartsUiState(
    val rows: List<BladeRow> = emptyList(),
    val total: ProgressCount = ProgressCount(0, 0),
    val elements: Set<String> = emptySet(),
    val awakenedOnly: Boolean = false,
    /** Every chart by Blade id, whatever the filters say, so an open chart never closes itself. */
    val charts: Map<String, ChartState> = emptyMap(),
    val order: NodeOrder = NodeOrder.SKILL,
    val isLoading: Boolean = true
)

/** How the nodes are listed under the chart. */
enum class NodeOrder(override val label: String, override val description: String) : SortOption {
    SKILL("Skill", "Each skill from ring 1 outward"),
    RING("Ring", "Everything in ring 1 first, then ring 2");

    companion object {
        fun fromStored(name: String?): NodeOrder = entries.firstOrNull { it.name == name } ?: SKILL
    }
}

private data class ChartFilters(val query: String, val elements: Set<String>, val awakenedOnly: Boolean)

class AffinityChartsViewModel(
    campaign: Campaign,
    reference: ReferenceRepository,
    private val repository: ChecklistRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    /** Where the ticks and counts are kept. */
    private val routeId = campaign.affinityChartsId

    val query = MutableStateFlow("")
    private val elements = MutableStateFlow<Set<String>>(emptySet())
    private val awakenedOnly = MutableStateFlow(false)
    private val filters = combine(query, elements, awakenedOnly, ::ChartFilters)

    private val order = settingsRepository.checklistSort(routeId)
        .map { NodeOrder.fromStored(it) }
        .distinctUntilChanged()

    private val charts = combine(
        combine(reference.observeBlades(campaign), reference.observeBladeCharts(campaign)) { blades, charts ->
            val byId = charts.associateBy { it.id }
            blades.mapNotNull { blade -> byId[blade.id]?.let { blade to it } }
        },
        repository.observeChecked(routeId),
        repository.observeCounts(routeId)
    ) { blades, unlocked, counts ->
        blades.map { (blade, chart) -> chartState(blade, chart, unlocked, counts) }
    }

    val uiState = combine(
        charts,
        repository.observeChecked(Categories.rareBlades.id),
        settingsRepository.contentFilter,
        filters,
        order
    ) { charts, awakened, content, filters, order ->
        val needle = filters.query.foldForSearch()
        val included = charts.filter { content.includes(it.blade.dlc, it.blade.ng, it.blade.sw2) }
        val rows = included
            .filter { filters.elements.isEmpty() || it.blade.element in filters.elements }
            .filter { !filters.awakenedOnly || it.blade.id in awakened }
            .mapNotNull { chart -> chart.asRow(needle, chart.blade.id in awakened) }
        AffinityChartsUiState(
            rows = rows,
            total = included.fold(ProgressCount(0, 0)) { sum, chart -> sum + chart.progress },
            elements = filters.elements,
            awakenedOnly = filters.awakenedOnly,
            charts = charts.associateBy { it.blade.id },
            order = order,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AffinityChartsUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun toggleElement(element: String) =
        elements.update { if (element in it) it - element else it + element }

    fun toggleAwakenedOnly() = awakenedOnly.update { !it }

    fun setOrder(order: NodeOrder) {
        viewModelScope.launch { settingsRepository.setChecklistSort(routeId, order.name) }
    }

    fun setUnlocked(node: NodeState, unlocked: Boolean) {
        viewModelScope.launch {
            val target = node.node.count
            // Keeps the count in step, so unticking a finished node doesn't leave it at 10 / 10.
            if (target != null) {
                repository.setCount(routeId, node.id, if (unlocked) target else 0, target)
            } else {
                repository.setChecked(routeId, node.id, unlocked)
            }
        }
    }

    fun setCount(node: NodeState, count: Int) {
        val target = node.node.count ?: return
        viewModelScope.launch { repository.setCount(routeId, node.id, count, target) }
    }

    /** Leaves the counts alone, so undoing it brings them back. */
    fun setUnlocked(nodeIds: List<String>, unlocked: Boolean) {
        viewModelScope.launch { repository.setChecked(routeId, nodeIds, unlocked) }
    }

    /** Locks nodes and starts their counts over. */
    fun lockAll(nodeIds: List<String>) {
        viewModelScope.launch { repository.clearItems(routeId, nodeIds) }
    }

    fun resetChart(chart: ChartState) {
        viewModelScope.launch { repository.clearItems(routeId, chart.nodes.map { it.id }) }
    }

    companion object {
        fun factory(campaign: Campaign) = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                AffinityChartsViewModel(
                    campaign,
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}

internal fun chartState(
    blade: BladeInfo,
    chart: BladeChart,
    unlocked: Set<String>,
    counts: Map<String, Int>
): ChartState {
    val nodes = chart.columns.flatMap { column ->
        column.nodes.map { node ->
            val id = chart.nodeId(column, node)
            NodeState(
                id = id,
                column = column,
                node = node,
                isUnlocked = id in unlocked,
                // A node ticked by hand or with the whole spoke has no count of its own.
                count = if (id in unlocked) node.count ?: 0 else counts[id] ?: 0
            )
        }
    }
    return ChartState(blade, nodes, ProgressCount(nodes.count { it.isUnlocked }, nodes.size))
}

/** The Blade's row, or null when the search matches neither the Blade nor anything on its chart. */
internal fun ChartState.asRow(needle: String, isAwakened: Boolean): BladeRow? {
    val row = BladeRow(blade, progress, isAwakened)
    if (needle.isEmpty()) return row
    val about = "${blade.name} ${blade.weapon} ${blade.element} ${blade.role}".foldForSearch()
    if (about.hasWords(needle)) return row
    val matching = nodes
        .filter { !it.isUnlocked }
        .filter { state ->
            state.column.name.foldForSearch().hasWords(needle) ||
                state.node.requirement?.foldForSearch()?.hasWords(needle) == true
        }
        .map { state -> "${state.column.name}, ring ${state.node.ring}: ${state.node.requirement ?: state.node.effect}" }
    return if (matching.isEmpty()) null else row.copy(matchingRequirements = matching)
}
