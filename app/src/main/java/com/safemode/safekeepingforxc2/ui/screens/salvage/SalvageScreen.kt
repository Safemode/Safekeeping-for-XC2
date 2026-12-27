package com.safemode.safekeepingforxc2.ui.screens.salvage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.CylinderTable
import com.safemode.safekeepingforxc2.data.reference.Drop
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.data.reference.MapSpot
import com.safemode.safekeepingforxc2.data.reference.SALVAGE_ID
import com.safemode.safekeepingforxc2.data.reference.SalvagePoint
import com.safemode.safekeepingforxc2.data.reference.asPercent
import com.safemode.safekeepingforxc2.domain.SectionState
import com.safemode.safekeepingforxc2.domain.finished
import com.safemode.safekeepingforxc2.ui.components.ChecklistItemRow
import com.safemode.safekeepingforxc2.ui.components.ChecklistProgressHeader
import com.safemode.safekeepingforxc2.ui.components.DetailPanel
import com.safemode.safekeepingforxc2.ui.components.FOUND_ITEMS
import com.safemode.safekeepingforxc2.ui.components.FactRow
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.HiddenFoundNote
import com.safemode.safekeepingforxc2.ui.components.HideFoundToggle
import com.safemode.safekeepingforxc2.ui.components.MapSpots
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SearchDismissEffect
import com.safemode.safekeepingforxc2.ui.components.SearchField
import com.safemode.safekeepingforxc2.ui.components.SectionClearDialog
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import com.safemode.safekeepingforxc2.ui.components.SectionJump
import com.safemode.safekeepingforxc2.ui.components.rememberSectionTicker
import com.safemode.safekeepingforxc2.ui.components.sectionTip
import com.safemode.safekeepingforxc2.ui.util.rememberFinishedSections
import com.safemode.safekeepingforxc2.ui.util.returnToPinnedHeader
import com.safemode.safekeepingforxc2.ui.util.scrollToRow
import com.safemode.safekeepingforxc2.ui.util.sectionedItems
import kotlinx.coroutines.launch

private val TIPS = listOf(
    sectionTip(canTick = true),
    HelpTip(
        Icons.Outlined.Info,
        "Open a point and pick a cylinder to see its odds. Chest and Enemies are the chance of each " +
            "coming up at all. The figures beside treasure and materials are the chance per draw, so " +
            "a good haul can hold several."
    ),
    HelpTip(
        Icons.Outlined.Lightbulb,
        "Cylinders cost 500 G for Normal, 2,000 G for Silver, 10,000 G for Golden and 50,000 G for " +
            "Premium. Better cylinders bring up more chests and fewer enemies."
    ),
    HelpTip(
        Icons.Outlined.Lightbulb,
        "Search a treasure or material to see every point that gives it. Salvage Treasure lists the " +
            "best points for each treasure and what it sells for."
    )
)

/** The rows and headers in the order they are drawn, so a link can be scrolled to. */
private sealed interface SalvageListRow {
    val key: String

    data class Area(val name: String, val isOpen: Boolean, val state: SectionState?) : SalvageListRow {
        override val key get() = "area_$name"
    }

    data class Point(val row: SalvageRow) : SalvageListRow {
        override val key get() = row.item.id
    }
}

/** The search field and divider that lead the list. */
private const val LEADING_ITEMS = 2

