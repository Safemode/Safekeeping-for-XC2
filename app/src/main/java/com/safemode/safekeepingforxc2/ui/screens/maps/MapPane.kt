package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.GameMap
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.ui.components.LinkedText
import com.safemode.safekeepingforxc2.ui.components.RequirementBadges

/** One map, with its legend behind a button in the corner and a card for the point picked. */
@Composable
internal fun MapPane(
    map: GameMap,
    links: List<EntryLink>,
    hidden: Set<MapKind>,
    onToggle: (MapKind) -> Unit,
    onSetHidden: (kinds: Collection<MapKind>, hidden: Boolean) -> Unit,
    /** What is ticked off, of the points that have an entry to tick. */
    done: Set<MapPoint>,
    /** The ticked points left out while [hideDone] is on. */
    heldBack: Set<MapPoint>,
    hideDone: Boolean,
    onHideDoneChange: (Boolean) -> Unit,
    /** Ticks a point's entry. */
    onDoneChange: (MapPoint, Boolean) -> Unit,
    highlight: MapHighlight?,
    onClearHighlight: () -> Unit,
    selected: MapPoint?,
    /** The points that lie on one spot, when one of them was tapped. */
    stack: List<MapPoint>,
    /** What was tapped: one point, several on one spot, or none. */
    onTap: (List<MapPoint>) -> Unit,
    /** One of the [stack], or null to go back to it. */
    onSelect: (MapPoint?) -> Unit,
    legendOpen: Boolean,
    onLegendOpenChange: (Boolean) -> Unit,
    onShowAll: () -> Unit,
    onOpenLink: (EntryLink) -> Unit,
    modifier: Modifier = Modifier
) {
    val bounds = remember(map) { map.bounds() }
    val viewport = rememberSaveable(map.id, saver = MapViewport.saver(bounds)) { MapViewport(bounds) }
    val counts = remember(map) { map.points.groupingBy { it.kind }.eachCount().toSortedMap() }
    // A few points are in the data twice over, which would read as two things on one spot.
    // Drawn from the last kind to the first, so the landmarks you steer by stay on top of the rest.
    val shown = remember(map, hidden, heldBack) {
        map.points.filter { it.kind !in hidden && it !in heldBack }.distinct().asReversed()
    }

    // A link to a single point goes straight to it. Once only, so a rotation keeps the player's own view.
    var pointedOut by rememberSaveable(map.id, highlight?.label) { mutableStateOf(false) }
    LaunchedEffect(map.id, highlight?.label) {
        val only = highlight?.points?.singleOrNull()
        if (only != null && !pointedOut) {
            viewport.show(only)
            onTap(listOf(only))
        }
        pointedOut = true
    }

    Column(modifier = modifier.fillMaxSize()) {
        MapTitle(map, onShowAll)
        if (highlight != null) {
            InputChip(
                selected = true,
                onClick = onClearHighlight,
                label = { Text("${highlight.label} (${highlight.points.size})") },
                trailingIcon = {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Show every point again",
                        modifier = Modifier.size(InputChipDefaults.IconSize)
                    )
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        HorizontalDivider()
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            MapCanvas(
                map = map,
                viewport = viewport,
                points = shown,
                highlighted = highlight?.points,
                selected = selected?.takeIf { it in shown || highlight != null && it in highlight.points },
                onTap = onTap,
                modifier = Modifier.fillMaxSize(),
                done = done
            )
            Column(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MapButton(Icons.Filled.Add, "Zoom in") { viewport.zoomBy(ZOOM_STEP) }
                MapButton(Icons.Filled.Remove, "Zoom out") { viewport.zoomBy(1 / ZOOM_STEP) }
                MapButton(Icons.Filled.ZoomOutMap, "Show the whole map") { viewport.reset() }
            }
            Text(
                text = "Map: FrontierNav",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
            // The button keeps clear of the card, and the legend takes what height is left above the button.
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (legendOpen) {
                    MapLegend(
                        counts = counts,
                        hidden = hidden,
                        onToggle = onToggle,
                        onSetHidden = onSetHidden,
                        canHideDone = done.isNotEmpty() || hideDone,
                        hideDone = hideDone,
                        onHideDoneChange = onHideDoneChange,
                        modifier = Modifier.weight(1f, fill = false).align(Alignment.End)
                    )
                }
                FloatingActionButton(
                    onClick = { onLegendOpenChange(!legendOpen) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(
                        if (legendOpen) Icons.Filled.Close else Icons.Filled.Layers,
                        contentDescription = if (legendOpen) "Close the legend" else "Open the legend"
                    )
                }
                if (selected != null) {
                    PointCard(
                        point = selected,
                        links = links,
                        showExpansionBadge = Campaign.of(map.id).showsExpansionBadge,
                        isDone = selected in done,
                        onDoneChange = { onDoneChange(selected, it) },
                        stackSize = stack.size,
                        onShowStack = { onSelect(null) },
                        onOpenLink = onOpenLink,
                        onClose = { onTap(emptyList()) }
                    )
                } else if (stack.size > 1) {
                    StackCard(stack, done, onSelect = onSelect, onClose = { onTap(emptyList()) })
                }
            }
        }
    }
}

private const val ZOOM_STEP = 1.6f

@Composable
private fun MapTitle(map: GameMap, onShowAll: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onShowAll) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "All maps")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = map.name,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = map.region,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = { uriHandler.openUri(map.url) }) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open this map on FrontierNav")
        }
    }
}

