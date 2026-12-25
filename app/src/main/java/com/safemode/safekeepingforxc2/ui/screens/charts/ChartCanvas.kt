package com.safemode.safekeepingforxc2.ui.screens.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.CHART_RINGS
import com.safemode.safekeepingforxc2.data.reference.NodeGroup
import com.safemode.safekeepingforxc2.ui.theme.ChartBandBottom
import com.safemode.safekeepingforxc2.ui.theme.ChartBandTop
import com.safemode.safekeepingforxc2.ui.theme.LockColor
import com.safemode.safekeepingforxc2.ui.theme.color
import com.safemode.safekeepingforxc2.ui.theme.contentColorOn
import com.safemode.safekeepingforxc2.ui.theme.elementColor
import com.safemode.safekeepingforxc2.ui.theme.lockedColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where everything sits on a chart, laid out like the game's: a half-circle around the Blade, with
 * the skills fanned out clockwise from the affinity locks at the lower left. Kept apart from the
 * drawing so taps and tests use the same sums.
 */
internal class ChartGeometry(size: Size) {
    /** From the middle of the bottom row to the outer edge of the chart. */
    private val radius = minOf(size.width / 2, size.height / (1 + BASE_MARGIN))
    val center = Offset(size.width / 2, radius)
    val nodeRadius: Float = radius * 0.056f

    /** Ring 1 leaves room for the Blade in the middle. */
    fun ringRadius(ring: Int): Float {
        val outer = radius * (1 - BASE_MARGIN)
        return outer * (FIRST_RING + (1 - FIRST_RING) * (ring - 1) / (CHART_RINGS - 1))
    }

    fun nodeCenter(spoke: Int, ring: Int): Offset {
        val angle = PI * (1 + spoke / (SPOKES - 1.0))
        val distance = ringRadius(ring)
        return center + Offset((cos(angle) * distance).toFloat(), (sin(angle) * distance).toFloat())
    }

    companion object {
        /** Every chart has room for ten skills. A Blade with fewer leaves the last places empty. */
        const val SPOKES = 10

        private const val FIRST_RING = 0.43f

        /** Room for half a node, and the ring around a selected one, past the outer ring. */
        private const val BASE_MARGIN = 0.09f

        /** Width over height of the whole picture. */
        const val ASPECT_RATIO = 2 / (1 + BASE_MARGIN)
    }
}

/** What an unlocked node shows. A locked one shows a padlock. */
internal val NodeGroup.icon: ImageVector
    get() = when (this) {
        NodeGroup.AFFINITY -> Icons.Filled.LockOpen
        NodeGroup.SPECIAL -> Icons.Filled.Bolt
        NodeGroup.BATTLE -> Icons.Filled.FitnessCenter
        NodeGroup.FIELD -> Icons.Filled.Landscape
    }

/**
 * A Blade's affinity chart the way the game lays it out. Bright nodes are unlocked. A tap picks the
 * nearest node rather than needing to land on one, since on a phone they are smaller than a thumb.
 */
