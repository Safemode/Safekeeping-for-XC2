package com.safemode.safekeepingforxc2

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.ui.navigation.drawerTag
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The Story Walkthrough opens where the player is. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WalkthroughScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** The arrows on rows say the same but have no text, and the drawer's groups wait to the left of the screen. */
    private val isHeader = SemanticsMatcher("is a section header") {
        SemanticsProperties.Text in it.config && it.boundsInRoot.left >= 0
    }

    private val firstChapterBox = hasContentDescription("All of Chapter 1", substring = true)

    private fun header(chapter: String, state: String) = isHeader and hasText(chapter, substring = true) and hasStateDescription(state)

    private fun open(route: String) {
        compose.onNodeWithContentDescription("Open navigation menu").performClick()
        compose.waitForIdle()
        val row = compose.onNodeWithTag(drawerTag(route))
        // Settings stands below the part of the menu that scrolls.
        if (route != "settings") row.performScrollTo()
        row.performClick()
        compose.waitForIdle()
    }

    private fun openStory() {
        open("home")
        open("story")
        compose.waitUntilAtLeastOneExists(isHeader and hasStateDescription("Expanded"), 10_000)
    }

    /** The open chapters on screen. */
    private fun openChapters(): List<String> = compose.onAllNodes(isHeader and hasStateDescription("Expanded")).fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.Text].first().text.substringBefore(':') }

    private fun assertAtTop(chapter: String) {
        compose.waitForIdle()
        val top = compose.onAllNodes(hasScrollToIndexAction()).onFirst().fetchSemanticsNode().boundsInRoot.top
        assertEquals(top, compose.onNode(header(chapter, "Expanded")).fetchSemanticsNode().boundsInRoot.top, 1.5f)
    }

    private fun setSpoilers(from: String, to: String) {
        open("settings")
        compose.onNodeWithText("Hide story spoilers").performScrollTo()
        compose.waitUntilAtLeastOneExists(hasText(from), 5_000)
        compose.onNodeWithText("Hide story spoilers").performClick()
        compose.waitUntilAtLeastOneExists(hasTextExactly(to))
        compose.onAllNodesWithText(to).onLast().performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun picture(name: String) {
        compose.waitForIdle()
        Thread.sleep(200)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(instrumentation.targetContext.filesDir, "screens").apply { mkdirs() }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(bitmap, bitmap.width * 2 / 5, bitmap.height * 2 / 5, true)
        File(folder, "walkthrough_$name.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Both tests finish the first chapter. */
    @After
    fun untickTheFirstChapter() {
        openStory()
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(firstChapterBox)
        compose.onNode(firstChapterBox).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Untick all"), 5_000)
        compose.onNodeWithText("Untick all").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 85 done"), 5_000)
    }

    @Test
    fun itOpensAtTheFirstUnfinishedChapter() {
        openStory()
        assertEquals(listOf("Chapter 1"), openChapters())
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        picture("start")
        val list = compose.onAllNodes(hasScrollToIndexAction()).onFirst()
        list.performScrollToNode(header("Chapter 2", "Collapsed"))
        list.performScrollToIndex(0)

        // Finishing the chapter changes nothing until the next visit.
        compose.onNode(firstChapterBox).performClick()
        compose.waitUntilAtLeastOneExists(hasText("10 / 85 done"), 5_000)
        assertEquals(listOf("Chapter 1"), openChapters())
        openStory()
        assertEquals(listOf("Chapter 2"), openChapters())
        assertAtTop("Chapter 2")
        picture("next")

        // Neither does opening another one.
        compose.onNode(header("Chapter 2", "Expanded")).performClick()
        compose.waitUntilAtLeastOneExists(header("Chapter 4", "Collapsed"), 5_000)
        compose.onNode(header("Chapter 4", "Collapsed")).performClick()
        compose.waitUntilAtLeastOneExists(header("Chapter 4", "Expanded"), 5_000)
        openStory()
        assertEquals(listOf("Chapter 2"), openChapters())
        assertAtTop("Chapter 2")

        // A search finds what is in a closed chapter.
        open("home")
        compose.onNode(hasSetTextAction()).performTextInput("ride to elysium")
        val hit = hasText("Ride to Elysium") and hasClickAction()
        compose.waitUntilAtLeastOneExists(hit, 10_000)
        compose.onAllNodes(hit).onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Hide details of Ride to Elysium"), 10_000)
        assertEquals(1, openChapters().size)
        compose.onNode(header("Chapter 2", "Expanded")).assertDoesNotExist()
        picture("link")
    }

    @Test
    fun aHiddenChapterStaysOpenOnceItIsReached() {
        try {
            setSpoilers("Off", "Chapter 1")
            openStory()
            compose.onNode(firstChapterBox).performClick()
            compose.waitUntilAtLeastOneExists(hasText("10 / 85 done"), 5_000)
            openStory()
            assertEquals(listOf("Chapter 2"), openChapters())
            compose.onNodeWithText("Chapter 2: Aptitude").assertDoesNotExist()
            picture("hidden")
            compose.onAllNodesWithText("Story spoiler, hidden until Chapter 2", useUnmergedTree = true).onFirst().performClick()
            compose.waitUntilAtLeastOneExists(hasText("Your chapter"))
            compose.onNodeWithText("Next chapter").performClick()
            compose.waitUntilAtLeastOneExists(header("Chapter 2: Aptitude", "Expanded"), 10_000)
            assertEquals(listOf("Chapter 2"), openChapters())
            picture("uncovered")
        } finally {
            setSpoilers("Chapter 2", "Off")
        }
    }
}
