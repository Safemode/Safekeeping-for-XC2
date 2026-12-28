package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.safemode.safekeepingforxc2.data.reference.GameMap
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.data.reference.pointsAbout
import com.safemode.safekeepingforxc2.data.reference.pointsMatching
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.MIN_JUMP_SECTIONS
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SearchDismissEffect
import com.safemode.safekeepingforxc2.ui.components.SearchField
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import com.safemode.safekeepingforxc2.ui.components.SectionJump
import com.safemode.safekeepingforxc2.ui.screens.entry.SpotNote
import com.safemode.safekeepingforxc2.ui.util.returnToPinnedHeader
import kotlinx.coroutines.launch

private fun listTips(campaign: Campaign) = listOf(
    HelpTip(Icons.Outlined.TouchApp, "Pick a map to open it."),
    HelpTip(
        Icons.Outlined.Info,
        "Search for a map, a location, a shop or an item. A map opened from a search picks out what was found: " +
            "\"${if (campaign == Campaign.TORNA) "deviled onion" else "meaty carrot"}\" shows every " +
            "collection point that can give one."
    )
)

private fun mapTips(campaign: Campaign) = listOf(
    HelpTip(
        Icons.Outlined.TouchApp,
        "Drag to move and pinch to zoom. Tap a point to open its entry. A number on a marker is how many " +
            "points share its spot, and tapping it lists them."
    ),
    HelpTip(
        Icons.Outlined.TouchApp,
        "Quests, unique monsters, places and salvage points can be ticked off once tapped. Those drawn " +
            "faintly are done, and the legend can hide them."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "The button at the bottom right opens the legend, where you can show and hide each kind of point. " +
            "Collection points show what they give, from vegetables to ore. More names appear as you zoom in." +
            if (campaign == Campaign.TORNA) "" else " Enemies start hidden, as there are so many."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "The button at the top right opens the same map on FrontierNav, where the positions come " +
            "from."
    )
)

/** What is picked out on a map: the points, and what to call them. */
internal data class MapHighlight(val label: String, val points: Set<MapPoint>)

