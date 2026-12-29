package com.safemode.safekeepingforxc2.ui.screens.odds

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.domain.CoreCrystal
import com.safemode.safekeepingforxc2.domain.ENOUGH_BLADES
import com.safemode.safekeepingforxc2.domain.Idea
import com.safemode.safekeepingforxc2.ui.components.CountStepper
import com.safemode.safekeepingforxc2.ui.components.ElementDot
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import kotlin.math.roundToInt

private val TIPS = listOf(
    HelpTip(
        Icons.Outlined.Info,
        "A new save file is put in one of five groups, which sets the odds of each random rare Blade. The game never " +
            "shows the group, so this works out the likely one from the Blades ticked in Rare Blades."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "It is a guess. Tried on made-up save files, it was right about 6 times in 10 with 3 random Blades and 9 in 10 " +
            "with 8. If you already know your group, pick it."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "Each group has three pity Blades. One of them comes after enough Core Crystals in a row without a rare Blade, " +
            "so they tend to come early."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "Each level of a Driver's Idea adds 5% to the odds of the Blades of its two elements. Only one Idea counts for a " +
            "crystal: the highest, or the one you use boosters for. It goes up to ${Idea.MAX_LEVEL}, and up to 5 boosters " +
            "add a level each for that crystal. They don't make pity come sooner."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "The order is what is likely, not what is certain. A Driver's Luck helps every Blade alike and isn't counted."
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PullOddsScreen(
    onOpenLink: (EntryLink) -> Unit,
    onOpenBlades: () -> Unit,
    modifier: Modifier = Modifier,
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: PullOddsViewModel = viewModel(factory = PullOddsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScreenHelpEffect(tips = TIPS, onHelpChange = onHelpChange)

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "group") {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = state.verdict(), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = state.basis(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onOpenBlades) { Text("Rare Blades") }
                }
                FlowRow(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.pickedGroup == null,
                        onClick = { viewModel.setGroup(null) },
                        label = { Text("Work it out") }
                    )
                    state.groupChances.forEachIndexed { index, chance ->
                        FilterChip(
                            selected = state.pickedGroup == index + 1,
                            onClick = { viewModel.setGroup(index + 1) },
                            label = { Text("Group ${index + 1}: ${chance.asChance()}") }
                        )
                    }
                }
                Text(
                    text = "Core Crystal",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoreCrystal.entries.forEach { crystal ->
                        FilterChip(
                            selected = crystal == state.crystal,
                            onClick = { viewModel.setCrystal(crystal) },
                            label = { Text(crystal.label) }
                        )
                    }
                }
            }
        }
        item(key = "idea") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Idea or booster",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.idea == null,
                        onClick = { viewModel.setIdea(null) },
                        label = { Text("Not counted") }
                    )
                    Idea.entries.forEach { idea ->
                        FilterChip(
                            selected = idea == state.idea,
                            onClick = { viewModel.setIdea(idea) },
                            label = { Text(idea.label) }
                        )
                    }
                }
                state.idea?.let { idea ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("${idea.label} level", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Helps ${idea.elements.joinToString(" and ")}. Add 1 for each booster",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        CountStepper(
                            count = state.ideaLevel,
                            target = Idea.MAX_BOOSTED,
                            onCountChange = viewModel::setIdeaLevel,
                            label = "${idea.label} level"
                        )
                    }
                }
            }
        }
        item(key = "options") {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                SwitchRow("Show the order from a new file", state.fromStart, viewModel::setFromStart)
                if (state.offersNewGamePlus) SwitchRow("I'm in New Game Plus", state.newGamePlus, viewModel::setNewGamePlus)
            }
        }
        stickyHeader(key = "order") { SectionHeader(title = "Likely order", trailing = "Chance to be next") }
        if (state.blades.isEmpty()) {
            item(key = "none") {
                Text(
                    text = "You have every Blade that random Core Crystals can give.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        itemsIndexed(state.blades, key = { _, blade -> blade.id }) { index, blade ->
            BladeRow(
                place = index + 1,
                blade = blade,
                crystal = state.crystal,
                onClick = { onOpenLink(EntryLink(blade.name, Categories.rareBlades.id, blade.id)) }
            )
            HorizontalDivider()
        }
    }
}

/** What to make of the chances, in a few words. */
private fun PullOddsUiState.verdict(): String = when {
    pickedGroup != null -> "Group $pickedGroup"
    telling == tellingTotal -> "Your Blades no longer tell"
    telling < ENOUGH_BLADES -> "Too early to tell your group"
    groupChances[likelyGroup - 1] >= SURE -> "You are probably in group $likelyGroup"
    else -> "Group $likelyGroup is the most likely"
}

private fun PullOddsUiState.basis(): String = when {
    pickedGroup != null -> "Picked here"
    telling == tellingTotal -> "You have all $tellingTotal random Blades, as every group does in the end"
    telling < ENOUGH_BLADES -> "Tick the ones you have in Rare Blades. It takes at least $ENOUGH_BLADES from random Core Crystals, and you have $telling"
    else -> "From the $telling random Blades ticked in Rare Blades"
}

private const val SURE = 0.8

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BladeRow(place: Int, blade: LikelyBlade, crystal: CoreCrystal, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$place",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 32.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(blade.name, style = MaterialTheme.typography.titleSmall)
                if (blade.isFound) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Found",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 6.dp).size(18.dp)
                    )
                }
            }
            // Wraps when the text is large, so nothing is cut off.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                blade.element?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ElementDot(it, size = 10.dp)
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
                blade.idea?.let {
                    Text(
                        text = "${it.label} Booster",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (blade.isPity) {
                    Text("Pity Blade", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                text = "About 1 in ${(1 / blade.perCrystal).roundToInt()} ${crystal.label} crystals",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(blade.next.asChance(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp))
    }
}

/** 0.914 reads "91%". Neither end is ever certain. */
private fun Double.asChance(): String = when {
    this < 0.01 -> "under 1%"
    this > 0.99 && this < 1.0 -> "over 99%"
    else -> "${(this * 100).roundToInt()}%"
}
