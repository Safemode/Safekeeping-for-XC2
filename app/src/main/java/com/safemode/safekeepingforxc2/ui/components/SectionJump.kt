package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Toc
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** Fewer sections than this are quicker to scroll through than to pick from a menu. */
const val MIN_JUMP_SECTIONS = 4

/** Shared by every list with sections. */
fun sectionTip(canTick: Boolean) = HelpTip(
    Icons.Outlined.TouchApp,
    "Tap a section's banner to close or open it. On longer lists, the list button at the top does it for all of them." +
        if (canTick) " The box on a banner ticks everything in the section, and a finished section starts closed." else ""
)

/** Scrolls a long list straight to one of its sections, and closes or opens all of them. */
@Composable
fun SectionJump(
    sections: List<String>,
    onJump: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** The sections that are closed now. */
    closed: Set<String> = emptySet(),
    /** Closes or opens every section. Null leaves both out, for a search that shows them all open. */
    onSetAllOpen: ((Boolean) -> Unit)? = null
) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { menu = true }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Toc,
                contentDescription = "Sections",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            onSetAllOpen?.let { setAll ->
                if (!closed.containsAll(sections)) {
                    DropdownMenuItem(
                        text = { Text("Collapse all") },
                        leadingIcon = { Icon(Icons.Filled.UnfoldLess, contentDescription = null) },
                        onClick = {
                            menu = false
                            setAll(false)
                        }
                    )
                }
                if (sections.any { it in closed }) {
                    DropdownMenuItem(
                        text = { Text("Expand all") },
                        leadingIcon = { Icon(Icons.Filled.UnfoldMore, contentDescription = null) },
                        onClick = {
                            menu = false
                            setAll(true)
                        }
                    )
                }
                HorizontalDivider()
            }
            sections.forEach { section ->
                DropdownMenuItem(
                    text = { Text(section) },
                    onClick = {
                        menu = false
                        onJump(section)
                    }
                )
            }
        }
    }
}
