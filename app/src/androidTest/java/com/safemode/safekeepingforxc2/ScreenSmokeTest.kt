package com.safemode.safekeepingforxc2

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.waitUntilNodeCount
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.ui.navigation.DrawerEntry
import com.safemode.safekeepingforxc2.ui.navigation.drawerLayout
import com.safemode.safekeepingforxc2.ui.navigation.drawerTag
import com.safemode.safekeepingforxc2.ui.screens.charts.ChartGeometry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Opens every screen the way a player does, on real data. Each one leaves a picture in the app's
 * `files/screens` folder, which is the quickest way to look over a change that touches all of them.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ScreenSmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** Opens a screen by its [route], first opening its drawer [group] when it has one. */
    private fun open(route: String, group: String? = null) {
        compose.onNodeWithContentDescription("Open navigation menu").performClick()
        compose.waitForIdle()
        val row = hasTestTag(drawerTag(route))
        if (group != null && compose.onAllNodes(row).fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag(drawerTag(group)).performScrollTo().performClick()
            compose.waitUntilAtLeastOneExists(row)
        }
        // Settings sits below the part of the drawer that scrolls.
        compose.onNode(row).apply { if (route != "settings") performScrollTo() }.performClick()
        compose.waitForIdle()
    }

    private fun picture(name: String) {
        compose.waitForIdle()
        // The compose clock is ahead of the frame on screen, so give that a moment to be drawn.
        Thread.sleep(150)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(instrumentation.targetContext.filesDir, "screens").apply { mkdirs() }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(bitmap, bitmap.width * 2 / 5, bitmap.height * 2 / 5, true)
        File(folder, "$name.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A map's picture is read after its points are drawn. */
    private fun waitForMapPicture() {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Map of", substring = true), 10_000)
        compose.waitUntilDoesNotExist(hasStateDescription("Loading the picture"), 10_000)
    }

    /** Waits out the first load of a list. Every screen but Home has something under its header by then. */
    private fun waitForContent() = compose.waitUntil(10_000) {
        compose.onAllNodesWithText("", substring = true).fetchSemanticsNodes().size > 5
    }

    @Test
    fun everyDrawerScreenOpens() {
        drawerLayout.forEach { entry ->
            val (group, destinations) = when (entry) {
                is DrawerEntry.Single -> null to listOf(entry.destination)
                is DrawerEntry.Group -> entry.id to entry.destinations
            }
            destinations.forEach { destination ->
                open(destination.route, group)
                if (destination.route != "favorites") waitForContent()
                picture(destination.route)
            }
        }
        open("settings")
        picture("settings")
    }

    @Test
    fun chartNodesUnlockAndCount() {
        open("affinity_charts", "blades_drivers")
        compose.waitUntilAtLeastOneExists(hasText("Pyra"), 10_000)
        compose.onNodeWithText("Pyra").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 44 unlocked"))
        // The list may start below the fold, where its rows don't exist yet.
        val firstRing = hasText("Opens ring 1 of the chart")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(firstRing)
        picture("chart_pyra")
        compose.onNode(firstRing).performClick()
        compose.waitUntilAtLeastOneExists(hasText("1 / 44 unlocked"))
        compose.onNode(firstRing).performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 44 unlocked"))

        // The node card closes by its X, by a second tap on the node, and by back.
        val chart = hasContentDescription("Affinity chart of Pyra", substring = true)
        val close = hasContentDescription("Close node details")
        // On a tablet the chart stands beside the list instead of in it.
        fun showChart() {
            val beside = chart and hasAnyAncestor(hasScrollToNodeAction()).not()
            if (compose.onAllNodes(beside).fetchSemanticsNodes().isEmpty()) {
                compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(chart)
            }
        }
        fun tapFirstNode() = compose.onNode(chart).performTouchInput {
            click(ChartGeometry(Size(width.toFloat(), height.toFloat())).nodeCenter(spoke = 0, ring = 1))
        }
        showChart()
        tapFirstNode()
        compose.waitUntilAtLeastOneExists(close)
        picture("chart_pyra_node")
        compose.onNode(close).performScrollTo().performClick()
        compose.waitUntilDoesNotExist(close)
        showChart()
        tapFirstNode()
        compose.waitUntilAtLeastOneExists(close)
        tapFirstNode()
        compose.waitUntilDoesNotExist(close)
        tapFirstNode()
        compose.waitUntilAtLeastOneExists(close)
        Espresso.pressBack()
        compose.waitUntilDoesNotExist(close)
        compose.onNode(chart).assertExists()

        // Back closes the chart and stays on the list of charts.
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasText("Search Blades or requirements"))
    }

    @Test
    fun aTickAndAStarShowUpInFavoritesAndOnHome() {
        open("secret_areas", "exploration")
        compose.waitUntilAtLeastOneExists(hasText("Dawnview Grotto"), 10_000)
        compose.onNodeWithText("Dawnview Grotto", useUnmergedTree = true).performClick()
        compose.waitUntilAtLeastOneExists(hasText("1 / 17 done"))
        compose.onNodeWithContentDescription("Add Dawnview Grotto to Favorites").performClick()

        open("favorites")
        compose.waitUntilAtLeastOneExists(hasText("1 favorite"))
        picture("favorites_filled")
        // Take both back, so the test can run again on the same install.
        compose.onNodeWithContentDescription("Done: Dawnview Grotto").performClick()
        compose.onNodeWithContentDescription("Remove Dawnview Grotto from Favorites").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Nothing starred yet"))
    }

    @Test
    fun homeSearchOpensTheResultInItsList() {
        compose.waitUntilAtLeastOneExists(hasText("Your progress"), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("rotbart")
        compose.waitUntilAtLeastOneExists(hasText("Territorial Rotbart", substring = true), 10_000)
        picture("search")
        compose.onNodeWithText("Territorial Rotbart", useUnmergedTree = true).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Hide details of", substring = true), 10_000)
        picture("search_opened")
        // Back returns to the results rather than to an empty Home.
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasText("rotbart"))
    }

    @Test
    fun aNeededItemOpensOverTheQuest() {
        open("quests_dlc", "quests")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("smith's pastime")
        val details = hasContentDescription("Show details of A Smith's Pastime")
        compose.waitUntilAtLeastOneExists(details, 10_000)
        compose.onNode(details).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Collect Jungle Frame"))
        picture("quest_links")

        // A line that names one thing opens it wherever it is tapped, and back returns to the quest.
        compose.onNodeWithText("Collect Jungle Frame").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Collectibles"), 10_000)
        picture("quest_link_open")
        Espresso.pressBack()
        compose.waitUntilDoesNotExist(hasText("Open in Collectibles"))

        // An item opens what it needs in the same sheet, and back retraces that first.
        compose.onNodeWithText("Collect Pione Stone").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Collectibles"), 10_000)
        compose.onNodeWithText("Open in Collectibles").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Hide details of Pione Stone"), 10_000)
        picture("quest_link_in_list")
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasText("Collect Pione Stone"), 10_000)
    }

    @Test
    fun aCollectionPointLeadsToItsItemsAndBack() {
        open("collection_points", "exploration")
        val details = hasContentDescription("Show details of Agronomy points")
        compose.waitUntilAtLeastOneExists(details, 10_000)
        compose.onAllNodes(details).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Glitterspud: 35%"))
        picture("collection_points_open")
        compose.onNodeWithText("Glitterspud: 35%").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Collectibles"), 10_000)
        picture("collection_point_item")
        compose.onNode(hasText("Argentum: Agronomy points", substring = true)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Collection Points"), 10_000)
        picture("collection_point_sheet")
    }

    @Test
    fun aMapShowsItsPointsAndLinksBothWays() {
        open("maps", "exploration")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        val list = compose.onAllNodes(hasScrollToNodeAction()).onFirst()
        list.performScrollToNode(hasText("Upper Level Right"))
        compose.onNodeWithText("Upper Level Right").performClick()
        val map = hasContentDescription("Map of Upper Level Right", substring = true)
        compose.waitUntilAtLeastOneExists(map, 10_000)
        waitForMapPicture()
        picture("map_whole")
        repeat(4) { compose.onNodeWithContentDescription("Zoom in").performClick() }
        picture("map_zoomed")
        compose.onNodeWithContentDescription("Show the whole map").performClick()

        // Hiding everything and bringing one kind back leaves only that kind.
        compose.onNodeWithContentDescription("Open the legend").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Legend"))
        picture("map_legend")
        compose.onNodeWithText("Hide all").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("showing 0 points", substring = true))
        compose.onNodeWithText("Botany").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("showing 42 points", substring = true))
        picture("map_botany")
        compose.onNodeWithText("Hide all").performClick()
        compose.onNodeWithText("Enemies").performScrollTo().performClick()
        compose.waitUntilDoesNotExist(hasContentDescription("showing 0 points", substring = true))
        Espresso.pressBack()
        picture("map_enemies")
        compose.onNodeWithContentDescription("Open the legend").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Legend"))
        compose.onNodeWithText("Hide all").performClick()
        compose.onNodeWithText("Show all").performClick()
        // The legend's choices outlast the screen, so they are put back for the next test.
        compose.onNodeWithText("Enemies").performScrollTo().performClick()
        // Back closes the legend first, then the map.
        Espresso.pressBack()
        compose.waitUntilDoesNotExist(hasText("Legend"))
        compose.onNodeWithContentDescription("Open the legend").assertIsDisplayed()
        Espresso.pressBack()

        // A search picks out what it found. The only match is picked straight away.
        compose.onNode(hasSetTextAction()).performTextInput("clear sky beak")
        compose.waitUntilAtLeastOneExists(hasText("1 found"), 10_000)
        picture("maps_search")
        compose.onNodeWithText("Upper Level Right").performClick()
        waitForMapPicture()
        picture("map_point")
        compose.onNode(hasContentDescription("Map of Upper Level Right", substring = true)).performTouchInput { click(center) }
        compose.waitUntilAtLeastOneExists(hasText("Open in Secret Areas"), 10_000)
        picture("map_point_entry")
    }

    @Test
    fun draggingAMapLeavesTheDrawerShut() {
        open("maps", "exploration")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("reedirait")
        compose.waitUntilAtLeastOneExists(hasText("1 found"), 10_000)
        compose.onNodeWithText("Bazaar").performClick()
        waitForMapPicture()

        // Starting on the map itself, and on what lies around and over it.
        val home = compose.onNodeWithTag(drawerTag("home"))
        val starts = listOf(
            hasContentDescription("Map of Bazaar", substring = true),
            hasText("Argentum Trade Guild"),
            hasContentDescription("Zoom in")
        )
        starts.forEach { start ->
            listOf(80L, 400L).forEach { millis ->
                compose.onAllNodes(start).onFirst().performTouchInput {
                    swipe(center, center + Offset(500f, 0f), millis)
                }
                compose.waitForIdle()
                home.assertIsNotDisplayed()
            }
        }

        // The button still opens it, and it can still be swiped shut.
        compose.onNodeWithContentDescription("Open navigation menu").performClick()
        compose.waitForIdle()
        home.assertIsDisplayed()
        home.performTouchInput { swipeLeft() }
        compose.waitForIdle()
        home.assertIsNotDisplayed()

        // Back on the list of maps there is nothing to drag, so a swipe opens it again.
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 5_000)
        compose.onNode(hasText("1 found")).performTouchInput { swipe(center, center + Offset(500f, 0f), 200) }
        compose.waitForIdle()
        home.assertIsDisplayed()
    }

    @Test
    fun aSpotWithTwoThingsListsBothAndTheyCanBeTickedOff() {
        open("maps", "exploration")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("reedirait")
        compose.waitUntilAtLeastOneExists(hasText("1 found"), 10_000)
        compose.onNodeWithText("Bazaar").performClick()
        waitForMapPicture()
        compose.onNodeWithContentDescription("Show every point", substring = true).performClick()

        // The shop is in the middle of the map, with a quest on the same spot.
        compose.onNode(hasContentDescription("Map of Bazaar", substring = true)).performTouchInput { click(center) }
        compose.waitUntilAtLeastOneExists(hasText("2 things here"))
        picture("map_stack")
        val quest = "Dagas's Past: Leftheria"
        fun openQuest() {
            compose.onNodeWithText(quest).performClick()
            compose.waitUntilAtLeastOneExists(hasText("Open in Side Quests"), 10_000)
        }
        openQuest()
        picture("map_stack_point")
        compose.onNodeWithText("Done").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Done") and isOn(), 5_000)
        // Closing the entry leads back to what else is on the spot.
        compose.onNodeWithContentDescription("Close $quest").performClick()
        compose.waitUntilDoesNotExist(hasText("Open in Side Quests"), 5_000)
        compose.onNodeWithText("2 things here").assertIsDisplayed()
        openQuest()
        compose.onNodeWithText("Done").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Done") and isOff(), 5_000)
    }

    @Test
    fun aHeartToHeartOnTheMapOpensAndCanBeTickedOff() {
        open("maps", "exploration")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("sheba's dream")
        compose.waitUntilAtLeastOneExists(hasText("1 found"), 10_000)
        compose.onNode(hasText("1 found")).performClick()
        waitForMapPicture()
        compose.onNodeWithText("Done").assertDoesNotExist()
        compose.onNode(hasContentDescription("Map of ", substring = true)).performTouchInput { click(center) }
        compose.waitUntilAtLeastOneExists(hasText("Open in Heart-to-Hearts"), 10_000)
        compose.onNodeWithText("Done").assertIsDisplayed().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Done") and isOn(), 5_000)
        picture("map_heart")
        compose.onNodeWithText("Done").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Done") and isOff(), 5_000)

        // One back closes the entry, and the next the map, with nothing in between.
        Espresso.pressBack()
        compose.waitUntilDoesNotExist(hasText("Done"), 5_000)
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 5_000)
    }

    @Test
    fun whatsNextFollowsTheChapterAndForgetsWhatIsDone() {
        open("home")
        compose.waitUntilAtLeastOneExists(hasText("What can I do now?"), 10_000)
        compose.onNodeWithText("What can I do now?").performClick()
        val chapter = hasContentDescription("Change your chapter")
        compose.waitUntilAtLeastOneExists(chapter, 10_000)
        fun pick(label: String) {
            compose.onNode(chapter).performClick()
            compose.waitUntilAtLeastOneExists(hasText("Your chapter"))
            compose.onNode(hasText(label) and isSelectable()).performScrollTo().performClick()
            compose.waitUntilDoesNotExist(hasText("Your chapter"))
        }
        pick("Chapter 1")
        compose.waitUntilAtLeastOneExists(hasText("Next in the story"))
        // The first quest comes up a few steps into the chapter, and the next one once that is done.
        compose.onNodeWithText("Big Job Preparations").assertDoesNotExist()
        val steps = listOf("Prologue salvage", "King Crustip", "Sell your haul", "Meet Chairman Bana")
        steps.forEach { step ->
            compose.waitUntilAtLeastOneExists(hasContentDescription("Done: $step"), 5_000)
            compose.onNodeWithContentDescription("Done: $step").performClick()
        }
        // The story has a step of the same name, which is listed first.
        val quest = hasContentDescription("Done: Big Job Preparations")
        compose.waitUntilNodeCount(quest, 2, 5_000)
        compose.onAllNodes(quest).onFirst().performClick()
        compose.waitUntilNodeCount(quest, 1, 5_000)
        compose.onNodeWithText("Cargo Escort").assertDoesNotExist()
        compose.onNodeWithText("Big Job Preparations").assertIsDisplayed()
        picture("whats_next")
        compose.onNodeWithContentDescription("Done: Big Job Preparations").performClick()
        compose.waitUntilDoesNotExist(hasText("Big Job Preparations"), 5_000)
        compose.waitUntilAtLeastOneExists(hasText("Cargo Escort"), 5_000)
        compose.waitUntilAtLeastOneExists(hasText("Undo"), 5_000)
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Big Job Preparations"), 5_000)
        compose.waitUntilDoesNotExist(hasText("Cargo Escort"), 5_000)

        pick("Chapter 5")
        compose.waitUntilDoesNotExist(hasText("9 open now"), 5_000)
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Waiting for something else"))
        compose.onNodeWithText("Waiting for something else").performClick()
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Waiting for: ", substring = true))
        picture("whats_next_waiting")
        pick("Chapter 1")

        // Leaves the story as it was: the first tap ticks the rest of the chapter, the second offers to untick it.
        open("story")
        val box = hasContentDescription("All of Chapter 1", substring = true)
        compose.waitUntilAtLeastOneExists(box, 10_000)
        compose.onNode(box).performClick()
        compose.waitUntilAtLeastOneExists(hasText("10 / 85 done"), 5_000)
        compose.onNode(box).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Untick all"), 5_000)
        compose.onNodeWithText("Untick all").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 85 done"), 5_000)
    }

    @Test
    fun theOddsSayWhichBladesComeNext() {
        open("pull_odds", "blades_drivers")
        compose.waitUntilAtLeastOneExists(hasText("Too early to tell your group"), 10_000)
        picture("odds")
        fun pick(from: String, choice: String) {
            compose.onNodeWithContentDescription(from, useUnmergedTree = true).performClick()
            compose.waitUntilAtLeastOneExists(hasText(choice), 5_000)
            compose.onNodeWithText(choice).performClick()
        }
        pick("Change the save group", "Group 5")
        compose.waitUntilAtLeastOneExists(hasText("Picked here"), 5_000)
        pick("Change the Core Crystal", "Legendary Core Crystal")
        compose.waitUntilAtLeastOneExists(hasText("Legendary crystals", substring = true), 5_000)
        compose.waitUntilAtLeastOneExists(hasText("Pity Blade"), 5_000)
        picture("odds_group")
        pick("Change the Idea or booster", "Justice")
        compose.waitUntilAtLeastOneExists(hasText("10 / 15"), 5_000)
        compose.onNodeWithContentDescription("One more: Justice level").performClick()
        compose.waitUntilAtLeastOneExists(hasText("11 / 15"), 5_000)
        picture("odds_idea")
        pick("Change the Idea or booster", "Not counted")
        pick("Change the save group", "Work it out")
        compose.waitUntilAtLeastOneExists(hasText("Too early to tell your group"), 5_000)
    }

    @Test
    fun rareBladesAndTheirOddsLeadToEachOther() {
        open("pull_odds", "blades_drivers")
        val odds = hasText("Too early to tell your group")
        val list = hasText("Search Rare Blades")
        // The closed drawer has rows with the same names.
        val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        compose.waitUntilAtLeastOneExists(odds, 10_000)
        repeat(2) {
            compose.onNode(hasText("Rare Blades") and isButton).performClick()
            compose.waitUntilAtLeastOneExists(list, 10_000)
            if (it == 0) picture("rare_blades_link")
            compose.onNode(hasText("Rare Blade Odds") and isButton).performClick()
            compose.waitUntilAtLeastOneExists(odds, 10_000)
        }
        // Going to and fro leaves one of each behind, so one more back is Home.
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntilDoesNotExist(odds, 5_000)
        compose.waitUntilAtLeastOneExists(hasText("What can I do now?"), 5_000)
    }

    @Test
    fun thePlannerSaysWhichBladesToTake() {
        open("skill_planner", "tools_reference")
        compose.waitUntilAtLeastOneExists(hasText("Choose Blades"), 10_000)
        compose.onNodeWithText("Choose Blades").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Adenine") and isToggleable())
        listOf("Adenine", "Agate", "Boreas").forEach { blade ->
            compose.onNode(hasText(blade) and isToggleable()).performScrollTo().performClick()
            compose.waitUntilAtLeastOneExists(hasText(blade) and isOn(), 5_000)
        }
        picture("planner_blades")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Count their charts as finished").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Enough with ", substring = true), 5_000)
        compose.onNodeWithText("Switch 2 Edition: no need to equip them").assertExists()
        picture("planner_chests")
        compose.onNodeWithText("Merc Missions").performClick()
        compose.waitForIdle()
        compose.waitUntilAtLeastOneExists(hasText("Take ", substring = true), 5_000)
        picture("planner_missions")
        compose.onNodeWithText("Choose Blades").performClick()
        compose.onNodeWithText("Use Rare Blades").performClick()
        compose.waitUntilAtLeastOneExists(hasText("The ones ticked in Rare Blades"), 5_000)
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Count their charts as finished").performClick()
    }

    @Test
    fun theShoppingListAddsUpWhatQuestsAskFor() {
        open("shopping_list", "tools_reference")
        compose.waitUntilAtLeastOneExists(hasText("to get", substring = true), 10_000)
        compose.onNode(hasTextExactly("Torna")).performClick()
        val beastmeat = hasContentDescription("Have Feris Beastmeat")
        compose.waitUntilAtLeastOneExists(hasText("All quests"), 5_000)
        val list = compose.onAllNodes(hasScrollToNodeAction()).onFirst()
        compose.waitForIdle()
        list.performScrollToNode(beastmeat)
        compose.onNodeWithContentDescription("Show details of Feris Beastmeat").performClick()
        picture("shopping_list")
        compose.onNode(beastmeat).performClick()
        // What is in hand moves to the end.
        compose.waitUntil(5_000) {
            compose.onAllNodes(beastmeat and isOn()).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(beastmeat).fetchSemanticsNodes().isEmpty()
        }
        list.performScrollToNode(beastmeat)
        compose.onNode(beastmeat).assertIsOn()
        compose.onNode(beastmeat).performClick()
    }

    @Test
    fun aChestSaysWhatIsInItAndWhereItIs() {
        open("chests", "exploration")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        picture("chests")
        compose.onNode(hasSetTextAction()).performTextInput("near lyta oasis")
        val chest = hasContentDescription("Show details of Near Lyta Oasis")
        compose.waitUntilAtLeastOneExists(chest, 10_000)
        compose.onNode(chest).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Contents"))
        picture("chest_open")
        compose.onNodeWithText("Gormott: Upper Level Right").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Near Lyta Oasis (1)"), 10_000)
        waitForMapPicture()
        picture("chest_map")
    }

    @Test
    fun heartToHeartShowsWhatEachAnswerGives() {
        open("heart_to_hearts", "quests")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("sheba's dream")
        val talk = hasContentDescription("Show details of Sheba's Dream")
        compose.waitUntilAtLeastOneExists(talk, 10_000)
        compose.onNode(talk).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Answer 2: Say it would suit Brighid"))
        compose.onNodeWithText("Trust: Sheba +900, Brighid +100").assertIsDisplayed()
        picture("heart_to_heart_open")
    }

    @Test
    fun questShowsItsAnswersAndEndings() {
        open("quests_side", "quests")
        // Story order is what a list with chapters starts in.
        compose.waitUntilAtLeastOneExists(hasTextExactly("Chapter"), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("whereabouts unknown")
        val quest = hasContentDescription("Show details of Whereabouts Unknown")
        compose.waitUntilAtLeastOneExists(quest, 10_000)
        compose.onNode(quest).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Ending 2: Retreat first"))
        compose.onNodeWithText("Rewards for ending 2").performScrollTo().assertIsDisplayed()
        picture("quest_endings")
    }

    @Test
    fun hidingSpoilersBlanksThemOutUntilItIsTurnedOff() {
        fun pick(from: String, to: String) {
            open("settings")
            compose.onNodeWithText("Hide story spoilers").performScrollTo()
            compose.waitUntilAtLeastOneExists(hasText(from), 5_000)
            compose.onNodeWithText("Hide story spoilers").performClick()
            compose.waitUntilAtLeastOneExists(hasTextExactly(to))
            compose.onAllNodesWithText(to).onLast().performScrollTo().performClick()
            compose.waitForIdle()
        }
        try {
            pick("Off", "Chapter 3")
            picture("spoilers_setting")
            open("rare_blades", "blades_drivers")
            compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
            compose.onNode(hasSetTextAction()).performTextInput("story spoiler")
            compose.waitUntilAtLeastOneExists(hasText("Story spoiler, hidden until Chapter 7"), 10_000)
            picture("spoilers_blades")
            // A hidden entry leads to the chapter, and so does the menu.
            compose.onAllNodesWithText("Story spoiler, hidden until Chapter 7", useUnmergedTree = true).onFirst().performClick()
            compose.waitUntilAtLeastOneExists(hasText("Your chapter"))
            picture("chapter_picker")
            compose.onNodeWithText("Next chapter").performClick()
            compose.waitUntilDoesNotExist(hasText("Story spoiler, hidden until Chapter 4"), 10_000)
            compose.onNodeWithContentDescription("Open navigation menu").performClick()
            compose.waitUntilAtLeastOneExists(hasTestTag(drawerTag("chapter")))
            picture("chapter_menu")
            compose.onNodeWithTag(drawerTag("chapter")).performScrollTo().performClick()
            compose.waitUntilAtLeastOneExists(hasTextExactly("Chapter 3"))
            compose.onAllNodes(hasTextExactly("Chapter 3")).onLast().performClick()
            compose.waitForIdle()
            open("story")
            compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
            compose.onNode(hasSetTextAction()).performTextInput("hidden until chapter 4")
            compose.waitUntilAtLeastOneExists(hasText("Story spoiler, hidden until Chapter 4"), 10_000)
            picture("spoilers_story")
            open("maps", "exploration")
            compose.waitUntilAtLeastOneExists(hasText("Argentum Trade Guild"), 10_000)
            picture("spoilers_maps")
            open("affinity_charts", "blades_drivers")
            compose.waitUntilAtLeastOneExists(hasText("\u2588", substring = true), 10_000)
            picture("spoilers_charts")
            open("heart_to_hearts", "quests")
            compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
            compose.onNode(hasSetTextAction()).performTextInput("\u2588")
            compose.waitUntilAtLeastOneExists(hasContentDescription("Show details of", substring = true), 10_000)
            compose.onAllNodes(hasContentDescription("Show details of", substring = true)).onFirst().performClick()
            picture("spoilers_talks")
        } finally {
            pick("Chapter 3", "Off")
        }
        open("story")
        compose.onNode(hasSetTextAction()).performTextInput("elysium")
        compose.waitUntilAtLeastOneExists(hasText("Ride to Elysium"), 10_000)
    }

    /** Closing a section is remembered, a search looks inside it, and a link opens it. */
    @Test
    fun sectionsCloseAndTickAsOne() {
        fun banner(title: String, state: String) = hasText(title) and hasStateDescription(state)
        open("quests_side", "quests")
        compose.waitUntilAtLeastOneExists(banner("Chapter 2", "Expanded"), 10_000)
        compose.onNode(banner("Chapter 2", "Expanded")).performClick()
        compose.waitUntilAtLeastOneExists(banner("Chapter 2", "Collapsed"))
        picture("sections_one_closed")

        // Ticks the section, takes it back, then ticks and clears it.
        val all = hasContentDescription("All of Chapter 2")
        compose.onNode(all).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Undo"))
        picture("sections_ticked")
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 98 done"))
        compose.onNode(all).performClick()
        compose.waitUntilDoesNotExist(hasText("0 / 98 done"))
        compose.onNode(all).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Untick all of Chapter 2?"))
        compose.waitUntilDoesNotExist(hasText("Undo"))
        picture("sections_clear")
        compose.onNodeWithText("Untick all").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 98 done"))

        compose.onNodeWithContentDescription("Sections").performClick()
        compose.onNodeWithText("Collapse all").performClick()
        compose.waitUntilAtLeastOneExists(banner("Chapter 5", "Collapsed"))
        picture("sections_all_closed")
        open("home")
        compose.waitUntilAtLeastOneExists(hasText("Your progress"), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("whereabouts unknown")
        val hit = hasText("Whereabouts Unknown") and hasClickAction()
        compose.waitUntilAtLeastOneExists(hit, 10_000)
        compose.onAllNodes(hit).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Hide details of Whereabouts Unknown"), 10_000)
        picture("sections_opened_by_link")
        compose.onNodeWithContentDescription("Sections").performClick()
        picture("sections_menu")
        compose.onNodeWithText("Expand all").performClick()

        open("maps", "exploration")
        val region = "Argentum Trade Guild"
        compose.waitUntilAtLeastOneExists(banner(region, "Expanded"), 10_000)
        compose.onNode(banner(region, "Expanded")).performClick()
        compose.waitUntilAtLeastOneExists(banner(region, "Collapsed"))
        picture("sections_maps")
        compose.onNode(banner(region, "Collapsed")).performClick()
        compose.waitUntilAtLeastOneExists(banner(region, "Expanded"))
    }

    @Test
    fun aWholeRingUnlocksAtOnce() {
        open("affinity_charts", "blades_drivers")
        compose.waitUntilAtLeastOneExists(hasText("Mythra"), 10_000)
        compose.onNodeWithText("Mythra").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 44 unlocked"))
        val chart = hasContentDescription("Affinity chart of Mythra", substring = true)
        compose.onNode(chart).performTouchInput {
            click(ChartGeometry(Size(width.toFloat(), height.toFloat())).nodeCenter(spoke = 0, ring = 2))
        }
        compose.waitUntilAtLeastOneExists(hasText("Unlock whole ring"))
        picture("chart_unlocks")
        compose.onNodeWithText("Unlock whole ring").performScrollTo().performClick()
        compose.waitUntilDoesNotExist(hasText("0 / 44 unlocked"))
        compose.waitUntilAtLeastOneExists(hasText("in Ring 2", substring = true))
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(chart)
        picture("chart_ring_unlocked")
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 44 unlocked"))

        val box = hasContentDescription("All of", substring = true)
        val list = compose.onAllNodes(hasScrollToNodeAction()).onFirst()
        list.performScrollToNode(box)
        compose.onAllNodes(box).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText("5 / 44 unlocked"))
        picture("chart_section_unlocked")
        compose.onAllNodes(box).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Lock all"))
        compose.onNodeWithText("Lock all").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 44 unlocked"))

        open("driver_charts", "blades_drivers")
        compose.waitUntilAtLeastOneExists(box, 10_000)
        picture("driver_sections")
    }

    /** Torna shares its screens with the main game, so its links have to stay on its own charts and maps. */
    @Test
    fun tornaKeepsToItsOwnChartsAndMaps() {
        open("torna_characters", "torna")
        val jin = hasContentDescription("Show details of Jin")
        compose.waitUntilAtLeastOneExists(jin, 10_000)
        compose.onNode(jin).performClick()
        picture("torna_character_open")
        compose.onNodeWithText("Open affinity chart").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 44 unlocked"), 10_000)
        compose.waitUntilDoesNotExist(hasText("Open affinity chart"))
        picture("torna_chart")
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Hide details of Jin"), 10_000)

        open("torna_secrets", "torna")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("titan's ulcer")
        val stone = hasContentDescription("Show details of Barney Stone at Titan's Ulcer")
        compose.waitUntilAtLeastOneExists(stone, 10_000)
        compose.onNode(stone).performClick()
        val spot = hasTextExactly("Dannagh Region") and hasClickAction()
        compose.waitUntilAtLeastOneExists(spot)
        picture("torna_secret_open")
        compose.onNode(spot).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Barney Stone at Titan's Ulcer (1)"), 10_000)
        waitForMapPicture()
        picture("torna_map_point")

        compose.onNodeWithContentDescription("All maps").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Aletta Region"), 10_000)
        listOf("Aletta Region", "Lasaria Region").forEach { name ->
            compose.onNodeWithText(name).performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Map of $name", substring = true), 10_000)
            waitForMapPicture()
            picture("torna_map_${name.substringBefore(' ').lowercase()}")
            Espresso.pressBack()
        }

        open("torna_quests", "torna")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("to cross a desert")
        val quest = hasContentDescription("Show details of To Cross a Desert")
        compose.waitUntilAtLeastOneExists(quest, 10_000)
        compose.onNode(quest).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Collect 5x Tawny Carrot", substring = true))
        picture("torna_quest_open")
        compose.onNode(hasText("Collect 5x Tawny Carrot", substring = true)).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Torna Collectibles"), 10_000)
        picture("torna_quest_item")
    }

    @Test
    fun anItemIsPickedOutOnTheMap() {
        open("collectibles", "items_shops")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("ruby mangosteen")
        val details = hasContentDescription("Show details of Ruby Mangosteen")
        compose.waitUntilAtLeastOneExists(details, 10_000)
        compose.onNode(details).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Uraya: Stomach (9)"))
        picture("item_maps")
        compose.onNodeWithText("Uraya: Stomach (9)").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Ruby Mangosteen (9)"), 10_000)
        waitForMapPicture()
        picture("map_item")
        compose.onNodeWithText("Ruby Mangosteen (9)").performClick()
        compose.waitUntilDoesNotExist(hasText("Ruby Mangosteen (9)"))
        // Back returns to the item, not to the list of maps.
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasText("ruby mangosteen"), 10_000)

        open("salvage", "exploration")
        val point = hasContentDescription("Show details of Goldmouth Flight Deck")
        compose.waitUntilAtLeastOneExists(point, 10_000)
        compose.onNode(point).performClick()
        val spot = hasText("Argentum: Flight Deck")
        compose.waitUntilAtLeastOneExists(spot)
        compose.onNode(spot).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Goldmouth Flight Deck (1)"), 10_000)
        waitForMapPicture()
        picture("map_salvage")
    }

    @Test
    fun aShopOnTheMapLinksToItsEntryAndBack() {
        open("maps", "exploration")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("lily's aux")
        compose.waitUntilAtLeastOneExists(hasText("1 found"), 10_000)
        compose.onNodeWithText("Torigoth, Upper Level").performClick()
        waitForMapPicture()
        picture("map_shop")
        val townMap = hasContentDescription("Map of Torigoth, Upper Level", substring = true)
        compose.onNode(townMap).performTouchInput { click(center) }
        compose.waitUntilAtLeastOneExists(hasText("Open in Shops"), 10_000)
        picture("map_shop_entry")
        compose.onNode(hasText("Gormott: Torigoth, Upper Level") and hasClickAction()).performScrollTo().performClick()
        // Back on the map without the entry it was just opened from.
        compose.waitUntilDoesNotExist(hasText("Open in Shops"), 10_000)
        compose.waitUntilAtLeastOneExists(hasText("Lily's Aux Cores (1)"), 10_000)
        picture("map_town")
    }

    /** Lists whose entries are of different kinds show an icon for each. */
    @Test
    fun listsShowWhatKindOfThingEachEntryIs() {
        listOf("shops", "accessories", "collectibles", "pouch_items").forEach { list ->
            open(list, "items_shops")
            compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
            compose.waitForIdle()
            picture("icons_$list")
        }
        listOf("rare_blades", "affinity_charts", "driver_arts").forEach { list ->
            open(list, "blades_drivers")
            compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
            compose.waitForIdle()
            picture("icons_$list")
        }
        compose.onNodeWithContentDescription("Open navigation menu").performClick()
        compose.waitForIdle()
        picture("icons_menu")
    }

    /** Enemies start hidden, and are still picked out when a search or a link asks for them. */
    @Test
    fun anEnemyIsPickedOutOnTheMap() {
        open("maps", "exploration")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("sniping brent")
        compose.waitUntilAtLeastOneExists(hasText("found", substring = true), 10_000)
        compose.onNodeWithText("Upper Level Left").performClick()
        waitForMapPicture()
        picture("map_enemy")
        open("bestiary", "tools_reference")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("soothsayer gerald")
        val details = hasContentDescription("Show details of Soothsayer Gerald")
        compose.waitUntilAtLeastOneExists(details, 10_000)
        compose.onNode(details).performClick()
        val spot = hasText("Uraya: ", substring = true) and hasClickAction()
        compose.waitUntilAtLeastOneExists(spot)
        compose.onAllNodes(spot).onFirst().performScrollTo().performClick()
        waitForMapPicture()
        compose.onNode(hasContentDescription("Map of ", substring = true)).performTouchInput { click(center) }
        compose.waitUntilAtLeastOneExists(hasText("On this spot"), 10_000)
        compose.onNodeWithText("Only in falling leaves weather").assertIsDisplayed()
        picture("map_enemy_card")
    }

    @Test
    fun aLinkIntoTheSameListClearsItsSearch() {
        open("quests_side", "quests")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("tirkin suppression")
        val details = hasContentDescription("Show details of Tirkin Suppression")
        compose.waitUntilAtLeastOneExists(details, 10_000)
        compose.onNode(details).performClick()
        val needed = hasText("Part of \"Bana's Secret Treasure\"")
        compose.waitUntilAtLeastOneExists(needed)
        compose.onNode(needed).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Side Quests"), 10_000)
        compose.onNodeWithText("Open in Side Quests").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Hide details of Bana's Secret Treasure"), 10_000)
        picture("quest_link_same_list")
    }

    @Test
    fun aChartRequirementOpensWhatItNames() {
        open("affinity_charts", "blades_drivers")
        compose.waitUntilAtLeastOneExists(hasText("Pyra"), 10_000)
        compose.onNodeWithText("Pyra").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 44 unlocked"))
        val needed = hasText("Defeat 4x Vay Taos")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(needed)
        picture("chart_links")
        compose.onNode(needed, useUnmergedTree = true).performFirstLinkClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in ", substring = true), 10_000)
        picture("chart_link_open")
        // The name opened its entry rather than unlocking the row it stands in.
        Espresso.pressBack()
        compose.waitUntilDoesNotExist(hasText("Open in ", substring = true))
        compose.onNodeWithText("0 / 44 unlocked").assertExists()
    }

    @Test
    fun aRecipeOpensEntryAfterEntry() {
        open("collectibles", "items_shops")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("volff fang")
        val details = hasContentDescription("Show details of Volff Fang")
        compose.waitUntilAtLeastOneExists(details, 10_000)
        compose.onNode(details).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Rip Volff"))
        compose.onNodeWithText("Rip Volff").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Bestiary"), 10_000)
        picture("enemy_sheet")
        compose.onNode(hasContentDescription("Close Rip Volff")).performClick()
        compose.waitUntilDoesNotExist(hasText("Open in Bestiary"))

        open("favorite_items", "blades_drivers")
        val rex = hasContentDescription("Show details of Rex")
        compose.waitUntilAtLeastOneExists(rex, 10_000)
        compose.onNode(rex).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Pan-Fried Tartari"))
        picture("favorite_links")
        compose.onNodeWithText("Pan-Fried Tartari").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Pouch Items"), 10_000)
        picture("recipe_sheet")
        // Several names on one line: each is a link of its own.
        compose.onNode(hasText("Meaty Carrot", substring = true)).performFirstLinkClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Collectibles"), 10_000)
        picture("recipe_sheet_second")
        Espresso.pressBack()
        compose.waitUntilAtLeastOneExists(hasText("Open in Pouch Items"))
        Espresso.pressBack()
        compose.waitUntilDoesNotExist(hasText("Open in Pouch Items"))
    }

    @Test
    fun comboFinderNarrowsToTheTeam() {
        open("blade_combos", "tools_reference")
        compose.waitUntilAtLeastOneExists(hasText("All ", substring = true), 10_000)
        compose.onNode(hasText("Fire") and isSelectable()).performClick().assertIsSelected()
        compose.onNode(hasText("Water") and isSelectable()).performClick()
        compose.waitUntilAtLeastOneExists(hasText("with these elements", substring = true))
        compose.onNodeWithText("Clear").assertIsDisplayed()
        picture("combos_filtered")
    }

    @Test
    fun salvagePointShowsOddsPerCylinder() {
        open("salvage", "exploration")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Show details of", substring = true), 10_000)
        compose.onAllNodesWithContentDescriptionPart("Show details of").onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Premium"))
        picture("salvage_open")
        compose.onNodeWithText("Premium").performClick().assertIsSelected()
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.onAllNodesWithContentDescriptionPart(part: String) =
    onAllNodes(hasContentDescription(part, substring = true))
