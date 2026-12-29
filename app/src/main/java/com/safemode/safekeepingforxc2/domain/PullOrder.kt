package com.safemode.safekeepingforxc2.domain

import com.safemode.safekeepingforxc2.data.reference.Element
import com.safemode.safekeepingforxc2.data.reference.PullBlade
import com.safemode.safekeepingforxc2.data.reference.PullOdds
import com.safemode.safekeepingforxc2.data.reference.SAVE_GROUPS
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/** Fewer Blades than this say too little about the group. */
const val ENOUGH_BLADES = 3

private const val PITY_AT = 100

/**
 * What a Core Crystal does to the odds. [tries] is how often it has a chance at a rare Blade at all, and [points] what
 * it adds towards a pity Blade when it misses.
 */
enum class CoreCrystal(val label: String, val boost: Double, val tries: Double, val points: Int) {
    COMMON("Common", 1.0, 0.24, 5),
    RARE("Rare", 1.5, 0.99, 25),
    LEGENDARY("Legendary", 3.0, 0.99, 50)
}

/** An Idea a Driver has levels in. Each level helps the rare Blades of its two elements. */
enum class Idea(val label: String, val elements: Set<String>) {
    BRAVERY("Bravery", setOf(Element.FIRE.label, Element.WATER.label)),
    TRUTH("Truth", setOf(Element.WIND.label, Element.ICE.label)),
    COMPASSION("Compassion", setOf(Element.ELECTRIC.label, Element.EARTH.label)),
    JUSTICE("Justice", setOf(Element.LIGHT.label, Element.DARK.label));

    companion object {
        /** As high as a Driver gets, and as high as one crystal gets with boosters. */
        const val MAX_LEVEL = 10
        const val MAX_BOOSTED = 15

        /** What each level adds to the odds. */
        const val PER_LEVEL = 0.05

        fun of(element: String?): Idea? = entries.firstOrNull { element in it.elements }
    }
}

/** How likely a Blade is, for one player. */
data class PullChance(
    val id: String,
    /** The chance that it is the next rare Blade to come, from 0 to 1. */
    val next: Double,
    /** The chance that one crystal gives it, pity included, from 0 to 1. */
    val perCrystal: Double,
    /** The chance that it is a pity Blade of the player's group, from 0 to 1. */
    val pity: Double
)

/** The Blades that say something about the group. */
private val PullOdds.telling: List<PullBlade> get() = blades.filterNot { it.later }

/** How many of [owned] say something about the group. */
fun PullOdds.countTelling(owned: Set<String>): Int = telling.count { it.id in owned }

/**
 * The chance of each save group, from which Blades the player has. All the same when that says nothing, as with none
 * of the Blades or all of them.
 */
fun PullOdds.groupChances(owned: Set<String>): List<Double> {
    val has = telling.map { it.id in owned }
    val count = has.count { it }
    val even = List(SAVE_GROUPS) { 1.0 / SAVE_GROUPS }
    if (count == 0 || count == has.size) return even
    val logs = found.map { group ->
        val rates = group[count - 1]
        rates.indices.sumOf { ln(if (has[it]) rates[it] else 1 - rates[it]) } - ln(chanceOfCount(rates, count))
    }
    // From the best one, as the numbers are too small to be raised on their own.
    val best = logs.max()
    val weights = logs.map { exp(it - best) }
    return weights.map { it / weights.sum() }
}

/** The chance that exactly [count] of [rates] come true. */
private fun chanceOfCount(rates: List<Double>, count: Int): Double {
    val chances = DoubleArray(count + 1).also { it[0] = 1.0 }
    rates.forEach { rate ->
        for (n in count downTo 1) chances[n] = chances[n] * (1 - rate) + chances[n - 1] * rate
        chances[0] *= 1 - rate
    }
    return chances[count]
}

/**
 * The Blades still to come, the most likely next one first. [groups] is the chance of each save group, [later] whether
 * the New Game Plus Blades can come too. [helped] are the Blades of the Idea that counts, which is at [ideaLevel].
 * Luck is left out: it helps every Blade alike.
 */
fun PullOdds.pullOrder(
    owned: Set<String>,
    groups: List<Double>,
    crystal: CoreCrystal,
    later: Boolean,
    switch2: Boolean,
    helped: Set<String> = emptySet(),
    ideaLevel: Int = 0
): List<PullChance> {
    val left = blades.filter { it.id !in owned && (later || !it.later) }
    if (left.isEmpty()) return emptyList()
    val next = DoubleArray(left.size)
    val perCrystal = DoubleArray(left.size)
    val pityChance = DoubleArray(left.size)
    val isHelped = left.map { it.id in helped }
    groups.forEachIndexed { group, weight ->
        val odds = left.map { (if (switch2 && it.sw2 != null) it.sw2 else it.odds[group]) / 100 }
        val isPity = left.map { it.id in pity[group] }
        val each = odds.mapIndexed { i, chance ->
            minOf(chance * crystal.boost * (if (isHelped[i]) 1 + Idea.PER_LEVEL * ideaLevel else 1.0), 1.0)
        }
        // At least one of the helped Blades by luck, and at least one of the rest.
        fun anyOf(of: Boolean) = 1 - each.filterIndexed { i, _ -> isHelped[i] == of }.fold(1.0) { miss, chance -> miss * (1 - chance) }
        fun sumOf(of: Boolean) = each.filterIndexed { i, _ -> isHelped[i] == of }.sum()
        val anyHelped = anyOf(true)
        val anyOther = anyOf(false)
        val sumHelped = sumOf(true)
        val sumOther = sumOf(false)
        val any = crystal.tries * (1 - (1 - anyHelped) * (1 - anyOther))
        // Pity comes after this many misses in a row, and any rare Blade starts the count over.
        val misses = PITY_AT / crystal.points
        val allMiss = (1 - any).pow(misses)
        val byPity = if (isPity.any { it }) allMiss / ((1 - allMiss) / any) else 0.0
        val pityOdds = odds.filterIndexed { i, _ -> isPity[i] }.sum()
        val chances = left.indices.map { i ->
            // When several come up at once, one of the helped Blades wins.
            val byLuck = if (isHelped[i]) anyHelped * each[i] / sumHelped else (1 - anyHelped) * anyOther * each[i] / sumOther
            crystal.tries * byLuck + if (isPity[i]) byPity * odds[i] / pityOdds else 0.0
        }
        chances.forEachIndexed { i, chance ->
            next[i] += weight * chance / chances.sum()
            perCrystal[i] += weight * chance
            if (isPity[i]) pityChance[i] += weight
        }
    }
    return left.indices.map { PullChance(left[it].id, next[it], perCrystal[it], pityChance[it]) }.sortedByDescending { it.next }
}
