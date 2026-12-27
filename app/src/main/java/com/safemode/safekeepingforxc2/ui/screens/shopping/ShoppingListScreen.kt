package com.safemode.safekeepingforxc2.ui.screens.shopping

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.AFFINITY_CHARTS_ID
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.domain.ItemNeed
import com.safemode.safekeepingforxc2.domain.ShoppingEntry
import com.safemode.safekeepingforxc2.ui.components.DetailPanel
import com.safemode.safekeepingforxc2.ui.components.ExpandButton
import com.safemode.safekeepingforxc2.ui.components.FactRow
import com.safemode.safekeepingforxc2.ui.components.GameIconImage
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.theme.GameIcon

private val TIPS = listOf(
    HelpTip(
        Icons.Outlined.Info,
        "Adds up the items your unfinished quests ask for. Star a quest that isn't open yet, or a Torna recipe, to add " +
            "what it needs. Affinity Charts adds the locked nodes of the Blades ticked in Rare Blades."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "Tick an item once you have enough. It comes back if something new asks for it. Steps that take any one of " +
            "several items are left out."
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShoppingListScreen(
    onOpenLink: (EntryLink) -> Unit,
    onOpenChart: (bladeId: String) -> Unit,
    modifier: Modifier = Modifier,
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: ShoppingListViewModel = viewModel(factory = ShoppingListViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    ScreenHelpEffect(tips = TIPS, onHelpChange = onHelpChange)

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "setup") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = if (state.leftCount == 1) "1 item to get" else "${state.leftCount} items to get",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Campaign.entries.forEach { campaign ->
                        FilterChip(
                            selected = campaign == state.campaign,
                            onClick = { viewModel.setCampaign(campaign) },
                            label = { Text(if (campaign == Campaign.TORNA) "Torna" else "Main game") }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShoppingSource.entries.forEach { source ->
                        FilterChip(
                            selected = source in state.sources,
                            onClick = { viewModel.toggle(source) },
                            label = {
                                val isQuests = source == ShoppingSource.QUESTS
                                Text(
                                    when {
                                        isQuests && state.campaign == Campaign.TORNA -> "All quests"
                                        isQuests -> "Quests by ${state.chapter.label}"
                                        else -> source.label
                                    }
                                )
                            }
                        )
                    }
                }
            }
            HorizontalDivider()
        }
        if (state.entries.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = if (state.isSwitchedOff) {
                        Campaign.SWITCHED_OFF
                    } else {
                        "Nothing here asks for an item. Star a quest or recipe, or turn on another source."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        items(state.entries, key = { it.key }, contentType = { "item" }) { entry ->
            ShoppingRow(
                entry = entry,
                expanded = openKey == entry.key,
                onExpandedChange = { openKey = if (it) entry.key else null },
                onGotChange = { viewModel.setGot(entry, it) },
                onOpenLink = onOpenLink,
                onOpenNeed = { need ->
                    if (need.sourceCategoryId.endsWith(AFFINITY_CHARTS_ID)) {
                        onOpenChart(need.sourceId)
                    } else {
                        onOpenLink(EntryLink(need.source, need.sourceCategoryId, need.sourceId))
                    }
                }
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun ShoppingRow(
    entry: ShoppingEntry,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onGotChange: (Boolean) -> Unit,
    onOpenLink: (EntryLink) -> Unit,
    onOpenNeed: (ItemNeed) -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = "Open ${entry.link.name}") { onOpenLink(entry.link) }
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = entry.isGot,
                onCheckedChange = onGotChange,
                modifier = Modifier.semantics { contentDescription = "Have ${entry.link.name}" }
            )
            GameIcon.of(entry.icon)?.let { GameIconImage(it, Modifier.padding(start = 4.dp)) }
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    text = entry.link.name,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (entry.isGot) TextDecoration.LineThrough else null
                )
                entry.from.firstOrNull()?.let { (label, value) ->
                    Text(
                        text = "$label: $value",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = "x${entry.total}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp)
            )
            ExpandButton(expanded = expanded, onExpandedChange = onExpandedChange, itemName = entry.link.name)
        }
        if (expanded) {
            DetailPanel {
                entry.from.forEach { (label, value) -> FactRow(label, value) }
                Text("For", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                entry.needs.forEach { need ->
                    Text(
                        text = "${need.source}: ${need.count}",
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = TextDecoration.Underline,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onOpenNeed(need) }
                            .heightIn(min = 40.dp)
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}
