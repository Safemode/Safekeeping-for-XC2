package com.safemode.safekeepingforxc2.data.reference

import com.safemode.safekeepingforxc2.data.reference.ListOrder.CHAPTER
import com.safemode.safekeepingforxc2.data.reference.ListOrder.LEVEL
import com.safemode.safekeepingforxc2.data.reference.ListOrder.NAME

/** Every list in the app. Adding one means a JSON file in `assets/data`, an entry here and a drawer row. */
object Categories {

    val story = ChecklistCategory(
        id = "story",
        label = "Story Walkthrough",
        stepsLabel = "What to do",
        stepsOrdered = true,
        note = "The main story in order. Open an entry for its steps. Boss level is the enemy's own level, so being a few levels " +
            "above it is comfortable. Contains spoilers for chapters you haven't reached."
    )

    val sideQuests = ChecklistCategory(
        id = "quests_side",
        label = "Side Quests",
        stepsLabel = "Objectives",
        stepsOrdered = true,
        sorts = setOf(CHAPTER, NAME),
        note = "Grouped by where each quest starts. Open a quest for its objectives in order."
    )
    val bladeQuests = ChecklistCategory(
        id = "quests_blade",
        label = "Blade Quests",
        stepsLabel = "Objectives",
        stepsOrdered = true,
        sorts = setOf(CHAPTER, NAME),
        note = "Quests that belong to a rare Blade. Most open once the Blade reaches the affinity " +
            "ring named under Requires."
    )
    val expansionQuests = ChecklistCategory(
        id = "quests_dlc",
        label = "Expansion Pass Quests",
        expansionOnly = true,
        stepsLabel = "Objectives",
        stepsOrdered = true,
        sorts = setOf(CHAPTER, NAME),
        note = "Quests added by the Expansion Pass. Hide them everywhere with the Expansion Pass " +
            "switch in Settings."
    )
    val heartToHearts = ChecklistCategory(
        id = "heart_to_hearts",
        label = "Heart-to-Hearts",
        sorts = setOf(CHAPTER, NAME),
        note = "Conversations at marked spots. Everyone named has to be in the party or engaged."
    )
    val mercMissions = ChecklistCategory(
        id = "merc_missions",
        label = "Merc Missions",
        sorts = setOf(CHAPTER, NAME),
        note = "A number in brackets is how many Blades have to meet that condition. One Blade can " +
            "meet several at once. One time missions leave the board when finished."
    )
    val challengeBattles = ChecklistCategory(
        id = "challenge_battles",
        label = "Challenge Battles",
        expansionOnly = true,
        note = "Fought at the Land of Challenge, which comes with the Expansion Pass."
    )

    val rareBlades = ChecklistCategory(
        id = "rare_blades",
        label = "Rare Blades",
        sorts = setOf(NAME),
        note = "Tick a Blade once it is awakened. The line under the name says where it comes from. " +
            "Values like 300-460% run from affinity ring 1 to ring 5."
    )
    val driverArts = ChecklistCategory(
        id = "driver_arts",
        label = "Driver Arts",
        sorts = setOf(NAME),
        note = "Tick an Art once it is maxed. WP to max is the total to reach the last level that " +
            "WP alone can buy. Search a reaction such as Topple to see who can do it."
    )
    val favoriteItems = ChecklistCategory(
        id = "favorite_items",
        label = "Favorite Items",
        trackProgress = false,
        note = "A favorite type raises trust more than other items, and a favorite item raises it most."
    )

    val outfits = ChecklistCategory(
        id = "outfits",
        label = "Outfits",
        expansionOnly = true,
        sorts = setOf(NAME),
        note = "New looks for Drivers and Blades, traded for Noponstones at the Land of Challenge. " +
            "Each one takes an equipment slot and gives the effect shown."
    )

    val collectionPoints = ChecklistCategory(
        id = "collection_points",
        label = "Collection Points",
        stepsLabel = "Items",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "What each type of collection point gives, by region. The percentage is the chance for " +
            "each item that drops, and a range means it differs between points. Items a type gives " +
            "most often come first. The game data doesn't say where each point is."
    )
    val uniqueMonsters = ChecklistCategory(
        id = "uniques",
        label = "Unique Monsters",
        sorts = setOf(LEVEL, NAME),
        note = "A defeated unique monster leaves a gravestone, which you can use to fight it again."
    )
    val locations = ChecklistCategory(
        id = "locations",
        label = "Locations & Landmarks",
        sorts = setOf(NAME),
        note = "Discovering a place gives EXP. Search \"Travel point\" for the places you can skip " +
            "travel to. Secret areas have a list of their own."
    )
    val secretAreas = ChecklistCategory(id = "secret_areas", label = "Secret Areas", sorts = setOf(NAME))
    val hiddenCollectibles = ChecklistCategory(
        id = "hidden",
        label = "Hidden Collectibles",
        note = "Things to find that the game never lists: the brothersisterpons, Nopon Doubloons, " +
            "Foorara, and the kits and manuals that expand your pouches and Poppi."
    )
    val shopDeeds = ChecklistCategory(
        id = "deeds",
        label = "Shop Deeds",
        sorts = setOf(NAME),
        note = "A deed goes on sale once you have bought every other item its shop sells. The bonus " +
            "is permanent. The price is before development discounts."
    )

