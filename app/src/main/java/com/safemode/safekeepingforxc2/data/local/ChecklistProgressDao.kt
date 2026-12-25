package com.safemode.safekeepingforxc2.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChecklistProgressDao {

    @Query("SELECT itemId FROM checklist_progress WHERE categoryId = :categoryId AND isChecked = 1")
    fun observeCheckedIds(categoryId: String): Flow<List<String>>

    /** The ticked rows across every category at once, for the counts and the screens that mix lists. */
    @Query("SELECT * FROM checklist_progress WHERE isChecked = 1")
    fun observeChecked(): Flow<List<ChecklistProgressEntity>>

    /** Every category's progress in one read, for writing a backup file. */
    @Query("SELECT * FROM checklist_progress ORDER BY categoryId, itemId")
    suspend fun snapshot(): List<ChecklistProgressEntity>

    @Upsert
    suspend fun upsert(entity: ChecklistProgressEntity)

    @Upsert
    suspend fun upsertAll(entities: List<ChecklistProgressEntity>)

    @Query("DELETE FROM checklist_progress WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: String)

    @Query("DELETE FROM checklist_progress")
    suspend fun clearAll()
}
