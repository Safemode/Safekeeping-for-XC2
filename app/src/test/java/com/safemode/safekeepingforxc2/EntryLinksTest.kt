package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.EntryLink
import com.safemode.safekeepingforxc2.data.reference.linkSpans
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ContentFilter
import com.safemode.safekeepingforxc2.ui.screens.entry.EntrySheetViewModel
import com.safemode.safekeepingforxc2.ui.screens.entry.SpotNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The names in an entry that open the entry they belong to. */
@OptIn(ExperimentalCoroutinesApi::class)
class EntryLinksTest {
    private val reference = bundledReference()

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun link(name: String) = EntryLink(name, "collectibles", name)
    private fun String.found(vararg names: String) = linkSpans(names.map(::link)).map { substring(it.start, it.end) }

    @Test
    fun `names are found as whole words, longest first`() {
        assertEquals(listOf("Fancy Bolt"), "Collect 2x Fancy Bolt".found("Fancy Bolt"))
        assertEquals(emptyList<String>(), "Collect 2x Fancy Bolts".found("Fancy Bolt"))
        assertEquals(listOf("Rare Core Crystal"), "A Rare Core Crystal".found("Core Crystal", "Rare Core Crystal"))
        assertEquals(listOf("Pinfin", "Cobalt Eel", "Pinfin"), "Pinfin, Cobalt Eel, Pinfin".found("Cobalt Eel", "Pinfin"))
        assertEquals(listOf("We Need To Talk!"), "\"We Need To Talk!\" done".found("We Need To Talk!"))
    }

    @Test
    fun `every link leads to an entry`() = runBlocking {
        val ids = Categories.all.associate { category -> category.id to reference.items(category.id).map { it.id }.toSet() }
        val fromEntries = Categories.all.flatMap { category -> reference.items(category.id).flatMap { it.links } }
        val fromCharts = Campaign.entries.flatMap { reference.bladeCharts(it) }.flatMap { it.columns }.flatMap { it.nodes }.flatMap { it.links }
        assertTrue(fromEntries.isNotEmpty() && fromCharts.isNotEmpty())
        val broken = (fromEntries + fromCharts).filter { it.itemId !in ids[it.categoryId].orEmpty() }
        assertEquals(emptyList<EntryLink>(), broken)
    }

    @Test
    fun `every link names something its entry shows`() = runBlocking {
        Categories.all.forEach { category ->
            reference.items(category.id).forEach { item ->
                val text = (listOf(item.location, item.detail) + item.facts.map { it[1] } + item.steps)
                val shown = text.flatMap { it.linkSpans(item.links) }.map { it.link }.toSet()
                assertEquals("${category.id} ${item.title}", emptySet<EntryLink>(), item.links.toSet() - shown)
                assertTrue("${item.title} links to itself", item.links.none { it.categoryId == category.id && it.itemId == item.id })
            }
        }
        Campaign.entries.flatMap { reference.bladeCharts(it) }.flatMap { it.columns }.flatMap { it.nodes }.forEach { node ->
            assertEquals(node.links.toSet(), node.requirement.orEmpty().linkSpans(node.links).map { it.link }.toSet())
        }
    }

    /** A quest that asks for a collectible, treasure or pouch item the app lists has to link to it. */
    @Test
    fun `items a quest collects are linked`() = runBlocking {
        val items = listOf("collectibles", "treasures", "pouch_items", "accessories", "core_chips", "torna_collectibles", "torna_pouch_items")
            .flatMap { reference.items(it) }.map { it.title }.toSet()
        val missing = listOf("quests_side", "quests_blade", "quests_dlc", "torna_quests").flatMap { reference.items(it) }.flatMap { quest ->
            quest.steps.mapNotNull { Regex("^Collect (?:\\d+x )?(.+?)(?: \\(from .+| in [A-Z].*| for [A-Z].*)?$").find(it)?.groupValues?.get(1) }
                .filter { it in items && quest.links.none { link -> link.name == it } }
        }
        assertEquals(emptyList<String>(), missing)
    }

