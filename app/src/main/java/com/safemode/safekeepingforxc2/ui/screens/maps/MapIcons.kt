package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.ui.theme.GameIcon
import com.safemode.safekeepingforxc2.ui.theme.MarkerDisc
import com.safemode.safekeepingforxc2.ui.theme.artTint
import com.safemode.safekeepingforxc2.ui.theme.color
import com.safemode.safekeepingforxc2.ui.theme.contentColorOn

private fun icon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(path), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
        .build()

/** Neither the game icons nor the Material set has these, so they are drawn for the app. */
private val Chest = icon(
    "Chest",
    "M2.5,11V9C2.5,6.2 4.7,4 7.5,4H16.5C19.3,4 21.5,6.2 21.5,9V11H14.8V9.4H9.2V11z " +
        "M2.5,13H9.2V15.4H14.8V13H21.5V20H2.5z"
)

/** A barrel on its end, hooped twice. */
private val Barrel = icon(
    "Barrel",
    "M7,2.5H17C18.6,5.3 19.5,8.6 19.5,12S18.6,18.7 17,21.5H7C5.4,18.7 4.5,15.4 4.5,12S5.4,5.3 7,2.5z " +
        "M6.7,7V8.8H17.3V7z M6.7,15.2V17H17.3V15.2z"
)

/** A broken slab with writing on it. */
private val Slate = icon(
    "Slate",
    "M5,3H16L19,6.5L17.5,10L19,14L17,21H8L5,17.5z M8,7V8.8H15V7z M8,11V12.8H14V11z M8,15V16.8H13V15z"
)

/** Four crystals on a low stand. */
private val Crystals = icon(
    "Crystals",
    "M12,2L15.2,7V15H8.8V7z M5,8L7.3,11.4V15H2.7V11.4z M19,8L21.3,11.4V15H16.7V11.4z M4,17H20V21H4z"
)

/** The game's icon for a kind. The six it has none for are drawn here instead. */
internal val MapKind.gameIcon: GameIcon?
    get() = when (this) {
        MapKind.TRAVEL -> GameIcon.POINT_TRAVEL
        MapKind.PLACE -> GameIcon.POINT_LOCATION
        MapKind.SECRET -> GameIcon.POINT_SECRET
        MapKind.CAMP -> GameIcon.POINT_CAMP
        MapKind.CLIMB -> GameIcon.POINT_CLIMB
        MapKind.GATE -> GameIcon.POINT_ACTION
        MapKind.INTEREST -> GameIcon.POINT_INTEREST
        MapKind.ELEVATOR -> GameIcon.POINT_ELEVATOR
        MapKind.DOOR -> GameIcon.POINT_DOOR
        MapKind.SHOP -> GameIcon.POINT_SHOP
        MapKind.EXCHANGE -> GameIcon.POINT_EXCHANGE
        MapKind.REFINERY -> GameIcon.POINT_REFINERY
        MapKind.INN -> GameIcon.POINT_INN
        MapKind.UNIQUE -> GameIcon.POINT_TOMBSTONE
        MapKind.ENEMY -> GameIcon.ENEMY
        MapKind.SALVAGE -> GameIcon.POINT_SALVAGE
        MapKind.QUEST -> GameIcon.POINT_QUEST
        MapKind.HEART -> GameIcon.POINT_HEART
        MapKind.KEY -> GameIcon.ITEM_KEY
        MapKind.MACHINE -> GameIcon.COL_MECHANICAL
        MapKind.AGRONOMY -> GameIcon.COL_VEGETABLE
        MapKind.BOTANY -> GameIcon.COL_FLOWER
        MapKind.ENTOMOLOGY -> GameIcon.COL_INSECT
        MapKind.FORESTRY -> GameIcon.COL_TREE
        MapKind.ICHTHYOLOGY -> GameIcon.COL_FISH
        MapKind.MINERALOGY -> GameIcon.COL_ORE
        MapKind.PATCH -> GameIcon.POINT_COLLECTION
        MapKind.TREASURE, MapKind.BARREL, MapKind.SLATE, MapKind.BARNEY, MapKind.CORE, MapKind.MIASMA -> null
    }

internal val MapPoint.gameIcon: GameIcon? get() = if (isObjective) GameIcon.POINT_OBJECTIVE else kind.gameIcon

/** For the kinds without a [gameIcon]. */
private val MapKind.drawnIcon: ImageVector
    get() = when (this) {
        MapKind.BARREL -> Barrel
        MapKind.SLATE -> Slate
        MapKind.BARNEY -> Crystals
        MapKind.CORE -> Icons.Filled.Hexagon
        MapKind.MIASMA -> Icons.Filled.Cloud
        else -> Chest
    }

/** Every marker's icon, to be drawn at one size: a painter of a drawn one keeps the last size it had. */
internal class MarkerIcons(private val kinds: Map<MapKind, Painter>, private val objective: Painter) {
    fun of(point: MapPoint): Painter = if (point.isObjective) objective else kinds.getValue(point.kind)
}

@Composable
internal fun rememberMarkerIcons(): MarkerIcons {
    val kinds = MapKind.entries.associateWith { it.painter() }
    val objective = painterResource(GameIcon.POINT_OBJECTIVE.drawable)
    return MarkerIcons(kinds, objective)
}

@Composable
private fun MapKind.painter(): Painter = gameIcon?.let { painterResource(it.drawable) } ?: rememberVectorPainter(drawnIcon)

/** A marker the way the map draws it. */
@Composable
internal fun KindBadge(kind: MapKind, modifier: Modifier = Modifier) = MarkerBadge(kind, kind.gameIcon, kind.color, modifier)

@Composable
internal fun PointBadge(point: MapPoint, modifier: Modifier = Modifier) = MarkerBadge(point.kind, point.gameIcon, point.color, modifier)

@Composable
private fun MarkerBadge(kind: MapKind, icon: GameIcon?, color: Color, modifier: Modifier) {
    val isArt = icon?.isArt == true
    Surface(
        shape = CircleShape,
        color = if (isArt) MarkerDisc else color,
        contentColor = contentColorOn(if (isArt) MarkerDisc else color),
        border = if (isArt) BorderStroke(1.5.dp, color) else null,
        modifier = modifier
    ) {
        Icon(
            painter = icon?.let { painterResource(it.drawable) } ?: rememberVectorPainter(kind.drawnIcon),
            contentDescription = null,
            tint = if (isArt) kind.artTint ?: Color.Unspecified else LocalContentColor.current,
            modifier = Modifier.padding(4.dp)
        )
    }
}
