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
    /** The same map on FrontierNav, for more about what is on it. */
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
    /** "unique" or "boss" for an enemy that is one. */
    @Json(name = "r") val rank: String? = null,
    val dlc: Boolean = false,
    val ng: Boolean = false,
    val sw2: Boolean = false
) {
    val kind: MapKind get() = MapKind.of(kindId)

    val title: String get() = name ?: kind.single

    /** What kind of thing it is, for the line under its name. */
    val label: String
        get() = when (rank) {
            "boss" -> "Boss"
            "unique" -> "Unique monster"
            else -> kind.single
        }

    /** Something a quest asks for, rather than where the quest starts. */
    val isObjective: Boolean get() = kind == MapKind.QUEST && lines.isNotEmpty()

    /** Whether its entry is one the player ticks off. */
    val canTick: Boolean get() = itemId != null && categoryId?.let(Categories::byId)?.trackProgress == true

    /** What its entry leaves out: this spot's own odds, levels and conditions. */
    val spotLines: List<String> get() = if (kind in MapKind.TOLD_BY_ENTRY) emptyList() else lines

    val entry: EntryLink? get() = if (categoryId == null || itemId == null) null else EntryLink(title, categoryId, itemId)
}

/** How the legend groups the kinds of point. */
enum class MapGroup(val label: String) {
    WAYS("Getting around"),
    SERVICES("Shops and services"),
    FINDS("Things to find"),
    COLLECTION("Collection points")
}

/**
 * The kinds of point, in the order the legend shows them. [id] is how the data names one. Camps, barrels and
 * the run from slate pieces to old machines are only in Torna.
 */
enum class MapKind(val id: String, val label: String, val single: String, val group: MapGroup) {
    TRAVEL("travel", "Travel points", "Travel point", MapGroup.WAYS),
    PLACE("place", "Locations", "Location", MapGroup.WAYS),
    SECRET("secret", "Secret areas", "Secret area", MapGroup.WAYS),
    CAMP("camp", "Camps", "Camp", MapGroup.WAYS),
    CLIMB("climb", "Climbing", "Climbing spot", MapGroup.WAYS),
    GATE("gate", "Field skill spots", "Field skill spot", MapGroup.WAYS),
    INTEREST("interest", "Points of interest", "Point of interest", MapGroup.WAYS),
    ELEVATOR("elevator", "Elevators", "Elevator", MapGroup.WAYS),
    DOOR("door", "Doors", "Door", MapGroup.WAYS),
    SHOP("shop", "Shops", "Shop", MapGroup.SERVICES),
    EXCHANGE("exchange", "Exchanges", "Exchange", MapGroup.SERVICES),
    REFINERY("refinery", "Aux Core refineries", "Aux Core refinery", MapGroup.SERVICES),
    INN("inn", "Inns", "Inn", MapGroup.SERVICES),
    TREASURE("treasure", "Treasure", "Treasure chest", MapGroup.FINDS),
    BARREL("barrel", "Green barrels", "Green barrel", MapGroup.FINDS),
    UNIQUE("unique", "Unique monsters", "Unique monster", MapGroup.FINDS),
    ENEMY("enemy", "Enemies", "Enemy", MapGroup.FINDS),
    SALVAGE("salvage", "Salvage", "Salvage point", MapGroup.FINDS),
    QUEST("quest", "Quests", "Quest", MapGroup.FINDS),
    HEART("heart", "Heart-to-hearts", "Heart-to-heart", MapGroup.FINDS),
    KEY("key", "Key items", "Key item", MapGroup.FINDS),
    SLATE("slate", "Slate pieces", "Slate piece", MapGroup.FINDS),
    BARNEY("barney", "Barney Stones", "Barney Stone", MapGroup.FINDS),
    CORE("core", "Antibody Cores", "Titan Antibody Core", MapGroup.FINDS),
    MIASMA("miasma", "Ether miasma", "Ether miasma", MapGroup.FINDS),
    MACHINE("machine", "Old machines", "Old machine", MapGroup.FINDS),
    AGRONOMY("agronomy", "Agronomy", "Agronomy point", MapGroup.COLLECTION),
    BOTANY("botany", "Botany", "Botany point", MapGroup.COLLECTION),
    ENTOMOLOGY("entomology", "Entomology", "Entomology point", MapGroup.COLLECTION),
    FORESTRY("forestry", "Forestry", "Forestry point", MapGroup.COLLECTION),
    ICHTHYOLOGY("ichthyology", "Ichthyology", "Ichthyology point", MapGroup.COLLECTION),
    MINERALOGY("mineralogy", "Mineralogy", "Mineralogy point", MapGroup.COLLECTION),
    PATCH("patch", "Special spots", "Special collection point", MapGroup.COLLECTION);

    val isCollection: Boolean get() = group == MapGroup.COLLECTION

    /** Off until the player turns it on: there are more enemies than everything else put together. */
    val startsHidden: Boolean get() = this == ENEMY

    companion object {
        private val byId = entries.associateBy { it.id }

        /** The kinds whose entry is about that one place, and says all there is to say. */
        val TOLD_BY_ENTRY: Set<MapKind> = setOf(TREASURE, UNIQUE, INN, BARNEY, CORE)

        /** What a map leaves out until the player says otherwise. */
        val HIDDEN_AT_FIRST: Set<MapKind> by lazy { entries.filter { it.startsHidden }.toSet() }

        fun of(id: String): MapKind = byId[id] ?: PLACE
    }
}

/**
 * A map an entry is on, and how many points there are about it. An entry that only names a place leads to the point
 * of that place, which is the entry [itemId] of the list [categoryId].
 */
@JsonClass(generateAdapter = true)
data class MapSpot(
    @Json(name = "m") val mapId: String,
    @Json(name = "n") val name: String,
    @Json(name = "p") val points: Int,
    @Json(name = "c") val categoryId: String? = null,
    @Json(name = "i") val itemId: String? = null
) {
    /** What to pick out on the map for the entry this belongs to. */
    fun focus(ownCategoryId: String, ownId: String) = MapFocus(mapId, categoryId ?: ownCategoryId, itemId ?: ownId)
}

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
    point.title.foldForSearch().hasWords(foldedQuery) || point.lines.any { it.foldForSearch().hasWords(foldedQuery) }
}
