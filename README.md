# Safekeeping for XC2

An offline checklist and guide for Xenoblade Chronicles 2 on Nintendo Switch. Track quests, Blades,
affinity charts, salvage and everything else in one place, and look up the details without leaving the
app. It follows the design of [Safekeeping for FFX](https://github.com/Safemode/Safekeeping-for-FFX).

- No ads, no account, no internet permission
- Covers the base game, the Expansion Pass, New Game Plus and the Switch 2 Edition. Turn any extra off in
  Settings to hide it and leave it out of every count.
- Contains story spoilers. Settings can cover up the ones past the chapter you are in.

## AI Code Disclosure

Basically all done via Claude Code. I don't really plan to release this on the Play Store at the 
moment (that was a whole ordeal in itself dealing with their alpha/production process in general), 
but wanted to post it here at least.

## Purpose

I'd recently finished replaying Xenoblade Chronicles DE with the Switch 2 updates. While the 
100% Completion/Tracking Google Sheets workbook was nice from a completionist standpoint, it was 
difficult to go between tabs for quest items, collectibles, etc. And then if I needed to kill 
specific enemies, the materials tab just told the enemy but not the location. Which then required a 
search online to try and get more specifics. So I wanted to have something easier to navigate with 
and keep track of what's going on with an app-first approach, while utilizing data from existing 
sheets and sources. Once I finish XC2, I will probably put together an app for Xenoblade Chronicles 
3, and then for Xenoblade Chronicles X DE.

## What's inside

**Walkthrough and quests**
- Story Walkthrough - every chapter in order, with steps, tips and boss levels
- Chapter Timeline - quests, heart-to-hearts, Merc Missions and unique monsters by the chapter they open in
- Side, Blade and Expansion Pass quests with requirements, objectives and rewards, what to
  answer when a quest gives a choice, and what each ending pays
- Heart-to-hearts, Merc Missions and Challenge Battles

**Blades and Drivers**
- Rare Blades with how to get them, their odds, stats, skills and favorite items
- Affinity Charts - all 55 charts, laid out like the game's. Tap a node to see what it does and how to unlock
  it, tick it off, or count toward its goal. A whole ring or skill can be unlocked at once.
- Driver Skill Charts with SP costs, Driver Arts and Favorite Items
- Outfits - every Noponstone Exchange costume, with its cost and effect

**Exploration**
- Maps - collection points, travel points and other locations, shops, exchanges, Aux Core refineries, inns, treasure,
  tombstones, salvage, quest, field skill and climbing spots, key items, points of interest, doors, elevators and enemies
  on 76 maps. The legend shows or hides each kind, and enemies start hidden. Entries link to their place on the map and
  back. Quests, unique monsters, salvage points and places can be ticked off on the map, and hidden once done. A number on
  a marker means more than one thing is on that spot. The map button at the top right of every screen opens the map you
  last looked at, and back returns to where you were. Settings can turn it off.
- Salvage Guide - every point, with chest, treasure, material and enemy odds for each cylinder
- Treasure Chests - all 426, with what is in each, the field skills it asks for and where it is on the map
- Collection Points - what each type of point gives in every region, with the odds
- Unique Monsters, Locations & Landmarks, Secret Areas, Hidden Collectibles and Shop Deeds

**Torna**

Torna ~ The Golden Country has a section of its own, with its story, all 58 quests, everyone in the
Community, characters, affinity and Driver skill charts, Arts, crafting recipes, nine maps, and lists for its
places, chests, items and enemies.

**Items and tools**
- Shops, Salvage Treasure, Accessories, Aux Cores with what refines them, Core Chips, Pouch Items, Collectibles,
  Crystals & Boosters and Expansion Pass Gifts
- Shopping List - what your quests, starred recipes and affinity charts ask for, added up, with where to get each item
- Rare Blade Odds - works out which of the five hidden save groups you are likely in from the Blades you have, and lists
  the ones still to come in their likely order, with what an Idea and boosters add
- Field Skill Planner - which chests, field skill spots and Merc Missions your Blades can open between them, which of
  them it takes and what is missing. In the Switch 2 Edition they don't have to be equipped
- Blade Combo Finder - pick the elements on your team to see the combos you can finish
- Combat & System Guide, Field Skills, Bestiary and Poppi Parts
- Events Theater - all 372 scenes, to tick off as you unlock them

Anything a quest, recipe, exchange or chart node needs is underlined. Tap it to see where to find it without
losing your place.

The game's icons beside the names show what a shop sells, what type an item is and what weapon a Blade uses.

Tap a section's banner to close or open it, and tick its box to finish everything in it at once. Each list remembers
which sections you closed, and starts with the finished ones closed too. The story walkthroughs open at the first
chapter you haven't finished, with the others closed. With story spoilers covered, the menu shows your chapter and
changes it from any screen.

What's Next gathers everything unfinished that is open at your chapter, and keeps apart what still waits for another
quest, heart-to-heart, Merc Mission or Blade.

Search on Home covers every list and shows why each entry matched. Star any entry to keep it in
Favorites. Backup and Restore in Settings saves all progress and settings to one file.

<details>
  <summary>Screenshots</summary>
  <img src="screenshots/home.png" alt="Home" width="200">
  <img src="screenshots/whats-next.png" alt="What's Next" width="200">
  <img src="screenshots/story.png" alt="Story Walkthrough" width="200">
  <img src="screenshots/affinity-charts.png" alt="Affinity Charts" width="200">
  <img src="screenshots/chart.png" alt="Mythra's affinity chart, with a ring unlocked at once" width="200">
  <img src="screenshots/map.png" alt="A map of Gormott Province" width="200">
  <img src="screenshots/map-legend.png" alt="The map legend" width="200">
  <img src="screenshots/map-stack.png" alt="Two things on one spot of a map" width="200">
  <img src="screenshots/field-skill-planner.png" alt="Field Skill Planner" width="200">
  <img src="screenshots/shopping-list.png" alt="Shopping List" width="200">
  <img src="screenshots/side-quests.png" alt="Side Quests, with a chapter closed" width="200">
  <img src="screenshots/shops.png" alt="Shops" width="200">
  <img src="screenshots/outfits.png" alt="Outfits" width="200">
  <img src="screenshots/salvage.png" alt="Salvage Guide" width="200">
  <img src="screenshots/blade-combos.png" alt="Blade Combo Finder" width="200">
  <img src="screenshots/unique-monsters.png" alt="Unique Monsters" width="200">
  <img src="screenshots/search.png" alt="Search" width="200">
</details>

## Building

Open the project in Android Studio, or run `./gradlew assembleDebug`. See [CLAUDE.md](CLAUDE.md) for
tests and releases, and [tools/data-generator](tools/data-generator/README.md) for how the game data is
built.

## Credits

- Game data tables: [xenobladedata.github.io](https://xenobladedata.github.io/)
- Chapters and cross-checks:
  [Completion Checklist sheet](https://docs.google.com/spreadsheets/d/1_xhs1GqFVFXvw6nMIeCUPspbmXMJX3b_HPBUcYREQfs)
  and [info sheet](https://docs.google.com/spreadsheets/d/1ONR0D5pas___Zuirz9MlATBstNc1tbkT1_f3kwEtOxc)
- New Game Plus, Chain Attack, Switch 2 and Land of Challenge details, and when some quests open:
  [Xeno Series Wiki](https://www.xenoserieswiki.org/)
- Map pictures, where things are on them, and the icons for map markers and lists: the
  [FrontierNav](https://frontiernav.net/wiki/xenoblade-chronicles-2/visualisations/maps) community, shared under
  [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The pictures and icons were trimmed and resized, and the points
  matched to the app's own entries.

Xenoblade Chronicles is a trademark of Nintendo. This is an unofficial fan-made guide, not affiliated
with or endorsed by Nintendo or Monolith Soft. The map pictures and icons are their artwork and are not covered by
the license below.

## License

[GPL-3.0](LICENSE)
