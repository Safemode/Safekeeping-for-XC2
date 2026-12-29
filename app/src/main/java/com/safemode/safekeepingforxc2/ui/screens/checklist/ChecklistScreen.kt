package com.safemode.safekeepingforxc2.ui.screens.checklist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.ChecklistCategory
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.domain.SectionState
import com.safemode.safekeepingforxc2.domain.finished
import com.safemode.safekeepingforxc2.ui.components.ChecklistItemRow
import com.safemode.safekeepingforxc2.ui.components.ChecklistProgressHeader
import com.safemode.safekeepingforxc2.ui.components.FOUND_ITEMS
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.HiddenFoundNote
import com.safemode.safekeepingforxc2.ui.components.HideFoundToggle
import com.safemode.safekeepingforxc2.ui.components.ItemDetails
import com.safemode.safekeepingforxc2.ui.components.MIN_JUMP_SECTIONS
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SearchDismissEffect
import com.safemode.safekeepingforxc2.ui.components.SearchField
import com.safemode.safekeepingforxc2.ui.components.SectionClearDialog
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import com.safemode.safekeepingforxc2.ui.components.SectionJump
import com.safemode.safekeepingforxc2.ui.components.SortSelector
import com.safemode.safekeepingforxc2.ui.components.rememberSectionTicker
import com.safemode.safekeepingforxc2.ui.components.sectionTip
import com.safemode.safekeepingforxc2.ui.util.rememberFinishedSections
import com.safemode.safekeepingforxc2.ui.util.rememberLeadingItemsScrollRoom
import com.safemode.safekeepingforxc2.ui.util.returnToPinnedHeader
import com.safemode.safekeepingforxc2.ui.util.scrollToRow
import com.safemode.safekeepingforxc2.ui.util.sectionedItems
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Long enough to catch the eye after the scroll settles, short enough not to look like state. */
const val HIGHLIGHT_DURATION_MS = 2_500L

private val LINK_TIP = HelpTip(
    Icons.Outlined.TouchApp,
    "Open an entry and tap an underlined name to see where to find it."
)

/** One rendered row: either a section header or an entry. */
private sealed interface ChecklistRow {
    val key: String

    /** [state] is null during a search, when the rows under it are only part of the section. */
    data class Section(val title: String, val isOpen: Boolean, val state: SectionState?) : ChecklistRow {
        override val key get() = "section_$title"
    }

    data class Entry(val item: ChecklistItem) : ChecklistRow {
        override val key get() = item.id
    }
}

/** groupBy keeps insertion order, so sections appear in the order the list has them. */
private fun checklistRows(state: ChecklistUiState): List<ChecklistRow> =
    state.visibleItems.groupBy { it.section }.flatMap { (section, entries) ->
        val open = state.isSearching || section !in state.closedSections
        val header = section?.let { ChecklistRow.Section(it, open, state.sections[it].takeUnless { state.isSearching }) }
        listOfNotNull(header) + if (open) entries.map { ChecklistRow.Entry(it) } else emptyList()
    }

/** Where a walkthrough picks up: its first section with something left to do. Null once all of it is done. */
internal fun ChecklistUiState.nextSection(): String? = sections.values.firstOrNull { !it.isFinished }?.title

/**
 * A walkthrough with only [parts] open, by [sectionPart]. Null while they are still to be worked out, which counts as
 * loading.
 */
internal fun ChecklistUiState.withOpenParts(parts: List<String>?): ChecklistUiState =
    if (parts == null) {
        copy(isLoading = true)
    } else {
        copy(closedSections = sections.keys.filterNot { sectionPart(it) in parts }.toSet())
    }

/** A chapter by its number alone: with story spoilers hidden, its name only joins the title once the player gets there. */
internal fun sectionPart(title: String): String = title.substringBefore(':')

