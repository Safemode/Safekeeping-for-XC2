# Data generator

Builds the JSON files in `app/src/main/assets/data`. Needs Python 3 with Pillow and numpy, and curl.

```
python tools/data-generator/build.py
```

Sources:
- Game tables from https://xenobladedata.github.io/ (names, numbers, conditions, rewards)
- [Completion Checklist sheet](https://docs.google.com/spreadsheets/d/1_xhs1GqFVFXvw6nMIeCUPspbmXMJX3b_HPBUcYREQfs) and
  [info sheet](https://docs.google.com/spreadsheets/d/1ONR0D5pas___Zuirz9MlATBstNc1tbkT1_f3kwEtOxc) (chapters, cross-checks)
- [Xeno Series Wiki](https://www.xenoserieswiki.org/) for what the tables leave out, such as the Traveling Bards, what the
  choices in quests lead to, how Merc Missions are unlocked, and the Trust each heart-to-heart answer gives (checked against [Underbuffed](https://underbuffed.com/xenoblade-chronicles-2/heart-to-hearts/)).
  These facts are written into the scripts and `hand/`, not downloaded.
- [FrontierNav](https://frontiernav.net/wiki/xenoblade-chronicles-2) for where things are on the maps, which the tables
  don't have. Only positions are used, not its texts.
- The PNG files in `maps/` at the top of the project for the pictures behind the points. `<map>_full.png` is named after
  the map's address on FrontierNav and covers its whole square, which is what lines the points up. Torna's are in `maps/torna/`.
- The icons in `maps/icons/base` and `maps/icons/torna`, from FrontierNav, for the map markers and lists.

Downloads go to `raw/` and `sheets/`, and intermediate files to `out/`. All three are git-ignored.

| File | Makes |
| --- | --- |
| `fetch.py`, `lib.py`, `core.py` | Table download, lookups and shared helpers |
| `quests.py`, `charts.py`, `effects.py` | Wording for objectives, chart nodes and skill effects |
| `bd1.py` | Story, quests, heart-to-hearts, Merc Missions |
| `bd2.py` | Blades, affinity charts and Driver skill charts |
| `bd3.py` | Salvage, unique monsters, locations, secret areas, hidden collectibles, shops, deeds |
| `bd4.py`, `bd5.py` | Items, collection points, Driver Arts, bestiary, Challenge Battles, Blade Combos, Driver favorites |
| `bd_sw2.py` | Nintendo Switch 2 Edition content, which the tables don't have |
| `bd_extra.py` | Outfits, Events Theater, bard and Land of Challenge shops, chapters for undated quests |
| `bd6.py` | Lists built from the others, cross-references, final cleanup, writes the assets |
| `pull_odds.py` | Odds of the random rare Blades, and what tells the save groups apart, from simulated save files |
| `links.py` | Links from the items, quests, enemies and Blades an entry needs to their own entries |
| `maps.py` | Maps: points, pictures (WebP in `assets/maps`), and the maps each entry is on |
| `torna.py` | Everything for Torna ~ The Golden Country, maps included. Its files all start with `torna_`. |
| `icons.py` | The icon of each entry, and the icon pictures (WebP in `res/drawable-nodpi`) from `maps/icons` |
| `story_points.py` | The story step an entry comes after when it opens partway through a chapter, from `hand/story_points.txt` |
| `step_times.py` | The hours, tide or weather a quest step needs, from `hand/step_times.txt` |
| `spoilers.py` | What "Hide story spoilers" blanks out, from `hand/spoilers.txt` |
| `choices.py` | Quest answers and endings from `hand/quest_choices.txt`, for both games |
| `linker.py`, `navmap.py` | Shared by both games: finding names in a text, and reading positions and pictures |
| `check_steps.py` | Lists names in the story steps that appear nowhere in the data |

`hand/` holds everything written by hand: story notes and steps, tips, the combat guide, and wording
for objectives and effects the tables don't describe in English. Fix a tip there, not in the JSON.

After a rebuild, run the unit tests. An id that disappears fails `FrozenIdsTest`, because it is a
database key and dropping it would orphan someone's progress. New ids are added with
`./gradlew test -PupdateFrozenIds`.
