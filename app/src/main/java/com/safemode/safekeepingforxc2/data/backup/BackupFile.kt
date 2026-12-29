package com.safemode.safekeepingforxc2.data.backup

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val BACKUP_FORMAT = "safekeeping-for-xc2-backup"
const val BACKUP_VERSION = 1
const val BACKUP_MIME = "application/json"

/** For whoever opens the file in a text editor and wonders what it is. */
const val BACKUP_ABOUT = "A full Safekeeping for XC2 backup: every list, chart, favorite and setting. " +
    "Restore it from Settings, under Your data."

/** Everything the player has done, as one JSON file. Fields are only ever added, with defaults. */
@JsonClass(generateAdapter = true)
data class BackupFile(
    val format: String = BACKUP_FORMAT,
    val about: String? = BACKUP_ABOUT,
    val version: Int = BACKUP_VERSION,
    val appVersion: String? = null,
    val appVersionCode: Int? = null,
    val createdAt: String? = null,
    val settings: BackupSettings? = null,
    val checklists: List<BackupChecklistEntry> = emptyList(),
    val counters: List<BackupCounter> = emptyList(),
    val favorites: List<BackupFavorite> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupSettings(
    val theme: String? = null,
    val showHelp: Boolean? = null,
    val showMap: Boolean? = null,
    val expansionPass: Boolean? = null,
    val newGamePlus: Boolean? = null,
    val switch2: Boolean? = null,
    val storyReached: Int? = null,
    val playChapter: Int? = null,
    val homeOrder: List<String>? = null,
    val homeHidden: List<String>? = null,
    val checklistSorts: Map<String, String> = emptyMap(),
    val hideFound: Map<String, Boolean> = emptyMap(),
    val closedSections: Map<String, List<String>> = emptyMap(),
    val mapHidden: Map<String, List<String>> = emptyMap(),
    val plannerBlades: List<String>? = null,
    val plannerFullyGrown: Boolean? = null,
    val pullGroup: Int? = null,
    val pullNewGamePlus: Boolean? = null,
    val gotItems: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupChecklistEntry(
    val categoryId: String,
    val itemId: String,
    val isChecked: Boolean,
    val updatedAt: Long = 0
)

@JsonClass(generateAdapter = true)
data class BackupCounter(
    val categoryId: String,
    val itemId: String,
    val count: Int,
    val updatedAt: Long = 0
)

@JsonClass(generateAdapter = true)
data class BackupFavorite(val categoryId: String, val itemId: String, val createdAt: Long = 0)

/** What a restore brought back, for the confirmation. */
data class BackupCounts(
    val checkedItems: Int,
    val counters: Int,
    val favorites: Int,
    /** False when the progress came back but the settings couldn't be saved. */
    val settingsRestored: Boolean = true
) {
    val isEmpty: Boolean get() = checkedItems == 0 && counters == 0 && favorites == 0
}

object BackupCodec {
    private val moshi = Moshi.Builder().build()
    private val adapter = moshi.adapter(BackupFile::class.java).indent("  ")
    private val headerAdapter = moshi.adapter(BackupHeader::class.java)

    fun encode(backup: BackupFile): String = adapter.toJson(backup)

    /** Reads a backup, or fails with a message written for the player. */
    fun decode(text: String): Result<BackupFile> {
        val header = runCatching { headerAdapter.fromJson(text.trim()) }.getOrNull()
        if (header?.format != BACKUP_FORMAT) {
            return failure("That file isn't a Safekeeping for XC2 backup.")
        }
        // Checked before the body is read: a newer version may not parse here at all.
        if ((header.version ?: 0) > BACKUP_VERSION) {
            return failure("That backup was made by a newer version of the app and can't be read.")
        }
        val backup = runCatching { adapter.fromJson(text.trim()) }.getOrNull()
            ?: return failure("That backup is damaged and can't be read.")
        return Result.success(backup)
    }

    private fun failure(message: String): Result<BackupFile> = Result.failure(IllegalArgumentException(message))
}

@JsonClass(generateAdapter = true)
internal data class BackupHeader(val format: String? = null, val version: Int? = null)

fun backupFileName(now: Date = Date()): String =
    "safekeeping-for-xc2-backup-${SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(now)}.json"

fun backupTimestamp(now: Date = Date()): String =
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(now)