@Composable
private fun MapButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 2.dp
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.padding(10.dp).size(24.dp))
    }
}

/** What the picked point is, gives and needs, over the foot of the map. */
@Composable
private fun PointCard(
    point: MapPoint,
    links: List<EntryLink>,
    showExpansionBadge: Boolean,
    isDone: Boolean,
    onDoneChange: (Boolean) -> Unit,
    /** How many points share its spot, itself included. */
    stackSize: Int,
    onShowStack: () -> Unit,
    onOpenLink: (EntryLink) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Only what this point names: the full list covers every map.
    val named = remember(point, links) { links.filter { link -> point.lines.any { link.name in it } } }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 4.dp,
        modifier = modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Row(modifier = Modifier.padding(start = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                PointBadge(point, Modifier.size(32.dp))
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = point.title,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        RequirementBadges(dlc = point.dlc && showExpansionBadge, ng = point.ng, sw2 = point.sw2)
                    }
                    if (point.name != null) {
                        Text(
                            text = point.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close ${point.title}")
                }
            }
            PointLines(point, named, onOpenLink)
            point.entry?.let { entry ->
                val list = Categories.byId(entry.categoryId)?.label
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onOpenLink(entry) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(if (list == null) "Details" else "See it in $list")
                    }
                    Spacer(Modifier.weight(1f))
                    if (point.canTick) {
                        Row(
                            modifier = Modifier
                                .toggleable(value = isDone, role = Role.Checkbox, onValueChange = onDoneChange)
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Done", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 8.dp))
                            Checkbox(checked = isDone, onCheckedChange = null)
                        }
                    }
                }
            }
            if (stackSize > 1) {
                TextButton(onClick = onShowStack, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("Show all $stackSize here")
                }
            }
        }
    }
}

/** Everything on one spot, to pick from. */
@Composable
private fun StackCard(
    stack: List<MapPoint>,
    done: Set<MapPoint>,
    onSelect: (MapPoint) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 4.dp,
        modifier = modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Row(modifier = Modifier.padding(start = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${stack.size} things here",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close the list") }
            }
            Column(modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                stack.forEach { point ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onSelect(point) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PointBadge(point, Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(
                                text = point.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (point in done) TextDecoration.LineThrough else null
                            )
                            // A point without a name is called by its kind already.
                            (if (point.name != null) point.label else point.lines.firstOrNull())?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PointLines(point: MapPoint, links: List<EntryLink>, onOpenLink: (EntryLink) -> Unit) {
    if (point.lines.isEmpty()) return
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .heightIn(max = 180.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        point.lines.forEach { line ->
            LinkedText(text = line, links = links, onOpenLink = onOpenLink, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
