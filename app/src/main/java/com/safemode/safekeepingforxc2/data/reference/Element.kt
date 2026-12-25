package com.safemode.safekeepingforxc2.data.reference

/** The eight elements, in the order the game's own menus use pairs of opposites. */
enum class Element(val label: String) {
    FIRE("Fire"),
    WATER("Water"),
    WIND("Wind"),
    ICE("Ice"),
    ELECTRIC("Electric"),
    EARTH("Earth"),
    LIGHT("Light"),
    DARK("Dark");

    /** The element that hits this one hardest, both on enemies and on orbs in a Chain Attack. */
    val opposite: Element
        get() = when (this) {
            FIRE -> WATER
            WATER -> FIRE
            WIND -> ICE
            ICE -> WIND
            ELECTRIC -> EARTH
            EARTH -> ELECTRIC
            LIGHT -> DARK
            DARK -> LIGHT
        }

    companion object {
        /** Null for the customizable Blades, which the data lists as "Any". */
        fun of(label: String): Element? = entries.firstOrNull { it.label == label }
    }
}
