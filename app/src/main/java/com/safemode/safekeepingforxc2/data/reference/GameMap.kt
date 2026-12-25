package com.safemode.safekeepingforxc2.data.reference

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

const val MAPS_ID = "maps"
const val MAPS_LABEL = "Maps"

/** Everything in `maps.json`, and in `torna_maps.json` for Torna. */
@JsonClass(generateAdapter = true)
data class MapData(
    /** Every name the points' lines use that has an entry of its own. Kept once, not on each point. */
    val links: List<EntryLink>,
    val maps: List<GameMap>
)

/**
 * One floor or area. Positions run from 0 to 1000, left to right and top to bottom, with north up.
 */
@JsonClass(generateAdapter = true)
data class GameMap(
    val id: String,
    val name: String,
    val region: String,
    /** The same map on FrontierNav, which has enemies, shops and doors as well. */
    val url: String,
    /** The left, top, right and bottom of the part its picture, `assets/maps/<id>.webp`, covers. */
    val art: List<Float>,
    val points: List<MapPoint>
)

@JsonClass(generateAdapter = true)
data class MapPoint(
    @Json(name = "k") val kindId: String,
    val x: Float,
    val y: Float,
    /** What it is called, for a point that has a name. */
    @Json(name = "t") val name: String? = null,
    /** What it gives or needs. */
    @Json(name = "s") val lines: List<String> = emptyList(),
    /** The entry about it, when a list has one. */
    @Json(name = "c") val categoryId: String? = null,
    @Json(name = "i") val itemId: String? = null,
    val dlc: Boolean = false,
    val ng: Boolean = false,
    val sw2: Boolean = false
) {
    val kind: MapKind get() = MapKind.of(kindId)

    val title: String get() = name ?: kind.single

    val entry: EntryLink? get() = if (categoryId == null || itemId == null) null else EntryLink(title, categoryId, itemId)
}

/**
 * The kinds of point, in the order the filters show them. [id] is how the data names one. Camps, barrels and
 * the run from slate pieces to field skill spots are only in Torna.
 */
enum class MapKind(val id: String, val label: String, val single: String) {
    TRAVEL("travel", "Travel points", "Travel point"),
    PLACE("place", "Places", "Place"),
    SECRET("secret", "Secret areas", "Secret area"),
    CAMP("camp", "Camps", "Camp"),
    TREASURE("treasure", "Treasure", "Treasure chest"),
    BARREL("barrel", "Green barrels", "Green barrel"),
    UNIQUE("unique", "Unique monsters", "Unique monster"),
    SALVAGE("salvage", "Salvage", "Salvage point"),
    QUEST("quest", "Quests", "Quest"),
    HEART("heart", "Heart-to-hearts", "Heart-to-heart"),
    SLATE("slate", "Slate pieces", "Slate piece"),
    BARNEY("barney", "Barney Stones", "Barney Stone"),
    CORE("core", "Antibody Cores", "Titan Antibody Core"),
    MIASMA("miasma", "Ether miasma", "Ether miasma"),
    MACHINE("machine", "Old machines", "Old machine"),
    GATE("gate", "Field skill spots", "Field skill spot"),
    CLIMB("climb", "Climbing", "Climbing spot"),
    AGRONOMY("agronomy", "Agronomy", "Agronomy point"),
    BOTANY("botany", "Botany", "Botany point"),
    ENTOMOLOGY("entomology", "Entomology", "Entomology point"),
    FORESTRY("forestry", "Forestry", "Forestry point"),
    ICHTHYOLOGY("ichthyology", "Ichthyology", "Ichthyology point"),
    MINERALOGY("mineralogy", "Mineralogy", "Mineralogy point"),
    PATCH("patch", "Special spots", "Special collection point");

    val isCollection: Boolean get() = ordinal >= AGRONOMY.ordinal

    companion object {
        private val byId = entries.associateBy { it.id }

        fun of(id: String): MapKind = byId[id] ?: PLACE
    }
}

/** A map an entry is on, and how many points there are about it. */
@JsonClass(generateAdapter = true)
data class MapSpot(
    @Json(name = "m") val mapId: String,
    @Json(name = "n") val name: String,
    @Json(name = "p") val points: Int
)

/** What the Maps screen is asked to open: a map, and the entry to pick out on it. */
data class MapFocus(val mapId: String, val categoryId: String, val itemId: String) {
    val id: String get() = "$mapId/$categoryId/$itemId"

    companion object {
        fun parse(id: String?): MapFocus? =
            id?.split('/', limit = 3)?.takeIf { it.size == 3 }?.let { (map, category, item) -> MapFocus(map, category, item) }
    }
}

/** The points about one entry: those that are the entry, and those that give it. */
fun MapData.pointsAbout(map: GameMap, categoryId: String, itemId: String): Set<MapPoint> {
    val names = links.filter { it.categoryId == categoryId && it.itemId == itemId }
    // All the links decide, so "Sapphire Chip" is not taken for a Sapphire.
    fun names(line: String) = names.any { it.name in line } && line.linkSpans(links).any { it.link in names }
    return map.points.filterTo(LinkedHashSet()) { point ->
        (point.categoryId == categoryId && point.itemId == itemId) || point.lines.any(::names)
    }
}

/** The points a search finds by name or by what they give. [foldedQuery] must not be blank. */
fun GameMap.pointsMatching(foldedQuery: String): Set<MapPoint> = points.filterTo(LinkedHashSet()) { point ->
    foldedQuery in point.title.foldForSearch() || point.lines.any { foldedQuery in it.foldForSearch() }
}
