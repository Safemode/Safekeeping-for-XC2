package com.safemode.safekeepingforxc2

import android.app.UiAutomation
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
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
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.safemode.safekeepingforxc2.ui.navigation.drawerTag
import com.safemode.safekeepingforxc2.ui.screens.maps.LEGEND_TAG
import java.io.File
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Turns the device with something open, on a phone and on a tablet. The size is changed for the test and put back, so
 * both run on any emulator.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(Parameterized::class)
class RotationTest(private val device: Device) {

    enum class Device(val size: String, val density: Int) { PHONE("1080x2400", 420), TABLET("1600x2560", 320) }

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Before
    fun setUp() {
        shell("wm size ${device.size}")
        shell("wm density ${device.density}")
        turn(sideways = false)
    }

    @After
    fun tearDown() {
        shell("wm size reset")
        shell("wm density reset")
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        settle()
    }

    private fun shell(command: String) {
        // Read to its end, which is when the command has finished.
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }

    /** [device]'s sizes are upright, so a quarter turn is sideways on both. */
    private fun turn(sideways: Boolean) {
        instrumentation.uiAutomation.setRotation(if (sideways) UiAutomation.ROTATION_FREEZE_90 else UiAutomation.ROTATION_FREEZE_0)
        settle()
        compose.waitUntil(10_000) {
            val root = compose.onAllNodes(hasContentDescription("Open navigation menu")).fetchSemanticsNodes().firstOrNull()?.root
            root != null && compose.activity.resources.displayMetrics.run { widthPixels > heightPixels } == sideways
        }
    }

    /** The activity is replaced a moment after the turn, which the compose clock knows nothing about. */
    private fun settle() {
        Thread.sleep(1_500)
        compose.waitForIdle()
    }

