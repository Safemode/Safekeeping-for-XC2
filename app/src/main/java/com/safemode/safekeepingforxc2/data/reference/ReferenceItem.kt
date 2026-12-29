package com.safemode.safekeepingforxc2.data.reference

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.text.Normalizer
import java.util.Locale

/**
 * One entry in a bundled list. Read from JSON under `assets/data`, which leaves out any field that
 * has nothing to say, so every default here means "nothing to show".
 *
 * [id] is a database key: the player's tick and star are stored under it, so it must never change
 * once released. See `FrozenIdsTest`.
 */
@JsonClass(generateAdapter = true)
data class ReferenceItem(
    val id: String,
    val title: String,
    /** Where to find it, or the one line that matters most when there is no place. */
    val location: String = "",
    val detail: String = "",
    /** The header the entry sits under, in the list's own order. */
    val section: String? = null,
    /** A short badge beside the title, such as "Boss" or "Rare". */
    val tag: String? = null,
    /** Label and value pairs for the expanded panel. */
    val facts: List<List<String>> = emptyList(),
    /** Ordered lines for the expanded panel: quest objectives, shop stock, weapon tables. */
    val steps: List<String> = emptyList(),
    /** A [StoryChapter] number. */
    val chapter: Int? = null,
    /** The id of the story step that has to be done first, when it opens partway through its chapter. */
    val after: String? = null,
    val level: Int? = null,
    /** Needs the Expansion Pass. */
    val dlc: Boolean = false,
    /** Needs New Game Plus. */
    val ng: Boolean = false,
    /** Only in the Nintendo Switch 2 Edition. */
    val sw2: Boolean = false,
    /** A rare Blade whose affinity chart can be opened from here. */
    val chart: Boolean = false,
    /** What the entry names that has an entry of its own. */
    val links: List<EntryLink> = emptyList(),
    /** The maps it can be found on. */
    val maps: List<MapSpot> = emptyList(),
    /** The id of a game icon that says what kind of thing it is. */
    val icon: String? = null,
    /** The chapter a hidden entry waits for. Set by [SpoilerGuard], never in the data. */
    @Json(ignore = true) val hiddenUntil: Int? = null,
    /** The entry without its bars, to work out when it opens. Never shown. Set by [SpoilerGuard] when it put any in. */
    @Json(ignore = true) val unbarred: ReferenceItem? = null
) {
    /** Everything a search looks at, folded once so typing doesn't redo it for every entry. */
    val searchText: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        buildString {
            append(title).append('\n').append(location).append('\n').append(detail)
            section?.let { append('\n').append(it) }
            tag?.let { append('\n').append(it) }
            facts.forEach { fact -> append('\n').append(fact.joinToString(" ")) }
            steps.forEach { append('\n').append(it) }
        }.foldForSearch()
    }

    /** True when every word of an already folded query appears somewhere in the entry. */
    fun matches(foldedQuery: String): Boolean =
        searchText.hasWords(foldedQuery)

    /**
     * The hidden line a search matched on, or null when the match is already plain from the row. A
     * long value is cut down to the parts that matched: "Dropped by: Territorial Rotbart (Lv. 81)".
     */
    fun matchReason(foldedQuery: String): String? {
        val words = foldedQuery.split(' ').filter { it.isNotEmpty() }
        val visible = "$title\n$location\n$detail\n${section.orEmpty()}\n${tag.orEmpty()}".foldForSearch()
        val missing = words.filter { it !in visible }
        if (missing.isEmpty()) return null
        fact@ for (fact in facts) {
            val label = fact.first()
            val value = fact.drop(1).joinToString(" ")
            if (missing.none { it in "$label $value".foldForSearch() }) continue@fact
            val parts = value.split(LIST_COMMA).filter { part -> part.foldForSearch().let { p -> missing.any { it in p } } }
            return if (parts.isEmpty()) "$label: $value" else "$label: ${parts.take(3).joinToString(", ")}"
        }
        return steps.firstOrNull { step -> step.foldForSearch().let { s -> missing.any { it in s } } }
    }

    val hasDetails: Boolean get() = facts.isNotEmpty() || steps.isNotEmpty() || chart || links.isNotEmpty() || maps.isNotEmpty()

    /** Links whose names the expanded panel doesn't show, so it has to offer them on their own. */
    val linksOutsidePanel: List<EntryLink> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val shown = (facts.map { it.drop(1).joinToString(" ") } + steps).flatMap { it.linkSpans(links) }
        links - shown.map { it.link }.toSet()
    }
}

/** A comma between entries, not one inside brackets as in "Rip Volff (Lv. 20, Uraya)". */
private val LIST_COMMA = Regex(", (?![^(]*\\))")

private val COMBINING_MARKS = Regex("\\p{Mn}+")

/**
 * Lower case with accents removed, so "morag" finds Mòrag. Applied to both sides of every search.
 */
fun String.foldForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .replace('\u2019', '\'')
        .lowercase(Locale.ROOT)
        .trim()

/** True when this already folded text holds every word of a folded query, in any order. */
fun String.hasWords(foldedQuery: String): Boolean = foldedQuery.split(' ').all { it in this }
