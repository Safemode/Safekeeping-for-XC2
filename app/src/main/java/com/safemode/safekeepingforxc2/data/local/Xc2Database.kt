package com.safemode.safekeepingforxc2.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Holds only what the player has done. The schema is exported to `app/schemas`, and any change to it
 * needs a new version and a migration, or updating the app would lose progress.
 */
@Database(
    entities = [ChecklistProgressEntity::class, FavoriteEntity::class, CounterEntity::class],
    version = 1,
    exportSchema = true
)
abstract class Xc2Database : RoomDatabase() {
    abstract fun checklistProgressDao(): ChecklistProgressDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun counterDao(): CounterDao

    companion object {
        const val NAME = "safekeeping.db"
    }
}
