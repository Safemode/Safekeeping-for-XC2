package com.safemode.safekeepingforxc2.data.reference

import com.safemode.safekeepingforxc2.data.reference.ListOrder.CHAPTER
import com.safemode.safekeepingforxc2.data.reference.ListOrder.LEVEL
import com.safemode.safekeepingforxc2.data.reference.ListOrder.NAME

/** Every list in the app. Adding one means a JSON file in `assets/data`, an entry here and a drawer row. */
object Categories {

    val story = ChecklistCategory(
        id = "story",
        label = "Story Walkthrough",
        isWalkthrough = true,
        stepsLabel = "What to do",
        stepsOrdered = true,
        note = "The main story in order, opened at the first chapter you haven't finished. " +
            "Open an entry for its steps. Boss level is the enemy's own level, so being a few levels " +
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
        note = "Conversations at marked spots. Everyone named has to be in the party or engaged. Open one for the Trust " +
            "each answer gives. The wording depends on the Driver, so answers are described and not quoted."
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
            "most often come first. The map buttons show where the points are."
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
    val chests = ChecklistCategory(
        id = "chests",
        label = "Treasure Chests",
        stepsLabel = "Contents",
        sorts = setOf(NAME),
        note = "Named after the nearest place on its map, counted outward from it. The map button shows the spot. " +
            "Chests don't refill, so tick each one as you open it. Search \"field skill\" for the locked ones."
    )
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
        note = "Values with slashes are the core's levels, lowest first. To refine is what turns the " +
            "unrefined core into one a Blade can equip."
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
        note = "Levels add up across every Blade equipped in the active party, or in the Switch 2 Edition every " +
            "Blade you have. The level shown for each Blade is the highest its affinity chart reaches."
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

    // Torna ~ The Golden Country, which has a cast, world and items of its own.

    val tornaStory = ChecklistCategory(
        id = "torna_story",
        label = "Torna Story",
        isWalkthrough = true,
        expansionOnly = true,
        stepsLabel = "What to do",
        stepsOrdered = true,
        note = "The story of Torna ~ The Golden Country in order, opened at the first part you haven't finished. " +
            "Open an entry for its steps. Contains " +
            "spoilers."
    )
    val tornaQuests = ChecklistCategory(
        id = "torna_quests",
        label = "Torna Quests",
        expansionOnly = true,
        stepsLabel = "Objectives",
        stepsOrdered = true,
        sorts = setOf(NAME),
        note = "Grouped by where each quest starts. Most add someone to the Community, and the story " +
            "asks for Community levels twice."
    )
    val tornaCommunity = ChecklistCategory(
        id = "torna_community",
        label = "Torna Community",
        expansionOnly = true,
        sorts = setOf(NAME),
        note = "Everyone who can join the Community and how to win them over. Tick them as they join. " +
            "Levels 1 to 5 come at 16, 32, 48, 64 and 89 people."
    )
    val tornaCharacters = ChecklistCategory(
        id = "torna_characters",
        label = "Torna Characters",
        expansionOnly = true,
        trackProgress = false,
        note = "The nine playable characters. Values like 300-460% run from affinity ring 1 to ring 5."
    )
    val tornaArts = ChecklistCategory(
        id = "torna_arts",
        label = "Torna Arts",
        expansionOnly = true,
        sorts = setOf(NAME),
        note = "Tick an Art once it is maxed. WP to max is the total to reach the last level."
    )
    val tornaCrafting = ChecklistCategory(
        id = "torna_crafting",
        label = "Torna Crafting",
        expansionOnly = true,
        sorts = setOf(NAME),
        note = "What each character makes at a camp. Tick a recipe once you have it."
    )
    val tornaCollectionPoints = ChecklistCategory(
        id = "torna_collection_points",
        label = "Torna Collection Points",
        expansionOnly = true,
        stepsLabel = "Items",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "What each type of collection point gives, by region. The percentage is the chance for " +
            "each item that drops. The map buttons show where the points are."
    )
    val tornaUniques = ChecklistCategory(
        id = "torna_uniques",
        label = "Torna Unique Monsters",
        expansionOnly = true,
        sorts = setOf(LEVEL, NAME),
        note = "A defeated unique monster leaves a gravestone, which you can use to fight it again."
    )
    val tornaLocations = ChecklistCategory(
        id = "torna_locations",
        label = "Torna Locations",
        expansionOnly = true,
        sorts = setOf(NAME),
        note = "Discovering a place gives EXP and SP. Search \"Travel point\" for the places you can skip " +
            "travel to, or \"Camp\" for the camps."
    )
    val tornaChests = ChecklistCategory(
        id = "torna_chests",
        label = "Torna Treasure Chests",
        expansionOnly = true,
        stepsLabel = "Contents",
        sorts = setOf(NAME),
        note = "Named after the nearest place on its map, counted outward from it. The map button shows the spot. " +
            "The barrels are left out, as they belong to \"A Rare Sense of Justice\"."
    )
    val tornaSecrets = ChecklistCategory(
        id = "torna_secrets",
        label = "Torna Secrets",
        expansionOnly = true,
        stepsLabel = "Waves",
        stepsOrdered = true,
        sorts = setOf(NAME),
        note = "The 16 slate pieces, the four Barney Stones and the four Titan Antibody Cores. Stones " +
            "and cores bring three waves of enemies."
    )
    val tornaShops = ChecklistCategory(
        id = "torna_shops",
        label = "Torna Shops",
        expansionOnly = true,
        stepsLabel = "Stock",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "What every shop sells, and the people who trade for what you bring them."
    )
    val tornaAccessories = ChecklistCategory(
        id = "torna_accessories",
        label = "Torna Accessories",
        expansionOnly = true,
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Values with slashes are the common, rare and legendary versions. Weapon accessories only " +
            "come from enemies."
    )
    val tornaAuxCores = ChecklistCategory(
        id = "torna_aux_cores",
        label = "Torna Aux Cores",
        expansionOnly = true,
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Values with slashes are the core's levels, lowest first."
    )
    val tornaCoreChips = ChecklistCategory(
        id = "torna_core_chips",
        label = "Torna Core Chips",
        expansionOnly = true,
        stepsLabel = "Weapons",
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Open a chip to see the weapon it makes for each Blade."
    )
    val tornaPouchItems = ChecklistCategory(
        id = "torna_pouch_items",
        label = "Torna Pouch Items",
        expansionOnly = true,
        trackProgress = false,
        sorts = setOf(NAME),
        note = "Made at a camp or bought. The crafting list says where each recipe comes from."
    )
    val tornaCollectibles = ChecklistCategory(
        id = "torna_collectibles",
        label = "Torna Collectibles",
        expansionOnly = true,
        trackProgress = false,
        sorts = setOf(NAME),
        note = "The percentage is the best chance per pickup at that kind of collection point."
    )
    val tornaBestiary = ChecklistCategory(
        id = "torna_bestiary",
        label = "Torna Bestiary",
        expansionOnly = true,
        trackProgress = false,
        sorts = setOf(LEVEL, NAME),
        note = "A negative resistance means the enemy takes more damage of that kind. Search a drop's " +
            "name to see what carries it."
    )
    val tornaEventTheater = ChecklistCategory(
        id = "torna_event_theater",
        label = "Torna Events Theater",
        expansionOnly = true,
        sorts = setOf(NAME),
        note = "Every Torna scene the Events Theater can replay. Tick them as you unlock them. Scene " +
            "names give away the story."
    )
    val tornaGuide = ChecklistCategory(
        id = "torna_guide",
        label = "Torna Guide",
        expansionOnly = true,
        stepsLabel = "In order",
        stepsOrdered = true,
        trackProgress = false,
        note = "What Torna does differently: teams, combos, the Community, camping and field skills."
    )

    /** The salvage points, which have a screen of their own but star, tick and search like any list. */
    val salvagePoints = ChecklistCategory(id = SALVAGE_ID, label = "Salvage Guide")

    val all: List<ChecklistCategory> = listOf(
        story,
        sideQuests, bladeQuests, expansionQuests, heartToHearts, mercMissions, challengeBattles,
        rareBlades, driverArts, favoriteItems, outfits,
        salvagePoints, collectionPoints, uniqueMonsters, locations, secretAreas, chests, hiddenCollectibles, shopDeeds,
        treasures, accessories, auxCores, coreChips, pouchItems, collectibles, miscItems,
        expansionGifts, shops,
        bestiary, fieldSkills, poppiParts, eventTheater, combatGuide,
        tornaStory, tornaQuests, tornaCommunity, tornaCharacters, tornaArts, tornaCrafting, tornaCollectionPoints, tornaUniques, tornaLocations, tornaChests, tornaSecrets,
        tornaShops, tornaAccessories, tornaAuxCores, tornaCoreChips, tornaPouchItems, tornaCollectibles, tornaBestiary, tornaEventTheater, tornaGuide
    )

    fun byId(id: String): ChecklistCategory? = all.firstOrNull { it.id == id }
}

const val SALVAGE_ID = "salvage"
const val AFFINITY_CHARTS_ID = "affinity_charts"
const val AFFINITY_CHARTS_LABEL = "Affinity Charts"
const val DRIVER_CHARTS_ID = "driver_charts"
const val DRIVER_CHARTS_LABEL = "Driver Skill Charts"
