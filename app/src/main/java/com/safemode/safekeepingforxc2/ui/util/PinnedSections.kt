package com.safemode.safekeepingforxc2.ui.util

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable

/**
 * [rows] with their section headers among them. The header of the section on screen stays at the top until the next one
 * pushes it off.
 */
fun <T : Any> LazyListScope.sectionedItems(
    rows: List<T>,
    isHeader: (T) -> Boolean,
    key: (T) -> Any,
    content: @Composable LazyItemScope.(T) -> Unit
) {
    var start = 0
    fun entriesBefore(end: Int) {
        val entries = rows.subList(start, end)
        items(entries.size, key = { key(entries[it]) }, contentType = { entries[it]::class }) { content(entries[it]) }
    }
    rows.forEachIndexed { index, row ->
        if (isHeader(row)) {
            entriesBefore(index)
            stickyHeader(key = key(row), contentType = row::class) { content(row) }
            start = index + 1
        }
    }
    entriesBefore(rows.size)
}

/**
 * Goes back to where the section starts, for when its rows are about to go. Without it the list would stay as many rows
 * down as it was, which is in some later section by then. Does nothing unless the header is held at the top: the one with
 * [key], or any when it is null.
 */
fun LazyListState.returnToPinnedHeader(key: Any? = null) {
    val header = layoutInfo.visibleItemsInfo.minByOrNull { it.index } ?: return
    if (header.index < firstVisibleItemIndex && (key == null || header.key == key)) requestScrollToItem(header.index)
}

/** Scrolls to the row at [index], leaving it clear of the header held above it. */
suspend fun LazyListState.scrollToRow(index: Int) {
    scrollToItem(index)
    val shown = layoutInfo.visibleItemsInfo
    val row = shown.firstOrNull { it.index == index } ?: return
    // Rows lie under each other, so only a held header reaches below the start of a later one.
    val covered = shown.filter { it.index < index }.maxOfOrNull { it.offset + it.size - row.offset } ?: return
    if (covered > 0) scrollToItem(index, -covered)
}
