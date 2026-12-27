package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.safemode.safekeepingforxc2.domain.SectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The app's one place for short messages, at the bottom of the screen. */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

/**
 * Ticks a whole section at once. Ticking can be undone for a moment, which brings back what was ticked before.
 * Unticking asks first.
 */
@Stable
class SectionTicker internal constructor(
    private val scope: CoroutineScope,
    private val snackbar: SnackbarHostState,
    private val done: String,
    private val onSet: (ids: List<String>, checked: Boolean) -> Unit
) {
    internal var clearing by mutableStateOf<SectionState?>(null)

    /** Finishes a section that has anything left, and otherwise offers to clear it. */
    fun toggle(section: SectionState) {
        if (section.uncheckedIds.isEmpty()) {
            // Clearing takes the place of undoing.
            snackbar.currentSnackbarData?.dismiss()
            clearing = section
        } else {
            tick(section.uncheckedIds, section.title)
        }
    }

    fun tick(ids: List<String>, title: String) {
        if (ids.isEmpty()) return
        onSet(ids, true)
        scope.launch {
            // A new message shouldn't wait behind the last one.
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("${ids.size} $done in $title", "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onSet(ids, false)
        }
    }
}

@Composable
fun rememberSectionTicker(
    /** What a ticked entry is called: "12 ticked in Chapter 1". */
    done: String = "ticked",
    onSet: (ids: List<String>, checked: Boolean) -> Unit
): SectionTicker {
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val latest by rememberUpdatedState(onSet)
    return remember(scope, snackbar, done) { SectionTicker(scope, snackbar, done) { ids, checked -> latest(ids, checked) } }
}

/** Asks before a whole section is cleared. */
@Composable
fun SectionClearDialog(
    ticker: SectionTicker,
    onClear: (ids: List<String>) -> Unit,
    /** What clearing is called: "Untick all of Chapter 1?" */
    verb: String = "Untick",
    message: (count: Int) -> String = { "All $it entries in it will be unticked. This can't be undone." }
) {
    val section = ticker.clearing ?: return
    AlertDialog(
        onDismissRequest = { ticker.clearing = null },
        title = { Text("$verb all of ${section.title}?") },
        text = { Text(message(section.total)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onClear(section.checkedIds)
                    ticker.clearing = null
                }
            ) { Text("$verb all", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { ticker.clearing = null }) { Text("Cancel") } }
    )
}
