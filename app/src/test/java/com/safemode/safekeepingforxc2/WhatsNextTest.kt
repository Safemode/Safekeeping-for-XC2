package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.SPOILER_BAR
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.repository.ContentFilter
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.NextList
import com.safemode.safekeepingforxc2.domain.doneDuring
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

    private fun blade(name: String) = runBlocking { reference.items("rare_blades") }.first { it.title == name }.let { "rare_blades/${it.id}" }

    private fun Map<String, NextList>.ready(list: String, title: String) = getValue(list).ready.first { it.title == title }.matchReason

    private fun Map<String, NextList>.waiting(list: String, title: String) = getValue(list).waiting.first { it.title == title }.matchReason

    @Test
    fun `nothing from a later chapter is offered`() {
        StoryChapter.entries.forEach { chapter ->
            at(chapter).forEach { (list, next) ->
                assertTrue((next.ready + next.waiting).all { it.reference.opensIn(list) <= chapter.number })
            }
        }
        assertEquals(listOf("Prologue salvage"), at(StoryChapter.ONE).values.flatMap { it.ready }.map { it.title })
        val first = at(StoryChapter.ONE, storyUpTo("story_01_04"))
        assertEquals(listOf("Big Job Preparations", "Better Late Than Never"), first.getValue("quests_side").ready.map { it.title })
        assertEquals(listOf("Cargo Escort", "Hide and Seek"), first.getValue("quests_side").waiting.map { it.title })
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
        val waiting = at(chapter).getValue("merc_missions").waiting
        assertTrue(waiting.isNotEmpty() && waiting.all { it.matchReason.orEmpty().startsWith("Waiting for: ") })

        val quest = "The Calm and the Storm"
        assertEquals("Waiting for: Herald, Atonement", at(chapter).waiting("quests_blade", quest))
        val done = setOf(blade("Herald"), id("heart_to_hearts", "Atonement"))
        assertEquals("Check first: Lv. 5 Affinity", at(chapter, done).ready("quests_blade", quest))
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
        assertEquals("Check first: Daytime only (7:00-19:00)", ready.matchReason)
        val theory = at(StoryChapter.SEVEN).getValue("quests_blade").waiting.first { it.title == "Blade-Sharp Memory" }
        assertEquals(setOf("Crystal Clear", "Praxis"), theory.reference.prerequisites().map { it.name }.toSet())
    }

    /** They are played on the way through the longer quest, so they can't wait for its end, only for what it needs to start. */
    @Test
    fun `parts of a longer quest wait for what it needs`() {
        val chapter = StoryChapter.TEN
        assertEquals("Check first: Part of \"School is in Session\"", at(chapter).ready("quests_side", "Science Teacher"))
        assertEquals("Waiting for: We Meet Again", at(chapter).waiting("quests_side", "Defeat Wiggins"))
        val met = setOf(id("quests_side", "We Meet Again"))
        assertEquals("Check first: Part of \"Insurgent Investigations\"", at(chapter, met).ready("quests_side", "Defeat Wiggins"))

        val lesson = "Vocal Lesson 2"
        val vandham = id("quests_side", "Vandham's Last Wish")
        assertEquals("Waiting for: Ursula, Not Quite Comfortable Yet", at(chapter, setOf(vandham)).waiting("merc_missions", lesson))
        val ursula = setOf(vandham, blade("Ursula"), id("heart_to_hearts", "Not Quite Comfortable Yet"))
        val note = "Check first: Part of \"Bearing Her Soul\", once Ursula reaches vocal level 2"
        assertEquals(note, at(chapter, ursula).ready("merc_missions", lesson))
    }

    /** The mission only ends when the quest starts, so the quest needs what leads to the mission and not its tick. */
    @Test
    fun `a quest doesn't wait for the end of the mission it starts in`() {
        val chapter = StoryChapter.SIX
        val quest = "A Real Challenge"
        val start = setOf(blade("Zenobia"), id("quests_side", "Vandham's Last Wish"))
        assertEquals("Waiting for: Zenobia's Enemy 4", at(chapter, start).waiting("quests_blade", quest))
        assertEquals(
            "Check first: With \"We Need To Talk!\" (Merc Mission) under way, Lv. 5 Affinity",
            at(chapter, start + id("merc_missions", "Zenobia's Enemy 4")).ready("quests_blade", quest)
        )
    }

    @Test
    fun `every mission says how it is unlocked`() {
        val missions = lists.first { it.first.id == "merc_missions" }.second
        assertEquals(emptyList<String>(), missions.filter { mission -> mission.facts.none { it[0] == "Unlocked by" } }.map { it.title })
        val done = setOf(id("quests_side", "Vandham's Last Wish"))
        val note = "Check first: Argentum development level 2, Merc level 2"
        assertEquals(note, at(StoryChapter.FOUR, done).ready("merc_missions", "Avoiding Heavy Losses"))
    }

    /** Ticking all that is ready, over and over, has to get through every list. Two entries waiting for each other wouldn't. */
    @Test
    fun `nothing waits for good`() {
        val done = runBlocking { reference.items("rare_blades") }.map { "rare_blades/${it.id}" }.toMutableSet()
        do {
            val left = at(StoryChapter.entries.last(), done).values
            val ready = left.flatMap { next -> next.ready.map { "${next.category.id}/${it.id}" } }
            if (ready.isEmpty()) {
                assertEquals(emptyList<String>(), left.flatMap { next -> next.waiting.map { "${it.title}: ${it.matchReason}" } })
            }
            done += ready
        } while (ready.isNotEmpty())
    }

    private fun storyUpTo(id: String) = lists.first().second.let { story -> story.take(story.indexOfFirst { it.id == id } + 1) }.map { "story/${it.id}" }.toSet()

    /** The thief only turns up once everyone has met in Argentum, which is well into the chapter. */
    @Test
    fun `an entry that opens partway through a chapter waits for the story`() {
        val quest = "Stop, Thief!"
        assertEquals("Waiting for: Regroup in Argentum", at(StoryChapter.FOUR).waiting("quests_side", quest))
        assertEquals("Waiting for: Regroup in Argentum", at(StoryChapter.FOUR, storyUpTo("story_04_01")).waiting("quests_side", quest))
        assertNull(at(StoryChapter.FOUR, storyUpTo("story_04_02")).ready("quests_side", quest))
        // A step further on, or a later chapter, puts it behind the player whether it was ticked or not.
        assertNull(at(StoryChapter.FOUR, setOf("story/story_04_05")).ready("quests_side", quest))
        assertNull(at(StoryChapter.FIVE).ready("quests_side", quest))
        // The same goes for a region, and for what is part of a quest that waits.
        assertEquals("Waiting for: Brigands' Hideout", at(StoryChapter.FOUR).waiting("uniques", "Tattooed Hugo"))
        assertNull(at(StoryChapter.FOUR, storyUpTo("story_04_05")).ready("uniques", "Tattooed Hugo"))
        assertTrue("Mòrag, rematch" in at(StoryChapter.FOUR, storyUpTo("story_04_05")).waiting("merc_missions", "Materials Stakeout").orEmpty())
    }

    /** Naming the step still going on would keep it back until that step is over. */
    @Test
    fun `what opens while a step is going on doesn't wait for it to finish`() {
        val lila = at(StoryChapter.FOUR, storyUpTo("story_04_08"))
        assertNull(lila.ready("quests_side", "We Meet Again"))
        assertEquals("Waiting for: Lila's Location", lila.waiting("quests_side", "Hard to Stomach"))
        assertEquals("Waiting for: Mòrag, rematch", at(StoryChapter.FOUR, storyUpTo("story_04_07")).waiting("quests_side", "We Meet Again"))
        val after = lists.flatMap { (_, items) -> items }.associate { it.title to it.after }
        assertEquals("story_04_08", after["Dromarch's Wisdom"])
        assertEquals("story_03_02", after["Would-Be Mercs"])
        listOf("World Tree Disaster", "A Helping Hand", "Artificial Intelligence").forEach { assertEquals(it, "story_09_01", after[it]) }
    }

    @Test
    fun `the step an entry comes after is in the chapter it opens in`() {
        val story = lists.first().second.associateBy { it.id }
        lists.forEach { (list, items) ->
            items.forEach { item -> item.after?.let { assertEquals(item.title, item.opensIn(list.id), story.getValue(it).chapter) } }
        }
    }

    /** The title of a step says what happens in it. */
    @Test
    fun `a later story step isn't named while spoilers are hidden`() = runBlocking {
        val title = "Eternal Rest"
        fun fact(item: ReferenceItem) = item.facts.first { it[0] == "Available from" }[1]
        val before = bundledReference(6).observeItems(listOf("heart_to_hearts")).first().single().first { it.title == title }
        assertEquals("Chapter 7", fact(before))
        assertTrue(before.links.none { it.categoryId == "story" })
        val after = bundledReference(7).observeItems(listOf("heart_to_hearts")).first().single().first { it.title == title }
        assertEquals("Chapter 7, after Phantasms", fact(after))
    }

    @Test
    fun `nothing opens before what it needs`() {
        val all = lists.flatMap { (list, items) -> items.map { (list.id to it.id) to it } }.toMap()
        val early = all.flatMap { (key, item) ->
            (item.prerequisites() + item.doneDuring()).filter { need ->
                all[need.categoryId to need.itemId]?.let { it.opensIn(need.categoryId) > item.opensIn(key.first) } == true
            }.map { "${item.title} before ${it.name}" }
        }
        assertEquals(emptyList<String>(), early)
    }

    /** Some of them join later than the region opens, and a second Blade can be needed as much as the first. */
    @Test
    fun `a heart-to-heart waits for everyone in it`() {
        val talks = lists.first { it.first.id == "heart_to_hearts" }.second.associateBy { it.title }
        val chapters = mapOf("Pandoria's Troubles" to 5, "Girl Power" to 5, "Life Goes On" to 4, "At the Seat of Power" to 7)
        assertEquals(chapters, chapters.keys.associateWith { talks.getValue(it).opensIn("heart_to_hearts") })
        assertEquals(listOf("Herald"), talks.getValue("Atonement").prerequisites().map { it.name })
        assertEquals(setOf("Akhos", "Patroka"), talks.getValue("The Literary Life").prerequisites().map { it.name }.toSet())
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
                    // They are bosses in the story before they are Blades, so the step an entry comes after can name them.
                    val steps = barred.first().second.associate { it.id to it.title }
                    val notes = shown.flatMap { it.ready + it.waiting }
                        .mapNotNull { it.matchReason?.replace(steps[it.reference.after].orEmpty().ifEmpty { "Waiting for: " }, "") }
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
        assertEquals(26, flags.count { (key, item) -> key.first == "merc_missions" && item.dlc })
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
