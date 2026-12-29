package com.safemode.safekeepingforxc2.data.repository

import com.safemode.safekeepingforxc2.data.backup.BackupChecklistEntry
import com.safemode.safekeepingforxc2.data.backup.BackupCodec
import com.safemode.safekeepingforxc2.data.backup.BackupCounter
import com.safemode.safekeepingforxc2.data.backup.BackupCounts
import com.safemode.safekeepingforxc2.data.backup.BackupFavorite
import com.safemode.safekeepingforxc2.data.backup.BackupFile
import com.safemode.safekeepingforxc2.data.backup.BackupSettings
import com.safemode.safekeepingforxc2.data.backup.backupTimestamp
import com.safemode.safekeepingforxc2.data.local.ChecklistProgressDao
import com.safemode.safekeepingforxc2.data.local.ChecklistProgressEntity
import com.safemode.safekeepingforxc2.data.local.CounterDao
import com.safemode.safekeepingforxc2.data.local.CounterEntity
import com.safemode.safekeepingforxc2.data.local.FavoriteDao
import com.safemode.safekeepingforxc2.data.local.FavoriteEntity
import kotlinx.coroutines.CancellationException

/** Writes and restores everything the player has done, and clears it. */
class BackupRepository(
    /** Runs a block as one database transaction. A function, so tests need no real database. */
    private val inTransaction: suspend (block: suspend () -> Unit) -> Unit,
    private val checklistDao: ChecklistProgressDao,
    private val counterDao: CounterDao,
    private val favoriteDao: FavoriteDao,
    private val settingsRepository: SettingsRepository,
    private val appVersion: String,
    private val appVersionCode: Int
) {
    /** Clears ticks, counts, favorites and what is ticked on the Shopping List. Settings stay. */
    suspend fun clearAllProgress() {
        inTransaction {
            checklistDao.clearAll()
            counterDao.clearAll()
            favoriteDao.clearAll()
        }
        settingsRepository.clearGotItems()
    }

    suspend fun exportJson(): String {
        val settings = settingsRepository.snapshot()
        return BackupCodec.encode(
            BackupFile(
                appVersion = appVersion,
                appVersionCode = appVersionCode,
                createdAt = backupTimestamp(),
                settings = BackupSettings(
                    theme = settings.theme,
                    showHelp = settings.showHelp,
                    showMap = settings.showMap,
                    expansionPass = settings.expansionPass,
                    newGamePlus = settings.newGamePlus,
                    switch2 = settings.switch2,
                    storyReached = settings.storyReached,
                    playChapter = settings.playChapter,
                    homeOrder = settings.homeOrder,
                    homeHidden = settings.homeHidden,
                    checklistSorts = settings.checklistSorts,
                    hideFound = settings.hideFound,
                    closedSections = settings.closedSections,
                    mapHidden = settings.mapHidden,
                    plannerBlades = settings.plannerBlades,
                    plannerFullyGrown = settings.plannerFullyGrown,
                    pullGroup = settings.pullGroup,
                    pullNewGamePlus = settings.pullNewGamePlus,
                    gotItems = settings.gotItems
                ),
                checklists = checklistDao.snapshot().map {
                    BackupChecklistEntry(it.categoryId, it.itemId, it.isChecked, it.updatedAt)
                },
                counters = counterDao.snapshot().map {
                    BackupCounter(it.categoryId, it.itemId, it.count, it.updatedAt)
                },
                favorites = favoriteDao.snapshot().map {
                    BackupFavorite(it.categoryId, it.itemId, it.createdAt)
                }
            )
        )
    }

    /**
     * Replaces all progress with the backup's. The database part is one transaction, so a failure
     * leaves the current progress as it was.
     */
    suspend fun restoreJson(json: String): Result<BackupCounts> {
        val backup = BackupCodec.decode(json).getOrElse { return Result.failure(it) }

        val checklists = backup.checklists
            .filter { it.categoryId.isNotBlank() && it.itemId.isNotBlank() }
            .map { ChecklistProgressEntity(it.categoryId, it.itemId, it.isChecked, it.updatedAt) }
        val counters = backup.counters
            .filter { it.categoryId.isNotBlank() && it.itemId.isNotBlank() && it.count > 0 }
            .map { CounterEntity(it.categoryId, it.itemId, it.count, it.updatedAt) }
        val favorites = backup.favorites
            .filter { it.categoryId.isNotBlank() && it.itemId.isNotBlank() }
            .distinctBy { it.categoryId to it.itemId }
            .map { FavoriteEntity(it.categoryId, it.itemId, it.createdAt) }

        try {
            inTransaction {
                checklistDao.clearAll()
                counterDao.clearAll()
                favoriteDao.clearAll()
                checklistDao.upsertAll(checklists)
                counterDao.upsertAll(counters)
                favoriteDao.upsertAll(favorites)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return Result.failure(error)
        }

        val settingsRestored = try {
            val stored = backup.settings
            if (stored == null) {
                settingsRepository.clearGotItems()
            } else {
                settingsRepository.restore(
                    SettingsRepository.Snapshot(
                        theme = stored.theme,
                        showHelp = stored.showHelp,
                        showMap = stored.showMap,
                        expansionPass = stored.expansionPass,
                        newGamePlus = stored.newGamePlus,
                        switch2 = stored.switch2,
                        storyReached = stored.storyReached,
                        playChapter = stored.playChapter,
                        homeOrder = stored.homeOrder,
                        homeHidden = stored.homeHidden,
                        checklistSorts = stored.checklistSorts,
                        hideFound = stored.hideFound,
                        closedSections = stored.closedSections,
                        mapHidden = stored.mapHidden,
                        plannerBlades = stored.plannerBlades,
                        plannerFullyGrown = stored.plannerFullyGrown,
                        pullGroup = stored.pullGroup,
                        pullNewGamePlus = stored.pullNewGamePlus,
                        gotItems = stored.gotItems
                    )
                )
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }

        return Result.success(
            BackupCounts(
                checkedItems = checklists.count { it.isChecked },
                counters = counters.size,
                favorites = favorites.size,
                settingsRestored = settingsRestored
            )
        )
    }
}
