package com.safemode.safekeepingforxc2.ui.screens.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.CHART_RINGS
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.ChartColumn
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.NodeGroup
import com.safemode.safekeepingforxc2.ui.components.ChecklistProgressHeader
import com.safemode.safekeepingforxc2.ui.components.CountStepper
import com.safemode.safekeepingforxc2.ui.components.ElementDot
import com.safemode.safekeepingforxc2.ui.components.LinkedText
import com.safemode.safekeepingforxc2.ui.components.RequirementBadges
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import com.safemode.safekeepingforxc2.ui.components.SortSelector
import com.safemode.safekeepingforxc2.ui.theme.color

/** "Special 1: Flame Nova", or plain "Affinity" for the spoke that has no name of its own. */
private val ChartColumn.title: String get() = if (name == kind) name else "$kind: $name"

/** One Blade's chart: the picture, the picked node, then every node as a list. */
@Composable
internal fun BladeChartPane(
    chart: ChartState,
    order: NodeOrder,
    onOrderChange: (NodeOrder) -> Unit,
    /** The node whose card is open. Held by the screen, so back can close it. */
    selectedId: String?,
    onSelectedChange: (String?) -> Unit,
    onShowAll: () -> Unit,
    onUnlockedChange: (NodeState, Boolean) -> Unit,
    onCountChange: (NodeState, Int) -> Unit,
    onUnlockAll: (List<NodeState>) -> Unit,
    onReset: (ChartState) -> Unit,
    onOpenLink: (EntryLink) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = chart.nodes.firstOrNull { it.id == selectedId }
    var showReset by rememberSaveable { mutableStateOf(false) }

    val sections = remember(chart.nodes, order) {
        when (order) {
            NodeOrder.SKILL -> chart.nodes.groupBy { it.column }
                .map { (column, nodes) -> column.title to nodes }

            NodeOrder.RING -> (1..CHART_RINGS).map { ring ->
                "Ring $ring" to chart.nodes.filter { it.node.ring == ring }
            }.filter { it.second.isNotEmpty() }
        }
    }

    val titleRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onShowAll) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "All Blades")
            }
            ElementDot(chart.blade.element, modifier = Modifier.padding(end = 10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = chart.blade.name, style = MaterialTheme.typography.titleLarge)
                    RequirementBadges(
                        dlc = chart.blade.dlc && Campaign.of(chart.blade.id).showsExpansionBadge,
                        ng = chart.blade.ng,
                        sw2 = chart.blade.sw2
                    )
                }
                Text(
                    text = "${chart.blade.element} - ${chart.blade.weapon} - ${chart.blade.role}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    val progress: @Composable () -> Unit = {
        ChecklistProgressHeader(
            foundCount = chart.progress.found,
            totalCount = chart.progress.total,
            noun = "unlocked",
            onReset = { showReset = true },
            action = {
                SortSelector(selected = order, options = NodeOrder.entries, onSelect = onOrderChange)
            }
        )
    }
    val nodeCard: @Composable () -> Unit = {
        SelectedNodeCard(
            state = selected,
            onClose = { onSelectedChange(null) },
            onUnlockedChange = onUnlockedChange,
            onCountChange = onCountChange,
            onOpenLink = onOpenLink,
            onUnlockUpTo = { node ->
                onUnlockAll(chart.nodes.filter { it.column == node.column && it.node.ring <= node.node.ring })
            }
        )
    }
    val picture: @Composable (Dp) -> Unit = { maxSize ->
        ChartCanvas(
            chart = chart,
            selectedId = selectedId,
            // A second tap on the same node, or a tap away from every node, closes the card.
            onTap = { node -> onSelectedChange(node?.id?.takeIf { it != selectedId }) },
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = maxSize)
        )
        ChartLegend()
    }
    val nodeList: LazyListScope.() -> Unit = {
        sections.forEach { (title, nodes) ->
            item(key = "section_$title") {
                SectionHeader(title, trailing = "${nodes.count { it.isUnlocked }} / ${nodes.size}")
            }
            items(nodes, key = { it.id }) { state ->
                NodeRow(
                    state = state,
                    showSkill = order == NodeOrder.RING,
                    isSelected = state.id == selectedId,
                    onUnlockedChange = { onUnlockedChange(state, it) },
                    onCountChange = { onCountChange(state, it) },
                    onOpenLink = onOpenLink
                )
                HorizontalDivider()
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= TWO_PANE_WIDTH
        if (isWide && maxHeight < SHORT_HEIGHT) {
            // A phone held sideways: the whole chart fits only if everything else moves beside it.
            val chartSize = ((maxHeight - 56.dp) * ChartGeometry.ASPECT_RATIO).coerceAtLeast(280.dp)
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { picture(chartSize) }
                VerticalDivider()
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    titleRow()
                    // The picked node leads the list, which jumps back up to show it.
                    val listState = rememberLazyListState()
                    LaunchedEffect(selectedId) { if (selectedId != null) listState.scrollToItem(0) }
                    LazyColumn(modifier = Modifier.weight(1f), state = listState) {
                        if (selected != null) item(key = "card") { nodeCard() }
                        item(key = "progress") { progress() }
                        nodeList()
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                titleRow()
                progress()
                HorizontalDivider()
                if (isWide) {
                    // Side by side, so the chart stays in view while the list scrolls.
                    Row(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            picture(MAX_CHART_SIZE)
                            nodeCard()
                        }
                        VerticalDivider()
                        LazyColumn(modifier = Modifier.weight(1f).fillMaxHeight(), content = nodeList)
                    }
                } else {
                    // The chart leads the list and scrolls away with it.
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        item(key = "chart") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                picture(MAX_CHART_SIZE)
                                nodeCard()
                            }
                        }
                        nodeList()
                    }
                }
            }
        }
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("Reset ${chart.blade.name}'s chart?") },
            text = {
                Text("Every node on this chart will be locked and its counts cleared. This can't be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onReset(chart)
                        showReset = false
                    }
                ) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("Cancel") } }
        )
    }
}

