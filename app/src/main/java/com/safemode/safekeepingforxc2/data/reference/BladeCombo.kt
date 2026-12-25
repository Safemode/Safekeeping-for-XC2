package com.safemode.safekeepingforxc2.data.reference

import com.squareup.moshi.JsonClass

/** One step of the Blade Combo tree. [parent] is null for the eight single-element openers. */
@JsonClass(generateAdapter = true)
data class ComboStep(
    val id: String,
    val name: String,
    val element: String,
    val stage: Int,
    val parent: String? = null
)

/** A finished combo, opener first. */
data class ComboRoute(val steps: List<ComboStep>, /** The enemy ability the last element seals. */ val seal: String?) {
    val elements: List<String> get() = steps.map { it.element }
    val id: String get() = steps.last().id
    val name: String get() = steps.last().name
}

/** Every full route through the tree, in the order the data lists the finishers. */
fun comboRoutes(steps: List<ComboStep>, seals: Map<String, String>): List<ComboRoute> {
    val byId = steps.associateBy { it.id }
    return steps.filter { it.stage == 3 }.map { last ->
        val route = generateSequence(last) { step -> step.parent?.let(byId::get) }.toList().asReversed()
        ComboRoute(route, seals[last.element])
    }
}

/**
 * The routes a team with these [elements] can finish. An element can fill more than one step, since
 * one Blade can use its Special again. With none picked, every route counts.
 */
fun List<ComboRoute>.possibleWith(elements: Set<String>): List<ComboRoute> =
    if (elements.isEmpty()) this else filter { route -> route.elements.all { it in elements } }
