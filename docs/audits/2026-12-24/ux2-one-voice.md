# One voice: what was said twice (2026-12-24)

Every alert, big message, notice, line and chat call in `features/` was listed with the event and the settings behind it,
and compared across areas. How to keep it that way: [settings-search.md](../../settings-search.md), section 4, rule 6.
Not checked live.

## Two settings, now one (saved values move, `SettingMovesTest`)

| Was | Now |
| --- | --- |
| Air: `everyday.extra_stats.air_alert`, `air_alert_seconds`, `air_sound` beside `fishing.air` | Only Low air warns, with a new switch for its bell. The trigger `extra_stats.low_air` stays for own rules |
| `performance.name_tag_distance` beside `performance.distance.name_tags` | Only the second. It turns on for the player with nothing else hidden. Who already used "Hide far-away things" on crowded islands only keeps it on those |
| `dungeons.breaker.slot` beside `dungeons.breaker_slots` | The feature switch alone |
| Trophy Fish notice of the Fishing card beside Trophy Fish | `fishing.trophy_collection.catch_alert`. A catch that completes a rank shows only the rank |
| Sack alerts: "Small notice" and "Small notice with picture" | One small notice, with the picture |

## Two features for one event, now one speaks (`OneVoice`)

| Event | Speaks | Quiet then |
| --- | --- | --- |
| Rare drop | Collection log banner, once it is on screen, else Chat alerts | Slayer profit, Ghosts, Corpse profit, Pest profit, and the rare reward of a dungeon chest (which waits half a second for the banner). `always` and an own text still get their notice |
| Pet at its last level | Pet leveling profit, with the price | Pet panel |
| Puzzle failed | Puzzle status, with the First Draft | Dungeon callouts |
| End Stone Protector soon | its own line, with the place | Area bosses' line. It comes from the tab list, so it waits a second and looks back a minute |
| Jacob's contest | Garden contest alert, with the crops | Event timers, for ten minutes |
| Dojo quest done | Dojo, which now says where to claim | Crimson quests, for a minute |
| Stored goal of an item | Pinned sack items | Sack alerts |
| Craft target reached | whichever sees it first | the other of Craft plan and Buy list |

## One feature saying it twice

Vanquisher: big message and sound; `chat` starts off (the Share card shows how to share). Ready to fish: notice only, `chat` starts
off. Diana rare streak line starts off (Diana rare mobs announces the find). Fishing Festival: chat only. Queen Ant: one
notice with the direction. Weather and Honeyhives: notice or line, not both. A saved choice wins over the new defaults.

## Looks alike, is not

Away and Recent servers both had "Tell me when I am back": now "Say how long I was away" and "Tell me on a server I know".

`performance.max_items` is how many, `performance.distance.items` how far: both now say so. Superior Dragon, Broodmother and
Diana loot share already step back for each other.

Settings with the same name in two features were compared by name only; the rest read as different things.
Checked and left, because each says something else or starts off: Goblin Raid (start) and Mining events (20 seconds before),
Worm coming and Scatha, New Year Cake and Event timers, Blood camp and callouts, Superior Dragon and Dragon profit.

## For Marc: whole features that overlap

- **Chat** in Appearance (System tab folds), **Chat filter** and **Hide repeated messages**. The folds are now called "Ads in the
  System tab only" and point to the filter. One place for all three would be better.
- Wardrobe loadouts and Wardrobe overview. Craft plan and Buy list.
- `fishing.clutter` and `performance.fishing`: both hide other players' bobbers and splashes, one while you fish, one in crowds.
- `items.cookie_bits` and `everyday.bits`: both cards start hidden and show different numbers, no double alert.
- `everyday.chat_repeat.blank_lines`, `everyday.chat_filter.blank_lines` and the divider fold.
- Lines that only repeat Hypixel's chat (rule 3): slayer "LVL up", dungeon callouts for keys and Blood.
