package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.domain.SectionState
import com.safemode.safekeepingforxc2.ui.screens.checklist.ChecklistUiState
import com.safemode.safekeepingforxc2.ui.screens.checklist.nextSection
import com.safemode.safekeepingforxc2.ui.screens.checklist.sectionPart
import com.safemode.safekeepingforxc2.ui.screens.checklist.withOpenParts
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a walkthrough opens. */
class WalkthroughTest {

    /** Sections by title, with how many of their two entries are ticked. */
    private fun walkthrough(vararg ticked: Pair<String, Int>) = ChecklistUiState(
        sections = ticked.associate { (title, count) ->
            val ids = listOf("$title-1", "$title-2")
            title to SectionState(title, ids.take(count), ids.drop(count))
        },
        isLoading = false
    )

    @Test
    fun `it picks up at the first section with something left`() {
        assertEquals("One", walkthrough("One" to 0, "Two" to 0).nextSection())
        assertEquals("One", walkthrough("One" to 1, "Two" to 2).nextSection())
        assertEquals("Two", walkthrough("One" to 2, "Two" to 0, "Three" to 0).nextSection())
        assertNull(walkthrough("One" to 2, "Two" to 2).nextSection())
    }

    @Test
    fun `every other section is closed`() {
        val state = walkthrough("Chapter 1: Encounters" to 2, "Chapter 2: Aptitude" to 0, "Chapter 3: Our Own War" to 0)
        assertEquals(setOf("Chapter 1: Encounters", "Chapter 3: Our Own War"), state.withOpenParts(listOf("Chapter 2")).closedSections)
        assertEquals(state.sections.keys, state.withOpenParts(emptyList()).closedSections)
        assertTrue("nothing shows until it is known what is open", state.withOpenParts(null).isLoading)
    }

    @Test
    fun `an open chapter stays open when its name is uncovered`() = runBlocking {
        val reached = MutableStateFlow<Int?>(null)
        val reference = ReferenceRepository(readAsset = { File("src/main/assets/data/$it.json").readText() }, storyReached = reached)
        suspend fun parts(id: String) = reference.observeItems(id).first().mapNotNull { it.section }.distinct().map(::sectionPart)
        val walkthroughs = Categories.all.filter { it.isWalkthrough }.map { it.id }
        assertEquals(listOf("story", "torna_story"), walkthroughs)
        walkthroughs.forEach { id ->
            reached.value = null
            val all = parts(id)
            assertEquals("$id: each section has its own", all.distinct(), all)
            (1..10).forEach { chapter ->
                reached.value = chapter
                assertEquals("$id at chapter $chapter", all, parts(id))
            }
        }
    }
}
