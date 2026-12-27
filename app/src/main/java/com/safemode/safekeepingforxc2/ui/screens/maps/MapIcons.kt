package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.data.reference.MapKind

private fun icon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(path), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
        .build()

/** The Material set has no shovel, ladder, chest or tombstone, so these are drawn for the app. */
private val Shovel = icon(
    "Shovel",
    "M7.5,1.5h9v2.6h-3.1V11.5H17.5V16.5C17.5,19.4 15,21.6 12,23C9,21.6 6.5,19.4 6.5,16.5V11.5H10.6V4.1H7.5z"
)

private val Ladder = icon(
    "Ladder",
    "M5.5,2H8.1V5H15.9V2H18.5V22H15.9V19H8.1V22H5.5z M8.1,7.4V9.8H15.9V7.4z M8.1,12.2V14.6H15.9V12.2z " +
        "M8.1,16.9V16.6H15.9V16.9z"
)

private val Chest = icon(
    "Chest",
    "M2.5,11V9C2.5,6.2 4.7,4 7.5,4H16.5C19.3,4 21.5,6.2 21.5,9V11H14.8V9.4H9.2V11z " +
        "M2.5,13H9.2V15.4H14.8V13H21.5V20H2.5z"
)

private val Tombstone = icon(
    "Tombstone",
    "M5.5,19.5V9C5.5,5.2 8.3,2.5 12,2.5S18.5,5.2 18.5,9V19.5H21V22H3V19.5z " +
        "M10.9,6V8.4H8.5V10.6H10.9V16H13.1V10.6H15.5V8.4H13.1V6z"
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

internal val MapKind.icon: ImageVector
    get() = when (this) {
        MapKind.TRAVEL -> Icons.Filled.Flag
        MapKind.PLACE -> Icons.Filled.Place
        MapKind.SECRET -> Icons.Filled.VisibilityOff
        MapKind.CAMP -> Icons.Filled.LocalFireDepartment
        MapKind.TREASURE -> Chest
        MapKind.BARREL -> Barrel
        MapKind.UNIQUE -> Tombstone
        MapKind.SALVAGE -> Icons.Filled.Anchor
        MapKind.QUEST -> Icons.Filled.QuestionMark
        MapKind.HEART -> Icons.Filled.Forum
        MapKind.SLATE -> Slate
        MapKind.BARNEY -> Crystals
        MapKind.CORE -> Icons.Filled.Hexagon
        MapKind.MIASMA -> Icons.Filled.Cloud
        MapKind.MACHINE -> Icons.Filled.Settings
        MapKind.GATE -> Icons.Filled.Extension
        MapKind.CLIMB -> Ladder
        MapKind.INTEREST -> Icons.Filled.TouchApp
        MapKind.ELEVATOR -> Icons.Filled.Elevator
        MapKind.DOOR -> Icons.Filled.MeetingRoom
        MapKind.SHOP -> Icons.Filled.Storefront
        MapKind.EXCHANGE -> Icons.Filled.SwapHoriz
        MapKind.REFINERY -> Icons.Filled.Diamond
        MapKind.INN -> Icons.Filled.Hotel
        MapKind.ENEMY -> Icons.Filled.Pets
        MapKind.KEY -> Icons.Filled.Key
        else -> Shovel
    }
