package com.safemode.safekeepingforxc2.data.reference

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** What the chart screens need to know about a Blade. The full entry is in the Rare Blades list. */
@JsonClass(generateAdapter = true)
data class BladeInfo(
    val id: String,
    val name: String,
    /** An [Element] label, or "Any" for a customizable Blade. */
    val element: String,
    val weapon: String,
    val role: String,
    val ng: Boolean = false,
    val dlc: Boolean = false,
    val sw2: Boolean = false
)

/** One Blade's affinity chart: up to ten spokes of up to five nodes, one per ring. */
@JsonClass(generateAdapter = true)
data class BladeChart(val id: String, val columns: List<ChartColumn>) {
    val nodeIds: List<String> get() = columns.flatMap { column -> column.nodes.map { nodeId(column, it) } }

    /** The key a node's progress is stored under. Frozen: see `FrozenIdsTest`. */
    fun nodeId(column: ChartColumn, node: ChartNode): String = "$id/${column.key}_${node.ring}"
}

@JsonClass(generateAdapter = true)
data class ChartColumn(
    val key: String,
    val name: String,
    /** "Affinity", "Special 1-3", "Battle Skill" or "Field Skill". */
    val kind: String,
    val nodes: List<ChartNode>
) {
    val group: NodeGroup
        get() = when {
            kind == "Affinity" -> NodeGroup.AFFINITY
            kind.startsWith("Special") -> NodeGroup.SPECIAL
            kind == "Battle Skill" -> NodeGroup.BATTLE
            else -> NodeGroup.FIELD
        }
}

enum class NodeGroup(val label: String) {
    AFFINITY("Affinity"),
    SPECIAL("Specials"),
    BATTLE("Battle Skills"),
    FIELD("Field Skills")
}

@JsonClass(generateAdapter = true)
data class ChartNode(
    @Json(name = "t") val ring: Int,
    @Json(name = "e") val effect: String,
    /** What unlocks it, or null for a node that is open from the start. */
    @Json(name = "r") val requirement: String? = null,
    /** How many times the requirement has to be met, when it is counted. */
    @Json(name = "n") val count: Int? = null,
    /** What [requirement] names that has an entry of its own. */
    @Json(name = "l") val links: List<EntryLink> = emptyList()
)

const val CHART_RINGS = 5

@JsonClass(generateAdapter = true)
data class DriverChart(val id: String, val name: String, val skills: List<DriverSkill>) {
    /** The key a skill's progress is stored under. Frozen: see `FrozenIdsTest`. */
    fun skillId(skill: DriverSkill): String = "$id/${skill.id}"
}

@JsonClass(generateAdapter = true)
data class DriverSkill(
    val id: String,
    val name: String,
    val effect: String,
    val sp: Int,
    /** 1 for the first page, 2 for the one New Game Plus opens. */
    val round: Int,
    val col: Int,
    val row: Int
)
