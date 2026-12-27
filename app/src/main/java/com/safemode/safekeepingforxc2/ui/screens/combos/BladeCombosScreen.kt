package com.safemode.safekeepingforxc2.ui.screens.combos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.ComboRoute
import com.safemode.safekeepingforxc2.ui.components.ElementChips
import com.safemode.safekeepingforxc2.ui.components.ElementDot
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SectionHeader

private val TIPS = listOf(
    HelpTip(
        Icons.Outlined.TouchApp,
        "Pick the elements on your team to see only the Blade Combos it can finish."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "The first Special can be any level, the second has to be Lv. 2 or higher and the third " +
            "Lv. 3 or higher. The last element decides which enemy ability is sealed."
    )
)

@Composable
fun BladeCombosScreen(
    modifier: Modifier = Modifier,
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: BladeCombosViewModel = viewModel(factory = BladeCombosViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ScreenHelpEffect(tips = TIPS, onHelpChange = onHelpChange)

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "team") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Elements on your team",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 12.dp)
                    )
                    if (state.team.isNotEmpty()) {
                        TextButton(onClick = viewModel::clear) { Text("Clear") }
                    }
                }
                ElementChips(selected = state.team, onToggle = viewModel::toggle)
                Text(
                    text = when {
                        state.team.isEmpty() -> "All ${state.routeCount} Blade Combos"
                        state.routeCount == 0 ->
                            "These elements can't finish a Blade Combo between them. Try adding one."

                        state.routeCount == 1 -> "1 Blade Combo with these elements"
                        else -> "${state.routeCount} Blade Combos with these elements"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        state.groups.forEach { group ->
            stickyHeader(key = "group_${group.finisher}") {
                SectionHeader(
                    title = "Ends in ${group.finisher}",
                    trailing = group.seal?.let { "Seals $it" }
                )
            }
            items(group.routes, key = { it.id }) { route ->
                RouteRow(route)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun RouteRow(route: ComboRoute) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clearAndSetSemantics {
                contentDescription = "${route.name}: ${route.elements.joinToString(", then ")}"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        route.steps.forEachIndexed { index, step ->
            if (index > 0) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(14.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ElementDot(step.element, modifier = Modifier.padding(end = 6.dp))
                    Text(text = step.element, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                }
                Text(
                    text = step.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
