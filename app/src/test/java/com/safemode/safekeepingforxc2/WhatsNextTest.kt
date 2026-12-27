package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.NextList
import com.safemode.safekeepingforxc2.domain.opensIn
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
