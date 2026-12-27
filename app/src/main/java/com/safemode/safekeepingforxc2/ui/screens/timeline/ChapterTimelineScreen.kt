package com.safemode.safekeepingforxc2.ui.screens.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.ui.components.ChecklistItemRow
import com.safemode.safekeepingforxc2.ui.components.FOUND_ITEMS
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.HiddenFoundNote
import com.safemode.safekeepingforxc2.ui.components.HideFoundToggle
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import com.safemode.safekeepingforxc2.ui.components.SectionJump
import com.safemode.safekeepingforxc2.ui.components.sectionTip
import com.safemode.safekeepingforxc2.ui.util.rememberFinishedSections
import com.safemode.safekeepingforxc2.ui.util.returnToPinnedHeader
import com.safemode.safekeepingforxc2.ui.util.sectionedItems
import kotlinx.coroutines.launch

private sealed interface TimelineRow {
    val key: String

    data class Chapter(val label: String, val done: String, val isOpen: Boolean) : TimelineRow {
        override val key get() = "chapter_$label"
    }

    data class Entry(val entry: TimelineItem) : TimelineRow {
        override val key get() = entry.key
    }
}

private fun timelineRows(chapters: List<TimelineChapter>, closed: Set<String>): List<TimelineRow> =
    chapters.flatMap { chapter ->
        val label = chapter.chapter.label
        val open = label !in closed
        listOf(TimelineRow.Chapter(label, "${chapter.doneCount} / ${chapter.totalCount}", open)) +
            if (open) chapter.items.map { TimelineRow.Entry(it) } else emptyList()
    }

private val TIPS = listOf(
    HelpTip(
        Icons.Outlined.Info,
        "Quests, heart-to-hearts, Merc Missions and unique monsters under the chapter that opens " +
            "them. Tick an entry here, or tap the row to open it in its own list. Entries with no " +
            "chapter in the game data are only in their own lists."
    ),
    sectionTip(canTick = false)
)

@Composable
fun ChapterTimelineScreen(
    onOpen: (categoryId: String, itemId: String) -> Unit,
    modifier: Modifier = Modifier,
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: ChapterTimelineViewModel = viewModel(factory = ChapterTimelineViewModel.Factory)
) {
    val loaded by viewModel.uiState.collectAsStateWithLifecycle()
    val finished = rememberFinishedSections(loaded.isLoading) {
        loaded.chapters.filter { it.doneCount == it.totalCount }.map { it.chapter.label }
    }
    val state = remember(loaded, finished?.closed) {
        loaded.copy(closedChapters = loaded.closedChapters + finished?.closed.orEmpty())
    }
    val rows = remember(state.chapters, state.closedChapters) { timelineRows(state.chapters, state.closedChapters) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    ScreenHelpEffect(tips = TIPS, onHelpChange = onHelpChange)
    fun setChaptersOpen(labels: Collection<String>, open: Boolean) {
        if (open) finished?.open(labels)
        viewModel.setChaptersOpen(labels, open)
    }

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${state.doneCount} of ${state.totalCount} done",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp)
            )
            val labels = state.chapters.map { it.chapter.label }
            SectionJump(
                sections = labels,
                closed = state.closedChapters,
                onSetAllOpen = {
                    if (!it) listState.returnToPinnedHeader()
                    setChaptersOpen(labels, it)
                },
                onJump = { label ->
                    if (label in state.closedChapters) setChaptersOpen(listOf(label), true)
                    val index = rows.indexOfFirst { it is TimelineRow.Chapter && it.label == label }
                    if (index >= 0) scope.launch { listState.scrollToItem(index) }
                }
            )
            if (state.doneCount > 0) {
                HideFoundToggle(
                    hiding = state.hideFound,
                    onHidingChange = viewModel::setHideFound,
                    noun = FOUND_ITEMS
                )
            }
        }
        HorizontalDivider()

        LazyColumn(state = listState) {
            sectionedItems(rows, isHeader = { it is TimelineRow.Chapter }, key = { it.key }) { row ->
                when (row) {
                    is TimelineRow.Chapter -> SectionHeader(
                        title = row.label,
                        trailing = row.done,
                        open = row.isOpen,
                        onOpenChange = {
                            if (!it) listState.returnToPinnedHeader(row.key)
                            setChaptersOpen(listOf(row.label), it)
                        }
                    )

                    is TimelineRow.Entry -> {
                        val entry = row.entry
                        ChecklistItemRow(
                            item = entry.item,
                            onClick = { onOpen(entry.categoryId, entry.item.id) },
                            onClickLabel = "Open in ${entry.categoryLabel}",
                            onTickInPlace = { checked -> viewModel.setChecked(entry, checked) },
                            sourceLabel = entry.categoryLabel,
                            showExpansionBadge = !entry.expansionOnly
                        )
                        HorizontalDivider()
                    }
                }
            }
            if (state.hiddenCount > 0) {
                item(key = "hidden_found") {
                    HiddenFoundNote(
                        count = state.hiddenCount,
                        noun = FOUND_ITEMS,
                        onShow = { viewModel.setHideFound(false) }
                    )
                }
            }
        }
    }
}
