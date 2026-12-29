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

private const val BETWEEN_CLAUSES = "; "
private val BETWEEN_CONDITIONS = Regex("[,;] ")
private val CHAPTER_ONLY = Regex("Chapter \\d+|Main story completed")

/**
 * What is done while another entry is under way: a step of a longer quest, or a quest that a Merc Mission leads into. It
 * doesn't wait for the end of the other one, only for what that one waits for.
 */
private fun String.isDuringAnother() = startsWith("Part of") || startsWith("With ")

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
    unbarred?.prerequisites()?.map { if (it in links) it else it.copy(name = SPOILER_BAR) }
        ?: linksWhere { !it.isDuringAnother() }

/** The entries this one is done during. */
fun ReferenceItem.doneDuring(): List<EntryLink> =
    unbarred?.doneDuring() ?: linksWhere { it.isDuringAnother() }.filter { it.categoryId != Categories.rareBlades.id }

private fun ReferenceItem.linksWhere(clause: (String) -> Boolean): List<EntryLink> = facts
    .filter { it.first() in CONDITIONS || it.first() == BLADE }
    .flatMap { it.drop(1).joinToString(" ").split(BETWEEN_CLAUSES) }
    .filter(clause)
    .flatMap { text -> text.linkSpans(links).map { it.link } }
    .filter { it.categoryId in CHECKABLE }
    .distinct()

/**
 * The conditions no tick can settle, such as an affinity level or where to sleep. Names of [settled] entries go first,
 * as some have a comma in them. A bar can stand for something else too, so the real text says what is settled.
 */
private fun ReferenceItem.otherConditions(settled: Set<Pair<String, String>>): List<String> = facts
    .zip((unbarred ?: this).facts)
    .filter { (shown, _) -> shown.first() in CONDITIONS }
    .flatMap { (shown, real) ->
        fun List<String>.clauses() = drop(1).joinToString(" ").split(BETWEEN_CLAUSES)
        shown.clauses().zip(real.clauses())
    }
    .flatMap { (shown, real) ->
        val names = (unbarred ?: this).links.filter { (it.categoryId to it.itemId) in settled }.map { it.name }
        fun String.parts() = names.fold(this) { text, name -> text.replace(name, DONE) }.split(BETWEEN_CONDITIONS)
        if (shown.isDuringAnother()) listOf(shown) else shown.parts().zip(real.parts()).filterNot { (_, said) -> DONE in said }.map { it.first }
    }
    .filterNot { it.isBlank() || CHAPTER_ONLY.matches(it) }

private const val DONE = "\u0000"

/**
 * What a player in [chapter] can do. [isDone] says whether an entry is ticked. The story offers only its next step,
 * since the ones after it can't be done yet. An entry that opens partway through [chapter] waits for the step it comes
 * after. That step is behind the player in a later chapter, or once a step further on is ticked.
 */
fun whatsNext(
    lists: List<Pair<ChecklistCategory, List<ReferenceItem>>>,
    chapter: StoryChapter,
    isDone: (categoryId: String, itemId: String) -> Boolean
): List<NextList> {
    val byId = lists.flatMap { (category, items) -> items.map { (category.id to it.id) to it } }.toMap()

    val story = lists.firstOrNull { (category, _) -> category.id == Categories.story.id }?.second.orEmpty()
    val order = story.withIndex().associate { (index, step) -> step.id to index }
    val lastDone = story.indexOfLast { isDone(Categories.story.id, it.id) }

    fun ReferenceItem.storyStep(): List<EntryLink> {
        val index = after?.let(order::get) ?: return emptyList()
        val step = story[index]
        if (index <= lastDone || (step.chapter ?: 0) < chapter.number) return emptyList()
        return listOf(EntryLink(step.title, Categories.story.id, step.id))
    }

    /** What [this] waits for, along with what the unfinished entries it is done during still wait for. */
    fun ReferenceItem.allPrerequisites(seen: Set<EntryLink> = emptySet()): List<EntryLink> = storyStep() + prerequisites() +
        doneDuring().filterNot { it in seen || isDone(it.categoryId, it.itemId) }
            .flatMap { byId[it.categoryId to it.itemId]?.allPrerequisites(seen + it).orEmpty() }

    return lists.map { (category, items) -> nextList(category, items, chapter, isDone) { it.allPrerequisites() } }
}

private fun nextList(
    category: ChecklistCategory,
    items: List<ReferenceItem>,
    chapter: StoryChapter,
    isDone: (categoryId: String, itemId: String) -> Boolean,
    prerequisites: (ReferenceItem) -> List<EntryLink>
): NextList {
    val open = items.filter { it.hiddenUntil == null && !isDone(category.id, it.id) && it.opensIn(category.id) <= chapter.number }
    if (category.id == Categories.story.id) return NextList(category, open.take(1).map { ChecklistItem(it) }, emptyList())
    val (waiting, ready) = open.map { item ->
        val (done, missing) = prerequisites(item).partition { isDone(it.categoryId, it.itemId) }
        val note = if (missing.isNotEmpty()) {
            "Waiting for: " + missing.map { it.name }.distinct().joinToString(", ")
        } else {
            item.otherConditions(done.map { it.categoryId to it.itemId }.toSet()).takeIf { it.isNotEmpty() }?.joinToString(", ", prefix = "Check first: ")
        }
        missing.isNotEmpty() to ChecklistItem(item, matchReason = note)
    }.partition { it.first }
    return NextList(category, ready.map { it.second }, waiting.map { it.second })
}
