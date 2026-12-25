package com.safemode.safekeepingforxc2

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.safemode.safekeepingforxc2.data.local.ChecklistProgressDao
import com.safemode.safekeepingforxc2.data.local.ChecklistProgressEntity
import com.safemode.safekeepingforxc2.data.local.CounterDao
import com.safemode.safekeepingforxc2.data.local.CounterEntity
import com.safemode.safekeepingforxc2.data.local.FavoriteDao
import com.safemode.safekeepingforxc2.data.local.FavoriteEntity
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.File

/** The real bundled data, read straight off disk. */
fun bundledReference() = ReferenceRepository(readAsset = { File("src/main/assets/data/$it.json").readText() })

class FakeChecklistDao : ChecklistProgressDao {
    val rows = MutableStateFlow<List<ChecklistProgressEntity>>(emptyList())

    override fun observeCheckedIds(categoryId: String): Flow<List<String>> =
        rows.map { all -> all.filter { it.categoryId == categoryId && it.isChecked }.map { it.itemId } }

    override fun observeChecked(): Flow<List<ChecklistProgressEntity>> =
        rows.map { all -> all.filter { it.isChecked } }

    override suspend fun snapshot() = rows.value

    override suspend fun upsert(entity: ChecklistProgressEntity) = upsertAll(listOf(entity))

    override suspend fun upsertAll(entities: List<ChecklistProgressEntity>) = rows.update { old ->
        val keys = entities.map { it.categoryId to it.itemId }.toSet()
        old.filterNot { (it.categoryId to it.itemId) in keys } + entities
    }

    override suspend fun clearCategory(categoryId: String) =
        rows.update { old -> old.filterNot { it.categoryId == categoryId } }

    override suspend fun clearAll() {
        rows.value = emptyList()
    }
}

class FakeCounterDao : CounterDao {
    val rows = MutableStateFlow<List<CounterEntity>>(emptyList())

    override fun observeCategory(categoryId: String): Flow<List<CounterEntity>> =
        rows.map { all -> all.filter { it.categoryId == categoryId } }

    override suspend fun snapshot() = rows.value

    override suspend fun upsert(entity: CounterEntity) = upsertAll(listOf(entity))

    override suspend fun upsertAll(entities: List<CounterEntity>) = rows.update { old ->
        val keys = entities.map { it.categoryId to it.itemId }.toSet()
        old.filterNot { (it.categoryId to it.itemId) in keys } + entities
    }

    override suspend fun delete(categoryId: String, itemIds: List<String>) =
        rows.update { old -> old.filterNot { it.categoryId == categoryId && it.itemId in itemIds } }

    override suspend fun clearCategory(categoryId: String) =
        rows.update { old -> old.filterNot { it.categoryId == categoryId } }

    override suspend fun clearAll() {
        rows.value = emptyList()
    }
}

class FakeFavoriteDao : FavoriteDao {
    val rows = MutableStateFlow<List<FavoriteEntity>>(emptyList())

    override fun observeAll(): Flow<List<FavoriteEntity>> = rows

    override fun observeCategory(categoryId: String): Flow<List<String>> =
        rows.map { all -> all.filter { it.categoryId == categoryId }.map { it.itemId } }

    override suspend fun snapshot() = rows.value

    override suspend fun upsert(entity: FavoriteEntity) = upsertAll(listOf(entity))

    override suspend fun upsertAll(entities: List<FavoriteEntity>) = rows.update { old ->
        val keys = entities.map { it.categoryId to it.itemId }.toSet()
        old.filterNot { (it.categoryId to it.itemId) in keys } + entities
    }

    override suspend fun delete(categoryId: String, itemId: String) =
        rows.update { old -> old.filterNot { it.categoryId == categoryId && it.itemId == itemId } }

    override suspend fun clearAll() {
        rows.value = emptyList()
    }
}

/** Preferences held in memory. */
class FakeDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(state.value).also { state.value = it }
}
