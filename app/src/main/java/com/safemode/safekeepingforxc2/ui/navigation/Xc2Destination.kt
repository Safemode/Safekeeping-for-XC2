package com.safemode.safekeepingforxc2.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.Toys
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import com.safemode.safekeepingforxc2.data.reference.AFFINITY_CHARTS_ID
import com.safemode.safekeepingforxc2.data.reference.AFFINITY_CHARTS_LABEL
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ChecklistCategory
import com.safemode.safekeepingforxc2.data.reference.DRIVER_CHARTS_ID
import com.safemode.safekeepingforxc2.data.reference.DRIVER_CHARTS_LABEL
import com.safemode.safekeepingforxc2.data.reference.MAPS_ID
import com.safemode.safekeepingforxc2.data.reference.MAPS_LABEL
import com.safemode.safekeepingforxc2.ui.theme.GameIcon

/**
 * Everything the drawer needs to know about a screen.
 *
 * Adding a list is a data change: a JSON file, an entry in [Categories], and one [Checklist] in a
 * group of [drawerLayout]. The NavHost, Home, the counts and the search all read from there.
 */
sealed class Xc2Destination(val route: String, val label: String, val icon: ImageVector) {

    /** Whether the screen has something to tick, and so a card on Home and a share of its group's count. */
    open val trackProgress: Boolean get() = false

    data object Home : Xc2Destination("home", "Home", Icons.Filled.Home)

    /** Shows what has been starred in the other lists, so it owns no data of its own. */
    data object Favorites : Xc2Destination("favorites", "Favorites", Icons.Filled.Star)

    /**
     * What each chapter opens up, gathered from the lists whose entries name one. Like [Favorites]
     * it owns no data, and links back to each entry where it lives.
     */
    data object ChapterTimeline : Xc2Destination("chapter_timeline", "Chapter Timeline", Icons.Filled.Timeline)

    /** What is open and unfinished at the player's chapter, gathered from the lists that follow the story. */
    data object WhatsNext : Xc2Destination("whats_next", "What's Next", Icons.Filled.Flag)

    data object AffinityCharts :
        Xc2Destination(AFFINITY_CHARTS_ID, AFFINITY_CHARTS_LABEL, Icons.Filled.Hub) {
        override val trackProgress get() = true
    }

    data object DriverCharts :
        Xc2Destination(DRIVER_CHARTS_ID, DRIVER_CHARTS_LABEL, Icons.Filled.AccountTree) {
        override val trackProgress get() = true
    }

    data object Salvage :
        Xc2Destination(Categories.salvagePoints.id, Categories.salvagePoints.label, Icons.Filled.Anchor) {
        override val trackProgress get() = true
    }

    /** Where things are. What they are stays with the lists, which it links to and from. */
    data object Maps : Xc2Destination(MAPS_ID, MAPS_LABEL, Icons.Filled.Map)

    data object TornaAffinityCharts :
        Xc2Destination(Campaign.TORNA.affinityChartsId, "Torna $AFFINITY_CHARTS_LABEL", Icons.Filled.Hub) {
        override val trackProgress get() = true
    }

    data object TornaDriverCharts :
        Xc2Destination(Campaign.TORNA.driverChartsId, "Torna $DRIVER_CHARTS_LABEL", Icons.Filled.AccountTree) {
        override val trackProgress get() = true
    }

    data object TornaMaps : Xc2Destination(Campaign.TORNA.mapsId, "Torna $MAPS_LABEL", Icons.Filled.Map)

    /** What the field skills of a player's Blades open. */
    data object SkillPlanner : Xc2Destination("skill_planner", "Field Skill Planner", Icons.Filled.Handshake)

    /** Which random rare Blades are likely to come next, and the hidden save group that decides it. */
    data object PullOdds : Xc2Destination("pull_odds", "Rare Blade Odds", Icons.Filled.Casino)

    /** The items that quests, recipes and charts ask for, added up. */
    data object ShoppingList : Xc2Destination("shopping_list", "Shopping List", Icons.Filled.ShoppingCart)

    data object BladeCombos : Xc2Destination("blade_combos", "Blade Combo Finder", Icons.Filled.FlashOn)

    data object Settings : Xc2Destination("settings", "Settings", Icons.Filled.Settings)

    /** [art] is the game's own icon for what is in the list, used in place of [icon] where there is one. */
    class Checklist(val category: ChecklistCategory, icon: ImageVector, val art: GameIcon? = null) :
        Xc2Destination(category.id, category.label, icon) {
        override val trackProgress get() = category.trackProgress
    }
}

/** One line of the drawer: a screen on its own, or a collapsible group of related screens. */
sealed interface DrawerEntry {

    data class Single(val destination: Xc2Destination) : DrawerEntry

