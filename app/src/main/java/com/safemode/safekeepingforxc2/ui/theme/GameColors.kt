package com.safemode.safekeepingforxc2.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.safemode.safekeepingforxc2.data.reference.Element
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
        NodeGroup.AFFINITY -> Color(0xFFD9A021)
        NodeGroup.SPECIAL -> Color(0xFFDB5A4F)
        NodeGroup.BATTLE -> Color(0xFF4C86D8)
        NodeGroup.FIELD -> Color(0xFF43A36C)
    }

/** Dark or light text, whichever reads on [background]. For the fixed colors above only. */
fun contentColorOn(background: Color): Color =
    if (background.luminance() > 0.4f) Color.Black.copy(alpha = 0.87f) else Color.White
