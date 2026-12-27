package com.safemode.safekeepingforxc2.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Badge
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforxc2.domain.ChecklistItem
import com.safemode.safekeepingforxc2.ui.theme.GameIcon

/**
 * One entry of any list.
 *
 * What a tap on the row does depends on the screen. With [onCheckedChange] the whole row ticks,
 * since a wall of tiny tap targets is the main usability failure of lists this long. With [onClick]
 * it leads somewhere. With neither it opens the entry's own details, if it has any.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChecklistItemRow(
    item: ChecklistItem,
    modifier: Modifier = Modifier,
    /** Ticks the entry. Null for a lookup list, which leaves the checkbox off. */
    onCheckedChange: ((Boolean) -> Unit)? = null,
    /** Where a tap leads, for the screens that gather entries from other lists. */
    onClick: (() -> Unit)? = null,
    /** Spoken after the title when [onClick] is set, so the destination isn't a surprise. */
    onClickLabel: String? = null,
    /**
     * Ticks from a screen where a tap on the row opens the entry instead. Shows a checkbox with its
     * own touch target, so the two taps can't be confused.
     */
    onTickInPlace: ((Boolean) -> Unit)? = null,
    onFavoriteChange: ((Boolean) -> Unit)? = null,
    expanded: Boolean = false,
    /** Opens and closes [details]. Null leaves the row without a chevron. */
    onExpandedChange: ((Boolean) -> Unit)? = null,
    /** Which list the row came from, on the screens that mix several and have no header saying so. */
    sourceLabel: String? = null,
    /** False on a list where every entry needs the Expansion Pass. */
    showExpansionBadge: Boolean = true,
    /** False on a list where every entry has the same icon, which would say nothing. */
    showIcon: Boolean = true,
    /** Leaves room for an icon on an entry that has none, so its text lines up with the rest of its list. */
    keepIconSpace: Boolean = false,
    details: (@Composable () -> Unit)? = null
) {
    val expandable = onExpandedChange != null && details != null
    val interaction = when {
        onCheckedChange != null -> Modifier.toggleable(
            value = item.isChecked,
            role = Role.Checkbox,
            onValueChange = onCheckedChange
        )

        onClick != null -> Modifier.clickable(
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick
        )

        expandable -> Modifier.clickable(
            role = Role.Button,
            onClickLabel = if (expanded) "Hide details" else "Show details",
            onClick = { onExpandedChange(!expanded) }
        )

        else -> Modifier
    }
    // A checkbox that takes its own taps brings 48dp of touch target, so the row gives back its
    // start inset to keep the box and the title where a list row has them.
    val tickInPlace = onCheckedChange == null && onTickInPlace != null
    val textInset = when {
        onCheckedChange != null -> 16.dp
        tickInPlace -> 4.dp
        else -> 0.dp
    }
    val icon = if (showIcon) GameIcon.of(item.reference.icon) else null

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(interaction)
                // The buttons at the end bring their own padding, so the row gives back its inset.
                .padding(
                    start = if (tickInPlace) 4.dp else 16.dp,
                    end = if (onFavoriteChange != null || expandable) 4.dp else 16.dp,
                    top = 12.dp,
                    bottom = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onCheckedChange != null) {
                Checkbox(checked = item.isChecked, onCheckedChange = null)
            } else if (onTickInPlace != null) {
                Checkbox(
                    checked = item.isChecked,
                    onCheckedChange = onTickInPlace,
                    modifier = Modifier.semantics { contentDescription = "Done: ${item.title}" }
                )
            }
            if (icon != null) {
                GameIconImage(icon, Modifier.padding(start = textInset), size = ICON_SIZE)
            } else if (keepIconSpace) {
                Spacer(Modifier.padding(start = textInset).width(ICON_SIZE))
            }
            Column(modifier = Modifier.weight(1f).padding(start = if (icon != null || keepIconSpace) 12.dp else textInset)) {
                // Flows rather than a plain Row: a long title with two badges is wider than a phone.
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else null
                    )
                    sourceLabel?.let {
                        // Quieter than the entry's own tag: it says where the row is filed, not what it is.
                        TagBadge(
                            text = it,
                            container = MaterialTheme.colorScheme.surfaceVariant,
                            content = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item.tag?.let {
                        TagBadge(
                            text = it,
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            content = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    RequirementBadges(
                        dlc = item.reference.dlc && showExpansionBadge,
                        // Some entries already say so in their tag.
                        ng = item.reference.ng && item.tag != NEW_GAME_PLUS_BADGE,
                        sw2 = item.reference.sw2
                    )
                }
                if (item.reference.location.isNotBlank()) {
                    Text(
                        text = item.reference.location,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (item.reference.hiddenUntil != null) {
                    // Leads to the chapter setting, where a mistaken tap changes nothing yet.
                    Text(
                        text = item.reference.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Set your chapter",
                                onClick = LocalChapterPicker.current
                            )
                            .minimumInteractiveComponentSize()
                    )
                } else if (item.reference.detail.isNotBlank()) {
                    Text(
                        text = item.reference.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // The open details already show it.
                item.matchReason?.takeUnless { expanded }?.let { reason ->
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            if (expandable) {
                ExpandButton(
                    expanded = expanded,
                    onExpandedChange = onExpandedChange,
                    itemName = item.title
                )
            }
            // Outside the text column so it pins to the row's end and lines up all the way down.
            if (onFavoriteChange != null) {
                FavoriteStar(
                    isFavorite = item.isFavorite,
                    onFavoriteChange = onFavoriteChange,
                    itemName = item.title
                )
            }
        }
        if (details != null) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) { details() }
        }
    }
}

@Composable
fun ExpandButton(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    itemName: String,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "expandChevron")
    IconButton(
        onClick = { onExpandedChange(!expanded) },
        modifier = modifier
            .size(width = 40.dp, height = 48.dp)
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
    ) {
        Icon(
            imageVector = Icons.Filled.ExpandMore,
            contentDescription = if (expanded) "Hide details of $itemName" else "Show details of $itemName",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(rotation)
        )
    }
}

private val ICON_SIZE = 28.dp

const val NEW_GAME_PLUS_BADGE = "NG+"
const val EXPANSION_BADGE = "Expansion Pass"
const val SWITCH_2_BADGE = "Switch 2"

/** What an entry needs beyond the base game, in the color the app keeps for things to watch for. */
@Composable
fun RequirementBadges(dlc: Boolean, ng: Boolean, sw2: Boolean) {
    if (sw2) {
        TagBadge(
            text = SWITCH_2_BADGE,
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
    if (ng) {
        TagBadge(
            text = NEW_GAME_PLUS_BADGE,
            container = MaterialTheme.colorScheme.tertiary,
            content = MaterialTheme.colorScheme.onTertiary
        )
    }
    if (dlc) {
        TagBadge(
            text = EXPANSION_BADGE,
            container = MaterialTheme.colorScheme.tertiaryContainer,
            content = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}

@Composable
fun TagBadge(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Badge(
        containerColor = container,
        contentColor = content,
        modifier = modifier.padding(start = 8.dp)
    ) {
        Text(text)
    }
}
