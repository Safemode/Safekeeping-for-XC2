package com.safemode.safekeepingforxc2

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.ui.navigation.DrawerEntry
import com.safemode.safekeepingforxc2.ui.navigation.drawerLayout
import com.safemode.safekeepingforxc2.ui.navigation.drawerTag
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The map button in the top bar. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MapButtonTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val button = hasContentDescription("Open the map")
    private val anyMap = hasContentDescription("Map of ", substring = true)
    private val search = hasSetTextAction()

    private fun open(route: String) {
        compose.onNodeWithContentDescription("Open navigation menu").performClick()
        compose.waitForIdle()
        val row = hasTestTag(drawerTag(route))
        if (compose.onAllNodes(row).fetchSemanticsNodes().isEmpty()) {
            val group = drawerLayout.filterIsInstance<DrawerEntry.Group>().first { it.destinations.any { screen -> screen.route == route } }
            compose.onNodeWithTag(drawerTag(group.id)).performScrollTo().performClick()
            compose.waitUntilAtLeastOneExists(row)
        }
        // Settings stands below the part of the menu that scrolls.
        compose.onNode(row).apply { if (route != "settings") performScrollTo() }.performClick()
        compose.waitForIdle()
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, 10_000)

    private fun tapButton() {
        waitFor(button)
        compose.onNode(button).performClick()
        compose.waitForIdle()
    }

    /** Picks a map from the list, by a search that is cleared again on the way out. */
    private fun pickMap(name: String) {
        waitFor(hasText("Search maps or items"))
        compose.onNode(search).performTextInput(name)
        val row = hasText(name) and hasClickAction() and search.not()
        waitFor(row)
        compose.onAllNodes(row).onFirst().performClick()
        waitFor(anyMap)
    }

    private fun setSpoilers(from: String, to: String) {
        open("settings")
        compose.onNodeWithText("Hide story spoilers").performScrollTo()
        waitFor(hasText(from))
        compose.onNodeWithText("Hide story spoilers").performClick()
        compose.waitUntilAtLeastOneExists(hasTextExactly(to))
        compose.onAllNodesWithText(to).onLast().performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun picture(name: String) {
        compose.waitUntilDoesNotExist(hasStateDescription("Loading the picture"), 10_000)
        compose.waitForIdle()
        Thread.sleep(300)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(instrumentation.targetContext.filesDir, "screens").apply { mkdirs() }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(bitmap, bitmap.width * 2 / 5, bitmap.height * 2 / 5, true)
        File(folder, "button_$name.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun itOpensTheLastMapAndBackReturns() {
        open("quests_side")
        val quest = hasContentDescription("Show details of Hide and Seek")
        waitFor(search)
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(quest)
        compose.onNode(quest).performClick()
        val openQuest = hasContentDescription("Hide details of Hide and Seek")
        waitFor(openQuest)
        picture("list")

        tapButton()
        compose.waitUntilDoesNotExist(button, 5_000)
        val town = "Torigoth, Upper Level"
        // Another map may be left from before.
        if (compose.onAllNodes(anyMap).fetchSemanticsNodes().isNotEmpty()) compose.onNodeWithContentDescription("All maps").performClick()
        pickMap(town)
        repeat(3) { compose.onNodeWithContentDescription("Zoom in").performClick() }
        picture("map_left")
        val left = compose.onNode(anyMap).fetchSemanticsNode().config[SemanticsProperties.ContentDescription]

        // Back to the list of maps, its search, and then the quest as it was.
        repeat(3) {
            if (compose.onAllNodes(openQuest).fetchSemanticsNodes().isEmpty()) Espresso.pressBack()
            compose.waitForIdle()
        }
        waitFor(openQuest)
        compose.onNode(openQuest).assertIsDisplayed()

        // From elsewhere it is the same map, and one step back.
        open("home")
        tapButton()
        waitFor(anyMap)
        assertEquals(left, compose.onNode(anyMap).fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
        picture("map_again")
        Espresso.pressBack()
        waitFor(hasText("Your progress"))
        compose.onNode(anyMap).assertDoesNotExist()
    }

    @Test
    fun tornaHasItsOwn() {
        open("torna_story")
        tapButton()
        waitFor(hasTextExactly("Torna Maps"))
        compose.onNode(button).assertDoesNotExist()
        picture("torna")
        Espresso.pressBack()
        waitFor(hasTextExactly("Torna Story"))
    }

    @Test
    fun aMapThatGivesAwayTheStoryGivesWayToTheList() {
        open("maps")
        pickMap("Hangar")
        try {
            setSpoilers("Off", "Chapter 1")
            tapButton()
            waitFor(hasText("Search maps or items"))
            compose.onNode(anyMap).assertDoesNotExist()
            // One step back, as the list is all that was opened.
            Espresso.pressBack()
            waitFor(hasText("Hide story spoilers"))
        } finally {
            setSpoilers("Chapter 1", "Off")
        }
    }

    @Test
    fun settingsTurnsItOff() {
        open("settings")
        val switch = hasText("Show map button") and isToggleable()
        waitFor(button)
        compose.onNode(switch).performScrollTo()
        picture("settings")
        compose.onNode(switch).performClick()
        compose.waitUntilDoesNotExist(button, 5_000)
        open("home")
        compose.onNode(button).assertDoesNotExist()
        open("settings")
        compose.onNode(switch).performScrollTo().performClick()
        waitFor(button)
    }
}
