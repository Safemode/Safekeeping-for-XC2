package com.safemode.safekeepingforxc2.ui.screens.next

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ChecklistCategory
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.domain.NextList
import com.safemode.safekeepingforxc2.ui.components.ChecklistItemRow
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.LocalSnackbar
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import com.safemode.safekeepingforxc2.ui.components.StoryChapterDialog
import com.safemode.safekeepingforxc2.ui.util.returnToPinnedHeader
import com.safemode.safekeepingforxc2.ui.util.sectionedItems
import kotlinx.coroutines.launch

private sealed interface NextRow {
    val key: String

    data class Header(override val key: String, val title: String, val count: Int, val isOpen: Boolean) : NextRow

    data class Entry(val category: ChecklistCategory, val item: ChecklistItem) : NextRow {
        override val key get() = "${category.id}/${item.id}"
    }

    /** Stands in for the story once every step up to this chapter is ticked. */
    data class StoryDone(val next: StoryChapter) : NextRow {
        override val key get() = "story_done"
    }
}

/** What waits keeps out of the way until it is asked for. */
private const val WAITING = "waiting"

private fun nextRows(lists: List<NextList>, chapter: StoryChapter, closed: Set<String>, waitingOpen: Boolean): List<NextRow> = buildList {
    lists.forEach { list ->
        val isStory = list.category.id == Categories.story.id
        val next = StoryChapter.of(chapter.number + 1)
        if (list.ready.isEmpty() && !(isStory && next != null)) return@forEach
        val open = list.category.id !in closed
        add(NextRow.Header(list.category.id, if (isStory) "Next in the story" else list.category.label, list.ready.size, open))
        if (!open) return@forEach
        if (list.ready.isEmpty() && next != null) add(NextRow.StoryDone(next))
        list.ready.forEach { add(NextRow.Entry(list.category, it)) }
    }
    val waiting = lists.flatMap { list -> list.waiting.map { NextRow.Entry(list.category, it) } }
    if (waiting.isNotEmpty()) {
        add(NextRow.Header(WAITING, "Waiting for something else", waiting.size, waitingOpen))
        if (waitingOpen) addAll(waiting)
    }
}

private val TIPS = listOf(
    HelpTip(
        Icons.Outlined.Info,
        "Everything unfinished that opens by your chapter. Pick the chapter at the top. Until you do, it follows " +
            "the story steps you have ticked."
    ),
    HelpTip(
        Icons.Outlined.Info,
        "Entries that need another quest, heart-to-heart, Merc Mission or Blade first are at the bottom until that " +
            "is ticked. Affinity levels and other conditions can't be checked, so they are shown on the entry."
    )
)

@Composable
fun WhatsNextScreen(
    onOpen: (categoryId: String, itemId: String) -> Unit,
    modifier: Modifier = Modifier,
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: WhatsNextViewModel = viewModel(factory = WhatsNextViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var waitingOpen by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val rows = remember(state, waitingOpen) { nextRows(state.lists, state.chapter, state.closed, waitingOpen) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    ScreenHelpEffect(tips = TIPS, onHelpChange = onHelpChange)

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    /** A ticked entry leaves the list at once, so a slip can be taken back. */
    fun tick(entry: NextRow.Entry) {
        viewModel.setChecked(entry.category.id, entry.item.id, true)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("${entry.item.title} done", "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) viewModel.setChecked(entry.category.id, entry.item.id, false)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${state.readyCount} open now",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(vertical = 12.dp)
            )
            AssistChip(
                onClick = { picking = true },
                label = { Text(state.chapter.label) },
                trailingIcon = {
                    Icon(
                        Icons.Filled.ArrowDropDown,
                        contentDescription = "Change your chapter",
                        modifier = Modifier.size(AssistChipDefaults.IconSize)
                    )
                }
            )
        }
        HorizontalDivider()

        LazyColumn(state = listState) {
            sectionedItems(rows, isHeader = { it is NextRow.Header }, key = { it.key }) { row ->
                when (row) {
                    is NextRow.Header -> SectionHeader(
                        title = row.title,
                        trailing = "${row.count}",
                        open = row.isOpen,
                        onOpenChange = {
                            if (!it) listState.returnToPinnedHeader(row.key)
                            if (row.key == WAITING) waitingOpen = it else viewModel.setOpen(row.key, it)
                        }
                    )

                    is NextRow.StoryDone -> Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Every story step up to here is ticked.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Button(onClick = { viewModel.setChapter(row.next) }) { Text("Go on to ${row.next.label}") }
                    }

                    is NextRow.Entry -> {
                        ChecklistItemRow(
                            item = row.item,
                            onClick = { onOpen(row.category.id, row.item.id) },
                            onClickLabel = "Open in ${row.category.label}",
                            onTickInPlace = { tick(row) },
                            showExpansionBadge = !row.category.expansionOnly
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (picking) {
        StoryChapterDialog(
            current = state.chapter,
            onPick = {
                viewModel.setChapter(it)
                picking = false
            },
            onDismiss = { picking = false },
            message = if (state.hidesSpoilers) "This also sets how far story spoilers are shown." else "Shows what is open by then."
        )
    }
}
