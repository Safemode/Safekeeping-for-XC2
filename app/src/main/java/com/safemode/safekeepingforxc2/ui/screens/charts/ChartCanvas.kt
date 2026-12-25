package com.safemode.safekeepingforxc2.ui.screens.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.CHART_RINGS
import com.safemode.safekeepingforxc2.ui.theme.color
import com.safemode.safekeepingforxc2.ui.theme.contentColorOn
import com.safemode.safekeepingforxc2.ui.theme.elementColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where everything sits on a chart drawn in a square: rings around the Blade, one spoke per skill,
 * the affinity spoke straight up. Kept apart from the drawing so taps and tests use the same sums.
 */
internal class ChartGeometry(size: Size, private val spokes: Int) {
    val center = Offset(size.width / 2, size.height / 2)
    private val radius = minOf(size.width, size.height) / 2

    /** Half the gap between two neighbors on the first ring, which is where they are closest. */
    val nodeRadius: Float = radius * 0.055f

    /** The first ring starts well clear of the center, or its nodes would overlap each other. */
    fun ringRadius(ring: Int): Float {
        val inner = radius * FIRST_RING
        val outer = radius - nodeRadius * 1.6f
        return inner + (outer - inner) * (ring - 1) / (CHART_RINGS - 1)
    }

    fun nodeCenter(spoke: Int, ring: Int): Offset {
        val angle = -PI / 2 + 2 * PI * spoke / spokes
        val distance = ringRadius(ring)
        return center + Offset((cos(angle) * distance).toFloat(), (sin(angle) * distance).toFloat())
    }

    private companion object {
        const val FIRST_RING = 0.30f
    }
}

/**
 * A Blade's affinity chart the way the game lays it out. A filled node is unlocked. A tap picks the
 * nearest node rather than needing to land on one, since on a phone they are smaller than a thumb.
 */
@Composable
fun ChartCanvas(
    chart: ChartState,
    selectedId: String?,
    onSelect: (NodeState) -> Unit,
    modifier: Modifier = Modifier
) {
    val spokes = remember(chart) { chart.nodes.map { it.column }.distinct() }
    val currentChart by rememberUpdatedState(chart)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val outline = MaterialTheme.colorScheme.outlineVariant
    val emptyFill = MaterialTheme.colorScheme.surfaceContainerHighest
    val selection = MaterialTheme.colorScheme.onSurface

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics {
                contentDescription = "Affinity chart of ${chart.blade.name}, ${chart.progress.found} of " +
                    "${chart.progress.total} nodes unlocked. The same nodes are listed below."
            }
            .pointerInput(spokes) {
                detectTapGestures { tap ->
                    val geometry = ChartGeometry(Size(size.width.toFloat(), size.height.toFloat()), spokes.size)
                    val nearest = currentChart.nodes.minByOrNull { state ->
                        (geometry.nodeCenter(spokes.indexOf(state.column), state.node.ring) - tap).getDistanceSquared()
                    } ?: return@detectTapGestures
                    val distance =
                        (geometry.nodeCenter(spokes.indexOf(nearest.column), nearest.node.ring) - tap).getDistance()
                    if (distance <= geometry.nodeRadius * TAP_REACH) currentOnSelect(nearest)
                }
            }
    ) {
        val geometry = ChartGeometry(size, spokes.size)
        for (ring in 1..CHART_RINGS) {
            drawCircle(outline, geometry.ringRadius(ring), geometry.center, style = Stroke(1.dp.toPx()))
        }
        spokes.forEachIndexed { index, column ->
            val rings = column.nodes.map { it.ring }
            drawLine(
                color = column.group.color.copy(alpha = 0.45f),
                start = geometry.center,
                end = geometry.nodeCenter(index, rings.max()),
                strokeWidth = 2.dp.toPx()
            )
        }
        drawCircle(elementColor(chart.blade.element), geometry.ringRadius(1) * 0.52f, geometry.center)

        chart.nodes.forEach { state ->
            val at = geometry.nodeCenter(spokes.indexOf(state.column), state.node.ring)
            val color = state.column.group.color
            // An opaque base first, or the spoke would show through a locked node.
            drawCircle(if (state.isUnlocked) color else emptyFill, geometry.nodeRadius, at)
            drawCircle(color, geometry.nodeRadius, at, style = Stroke(2.dp.toPx()))
            if (state.isUnlocked) {
                drawCheck(at, geometry.nodeRadius, contentColorOn(color))
            } else {
                val target = state.node.count
                if (target != null && state.count > 0) {
                    // Partway through a counted requirement: the ring fills like a clock.
                    val sweep = 360f * state.count / target
                    val inset = geometry.nodeRadius * 0.55f
                    drawArc(
                        color = color,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = true,
                        topLeft = at - Offset(inset, inset),
                        size = Size(inset * 2, inset * 2)
                    )
                }
            }
            if (state.id == selectedId) {
                drawCircle(selection, geometry.nodeRadius * 1.45f, at, style = Stroke(2.5.dp.toPx()))
            }
        }
    }
}

/** How far from a node a tap still counts as that node, in node radii. */
private const val TAP_REACH = 2.6f

private fun DrawScope.drawCheck(at: Offset, radius: Float, color: Color) {
    val stroke = radius * 0.24f
    val bend = at + Offset(-radius * 0.1f, radius * 0.35f)
    drawLine(color, at + Offset(-radius * 0.45f, 0f), bend, stroke, StrokeCap.Round)
    drawLine(color, bend, at + Offset(radius * 0.48f, -radius * 0.35f), stroke, StrokeCap.Round)
}
