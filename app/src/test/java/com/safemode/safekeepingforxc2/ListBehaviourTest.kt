package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.Element
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.asPercent
import com.safemode.safekeepingforxc2.data.reference.foldForSearch
import com.safemode.safekeepingforxc2.data.reference.possibleWith
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.domain.ProgressCount
import com.safemode.safekeepingforxc2.ui.navigation.DrawerEntry
import com.safemode.safekeepingforxc2.ui.navigation.Xc2Destination
import com.safemode.safekeepingforxc2.ui.navigation.allDestinations
import com.safemode.safekeepingforxc2.ui.navigation.destinationForRoute
import com.safemode.safekeepingforxc2.ui.navigation.drawerLayout
import com.safemode.safekeepingforxc2.ui.navigation.listCategories
import com.safemode.safekeepingforxc2.ui.navigation.sumByGroup
import com.safemode.safekeepingforxc2.ui.screens.checklist.ChecklistSort
import com.safemode.safekeepingforxc2.ui.screens.checklist.inOrder
import com.safemode.safekeepingforxc2.ui.screens.checklist.levelBand
import com.safemode.safekeepingforxc2.ui.screens.home.CategoryProgress
import com.safemode.safekeepingforxc2.ui.screens.home.HomeViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListBehaviourTest {

    private fun item(
        id: String,
        title: String = id,
        section: String? = null,
        tag: String? = null,
        chapter: Int? = null,
        level: Int? = null
    ) = ChecklistItem(ReferenceItem(id, title, section = section, tag = tag, chapter = chapter, level = level))

    @Test
    fun `chapter order groups by chapter and moves the old group to the badge`() {
        val sorted = listOf(
            item("a", section = "Gormott", chapter = 4),
            item("b", section = "Uraya"),
            item("c", section = "Uraya", tag = "Boss", chapter = 2),
            item("d", section = "Uraya", chapter = 4)
        ).inOrder(ChecklistSort.CHAPTER)

        assertEquals(listOf("c", "a", "d", "b"), sorted.map { it.id })
        assertEquals(listOf("Chapter 2", "Chapter 4", "Chapter 4", "Chapter not listed"), sorted.map { it.section })
        assertEquals(listOf("Boss", "Gormott", "Uraya", "Uraya"), sorted.map { it.tag })
    }

    @Test
    fun `level order puts unknown levels last`() {
        val sorted = listOf(item("a", level = 30), item("b"), item("c", level = 7)).inOrder(ChecklistSort.LEVEL)
        assertEquals(listOf("c", "a", "b"), sorted.map { it.id })
        assertEquals("Lv. 1-10", levelBand(10))
        assertEquals("Lv. 11-20", levelBand(11))
        assertEquals("Lv. 121-130", levelBand(130))
    }

    @Test
    fun `name order ignores accents and case`() {
        val sorted = listOf(item("1", "Zeke"), item("2", "Mòrag"), item("3", "\"Apple\""), item("4", "7th Gate"))
            .inOrder(ChecklistSort.NAME)
        assertEquals(listOf("0-9", "A", "M", "Z").toSet(), sorted.map { it.section }.toSet())
        assertTrue(sorted.indexOfFirst { it.title == "Mòrag" } < sorted.indexOfFirst { it.title == "Zeke" })
    }

    /** Each order has to keep its sections in one run, or a header key would repeat and crash the list. */
    @Test
    fun `no order splits a section on the real lists`() = runBlocking {
        val reference = bundledReference()
        listCategories.forEach { category ->
            val items = reference.items(category.id).map { ChecklistItem(it) }
            ChecklistSort.optionsFor(category).forEach { sort ->
                val sections = items.inOrder(sort).map { it.section }
                val runs = sections.filterIndexed { index, section -> index == 0 || sections[index - 1] != section }
                assertEquals("${category.id} by $sort", runs.distinct(), runs)
            }
        }
    }

    @Test
    fun `orders are only offered where the data backs them`() = runBlocking {
        val reference = bundledReference()
        listCategories.forEach { category ->
            val items = reference.items(category.id)
            val options = ChecklistSort.optionsFor(category)
            if (ChecklistSort.CHAPTER in options) assertTrue(category.id, items.any { it.chapter != null })
            if (ChecklistSort.LEVEL in options) assertTrue(category.id, items.any { it.level != null })
        }
        assertEquals(ChecklistSort.GROUPED, ChecklistSort.fromStored("LEVEL", Categories.deedsForTest))
        // A list with chapters starts in story order, and keeps an order the player picked.
        assertEquals(ChecklistSort.CHAPTER, ChecklistSort.fromStored(null, Categories.sideQuests))
        assertEquals(ChecklistSort.GROUPED, ChecklistSort.fromStored("GROUPED", Categories.sideQuests))
    }

    @Test
    fun `search ignores accents and matches words in any order`() {
        val entry = ReferenceItem("x", "Mòrag's Quest", location = "Alba Cavanich", steps = listOf("Defeat 4x Grambl Tirkin"))
        assertTrue(entry.matches("morag".foldForSearch()))
        assertTrue(entry.matches("tirkin alba".foldForSearch()))
        assertTrue(entry.matches(""))
        assertFalse(entry.matches("gormott".foldForSearch()))
    }

    @Test
    fun `a hidden match says why it matched`() {
        val belt = ReferenceItem(
            "x", "Platinum Belt", detail = "+25% Topple duration",
            facts = listOf(listOf("Shop", "Keydal Accessories"), listOf("Dropped by", "Rip Volff, Territorial Rotbart (Lv. 81, Gormott)")),
            steps = listOf("Talk to Riannon")
        )
        assertEquals("Dropped by: Territorial Rotbart (Lv. 81, Gormott)", belt.matchReason("rotbart"))
        assertEquals("Talk to Riannon", belt.matchReason("riannon"))
        assertEquals("Shop: Keydal Accessories", belt.matchReason("belt keydal"))
        assertEquals(null, belt.matchReason("topple"))
    }

    @Test
    fun `the search finds things people will look for`() = runBlocking {
        val reference = bundledReference()
        suspend fun find(list: String, query: String) =
            reference.items(list).filter { it.matches(query.foldForSearch()) }.map { it.title }
        assertTrue("Territorial Rotbart" in find("uniques", "rotbart"))
        assertTrue(find("driver_arts", "morag topple").isNotEmpty())
        assertTrue(find("salvage", "Titanic Cranium").isNotEmpty())
        assertTrue(find("rare_blades", "kos-mos").isNotEmpty())
    }

    @Test
    fun `drawer routes are unique and every category is reachable`() {
        assertEquals(allDestinations.size, allDestinations.map { it.route }.toSet().size)
        assertEquals(Categories.all.map { it.id }.toSet(), listCategories.map { it.id }.toSet())
        val groups = drawerLayout.filterIsInstance<DrawerEntry.Group>()
        assertEquals(groups.size, groups.map { it.id }.toSet().size)
    }

    @Test
    fun `a route with a focus resolves to its screen`() {
        assertEquals("uniques", destinationForRoute("uniques?focusId=um_32").route)
        assertEquals(Xc2Destination.Home, destinationForRoute(null))
    }

    @Test
    fun `group totals add up their screens and skip groups with nothing to tick`() {
        val sums = sumByGroup(mapOf("uniques" to ProgressCount(2, 85), "deeds" to ProgressCount(1, 52)))
        assertEquals(mapOf("exploration" to ProgressCount(3, 137)), sums)
    }

    @Test
    fun `home keeps the saved order and puts new lists at the end`() {
        val cards = listOf("a", "b", "c").map { CategoryProgress(it, it, 0, 1) }
        assertEquals(listOf("c", "a", "b"), HomeViewModel.orderCards(cards, listOf("c", "gone", "a")).map { it.route })
        assertEquals(cards, HomeViewModel.orderCards(cards, emptyList()))
    }

    @Test
    fun `combo finder only offers what the team can finish`() = runBlocking {
        val routes = bundledReference().comboRoutes()
        assertEquals(routes, routes.possibleWith(emptySet()))
        val fireWater = routes.possibleWith(setOf("Fire", "Water"))
        assertTrue(fireWater.isNotEmpty() && fireWater.size < routes.size)
        assertTrue(fireWater.all { route -> route.elements.all { it == "Fire" || it == "Water" } })
    }

    @Test
    fun `opposite elements pair up`() {
        Element.entries.forEach { assertEquals(it, it.opposite.opposite) }
    }

    @Test
    fun `percentages drop a needless decimal`() {
        assertEquals("13%", 13.0.asPercent())
        assertEquals("4.5%", 4.5.asPercent())
    }
}

/** A list that offers no level order. */
private val Categories.deedsForTest get() = shopDeeds
