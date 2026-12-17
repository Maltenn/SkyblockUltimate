# Feesh: source analysis

Studied from a shallow clone in `sources/feesh/` (git-ignored), branch `develop` at commit
`9a217b9` (2026-12-17), plus its ChatTriggers predecessor FeeshNotifier in `sources/feeshnotifier/`.
Read-only: nothing was built or run. Only ideas are taken from it; every feature we build from this
list is our own implementation in our own code (rule 4 in CLAUDE.md), even though Apache-2.0 would
allow adapting files.

## Identity

| | |
|---|---|
| Name | **Feesh** (mod id `feesh`), "QOL fishing mod for Hypixel Skyblock" |
| Version | 1.20.0 released 2026-12-09; `1.21.0-alpha` in the tree |
| Loader / MC | Fabric, Minecraft 26.2 and 26.3 (ReplayMod preprocessor, one source tree) |
| Language | Kotlin (255 files, about 32k lines) with 13 Java mixins; Fabric Language Kotlin required |
| Config | ResourcefulConfig (`/feesh`) |
| License | Apache-2.0 |
| Author | MoonTheSadFisher (GitHub Sleepy-Panda); one listed contributor (rare creature highlight) |
| Home | github.com/Sleepy-Panda/Feesh, Modrinth `feesh`; supported by the Casters fishing Discord |
| Predecessor | FeeshNotifier (ChatTriggers, MC 1.8.9), last commit 2026-02-02 |
| Last activity | Commits on 2026-12-17; changelog shows weekly releases |
| Prices | Elite Skyblock keyless endpoints (lowest BIN, 7-day average); no Hypixel API key |

## What it is

A fishing specialist. It does one area in far more depth than SkyHanni or Skyblocker: an alert for
nearly every fishing event, a tracker overlay per fishing area, a profit tracker with costs,
personal bests, and price calculators for fishing gear, pets and NPC shops. Its users are the
Casters community, so the features follow how fishing parties actually play (lootshare, barn
fishing, double hooks). The weak spots: plain text overlays, many separate trackers instead of one
view, chat-pattern detection that breaks when another mod rewrites catch messages (its README says
so), and several features that post in party or all chat on their own.

## Feature list

"In our backlog" is the parity.md row id, or **new**.

### Alerts

| Feature | In our backlog |
|---|---|
| Sea creature catch alert (own, party members, Bloodshot cocoons), custom title and sound | fish-rare |
| Rare drop alert with price, deleted/doubled counts for Archfiend helmet | chat-rare-drop, chat-drop-custom |
| Any Reindrake in the lobby, click to warp to island spawn | event-winter |
| Spirit Mask Second Wind used and ready again | hud-cooldowns |
| Barn fishing: creatures alive 5+ minutes or count over a per-area threshold; personal cap reached | fish-barn |
| Deployable about to expire | combat-deployables |
| Pet reached max level, with leveling profit in chat | hud-pet / new (price-pet-leveling) |
| Hotspot spawned (waypoint, filter by perk) and hotspot gone | fish-hotspots |
| Wormhole gone | fish-wormholes |
| Fishing Bag or Bait Sack disabled while fishing | new (fish-ready-check) |
| Bait changed or almost out | fish-bait |
| Fishing without fishing armor; casting a rod-like tool (Grappling Hook, whip) | new (fish-ready-check) |
| "Lootshare!" in party chat | fish-lootshare |
| Chum/Chumcap bucket picked up automatically | new (niche, not proposed) |
| Golden Fish spawned | fish-golden |
| Thunder/Storm/Hurricane Bottle fully charged | new (fish-thunder-bottle) |
| Moby-Duck expires soon; Salt expired | new (fish-consumables) |
| Worm the Fish caught (Dirt Rod) | fish-rare |
| Fishing Festival ended, shark counts | fish-sharks |
| Weather event starts or ends soon (Thunderstorm, Tropical Rain, Blizzard) | new (hud-weather) |
| Day (6:00) or night (19:00) started | hud-event-timers |
| Nessie destination (Jade Dragon or Driptoad Delve); Puddle Jumper about to arrive | new (fish-creature-routes) |
| New Trophy Fish discovered | fish-trophy-tracker |
| New Trophy Frog discovered | new (fish-trophy-frogs) |
| Almost out of air (Moonglade Marsh, Torrhus Canyon) | hud-extra-stats |

### Chat

| Feature | In our backlog |
|---|---|
| Compact sea creature and double hook catch messages (keeps other features working) | new (fish-compact-catch) |
| Hotspot found: clickable share to party or all chat | fish-hotspots, nav-share |
| Lootshare call to party on a keybind | fish-lootshare |
| Hide Trophy Fish / Trophy Frog catch messages by rarity | chat-hide |
| Hide LOOT SHARE messages while wearing Frozen Blaze | chat-hide |
| Party chat commands, automatic share of catches, drops, deaths, discoveries | excluded (below) |

### Overlays

