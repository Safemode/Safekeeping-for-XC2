package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.MapKind

/** What each marker on the map means, with a switch for every kind and one for each group of them. */
@Composable
internal fun MapLegend(
    /** The kinds on this map and how many points each has. */
    counts: Map<MapKind, Int>,
    hidden: Set<MapKind>,
    onToggle: (MapKind) -> Unit,
    onSetHidden: (kinds: Collection<MapKind>, hidden: Boolean) -> Unit,
    /** Whether anything on the map is ticked off, which is when hiding it means something. */
    canHideDone: Boolean,
    hideDone: Boolean,
    onHideDoneChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 6.dp,
        modifier = modifier.testTag(LEGEND_TAG).width(268.dp)
    ) {
        Column {
            val anyShown = counts.keys.any { it !in hidden }
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Legend",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                TextButton(onClick = { onSetHidden(MapKind.entries, anyShown) }) {
                    Text(if (anyShown) "Hide all" else "Show all")
                }
            }
            HorizontalDivider()
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp)
            ) {
                if (canHideDone) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = hideDone, role = Role.Switch, onValueChange = onHideDoneChange)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hide what's done",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        )
                        Switch(checked = hideDone, onCheckedChange = null)
                    }
                }
                counts.entries.groupBy { it.key.group }.forEach { (group, kinds) ->
                    val shown = kinds.count { it.key !in hidden }
                    GroupRow(
                        label = group.label,
                        state = when (shown) {
                            0 -> ToggleableState.Off
                            kinds.size -> ToggleableState.On
                            else -> ToggleableState.Indeterminate
                        },
                        onClick = { onSetHidden(kinds.map { it.key }, shown == kinds.size) }
                    )
                    kinds.forEach { (kind, count) ->
                        KindRow(kind, count, shown = kind !in hidden, onToggle = { onToggle(kind) })
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupRow(label: String, state: ToggleableState, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .triStateToggleable(state = state, role = Role.Checkbox, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        TriStateCheckbox(state = state, onClick = null)
    }
}

@Composable
private fun KindRow(kind: MapKind, count: Int, shown: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = shown, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        KindBadge(kind, Modifier.size(28.dp))
        Text(
            text = kind.label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Checkbox(checked = shown, onCheckedChange = null)
    }
}

/** For tests, which have to know how far it reaches. */
internal const val LEGEND_TAG = "map_legend"
