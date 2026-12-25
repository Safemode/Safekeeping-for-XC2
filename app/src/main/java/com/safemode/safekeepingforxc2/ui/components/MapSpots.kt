package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.MapSpot

/** The maps an entry is on. Each opens with the entry's points picked out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapSpots(spots: List<MapSpot>, onOpen: (MapSpot) -> Unit) {
    if (spots.isEmpty()) return
    Column {
        Text(
            text = "On the map",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            spots.forEach { spot ->
                AssistChip(
                    onClick = { onOpen(spot) },
                    label = { Text(if (spot.points > 1) "${spot.name} (${spot.points})" else spot.name) },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Map,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize)
                        )
                    }
                )
            }
        }
    }
}
