package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.SPOILER_BAR
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.repository.ContentFilter
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.NextList
import com.safemode.safekeepingforxc2.domain.opensIn
import com.safemode.safekeepingforxc2.domain.prerequisites
import com.safemode.safekeepingforxc2.domain.whatsNext
import com.safemode.safekeepingforxc2.domain.whatsNextCategories
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNextTest {
    private val reference = bundledReference()
    private val lists = runBlocking { whatsNextCategories.map { it to reference.items(it.id) } }

    private fun at(chapter: StoryChapter, done: Set<String> = emptySet()): Map<String, NextList> =
        whatsNext(lists, chapter) { list, item -> "$list/$item" in done }.associateBy { it.category.id }

    private fun id(list: String, title: String) =
        list + "/" + lists.first { it.first.id == list }.second.first { it.title == title }.id

    @Test
    fun `nothing from a later chapter is offered`() {
        StoryChapter.entries.forEach { chapter ->
            at(chapter).forEach { (list, next) ->
                assertTrue((next.ready + next.waiting).all { it.reference.opensIn(list) <= chapter.number })
            }
        }
        val first = at(StoryChapter.ONE)
        assertEquals(listOf("Big Job Preparations", "Better Late Than Never", "Cargo Escort", "Hide and Seek"), first.getValue("quests_side").ready.map { it.title })
        assertTrue(first.getValue("merc_missions").let { it.ready.isEmpty() && it.waiting.isEmpty() })
        assertTrue(first.getValue("uniques").ready.isEmpty())
    }

    @Test
    fun `the story offers its next step only`() {
        assertEquals(1, at(StoryChapter.SIX).getValue("story").ready.size)
        val chapterOne = lists.first().second.filter { it.chapter == 1 }.map { "story/${it.id}" }.toSet()
        assertTrue(at(StoryChapter.ONE, chapterOne).getValue("story").ready.isEmpty())
    }

    @Test
    fun `an entry waits until what it needs is ticked`() {
        val chapter = StoryChapter.TEN
        val mission = "We Need To Talk!"
        val waiting = at(chapter).getValue("merc_missions").waiting
        assertTrue(waiting.isNotEmpty() && waiting.all { it.matchReason.orEmpty().startsWith("Waiting for: ") })

        val quest = lists.first { it.first.id == "quests_blade" }.second.first { quest -> quest.facts.any { mission in it[1] && it[0] == "Requires" } }
        assertTrue(quest.title in at(chapter).getValue("quests_blade").waiting.map { it.title })
        val done = quest.links.filter { it.categoryId in listOf("rare_blades", "merc_missions", "heart_to_hearts") }
            .map { "${it.categoryId}/${it.itemId}" }.toSet() + id("merc_missions", mission)
        val ready = at(chapter, done).getValue("quests_blade").ready.first { it.title == quest.title }
        assertEquals("Check first: Lv. 5 Affinity", ready.matchReason)
    }

    /** Praxis, Theory and Vess join at the end of a quest of their own, so it can't wait for them. */
    @Test
    fun `a quest doesn't wait for the Blade it gives`() {
        val quests = lists.first { it.first.id == "quests_blade" }.second
        val given = runBlocking { reference.items("rare_blades") }.mapNotNull { blade ->
            quests.firstOrNull { blade.location == "Quest \"${it.title}\"" }?.let { it to blade }
        }
        assertEquals(setOf("Praxis", "Theory", "Vess"), given.map { it.second.title }.toSet())
        given.forEach { (quest, blade) -> assertTrue(quest.title, quest.prerequisites().none { it.itemId == blade.id }) }

        val ready = at(StoryChapter.FOUR).getValue("quests_blade").ready.first { it.title == "Tranquility" }
        assertEquals("Check first: Daytime only", ready.matchReason)
        val theory = at(StoryChapter.SEVEN).getValue("quests_blade").waiting.first { it.title == "Blade-Sharp Memory" }
        assertEquals(setOf("Crystal Clear", "Praxis"), theory.reference.prerequisites().map { it.name }.toSet())
    }

    /** They are played on the way through the longer quest, so they can't wait for its end. */
    @Test
    fun `parts of a longer quest don't wait for it`() {
        val parts = at(StoryChapter.TEN).getValue("quests_side").ready.filter { it.matchReason.orEmpty().startsWith("Check first: Part of") }
        assertTrue(parts.size > 10)
    }

    /** Every place has to be known, or its entries would be offered from the start. */
    @Test
    fun `every region has a chapter`() {
        val early = listOf("uniques", "secret_areas", "heart_to_hearts", "hidden").flatMap { list ->
            lists.first { it.first.id == list }.second.filter { it.opensIn(list) == 1 && "Argentum" !in it.section.orEmpty() + it.location }
        }
        assertEquals(emptyList<String>(), early.map { "${it.title}: ${it.section}" })
    }

    /** Bars cover places and names, and neither may change what is open or what an entry waits for. */
    @Test
    fun `hiding spoilers doesn't change what is open`() = runBlocking {
        val ticked = setOf("rare_blades/" + reference.items("rare_blades").first { it.title == "Akhos" }.id)
        StoryChapter.entries.forEach { chapter ->
            val guarded = bundledReference(chapter.number)
            val barred = whatsNextCategories.zip(guarded.observeItems(whatsNextCategories.map { it.id }).first())
            listOf(emptySet(), ticked).forEach { done ->
                val shown = whatsNext(barred, chapter) { list, item -> "$list/$item" in done }
                assertEquals(chapter.label, at(chapter, done).values.map { it.ids() }, shown.map { it.ids() })
                if (chapter < StoryChapter.TEN) {
                    val notes = shown.flatMap { it.ready + it.waiting }.mapNotNull { it.matchReason }
                    listOf("Akhos", "Mikhail", "Patroka").forEach { name -> assertTrue(name, notes.none { name in it }) }
                }
            }
        }
        val five = whatsNextCategories.zip(bundledReference(5).observeItems(whatsNextCategories.map { it.id }).first())
        val waiting = whatsNext(five, StoryChapter.FIVE) { _, _ -> false }.flatMap { it.waiting }.map { it.matchReason }
        assertTrue("Waiting for: $SPOILER_BAR" in waiting)
    }

    private fun NextList.ids() = Triple(category.id, ready.map { it.id }, waiting.map { it.id })

    /** It could never be ticked, so the entry would wait for good and its list never be finished. */
    @Test
    fun `nothing needs an entry of content that is turned off`() {
        val flags = (whatsNextCategories.map { it.id } + "rare_blades").flatMap { list ->
            runBlocking { reference.items(list) }.map { (list to it.id) to it }
        }.toMap()
        listOf(ContentFilter(expansionPass = false), ContentFilter(newGamePlus = false), ContentFilter(switch2 = false)).forEach { filter ->
            fun isOn(item: ReferenceItem) = filter.includes(item.dlc, item.ng, item.sw2)
            val stuck = lists.flatMap { it.second }.filter(::isOn)
                .filter { item -> item.prerequisites().any { need -> !isOn(flags.getValue(need.categoryId to need.itemId)) } }
            assertEquals("$filter", emptyList<String>(), stuck.map { it.title })
        }
        assertEquals(27, flags.count { (key, item) -> key.first == "merc_missions" && item.dlc })
    }

    @Test
    fun `the chapter picked is kept and backed up`() = runTest {
        val settings = SettingsRepository(FakeDataStore())
        assertNull(settings.playChapter.first())
        settings.setPlayChapter(StoryChapter.SEVEN)
        val other = SettingsRepository(FakeDataStore())
        other.restore(settings.snapshot())
        assertEquals(7, other.playChapter.first())
    }
}