    data class Group(
        /** Stable key for remembering which groups are open and for looking up their count. */
        val id: String,
        val label: String,
        val icon: ImageVector,
        val destinations: List<Xc2Destination>
    ) : DrawerEntry
}

/**
 * The main body of the drawer. The views that cut across every list stay ungrouped at the top;
 * everything else sits in a group that starts collapsed.
 */
val drawerLayout: List<DrawerEntry> = listOf(
    DrawerEntry.Single(Xc2Destination.Home),
    DrawerEntry.Single(Xc2Destination.Favorites),
    DrawerEntry.Single(Xc2Destination.Checklist(Categories.story, Icons.AutoMirrored.Filled.MenuBook)),
    DrawerEntry.Single(Xc2Destination.WhatsNext),
    DrawerEntry.Single(Xc2Destination.ChapterTimeline),
    DrawerEntry.Group(
        id = "quests",
        label = "Quests",
        icon = Icons.AutoMirrored.Filled.Assignment,
        destinations = listOf(
            Xc2Destination.Checklist(Categories.sideQuests, Icons.AutoMirrored.Filled.Assignment),
            Xc2Destination.Checklist(Categories.bladeQuests, Icons.Filled.AutoAwesome),
            Xc2Destination.Checklist(Categories.expansionQuests, Icons.Filled.NewReleases),
            Xc2Destination.Checklist(Categories.heartToHearts, Icons.Filled.Forum),
            Xc2Destination.Checklist(Categories.mercMissions, Icons.Filled.Groups),
            Xc2Destination.Checklist(Categories.challengeBattles, Icons.Filled.MilitaryTech)
        )
    ),
    DrawerEntry.Group(
        id = "blades_drivers",
        label = "Blades & Drivers",
        icon = Icons.Filled.Diversity3,
        destinations = listOf(
            Xc2Destination.Checklist(Categories.rareBlades, Icons.Filled.Shield),
            Xc2Destination.PullOdds,
            Xc2Destination.AffinityCharts,
            Xc2Destination.DriverCharts,
            Xc2Destination.Checklist(Categories.driverArts, Icons.Filled.SportsMartialArts),
            Xc2Destination.Checklist(Categories.favoriteItems, Icons.Filled.Favorite),
            Xc2Destination.Checklist(Categories.outfits, Icons.Filled.Style)
        )
    ),
    DrawerEntry.Group(
        id = "exploration",
        label = "Exploration",
        icon = Icons.Filled.Explore,
        destinations = listOf(
            Xc2Destination.Maps,
            Xc2Destination.Salvage,
            Xc2Destination.Checklist(Categories.collectionPoints, Icons.Filled.Grass),
            Xc2Destination.Checklist(Categories.uniqueMonsters, Icons.Filled.Terrain),
            Xc2Destination.Checklist(Categories.locations, Icons.Filled.Place),
            Xc2Destination.Checklist(Categories.secretAreas, Icons.Filled.VisibilityOff),
            Xc2Destination.Checklist(Categories.chests, Icons.Filled.Inventory2),
            Xc2Destination.Checklist(Categories.hiddenCollectibles, Icons.Filled.Search),
            Xc2Destination.Checklist(Categories.shopDeeds, Icons.Filled.Receipt)
        )
    ),
    DrawerEntry.Group(
        id = "items_shops",
        label = "Items & Shops",
        icon = Icons.Filled.Inventory2,
        destinations = listOf(
            Xc2Destination.Checklist(Categories.shops, Icons.Filled.Storefront),
            Xc2Destination.Checklist(Categories.treasures, Icons.Filled.Paid, GameIcon.ITEM_TREASURE),
            Xc2Destination.Checklist(Categories.accessories, Icons.Filled.Checkroom, GameIcon.ACC_JEWELRY),
            Xc2Destination.Checklist(Categories.auxCores, Icons.Filled.Memory, GameIcon.ITEM_AUX_CORE),
            Xc2Destination.Checklist(Categories.coreChips, Icons.Filled.Hexagon, GameIcon.ITEM_CORE_CHIP),
            Xc2Destination.Checklist(Categories.pouchItems, Icons.Filled.LocalCafe, GameIcon.POUCH_DRINKS),
            Xc2Destination.Checklist(Categories.collectibles, Icons.Filled.LocalFlorist, GameIcon.COL_FLOWER),
            Xc2Destination.Checklist(Categories.miscItems, Icons.Filled.Diamond, GameIcon.ITEM_CORE_CRYSTAL),
            Xc2Destination.Checklist(Categories.expansionGifts, Icons.Filled.CardGiftcard)
        )
    ),
    DrawerEntry.Group(
        id = "tools_reference",
        label = "Tools & Reference",
        icon = Icons.Filled.Handyman,
        destinations = listOf(
            Xc2Destination.ShoppingList,
            Xc2Destination.SkillPlanner,
            Xc2Destination.BladeCombos,
            Xc2Destination.Checklist(Categories.combatGuide, Icons.Filled.TipsAndUpdates),
            Xc2Destination.Checklist(Categories.fieldSkills, Icons.Filled.Extension),
            Xc2Destination.Checklist(Categories.bestiary, Icons.Filled.Pets, GameIcon.ENEMY),
            Xc2Destination.Checklist(Categories.poppiParts, Icons.Filled.PrecisionManufacturing),
            Xc2Destination.Checklist(Categories.eventTheater, Icons.Filled.Theaters)
        )
    ),
    // The Expansion Pass's separate story. Nothing in it carries over, so it keeps to its own group.
    DrawerEntry.Group(
        id = "torna",
        label = "Torna",
        icon = Icons.Filled.Castle,
        destinations = listOf(
            Xc2Destination.Checklist(Categories.tornaStory, Icons.AutoMirrored.Filled.MenuBook),
            Xc2Destination.Checklist(Categories.tornaQuests, Icons.AutoMirrored.Filled.Assignment),
            Xc2Destination.Checklist(Categories.tornaCommunity, Icons.Filled.Groups),
            Xc2Destination.Checklist(Categories.tornaCharacters, Icons.Filled.Shield),
            Xc2Destination.TornaAffinityCharts,
            Xc2Destination.TornaDriverCharts,
            Xc2Destination.Checklist(Categories.tornaArts, Icons.Filled.SportsMartialArts),
            Xc2Destination.Checklist(Categories.tornaCrafting, Icons.Filled.Handyman),
            Xc2Destination.TornaMaps,
            Xc2Destination.Checklist(Categories.tornaCollectionPoints, Icons.Filled.Grass),
            Xc2Destination.Checklist(Categories.tornaUniques, Icons.Filled.Terrain),
            Xc2Destination.Checklist(Categories.tornaLocations, Icons.Filled.Place),
            Xc2Destination.Checklist(Categories.tornaChests, Icons.Filled.Inventory2),
            Xc2Destination.Checklist(Categories.tornaSecrets, Icons.Filled.Search),
            Xc2Destination.Checklist(Categories.tornaShops, Icons.Filled.Storefront),
            Xc2Destination.Checklist(Categories.tornaAccessories, Icons.Filled.Checkroom, GameIcon.ACC_JEWELRY),
            Xc2Destination.Checklist(Categories.tornaAuxCores, Icons.Filled.Memory, GameIcon.ITEM_AUX_CORE),
            Xc2Destination.Checklist(Categories.tornaCoreChips, Icons.Filled.Hexagon, GameIcon.ITEM_CORE_CHIP),
            Xc2Destination.Checklist(Categories.tornaPouchItems, Icons.Filled.LocalCafe, GameIcon.POUCH_DRINKS),
            Xc2Destination.Checklist(Categories.tornaCollectibles, Icons.Filled.LocalFlorist, GameIcon.COL_FLOWER),
            Xc2Destination.Checklist(Categories.tornaBestiary, Icons.Filled.Pets, GameIcon.ENEMY),
            Xc2Destination.Checklist(Categories.tornaEventTheater, Icons.Filled.Theaters),
            Xc2Destination.Checklist(Categories.tornaGuide, Icons.Filled.TipsAndUpdates)
        )
    )
)