@Composable
fun ChecklistScreen(
    category: ChecklistCategory,
    modifier: Modifier = Modifier,
    /** Item to scroll to and briefly highlight, set when arriving from a search result or a link. */
    focusItemId: String? = null,
    /** Publishes a "dismiss the search" action while one is active, so back can clear it. */
    onSearchDismissChange: ((() -> Unit)?) -> Unit = {},
    /** Offers this list's tips to the top bar's help button. */
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    /** Opens a rare Blade's affinity chart. */
    onOpenChart: (bladeId: String) -> Unit = {},
    /** Shows something an entry needs. */
    onOpenLink: (EntryLink) -> Unit = {},
    /** Shows an entry's place on a map. */
    onOpenMap: (MapFocus) -> Unit = {},
    /** Opens Rare Blade Odds. Null for the lists it has nothing to do with. */
    onOpenOdds: (() -> Unit)? = null,
    viewModel: ChecklistViewModel = viewModel(
        // Keyed by category, otherwise navigating between two checklists would reuse the first
        // one's ViewModel and show the wrong list.
        key = category.id,
        factory = ChecklistViewModel.factory(category)
    )
) {
    val loaded by viewModel.uiState.collectAsStateWithLifecycle()
    // In another order the sections are other ones.
    val finished = rememberFinishedSections(loaded.isLoading, arrangement = loaded.sort) { loaded.sections.finished() }
    // A walkthrough's open sections. They start afresh on every visit, while the other lists remember what the player
    // closed. Saved, so a rotation or a trip along a link and back keeps them.
    var openParts by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val state = remember(loaded, openParts, finished?.closed) {
        if (category.isWalkthrough) {
            loaded.withOpenParts(openParts)
        } else {
            loaded.copy(closedSections = loaded.closedSections + finished?.closed.orEmpty())
        }
    }
    val query by viewModel.queryText.collectAsStateWithLifecycle()
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    // Which rows are open. A list rather than a set because that is what can be saved as is.
    var expandedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Flattened once so section headers and rows share one index space - the only way to scroll to
    // a given item without guessing how many headers sit above it.
    val rows = remember(state) { checklistRows(state) }
    val ticker = rememberSectionTicker(onSet = viewModel::setChecked)
    val sections = remember(rows) { rows.filterIsInstance<ChecklistRow.Section>().map { it.title } }

    // The search field and the divider, which lead the list as items of it. They scroll away with
    // the content rather than being pinned: collapsing a pinned header hands its height back to the
    // list, which on a short list is enough to bounce it back to the top.
    val leadingItemCount = 2

    fun setSectionsOpen(titles: Collection<String>, open: Boolean) {
        if (category.isWalkthrough) {
            val parts = titles.map(::sectionPart).toSet()
            openParts = if (open) (openParts.orEmpty() + parts).distinct() else openParts.orEmpty() - parts
        } else {
            if (open) finished?.open(titles)
            viewModel.setSectionsOpen(titles, open)
        }
    }

    // Once per visit, so finishing or closing a section never moves the list. A link picks its own section below.
    LaunchedEffect(loaded.isLoading) {
        if (!category.isWalkthrough || loaded.isLoading || openParts != null) return@LaunchedEffect
        val next = loaded.nextSection().takeIf { focusItemId == null }
        val parts = listOfNotNull(next?.let(::sectionPart))
        val index = checklistRows(loaded.withOpenParts(parts)).indexOfFirst { it is ChecklistRow.Section && it.title == next }
        // Before the list is first drawn, so it never shows its top first. With nothing above the section it does stay
        // there, where the search field is.
        if (index > 0) listState.requestScrollToItem(leadingItemCount + index)
        openParts = parts
    }

    ScreenHelpEffect(
        tips = remember(category, state.hasLinks, sections.isEmpty()) {
            listOfNotNull(
                category.note?.let { HelpTip(Icons.Outlined.Info, it) },
                sectionTip(category.trackProgress).takeIf { sections.isNotEmpty() },
                LINK_TIP.takeIf { state.hasLinks }
            )
        },
        onHelpChange = onHelpChange
    )
    val scrollRoom = rememberLeadingItemsScrollRoom(listState, leadingItemCount)

    // Back clears this list's search before it does anything else, matching Home.
    SearchDismissEffect(
        active = query.isNotBlank(),
        onDismiss = { viewModel.setQuery("") },
        onDismissChange = onSearchDismissChange
    )

    // Re-ordering shuffles every row, so the old scroll offset means nothing afterwards. The stored
    // sort arrives after the screen is composed, so the first loaded value is the starting point
    // rather than a change the player made.
    var lastSort by remember { mutableStateOf<ChecklistSort?>(null) }
    LaunchedEffect(state.sort, state.isLoading) {
        if (state.isLoading) return@LaunchedEffect
        val previous = lastSort
        lastSort = state.sort
        if (previous != null && previous != state.sort) listState.scrollToItem(0)
    }

    var highlightedId by remember { mutableStateOf<String?>(null) }
    val focusIndex = remember(rows, focusItemId) {
        rows.indexOfFirst { it is ChecklistRow.Entry && it.item.id == focusItemId }
    }
    val focusReady = !state.isLoading && focusIndex >= 0
    // Saved, so a rotation or a trip to a Blade's chart and back doesn't scroll away again.
    var focusApplied by rememberSaveable(focusItemId) { mutableStateOf(false) }
    // The item a link opened the list on stays in view even when found items are hidden. A link from
    // this same list may arrive during a search, which would leave the item out.
    LaunchedEffect(focusItemId) {
        val target = focusItemId ?: return@LaunchedEffect
        viewModel.reveal(target)
        if (!focusApplied) viewModel.setQuery("")
    }
    // A link opens the section its entry is in. The rows follow, and the scroll waits for them.
    LaunchedEffect(focusItemId, state.isLoading) {
        if (state.isLoading || focusApplied) return@LaunchedEffect
        val section = state.sections.values.firstOrNull { focusItemId in it.checkedIds || focusItemId in it.uncheckedIds }
        if (section != null && section.title in state.closedSections) setSectionsOpen(listOf(section.title), true)
    }
    LaunchedEffect(focusItemId, focusReady) {
        if (!focusReady || focusApplied) return@LaunchedEffect
        val target = focusItemId ?: return@LaunchedEffect
        focusApplied = true
        if (target !in expandedIds) expandedIds = expandedIds + target
        listState.scrollToRow(leadingItemCount + focusIndex)
        highlightedId = target
        try {
            delay(HIGHLIGHT_DURATION_MS)
        } finally {
            highlightedId = null
        }
    }

    val sortOptions = remember(category) { ChecklistSort.optionsFor(category) }
    val controls: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (sortOptions.size > 1) {
                SortSelector(selected = state.sort, options = sortOptions, onSelect = viewModel::setSort)
            }
            if (sections.size >= MIN_JUMP_SECTIONS) {
                SectionJump(
                    sections = sections,
                    closed = state.closedSections,
                    onSetAllOpen = { open: Boolean ->
                        if (!open) listState.returnToPinnedHeader()
                        setSectionsOpen(sections, open)
                    }.takeUnless { state.isSearching },
                    onJump = { section ->
                        if (section in state.closedSections) setSectionsOpen(listOf(section), true)
                        val index = rows.indexOfFirst { it is ChecklistRow.Section && it.title == section }
                        if (index >= 0) scope.launch { listState.scrollToItem(leadingItemCount + index) }
                    }
                )
            }
            // Like the reset button, only once something is found: until then there is nothing to hide.
            if (state.foundCount > 0 && category.trackProgress) {
                HideFoundToggle(
                    hiding = state.hideFound,
                    onHidingChange = viewModel::setHideFound,
                    noun = FOUND_ITEMS
                )
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Progress stays pinned - it's the reason to look at the top of the screen at all, and it
        // carries the reset and the sort control. Everything below it lives in the list and scrolls.
        if (category.trackProgress) {
            ChecklistProgressHeader(
                foundCount = state.foundCount,
                totalCount = state.totalCount,
                onReset = { showResetDialog = true },
                action = controls
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.isLoading) "" else "${state.totalCount} entries",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp)
                )
                controls()
            }
        }
        HorizontalDivider()

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            // Leading items - kept in sync with [leadingItemCount] above.
            item(key = "search") {
                Column {
                    SearchField(
                        query = query,
                        onQueryChange = viewModel::setQuery,
                        placeholder = "Search ${category.label}",
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    onOpenOdds?.let {
                        TextButton(onClick = it, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Rare Blade Odds") }
                    }
                }
            }
            item(key = "leading_divider") { HorizontalDivider() }

            // Why the list is empty. Hidden found items get their own wording, so an empty list
            // never reads as "nothing matches" when the matches are only out of view.
            val emptyMessage = when {
                state.visibleItems.isNotEmpty() -> null
                state.isSwitchedOff ->
                    "This list is turned off. Turn on Expansion Pass content in Settings to see it."
                state.hiddenCount > 0 && state.isSearching ->
                    "Everything matching \"${state.query.trim()}\" is already found."
                state.hiddenCount > 0 -> "Everything in ${category.label} is found."
                else -> "No entries in ${category.label} match \"${state.query.trim()}\"."
            }
            emptyMessage?.let { message ->
                item(key = "no_matches") {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            sectionedItems(rows, isHeader = { it is ChecklistRow.Section }, key = { it.key }) { row ->
                when (row) {
                    is ChecklistRow.Section -> SectionHeader(
                        title = row.title,
                        trailing = row.state?.let { if (category.trackProgress) it.progress else "${it.total}" },
                        open = row.isOpen,
                        onOpenChange = { open: Boolean ->
                            if (!open) listState.returnToPinnedHeader(row.key)
                            setSectionsOpen(listOf(row.title), open)
                        }.takeUnless { state.isSearching },
                        checks = row.state.takeIf { category.trackProgress },
                        onCheckAll = ticker::toggle
                    )

                    is ChecklistRow.Entry -> {
                        val entry = row.item
                        Box(
                            modifier = Modifier.background(
                                if (entry.id == highlightedId) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                }
                            )
                        ) {
                            ChecklistItemRow(
                                item = entry,
                                onCheckedChange = if (category.trackProgress) {
                                    { checked -> viewModel.setChecked(entry.id, checked) }
                                } else {
                                    null
                                },
                                onFavoriteChange = { viewModel.setFavorite(entry.id, it) },
                                expanded = entry.id in expandedIds,
                                onExpandedChange = { open ->
                                    expandedIds = if (open) expandedIds + entry.id else expandedIds - entry.id
                                },
                                showExpansionBadge = !category.expansionOnly,
                                showIcon = state.showIcons,
                                keepIconSpace = state.showIcons,
                                details = if (entry.reference.hasDetails) {
                                    {
                                        ItemDetails(
                                            item = entry.reference,
                                            stepsLabel = category.stepsLabel,
                                            stepsOrdered = category.stepsOrdered,
                                            onOpenChart = { onOpenChart(entry.id) },
                                            onOpenLink = onOpenLink,
                                            onOpenMap = { onOpenMap(it.focus(category.id, entry.id)) }
                                        )
                                    }
                                } else {
                                    null
                                }
                            )
                        }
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

            // Must stay the last item - the room is measured on the assumption that it is.
            item(key = "scroll_room") { Spacer(Modifier.height(scrollRoom)) }
        }
    }

    SectionClearDialog(ticker, onClear = { viewModel.setChecked(it, false) })

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset ${category.label}?") },
            text = {
                Text(
                    "The ${state.foundCount} checked ${if (state.foundCount == 1) "item" else "items"} in " +
                        "this list will be unchecked. Your other lists are untouched. This can't be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetCategory()
                        showResetDialog = false
                    }
                ) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}
