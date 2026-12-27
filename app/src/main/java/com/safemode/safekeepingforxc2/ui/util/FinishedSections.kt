package com.safemode.safekeepingforxc2.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * The sections that had nothing left to do when the list was opened, which start closed. Kept apart from the ones the
 * player closed, which are remembered: a section that gets something to do again is open on the next visit.
 */
@Stable
class FinishedSections(finished: Collection<String>) {
    var closed by mutableStateOf(finished.toSet())
        private set

    /** For the rest of the visit. */
    fun open(titles: Collection<String>) {
        closed = closed - titles.toSet()
    }
}

/** Not a listSaver, which leaves an empty list out: once all of them are opened, that has to be kept too. */
private val FinishedSectionsSaver = Saver<FinishedSections, ArrayList<String>>(
    save = { ArrayList(it.closed) },
    restore = { FinishedSections(it) }
)

/**
 * Looks at [finished] once per visit, so finishing a section never closes it under the player's thumb. Null while
 * [isLoading]. A list that shows other sections under another [arrangement], such as another order, starts over with it.
 */
@Composable
fun rememberFinishedSections(
    isLoading: Boolean,
    arrangement: Any? = null,
    finished: () -> Collection<String>
): FinishedSections? =
    if (isLoading) {
        null
    } else {
        rememberSaveable(arrangement, saver = FinishedSectionsSaver) { FinishedSections(finished()) }
    }
