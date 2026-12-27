package com.safemode.safekeepingforxc2.ui.screens.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforxc2.Xc2Application
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ChecklistCategory
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ContentFilter
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** An entry shown in the sheet. */
data class SheetEntry(
    val category: ChecklistCategory,
    val item: ReferenceItem,
    /** False when Settings keeps the entry out of its list, so there is nothing to open there. */
    val isInList: Boolean,
    /** What holds for the spot on a map it was opened from. */
    val spot: SpotNote? = null
)

/** Lines about one spot on a map, and what they name. */
data class SpotNote(val lines: List<String>, val links: List<EntryLink>)

/** The entries opened one from another, oldest first. The sheet shows the last and is shut while there is none. */
class EntrySheetViewModel(
    private val reference: ReferenceRepository,
    private val contentFilter: Flow<ContentFilter>,
    private val checklist: ChecklistRepository
) : ViewModel() {

    private val _trail = MutableStateFlow<List<SheetEntry>>(emptyList())
    val trail: StateFlow<List<SheetEntry>> = _trail.asStateFlow()

    /** Whether the entry shown is ticked off. Null for one that has nothing to tick, or while there is none. */
    val isDone: StateFlow<Boolean?> = combine(_trail, checklist.observeCheckedByCategory()) { trail, checked ->
        trail.lastOrNull()?.takeIf { it.category.trackProgress }?.let { it.item.id in checked[it.category.id].orEmpty() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setDone(entry: SheetEntry, done: Boolean) {
        viewModelScope.launch { checklist.setChecked(entry.category.id, entry.item.id, done) }
    }

    fun open(link: EntryLink, spot: SpotNote? = null) {
        viewModelScope.launch {
            val category = Categories.byId(link.categoryId) ?: return@launch
            val item = reference.observeItems(category.id).first().firstOrNull { it.id == link.itemId } ?: return@launch
            val filter = contentFilter.first()
            val entry = SheetEntry(category, item, isInList = filter.includes(item.dlc, item.ng, item.sw2), spot = spot)
            // A double tap opens it once.
            _trail.update { if (it.lastOrNull()?.item == item) it else it + entry }
        }
    }

    /** Returns to the entry this one was opened from. */
    fun back() = _trail.update { it.dropLast(1) }

    fun close() {
        _trail.value = emptyList()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Xc2Application
                EntrySheetViewModel(app.container.referenceRepository, app.container.settingsRepository.contentFilter, app.container.checklistRepository)
            }
        }
    }
}
