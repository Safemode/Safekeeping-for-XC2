package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Toc
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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

/** Scrolls a long list straight to one of its sections. */
@Composable
fun SectionJump(sections: List<String>, onJump: (String) -> Unit, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { menu = true }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Toc,
                contentDescription = "Jump to a section",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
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
