package com.safemode.safekeepingforxc2.ui.screens.maps

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QuestionMark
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

internal val MapKind.icon: ImageVector
    get() = when (this) {
        MapKind.TRAVEL -> Icons.Filled.Flag
        MapKind.PLACE -> Icons.Filled.Place
        MapKind.SECRET -> Icons.Filled.VisibilityOff
        MapKind.TREASURE -> Chest
        MapKind.UNIQUE -> Tombstone
        MapKind.SALVAGE -> Icons.Filled.Anchor
        MapKind.QUEST -> Icons.Filled.QuestionMark
        MapKind.HEART -> Icons.Filled.Forum
        MapKind.CLIMB -> Ladder
        else -> Shovel
    }
