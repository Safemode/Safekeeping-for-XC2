package com.safemode.safekeepingforxc2.data.local

import androidx.room.Entity
import androidx.room.Index

/**
 * A single "the player has done this" record.
 *
 * Only the player's progress lives in the database. What each item is called and where it is comes
 * from the JSON in `assets/data`, so correcting a location is a data edit rather than a schema
 * migration.
 *
 * Every tracked list shares this one table, keyed by [categoryId]. New lists add rows, never columns.
 */
@Entity(
    tableName = "checklist_progress",
    primaryKeys = ["categoryId", "itemId"],
    indices = [Index("categoryId")]
)
data class ChecklistProgressEntity(
    val categoryId: String,
    val itemId: String,
    val isChecked: Boolean,
    val updatedAt: Long
)
