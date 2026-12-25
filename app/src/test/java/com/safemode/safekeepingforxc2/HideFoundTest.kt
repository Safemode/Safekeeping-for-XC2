package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.domain.hidingFound
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * "Hide found" takes found entries out of view without touching what is counted, keeps in view the
 * ones the player is still working with, and says how many it held back.
 */
class HideFoundTest {

    private data class Entry(val id: String, val found: Boolean)

    private val entries = listOf(
        Entry("a", found = true),
        Entry("b", found = false),
        Entry("c", found = true),
        Entry("d", found = false)
    )

    private fun List<Entry>.hiding(hide: Boolean, kept: Set<String> = emptySet()) =
        hidingFound(hide, kept, id = { it.id }, isFound = { it.found })

    @Test
    fun `with hiding off everything shows and nothing is held back`() {
        val result = entries.hiding(hide = false)
        assertEquals(entries, result.shown)
        assertEquals(0, result.hiddenCount)
    }

    @Test
    fun `with hiding on found entries drop out and are counted`() {
        val result = entries.hiding(hide = true)
        assertEquals(listOf("b", "d"), result.shown.map { it.id })
        assertEquals(2, result.hiddenCount)
    }

    @Test
    fun `a kept entry stays in view although found, in its place`() {
        val result = entries.hiding(hide = true, kept = setOf("c"))
        assertEquals(listOf("b", "c", "d"), result.shown.map { it.id })
        assertEquals(1, result.hiddenCount)
    }

    @Test
    fun `keeping an unfound entry changes nothing`() {
        val result = entries.hiding(hide = true, kept = setOf("b"))
        assertEquals(listOf("b", "d"), result.shown.map { it.id })
        assertEquals(2, result.hiddenCount)
    }
}
