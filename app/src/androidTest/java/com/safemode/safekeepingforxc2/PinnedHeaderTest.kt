package com.safemode.safekeepingforxc2

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.ui.navigation.DrawerEntry
import com.safemode.safekeepingforxc2.ui.navigation.drawerLayout
import com.safemode.safekeepingforxc2.ui.navigation.drawerTag
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The header of the section on screen stays at the top of its list. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PinnedHeaderTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** The arrows on rows say the same but have no text, and the drawer's groups wait to the left of the screen. */
    private val isHeader = SemanticsMatcher("is a section header") {
        SemanticsProperties.Text in it.config && it.boundsInRoot.left >= 0
    }
    private val open = isHeader and hasStateDescription("Expanded")
    private val closed = isHeader and hasStateDescription("Collapsed")
    private val anyHeader = open or closed

    private val list get() = compose.onAllNodes(hasScrollToIndexAction()).onFirst()

    private fun open(route: String) {
        compose.onNodeWithContentDescription("Open navigation menu").performClick()
        compose.waitForIdle()
        val row = hasTestTag(drawerTag(route))
        if (compose.onAllNodes(row).fetchSemanticsNodes().isEmpty()) {
            val group = drawerLayout.filterIsInstance<DrawerEntry.Group>().first { it.destinations.any { screen -> screen.route == route } }
            compose.onNodeWithTag(drawerTag(group.id)).performScrollTo().performClick()
            compose.waitUntilAtLeastOneExists(row)
        }
        compose.onNode(row).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasScrollToIndexAction(), 10_000)
    }

    /** What the header at the very top of the list says, or null when there is none there. */
    private fun pinned(header: SemanticsMatcher = anyHeader, within: Float = 1.5f): String? {
        compose.waitForIdle()
        val top = list.fetchSemanticsNode().boundsInRoot.top
        return compose.onAllNodes(header).fetchSemanticsNodes().firstOrNull { abs(it.boundsInRoot.top - top) < within }
            ?.config?.getOrNull(SemanticsProperties.Text)?.first()?.text
    }

    private fun boundsOf(matcher: SemanticsMatcher): Rect = compose.onNode(matcher).fetchSemanticsNode().boundsInRoot

    private fun picture(name: String) {
        compose.waitForIdle()
        Thread.sleep(200)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(instrumentation.targetContext.filesDir, "screens").apply { mkdirs() }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(bitmap, bitmap.width * 2 / 5, bitmap.height * 2 / 5, true)
        File(folder, "pinned_$name.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun sectionsMenu(choice: String) {
        compose.onNodeWithContentDescription("Sections").performClick()
        compose.onNodeWithText(choice).performClick()
        compose.waitForIdle()
    }

    @Test
    fun theHeaderFollowsTheSectionOnScreen() {
        open("bestiary")
        compose.waitUntilAtLeastOneExists(anyHeader, 10_000)
        assertEquals("the search field is above it", null, pinned())
        list.performScrollToIndex(6)
        assertEquals("Argentum Trade Guild", pinned())
        list.performScrollToIndex(40)
        val next = pinned()
        assertTrue("$next", next != null && next != "Argentum Trade Guild")
        picture("bestiary")
        list.performScrollToIndex(0)
        assertEquals(null, pinned())
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    fun everyListWithSectionsPinsThem() {
        listOf("quests_side", "salvage", "maps", "driver_charts", "whats_next", "chapter_timeline", "skill_planner").forEach { route ->
            open(route)
            compose.waitUntilAtLeastOneExists(anyHeader, 10_000)
            // With nothing ticked, only the first step of the story is open.
            if (route == "whats_next") compose.onNodeWithText("Waiting for something else").performClick()
            compose.waitForIdle()
            list.performScrollToIndex(7)
            assertNotNull(route, pinned())
            picture(route)
        }
        open("blade_combos")
        val finisher = hasText("Ends in", substring = true)
        compose.waitUntilAtLeastOneExists(finisher, 10_000)
        list.performScrollToIndex(4)
        // Without a tap to close it the header is no node of its own, so this is its text, a little further in.
        assertNotNull(pinned(finisher, within = 40f))

        open("affinity_charts")
        compose.waitUntilAtLeastOneExists(hasText("Pyra"), 10_000)
        compose.onNodeWithText("Pyra").performClick()
        compose.waitUntilAtLeastOneExists(anyHeader, 10_000)
        list.performScrollToIndex(5)
        assertEquals("Affinity", pinned())
        picture("chart")
    }

    @Test
    fun closingAPinnedSectionKeepsItOnScreen() {
        open("chests")
        compose.waitUntilAtLeastOneExists(anyHeader, 10_000)
        list.performScrollToIndex(60)
        val section = pinned()!!
        compose.onNode(hasText(section) and open).performClick()
        compose.waitUntilAtLeastOneExists(hasText(section) and closed, 5_000)
        assertEquals(section, pinned())
        picture("closed")
        compose.onNode(hasText(section) and closed).performClick()
        compose.waitUntilAtLeastOneExists(hasText(section) and open, 5_000)

        list.performScrollToIndex(60)
        sectionsMenu("Collapse all")
        compose.waitUntilDoesNotExist(open, 5_000)
        compose.onNode(hasText(section) and closed).assertIsDisplayed()

        // Closed, the list is about as tall as the screen, where its end must not run on past the first section.
        repeat(5) { list.performTouchInput { swipeUp() } }
        compose.waitForIdle()
        picture("all_closed")
        val top = list.fetchSemanticsNode().boundsInRoot.top
        val first = compose.onAllNodes(closed).fetchSemanticsNodes().sortedBy { it.boundsInRoot.top }
        assertTrue("the rows still fill the list", first.size > 8 && first.first().boundsInRoot.top <= top + 1.5f)
        sectionsMenu("Expand all")
    }

    /** Ticked rows stay in view until the list is left, so there is nothing to scroll for. */
    @Test
    fun tickingAPinnedSectionLeavesTheListWhereItIs() {
        open("quests_side")
        compose.waitUntilAtLeastOneExists(anyHeader, 10_000)
        list.performScrollToIndex(24)
        assertEquals("Chapter 3", pinned())
        val rows = hasContentDescription("Show details of", substring = true)
        fun places() = compose.onAllNodes(rows).fetchSemanticsNodes().map { it.boundsInRoot }
        val before = places()
        compose.onNode(hasContentDescription("All of Chapter 3")).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Undo"), 5_000)
        assertEquals("Chapter 3", pinned())
        assertEquals(before, places())
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 98 done"), 5_000)
    }

    @Test
    fun aRowOpenedByALinkIsClearOfTheHeader() {
        compose.waitUntilAtLeastOneExists(hasText("Your progress"), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("rotbart")
        val hit = hasText("Territorial Rotbart") and hasClickAction()
        compose.waitUntilAtLeastOneExists(hit, 10_000)
        picture("search")
        compose.onAllNodes(hit).onFirst().performClick()
        val details = hasContentDescription("Hide details of Territorial Rotbart")
        compose.waitUntilAtLeastOneExists(details, 10_000)
        val section = pinned()!!
        val header = boundsOf(hasText(section) and open)
        assertTrue("${boundsOf(details)} is under $header", boundsOf(details).top >= header.bottom)
        assertTrue("${boundsOf(details)} is far from $header", boundsOf(details).top < header.bottom + header.height * 2)
        picture("link")
    }
}
