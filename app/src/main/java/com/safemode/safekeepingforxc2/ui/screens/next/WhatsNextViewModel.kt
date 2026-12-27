package com.safemode.safekeepingforxc2.ui.screens.next

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.NextList
import com.safemode.safekeepingforxc2.domain.whatsNext
import com.safemode.safekeepingforxc2.domain.whatsNextCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WhatsNextUiState(
    val chapter: StoryChapter = StoryChapter.ONE,
    /** Spoilers are hidden past [chapter], so changing it changes what is shown everywhere. */
    val hidesSpoilers: Boolean = false,
    val lists: List<NextList> = emptyList(),
    /** The sections the player has closed, by their key. */
    val closed: Set<String> = emptySet(),
    val isLoading: Boolean = true
) {
    val readyCount: Int get() = lists.sumOf { it.ready.size }
    val waitingCount: Int get() = lists.sumOf { it.waiting.size }
}

/** Everything unfinished that is open at the player's chapter, and what still waits for something else. */
class WhatsNextViewModel(
    reference: ReferenceRepository,
    private val checklist: ChecklistRepository,
    private val settings: SettingsRepository
) : ViewModel() {

    private val lists = reference.observeItems(whatsNextCategories.map { it.id }).map { whatsNextCategories.zip(it) }

    private val chapter = combine(settings.storyReached, settings.playChapter, ::Pair)

    val uiState = combine(
        lists,
        checklist.observeCheckedByCategory(),
        settings.contentFilter,
        chapter,
        settings.closedSections(WHATS_NEXT_ID)
    ) { lists, checked, filter, (reached, chosen), closed ->
        val now = StoryChapter.of(reached ?: chosen) ?: furthestTicked(lists.first().second, checked[Categories.story.id].orEmpty())
        val shown = lists.map { (category, items) -> category to items.filter { filter.includes(it.dlc, it.ng, it.sw2) } }
        WhatsNextUiState(
            chapter = now,
            hidesSpoilers = reached != null,
            lists = whatsNext(shown, now) { list, item -> item in checked[list].orEmpty() },
            closed = closed,
            isLoading = false
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WhatsNextUiState())

    /** Until a chapter is picked, the story steps ticked so far say how far the player is. */
    private fun furthestTicked(story: List<ReferenceItem>, ticked: Set<String>) =
        StoryChapter.of(story.filter { it.id in ticked }.maxOfOrNull { it.chapter ?: 1 }) ?: StoryChapter.ONE

    fun setChapter(chapter: StoryChapter) {
        val hidesSpoilers = uiState.value.hidesSpoilers
        viewModelScope.launch {
            if (hidesSpoilers) settings.setStoryReached(chapter)
            settings.setPlayChapter(chapter)
        }
    }

    fun setOpen(key: String, open: Boolean) {
        viewModelScope.launch { settings.setSectionsOpen(WHATS_NEXT_ID, listOf(key), open) }
    }

    fun setChecked(categoryId: String, itemId: String, checked: Boolean) {
        viewModelScope.launch { checklist.setChecked(categoryId, itemId, checked) }
    }

    companion object {
        /** What the closed sections are saved under. */
        private const val WHATS_NEXT_ID = "whats_next"

        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                WhatsNextViewModel(
                    app.container.referenceRepository,
                    app.container.checklistRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
