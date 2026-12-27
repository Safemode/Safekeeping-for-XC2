package com.safemode.safekeepingforxc2.ui.screens.maps

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.GameMap
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.ui.theme.MarkerDisc
import com.safemode.safekeepingforxc2.ui.theme.artTint
import com.safemode.safekeepingforxc2.ui.theme.color
import com.safemode.safekeepingforxc2.ui.theme.contentColorOn
import com.safemode.safekeepingforxc2.ui.theme.markerScale
import java.io.IOException
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The part of the 0 to 1000 square that a map takes up. */
internal fun GameMap.bounds(): Rect {
    val (left, top, right, bottom) = art
    return Rect(
        minOf(left, points.minOf { it.x }),
        minOf(top, points.minOf { it.y }),
        maxOf(right, points.maxOf { it.x }),
        maxOf(bottom, points.maxOf { it.y })
    )
}

/**
 * Which part of a map is in view: the map position in the middle of the screen, and how far it is
 * zoomed in from the size that fits the whole map. Free of the screen's size, so it survives a
 * rotation. Kept apart from the drawing so taps and tests use the same sums.
 */
@Stable
internal class MapViewport(private val bounds: Rect, center: Offset = bounds.center, zoom: Float = 1f) {
    var center by mutableStateOf(center)
        private set
    var zoom by mutableFloatStateOf(zoom)
        private set

    /** Pixels for each unit of the map. */
    fun scale(size: Size): Float = fit(size) * zoom

    fun toScreen(x: Float, y: Float, size: Size): Offset = size.center() + (Offset(x, y) - center) * scale(size)

    /** Moves by [pan] pixels and zooms by [factor] while keeping what is under [focus] in place. */
    fun transform(size: Size, focus: Offset, pan: Offset, factor: Float) {
        if (size.minDimension <= 0f) return
        val under = center + (focus - size.center()) / scale(size)
        zoom = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        center = clamp(under - (focus + pan - size.center()) / scale(size))
    }

    fun zoomBy(factor: Float) {
        zoom = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        if (zoom == 1f) center = bounds.center
    }

    fun show(point: MapPoint) {
        zoom = maxOf(zoom, CLOSE_UP)
        center = Offset(point.x, point.y)
    }

    fun reset() {
        zoom = 1f
        center = bounds.center
    }

    private fun clamp(at: Offset) =
        Offset(at.x.coerceIn(bounds.left, bounds.right), at.y.coerceIn(bounds.top, bounds.bottom))

    private fun fit(size: Size): Float =
        minOf(size.width * FILL / bounds.width.coerceAtLeast(1f), size.height * FILL / bounds.height.coerceAtLeast(1f))

    companion object {
        const val MAX_ZOOM = 12f

        /** Close enough to tell a point from its neighbors. */
        private const val CLOSE_UP = 3f

        /** Leaves a margin for the markers and names at the edge. */
        private const val FILL = 0.92f

        fun saver(bounds: Rect): Saver<MapViewport, Any> = listSaver(
            save = { listOf(it.center.x, it.center.y, it.zoom) },
            restore = { (x, y, zoom) -> MapViewport(bounds, Offset(x, y), zoom) }
        )
    }
}

private fun Size.center() = Offset(width / 2, height / 2)

/**
 * Points that can't be told apart: each group lies under the marker of the one drawn last, which leads it. Far out
 * every map is a crowd, so until it is closer only points on the same spot count.
 */
internal fun MapViewport.stacks(points: List<MapPoint>, size: Size, markerRadius: Float): List<List<MapPoint>> {
    val scale = scale(size)
    if (scale <= 0f || points.isEmpty()) return emptyList()
    val reach = if (zoom < STACKS_FROM) SAME_SPOT else maxOf(markerRadius * 0.9f / scale, SAME_SPOT)
    // Cells as wide as the reach, so only the neighbors of a point have to be looked at.
    val cells = HashMap<Pair<Int, Int>, MutableList<Int>>()
    fun cell(value: Float) = (value / reach).toInt()
    points.forEachIndexed { index, it -> cells.getOrPut(cell(it.x) to cell(it.y)) { mutableListOf() }.add(index) }
    val taken = BooleanArray(points.size)
    return points.indices.reversed().mapNotNull { index ->
        if (taken[index]) return@mapNotNull null
        val lead = points[index]
        val group = (-1..1).flatMap { dx -> (-1..1).flatMap { dy -> cells[cell(lead.x) + dx to cell(lead.y) + dy].orEmpty() } }
            .filter { !taken[it] && hypot(points[it].x - lead.x, points[it].y - lead.y) <= reach }
            .sortedDescending()
        group.forEach { taken[it] = true }
        (listOf(index) + (group - index)).map(points::get).takeIf { it.size > 1 }
    }
}

/** Zoomed in this far, overlapping markers are close neighbors rather than the usual crowd. */
private const val STACKS_FROM = 2.5f