@Composable
fun ChartCanvas(
    chart: ChartState,
    selectedId: String?,
    /** The node tapped, or null for a tap away from all of them. */
    onTap: (NodeState?) -> Unit,
    modifier: Modifier = Modifier
) {
    val spokes = remember(chart) { chart.nodes.map { it.column }.distinct() }
    val currentChart by rememberUpdatedState(chart)
    val currentOnTap by rememberUpdatedState(onTap)
    val selection = MaterialTheme.colorScheme.onSurface
    val lock = rememberVectorPainter(Icons.Filled.Lock)
    val icons = NodeGroup.entries.associateWith { rememberVectorPainter(it.icon) }
    val textMeasurer = rememberTextMeasurer()
    val countStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ChartGeometry.ASPECT_RATIO)
            .semantics {
                contentDescription = "Affinity chart of ${chart.blade.name}, ${chart.progress.found} of " +
                    "${chart.progress.total} nodes unlocked. The same nodes are listed below."
            }
            .pointerInput(spokes) {
                detectTapGestures { tap ->
                    val geometry = ChartGeometry(Size(size.width.toFloat(), size.height.toFloat()))
                    fun distanceTo(state: NodeState) =
                        (geometry.nodeCenter(spokes.indexOf(state.column), state.node.ring) - tap).getDistance()

                    val nearest = currentChart.nodes.minByOrNull(::distanceTo) ?: return@detectTapGestures
                    currentOnTap(nearest.takeIf { distanceTo(it) <= geometry.nodeRadius * TAP_REACH })
                }
            }
    ) {
        val geometry = ChartGeometry(size)
        drawBands(geometry)

        val element = elementColor(chart.blade.element)
        val domeRadius = geometry.ringRadius(1) * 0.62f
        drawDome(geometry.center, domeRadius, element)
        // Sized from the chart, not the font setting: the same count is in the header as real text.
        val count = textMeasurer.measure(
            text = "${chart.progress.found}/${chart.progress.total}",
            style = countStyle.copy(fontSize = (domeRadius * 0.42f).toSp())
        )
        drawText(
            textLayoutResult = count,
            color = contentColorOn(element),
            topLeft = geometry.center - Offset(count.size.width / 2f, domeRadius * 0.4f + count.size.height / 2f)
        )

        chart.nodes.forEach { state ->
            val at = geometry.nodeCenter(spokes.indexOf(state.column), state.node.ring)
            val group = state.column.group
            val radius = geometry.nodeRadius
            drawCircle(if (state.isUnlocked) group.color else group.lockedColor, radius, at)
            if (state.isUnlocked) {
                drawIcon(icons.getValue(group), at, radius * 1.3f, contentColorOn(group.color))
            } else {
                drawIcon(lock, at, radius * 1.1f, LockColor)
            }
            val rim = Stroke(1.5.dp.toPx())
            drawCircle(if (state.isUnlocked) ChartBandTop else ChartBandBottom, radius, at, style = rim)
            val target = state.node.count
            if (!state.isUnlocked && target != null && state.count > 0) {
                // Partway through a counted requirement: the rim fills like a clock.
                drawArc(
                    color = group.color,
                    startAngle = -90f,
                    sweepAngle = 360f * state.count / target,
                    useCenter = false,
                    topLeft = at - Offset(radius, radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            if (state.id == selectedId) {
                drawCircle(selection, radius * 1.4f, at, style = Stroke(2.5.dp.toPx()))
            }
        }
    }
}

/** How far from a node a tap still counts as that node, in node radii. */
private const val TAP_REACH = 2.6f

/** The purple arcs and spokes, with a small joint wherever they cross. Nodes cover their own. */
private fun DrawScope.drawBands(geometry: ChartGeometry) {
    val outer = geometry.ringRadius(CHART_RINGS)
    val brush = Brush.verticalGradient(
        colors = listOf(ChartBandTop, ChartBandBottom),
        startY = geometry.center.y - outer,
        endY = geometry.center.y
    )
    for (spoke in 0 until ChartGeometry.SPOKES) {
        drawLine(
            brush = brush,
            start = geometry.nodeCenter(spoke, 1),
            end = geometry.nodeCenter(spoke, CHART_RINGS),
            strokeWidth = outer * 0.012f
        )
    }
    for (ring in 1..CHART_RINGS) {
        val radius = geometry.ringRadius(ring)
        drawArc(
            brush = brush,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = geometry.center - Offset(radius, radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(outer * 0.026f)
        )
        for (spoke in 0 until ChartGeometry.SPOKES) {
            drawCircle(brush, geometry.nodeRadius * 0.5f, geometry.nodeCenter(spoke, ring))
        }
    }
}

/** The Blade's place in the middle, in its element's color. The game has its portrait here. */
private fun DrawScope.drawDome(center: Offset, radius: Float, fill: Color) = clipRect {
    for (point in 0..6) {
        val angle = PI * (1 + point / 6.0)
        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        drawLine(ChartBandBottom, center + direction * radius, center + direction * (radius * 1.16f), radius * 0.08f)
    }
    drawCircle(fill, radius, center)
    drawCircle(ChartBandBottom, radius, center, style = Stroke(radius * 0.08f))
}

private fun DrawScope.drawIcon(painter: Painter, at: Offset, side: Float, tint: Color) =
    translate(at.x - side / 2, at.y - side / 2) {
        with(painter) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) }
    }
