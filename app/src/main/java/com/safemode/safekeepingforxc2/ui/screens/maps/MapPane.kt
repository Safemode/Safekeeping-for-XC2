package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.GameMap
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.ui.components.LinkedText
import com.safemode.safekeepingforxc2.ui.components.RequirementBadges
import com.safemode.safekeepingforxc2.ui.theme.color
import com.safemode.safekeepingforxc2.ui.theme.contentColorOn

/** One map, with a button for each kind of point on it and a card for the point picked. */
@Composable
internal fun MapPane(
    map: GameMap,
    links: List<EntryLink>,
    hidden: Set<MapKind>,
    onToggle: (MapKind) -> Unit,
    onSetHidden: (kinds: Collection<MapKind>, hidden: Boolean) -> Unit,
    highlight: MapHighlight?,
    onClearHighlight: () -> Unit,
    selected: MapPoint?,
    onSelect: (MapPoint?) -> Unit,
    onShowAll: () -> Unit,
    onOpenLink: (EntryLink) -> Unit,
    modifier: Modifier = Modifier
) {
    val bounds = remember(map) { map.bounds() }
    val viewport = rememberSaveable(map.id, saver = MapViewport.saver(bounds)) { MapViewport(bounds) }
    val counts = remember(map) { map.points.groupingBy { it.kind }.eachCount().toSortedMap() }
    // Drawn from the last kind to the first, so the landmarks you steer by stay on top of the rest.
    val shown = remember(map, hidden) { map.points.filter { it.kind !in hidden }.asReversed() }

    // A link to a single point goes straight to it. Once only, so a rotation keeps the player's own view.
    var pointedOut by rememberSaveable(map.id, highlight?.label) { mutableStateOf(false) }
    LaunchedEffect(map.id, highlight?.label) {
        val only = highlight?.points?.singleOrNull()
        if (only != null && !pointedOut) {
            viewport.show(only)
            onSelect(only)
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
        } else {
            KindChips(counts, hidden, onToggle, onSetHidden)
        }
        HorizontalDivider()
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            MapCanvas(
                map = map,
                viewport = viewport,
                points = shown,
                highlighted = highlight?.points,
                selected = selected?.takeIf { it in shown || highlight != null && it in highlight.points },
                onTap = onSelect,
                modifier = Modifier.fillMaxSize()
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
            if (selected != null) {
                PointCard(
                    point = selected,
                    links = links,
                    showExpansionBadge = Campaign.of(map.id).showsExpansionBadge,
                    onOpenLink = onOpenLink,
                    onClose = { onSelect(null) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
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

/** What each marker means, and the switch for it. */
@Composable
private fun KindChips(
    counts: Map<MapKind, Int>,
    hidden: Set<MapKind>,
    onToggle: (MapKind) -> Unit,
    onSetHidden: (Collection<MapKind>, Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val anyShown = counts.keys.any { it !in hidden }
        AssistChip(
            onClick = { onSetHidden(MapKind.entries, anyShown) },
            label = { Text(if (anyShown) "Hide all" else "Show all") }
        )
        counts.forEach { (kind, count) ->
            FilterChip(
                selected = kind !in hidden,
                onClick = { onToggle(kind) },
                label = { Text("${kind.label} ($count)") },
                leadingIcon = { KindBadge(kind, Modifier.size(FilterChipDefaults.IconSize + 4.dp)) }
            )
        }
    }
}

/** A marker the way the map draws it. */
@Composable
private fun KindBadge(kind: MapKind, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = kind.color, contentColor = contentColorOn(kind.color), modifier = modifier) {
        Icon(kind.icon, contentDescription = null, modifier = Modifier.padding(3.dp))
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
            .padding(12.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Row(modifier = Modifier.padding(start = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                KindBadge(point.kind, Modifier.size(28.dp))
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
                            text = point.kind.single,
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
                TextButton(onClick = { onOpenLink(entry) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(if (list == null) "Details" else "See it in $list")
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
