package com.safemode.safekeepingforxc2.ui.screens.charts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.ui.components.ChecklistProgressHeader
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforxc2.ui.components.SectionHeader
import java.util.Locale

private val TIPS = listOf(
    HelpTip(
        Icons.Outlined.Info,
        "Tick a skill once it is learned. SP comes from battles, quests and discoveries, and every " +
            "Driver has their own. Page 2 opens in New Game Plus."
    )
)

internal fun formatSp(sp: Int): String = "%,d SP".format(Locale.US, sp)

@Composable
fun DriverChartsScreen(
    modifier: Modifier = Modifier,
    campaign: Campaign = Campaign.MAIN,
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: DriverChartsViewModel = viewModel(factory = DriverChartsViewModel.factory(campaign))
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showReset by rememberSaveable { mutableStateOf(false) }
    val driver = state.drivers.firstOrNull { it.id == selectedId } ?: state.drivers.firstOrNull()
    ScreenHelpEffect(tips = TIPS, onHelpChange = onHelpChange)

    if (driver == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (state.isLoading) {
                CircularProgressIndicator()
            } else {
                Text(
                    text = Campaign.SWITCHED_OFF,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        return
    }
    val sections = remember(driver) {
        driver.skills.groupBy { "Page ${it.skill.round}, column ${it.skill.col}" }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.drivers.forEach { option ->
                FilterChip(
                    selected = option.id == driver.id,
                    onClick = { selectedId = option.id },
                    label = { Text(option.name) }
                )
            }
        }
        ChecklistProgressHeader(
            foundCount = driver.learnedCount,
            totalCount = driver.skills.size,
            noun = "learned",
            onReset = { showReset = true }
        )
        Text(
            text = "${formatSp(driver.remainingSp)} to go of ${formatSp(driver.totalSp)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
        )
        HorizontalDivider()
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            sections.forEach { (title, skills) ->
                item(key = "section_$title") {
                    SectionHeader(title, trailing = formatSp(skills.sumOf { it.skill.sp }))
                }
                items(skills, key = { it.id }) { skill ->
                    SkillRow(skill, onLearnedChange = { viewModel.setLearned(skill.id, it) })
                    HorizontalDivider()
                }
            }
        }
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("Reset ${driver.name}'s skills?") },
            text = { Text("All of ${driver.name}'s skills will be unticked. This can't be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.reset(driver)
                        showReset = false
                    }
                ) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SkillRow(state: SkillState, onLearnedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = state.isLearned, role = Role.Checkbox, onValueChange = onLearnedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = state.isLearned, onCheckedChange = null)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, end = 12.dp)
        ) {
            Text(
                text = state.skill.name,
                style = MaterialTheme.typography.titleSmall,
                textDecoration = if (state.isLearned) TextDecoration.LineThrough else null
            )
            Text(text = state.skill.effect, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            text = formatSp(state.skill.sp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
