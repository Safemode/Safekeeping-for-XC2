package com.safemode.safekeepingforxc2.data.reference

/**
 * The main game, and Torna, which has its own cast and world. Each has charts and maps of its own, shown
 * by the same screens. Every id that belongs to Torna starts with its [prefix].
 */
enum class Campaign(private val prefix: String) {
    MAIN(""),
    TORNA("torna_");

    val affinityChartsId: String get() = prefix + AFFINITY_CHARTS_ID
    val driverChartsId: String get() = prefix + DRIVER_CHARTS_ID
    val mapsId: String get() = prefix + MAPS_ID

    /** The files in `assets/data` that the charts are read from. */
    val bladeChartsFile: String get() = "${prefix}charts"
    val bladeInfoFile: String get() = "${prefix}blade_info"

    /** The list that says which Blades are a spoiler. */
    val bladesId: String get() = "${prefix}rare_blades"

    /** Whether an entry of this game that needs the Expansion Pass has to say so. All of Torna does. */
    val showsExpansionBadge: Boolean get() = this == MAIN

    companion object {
        /** What a Torna screen says while the Expansion Pass is switched off. */
        const val SWITCHED_OFF = "This is turned off. Turn on Expansion Pass content in Settings to see it."

        /** The game an entry, list or map id belongs to. */
        fun of(id: String): Campaign = if (id.startsWith(TORNA.prefix)) TORNA else MAIN
    }
}
