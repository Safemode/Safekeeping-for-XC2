package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.StoryChapter

/** Opens [StoryChapterDialog] from anywhere that says a spoiler is hidden. */
val LocalChapterPicker = staticCompositionLocalOf<() -> Unit> { {} }

/** Sets how far the player is, for the spoilers past it. Picking a chapter closes it. */
@Composable
fun StoryChapterDialog(
    current: StoryChapter,
    onPick: (StoryChapter) -> Unit,
    onDismiss: () -> Unit,
    message: String = "Story spoilers past it stay hidden."
) {
    val next = StoryChapter.of(current.number + 1)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your chapter") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                StoryChapter.entries.forEach { chapter ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = chapter == current, role = Role.RadioButton, onClick = { onPick(chapter) })
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = chapter == current, onClick = null)
                        Text(
                            text = chapter.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (next != null) TextButton(onClick = { onPick(next) }) { Text("Next chapter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
