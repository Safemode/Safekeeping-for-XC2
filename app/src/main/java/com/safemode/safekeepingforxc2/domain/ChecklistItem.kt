package com.safemode.safekeepingforxc2.domain

import com.safemode.safekeepingforxc2.data.reference.ReferenceItem

/**
 * A bundled entry merged with the player's progress - what the UI actually renders.
 *
 * [section] and [tag] start as the entry's own and change with the order: by chapter, the chapter
 * becomes the section and the entry's own group moves to the badge.
 */
data class ChecklistItem(
    val reference: ReferenceItem,
    val isChecked: Boolean = false,
    /** Starred, so it also appears in Favorites. Independent of [isChecked]. */
    val isFavorite: Boolean = false,
    val section: String? = reference.section,
    val tag: String? = reference.tag,
    /** Why a search found it, when that isn't visible on the row. */
    val matchReason: String? = null
) {
    val id: String get() = reference.id
    val title: String get() = reference.title
}
