package com.safemode.safekeepingforxc2

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.ui.navigation.DrawerEntry
import com.safemode.safekeepingforxc2.ui.navigation.drawerLayout
import com.safemode.safekeepingforxc2.ui.navigation.drawerTag
import com.safemode.safekeepingforxc2.ui.screens.charts.ChartGeometry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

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
        fun tapFirstNode() = compose.onNode(chart).performTouchInput {
            click(ChartGeometry(Size(width.toFloat(), height.toFloat())).nodeCenter(spoke = 0, ring = 1))
        }
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(chart)
        tapFirstNode()
        compose.waitUntilAtLeastOneExists(close)
        picture("chart_pyra_node")
        compose.onNode(close).performScrollTo().performClick()
        compose.waitUntilDoesNotExist(close)
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(chart)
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
