package com.safemode.safekeepingforxc2.data.reference

/**
 * A list in the app. Only what the drawer and the screens need up front lives here; the entries are
 * read from `assets/data/<id>.json` when something asks for them.
 *
 * [id] names the asset, the screen's route and the progress rows in the database, so it must never
 * change once released.
 */
data class ChecklistCategory(
    val id: String,
    val label: String,
    /** False for a lookup list, which has nothing to tick. */
    val trackProgress: Boolean = true,
    /** Shown behind the help button. */
    val note: String? = null,
    /** Orders offered besides the list's own groups. */
    val sorts: Set<ListOrder> = emptySet(),
    /** The heading over an entry's steps in its details, such as "Objectives". */
    val stepsLabel: String? = null,
    /** True when the steps are done in order, which numbers them. */
    val stepsOrdered: Boolean = false,
    /** True when the whole list needs the Expansion Pass, so its rows don't each need to say so. */
    val expansionOnly: Boolean = false,
    /** True for a list played from top to bottom. It opens at the first section with something left, the others closed. */
    val isWalkthrough: Boolean = false
)

/** The extra ways a list can be ordered. */
enum class ListOrder { CHAPTER, LEVEL, NAME }
