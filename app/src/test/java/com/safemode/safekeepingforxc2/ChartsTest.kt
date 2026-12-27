package com.safemode.safekeepingforxc2

import androidx.compose.ui.geometry.Size
import com.safemode.safekeepingforxc2.data.reference.CHART_RINGS
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.domain.ProgressCount
import com.safemode.safekeepingforxc2.ui.screens.charts.ChartGeometry
import com.safemode.safekeepingforxc2.ui.screens.charts.asRow
import com.safemode.safekeepingforxc2.ui.screens.charts.chartState
import com.safemode.safekeepingforxc2.ui.screens.charts.driverState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartsTest {

    private val reference = bundledReference()

    @Test
    fun `no two nodes overlap and all fit in the picture`() {
        val size = Size(1000f, 1000f / ChartGeometry.ASPECT_RATIO)
        val geometry = ChartGeometry(size)
        val nodes = (0 until ChartGeometry.SPOKES).flatMap { s ->
            (1..CHART_RINGS).map { geometry.nodeCenter(s, it) }
        }
        nodes.forEachIndexed { i, a ->
            assertTrue(a.x - geometry.nodeRadius >= 0 && a.x + geometry.nodeRadius <= size.width)
            assertTrue(a.y - geometry.nodeRadius >= 0 && a.y + geometry.nodeRadius <= size.height)
            nodes.drop(i + 1).forEach { b ->
                assertTrue((a - b).getDistance() > geometry.nodeRadius * 2)
            }
        }
    }

    @Test
    fun `charts fan out like the game, affinity at the lower left`() = runBlocking {
        val geometry = ChartGeometry(Size(1000f, 1000f / ChartGeometry.ASPECT_RATIO))
        val last = ChartGeometry.SPOKES - 1
        assertEquals(geometry.center.y, geometry.nodeCenter(0, 1).y, 0.1f)
        assertEquals(geometry.center.y, geometry.nodeCenter(last, 1).y, 0.1f)
        assertTrue(geometry.nodeCenter(0, 5).x < geometry.nodeCenter(0, 1).x)
        assertTrue(geometry.nodeCenter(last, 5).x > geometry.nodeCenter(last, 1).x)

        Campaign.entries.flatMap { reference.bladeCharts(it) }.forEach { chart ->
            assertTrue(chart.id, chart.columns.size <= ChartGeometry.SPOKES)
            assertEquals(chart.id, chart.columns.map { it.group.ordinal }.sorted(), chart.columns.map { it.group.ordinal })
        }
    }

    @Test
    fun `chart state joins ticks and counts`() = runBlocking {
        val chart = reference.bladeCharts().first { it.id == "bl_1008" || it.columns.size == 10 }
        val blade = reference.blades().first { it.id == chart.id }
        val counted = chart.columns.flatMap { c -> c.nodes.map { c to it } }.first { it.second.count != null }
        val id = chart.nodeId(counted.first, counted.second)

        val partway = chartState(blade, chart, emptySet(), mapOf(id to 1))
        assertEquals(1, partway.nodes.first { it.id == id }.count)
        assertEquals(ProgressCount(0, chart.nodeIds.size), partway.progress)

        val done = chartState(blade, chart, setOf(id), emptyMap())
        assertEquals(counted.second.count, done.nodes.first { it.id == id }.count)
        assertEquals(1, done.progress.found)
    }

    @Test
    fun `searching charts finds a blade by name or by what it still needs`() = runBlocking {
        val charts = reference.bladeCharts().associateBy { it.id }
        val states = reference.blades().map { chartState(it, charts.getValue(it.id), emptySet(), emptyMap()) }

        assertEquals(listOf("Pandoria"), states.mapNotNull { it.asRow("pandoria", false) }
            .filter { it.matchingRequirements.isEmpty() }.map { it.blade.name })
        assertTrue(states.mapNotNull { it.asRow("tirkin", false) }.all { it.matchingRequirements.isNotEmpty() })
        assertNull(states.first().asRow("no such thing", false))
        val blade = states.first { it.blade.name == "Pandoria" }
        assertNotNull(blade.asRow("${blade.blade.element} pandoria".lowercase(), false))

        val finished = charts.getValue("bl_1021")
        val state = chartState(reference.blades().first { it.id == "bl_1021" }, finished, finished.nodeIds.toSet(), emptyMap())
        assertNull("a finished node is no longer something to do", state.asRow("goldmouth", false))
        assertNotNull(state.asRow("boreas", false))
    }

    @Test
    fun `driver sp adds up`() = runBlocking {
        val rex = reference.driverCharts().first { it.id == "dr_rex" }
        val first = rex.skills.first { it.round == 1 }
        val state = driverState(rex, setOf(rex.skillId(first)), includeSecondPage = true)
        assertEquals(207_500, state.totalSp)
        assertEquals(first.sp, state.spentSp)
        assertEquals(207_500 - first.sp, state.remainingSp)
        assertEquals(15, driverState(rex, emptySet(), includeSecondPage = false).skills.size)
    }
}
