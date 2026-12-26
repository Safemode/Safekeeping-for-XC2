package com.safemode.safekeepingforxc2.ui.screens.checklist

import com.safemode.safekeepingforxc2.data.reference.ChecklistCategory
import com.safemode.safekeepingforxc2.data.reference.ListOrder
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.ui.components.SortOption

/**
 * How a checklist orders itself. A switch on the list rather than an app-wide preference, and
 * remembered per list, because which question you are asking of a list doesn't change just because
 * you left the screen.
 */
enum class ChecklistSort(
    override val label: String,
    override val description: String,
    /** What a list has to support for this to be offered. Null is offered everywhere. */
    private val needs: ListOrder?
) : SortOption {
    GROUPED("Grouped", "In the list's own groups", null),
    CHAPTER("Chapter", "Earliest in the story first", ListOrder.CHAPTER),
    LEVEL("Level", "Lowest level first", ListOrder.LEVEL),
    NAME("A-Z", "By name", ListOrder.NAME);

    companion object {
        /** Story order wherever the entries have a chapter, since that is the order they are played in. */
        fun defaultFor(category: ChecklistCategory): ChecklistSort =
            if (ListOrder.CHAPTER in category.sorts) CHAPTER else GROUPED

        fun optionsFor(category: ChecklistCategory): List<ChecklistSort> =
            entries.filter { it.needs == null || it.needs in category.sorts }

        /**
         * Resolves what was saved. Stored by name so reordering this enum can't change what an
         * existing install reads, and anything the list doesn't offer falls back to its default.
         */
        fun fromStored(name: String?, category: ChecklistCategory): ChecklistSort =
            optionsFor(category).firstOrNull { it.name == name } ?: defaultFor(category)
    }
}

/**
 * Every order reuses the section headers: by chapter, the chapter becomes the header and the group
 * the item came from moves onto the row as a badge. The sorts are stable, so ties keep the order
 * the list is written in, which is the order it reads best in.
 */
internal fun List<ChecklistItem>.inOrder(sort: ChecklistSort): List<ChecklistItem> = when (sort) {
    ChecklistSort.GROUPED -> this
    ChecklistSort.CHAPTER -> sortedBy { it.reference.chapter ?: Int.MAX_VALUE }.map {
        it.copy(
            section = StoryChapter.of(it.reference.chapter)?.label ?: StoryChapter.UNKNOWN_LABEL,
            tag = it.tag ?: it.section
        )
    }

    ChecklistSort.LEVEL -> sortedBy { it.reference.level ?: Int.MAX_VALUE }.map {
        it.copy(section = levelBand(it.reference.level), tag = it.tag ?: it.section)
    }

    // Leading quotes and symbols are skipped, so "Apple" files under A whether or not it is quoted.
    ChecklistSort.NAME -> map { it to it.title.foldForSearch().dropWhile { char -> !char.isLetterOrDigit() } }
        .sortedBy { (_, name) -> name }
        .map { (item, name) ->
            val initial = name.firstOrNull()
            item.copy(
                section = if (initial?.isLetter() == true) initial.uppercase() else "0-9",
                tag = item.tag ?: item.section
            )
        }
}

/** "Lv. 1-10", "Lv. 11-20" and so on. */
internal fun levelBand(level: Int?): String {
    if (level == null) return "Level not listed"
    val start = (level.coerceAtLeast(1) - 1) / 10 * 10 + 1
    return "Lv. $start-${start + 9}"
}
