package com.safemode.safekeepingforxc2.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.ProgressCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The overall progress shown on each drawer group's header. Lives beside the drawer rather than in
 * any one screen's ViewModel, since the drawer outlives every screen it opens.
 */
class DrawerViewModel(
    checklistRepository: ChecklistRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    /**
     * Group id to its summed count. Empty until the first counts arrive, which hides the numbers,
     * and a group with nothing to tick has no entry at all.
     */
    val groupProgress: StateFlow<Map<String, ProgressCount>> =
        checklistRepository.observeProgress(trackedDestinations.map { it.route })
            .map { counts -> sumByGroup(trackedDestinations.map { it.route }.zip(counts).toMap()) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * Whether the top bar shows a screen's help button. Read here because this is the ViewModel the
     * app scaffold already owns, and the top bar lives in the scaffold.
     */
    val showHelp: StateFlow<Boolean> =
        settingsRepository.showHelp.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Whether the top bar shows the map button. Off until that is read, so it never shows for a moment only to go. */
    val showMap: StateFlow<Boolean> =
        settingsRepository.showMap.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** The map each game was last looked at on, for the map button. */
    val lastMaps: StateFlow<Map<Campaign, String?>> =
        combine(Campaign.entries.map { settingsRepository.lastMap(it.mapsId) }) { Campaign.entries.zip(it).toMap() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** How far the player is, or null while story spoilers aren't hidden. */
    val storyReached: StateFlow<StoryChapter?> = settingsRepository.storyReached
        .map { StoryChapter.of(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setStoryReached(chapter: StoryChapter) {
        viewModelScope.launch { settingsRepository.setStoryReached(chapter) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                DrawerViewModel(app.container.checklistRepository, app.container.settingsRepository)
            }
        }
    }
}

/** Adds up each drawer group's screens from the count of every tracked route. */
internal fun sumByGroup(byRoute: Map<String, ProgressCount>): Map<String, ProgressCount> =
    drawerLayout.filterIsInstance<DrawerEntry.Group>().mapNotNull { group ->
        group.destinations.mapNotNull { byRoute[it.route] }
            .takeIf { it.isNotEmpty() }
            ?.let { counts -> group.id to counts.reduce(ProgressCount::plus) }
    }.toMap()
