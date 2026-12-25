package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem

/** The panel under an expanded row: its facts, then its steps, then where else it leads. */
@Composable
fun ItemDetails(
    item: ReferenceItem,
    modifier: Modifier = Modifier,
    stepsLabel: String? = null,
    stepsOrdered: Boolean = false,
    /** Opens the entry's affinity chart. Only used for an entry that has one. */
    onOpenChart: (() -> Unit)? = null
) {
    DetailPanel(modifier) {
        item.facts.forEach { fact -> FactRow(fact.first(), fact.drop(1).joinToString(" ")) }
        if (item.steps.isNotEmpty()) {
            if (stepsLabel != null) {
                Text(
                    text = stepsLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = if (item.facts.isEmpty()) 0.dp else 6.dp)
                )
            }
            item.steps.forEachIndexed { index, step ->
                Row {
                    if (stepsOrdered) {
                        Text(
                            text = "${index + 1}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                    Text(text = step, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (item.chart && onOpenChart != null) {
            FilledTonalButton(onClick = onOpenChart, modifier = Modifier.padding(top = 4.dp)) {
                Text("Open affinity chart")
            }
        }
    }
}

/** The rounded, slightly raised box every expanded row opens into. */
@Composable
fun DetailPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) { content() }
    }
}

/** A label over its value. Stacked rather than side by side, since the values run to several lines. */
@Composable
fun FactRow(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}
