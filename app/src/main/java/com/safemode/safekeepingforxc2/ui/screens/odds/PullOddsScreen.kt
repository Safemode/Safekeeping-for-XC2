package com.safemode.safekeepingforxc2.ui.screens.odds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.safemode.safekeepingforxc2.ui.components.COMPACT_PILL_HEIGHT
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
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)) {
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
                // One wrapping row for every choice, so the list starts as high up as it can.
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    ChoicePill(
                        label = state.pickedGroup?.let { "Group $it" } ?: "Group: auto",
                        description = "Change the save group",
                        choices = listOf(Choice("Work it out", "From the Blades you have") { viewModel.setGroup(null) }) +
                            state.groupChances.mapIndexed { index, chance ->
                                Choice("Group ${index + 1}", "${chance.asChance()} likely") { viewModel.setGroup(index + 1) }
                            }
                    )
                    ChoicePill(
                        label = state.crystal.label,
                        description = "Change the Core Crystal",
                        choices = CoreCrystal.entries.map { crystal ->
                            Choice("${crystal.label} Core Crystal") { viewModel.setCrystal(crystal) }
                        }
                    )
                    ChoicePill(
                        label = state.idea?.label ?: "Boosters",
                        description = "Change the Idea or booster",
                        choices = listOf(Choice("Not counted") { viewModel.setIdea(null) }) + Idea.entries.map { idea ->
                            Choice(idea.label, "Helps ${idea.elements.joinToString(" and ")}") { viewModel.setIdea(idea) }
                        }
                    )
                    FilterChip(
                        selected = state.fromStart,
                        onClick = { viewModel.setFromStart(!state.fromStart) },
                        label = { Text("From a new file") }
                    )
                    if (state.offersNewGamePlus) {
                        FilterChip(
                            selected = state.newGamePlus,
                            onClick = { viewModel.setNewGamePlus(!state.newGamePlus) },
                            label = { Text("New Game Plus") }
                        )
                    }
                }
                state.idea?.let { idea ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${idea.label} level, with boosters",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        )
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
    telling < ENOUGH_BLADES -> "Needs $ENOUGH_BLADES random Blades ticked. You have $telling"
    else -> "From the $telling random Blades ticked in Rare Blades"
}

private const val SURE = 0.8

private class Choice(val label: String, val description: String? = null, val onPick: () -> Unit)

/** What is chosen, as a pill that opens the other choices. It takes the room of one, however many there are. */
@Composable
private fun ChoicePill(label: String, description: String, choices: List<Choice>) {
    var menu by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { menu = true },
            contentPadding = PaddingValues(start = 12.dp, end = 4.dp),
            modifier = Modifier.heightIn(max = COMPACT_PILL_HEIGHT)
        ) {
            Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = description)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(choice.label)
                            choice.description?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    onClick = {
                        choice.onPick()
                        menu = false
                    }
                )
            }
        }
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
