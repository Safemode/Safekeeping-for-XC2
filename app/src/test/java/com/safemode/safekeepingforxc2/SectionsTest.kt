package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.SectionState
import com.safemode.safekeepingforxc2.domain.finished
import com.safemode.safekeepingforxc2.domain.sectionStates
import com.safemode.safekeepingforxc2.ui.screens.charts.chartState
import com.safemode.safekeepingforxc2.ui.screens.charts.unlocksFrom
import com.safemode.safekeepingforxc2.ui.util.FinishedSections
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionsTest {

    private data class Entry(val id: String, val section: String?, val done: Boolean)

    @Test
    fun `a section knows what is ticked in it and what is left`() {
        val states = listOf(Entry("a", "One", true), Entry("b", "Two", false), Entry("c", "One", false), Entry("d", null, true))
            .sectionStates(title = { it.section }, id = { it.id }, isChecked = { it.done })
        assertEquals(setOf("One", "Two"), states.keys)
        assertEquals(SectionState("One", listOf("a"), listOf("c")), states["One"])
        assertEquals("1 / 2", states.getValue("One").progress)
    }

    @Test
    fun `a finished section starts closed until it is opened`() {
        val states = listOf(Entry("a", "One", true), Entry("b", "Two", false), Entry("c", "Two", true), Entry("d", "Three", true))
            .sectionStates(title = { it.section }, id = { it.id }, isChecked = { it.done })
        assertEquals(listOf("One", "Three"), states.finished())
        val sections = FinishedSections(states.finished())
        sections.open(listOf("One", "Two"))
        assertEquals(setOf("Three"), sections.closed)
    }

    @Test
    fun `closed sections are kept for each list`() = runTest {
        val settings = SettingsRepository(FakeDataStore())
        assertEquals(emptySet<String>(), settings.closedSections("story").first())
        settings.setSectionsOpen("story", listOf("Chapter 1", "Chapter 2"), open = false)
        settings.setSectionsOpen("story", listOf("Chapter 1"), open = true)
        assertEquals(setOf("Chapter 2"), settings.closedSections("story").first())
        assertEquals(emptySet<String>(), settings.closedSections("uniques").first())
    }

    @Test
    fun `a node offers its skill and its ring, less what is unlocked`() = runBlocking {
        val reference = bundledReference()
        val chart = reference.bladeCharts().first { it.id == "bl_1001" }
        val blade = reference.blades().first { it.id == "bl_1001" }
        fun nodes(unlocked: Set<String>) = chartState(blade, chart, unlocked, emptyMap()).nodes
        val locked = nodes(emptySet())
        val column = locked.map { it.column }.first { column -> locked.count { it.column == column } == 5 }
        fun labels(ring: Int, unlocked: Set<String> = emptySet()) = nodes(unlocked)
            .let { all -> unlocksFrom(all.first { it.column == column && it.node.ring == ring }, all) }.map { it.label }

        assertEquals(listOf("Unlock whole skill", "Unlock whole ring"), labels(1))
        assertEquals(listOf("Unlock up to here", "Unlock whole skill", "Unlock whole ring"), labels(3))
        // At the end of the skill, up to here would be the whole of it.
        assertEquals(listOf("Unlock whole skill", "Unlock whole ring"), labels(5))
        assertTrue(labels(3, locked.map { it.id }.toSet()).isEmpty())

        val first = locked.first { it.column == column && it.node.ring == 1 }.id
        val upTo = nodes(setOf(first)).let { all -> unlocksFrom(all.first { it.column == column && it.node.ring == 3 }, all) }.first()
        assertEquals(2, upTo.nodeIds.size)
    }
}
