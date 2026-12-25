package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Counts towards a requirement that has to be met several times. */
@Composable
fun CountStepper(
    count: Int,
    target: Int,
    onCountChange: (Int) -> Unit,
    /** What is being counted, for a screen reader. */
    label: String,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onCountChange(count - 1) },
            enabled = count > 0,
            modifier = Modifier.size(width = 40.dp, height = 48.dp)
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "One less: $label", modifier = Modifier.size(18.dp))
        }
        Text(
            text = "$count / $target",
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 44.dp)
        )
        IconButton(
            onClick = { onCountChange(count + 1) },
            enabled = count < target,
            modifier = Modifier.size(width = 40.dp, height = 48.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "One more: $label", modifier = Modifier.size(18.dp))
        }
    }
}