@Composable
fun SalvageScreen(
    modifier: Modifier = Modifier,
    focusPointId: String? = null,
    onSearchDismissChange: ((() -> Unit)?) -> Unit = {},
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    /** Shows a point's place on a map. */
    onOpenMap: (MapFocus) -> Unit = {},
    viewModel: SalvageViewModel = viewModel(factory = SalvageViewModel.Factory)
) {
    val loaded by viewModel.uiState.collectAsStateWithLifecycle()
    val finished = rememberFinishedSections(loaded.isLoading) { loaded.areas.finished() }
    val state = remember(loaded, finished?.closed) {
        loaded.copy(closedAreas = loaded.closedAreas + finished?.closed.orEmpty())
    }
    val query by viewModel.query.collectAsStateWithLifecycle()
    var expandedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    // One choice for the whole screen: comparing points only makes sense with the same cylinder.
    var cylinder by rememberSaveable { mutableStateOf("Golden") }
    var showReset by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // A search looks inside closed areas too.
    val isSearching = state.query.isNotBlank()
    val rows = remember(state) {
        state.rows.groupBy { it.point.area }.flatMap { (area, points) ->
            val open = isSearching || area !in state.closedAreas
            listOf(SalvageListRow.Area(area, open, state.areas[area].takeUnless { isSearching })) +
                if (open) points.map { SalvageListRow.Point(it) } else emptyList()
        }
    }
    val ticker = rememberSectionTicker(onSet = viewModel::setChecked)
    fun setAreasOpen(areas: Collection<String>, open: Boolean) {
        if (open) finished?.open(areas)
        viewModel.setAreasOpen(areas, open)
    }

    ScreenHelpEffect(tips = TIPS, onHelpChange = onHelpChange)
    SearchDismissEffect(
        active = query.isNotBlank(),
        onDismiss = { viewModel.setQuery("") },
        onDismissChange = onSearchDismissChange
    )

    LaunchedEffect(focusPointId) { focusPointId?.let(viewModel::reveal) }
    var focusApplied by rememberSaveable(focusPointId) { mutableStateOf(false) }
    val focusIndex = remember(rows, focusPointId) { rows.indexOfFirst { it.key == focusPointId } }
    LaunchedEffect(focusPointId, state.isLoading) {
        if (state.isLoading || focusApplied) return@LaunchedEffect
        val area = state.areas.values.firstOrNull { focusPointId in it.checkedIds || focusPointId in it.uncheckedIds }
        if (area != null && area.title in state.closedAreas) setAreasOpen(listOf(area.title), true)
    }
    LaunchedEffect(focusPointId, focusIndex >= 0) {
        if (focusPointId == null || focusIndex < 0 || focusApplied) return@LaunchedEffect
        focusApplied = true
        if (focusPointId !in expandedIds) expandedIds = expandedIds + focusPointId
        listState.scrollToRow(LEADING_ITEMS + focusIndex)
    }

    Column(modifier = modifier.fillMaxSize()) {
        ChecklistProgressHeader(
            foundCount = state.foundCount,
            totalCount = state.totalCount,
            noun = "salvaged",
            onReset = { showReset = true },
            action = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val areas = rows.filterIsInstance<SalvageListRow.Area>().map { it.name }
                    SectionJump(
                        sections = areas,
                        closed = state.closedAreas,
                        onSetAllOpen = { open: Boolean ->
                            if (!open) listState.returnToPinnedHeader()
                            setAreasOpen(areas, open)
                        }.takeUnless { isSearching },
                        onJump = { area ->
                            if (area in state.closedAreas) setAreasOpen(listOf(area), true)
                            val index = rows.indexOfFirst { it is SalvageListRow.Area && it.name == area }
                            if (index >= 0) scope.launch { listState.scrollToItem(LEADING_ITEMS + index) }
                        }
                    )
                    if (state.foundCount > 0) {
                        HideFoundToggle(
                            hiding = state.hideFound,
                            onHidingChange = viewModel::setHideFound,
                            noun = FOUND_ITEMS
                        )
                    }
                }
            }
        )
        HorizontalDivider()
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            item(key = "search") {
                SearchField(
                    query = query,
                    onQueryChange = viewModel::setQuery,
                    placeholder = "Search points, treasure or materials",
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            item(key = "leading_divider") { HorizontalDivider() }
            if (rows.isEmpty()) {
                item(key = "none") {
                    Text(
                        text = if (state.hiddenCount > 0) {
                            "Every matching point is already ticked."
                        } else {
                            "No salvage point matches \"${state.query.trim()}\"."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            sectionedItems(rows, isHeader = { it is SalvageListRow.Area }, key = { it.key }) { row ->
                when (row) {
                    is SalvageListRow.Area -> SectionHeader(
                        title = row.name,
                        trailing = row.state?.progress,
                        open = row.isOpen,
                        onOpenChange = { open: Boolean ->
                            if (!open) listState.returnToPinnedHeader(row.key)
                            setAreasOpen(listOf(row.name), open)
                        }.takeUnless { isSearching },
                        checks = row.state,
                        onCheckAll = ticker::toggle
                    )

                    is SalvageListRow.Point -> {
                        val id = row.row.item.id
                        ChecklistItemRow(
                            item = row.row.item,
                            onCheckedChange = { viewModel.setChecked(id, it) },
                            onFavoriteChange = { viewModel.setFavorite(id, it) },
                            expanded = id in expandedIds,
                            onExpandedChange = { open ->
                                expandedIds = if (open) expandedIds + id else expandedIds - id
                            },
                            details = {
                                SalvageDetails(
                                    point = row.row.point,
                                    cylinder = cylinder,
                                    onCylinderChange = { cylinder = it },
                                    onOpenMap = { onOpenMap(it.focus(SALVAGE_ID, id)) }
                                )
                            }
                        )
                        if (row.row.matches.isNotEmpty()) {
                            Text(
                                text = "Gives ${row.row.matches.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
            if (state.hiddenCount > 0) {
                item(key = "hidden_found") {
                    HiddenFoundNote(
                        count = state.hiddenCount,
                        noun = FOUND_ITEMS,
                        onShow = { viewModel.setHideFound(false) }
                    )
                }
            }
        }
    }

    SectionClearDialog(ticker, onClear = { viewModel.setChecked(it, false) })

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("Reset the Salvage Guide?") },
            text = { Text("Every salvage point will be unticked. This can't be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.reset()
                        showReset = false
                    }
                ) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("Cancel") } }
        )
    }
}

/** A point's odds with one cylinder, and with one side of the story where the story changes it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalvageDetails(
    point: SalvagePoint,
    cylinder: String,
    onCylinderChange: (String) -> Unit,
    onOpenMap: (MapSpot) -> Unit
) {
    var variantIndex by rememberSaveable(point.id) { mutableIntStateOf(0) }
    val variant = point.variants.getOrElse(variantIndex) { point.variants.first() }
    // A point that doesn't take the chosen cylinder shows its first one instead of nothing.
    val table = variant.cylinders.firstOrNull { it.cylinder == cylinder } ?: variant.cylinders.first()

    DetailPanel {
        if (point.variants.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                point.variants.forEachIndexed { index, option ->
                    FilterChip(
                        selected = option == variant,
                        onClick = { variantIndex = index },
                        label = { Text(option.label) }
                    )
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            variant.cylinders.forEach { option ->
                FilterChip(
                    selected = option == table,
                    onClick = { onCylinderChange(option.cylinder) },
                    label = { Text(option.cylinder) }
                )
            }
        }
        CylinderOdds(table)
        MapSpots(point.maps, onOpenMap)
    }
}

@Composable
private fun CylinderOdds(table: CylinderTable) {
    Row {
        FactRow("Chest", table.chest.asPercent(), Modifier.weight(1f))
        FactRow("Enemies", table.monsters.asPercent(), Modifier.weight(1f))
    }
    DropTable("Treasure", table.treasure)
    DropTable("Materials", table.items)
    if (table.enemies.isNotEmpty()) FactRow("Enemies that can appear", table.enemies.joinToString(", "))
}

@Composable
private fun DropTable(title: String, drops: List<Drop>) {
    if (drops.isEmpty()) return
    // Capped, or on a tablet each percentage ends up a screen away from its item.
    Column(modifier = Modifier.widthIn(max = 420.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        drops.forEach { drop ->
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = drop.name,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = drop.percent.asPercent(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