    /** What an enemy drops, a shop sells or a quest pays opens the item, and an item opens where it comes from. */
    @Test
    fun `names lead both ways between items and where they come from`() = runBlocking {
        suspend fun linked(list: String, label: String): Double {
            val entries = reference.items(list).filter { item -> item.facts.any { it[0] == label } }
            return entries.count { it.links.isNotEmpty() }.toDouble() / entries.size
        }
        listOf("bestiary" to "Drops", "uniques" to "Drops", "pouch_items" to "Shop", "accessories" to "Dropped by", "core_chips" to "Dropped by", "outfits" to "Where")
            .forEach { (list, label) -> assertTrue("$list $label", linked(list, label) > 0.97) }
        suspend fun link(list: String, title: String, name: String) =
            reference.items(list).first { it.title == title }.links.first { it.name == name }.categoryId
        assertEquals("aux_cores", link("bestiary", "Drive Nest", "Ice Def Up"))
        assertEquals("pouch_items", link("shops", "Rumbletum Canteen", "Juicy Samod"))
        assertEquals("shops", link("pouch_items", "Clattertongue", "Nopox Hobby Store"))
    }

    @Test
    fun `an item that a quest asks for says where it is found`() = runBlocking {
        val sources = setOf("Collection points", "Salvage", "Dropped by", "Merc Mission")
        val wanted = Categories.all.flatMap { reference.items(it.id) }.flatMap { it.links }
            .filter { it.categoryId == "collectibles" }.map { it.itemId }.toSet()
        val unexplained = reference.items("collectibles").filter { it.id in wanted && it.facts.none { fact -> fact[0] in sources } }
        assertEquals(emptyList<String>(), unexplained.map { it.title })
    }

    private fun checklist(filter: MutableStateFlow<ContentFilter>) =
        ChecklistRepository(FakeChecklistDao(), FakeCounterDao(), reference, filter)

    @Test
    fun `the sheet ticks off what it shows`() = runBlocking {
        val filter = MutableStateFlow(ContentFilter())
        val checklist = checklist(filter)
        val sheet = EntrySheetViewModel(reference, filter, checklist)
        suspend fun done(ready: (Boolean?) -> Boolean) = withTimeout(10_000) { sheet.isDone.first(ready) }

        val talk = reference.items("heart_to_hearts").first()
        sheet.open(EntryLink(talk.title, "heart_to_hearts", talk.id), SpotNote(listOf("Only at night"), emptyList()))
        assertEquals(false, done { it != null })
        assertEquals(listOf("Only at night"), sheet.trail.value.last().spot?.lines)
        sheet.setDone(sheet.trail.value.last(), true)
        assertEquals(true, done { it == true })
        assertTrue(talk.id in checklist.observeChecked("heart_to_hearts").first())

        val shop = reference.items("shops").first()
        sheet.open(EntryLink(shop.title, "shops", shop.id))
        assertEquals("a shop has nothing to tick", null, done { it == null })
    }

    @Test
    fun `the sheet retraces what was opened from it`() = runBlocking {
        val filter = MutableStateFlow(ContentFilter())
        val sheet = EntrySheetViewModel(reference, filter, checklist(filter))
        suspend fun openAndWait(link: EntryLink, depth: Int) {
            sheet.open(link)
            withTimeout(10_000) { sheet.trail.first { it.size == depth } }
        }

        val quest = reference.items("quests_dlc").first { it.title == "A Smith's Pastime" }
        openAndWait(quest.links.first { it.name == "Volff Fang" }, depth = 1)
        val fang = sheet.trail.value.last()
        assertEquals("collectibles", fang.category.id)
        sheet.open(quest.links.first { it.name == "Volff Fang" })
        assertEquals("a second tap opens nothing more", 1, sheet.trail.value.size)

        openAndWait(fang.item.links.first { it.name == "Rip Volff" }, depth = 2)
        sheet.back()
        assertEquals("Volff Fang", sheet.trail.value.last().item.title)
        sheet.close()
        assertTrue(sheet.trail.value.isEmpty())

        // Turned off in Settings, the entry still opens but has no place in its list.
        filter.value = ContentFilter(expansionPass = false)
        openAndWait(EntryLink(quest.title, "quests_dlc", quest.id), depth = 1)
        assertFalse(sheet.trail.value.last().isInList)
    }
}
