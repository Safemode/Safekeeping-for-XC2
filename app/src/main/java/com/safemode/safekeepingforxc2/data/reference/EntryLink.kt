package com.safemode.safekeepingforxc2.data.reference

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** A name in an entry's text that has an entry of its own, such as an item a quest asks for. */
@JsonClass(generateAdapter = true)
data class EntryLink(
    /** The name exactly as the text has it. */
    @Json(name = "n") val name: String,
    @Json(name = "c") val categoryId: String,
    @Json(name = "i") val itemId: String
)

/** Where a link's name stands in a text. [end] is exclusive. */
data class LinkSpan(val start: Int, val end: Int, val link: EntryLink)

/**
 * Finds the names of [links] in this text, in reading order. Only whole words count, and where two
 * names overlap the longer one wins, so "Rare Core Crystal" is never read as "Core Crystal".
 */
fun String.linkSpans(links: List<EntryLink>): List<LinkSpan> {
    val found = mutableListOf<LinkSpan>()
    links.sortedByDescending { it.name.length }.forEach { link ->
        var start = indexOf(link.name)
        while (start >= 0 && link.name.isNotEmpty()) {
            val end = start + link.name.length
            val wholeWord = getOrNull(start - 1)?.isLetterOrDigit() != true && getOrNull(end)?.isLetterOrDigit() != true
            if (wholeWord && found.none { start < it.end && it.start < end }) found += LinkSpan(start, end, link)
            start = indexOf(link.name, end)
        }
    }
    return found.sortedBy { it.start }
}
