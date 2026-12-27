package com.safemode.safekeepingforxc2.ui.screens.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.domain.ENGAGED_BLADES
import com.safemode.safekeepingforxc2.domain.SkillPlan
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import com.safemode.safekeepingforxc2.ui.util.returnToPinnedHeader

private val TIPS = listOf(
    HelpTip(
        Icons.Outlined.Info,
        "Shows what your Blades' field skills open between them, and the fewest it takes. Levels add up. What you have " +
            "ticked off is left out."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "In the Switch 2 Edition every Blade you have counts without being equipped, unless it is out on a Merc Mission. " +
            "On the original Switch only the $ENGAGED_BLADES equipped in your party do. Turn off Switch 2 Edition in " +
            "Settings to plan for that."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "It starts with the Blades ticked in Rare Blades, at the levels unlocked in their Affinity Charts. Common " +
            "Blades have random skills, so they aren't counted here, but theirs add to yours in the game."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "Merc Missions go by field skills only. What else a mission asks of its Blades is in its entry."
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillPlannerScreen(
    onOpenLink: (EntryLink) -> Unit,
    onOpenMap: (MapFocus) -> Unit,
    modifier: Modifier = Modifier,
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: SkillPlannerViewModel = viewModel(factory = SkillPlannerViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf(false) }
    var possibleOpen by rememberSaveable { mutableStateOf(true) }
    var shortOpen by rememberSaveable { mutableStateOf(true) }
    val listState = rememberLazyListState()
    ScreenHelpEffect(tips = TIPS, onHelpChange = onHelpChange)

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val open: (SkillPlan) -> Unit = { plan ->
        val list = plan.spot.categoryId
        val item = plan.spot.itemId
        if (list != null && item != null) onOpenLink(EntryLink(plan.spot.title, list, item)) else plan.spot.focus?.let(onOpenMap)
    }

    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        item(key = "setup") {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(modifier = Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.pickedCount == 1) "1 Blade" else "${state.pickedCount} Blades",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (state.isCustom) "Picked here" else "The ones ticked in Rare Blades",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { picking = true }) { Text("Choose Blades") }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = state.fullyGrown, role = Role.Switch, onValueChange = viewModel::setFullyGrown)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Count their charts as finished",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    )
                    Switch(checked = state.fullyGrown, onCheckedChange = null)
                }
                FlowRow(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpotKind.entries.forEach { kind ->
                        FilterChip(selected = kind == state.kind, onClick = { viewModel.setKind(kind) }, label = { Text(kind.label) })
                    }
                }
                if (state.kind != SpotKind.MISSIONS) {
                    Text(
                        text = if (state.countsEveryBlade) {
                            "Switch 2 Edition: no need to equip them"
                        } else {
                            "Original Switch: equip them in your party, $ENGAGED_BLADES at most"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }
        }
        stickyHeader(key = "possible") {
            SectionHeader(
                title = "Ready",
                trailing = "${state.possible.size}",
                open = possibleOpen,
                onOpenChange = {
                    if (!it) listState.returnToPinnedHeader("possible")
                    possibleOpen = it
                }
            )
        }
        if (possibleOpen) plans(state.possible, state.countsEveryBlade, open)
        stickyHeader(key = "short") {
            SectionHeader(
                title = "Skills missing",
                trailing = "${state.short.size}",
                open = shortOpen,
                onOpenChange = {
                    if (!it) listState.returnToPinnedHeader("short")
                    shortOpen = it
                }
            )
        }
        if (shortOpen) plans(state.short, state.countsEveryBlade, open)
    }

    if (picking) {
        BladePicker(
            blades = state.blades,
            isCustom = state.isCustom,
            onChange = viewModel::setBlades,
            onDismiss = { picking = false }
        )
    }
}

private fun LazyListScope.plans(plans: List<SkillPlan>, countsEveryBlade: Boolean, onOpen: (SkillPlan) -> Unit) {
    items(plans, key = { it.spot.key }, contentType = { "plan" }) { plan ->
        PlanRow(plan, countsEveryBlade, onClick = { onOpen(plan) })
        HorizontalDivider()
    }
}

@Composable
private fun PlanRow(plan: SkillPlan, countsEveryBlade: Boolean, onClick: () -> Unit) {
    fun Map<String, Int>.said() = entries.joinToString(", ") { "${it.key} ${it.value}" }
    // A mission takes any level.
    val isMission = plan.spot.categoryId == Categories.mercMissions.id
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(plan.spot.title, style = MaterialTheme.typography.titleSmall)
        Text(plan.spot.place, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = "Needs " + if (isMission) plan.spot.needs.keys.joinToString(", ") else plan.spot.needs.said(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (plan.team.isNotEmpty()) {
            Text(
                text = (if (!plan.isPossible) "You have " else if (countsEveryBlade) "Enough with " else "Take ") + plan.team.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (!plan.isPossible) {
            Text(
                text = "Missing " + if (isMission) plan.missing.keys.joinToString(", ") else plan.missing.said(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = if (plan.couldHelp.isEmpty()) {
                    "No other rare Blade has it"
                } else {
                    "Could help: " + plan.couldHelp.take(SUGGESTIONS).joinToString(", ")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private const val SUGGESTIONS = 4

@Composable
private fun BladePicker(
    blades: List<PlannerBlade>,
    isCustom: Boolean,
    onChange: (Set<String>?) -> Unit,
    onDismiss: () -> Unit
) {
    val picked = blades.filter { it.isPicked }.map { it.id }.toSet()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Blades") },
        text = {
            LazyColumn {
                items(blades, key = { it.id }) { blade ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = blade.isPicked,
                                role = Role.Checkbox,
                                onValueChange = { onChange(if (it) picked + blade.id else picked - blade.id) }
                            )
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = blade.isPicked, onCheckedChange = null)
                        Text(
                            text = blade.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = {
            // Picking here leaves the Rare Blades list alone, so there has to be a way back to it.
            if (isCustom) TextButton(onClick = { onChange(null) }) { Text("Use Rare Blades") }
        }
    )
}