    val treasures = ChecklistCategory(
        id = "treasures",
        label = "Salvage Treasure",
        sorts = setOf(NAME),
        trackProgress = false,
        note = "Grouped by the exchange that takes each item. Open one for its best salvage points. " +
            "The percentage is the chance per treasure draw with that cylinder."
    )
    val accessories = ChecklistCategory(
        id = "accessories",
        label = "Accessories",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Values with slashes are the common, rare and legendary versions."
    )
    val auxCores = ChecklistCategory(
        id = "aux_cores",
        label = "Aux Cores",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Values with slashes are the core's levels, lowest first."
    )
    val coreChips = ChecklistCategory(
        id = "core_chips",
        label = "Core Chips",
        stepsLabel = "Weapons",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Open a chip to see the weapon it makes for each weapon type."
    )
    val pouchItems = ChecklistCategory(
        id = "pouch_items",
        label = "Pouch Items",
        trackProgress = false,
        sorts = setOf(NAME)
    )
    val collectibles = ChecklistCategory(
        id = "collectibles",
        label = "Collectibles",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "The percentage is the best chance per pickup at that kind of collection point."
    )
    val miscItems = ChecklistCategory(
        id = "misc_items",
        label = "Crystals & Boosters",
        trackProgress = false,
        sorts = setOf(NAME)
    )
    val expansionGifts = ChecklistCategory(
        id = "dlc_gifts",
        label = "Expansion Pass Gifts",
        expansionOnly = true,
        sorts = setOf(NAME),
        note = "Claim these from Expansion Pass in the main menu. Tick them as you collect them."
    )
    val shops = ChecklistCategory(
        id = "shops",
        label = "Shops",
        stepsLabel = "Stock",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Prices are before the 10-50% discount a developed town gives."
    )

    val bestiary = ChecklistCategory(
        id = "bestiary",
        label = "Bestiary",
        trackProgress = false,
        sorts = setOf(LEVEL, NAME),
        note = "A negative resistance means the enemy takes more damage of that kind. Search a " +
            "drop's name to see what carries it."
    )
    val fieldSkills = ChecklistCategory(
        id = "field_skills",
        label = "Field Skills",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Levels add up across every Blade engaged in the active party. The level shown for " +
            "each Blade is the highest its affinity chart reaches."
    )
    val poppiParts = ChecklistCategory(
        id = "poppi_parts",
        label = "Poppi Parts",
        trackProgress = false,
        sorts = setOf(NAME)
    )
    val eventTheater = ChecklistCategory(
        id = "event_theater",
        label = "Events Theater",
        sorts = setOf(NAME),
        note = "Every scene the Events Theater on the title screen can replay. Tick them as you unlock " +
            "them. Scene names give away the story."
    )
    val combatGuide = ChecklistCategory(
        id = "combat_guide",
        label = "Combat & System Guide",
        trackProgress = false,
        stepsLabel = "In order",
        stepsOrdered = true
    )

    /** The salvage points, which have a screen of their own but star, tick and search like any list. */
    val salvagePoints = ChecklistCategory(id = SALVAGE_ID, label = "Salvage Guide")

    val all: List<ChecklistCategory> = listOf(
        story,
        sideQuests, bladeQuests, expansionQuests, heartToHearts, mercMissions, challengeBattles,
        rareBlades, driverArts, favoriteItems, outfits,
        salvagePoints, collectionPoints, uniqueMonsters, locations, secretAreas, hiddenCollectibles, shopDeeds,
        treasures, accessories, auxCores, coreChips, pouchItems, collectibles, miscItems,
        expansionGifts, shops,
        bestiary, fieldSkills, poppiParts, eventTheater, combatGuide
    )

    fun byId(id: String): ChecklistCategory? = all.firstOrNull { it.id == id }
}

const val SALVAGE_ID = "salvage"
const val AFFINITY_CHARTS_ID = "affinity_charts"
const val AFFINITY_CHARTS_LABEL = "Affinity Charts"
const val DRIVER_CHARTS_ID = "driver_charts"
const val DRIVER_CHARTS_LABEL = "Driver Skill Charts"
