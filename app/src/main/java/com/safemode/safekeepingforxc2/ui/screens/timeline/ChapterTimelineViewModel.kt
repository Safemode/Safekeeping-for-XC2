package com.safemode.safekeepingforxc2.ui.screens.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.domain.hidingFound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TimelineItem(
    val categoryId: String,
    val categoryLabel: String,
    val item: ChecklistItem,
    /** The whole list needs the Expansion Pass, and its name already says so. */
    val expansionOnly: Boolean = false
) {
    val key: String get() = "$categoryId/${item.id}"
}

data class TimelineChapter(
    val chapter: StoryChapter,
    val items: List<TimelineItem>,
    val doneCount: Int,
    val totalCount: Int
)

data class TimelineUiState(
    val chapters: List<TimelineChapter> = emptyList(),
    val doneCount: Int = 0,
    val totalCount: Int = 0,
    val hideFound: Boolean = false,
    val hiddenCount: Int = 0,
    /** The labels of the chapters the player has closed. */
    val closedChapters: Set<String> = emptySet(),
    val isLoading: Boolean = true
)

/**
 * What each chapter opens up: the entries of every list that names a chapter, in story order. The
 * story itself is left out, since the walkthrough already reads in this order.
 */
class ChapterTimelineViewModel(
    reference: ReferenceRepository,
    private val repository: ChecklistRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val keptVisible = MutableStateFlow<Set<String>>(emptySet())

    private val display = combine(
        settingsRepository.hideFound(TIMELINE_ID).distinctUntilChanged(),
        keptVisible,
        settingsRepository.closedSections(TIMELINE_ID),
        ::Triple
    )

    val uiState = combine(
        reference.observeItems(timelineCategories.map { it.id }).map { timelineCategories.zip(it) },
        repository.observeCheckedByCategory(),
        settingsRepository.contentFilter,
        display
    ) { lists, checked, filter, (hide, kept, closed) ->
        val all = lists.flatMap { (category, items) ->
            val ticked = checked[category.id].orEmpty()
            items.filter { StoryChapter.of(it.chapter) != null && filter.includes(it.dlc, it.ng, it.sw2) }
                .map {
                    TimelineItem(
                        categoryId = category.id,
                        categoryLabel = category.label,
                        item = ChecklistItem(it, isChecked = it.id in ticked),
                        expansionOnly = category.expansionOnly
                    )
                }
        }
        val byChapter = all.groupBy { it.item.reference.chapter }
        var hiddenCount = 0
        val chapters = StoryChapter.entries.mapNotNull { chapter ->
            val entries = byChapter[chapter.number] ?: return@mapNotNull null
            val visible = entries.hidingFound(hide, kept, id = { it.key }, isFound = { it.item.isChecked })
            hiddenCount += visible.hiddenCount
            TimelineChapter(chapter, visible.shown, entries.count { it.item.isChecked }, entries.size)
        }
        TimelineUiState(
            chapters = chapters,
            doneCount = all.count { it.item.isChecked },
            totalCount = all.size,
            hideFound = hide,
            hiddenCount = hiddenCount,
            closedChapters = closed,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelineUiState())

    fun setHideFound(hide: Boolean) {
        keptVisible.value = emptySet()
        viewModelScope.launch { settingsRepository.setHideFound(TIMELINE_ID, hide) }
    }

    fun setChaptersOpen(labels: Collection<String>, open: Boolean) {
        viewModelScope.launch { settingsRepository.setSectionsOpen(TIMELINE_ID, labels, open) }
    }

    fun setChecked(entry: TimelineItem, checked: Boolean) {
        if (checked) keptVisible.update { it + entry.key }
        viewModelScope.launch { repository.setChecked(entry.categoryId, entry.item.id, checked) }
    }

    companion object {
        /** The key the hide switch is saved under. */
        private const val TIMELINE_ID = "chapter_timeline"

        private val timelineCategories = with(Categories) {
            listOf(sideQuests, bladeQuests, expansionQuests, heartToHearts, mercMissions, uniqueMonsters)
        }

        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                ChapterTimelineViewModel(
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
