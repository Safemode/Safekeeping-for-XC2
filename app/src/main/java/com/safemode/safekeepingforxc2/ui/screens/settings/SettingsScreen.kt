package com.safemode.safekeepingforxc2.ui.screens.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.BuildConfig
import com.safemode.safekeepingforxc2.R
import com.safemode.safekeepingforxc2.data.backup.BACKUP_MIME
import com.safemode.safekeepingforxc2.data.backup.BackupCounts
import com.safemode.safekeepingforxc2.data.backup.backupFileName
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.reference.ThemePreference
import com.safemode.safekeepingforxc2.ui.feedback.FeedbackDialog
import com.safemode.safekeepingforxc2.ui.feedback.GITHUB_REPO_URL
import com.safemode.safekeepingforxc2.ui.util.openLink


@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val expansionPass by viewModel.expansionPass.collectAsStateWithLifecycle()
    val newGamePlus by viewModel.newGamePlus.collectAsStateWithLifecycle()
    val switch2 by viewModel.switch2.collectAsStateWithLifecycle()
    val storyReached by viewModel.storyReached.collectAsStateWithLifecycle()
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val resetConfirmed by viewModel.resetConfirmed.collectAsStateWithLifecycle()
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    val showHelp by viewModel.showHelp.collectAsStateWithLifecycle()
    val showMap by viewModel.showMap.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val backupResult by viewModel.backupResult.collectAsStateWithLifecycle()

    /**
     * The file the player picked to restore from, held while they confirm the overwrite. Saveable so
     * rotating the phone doesn't quietly close the confirmation and drop the pick.
     */
    var pendingRestore by rememberSaveable { mutableStateOf<Uri?>(null) }

    // The system file picker owns where the file goes and what it's called, so the app needs no
    // storage permission and the backup lands somewhere the player can actually find it - their
    // own Downloads folder, Drive, wherever they choose.
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME)
    ) { uri ->
        if (uri != null) viewModel.backUp(contentSink(context.contentResolver, uri))
    }
    // Picking comes first and the overwrite warning comes after, so the warning can name the file
    // that is about to replace everything - and backing out of the picker costs nothing.
    //
    // Deliberately not filtered by type: providers label even a .json file inconsistently - some
    // report octet-stream, some nothing at all. A filter that hides the player's own backup is worse
    // than one that shows too much. The file's contents are validated on read.
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        pendingRestore = uri
    }

    // A save is confirmed with a toast and acknowledged straight away. Restores and failures land in
    // a dialog below instead and stay until dismissed: one replaced everything the player had, and
    // the other needs to be read, not glanced at.
    LaunchedEffect(backupResult) {
        if (backupResult is BackupEvent.Saved) {
            Toast.makeText(context, "Backup saved", Toast.LENGTH_SHORT).show()
            viewModel.acknowledgeBackupResult()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // Grouped by what each setting is about. The content switches come first: they decide what
        // every list shows and counts, where the rest only change how the app looks or behaves.
        SettingsSectionHeader("Game content")
        SwitchRow(
            label = "Expansion Pass",
            description = "Quests, Blades, Challenge Battles and salvage points added by the " +
                "Expansion Pass, and everything under Torna. When off they are hidden and left out " +
                "of every count.",
            checked = expansionPass,
            onCheckedChange = viewModel::setExpansionPass
        )
        SwitchRow(
            label = "New Game Plus",
            description = "Blades, heart-to-hearts and Driver skills that need New Game Plus. When " +
                "off they are hidden and left out of every count.",
            checked = newGamePlus,
            onCheckedChange = viewModel::setNewGamePlus
        )
        SwitchRow(
            label = "Switch 2 Edition",
            description = "MOMO and the quests added by the Nintendo Switch 2 Edition. When off they " +
                "are hidden and left out of every count, and the Field Skill Planner goes by equipped Blades.",
            checked = switch2,
            onCheckedChange = viewModel::setSwitch2
        )
        DropdownRow(
            title = "Hide story spoilers",
            description = "Pick the chapter you are in. Names, places and story steps that give away later " +
                "chapters are covered with a bar in every list and search, and maps of later places are left out. " +
                "The menu shows your chapter, to change it from any screen.",
            options = listOf(null) + StoryChapter.entries,
            selected = storyReached,
            label = { it?.label ?: "Off" },
            onSelect = viewModel::setStoryReached
        )
        HorizontalDivider()
        SettingsSectionHeader("Appearance")
        DropdownRow(
            title = "Theme",
            description = theme.description,
            options = ThemePreference.entries,
            selected = theme,
            label = { it.label },
            optionDescription = { it.description },
            onSelect = viewModel::setTheme
        )
        SwitchRow(
            label = "Show help button",
            description = "A help button at the top right of screens that have tips, such as how to " +
                "read a list.",
            checked = showHelp,
            onCheckedChange = viewModel::setShowHelp
        )
        SwitchRow(
            label = "Show map button",
            description = "A map button at the top right of every screen. It opens the map you last looked at, and " +
                "back returns to where you were.",
            checked = showMap,
            onCheckedChange = viewModel::setShowMap
        )

        HorizontalDivider()
        SettingsSectionHeader("Your data")
        BackupSection(
            busy = busy,
            onBackUp = {
                // The picker opens with the name pre-filled; the player can rename it, and the
                // date is already in the suggestion so most won't need to.
                backupLauncher.launch(backupFileName())
            },
            // "*/*" for the reason given where the launcher is declared.
            onRestore = { restoreLauncher.launch(arrayOf("*/*")) }
        )
        Text(
            text = "Reset progress",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
        )
        Text(
            text = "Unchecks every item in every list - useful when starting a new playthrough. " +
                "Your settings are kept.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Button(
            onClick = { showResetDialog = true },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            ),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
        ) {
            Text("Reset all progress")
        }

        HorizontalDivider()
        SettingsSectionHeader("About")
        AboutSection()
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset all progress?") },
            text = {
                Text(
                    "Every checklist, affinity chart, Driver skill, favorite and Shopping List tick will be cleared. " +
                        "Settings are kept. This can't be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetProgress()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (resetConfirmed) {
        AlertDialog(
            onDismissRequest = { viewModel.acknowledgeReset() },
            title = { Text("Progress reset") },
            text = { Text("Every list is back to zero.") },
            confirmButton = {
                TextButton(onClick = { viewModel.acknowledgeReset() }) { Text("OK") }
            }
        )
    }

    pendingRestore?.let { uri ->
        // Looked up once per picked file rather than on every recomposition, and only for the
        // name - nothing is read from the file itself until the player confirms.
        val fileName = remember(uri) { displayName(context.contentResolver, uri) }
        RestoreConfirmDialog(
            fileName = fileName,
            onRestore = {
                pendingRestore = null
                viewModel.restore(contentSource(context.contentResolver, uri))
            },
            onDismiss = { pendingRestore = null }
        )
    }

    when (val result = backupResult) {
        is BackupEvent.Restored -> AlertDialog(
            onDismissRequest = { viewModel.acknowledgeBackupResult() },
            title = { Text("Backup restored") },
            text = { Text(result.counts.summary()) },
            confirmButton = {
                TextButton(onClick = { viewModel.acknowledgeBackupResult() }) { Text("OK") }
            }
        )
        is BackupEvent.Failed -> AlertDialog(
            onDismissRequest = { viewModel.acknowledgeBackupResult() },
            title = { Text("That didn't work") },
            text = { Text(result.reason) },
            confirmButton = {
                TextButton(onClick = { viewModel.acknowledgeBackupResult() }) { Text("OK") }
            }
        )
        else -> Unit
    }
}

/** Asks before a restore replaces everything, naming the file when its name is known. */
@Composable
private fun RestoreConfirmDialog(fileName: String?, onRestore: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore from this backup?") },
        text = {
            Text(
                buildString {
                    if (fileName != null) append("$fileName\n\n")
                    append(
                        "Everything you have now - checklists, charts, favorites and these " +
                            "settings - is replaced by what's in this file. This can't be undone, so back " +
                            "up first if you might want your current progress."
                    )
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onRestore) {
                Text("Restore", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * What a restore brought in, one line per section that had anything. An empty backup is called out
 * rather than reported as five zeroes - it's the one result the player is likely to have not meant.
 */
private fun BackupCounts.summary(): String {
    val progress = progressSummary()
    if (settingsRestored) return progress
    return "$progress\n\nThe backup's settings couldn't be saved, so your current settings were kept."
}

private fun BackupCounts.progressSummary(): String {
    if (isEmpty) return "That backup was empty, so everything is now cleared."
    return buildList {
        if (checkedItems > 0) add("$checkedItems checked ${"item".plural(checkedItems)}")
        if (favorites > 0) add("$favorites ${"favorite".plural(favorites)}")
        if (counters > 0) add("$counters ${"counter".plural(counters)}")
    }.joinToString(separator = "\n", prefix = "Restored:\n") { "- $it" }
}

private fun String.plural(count: Int): String = if (count == 1) this else "${this}s"

/**
 * Backup and restore. Both directions go through the system file picker, so the player chooses the
 * location and no storage permission is needed.
 *
 * Deliberately just the two buttons: what a backup holds is obvious from the label, and the one
 * thing that genuinely needs saying - that restoring replaces rather than merges - is said in the
 * confirmation dialog, where it can name the file and where the player is actually about to act
 * on it.
 */
@Composable
private fun BackupSection(
    busy: Boolean,
    onBackUp: () -> Unit,
    onRestore: () -> Unit
) {
    Text(
        text = "Backup and restore",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
    )

    Row(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(onClick = onBackUp, enabled = !busy) { Text("Back up now") }
        OutlinedButton(onClick = onRestore, enabled = !busy) { Text("Restore") }
        if (busy) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Everything here is read from BuildConfig rather than typed in, so changing appVersion in
 * app/build.gradle.kts is the only edit needed to change what the app reports.
 */
@Composable
private fun AboutSection() {
    val context = LocalContext.current
    val version = buildString {
        append(BuildConfig.VERSION_NAME)
        append(" (build ")
        append(BuildConfig.VERSION_CODE)
        append(")")
        if (BuildConfig.DEBUG) append(" debug")
    }

    InfoRow(label = "App", value = stringResource(R.string.app_name))
    InfoRow(label = "Version", value = version)
    InfoRow(label = "Developer", value = "Safemode")

    LinkRow(
        label = "Source code",
        value = GITHUB_REPO_URL.removePrefix("https://"),
        onClick = { openLink(context, GITHUB_REPO_URL) }
    )
    var feedbackOpen by rememberSaveable { mutableStateOf(false) }
    LinkRow(
        label = "Send feedback",
        value = "Report a mistake or suggest an idea",
        external = false,
        onClick = { feedbackOpen = true }
    )
    if (feedbackOpen) FeedbackDialog(onDismiss = { feedbackOpen = false })
    LinkRow(
        label = "Game data",
        value = "xenobladedata.github.io",
        onClick = { openLink(context, "https://xenobladedata.github.io/") }
    )
    LinkRow(
        label = "Completion Checklist sheet",
        value = "Community spreadsheet",
        onClick = {
            openLink(
                context,
                "https://docs.google.com/spreadsheets/d/1_xhs1GqFVFXvw6nMIeCUPspbmXMJX3b_HPBUcYREQfs"
            )
        }
    )
    LinkRow(
        label = "Xenoblade Chronicles 2 info sheet",
        value = "Community spreadsheet",
        onClick = {
            openLink(
                context,
                "https://docs.google.com/spreadsheets/d/1ONR0D5pas___Zuirz9MlATBstNc1tbkT1_f3kwEtOxc"
            )
        }
    )
    LinkRow(
        label = "Maps",
        value = "FrontierNav (frontiernav.net)",
        onClick = { openLink(context, "https://frontiernav.net/wiki/xenoblade-chronicles-2") }
    )
    Text(
        text = "Lists and numbers come from the game's own data tables, as published by " +
            "xenobladedata.github.io, and were checked against the two community spreadsheets above. " +
            "The map pictures and where things are on them come from the FrontierNav community, " +
            "shared under CC BY-SA 4.0. The pictures were trimmed and resized for the app. " +
            "The descriptions and tips are this app's own. Corrections are welcome through Send " +
            "feedback.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
    )
    Text(
        text = "Xenoblade Chronicles is a trademark of Nintendo. This is an unofficial fan-made " +
            "guide and is not affiliated with or endorsed by Nintendo or Monolith Soft. The map " +
            "artwork is theirs.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    )
}

/**
 * Names a group of settings. Smaller than a row's own label and in the accent colour, so it reads as
 * a heading over the rows below rather than as one more setting, and marked as a heading so a screen
 * reader can jump between the groups.
 */
@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
            .semantics { heading() }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LinkRow(
    label: String,
    value: String,
    /** Whether the row leaves the app, which the trailing icon says. Off for one that opens a dialog. */
    external: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (external) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * One row for a choice of several, with a menu behind it. [description] stays visible underneath, so
 * what the choice does isn't hidden behind the menu.
 */
@Composable
private fun <T> DropdownRow(
    title: String,
    description: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    optionDescription: (T) -> String? = { null }
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = label(selected),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(label(option), style = MaterialTheme.typography.bodyLarge)
                            optionDescription(option)?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    trailingIcon = {
                        if (option == selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** The whole row toggles, not just the switch - the same tap-target rule the lists follow. */
@Composable
private fun SwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}
