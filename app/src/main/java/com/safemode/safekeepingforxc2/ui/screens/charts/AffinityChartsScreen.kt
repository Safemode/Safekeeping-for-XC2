package com.safemode.safekeepingforxc2.ui.screens.charts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.ui.components.ChecklistProgressHeader
import com.safemode.safekeepingforxc2.ui.components.ElementChips
import com.safemode.safekeepingforxc2.ui.components.ElementDot
import com.safemode.safekeepingforxc2.ui.components.GameIconImage
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.RequirementBadges
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SearchDismissEffect
import com.safemode.safekeepingforxc2.ui.components.SearchField
import com.safemode.safekeepingforxc2.ui.theme.GameIcon

private fun listTips(campaign: Campaign) = listOf(
    HelpTip(Icons.Outlined.TouchApp, "Pick a Blade to open its chart."),
    HelpTip(
        Icons.Outlined.Info,
        "Search by Blade, weapon or role, or by what you are about to do: \"tirkin\" finds every " +
            "locked node that needs a Tirkin defeated." +
            if (campaign == Campaign.TORNA) {
                ""
            } else {
                " Awakened shows only the Blades you have ticked in Rare Blades."
            }
    )
)

private val CHART_TIPS = listOf(
    HelpTip(
        Icons.Outlined.TouchApp,
        "Tap a node to see what it does and what unlocks it. Tap it again, or the X, to close it. " +
            "Tap an underlined name to see where to find it."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "Use the plus and minus to count towards a requirement. The node unlocks itself at the " +
            "last one. A ring opens once its Affinity node is unlocked."
    ),
    HelpTip(
        Icons.Outlined.TouchApp,
        "The box on a banner in the list unlocks everything under it. Order the list by skill or by ring " +
            "to choose which. A node's card can do the same. Tap a banner to close or open it."
    )
)

@Composable
fun AffinityChartsScreen(
    modifier: Modifier = Modifier,
    campaign: Campaign = Campaign.MAIN,
    /** The Blade whose chart a link asked for. */
    focusBladeId: String? = null,
    onBackHandlerChange: ((() -> Unit)?) -> Unit = {},
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    /** Shows something a node's requirement names. */
    onOpenLink: (EntryLink) -> Unit = {},
    viewModel: AffinityChartsViewModel = viewModel(factory = AffinityChartsViewModel.factory(campaign))
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    var openBladeId by rememberSaveable(focusBladeId) { mutableStateOf(focusBladeId) }
    val chart = openBladeId?.let { state.charts[it] }
    var selectedNodeId by rememberSaveable(openBladeId) { mutableStateOf<String?>(null) }
    // Kept here rather than in the list, so it survives a chart being opened over it.
    val gridState = rememberLazyGridState()

    val tips = remember(campaign, chart == null) { if (chart != null) CHART_TIPS else listTips(campaign) }
    ScreenHelpEffect(tips = tips, onHelpChange = onHelpChange)

    // Back closes the node card, then a chart opened from this list, then clears the search. A chart opened by a link
    // is left to the normal back, which returns to wherever the link was.
    val closesChart = openBladeId != null && openBladeId != focusBladeId
    SearchDismissEffect(
        active = (chart != null && selectedNodeId != null) || closesChart || (openBladeId == null && query.isNotBlank()),
        onDismiss = {
            when {
                selectedNodeId != null -> selectedNodeId = null
                openBladeId != null -> openBladeId = null
                else -> viewModel.setQuery("")
            }
        },
        onDismissChange = onBackHandlerChange
    )

    when {
        state.isLoading -> Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        chart != null -> BladeChartPane(
            chart = chart,
            order = state.order,
            onOrderChange = viewModel::setOrder,
            selectedId = selectedNodeId,
            onSelectedChange = { selectedNodeId = it },
            onShowAll = { openBladeId = null },
            onUnlockedChange = viewModel::setUnlocked,
            onCountChange = viewModel::setCount,
            onSetUnlocked = viewModel::setUnlocked,
            onLockAll = viewModel::lockAll,
            onReset = viewModel::resetChart,
            onOpenLink = onOpenLink,
            modifier = modifier
        )

        else -> Column(modifier = modifier.fillMaxSize()) {
            ChecklistProgressHeader(
                foundCount = state.total.found,
                totalCount = state.total.total,
                noun = "nodes unlocked"
            )
            HorizontalDivider()
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 320.dp),
                state = gridState,
                contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        SearchField(
                            query = query,
                            onQueryChange = viewModel::setQuery,
                            placeholder = "Search Blades or requirements"
                        )
                        ElementChips(
                            selected = state.elements,
                            onToggle = viewModel::toggleElement,
                            leading = {
                                // Torna's Blades are with you from the start.
                                if (campaign == Campaign.MAIN) {
                                    FilterChip(
                                        selected = state.awakenedOnly,
                                        onClick = viewModel::toggleAwakenedOnly,
                                        label = { Text("Awakened") }
                                    )
                                }
                            },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
                if (state.rows.isEmpty()) {
                    item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = when {
                                state.total.total == 0 -> Campaign.SWITCHED_OFF
                                state.awakenedOnly ->
                                    "No awakened Blade matches. Tick the Blades you have in the Rare Blades list."
                                else -> "No Blade matches."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
                items(state.rows, key = { it.blade.id }) { row ->
                    BladeCard(
                        row = row,
                        onClick = { openBladeId = row.blade.id },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BladeCard(row: BladeRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open the chart of ${row.blade.name}", onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ElementDot(row.blade.element, modifier = Modifier.padding(end = 10.dp))
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = row.blade.name, style = MaterialTheme.typography.titleMedium)
                    RequirementBadges(
                        dlc = row.blade.dlc && Campaign.of(row.blade.id).showsExpansionBadge,
                        ng = row.blade.ng,
                        sw2 = row.blade.sw2
                    )
                }
                if (row.progress.total > 0 && row.progress.found == row.progress.total) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Complete",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(20.dp)
                    )
                }
                Text(
                    text = "${row.progress.found} / ${row.progress.total}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Torna's two weapons without an icon leave the line as it was.
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                GameIcon.ofWeapon(row.blade.weapon)?.let { GameIconImage(it, Modifier.padding(end = 8.dp), size = 24.dp) }
                Text(
                text = listOfNotNull(
                    row.blade.element,
                    row.blade.weapon,
                    row.blade.role,
                    "Awakened".takeIf { row.isAwakened }
                ).joinToString(" - "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            row.matchingRequirements.take(MAX_MATCH_LINES).forEach { requirement ->
                Text(
                    text = requirement,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (row.matchingRequirements.size > MAX_MATCH_LINES) {
                Text(
                    text = "and ${row.matchingRequirements.size - MAX_MATCH_LINES} more",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            LinearProgressIndicator(
                progress = { if (row.progress.total == 0) 0f else row.progress.found.toFloat() / row.progress.total },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            )
        }
    }
}

private const val MAX_MATCH_LINES = 4
