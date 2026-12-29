package com.safemode.safekeepingforxc2

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.ui.navigation.DrawerEntry
import com.safemode.safekeepingforxc2.ui.navigation.drawerLayout
import com.safemode.safekeepingforxc2.ui.navigation.drawerTag
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A section with nothing left to do starts closed. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FinishedSectionsTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** The arrows on rows say the same but have no text, and the drawer's groups wait to the left of the screen. */
    private val isHeader = SemanticsMatcher("is a section header") {
        SemanticsProperties.Text in it.config && it.boundsInRoot.left >= 0
    }

    private fun header(title: String, state: String) = isHeader and hasText(title) and hasStateDescription(state)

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
        compose.waitForIdle()
    }

    private fun reopen(route: String) {
        open("home")
        open(route)
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, 10_000)

    private fun box(section: String) = hasContentDescription("All of $section")

    private fun finish(section: String) {
        waitFor(box(section))
        compose.onNode(box(section)).performClick()
        waitFor(hasText("Undo"))
    }

    private fun clear(section: String) {
        compose.onNode(box(section)).performClick()
        waitFor(hasText("Untick all"))
        compose.onNodeWithText("Untick all").performClick()
        compose.waitUntilDoesNotExist(hasText("Untick all"), 5_000)
    }

    private fun picture(name: String) {
        compose.waitForIdle()
        Thread.sleep(200)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val folder = File(instrumentation.targetContext.filesDir, "screens").apply { mkdirs() }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(bitmap, bitmap.width * 2 / 5, bitmap.height * 2 / 5, true)
        File(folder, "finished_$name.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun aFinishedSectionStartsClosed() {
        listOf("quests_side", "quests_blade", "heart_to_hearts", "merc_missions", "salvage", "driver_charts").forEach { route ->
            open(route)
            waitFor(hasContentDescription("All of ", substring = true))
            val section = compose.onAllNodes(hasContentDescription("All of ", substring = true)).onFirst().fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription].first().removePrefix("All of ")
            finish(section)
            // Not while the player is looking at it.
            compose.onNode(header(section, "Expanded")).assertExists(route)

            reopen(route)
            waitFor(header(section, "Collapsed"))
            waitFor(isHeader and hasStateDescription("Expanded"))
            picture(route)

            // Opening it holds for the visit.
            compose.onNode(header(section, "Collapsed")).performClick()
            waitFor(header(section, "Expanded"))
            reopen(route)
            waitFor(header(section, "Collapsed"))

            clear(section)
            reopen(route)
            waitFor(header(section, "Expanded"))
        }
    }

    @Test
    fun theTimelineAndOtherOrdersFollow() {
        val section = "Chapter 1"
        // The timeline's first chapter is made up of the entries of these two lists.
        listOf("heart_to_hearts", "quests_side").forEach { route ->
            open(route)
            finish(section)
        }
        open("chapter_timeline")
        waitFor(header(section, "Collapsed"))
        compose.onNode(header("Chapter 2", "Expanded")).assertExists()
        picture("timeline")
        compose.onNode(header(section, "Collapsed")).performClick()
        waitFor(header(section, "Expanded"))

        open("quests_side")
        waitFor(header(section, "Collapsed"))
        fun order(from: String, to: String) {
            compose.onNode(hasTextExactly(from) and hasClickAction()).performClick()
            waitFor(hasText(to) and hasClickAction())
            compose.onNode(hasText(to) and hasClickAction()).performClick()
            compose.waitForIdle()
        }
        order("Chapter", "By name")
        waitFor(isHeader and hasStateDescription("Expanded"))
        order("A-Z", "Earliest in the story first")
        waitFor(header(section, "Collapsed"))

        // A search result opens the section it is in.
        open("home")
        compose.onNode(hasSetTextAction()).performTextInput(QUEST)
        val hit = hasText(QUEST) and hasClickAction() and hasSetTextAction().not()
        waitFor(hit)
        compose.onAllNodes(hit).onFirst().performClick()
        waitFor(hasContentDescription("Hide details of $QUEST"))
        compose.onNode(header(section, "Expanded")).assertExists()

        clear(section)
        open("heart_to_hearts")
        waitFor(header(section, "Collapsed"))
        clear(section)
    }

    private companion object {
        const val QUEST = "Better Late Than Never"
    }
}
