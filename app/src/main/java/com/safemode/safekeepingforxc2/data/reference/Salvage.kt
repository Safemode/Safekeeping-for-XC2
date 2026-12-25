package com.safemode.safekeepingforxc2.data.reference

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SalvagePoint(
    val id: String,
    val name: String,
    val area: String,
    val note: String? = null,
    val dlc: Boolean = false,
    /** Usually one. A point the story changes has a before and an after. */
    val variants: List<SalvageVariant>,
    val maps: List<MapSpot> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SalvageVariant(val label: String = "", val cylinders: List<CylinderTable>)

@JsonClass(generateAdapter = true)
data class CylinderTable(
    val cylinder: String,
    /** Chance of a treasure chest coming up, in percent. */
    val chest: Double,
    /** Chance of enemies coming up, in percent. */
    val monsters: Double,
    val treasure: List<Drop> = emptyList(),
    val items: List<Drop> = emptyList(),
    val enemies: List<String> = emptyList()
)

/** An item and its chance per draw, in percent. Stored in the asset as a `[name, percent]` pair. */
data class Drop(val name: String, val percent: Double)

/** 13.0 reads "13%", 4.5 reads "4.5%". */
fun Double.asPercent(): String =
    if (this == Math.rint(this)) "${toInt()}%" else "${this}%"
