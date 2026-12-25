package com.safemode.safekeepingforxc2.data.repository

import com.safemode.safekeepingforxc2.data.local.ChecklistProgressDao
import com.safemode.safekeepingforxc2.data.local.ChecklistProgressEntity
import com.safemode.safekeepingforxc2.data.local.CounterDao
import com.safemode.safekeepingforxc2.data.local.CounterEntity
import com.safemode.safekeepingforxc2.domain.ProgressCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * The player's ticks and counts. Everything tickable goes through here, whichever screen it is
 * ticked on: list entries, affinity chart nodes and Driver skills are all a category id plus an
 * item id.
 */
class ChecklistRepository(
    private val dao: ChecklistProgressDao,
    private val counterDao: CounterDao,
    private val reference: ReferenceRepository,
    private val contentFilter: Flow<ContentFilter>
) {
    /** The ticked ids in one list. */
    fun observeChecked(categoryId: String): Flow<Set<String>> =
        dao.observeCheckedIds(categoryId).map { it.toSet() }.distinctUntilChanged()

    /**
     * Which items are ticked, in every category at once, as category id to item ids. A row can exist
     * with `isChecked = false`, so absence from this map means "not ticked" whether or not the item
     * was ever touched.
     */
    fun observeCheckedByCategory(): Flow<Map<String, Set<String>>> =
        dao.observeChecked().map { rows ->
            rows.groupBy({ it.categoryId }, { it.itemId }).mapValues { (_, ids) -> ids.toSet() }
        }

    /**
     * Found and total for each of [routeIds], in that order. Shared by Home and the drawer so the
     * two can't drift. Entries the content switches turn off are left out of both numbers.
     */
    fun observeProgress(routeIds: List<String>): Flow<List<ProgressCount>> = combine(
        flow { emit(routeIds.map { reference.trackedEntries(it) }) },
        observeCheckedByCategory(),
        contentFilter
    ) { entries, checked, filter ->
        routeIds.mapIndexed { index, routeId ->
            val counted = entries[index].filter { filter.includes(it.dlc, it.ng, it.sw2) }
            val ticked = checked[routeId].orEmpty()
            ProgressCount(found = counted.count { it.id in ticked }, total = counted.size)
        }
    }.distinctUntilChanged()

    suspend fun setChecked(categoryId: String, itemId: String, checked: Boolean) =
        setChecked(categoryId, listOf(itemId), checked)

    /** Ticks or unticks several at once, in one write, so the screen redraws once. */
    suspend fun setChecked(categoryId: String, itemIds: Collection<String>, checked: Boolean) {
        val now = System.currentTimeMillis()
        dao.upsertAll(itemIds.map { ChecklistProgressEntity(categoryId, it, checked, now) })
    }

    /** How far each counted requirement in a list has got. A missing id is at zero. */
    fun observeCounts(categoryId: String): Flow<Map<String, Int>> =
        counterDao.observeCategory(categoryId)
            .map { rows -> rows.associate { it.itemId to it.count } }
            .distinctUntilChanged()

    /**
     * Sets a counted requirement to [count] out of [target], and ticks the item when the target is
     * reached or unticks it when the count drops back below.
     */
    suspend fun setCount(categoryId: String, itemId: String, count: Int, target: Int) {
        val bounded = count.coerceIn(0, target)
        val now = System.currentTimeMillis()
        counterDao.upsert(CounterEntity(categoryId, itemId, bounded, now))
        dao.upsert(ChecklistProgressEntity(categoryId, itemId, bounded >= target, now))
    }

    suspend fun clearCategory(categoryId: String) {
        dao.clearCategory(categoryId)
        counterDao.clearCategory(categoryId)
    }

    /** Clears the ticks and counts of [itemIds] only, for resetting one Blade or one Driver. */
    suspend fun clearItems(categoryId: String, itemIds: Collection<String>) {
        setChecked(categoryId, itemIds, false)
        // SQLite caps the number of values in one statement, and a chart is well under it.
        counterDao.delete(categoryId, itemIds.toList())
    }
}
