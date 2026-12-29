package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.CHART_RINGS
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.Element
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** The JSON files are generated, so these check what a broken export would get wrong. */
class BundledDataTest {

    @Test
    fun `every list loads, has entries and has no repeated ids`() = runBlocking {
        Categories.all.forEach { category ->
            val items = reference.items(category.id)
            assertTrue("${category.id} is empty", items.isNotEmpty())
            val repeated = items.groupBy { it.id }.filterValues { it.size > 1 }.keys
            assertEquals("${category.id} repeats ids", emptySet<String>(), repeated)
        }
    }

    @Test
    fun `lists have the number of entries the game has`() = runBlocking {
        val expected = mapOf(
            "uniques" to 85, "heart_to_hearts" to 73, "deeds" to 52, "secret_areas" to 17,
            "treasures" to 62, "salvage" to 41, "rare_blades" to 55, "quests_side" to 98,
            "quests_blade" to 33, "quests_dlc" to 24, "challenge_battles" to 27,
            "dlc_gifts" to 26, "outfits" to 37, "event_theater" to 372,
            "collection_points" to 62, "chests" to 426, "torna_chests" to 154, "torna_quests" to 58, "torna_community" to 89,
            "torna_uniques" to 20, "torna_characters" to 9, "torna_arts" to 72, "torna_secrets" to 24
        )
        assertEquals(expected, expected.mapValues { reference.items(it.key).size })
    }

    @Test
    fun `a quest step says at what hours it can be done`() = runBlocking {
        val quests = listOf("quests_side", "quests_blade", "quests_dlc", "torna_quests").flatMap { reference.items(it) }
        fun assertStep(title: String, step: String) =
            assertTrue("$title: $step", step in quests.single { it.title == title }.steps)

        assertStep("One Step Ahead", "Defeat Kallas Skwaror - on Verdant Plateau, only in the morning, 7:00-12:00")
        assertStep("One Step Ahead", "Collect Healing Herb - on Verdant Plateau, only in the morning, 7:00-12:00")
        assertStep("Crane Criminals", "Defeat 2 of: Infallible Tirkin, Resourceful Tirkin - only at night, 19:00-7:00")
        assertStep("Lost Kingdom", "Go to the hill by the Ardainian Garrison, Temperantia - only at dawn, 5:00-7:00")
        assertStep("Umon Bounces Back", "Find the beached Titan near Torigoth Flower Patch - only at high tide. Resting at an inn changes the tide")
        // The hours do not get in the way of the link to what the step is about.
        assertTrue(quests.single { it.title == "Our Daily Bread" }.links.any { it.name == "Lucky Dawn Bread" })
    }

    @Test
    fun `a time of day always comes with its hours`() = runBlocking {
        val general = Regex("""\b(at night|by day|at dawn|night only|nighttime|daytime|in the (early )?(morning|afternoon|evening))\b""", RegexOption.IGNORE_CASE)
        val hours = Regex("""\d:00""")
        val lists = listOf("quests_side", "quests_blade", "quests_dlc", "torna_quests", "merc_missions", "uniques", "torna_uniques", "collection_points", "torna_collection_points")
        val bare = lists.flatMap { reference.items(it) }.flatMap { item ->
            (item.steps + listOfNotNull(item.detail) + item.facts.map { it.joinToString(": ") })
                .filter { general.containsMatchIn(it) && !hours.containsMatchIn(it) }
                .map { "${item.title}: $it" }
        }
        assertEquals(emptyList<String>(), bare)
    }

    @Test
    fun `every quest has a chapter`() = runBlocking {
        val undated = listOf("quests_side", "quests_blade", "quests_dlc")
            .flatMap { reference.items(it) }.filter { it.chapter == null }
        assertEquals(emptyList<String>(), undated.map { it.title })
    }

    @Test
    fun `a quest says what to answer and what each ending gives`() = runBlocking {
        val quests = listOf("quests_side", "quests_blade", "quests_dlc", "torna_quests").flatMap { reference.items(it) }
        fun facts(title: String) = quests.single { it.title == title }.facts.associate { (label, value) -> label to value }

        assertEquals("Poison", facts("Bana the Schemer")["Answer: How the attack will be made"])
        assertEquals("XE36E46S19A3", facts("Limits of Awareness")["Answer: The password"])
        // Both sets of rewards, where the quest can end two ways.
        val twoEndings = quests.filter { quest -> quest.facts.any { it.first().startsWith("Ending 2") } }
        assertEquals(12, twoEndings.size)
        twoEndings.forEach { quest ->
            val labels = quest.facts.map { it.first() }
            assertTrue(quest.title, "Rewards for ending 1" in labels && "Rewards for ending 2" in labels && "Rewards" !in labels)
        }
        assertTrue("50,000 G" in facts("Great Tornan Cook-Off").getValue("Rewards for ending 2"))
        assertEquals("Trust only", facts("Judicium's Legacy")["Rewards for ending 2"])
    }