| Feature | In our backlog |
|---|---|
| Fishing profit tracker: drops, coins/h, costs, net profit, session and total, pause, editable item lists | fish-profit |
| Sea creature tracker: counts, percentages, double hook and cocoon stats | fish-species, fish-catches |
| Efficiency: sea creatures/h, catches/h, session catches | fish-catches |
| Hook timer and fish-arrival indicator | fish-bobber, fish-bite |
| Sea creature HP in lootshare range, with immunity timer | fish-health, fish-lootshare |
| Barn fishing timer (count and time alive) | fish-barn |
| Deployables timer | combat-deployables |
| Consumables timer (Moby-Duck) | new (fish-consumables) |
| Nearby players, fishing hooks and Chumcap buckets within 30 blocks | new (fish-crowd) |
| Fishing Festival shark counts | fish-sharks |
| Area trackers: Jerry's Workshop, Backwater Bayou, Water Hotspots, Crimson Isle, Moonglade Marsh, Torrhus Canyon, Lotus Atoll, Hub, Magma Core (Crystal Hollows) | new (fish-area-trackers); partly fish-rare-streak |
| Treasure fishing tracker (Good/Great/Outstanding, Treasure Dye) | new (fish-treasure) |
| Archfiend Dice profit | new (low, not proposed) |
| Weather timer and `/feeshWeatherSchedule` (next three events) | new (hud-weather) |
| Bait tracker from the hotbar bait preview | fish-bait |

### Items

| Feature | In our backlog |
|---|---|
| Highlight trash enchanted books from fishing | new (fish-junk-books) |
| Thunder Bottle charge percentage in the slot | new (fish-thunder-bottle) |
| Moby-Duck evolving percentage in the slot | new (fish-consumables) |
| Auto-recombobulated drop flag in the slot | new (low, not proposed) |
| Rod part abbreviations in the slot; compact rod part tooltip | new (fish-rod-parts) |
| Expertise kills in the rod tooltip | new (fish-rod-parts) |

### World and sound

| Feature | In our backlog |
|---|---|
| Replace lava with tinted transparent water, remove lava fog | new (fish-lava-view) |
| Hide other players' hooks and lines | fish-clutter, perf-fishing |
| Hide other players near your bobber | fish-clutter |
| Highlight rare sea creatures (visible only, not through walls) | fish-highlight |
| Hide Tadgang tadpole name tags | fish-clutter |
| Mute Jade Dragon, Reindrake gift pickups, Dolphin pet stun | new (fish-mute) |

### Personal bests, commands

| Feature | In our backlog |
|---|---|
| Records: sharks and Great Whites per festival, double hook streak, treasure streaks, Moby-Ducks | new (fish-records) |
| Pet leveling profit 1 to 100 for fishing pets | new (price-pet-leveling) |
| Gear craft profit from fishing drops | price-craft |
| Fear Mongerer, Junker Joel and Terry shop resale profit | new (price-npc-shops) |
| Pause all trackers (command and key), per-tracker reset/pause | fish-profit (tracker controls) |
| Meme / normal / off sound modes, custom sound files | qol-sounds |

FeeshNotifier (old) also had a Legion and Bobbin' Time tracker (hud-legion), Spider's Den rain
schedule, Worm Membrane profit, pet level and EXP boost in slots, and entity boxes; the useful ones
moved into Feesh or are covered above.

## Excluded (Hypixel rules)

| Feature | Why |
|---|---|
| Party chat commands (`!feesh`, `!f`) | The mod answers in party chat on its own when someone else types; chat sent by a game event, not by the player. |
| Share sea creature catches to party, automatic | Sends chat on a game event. Allowed variant: one key press shares the last catch (fish-share-key). |
| Share boss location to ALL chat with coordinates, automatic | Automatic all-chat message; also chat spam risk. |
| Player death message to party | Automatic message on death. |
| Share rare drops to party, automatic | Automatic message on a drop. |
| Hotspot autoshare | Automatic; the clickable share is fine. |
| Share Trophy Fish / Frog discovered | Automatic message on a discovery. |

The lootshare keybind, the click-to-warp on the Reindrake alert and the clickable hotspot share
are fine: one deliberate input sends one message or command. Nearby-player counts and the lava
view are grey: both only use what the client already has, so they stay off by default.

## What we take from it

- **Area trackers, as one view.** Feesh has nine separate overlays. Ours: one fishing card that
  switches to the current area's rare creatures, "since last" counts, drop rates against the
  expected rate and coins per hour, built on fish-species and fish-profit data.
- **Weather.** Live timer, starts/ends-soon alerts and an upcoming schedule, read from the tab
  list; ours folds it into the event timers so it also feeds rules and the SkyBlock clock.
- **Barn fishing and cap.** Count, oldest creature age and the personal cap message, with
  per-area thresholds; ours adds a meter toward the cap and the lootshare radius in one card.
- **Setup checks before a session.** Bag or Bait Sack off, no fishing armor, wrong rod-like tool:
  ours runs them as one "ready to fish" check on the first cast instead of separate alerts.
- **Consumables and charge items.** Moby-Duck, Salt, Thunder Bottles: slot percentages plus
  expiry in our active-effects panel, not a separate overlay.
- **Robust catch detection.** Feesh breaks when another mod rewrites catch messages; ours reads
  the original message before any compacting (our chat dispatcher already hands features the
  raw text), so compact catch messages never break tracking.
- **Personal bests and price calculators.** Streak records, pet leveling and NPC shop resale,
  shown in our blue cards with item icons instead of chat dumps.

Only ideas are taken; no Feesh code is copied into this repository.