/** In the map's units, about the width of a doorway. */
private const val SAME_SPOT = 1f

/** Markers grow a little on the way in, but far less than the map does, so a crowd comes apart. */
internal fun markerRadius(points: Int, zoom: Float): Dp {
    val smallest = if (points > CROWD) 6f else 7.5f
    return (smallest + (11.5f - smallest) * ((zoom - 1f) / 4f).coerceIn(0f, 1f)).dp
}

/**
 * What a tap at [tap] picks: the nearest of [points] within [reach] pixels. Where several lie under
 * the finger, tapping again goes on to the next one.
 */
internal fun MapViewport.pick(tap: Offset, points: List<MapPoint>, selected: MapPoint?, size: Size, reach: Float): MapPoint? {
    val near = points.map { it to (toScreen(it.x, it.y, size) - tap).getDistance() }
        .filter { it.second <= reach }.sortedBy { it.second }.map { it.first }
    if (near.isEmpty()) return null
    return near[(near.indexOf(selected) + 1) % near.size]
}

/** A map's picture, points and names. Drag to move and pinch to zoom. */
@Composable
internal fun MapCanvas(
    map: GameMap,
    viewport: MapViewport,
    /** The points to draw, in drawing order. */
    points: List<MapPoint>,
    /** When not null, the points to pick out from the rest. */
    highlighted: Set<MapPoint>?,
    selected: MapPoint?,
    /** The point tapped with any others stacked on it, or nothing for a tap away from all of them. */
    onTap: (List<MapPoint>) -> Unit,
    modifier: Modifier = Modifier,
    /** The points already ticked off, which are drawn faintly. */
    done: Set<MapPoint> = emptySet()
) {
    val tappable = remember(points, highlighted) { highlighted?.toList() ?: points }
    val currentPoints by rememberUpdatedState(tappable)
    // Dragging the map doesn't change what is stacked, so the last answer is kept.
    val stacks = remember(tappable) { mutableMapOf<Pair<Float, Size>, List<List<MapPoint>>>() }
    val currentSelected by rememberUpdatedState(selected)
    val currentOnTap by rememberUpdatedState(onTap)

    val rim = MaterialTheme.colorScheme.surface
    val text = MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.labelMedium.copy(color = text)
    val measurer = rememberTextMeasurer()
    val names = remember(map, style, measurer) {
        map.points.filter { it.kind in NAMED }.associateWith { measurer.measure(it.title, style) }
    }
    // One set for each size of marker. A drawn icon's painter keeps a single picture and draws over it at every
    // new size, so sharing one would put the picked marker's larger icon on all the others of its kind.
    val icons = rememberMarkerIcons()
    val highlightedIcons = rememberMarkerIcons()
    val selectedIcons = rememberMarkerIcons()
    val picture = rememberMapPicture(map.id)
    val badge = MaterialTheme.colorScheme.primary
    val badgeText = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onPrimary)
    val counts = remember(badgeText, measurer) { HashMap<Int, TextLayoutResult>() }

    Canvas(
        modifier = modifier
            .clipToBounds()
            .semantics {
                contentDescription = "Map of ${map.name}, ${map.region}, showing ${points.size} points"
                if (picture == null) stateDescription = "Loading the picture"
            }
            .pointerInput(viewport) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    viewport.transform(Size(size.width.toFloat(), size.height.toFloat()), centroid, pan, zoom)
                }
            }
            .pointerInput(viewport) {
                detectTapGestures { tap ->
                    val area = Size(size.width.toFloat(), size.height.toFloat())
                    val point = viewport.pick(tap, currentPoints, currentSelected, area, reach = 22.dp.toPx())
                    val radius = markerRadius(currentPoints.size, viewport.zoom).toPx()
                    currentOnTap(
                        viewport.stacks(currentPoints, area, radius).firstOrNull { point in it } ?: listOfNotNull(point)
                    )
                }
            }
    ) {
        picture?.let {
            val (left, top, right) = map.art
            val corner = viewport.toScreen(left, top, size)
            val scale = (right - left) * viewport.scale(size) / it.width
            withTransform({
                translate(corner.x, corner.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) { drawImage(it, filterQuality = FilterQuality.Medium) }
        }

        val radius = markerRadius(currentPoints.size, viewport.zoom).toPx()
        fun marker(point: MapPoint, icons: MarkerIcons, base: Float, alpha: Float = 1f) {
            val size = base * point.kind.markerScale
            val at = viewport.toScreen(point.x, point.y, this.size)
            if (at.x < -size || at.y < -size || at.x > this.size.width + size || at.y > this.size.height + size) return
            val fill = point.color
            drawCircle(rim, size + 1.dp.toPx(), at, alpha = alpha)
            if (point.gameIcon?.isArt == true) {
                val ring = 1.5.dp.toPx()
                drawCircle(MarkerDisc, size, at, alpha = alpha)
                drawCircle(fill, size - ring / 2, at, alpha = alpha, style = Stroke(ring))
                drawIcon(icons.of(point), at, size * 1.4f, point.kind.artTint?.let { ColorFilter.tint(it) }, alpha)
            } else {
                drawCircle(fill, size, at, alpha = alpha)
                drawIcon(icons.of(point), at, size * 1.5f, ColorFilter.tint(contentColorOn(fill)), alpha)
            }
        }
        val fade = if (highlighted == null) 1f else 0.25f
        points.forEach { if (it != selected && (highlighted == null || it !in highlighted)) marker(it, icons, radius, if (it in done) minOf(fade, DONE_FADE) else fade) }
        highlighted?.forEach { if (it != selected) marker(it, highlightedIcons, radius * 1.2f) }
        val at = viewport.zoom to size
        if (at !in stacks) {
            stacks.clear()
            stacks[at] = viewport.stacks(currentPoints, size, radius)
        }
        stacks.getValue(at).forEach { stack ->
            val corner = viewport.toScreen(stack.first().x, stack.first().y, size) + Offset(radius, -radius)
            if (corner.x < 0 || corner.y < 0 || corner.x > size.width || corner.y > size.height) return@forEach
            val count = counts.getOrPut(stack.size) { measurer.measure("${stack.size}", badgeText) }
            val side = maxOf(count.size.width, count.size.height) / 2f + 1.dp.toPx()
            drawCircle(rim, side + 1.dp.toPx(), corner)
            drawCircle(badge, side, corner)
            drawText(count, topLeft = corner - Offset(count.size.width / 2f, count.size.height / 2f))
        }
        drawNames(viewport, names, points, selected, radius, text, rim)
        // Last, so neither a neighbor nor a name covers the point in focus.
        selected?.let {
            marker(it, selectedIcons, radius * 1.4f)
            drawCircle(text, radius * 1.4f * it.kind.markerScale + 3.dp.toPx(), viewport.toScreen(it.x, it.y, size), style = Stroke(2.5.dp.toPx()))
        }
    }
}

/** The picture of a map, or null until it is read. Without one the points still stand on their own. */
@Composable
private fun rememberMapPicture(mapId: String): ImageBitmap? {
    val assets = LocalContext.current.assets
    return produceState<ImageBitmap?>(initialValue = null, mapId) {
        value = withContext(Dispatchers.IO) {
            try {
                assets.open("maps/$mapId.webp").use(BitmapFactory::decodeStream)?.asImageBitmap()
            } catch (_: IOException) {
                null
            }
        }
    }.value
}

/** More points than this start out with smaller markers. */
private const val CROWD = 100

/** Enough to see where something was without it standing out. */
private const val DONE_FADE = 0.35f

/** The kinds worth a name on the map. The rest say theirs when tapped. */
private val NAMED = listOf(MapKind.TRAVEL, MapKind.PLACE, MapKind.SECRET)

/** Names to the right of their marker, leaving out any that would cover one already there. */
private fun DrawScope.drawNames(
    viewport: MapViewport,
    names: Map<MapPoint, TextLayoutResult>,
    points: List<MapPoint>,
    selected: MapPoint?,
    radius: Float,
    text: Color,
    rim: Color
) {
    val taken = mutableListOf<Rect>()
    // Travel points first, as the ones you steer by. The others come in once there is room.
    val order = listOfNotNull(selected) + points.filter { it.kind == MapKind.TRAVEL } +
        points.filter { it.kind != MapKind.TRAVEL && viewport.zoom > 1.4f }
    order.distinct().forEach { point ->
        val name = names[point] ?: return@forEach
        val at = viewport.toScreen(point.x, point.y, size)
        val own = radius * point.kind.markerScale
        val gap = if (point == selected) own * 1.4f + 7.dp.toPx() else own + 4.dp.toPx()
        val width = name.size.width.toFloat()
        // Left of the marker when the right side runs off the screen.
        val left = if (at.x + gap + width > size.width && at.x - gap - width > 0) at.x - gap - width else at.x + gap
        val box = Rect(Offset(left, at.y - name.size.height / 2f), Size(width, name.size.height.toFloat()))
        if (box.right < 0 || box.left > size.width || taken.any { it.overlaps(box) }) return@forEach
        taken += box
        // Outlined, as the picture behind it can be as pale or as dark as the name.
        drawText(name, color = rim, topLeft = box.topLeft, drawStyle = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
        // Said in full: a name keeps the color and style it was last drawn with.
        drawText(name, color = text, topLeft = box.topLeft, drawStyle = Fill)
    }
}

private fun DrawScope.drawIcon(painter: Painter, at: Offset, side: Float, tint: ColorFilter?, alpha: Float) =
    translate(at.x - side / 2, at.y - side / 2) {
        with(painter) { draw(Size(side, side), alpha = alpha, colorFilter = tint) }
    }
