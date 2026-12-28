package com.safemode.safekeepingforxc2.domain

/** What part of a map was in view: the position in the middle, and how far it was zoomed in. */
data class MapView(val x: Float, val y: Float, val zoom: Float)

/** Where the player left each map, by its id, until the app is closed. */
class MapMemory {
    private val views = mutableMapOf<String, MapView>()

    operator fun get(mapId: String): MapView? = views[mapId]

    operator fun set(mapId: String, view: MapView) {
        views[mapId] = view
    }
}