    @Test
    fun `every entry has a title and well formed facts`() = runBlocking {
        Categories.all.forEach { category ->
            reference.items(category.id).forEach { item ->
                assertTrue("${item.id} has no title", item.title.isNotBlank())
                assertTrue("${item.id} has a bad fact", item.facts.all { it.size == 2 && it.none(String::isBlank) })
                assertTrue("${item.id} has a blank step", item.steps.none(String::isBlank))
            }
        }
    }

    @Test
    fun `heart to hearts say what each answer gives`() = runBlocking {
        val gain = """[^,+]+ \+\d{2,4}"""
        val trust = Regex("No Trust|Trust: $gain(, $gain)*")
        val withoutAnswers = reference.items("heart_to_hearts").filter { talk ->
            val answers = talk.facts.filter { it.first().startsWith("Answer ") }
            assertTrue(talk.title, answers.all { trust.matches(it[1]) })
            assertTrue(talk.title, answers.isEmpty() || answers.size == 2)
            answers.isEmpty()
        }
        assertEquals(setOf("Before the Storm", "Legendary Land"), withoutAnswers.map { it.title }.toSet())
    }

    @Test
    fun `heart to hearts of rare blades say which affinity level they need`() = runBlocking {
        // A rare Blade's own talk is the kind that gives 900 Trust or more.
        val big = Regex("\\+(9\\d{2}|\\d{4})")
        val without = reference.items("heart_to_hearts").filter { talk ->
            talk.facts.any { big.containsMatchIn(it[1]) } &&
                talk.facts.none { it.first() == "Before it appears" && "Affinity Lv. " in it[1] }
        }
        assertEquals(listOf("Atonement"), without.map { it.title })
    }

    @Test
    fun `every chapter is one the app knows`() = runBlocking {
        val unknown = Categories.all.flatMap { reference.items(it.id) }
            .filter { it.chapter != null && StoryChapter.of(it.chapter) == null }
        assertEquals(emptyList<String>(), unknown.map { it.id })
    }

    /** Every section of a list has to be one unbroken run, or its header would be drawn twice. */
    @Test
    fun `sections are contiguous`() = runBlocking {
        Categories.all.forEach { category ->
            val runs = reference.items(category.id).map { it.section }.fold(emptyList<String?>()) { runs, section ->
                if (runs.lastOrNull() == section && runs.isNotEmpty()) runs else runs + section
            }
            assertEquals("${category.id} has a split section", runs.distinct(), runs)
        }
    }

    /** The app's own writing uses plain hyphens, and leftover Japanese would mean a failed lookup. */
    @Test
    fun `text is plain English`() {
        val files = File("src/main/assets/data").listFiles().orEmpty()
        assertTrue(files.isNotEmpty())
        val unwanted = Regex("[\\u2013\\u2014\\u3040-\\u30ff\\u4e00-\\u9fff]|\\bNone\\b,|undefined|nan%")
        files.forEach { file ->
            val hit = unwanted.find(file.readText())
            assertEquals("${file.name} has \"${hit?.value}\"", null, hit)
        }
    }

    @Test
    fun `every blade has a chart and every chart a blade`() = runBlocking {
        val blades = reference.blades().map { it.id }.toSet()
        assertEquals(blades, reference.bladeCharts().map { it.id }.toSet())
        assertEquals(blades, reference.items(Categories.rareBlades.id).filter { it.chart }.map { it.id }.toSet())

        val torna = reference.blades(Campaign.TORNA).map { it.id }.toSet()
        assertEquals(6, torna.size)
        assertEquals(torna, reference.bladeCharts(Campaign.TORNA).map { it.id }.toSet())
        assertEquals(torna, reference.items(Categories.tornaCharacters.id).filter { it.chart }.map { it.id }.toSet())
    }

    @Test
    fun `charts are well formed`() = runBlocking {
        Campaign.entries.flatMap { reference.bladeCharts(it) }.forEach { chart ->
            assertEquals("${chart.id} repeats a node", chart.nodeIds.size, chart.nodeIds.toSet().size)
            assertTrue(chart.columns.size in 8..10)
            chart.columns.forEach { column ->
                assertTrue("${chart.id} ${column.key}", column.nodes.isNotEmpty())
                assertTrue(column.nodes.all { it.ring in 1..CHART_RINGS && it.effect.isNotBlank() })
                assertEquals(column.nodes.map { it.ring }.sorted(), column.nodes.map { it.ring })
                assertTrue(column.nodes.all { it.count == null || it.count > 1 })
            }
        }
    }

