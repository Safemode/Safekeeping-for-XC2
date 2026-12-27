package com.safemode.safekeepingforxc2.domain

/**
 * One section of a list and what is ticked in it. Counts all of it, whatever a search, hidden found entries or
 * a closed section leave on screen.
 */
data class SectionState(val title: String, val checkedIds: List<String>, val uncheckedIds: List<String>) {
    val total: Int get() = checkedIds.size + uncheckedIds.size
    val progress: String get() = "${checkedIds.size} / $total"
}

/** The sections of a list by title. Entries without one belong to none. */
fun <T> List<T>.sectionStates(
    title: (T) -> String?,
    id: (T) -> String,
    isChecked: (T) -> Boolean
): Map<String, SectionState> = groupBy(title).mapNotNull { (name, entries) ->
    if (name == null) return@mapNotNull null
    val (checked, unchecked) = entries.partition(isChecked)
    name to SectionState(name, checked.map(id), unchecked.map(id))
}.toMap()
