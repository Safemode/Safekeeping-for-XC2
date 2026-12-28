package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomOutMap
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.GameMap
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.domain.MapView
import com.safemode.safekeepingforxc2.ui.components.LinkedText
import com.safemode.safekeepingforxc2.ui.components.RequirementBadges
import com.safemode.safekeepingforxc2.ui.screens.entry.SpotNote
import com.safemode.safekeepingforxc2.ui.util.openLink

/** One map, with its legend behind a button in the corner. A point picked opens its entry, or a card when it has none. */
@Composable
internal fun MapPane(
    map: GameMap,
    /** What to start out showing, or null for the whole map. */
    firstView: MapView?,
    onViewChange: (MapView) -> Unit,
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
    onOpenEntry: (EntryLink, SpotNote?) -> Unit,
    modifier: Modifier = Modifier
) {
    val open: (MapPoint) -> Unit = { point ->
        point.entry?.let { entry -> onOpenEntry(entry, point.spotLines.ifEmpty { null }?.let { SpotNote(it, point.named(links)) }) }
    }
    val bounds = remember(map) { map.bounds() }
    val viewport = rememberSaveable(map.id, saver = MapViewport.saver(bounds)) {
        firstView?.let { MapViewport(bounds, Offset(it.x, it.y), it.zoom) } ?: MapViewport(bounds)
    }
    val currentOnViewChange by rememberUpdatedState(onViewChange)
    LaunchedEffect(viewport) {
        snapshotFlow { MapView(viewport.center.x, viewport.center.y, viewport.zoom) }.collect { currentOnViewChange(it) }
    }
    val counts = remember(map) { map.points.groupingBy { it.kind }.eachCount().toSortedMap() }
    // Drawn from the last kind to the first, so the landmarks you steer by stay on top of the rest.
    val shown = remember(map, hidden, heldBack) {
        map.points.filter { it.kind !in hidden && it !in heldBack }.asReversed()
    }

    // A link to a single point goes straight to it. Its entry stays shut, as that is where most links are.
    // Once only, so a rotation keeps the player's own view.
    var pointedOut by rememberSaveable(map.id, highlight?.points) { mutableStateOf(false) }
    LaunchedEffect(map.id, highlight?.points) {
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
        }
        HorizontalDivider()
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            MapCanvas(
                map = map,
                viewport = viewport,
                points = shown,
                highlighted = highlight?.points,
                selected = selected?.takeIf { it in shown || highlight != null && it in highlight.points },
                onTap = { tapped ->
                    onTap(tapped)
                    tapped.singleOrNull()?.let(open)
                },
                modifier = Modifier.fillMaxSize(),
                done = done
            )
            Text(
                text = "Map: FrontierNav",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
            val zoomButtons: @Composable () -> Unit = {
                MapButton(Icons.Filled.Add, "Zoom in") { viewport.zoomBy(ZOOM_STEP) }
                MapButton(Icons.Filled.Remove, "Zoom out") { viewport.zoomBy(1 / ZOOM_STEP) }
                MapButton(Icons.Filled.ZoomOutMap, "Show the whole map") { viewport.reset() }
            }
            val legendIcon = if (legendOpen) Icons.Filled.Close else Icons.Filled.Layers
            val legendLabel = if (legendOpen) "Close the legend" else "Open the legend"
            val legend: @Composable (Modifier) -> Unit = { place ->
                MapLegend(
                    counts = counts,
                    hidden = hidden,
                    onToggle = onToggle,
                    onSetHidden = onSetHidden,
                    canHideDone = done.isNotEmpty() || hideDone,
                    hideDone = hideDone,
                    onHideDoneChange = onHideDoneChange,
                    modifier = place
                )
            }
            val card: @Composable (Modifier) -> Unit = { place ->
                if (selected != null && selected.entry == null) {
                    PointCard(
                        point = selected,
                        links = links,
                        showExpansionBadge = Campaign.of(map.id).showsExpansionBadge,
                        stackSize = stack.size,
                        onShowStack = { onSelect(null) },
                        onOpenLink = { onOpenEntry(it, null) },
                        onClose = { onTap(emptyList()) },
                        modifier = place
                    )
                } else if (stack.size > 1) {
                    StackCard(
                        stack = stack,
                        done = done,
                        onSelect = { point ->
                            onSelect(point)
                            open(point)
                        },
                        onClose = { onTap(emptyList()) },
                        modifier = place
                    )
                }
            }

            if (maxHeight < SHORT_MAP) {
                // A phone held sideways: every button goes in one row, and what opens has the space beside or below it.
                val buttons: @Composable () -> Unit = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        zoomButtons()
                        MapButton(legendIcon, legendLabel) { onLegendOpenChange(!legendOpen) }
                    }
                }
                val opened: @Composable (Modifier) -> Unit = { place ->
                    Box(modifier = place) {
                        if (legendOpen) legend(Modifier.align(Alignment.TopEnd))
                        card(Modifier.align(Alignment.BottomCenter))
                    }
                }
                if (maxWidth >= WIDE_MAP) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        opened(Modifier.weight(1f).fillMaxHeight())
                        buttons()
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        buttons()
                        opened(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            } else {
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) { zoomButtons() }
                // The button keeps clear of the card. The legend takes what height is left above it, beside the zoom buttons.
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (legendOpen) legend(Modifier.weight(1f, fill = false).align(Alignment.End).padding(end = 56.dp))
                    FloatingActionButton(
                        onClick = { onLegendOpenChange(!legendOpen) },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(legendIcon, contentDescription = legendLabel)
                    }
                    // Low enough that the button above it stays below the zoom buttons.
                    card(Modifier.heightIn(max = this@BoxWithConstraints.maxHeight - BUTTONS_HEIGHT))
                }
            }
        }
    }
}

/** Below this, the zoom buttons, the legend button and a card don't fit under each other. */
private val SHORT_MAP = 400.dp

/** Wide enough for a card beside the row of buttons. */
private val WIDE_MAP = 600.dp

/** The zoom buttons, the legend button and the gaps around them. */
private val BUTTONS_HEIGHT = 252.dp

private const val ZOOM_STEP = 1.6f

@Composable
private fun MapTitle(map: GameMap, onShowAll: () -> Unit) {
    val context = LocalContext.current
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
        IconButton(onClick = { openLink(context, map.url) }) {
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

/** The entries its lines name, out of [links], which covers every map. */
private fun MapPoint.named(links: List<EntryLink>) = links.filter { link -> lines.any { link.name in it } }

/** What a point without an entry is, gives and needs, over the foot of the map. */
@Composable
private fun PointCard(
    point: MapPoint,
    links: List<EntryLink>,
    showExpansionBadge: Boolean,
    /** How many points share its spot, itself included. */
    stackSize: Int,
    onShowStack: () -> Unit,
    onOpenLink: (EntryLink) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val named = remember(point, links) { point.named(links) }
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
