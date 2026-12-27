package com.safemode.safekeepingforxc2.domain

import com.safemode.safekeepingforxc2.data.reference.BladeChart
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.linkSpans

/** Something that needs items: a quest, a recipe or a node of an affinity chart. */
data class ItemNeed(
    val item: EntryLink,
    val count: Int,
    val source: String,
    /** The entry to open for it. */
    val sourceCategoryId: String,
    val sourceId: String
) {
    /** What a tick on the list is kept for. */
    val key: String get() = "$sourceCategoryId/$sourceId"
}

data class ShoppingEntry(
    /** List and id of the item, which is what "got it" is kept under. */
    val key: String,
    val link: EntryLink,
    val icon: String?,
    val total: Int,
    val needs: List<ItemNeed>,
    /** Where to get it, the best first: a label and what it says. */
    val from: List<Pair<String, String>>,
    val isGot: Boolean
)

private val ITEM_LISTS = setOf("collectibles", "treasures", "pouch_items", "accessories", "core_chips", "misc_items", "aux_cores", "poppi_parts")
    .flatMap { listOf(it, "torna_$it") }.toSet()

private val COUNT_BEFORE = Regex("(\\d+)x $")

/** What an item's entry says about getting it, the most dependable first. */
private val SOURCES = listOf("Collection points", "Shop", "Recipe", "Salvage", "Dropped by", "Merc Mission", "Noponstone Exchange", "Quest", "Quests")

/**
 * The items a line asks for, with how many. A line that takes any one of several is left out, as there is no saying
 * which the player will bring, and so is one that can be skipped.
 */
internal fun String.itemsNeeded(links: List<EntryLink>): List<Pair<EntryLink, Int>> {
    if (startsWith("Optional")) return emptyList()
    val spans = linkSpans(links).filter { it.link.categoryId in ITEM_LISTS }.distinctBy { it.link }
    if (spans.size > 1 && spans.zipWithNext().any { (a, b) -> " or " in substring(a.end, b.start) }) return emptyList()
    return spans.map { span ->
        span.link to (COUNT_BEFORE.find(substring(0, span.start))?.groupValues?.get(1)?.toInt() ?: 1)
    }
}

/** What a quest's objectives ask for. */
fun ReferenceItem.objectiveNeeds(categoryId: String): List<ItemNeed> =
    steps.flatMap { it.itemsNeeded(links) }.map { (item, count) -> ItemNeed(item, count, title, categoryId, id) }

/** What a recipe takes. */
fun ReferenceItem.recipeNeeds(categoryId: String): List<ItemNeed> = facts
    .filter { it.first() == "Needs" }
    .flatMap { it.drop(1).joinToString(" ").itemsNeeded(links) }
    .map { (item, count) -> ItemNeed(item, count, title, categoryId, id) }

/** What the locked nodes of a Blade's chart take. [counts] is how far each has got. */
fun BladeChart.nodeNeeds(blade: String, chartsId: String, unlocked: Set<String>, counts: Map<String, Int>): List<ItemNeed> =
    columns.flatMap { column ->
        column.nodes.flatMap { node ->
            val key = nodeId(column, node)
            if (key in unlocked) return@flatMap emptyList()
            node.requirement.orEmpty().itemsNeeded(node.links).map { (item, count) ->
                ItemNeed(item, (count - (counts[key] ?: 0)).coerceAtLeast(1), "$blade: ${column.name}", chartsId, id)
            }
        }
    }

/**
 * Adds up [needs] by item. [got] holds what the player said they have an item for, so it comes back when something new
 * asks for it. A number there is a count from before 1.12.3.
 */
fun shoppingList(needs: List<ItemNeed>, item: (EntryLink) -> ReferenceItem?, got: Map<String, Set<String>>): List<ShoppingEntry> = needs
    .groupBy { it.item.categoryId to it.item.itemId }
    .map { (_, group) ->
        val link = group.first().item
        val entry = item(link)
        val key = "${link.categoryId}/${link.itemId}"
        val total = group.sumOf { it.count }
        ShoppingEntry(
            key = key,
            link = link.copy(name = entry?.title ?: link.name),
            icon = entry?.icon,
            total = total,
            needs = group,
            from = entry?.let { found ->
                SOURCES.flatMap { label -> found.facts.filter { it.first() == label } }
                    .map { it.first() to it.drop(1).joinToString(" ") }
                    .ifEmpty { listOf("Found" to found.location).filter { it.second.isNotBlank() } }
            }.orEmpty(),
            isGot = got[key].orEmpty().let { ticked -> group.all { it.key in ticked } || ticked.any { (it.toIntOrNull() ?: 0) >= total } }
        )
    }
    .sortedWith(compareBy({ it.isGot }, { it.link.name }))