@Composable
fun MapsScreen(
    modifier: Modifier = Modifier,
    campaign: Campaign = Campaign.MAIN,
    /** A [MapFocus], when a link asked for an entry's place on a map, or a map's id alone to pick up where it was left. */
    focusId: String? = null,
    onBackHandlerChange: ((() -> Unit)?) -> Unit = {},
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    /** Whether a map is open, which is moved by dragging. */
    onDragsChange: (Boolean) -> Unit = {},
    /** Shows the entry about a point, or something it gives, with what holds for the spot. */
    onOpenEntry: (EntryLink, SpotNote?) -> Unit = { _, _ -> },
    viewModel: MapsViewModel = viewModel(factory = MapsViewModel.factory(campaign))
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val hidden by viewModel.hidden.collectAsStateWithLifecycle()
    val focus = remember(focusId) { MapFocus.parse(focusId) }

    // The map this screen was opened on, if any.
    val firstMapId = focus?.mapId ?: focusId
    var openMapId by rememberSaveable(focusId) { mutableStateOf(firstMapId) }
    val map = openMapId?.let { id -> state.data.maps.firstOrNull { it.id == id } }
    LaunchedEffect(state.isLoading, openMapId) {
        if (state.isLoading) return@LaunchedEffect
        // One that Settings has since taken out, such as a later chapter's, leaves the list of maps.
        if (map == null) openMapId = null else viewModel.setLastMap(map.id)
    }
    // A search or a link picks its points out until the player clears it.
    var searched by rememberSaveable(focusId) { mutableStateOf<String?>(null) }
    var focusCleared by rememberSaveable(focusId) { mutableStateOf(false) }
    // The place in the map's list, as points have no id of their own.
    var selectedIndex by rememberSaveable(openMapId) { mutableStateOf<Int?>(null) }
    // Every point on the spot that was tapped, when there is more than one.
    var stackIndexes by rememberSaveable(openMapId) { mutableStateOf(listOf<Int>()) }
    var legendOpen by rememberSaveable(openMapId) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Many points go without a name of their own, such as chests, but the entry that led here has one.
    var focusName by rememberSaveable(focusId) { mutableStateOf<String?>(null) }
    LaunchedEffect(focus) {
        if (focus != null) focusName = viewModel.nameOf(focus)
    }

    val highlight = remember(map, focus, focusCleared, searched, focusName) {
        when {
            map == null -> null
            focus != null && !focusCleared && map.id == focus.mapId ->
                highlight(state.data.pointsAbout(map, focus.categoryId, focus.itemId)) { points ->
                    focusName
                        ?: points.firstOrNull { it.itemId == focus.itemId }?.title
                        ?: state.data.links.firstOrNull { it.categoryId == focus.categoryId && it.itemId == focus.itemId }?.name
                        ?: "Selected"
                }

            else -> searched?.let { text -> highlight(map.pointsMatching(text.foldForSearch())) { text.trim() } }
        }
    }

    val tips = remember(campaign, map == null) { if (map != null) mapTips(campaign) else listTips(campaign) }
    ScreenHelpEffect(tips = tips, onHelpChange = onHelpChange)

    val mapOpen = map != null
    DisposableEffect(mapOpen) {
        onDragsChange(mapOpen)
        onDispose { onDragsChange(false) }
    }

    // A point with an entry shows that instead of a card, and leaves back nothing to close.
    val cardOpen = selectedIndex?.let { map?.points?.getOrNull(it) }?.let { it.entry == null } == true

    // Back closes the legend or the card, then a map opened from this list, then clears the search. A map opened by a
    // link is left to the normal back, which returns to wherever the link was.
    val closesMap = openMapId != null && openMapId != firstMapId
    SearchDismissEffect(
        active = (map != null && (legendOpen || cardOpen || stackIndexes.isNotEmpty())) || closesMap || (openMapId == null && query.isNotBlank()),
        onDismiss = {
            when {
                legendOpen -> legendOpen = false
                // From one of several back to the list of them, then to the map.
                cardOpen -> selectedIndex = null
                stackIndexes.isNotEmpty() -> {
                    stackIndexes = emptyList()
                    selectedIndex = null
                }
                openMapId != null -> openMapId = null
                else -> viewModel.setQuery("")
            }
        },
        onDismissChange = onBackHandlerChange
    )

    when {
        state.isLoading -> Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        map != null -> MapPane(
            map = map,
            // A link has a place of its own to show.
            firstView = if (focus == null && map.id == firstMapId) viewModel.lastView(map.id) else null,
            onViewChange = { viewModel.setLastView(map.id, it) },
            links = state.data.links,
            hidden = hidden,
            onToggle = viewModel::toggle,
            onSetHidden = viewModel::setHidden,
            done = state.done,
            heldBack = state.heldBack,
            hideDone = state.hideDone,
            onHideDoneChange = viewModel::setHideDone,
            highlight = highlight,
            onClearHighlight = {
                focusCleared = true
                searched = null
            },
            selected = selectedIndex?.let(map.points::getOrNull),
            stack = stackIndexes.mapNotNull(map.points::getOrNull),
            onTap = { tapped ->
                val indexes = tapped.map(map.points::indexOf).filter { it >= 0 }
                stackIndexes = if (indexes.size > 1) indexes else emptyList()
                selectedIndex = indexes.singleOrNull()
                legendOpen = false
            },
            onSelect = { point -> selectedIndex = point?.let(map.points::indexOf)?.takeIf { it >= 0 } },
            legendOpen = legendOpen,
            onLegendOpenChange = { open ->
                legendOpen = open
                // The two would not fit over a small map together.
                if (open) {
                    selectedIndex = null
                    stackIndexes = emptyList()
                }
            },
            onShowAll = { openMapId = null },
            onOpenEntry = onOpenEntry,
            modifier = modifier
        )

        else -> Column(modifier = modifier.fillMaxSize()) {
            val byRegion = remember(state.rows) { state.rows.groupBy { it.map.region } }
            val regions = byRegion.keys.toList()
            val closed = if (state.isSearching) emptySet() else state.closedRegions
            Row(verticalAlignment = Alignment.CenterVertically) {
                SearchField(
                    query = query,
                    onQueryChange = viewModel::setQuery,
                    placeholder = "Search maps or items",
                    modifier = Modifier.weight(1f).padding(top = 12.dp)
                )
                if (regions.size >= MIN_JUMP_SECTIONS) {
                    SectionJump(
                        sections = regions,
                        closed = closed,
                        onSetAllOpen = { open: Boolean ->
                            if (!open) listState.returnToPinnedHeader()
                            viewModel.setRegionsOpen(regions, open)
                        }.takeUnless { state.isSearching },
                        onJump = { region ->
                            if (region in closed) viewModel.setRegionsOpen(listOf(region), true)
                            // One row for each region before it, and its maps where it is open.
                            val index = regions.takeWhile { it != region }
                                .sumOf { 1 + if (it in closed) 0 else byRegion.getValue(it).size }
                            scope.launch { listState.scrollToItem(index) }
                        },
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }
            HorizontalDivider()
            if (state.rows.isEmpty()) {
                Text(
                    text = if (state.data.maps.isEmpty()) {
                        Campaign.SWITCHED_OFF
                    } else {
                        "Nothing on any map matches \"${query.trim()}\"."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                byRegion.forEach { (region, rows) ->
                    val open = region !in closed
                    stickyHeader(key = "region_$region") {
                        SectionHeader(
                            title = region,
                            trailing = "${rows.size}",
                            open = open,
                            onOpenChange = { it: Boolean ->
                                if (!it) listState.returnToPinnedHeader("region_$region")
                                viewModel.setRegionsOpen(listOf(region), it)
                            }.takeUnless { state.isSearching }
                        )
                    }
                    if (open) items(rows, key = { it.map.id }) { row ->
                        MapListRow(
                            row = row,
                            onClick = {
                                searched = query.takeIf { row.matches > 0 }
                                openMapId = row.map.id
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

private fun highlight(points: Set<MapPoint>, label: (Set<MapPoint>) -> String): MapHighlight? =
    if (points.isEmpty()) null else MapHighlight(label(points), points)

@Composable
private fun MapListRow(row: MapRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open the map of ${row.map.name}", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = row.map.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = if (row.matches > 0) "${row.matches} found" else row.map.pointCount,
            style = MaterialTheme.typography.bodyMedium,
            color = if (row.matches > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Counts what a map opens with, which leaves out enemies. */
private val GameMap.pointCount: String
    get() = points.count { !it.kind.startsHidden }.let { if (it == 1) "1 point" else "$it points" }