/** Wide enough for the chart and a readable list next to each other. */
private val TWO_PANE_WIDTH = 680.dp

/** Below this, a header above the chart would push most of it off the screen. */
private val SHORT_HEIGHT = 480.dp
private val MAX_CHART_SIZE = 640.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartLegend() {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        NodeGroup.entries.forEach { group ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(10.dp).background(group.color, CircleShape))
                Text(
                    text = group.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectedNodeCard(
    state: NodeState?,
    onClose: () -> Unit,
    onUnlockedChange: (NodeState, Boolean) -> Unit,
    onCountChange: (NodeState, Int) -> Unit,
    onOpenLink: (EntryLink) -> Unit,
    onUnlockUpTo: (NodeState) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        if (state == null) {
            Text(
                text = "Tap a node to see what it does and how to unlock it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            return@Card
        }
        Row {
            Column(
                modifier = Modifier.weight(1f).padding(start = 16.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(text = state.column.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${state.column.kind}, ring ${state.node.ring}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.padding(4.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Close node details")
            }
        }
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = state.node.effect, style = MaterialTheme.typography.bodyMedium)
            LinkedText(
                text = state.node.requirement?.let { "To unlock: $it" } ?: "Open as soon as its ring is.",
                links = state.node.links,
                onOpenLink = onOpenLink,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.node.count?.let { target ->
                CountStepper(
                    count = state.count,
                    target = target,
                    onCountChange = { onCountChange(state, it) },
                    label = state.node.requirement.orEmpty()
                )
            }
            Row {
                TextButton(onClick = { onUnlockedChange(state, !state.isUnlocked) }) {
                    Text(if (state.isUnlocked) "Lock" else "Unlock")
                }
                if (state.node.ring > 1 && !state.isUnlocked) {
                    TextButton(onClick = { onUnlockUpTo(state) }) { Text("Unlock up to here") }
                }
            }
        }
    }
}

@Composable
private fun NodeRow(
    state: NodeState,
    /** Names the skill, for the ring order where the header doesn't. */
    showSkill: Boolean,
    isSelected: Boolean,
    onUnlockedChange: (Boolean) -> Unit,
    onCountChange: (Int) -> Unit,
    onOpenLink: (EntryLink) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
            )
            .toggleable(value = state.isUnlocked, role = Role.Checkbox, onValueChange = onUnlockedChange)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = state.isUnlocked, onCheckedChange = null)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, end = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(8.dp)
                        .background(state.column.group.color, CircleShape)
                )
                Text(
                    text = if (showSkill) state.column.name else "Ring ${state.node.ring}",
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (state.isUnlocked) TextDecoration.LineThrough else null
                )
            }
            Text(text = state.node.effect, style = MaterialTheme.typography.bodyMedium)
            state.node.requirement?.let {
                LinkedText(
                    text = it,
                    links = state.node.links,
                    onOpenLink = onOpenLink,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // The rest of the row unlocks the node.
                    wholeLine = false
                )
            }
        }
        val target = state.node.count
        if (target != null && !state.isUnlocked) {
            CountStepper(
                count = state.count,
                target = target,
                onCountChange = onCountChange,
                label = state.node.requirement.orEmpty()
            )
        }
    }
}
