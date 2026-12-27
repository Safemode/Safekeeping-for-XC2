package com.safemode.safekeepingforxc2.ui.screens.entry

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.ui.components.GameIconImage
import com.safemode.safekeepingforxc2.ui.components.ItemDetails
import com.safemode.safekeepingforxc2.ui.components.NEW_GAME_PLUS_BADGE
import com.safemode.safekeepingforxc2.ui.components.RequirementBadges
import com.safemode.safekeepingforxc2.ui.components.TagBadge
import com.safemode.safekeepingforxc2.ui.theme.GameIcon

/**
 * One entry of another list, opened over the screen that needs it so the player keeps their place.
 * What that entry needs opens in the same sheet, with a way back.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntrySheet(
    trail: List<SheetEntry>,
    onOpenLink: (EntryLink) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onOpenInList: (SheetEntry) -> Unit,
    onOpenChart: (bladeId: String) -> Unit,
    onOpenMap: (MapFocus) -> Unit
) {
    val entry = trail.lastOrNull() ?: return
    val item = entry.item
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        // Back retraces the entries before it closes the sheet.
        BackHandler(enabled = trail.size > 1, onBack = onBack)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trail.size > 1) {
                IconButton(onClick = onBack, modifier = Modifier.padding(start = 4.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to ${trail[trail.size - 2].item.title}"
                    )
                }
            }
            val inset = if (trail.size > 1) 4.dp else 16.dp
            val icon = GameIcon.of(item.icon)
            icon?.let { GameIconImage(it, Modifier.padding(start = inset), size = 36.dp) }
            Column(modifier = Modifier.weight(1f).padding(start = if (icon != null) 12.dp else inset)) {
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                    item.tag?.let {
                        TagBadge(
                            text = it,
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            content = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    RequirementBadges(dlc = item.dlc, ng = item.ng && item.tag != NEW_GAME_PLUS_BADGE, sw2 = item.sw2)
                }
                Text(
                    text = listOfNotNull(entry.category.label, item.section).joinToString(" - "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.padding(end = 4.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Close ${item.title}")
            }
        }
        // Keyed, so the next entry starts at its top rather than where this one was scrolled to.
        key(entry.category.id, item.id) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 16.dp)
            ) {
                val lines = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                if (item.location.isNotBlank()) {
                    Text(text = item.location, style = MaterialTheme.typography.bodyLarge, modifier = lines)
                }
                if (item.detail.isNotBlank()) {
                    Text(
                        text = item.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = lines
                    )
                }
                if (item.hasDetails) {
                    ItemDetails(
                        item = item,
                        stepsLabel = entry.category.stepsLabel,
                        stepsOrdered = entry.category.stepsOrdered,
                        onOpenChart = { onOpenChart(item.id) },
                        onOpenLink = onOpenLink,
                        onOpenMap = { onOpenMap(MapFocus(it.mapId, entry.category.id, item.id)) }
                    )
                }
                if (entry.isInList) {
                    OutlinedButton(
                        onClick = { onOpenInList(entry) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) { Text("Open in ${entry.category.label}") }
                }
            }
        }
    }
}