    private fun picture(name: String) {
        compose.waitForIdle()
        Thread.sleep(150)
        val folder = File(instrumentation.targetContext.filesDir, "screens").apply { mkdirs() }
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(bitmap, bitmap.width * 2 / 5, bitmap.height * 2 / 5, true)
        File(folder, "turned_${device.name.lowercase()}_$name.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun open(route: String, group: String) {
        compose.onNodeWithContentDescription("Open navigation menu").performClick()
        compose.waitForIdle()
        val row = hasTestTag(drawerTag(route))
        if (compose.onAllNodes(row).fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithTag(drawerTag(group)).performScrollTo().performClick()
            compose.waitUntilAtLeastOneExists(row)
        }
        compose.onNode(row).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun openMap(search: String) {
        open("maps", "exploration")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput(search)
        compose.waitUntilAtLeastOneExists(hasText("1 found"), 10_000)
        compose.onNode(hasText("1 found")).performClick()
        waitForMap()
    }

    private fun waitForMap() {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Map of", substring = true), 10_000)
        compose.waitUntilDoesNotExist(hasStateDescription("Loading the picture"), 10_000)
    }

    private fun boundsOf(matcher: SemanticsMatcher): List<Rect> = compose.onAllNodes(matcher).fetchSemanticsNodes().map { it.boundsInRoot }

    /** Every button of a map can be tapped, wherever it is: none lies on another or under [panel]. */
    private fun assertButtonsAreClear(panel: SemanticsMatcher? = null) {
        val buttons = listOf("Zoom in", "Zoom out", "Show the whole map", " the legend").map { name ->
            val button = hasContentDescription(name, substring = true)
            compose.onNode(button).assertIsDisplayed()
            name to boundsOf(button).single()
        }
        panel?.let { assertTrue("nothing is open", boundsOf(it).isNotEmpty()) }
        val all = buttons + panel?.let { boundsOf(it).map { box -> "what is open" to box } }.orEmpty()
        all.forEachIndexed { index, (name, box) ->
            all.drop(index + 1).forEach { (other, otherBox) -> assertTrue("$name $box is on $other $otherBox", !box.overlaps(otherBox)) }
        }
    }

    @Test
    fun aMapsButtonsStayClearOfEachOther() {
        openMap("reedirait")
        assertButtonsAreClear()
        turn(sideways = true)
        waitForMap()
        compose.onNodeWithText("reedirait (1)").assertIsDisplayed()
        assertButtonsAreClear()
        picture("map")

        compose.onNodeWithContentDescription("Show every point", substring = true).performClick()
        compose.onNodeWithContentDescription("Show the whole map").performClick()
        compose.onNodeWithContentDescription("Open the legend").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Legend"))
        assertButtonsAreClear(hasTestTag(LEGEND_TAG))
        picture("map_legend")
        turn(sideways = false)
        waitForMap()
        compose.onNodeWithText("Legend").assertIsDisplayed()
        picture("map_legend_upright")
        assertButtonsAreClear(hasTestTag(LEGEND_TAG))
        Espresso.pressBack()
        compose.waitUntilDoesNotExist(hasText("Legend"))
    }

    @Test
    fun theThingsOnOneSpotStayOpen() {
        openMap("reedirait")
        compose.onNodeWithContentDescription("Show every point", substring = true).performClick()
        compose.onNode(hasContentDescription("Map of Bazaar", substring = true)).performTouchInput { click(center) }
        compose.waitUntilAtLeastOneExists(hasText("2 things here"))
        assertButtonsAreClear(hasText("2 things here"))
        turn(sideways = true)
        waitForMap()
        compose.onNodeWithText("2 things here").assertIsDisplayed()
        assertButtonsAreClear(hasText("2 things here"))
        assertButtonsAreClear(hasContentDescription("Close the list"))
        picture("map_stack")

        val quest = "Dagas's Past: Leftheria"
        compose.onNodeWithText(quest).performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(hasText("Open in Side Quests"), 10_000)
        turn(sideways = false)
        compose.onNodeWithText("Open in Side Quests").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close $quest").performClick()
        compose.waitUntilAtLeastOneExists(hasText("2 things here"))
    }

    @Test
    fun aTickedSectionCanStillBeUndone() {
        open("quests_side", "quests")
        val all = hasContentDescription("All of Chapter 2")
        compose.waitUntilAtLeastOneExists(all, 10_000)
        compose.onNode(all).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Undo"))
        turn(sideways = true)
        compose.waitUntilAtLeastOneExists(hasText("Undo"))
        picture("undo")
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 98 done"), 5_000)
        // Once taken back it stays gone.
        turn(sideways = false)
        compose.onNodeWithText("Undo").assertDoesNotExist()
    }

    @Test
    fun theQuestionBeforeClearingASectionStays() {
        open("quests_side", "quests")
        val all = hasContentDescription("All of Chapter 2")
        compose.waitUntilAtLeastOneExists(all, 10_000)
        compose.onNode(all).performClick()
        compose.waitUntilDoesNotExist(hasText("0 / 98 done"))
        compose.onNode(all).performClick()
        val question = hasText("Untick all of Chapter 2?")
        compose.waitUntilAtLeastOneExists(question)
        turn(sideways = true)
        compose.onNode(question).assertIsDisplayed()
        picture("question")
        compose.onNodeWithText("Untick all").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 98 done"), 5_000)
        turn(sideways = false)
        compose.onNode(question).assertDoesNotExist()
        compose.onNodeWithText("Undo").assertDoesNotExist()
    }

    @Test
    fun aListKeepsItsSearchAndOpenRow() {
        open("quests_dlc", "quests")
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        compose.onNode(hasSetTextAction()).performTextInput("smith's pastime")
        val details = hasContentDescription("Show details of A Smith's Pastime")
        compose.waitUntilAtLeastOneExists(details, 10_000)
        compose.onNode(details).performClick()
        listOf(true, false).forEach { sideways ->
            turn(sideways)
            compose.waitUntilAtLeastOneExists(hasText("smith's pastime"))
            compose.waitUntilAtLeastOneExists(hasContentDescription("Hide details of A Smith's Pastime"))
        }
    }

    @Test
    fun theWalkthroughKeepsTheChapterThatWasOpened() {
        fun chapter(number: Int, state: String) = hasText("Chapter $number:", substring = true) and hasStateDescription(state)
        open("story", "")
        compose.waitUntilAtLeastOneExists(chapter(1, "Expanded"), 10_000)
        compose.onNode(chapter(1, "Expanded")).performClick()
        compose.waitUntilAtLeastOneExists(chapter(3, "Collapsed"))
        compose.onNode(chapter(3, "Collapsed")).performClick()
        listOf(true, false).forEach { sideways ->
            compose.waitUntilAtLeastOneExists(chapter(3, "Expanded"))
            turn(sideways)
        }
        compose.onNode(chapter(3, "Expanded")).assertIsDisplayed()
        compose.onNode(chapter(1, "Collapsed")).assertIsDisplayed()
    }

    @Test
    fun aFinishedSectionThatWasOpenedStaysOpen() {
        fun chapter(state: String) = hasText("Chapter 2") and hasStateDescription(state)
        val all = hasContentDescription("All of Chapter 2")
        open("quests_side", "quests")
        compose.waitUntilAtLeastOneExists(all, 10_000)
        compose.onNode(all).performClick()
        compose.waitUntilDoesNotExist(hasText("0 / 98 done"))
        open("home", "")
        open("quests_side", "quests")
        compose.waitUntilAtLeastOneExists(chapter("Collapsed"), 10_000)
        // Sideways a phone has no room for it below the first chapter.
        fun assertIs(state: String) {
            compose.waitUntilAtLeastOneExists(hasScrollToNodeAction())
            compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(chapter(state))
        }
        turn(sideways = true)
        assertIs("Collapsed")
        turn(sideways = false)
        assertIs("Collapsed")
        // The only one that was closed, so now there is none.
        compose.onNode(chapter("Collapsed")).performClick()
        listOf(true, false).forEach { sideways ->
            turn(sideways)
            assertIs("Expanded")
        }
        compose.onNode(all).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Untick all"))
        compose.onNodeWithText("Untick all").performClick()
        compose.waitUntilAtLeastOneExists(hasText("0 / 98 done"), 5_000)
    }

    @Test
    fun anOpenChartStays() {
        open("affinity_charts", "blades_drivers")
        compose.waitUntilAtLeastOneExists(hasText("Pyra"), 10_000)
        compose.onNodeWithText("Pyra").performClick()
        listOf(true, false).forEach { sideways ->
            compose.waitUntilAtLeastOneExists(hasText("0 / 44 unlocked"))
            turn(sideways)
            if (sideways) picture("chart")
        }
        compose.onNodeWithText("0 / 44 unlocked").assertIsDisplayed()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun devices() = Device.entries.toList()
    }
}