    @Test
    fun `driver charts have two pages of fifteen skills`() = runBlocking {
        assertEquals(6, reference.driverCharts().size)
        assertEquals(3, reference.driverCharts(Campaign.TORNA).size)
        Campaign.entries.flatMap { reference.driverCharts(it) }.forEach { chart ->
            assertEquals(30, chart.skills.size)
            assertEquals(15, chart.skills.count { it.round == 1 })
            assertEquals(30, chart.skills.map { Triple(it.round, it.col, it.row) }.toSet().size)
        }
    }

    @Test
    fun `salvage odds are percentages and every treasure can be salvaged`() = runBlocking {
        val points = reference.salvagePoints()
        points.flatMap { it.variants }.forEach { variant ->
            assertTrue(variant.cylinders.isNotEmpty())
            variant.cylinders.forEach { table ->
                assertTrue(table.chest in 0.0..100.0 && table.monsters in 0.0..100.0)
                assertTrue((table.treasure + table.items).all { it.percent > 0 && it.percent <= 100 })
            }
        }
        val salvaged = points.flatMap { it.variants }.flatMap { it.cylinders }.flatMap { it.treasure }
            .map { it.name }.toSet()
        assertEquals(emptyList<String>(), reference.items("treasures").map { it.title }.filter { it !in salvaged })
    }

    /** The two lists tell the same story from either end. */
    @Test
    fun `collection points and collectibles agree`() = runBlocking {
        val given = reference.items("collection_points").flatMap { point ->
            point.steps.map { it.substringBeforeLast(": ") to point.id }
        }.toSet()
        // An item's own entry stops at its five best places.
        val named = reference.items("collectibles").flatMap { item ->
            item.links.filter { it.categoryId == "collection_points" }.map { item.title to it.itemId }
        }
        assertEquals(emptyList<Pair<String, String>>(), named.filter { it !in given })
        assertEquals(given.map { it.first }.toSet(), named.map { it.first }.toSet())
    }

    /** Torna shares no list with the main game, so its ids, links and switch have to keep to themselves. */
    @Test
    fun `everything in Torna is marked as Torna's`() = runBlocking {
        val lists = Categories.all.filter { Campaign.of(it.id) == Campaign.TORNA }
        assertEquals(20, lists.size)
        lists.forEach { category ->
            assertTrue(category.id, category.expansionOnly && category.label.startsWith("Torna "))
            reference.items(category.id).forEach { item ->
                assertTrue(item.id, item.dlc && item.chapter == null && Campaign.of(item.id) == Campaign.TORNA)
                assertTrue(item.id, item.links.all { Campaign.of(it.categoryId) == Campaign.TORNA })
            }
        }
        val charts = listOf(Campaign.TORNA.affinityChartsId, Campaign.TORNA.driverChartsId)
        assertTrue(charts.flatMap { reference.trackedEntries(it) }.all { it.dlc })
        val others = Categories.all - lists.toSet()
        assertTrue(others.flatMap { reference.items(it.id) }.flatMap { it.links }.none { Campaign.of(it.categoryId) == Campaign.TORNA })
    }

    /** The Community levels the story and the quests ask for add up to everyone there is. */
    @Test
    fun `every person has a way to join the Community`() = runBlocking {
        val people = reference.items("torna_community")
        assertEquals(people.size, people.map { it.title }.toSet().size)
        assertEquals(emptyList<String>(), people.filter { it.detail.isBlank() }.map { it.title })
    }

    @Test
    fun `variants of a salvage point are named when there is a choice`() = runBlocking {
        reference.salvagePoints().filter { it.variants.size > 1 }.forEach { point ->
            assertTrue(point.id, point.variants.all { it.label.isNotBlank() })
        }
    }

    @Test
    fun `every blade combo route has three elements and a seal`() = runBlocking {
        val routes = reference.comboRoutes()
        assertTrue(routes.isNotEmpty())
        routes.forEach { route ->
            assertEquals(route.name, listOf(1, 2, 3), route.steps.map { it.stage })
            assertTrue(route.elements.all { Element.of(it) != null })
            assertTrue(route.seal != null)
        }
        assertEquals(8, routes.map { it.steps.first().element }.toSet().size)
    }

    companion object {
        private lateinit var reference: ReferenceRepository

        @BeforeClass
        @JvmStatic
        fun load() {
            reference = bundledReference()
        }
    }
}
