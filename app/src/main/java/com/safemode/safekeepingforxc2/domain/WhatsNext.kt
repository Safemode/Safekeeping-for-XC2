package com.safemode.safekeepingforxc2.domain

import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ChecklistCategory
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.SPOILER_BAR
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.reference.linkSpans

/** The unfinished entries of one list, sorted by whether anything still stands in the way. */
data class NextList(
    val category: ChecklistCategory,
    val ready: List<ChecklistItem>,
    /** Open at this chapter, but something else has to be finished first. */
    val waiting: List<ChecklistItem>
)

/** The lists that are done as the story goes, in the order they are shown. */
val whatsNextCategories: List<ChecklistCategory> = with(Categories) {
    listOf(
        story, sideQuests, bladeQuests, expansionQuests, heartToHearts, mercMissions,
        uniqueMonsters, secretAreas, hiddenCollectibles
    )
}

/** The chapter the story first reaches each region in, for the entries that only say where they are. */
private val REGIONS = mapOf(
    "Argentum Trade Guild" to 1,
    "Gormott Province" to 2,
    "Kingdom of Uraya" to 3,
    "Empire of Mor Ardain" to 4,
    "Leftherian Archipelago" to 5,
    "Indoline Praetorium" to 5,
    "Temperantia" to 5,
    "Kingdom of Tantal" to 6,
    "Spirit Crucible Elpys" to 7,
    "Cliffs of Morytha" to 7,
    "Land of Morytha" to 8,
    "World Tree" to 8,
    "First Low Orbit Station" to 10
)

/** Merc Missions start with "Vandham's Last Wish". */
private const val MERCS_FROM = 4

/** The facts that say what has to come first. */
private val CONDITIONS = setOf("Requires", "Before it appears", "Unlocked by")
private const val BLADE = "Blade"

/** What can be ticked and so be told to be finished. */
private val CHECKABLE = with(Categories) {
    setOf(sideQuests, bladeQuests, expansionQuests, heartToHearts, mercMissions, rareBlades).map { it.id }.toSet()
}

private val BETWEEN_CONDITIONS = Regex("[,;] ")
private val CHAPTER_ONLY = Regex("Chapter \\d+|Main story completed")

/** A step of a longer quest is played while that quest is under way, so it doesn't wait for its end. */
private fun String.isPartOfAnother() = startsWith("Part of") || startsWith("Prerequisite to")

/** The first chapter an entry can be done in. A barred place would say nothing, so it goes by the real one. */
fun ReferenceItem.opensIn(categoryId: String): Int {
    if (unbarred != null) return unbarred.opensIn(categoryId)
    val region = REGIONS[section] ?: REGIONS.entries.firstOrNull { it.key in location }?.value ?: 1
    val fromPlace = if (categoryId == Categories.mercMissions.id) maxOf(region, MERCS_FROM) else region
    return chapter ?: fromPlace
}

/**
 * The entries that have to be finished first, as far as they can be ticked anywhere. One whose name is still a spoiler
 * is among them, with a bar for a name.
 */
fun ReferenceItem.prerequisites(): List<EntryLink> =
    unbarred?.prerequisites()?.map { if (it in links) it else it.copy(name = SPOILER_BAR) } ?: ownPrerequisites()

private fun ReferenceItem.ownPrerequisites(): List<EntryLink> = facts
    .filter { it.first() in CONDITIONS || it.first() == BLADE }
    .map { it.drop(1).joinToString(" ") }
    .filterNot { it.isPartOfAnother() }
    .flatMap { value -> value.linkSpans(links).map { it.link } }
    .filter { it.categoryId in CHECKABLE }
    .distinct()

/**
 * The conditions no tick can settle, such as an affinity level or where to sleep. Names of [settled] entries go first,
 * as some have a comma in them. A bar can stand for something else too, so the real text says what is settled.
 */
private fun ReferenceItem.otherConditions(settled: Set<Pair<String, String>>): List<String> = facts
    .zip((unbarred ?: this).facts)
    .filter { (shown, _) -> shown.first() in CONDITIONS }
    .map { (shown, real) -> shown.drop(1).joinToString(" ") to real.drop(1).joinToString(" ") }
    .flatMap { (shown, real) ->
        val names = (unbarred ?: this).links.filter { (it.categoryId to it.itemId) in settled }.map { it.name }
        fun String.parts() = names.fold(this) { text, name -> text.replace(name, DONE) }.split(BETWEEN_CONDITIONS)
        if (shown.isPartOfAnother()) listOf(shown) else shown.parts().zip(real.parts()).filterNot { (_, said) -> DONE in said }.map { it.first }
    }
    .filterNot { it.isBlank() || CHAPTER_ONLY.matches(it) }

private const val DONE = "\u0000"

/**
 * What a player in [chapter] can do. [isDone] says whether an entry is ticked. The story offers only its next step,
 * since the ones after it can't be done yet.
 */
fun whatsNext(
    lists: List<Pair<ChecklistCategory, List<ReferenceItem>>>,
    chapter: StoryChapter,
    isDone: (categoryId: String, itemId: String) -> Boolean
): List<NextList> = lists.map { (category, items) ->
    val open = items.filter { it.hiddenUntil == null && !isDone(category.id, it.id) && it.opensIn(category.id) <= chapter.number }
    if (category.id == Categories.story.id) return@map NextList(category, open.take(1).map { ChecklistItem(it) }, emptyList())
    val (waiting, ready) = open.map { item ->
        val (done, missing) = item.prerequisites().partition { isDone(it.categoryId, it.itemId) }
        val note = if (missing.isNotEmpty()) {
            "Waiting for: " + missing.map { it.name }.distinct().joinToString(", ")
        } else {
            item.otherConditions(done.map { it.categoryId to it.itemId }.toSet()).takeIf { it.isNotEmpty() }?.joinToString(", ", prefix = "Check first: ")
        }
        missing.isNotEmpty() to ChecklistItem(item, matchReason = note)
    }.partition { it.first }
    NextList(category, ready.map { it.second }, waiting.map { it.second })
}