/** Every drawer screen in the order the drawer reads, groups flattened. */
val drawerDestinations: List<Xc2Destination> = drawerLayout.flatMap { entry ->
    when (entry) {
        is DrawerEntry.Single -> listOf(entry.destination)
        is DrawerEntry.Group -> entry.destinations
    }
}

/** Pinned to the bottom of the drawer, below a divider. */
val settingsDestination = Xc2Destination.Settings

val allDestinations: List<Xc2Destination> = drawerDestinations + settingsDestination

/** The screens Home has a card for, in drawer order. */
val trackedDestinations: List<Xc2Destination> = drawerDestinations.filter { it.trackProgress }

/**
 * The lists whose entries can be starred and searched, in drawer order, with the label each is
 * shown under. Salvage points have a screen of their own but are entries like any other.
 */
val listCategories: List<ChecklistCategory> = drawerDestinations.mapNotNull {
    when (it) {
        is Xc2Destination.Checklist -> it.category
        Xc2Destination.Salvage -> Categories.salvagePoints
        else -> null
    }
}

/**
 * Routes carry an optional `?focusId=` argument, so the pattern NavHost reports back is not the
 * bare id. Everything before the `?` is the destination.
 */
fun destinationForRoute(route: String?): Xc2Destination {
    val base = route?.substringBefore('?')
    return allDestinations.firstOrNull { it.route == base } ?: Xc2Destination.Home
}
