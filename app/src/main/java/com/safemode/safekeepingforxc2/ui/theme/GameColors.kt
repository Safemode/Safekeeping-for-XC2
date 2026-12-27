package com.safemode.safekeepingforxc2.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.safemode.safekeepingforxc2.data.reference.Element
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.MapPoint
import com.safemode.safekeepingforxc2.data.reference.NodeGroup

/*
 * Colors that mean something in the game, so they stay the same in every theme. Used only as fills
 * and outlines: text on them takes [contentColorOn], and text beside them uses the theme.
 */

val Element.color: Color
    get() = when (this) {
        Element.FIRE -> Color(0xFFE0533D)
        Element.WATER -> Color(0xFF3B82D6)
        Element.WIND -> Color(0xFF3FA873)
        Element.ICE -> Color(0xFF5CBFD6)
        Element.ELECTRIC -> Color(0xFFD6B02A)
        Element.EARTH -> Color(0xFFB0793F)
        Element.LIGHT -> Color(0xFFE6DCA8)
        Element.DARK -> Color(0xFF7E5CC0)
    }

/** For the customizable Blades, which can be any element. */
val AnyElementColor = Color(0xFF8A8F98)

fun elementColor(label: String): Color = Element.of(label)?.color ?: AnyElementColor

val NodeGroup.color: Color
    get() = when (this) {
        NodeGroup.AFFINITY -> Color(0xFF2FB4CC)
        NodeGroup.SPECIAL -> Color(0xFFCB4A48)
        NodeGroup.BATTLE -> Color(0xFFBDB02F)
        NodeGroup.FIELD -> Color(0xFF45AB46)
    }

/** A node still locked: its own color, dimmed the way the game does it. */
val NodeGroup.lockedColor: Color get() = lerp(color, Color(0xFF1B1226), 0.58f)

/** The padlock on a locked node. */
val LockColor = Color(0xFFE6C684)

/** The purple bands the nodes sit on, paler toward the top of the chart. */
val ChartBandTop = Color(0xFFD59BE0)
val ChartBandBottom = Color(0xFF7A45A8)

/** Dark or light text, whichever reads on [background]. For the fixed colors above only. */
fun contentColorOn(background: Color): Color =
    if (background.luminance() > 0.4f) Color.Black.copy(alpha = 0.87f) else Color.White

/** A marker on a map. Every collection point is a shovel, so its color is what tells the type. */
val MapKind.color: Color
    get() = when (this) {
        MapKind.TRAVEL -> Color(0xFFF2F2F2)
        MapKind.PLACE -> Color(0xFF6F7C92)
        MapKind.SECRET -> Color(0xFF6B5CA5)
        MapKind.CAMP -> Color(0xFFE5703A)
        MapKind.TREASURE -> Color(0xFFF0C341)
        MapKind.BARREL -> Color(0xFF6FBF3B)
        MapKind.UNIQUE -> Color(0xFFC93B3B)
        MapKind.SALVAGE -> Color(0xFF167E8C)
        MapKind.QUEST -> Color(0xFF2F5FC4)
        MapKind.HEART -> Color(0xFFE77FA8)
        MapKind.SLATE -> Color(0xFF9FD8D2)
        MapKind.BARNEY -> Color(0xFF33A6E0)
        MapKind.CORE -> Color(0xFFD9548B)
        MapKind.MIASMA -> Color(0xFF8E3FA6)
        MapKind.MACHINE -> Color(0xFF9A8F7A)
        MapKind.GATE -> Color(0xFF2B8C7E)
        MapKind.CLIMB -> Color(0xFF7A5230)
        MapKind.INTEREST -> Color(0xFFC6D23C)
        MapKind.ELEVATOR -> Color(0xFF37678F)
        MapKind.DOOR -> Color(0xFF4A4A55)
        MapKind.SHOP -> Color(0xFFFF8A70)
        MapKind.EXCHANGE -> Color(0xFF4FC3A1)
        MapKind.REFINERY -> Color(0xFFB9A2E8)
        MapKind.INN -> Color(0xFF9C2F6E)
        MapKind.ENEMY -> Color(0xFF7E1F1F)
        MapKind.KEY -> Color(0xFFFFE7A0)
        MapKind.AGRONOMY -> Color(0xFFE08A2E)
        MapKind.BOTANY -> Color(0xFF3FA04B)
        MapKind.ENTOMOLOGY -> Color(0xFFA24FC0)
        MapKind.FORESTRY -> Color(0xFFB88A55)
        MapKind.ICHTHYOLOGY -> Color(0xFF46A8E6)
        MapKind.MINERALOGY -> Color(0xFF7C8794)
        MapKind.PATCH -> Color(0xFFD7E06A)
    }

/**
 * The game draws travel points and other locations in the same blue. The map has far more locations, so theirs is
 * paled and the points you can travel to keep the game's color.
 */
val MapKind.artTint: Color?
    get() = if (this == MapKind.PLACE) Color(0xFFC3CCD9) else null

/** How large a marker is next to the others. */
val MapKind.markerScale: Float
    get() = when (this) {
        MapKind.TRAVEL -> 1.25f
        MapKind.PLACE -> 0.85f
        else -> 1f
    }

/** Bosses and unique monsters stand out from the other enemies. */
val MapPoint.color: Color
    get() = when (rank) {
        "boss" -> Color(0xFF9A35B5)
        "unique" -> Color(0xFFC77F16)
        else -> kind.color
    }

/** Behind the icons that bring their own colors, which are made for a dark background. */
val MarkerDisc = Color(0xFF1A2033)
