package com.safemode.safekeepingforxc2.di

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import androidx.room.withTransaction
import com.safemode.safekeepingforxc2.BuildConfig
import com.safemode.safekeepingforxc2.data.local.Xc2Database
import com.safemode.safekeepingforxc2.data.repository.BackupRepository
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.FavoritesRepository
import com.safemode.safekeepingforxc2.data.repository.ReferenceRepository
import com.safemode.safekeepingforxc2.data.repository.SettingsRepository
import com.safemode.safekeepingforxc2.domain.MapMemory

/**
 * A settings file that can't be parsed is replaced with defaults rather than left to throw: every
 * screen reads settings, so an unreadable file would otherwise crash the app on each launch. Only
 * preferences live here - progress is in the database and is untouched.
 */
private val Context.settingsDataStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/** Manual dependency container. The app is small enough that Hilt would be overhead. */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val database by lazy {
        Room.databaseBuilder(appContext, Xc2Database::class.java, Xc2Database.NAME).build()
    }

    val mapMemory = MapMemory()

    val settingsRepository by lazy { SettingsRepository(appContext.settingsDataStore) }

    val referenceRepository by lazy {
        ReferenceRepository(readAsset = { name ->
            appContext.assets.open("data/$name.json").bufferedReader().use { it.readText() }
        }, storyReached = settingsRepository.storyReached)
    }

    val checklistRepository by lazy {
        ChecklistRepository(
            dao = database.checklistProgressDao(),
            counterDao = database.counterDao(),
            reference = referenceRepository,
            contentFilter = settingsRepository.contentFilter
        )
    }

    val favoritesRepository by lazy { FavoritesRepository(database.favoriteDao()) }

    val backupRepository by lazy {
        BackupRepository(
            inTransaction = { block -> database.withTransaction { block() } },
            checklistDao = database.checklistProgressDao(),
            counterDao = database.counterDao(),
            favoriteDao = database.favoriteDao(),
            settingsRepository = settingsRepository,
            appVersion = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE
        )
    }
}
