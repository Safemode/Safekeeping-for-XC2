package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.domain.SectionState

/** The banner over a section. With [onOpenChange] a tap closes and opens the section, and the banner is tall enough for it. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    open: Boolean = true,
    onOpenChange: ((Boolean) -> Unit)? = null,
    /** Shows a box for the whole section. */
    checks: SectionState? = null,
    onCheckAll: (SectionState) -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth()
    ) {
        // Closed banners sit right under each other, so each needs an edge of its own.
        if (!open) HorizontalDivider()
        val interaction = if (onOpenChange == null) {
            Modifier
        } else {
            Modifier
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (open) "Close this section" else "Open this section",
                    onClick = { onOpenChange(!open) }
                )
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                .heightIn(min = 52.dp)
        }
        Row(
            // The box brings its own padding, so the row gives back its inset to line it up with the rows below.
            modifier = interaction.padding(start = if (checks != null) 4.dp else 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (checks != null) {
                TriStateCheckbox(
                    state = when {
                        checks.uncheckedIds.isEmpty() -> ToggleableState.On
                        checks.checkedIds.isEmpty() -> ToggleableState.Off
                        else -> ToggleableState.Indeterminate
                    },
                    onClick = { onCheckAll(checks) },
                    modifier = Modifier.semantics { contentDescription = "All of $title" }
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (checks != null) 4.dp else 0.dp, top = 8.dp, bottom = 8.dp)
            )
            trailing?.let {
                Text(text = it, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp))
            }
            if (onOpenChange != null) {
                val rotation by animateFloatAsState(if (open) 180f else 0f, label = "sectionChevron")
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 8.dp).rotate(rotation)
                )
            }
        }
    }
}
