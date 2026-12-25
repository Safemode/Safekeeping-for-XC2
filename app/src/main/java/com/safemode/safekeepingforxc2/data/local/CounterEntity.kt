package com.safemode.safekeepingforxc2.data.local

import androidx.room.Entity
import androidx.room.Index

/**
 * How far the player has got with a requirement that has to be met several times, such as
 * "defeat 10 of these". Only partial progress lives here: whether the item itself is done is its
 * row in [ChecklistProgressEntity], under the same pair of ids.
 */
@Entity(
    tableName = "counter",
    primaryKeys = ["categoryId", "itemId"],
    indices = [Index("categoryId")]
)
data class CounterEntity(
    val categoryId: String,
    val itemId: String,
    val count: Int,
    val updatedAt: Long
)
