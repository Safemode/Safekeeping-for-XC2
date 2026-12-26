package com.safemode.safekeepingforxc2

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.safemode.safekeepingforxc2.data.reference.GameMap
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.ui.screens.maps.MapCanvas
import com.safemode.safekeepingforxc2.ui.screens.maps.MapViewport
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MapCanvasTest {

    @get:Rule
    val compose = createComposeRule()

    /** A left and a right marker of the same kind, and one of another kind on the right. */
    private data class Scene(
        val kind: MapKind,
        val picked: Boolean = false,
        val highlighted: Boolean = false,
        val both: Boolean = false
    ) {
        val left = MapPoint(kind.id, 100f, 100f)
        val right = MapPoint(kind.id, 900f, 100f)
        val other = MapPoint(if (kind == MapKind.CLIMB) MapKind.TREASURE.id else MapKind.CLIMB.id, 900f, 900f)
        val map = GameMap("none", "Test", "Test", "", listOf(0f, 0f, 1000f, 1000f), listOf(left, right, other))
        val highlight = when {
            both -> setOf(left, right)
            highlighted -> setOf(other, right)
            else -> null
        }
    }

    private var scene by mutableStateOf(Scene(MapKind.CLIMB))

    /** The left half of the map, where nothing is picked. */
    private fun leftHalf(of: Scene): IntArray {
        scene = of
        compose.waitForIdle()
        val image = compose.onNodeWithTag("map").captureToImage().asAndroidBitmap()
        val width = image.width / 2
        return IntArray(width * image.height).also { image.getPixels(it, 0, width, 0, 0, width, image.height) }
    }

    private fun assertLeftKeeps(before: Scene, after: Scene) {
        // Shown once ahead of the comparison, as what an icon leaves behind only turns up in a later frame.
        leftHalf(after)
        assertTrue("$before to $after", leftHalf(before).contentEquals(leftHalf(after)))
    }

    @Test
    fun pickingAPointLeavesTheOthersAlone() {
        val viewport = MapViewport(Rect(0f, 0f, 1000f, 1000f))
        compose.setContent {
            MapCanvas(
                map = scene.map,
                viewport = viewport,
                points = scene.map.points,
                highlighted = scene.highlight,
                selected = scene.right.takeIf { scene.picked },
                onTap = {},
                modifier = Modifier.size(300.dp).testTag("map")
            )
        }
        MapKind.entries.forEach { kind ->
            assertLeftKeeps(Scene(kind), Scene(kind, picked = true))
            assertLeftKeeps(Scene(kind, both = true), Scene(kind, both = true, picked = true))
            assertLeftKeeps(Scene(kind, highlighted = true), Scene(kind, highlighted = true, picked = true))
        }
    }
}
