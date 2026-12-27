package com.safemode.safekeepingforxc2.ui.components

import android.os.SystemClock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.safemode.safekeepingforxc2.domain.SectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The app's one place for short messages, at the bottom of the screen. */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

/**
 * Ticks a whole section at once. Ticking can be undone for a moment, which brings back what was ticked before.
 * Unticking asks first. Both the question and the way to undo are saved, so a rotation doesn't take them away.
 */
@Stable
class SectionTicker internal constructor(
    private val scope: CoroutineScope,
    private val snackbar: SnackbarHostState,
    private val done: String,
    clearing: MutableState<SectionState?>,
    undo: MutableState<Undo?>,
    private val onSet: (ids: List<String>, checked: Boolean) -> Unit
) {
    internal var clearing by clearing
    private var undo by undo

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
        val undo = Undo(ids, "${ids.size} $done in $title", SystemClock.elapsedRealtime())
        this.undo = undo
        scope.launch { offer(undo) }
    }

    /** Offers again what a rotation cut short, unless its time is up. */
    internal suspend fun resume() {
        val undo = undo ?: return
        if (SystemClock.elapsedRealtime() - undo.offeredAt < UNDO_MS) offer(undo) else this.undo = null
    }

    private suspend fun offer(undo: Undo) {
        // A new message shouldn't wait behind the last one.
        snackbar.currentSnackbarData?.dismiss()
        val result = snackbar.showSnackbar(undo.message, "Undo", duration = SnackbarDuration.Long)
        // Not reached when the screen goes away first, which leaves the offer to be saved. A newer one stays too.
        if (this.undo === undo) this.undo = null
        if (result == SnackbarResult.ActionPerformed) onSet(undo.ids, false)
    }
}

/** What was just ticked, and since when it can be taken back. */
internal class Undo(val ids: List<String>, val message: String, val offeredAt: Long)

/** As long as the message stays up. */
private const val UNDO_MS = 10_000L

private val SectionSaver = listSaver<SectionState?, Any>(
    save = { section -> section?.let { listOf(it.title, ArrayList(it.checkedIds), ArrayList(it.uncheckedIds)) }.orEmpty() },
    restore = { (title, checked, unchecked) -> SectionState(title as String, checked.strings(), unchecked.strings()) }
)

private val UndoSaver = listSaver<Undo?, Any>(
    save = { undo -> undo?.let { listOf(ArrayList(it.ids), it.message, it.offeredAt) }.orEmpty() },
    restore = { (ids, message, offeredAt) -> Undo(ids.strings(), message as String, offeredAt as Long) }
)

private fun Any.strings(): List<String> = (this as List<*>).filterIsInstance<String>()

@Composable
fun rememberSectionTicker(
    /** What a ticked entry is called: "12 ticked in Chapter 1". */
    done: String = "ticked",
    onSet: (ids: List<String>, checked: Boolean) -> Unit
): SectionTicker {
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val latest by rememberUpdatedState(onSet)
    val clearing = rememberSaveable(stateSaver = SectionSaver) { mutableStateOf(null) }
    val undo = rememberSaveable(stateSaver = UndoSaver) { mutableStateOf(null) }
    val ticker = remember(scope, snackbar, done) {
        SectionTicker(scope, snackbar, done, clearing, undo) { ids, checked -> latest(ids, checked) }
    }
    LaunchedEffect(ticker) { ticker.resume() }
    return ticker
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
