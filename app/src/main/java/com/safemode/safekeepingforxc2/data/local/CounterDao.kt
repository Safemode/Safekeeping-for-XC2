package com.safemode.safekeepingforxc2.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CounterDao {

    @Query("SELECT * FROM counter WHERE categoryId = :categoryId")
    fun observeCategory(categoryId: String): Flow<List<CounterEntity>>

    /** Every count in one read, for writing a backup file. */
    @Query("SELECT * FROM counter ORDER BY categoryId, itemId")
    suspend fun snapshot(): List<CounterEntity>

    @Upsert
    suspend fun upsert(entity: CounterEntity)

    @Upsert
    suspend fun upsertAll(entities: List<CounterEntity>)

    @Query("DELETE FROM counter WHERE categoryId = :categoryId AND itemId IN (:itemIds)")
    suspend fun delete(categoryId: String, itemIds: List<String>)

    @Query("DELETE FROM counter WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: String)

    @Query("DELETE FROM counter")
    suspend fun clearAll()
}
