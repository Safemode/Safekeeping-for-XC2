package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.Element
import com.safemode.safekeepingforxc2.ui.theme.elementColor

/** The eight elements as toggles, each with its color, wrapping to as many rows as it takes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElementChips(
    selected: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Chips shown before the elements, for a filter that belongs in the same row. */
    leading: (@Composable () -> Unit)? = null
) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        leading?.invoke()
        Element.entries.forEach { element ->
            FilterChip(
                selected = element.label in selected,
                onClick = { onToggle(element.label) },
                label = { Text(element.label) },
                leadingIcon = { ElementDot(element.label) }
            )
        }
    }
}

/** A plain circle in an element's color. Always beside the element's name, never instead of it. */
@Composable
fun ElementDot(element: String, modifier: Modifier = Modifier, size: Dp = 12.dp) {
    Box(modifier = modifier.size(size).background(elementColor(element), CircleShape))
}
