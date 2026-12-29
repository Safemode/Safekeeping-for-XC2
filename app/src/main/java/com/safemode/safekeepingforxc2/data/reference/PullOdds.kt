package com.safemode.safekeepingforxc2.data.reference

import com.squareup.moshi.JsonClass

/** The hidden groups a save file can be in. */
const val SAVE_GROUPS = 5

/** A rare Blade that any Core Crystal can give, with its odds in percent in each of the five save groups. */
@JsonClass(generateAdapter = true)
data class PullBlade(
    val id: String,
    val odds: List<Double>,
    /** Its odds in the Switch 2 Edition, when they differ. The same in every group. */
    val sw2: Double? = null,
    /** Only once the story has been finished. These have the same odds in every group. */
    val later: Boolean = false
)

/** What the generator's `pull_odds.py` works out about the five save groups. */
@JsonClass(generateAdapter = true)
data class PullOdds(
    val blades: List<PullBlade>,
    /** The ids of each group's pity Blades. */
    val pity: List<List<String>>,
    /**
     * For each group, then for each number of Blades found starting at one: how often each Blade is among them.
     * Covers the Blades that aren't [PullBlade.later], in the order of [blades].
     */
    val found: List<List<List<Double>>>
)
