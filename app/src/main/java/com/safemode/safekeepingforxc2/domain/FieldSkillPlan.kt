package com.safemode.safekeepingforxc2.domain

import com.safemode.safekeepingforxc2.data.reference.BladeChart
import com.safemode.safekeepingforxc2.data.reference.BladeInfo
import com.safemode.safekeepingforxc2.data.reference.MapData
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.NodeGroup
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem

/**
 * Three Drivers with three Blades each. Their levels in a field skill add up. The Switch 2 Edition counts every Blade the
 * player has, equipped or not, so the limit only holds on the original Switch and for who goes on a Merc Mission.
 */
const val ENGAGED_BLADES = 9

/** A Blade and the level of each of its field skills. */
data class SkilledBlade(val id: String, val name: String, val levels: Map<String, Int>)

/** Something field skills open: a chest, a spot on a map or a Merc Mission. */
data class SkillSpot(
    val key: String,
    val title: String,
    val place: String,
    /** Skill to level. */
    val needs: Map<String, Int>,
    /** Its entry, for a chest or a mission. */
    val categoryId: String? = null,
    val itemId: String? = null,
    /** Where it is, for a spot that has no entry. */
    val focus: MapFocus? = null
)

/** How a set of Blades does at a spot. */
data class SkillPlan(
    val spot: SkillSpot,
    /** The Blades it takes, the most useful first. */
    val team: List<String>,
    /** What they still lack: skill to levels. Empty when they can do it. */
    val missing: Map<String, Int>,
    /** Blades outside the set that have a missing skill. */
    val couldHelp: List<String> = emptyList()
) {
    val isPossible: Boolean get() = missing.isEmpty()
}

private val NEED = Regex("(\\p{L}[\\p{L}' -]*?) (\\d+)(?:, |$)")
private val SKILL_LEVEL = Regex("(.+) Lv\\. (\\d+)")

/** "Lockpicking 5, Focus 5" as skill to level. */
internal fun String.skillNeeds(): Map<String, Int> =
    NEED.findAll(this).associate { it.groupValues[1] to it.groupValues[2].toInt() }

/**
 * The field skills of a Blade. [unlocked] holds the ids of its unlocked nodes, or is null for the levels it can reach.
 * A skill's first level is there from the moment the Blade is, when nothing is asked for it.
 */
fun BladeChart.fieldSkills(unlocked: Set<String>?): Map<String, Int> = columns
    .filter { it.group == NodeGroup.FIELD }
    .mapNotNull { column ->
        column.nodes
            .filter { unlocked == null || nodeId(column, it) in unlocked || it.requirement == null && it.ring == 1 }
            .mapNotNull { SKILL_LEVEL.matchEntire(it.effect)?.groupValues?.get(2)?.toInt() }
            .maxOrNull()?.let { column.name to it }
    }
    .toMap()

fun skilledBlades(blades: List<BladeInfo>, charts: List<BladeChart>, unlocked: Set<String>?): List<SkilledBlade> {
    val byId = charts.associateBy { it.id }
    return blades.mapNotNull { blade -> byId[blade.id]?.let { SkilledBlade(blade.id, blade.name, it.fieldSkills(unlocked)) } }
}

/** Every chest that field skills open. */
fun chestSpots(chests: List<ReferenceItem>, categoryId: String): List<SkillSpot> = chests.mapNotNull { chest ->
    // A chest behind a second lock names its skills twice over.
    val needs = chest.detail.split(". ").filter { it.startsWith("Needs ") }.map { it.removePrefix("Needs ").skillNeeds() }
        .fold(emptyMap<String, Int>()) { all, lock -> all + lock.mapValues { (skill, level) -> maxOf(level, all[skill] ?: 0) } }
    if (needs.isEmpty()) return@mapNotNull null
    SkillSpot(chest.id, chest.title, listOfNotNull(chest.section, chest.location).joinToString(": "), needs, categoryId, chest.id)
}

/** Everything else on the maps that asks for field skills, such as jumps and fallen trees. */
fun mapSpots(data: MapData, skillsId: String): List<SkillSpot> = data.maps.flatMap { map ->
    map.points.filter { it.kind != MapKind.TREASURE }.mapNotNull { point ->
        val needs = point.lines.filter { "eeds " in it }.map { it.substringAfter("eeds ").skillNeeds() }.firstOrNull { it.isNotEmpty() }
            ?: return@mapNotNull null
        val skill = data.links.firstOrNull { it.categoryId == skillsId && it.name in needs }
        val key = "${map.id}/${point.x}/${point.y}/${point.title}"
        SkillSpot(key, point.title, "${map.region}: ${map.name}", needs, focus = skill?.let { MapFocus(map.id, skillsId, it.itemId) })
    }
}.distinctBy { it.key }

/** The Merc Missions that ask for field skills. Any level will do. */
fun missionSpots(missions: List<ReferenceItem>, categoryId: String): List<SkillSpot> = missions.mapNotNull { mission ->
    val skills = mission.location.substringAfter("Field skills: ", "").split(", ").filter { it.isNotBlank() }
    if (skills.isEmpty()) return@mapNotNull null
    SkillSpot(mission.id, mission.title, mission.section.orEmpty(), skills.associateWith { 1 }, categoryId, mission.id)
}

/**
 * The fewest of [blades] for a spot, found by always taking the one that adds the most. [others] are Blades that
 * aren't in the set, whose names are offered when it falls short.
 */
fun SkillSpot.plan(blades: List<SkilledBlade>, others: List<SkilledBlade> = emptyList(), limit: Int = ENGAGED_BLADES): SkillPlan {
    val left = needs.toMutableMap()
    fun SkilledBlade.adds() = left.entries.sumOf { (skill, level) -> minOf(level, levels[skill] ?: 0) }
    val spare = blades.toMutableList()
    val team = mutableListOf<String>()
    while (left.isNotEmpty() && team.size < limit) {
        val best = spare.maxByOrNull { it.adds() }?.takeIf { it.adds() > 0 } ?: break
        spare -= best
        team += best.name
        best.levels.forEach { (skill, level) -> left[skill]?.let { if (it <= level) left -= skill else left[skill] = it - level } }
    }
    val couldHelp = others.map { it to it.adds() }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first.name }
    return SkillPlan(this, team, left.toMap(), couldHelp)
}
