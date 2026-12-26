# Batch 8 study, part C

Mods read (in `G:\SkyblockUltimate\sources`): athen, devonian, noammaddons, nofrills, stella, bbsm, birdaddon, chud, iq,
drt, skyblockaddons-fix3dll. `fab` is not a mod: it holds three Fabric API jars and nothing to study. Read only; nothing
was run or copied.

How ours was searched: all `en_us.json` language files joined into one text (8,610 lines, 1,344 feature names and
descriptions plus every setting name and search word) and searched by meaning with about 250 word patterns; then
`docs/parity.md`, `docs/better-than.md`, `docs/audits/options/*.md`, `docs/combat-fishing.md`, `docs/everyday.md`,
`docs/mining.md`, `docs/mods/*.md`, and the Java of `features/combat` and `platform` where words left it open.
Dungeon parts were left to issue #1457 (its text was read through the API; `gh issue view` printed nothing here).

Short answer: **nothing in these eleven mods is worth a batch.** Kuudra, Slayer and the Crimson Isle are covered deeper
here than in any of them; IQ and Athen were already used for the stunner help (#1462). One of our own open points is
cheap enough to ride along (the rare drop effect), and one is already built and only needs striking from the list
(crosshair in third person).

## Licences

| Mod | Licence | Code and data usable |
| --- | --- | --- |
| athen | BSD-3-Clause | yes |
| devonian | GPL-3.0 | ideas only |
| noammaddons | GPL-3.0 | ideas only; also holds cheats (terminal auto clicker, auto dagger swap, animal ESP, auto dialogue, camera through walls), none counted |
| nofrills | GPL-3.0 | ideas only |
| stella | LGPL-3.0 | yes (issue #1457 called it unclear; `LICENSE.md` is the LGPL-3.0 text) |
| bbsm | MIT | yes |
| birdaddon | BSD-3-Clause | yes (text of BSD-3 under an "All rights reserved" line; parts adapted from Odin, BSD-3) |
| chud | none | ideas only (README says MIT, but there is no licence file) |
| iq | Apache-2.0 | yes (the `LICENSE` file is Apache-2.0, its README says MIT: keep the Apache notice) |
| drt | MIT | yes |
| skyblockaddons-fix3dll | LGPL-3.0 | yes |

## Worth building

| Feature | Mod | Who gains, how often | How ours could be better | Effort | Where in our code | Proof that we lack it |
| --- | --- | --- | --- | --- | --- | --- |
| *Nothing from these mods.* | | | | | | |
| Rare drop effect (our own open point, see below): the totem animation with the dropped item | Skyblocker (none of these eleven) | Anyone who gets a drop above their own limit, about once a week | One more way to show in the rare drop alert, off by default, never in a boss fight or a run's last seconds, and with the picture of the real item | S | A switch in `features/everyday` `ChatAlerts`/`DropCard`, calling the existing `api.render.ItemFlourish` | `ItemFlourish` is only used by `features/dungeons/SaveAnimation.java`; searched `totem|flourish|rare drop` in the language text: only `dungeons.save_animation` |

## Small, not worth a batch

Each was searched for and is missing here, but fails the bar (a normal player, a normal week).

- **Which side Kuudra comes up on** (iq `KuudraDirectionWidget`, four fixed lines through the arena). Searched
  `direction|side|front` in `Kuudra*.java` and the language text: only `KuudraSpots`. Our `combat.kuudra_health` has his
  box and distance. Matters in the Infernal lair only, and the four numbers need a live run first.
- **Rend damage line** (iq, athen) and **Bonemerang timing** (iq). Searched `rend|bonemerang|backbone`: one search word.
  Infernal parties with Rend bows only. Parity already skips the Bonemerang count on purpose.
- **"Someone else is taking your crate"** and **seconds lost placing a supply** (iq). Searched `already (picking|taking)|
  someone else|same (crate|supply)`: none. Our crate order already uses what the party calls.
- **Tactical Insertion: 3 seconds until the jump back, and a mark where it began** (devonian, noammaddons, birdaddon).
  Searched `tactical|insertion|gorilla`: none; `AbilityCooldowns` does not name it. Three mods have it, but few players
  own the item and it is used in M4 and M7 only.
- **"Could roll a Golem pet or Tier Booster Core"** after the End Stone Protector (devonian `GolemLootQuality`). Ours
  says damage, Zealots and loot weight (`EndProtector.java` line 391) but not what that weight can roll. A rider for
  whoever next touches that line, if the thresholds are in our guides.
- **Voidgloom box colored by phase** (athen `EndermanPhaseColor`). Searched `phase colo|hit phase`: none. Our three
  Voidgloom features say the same in words and marks.
- **Chat emoji like MVP++** (devonian, noammaddons). Searched `emoji|emote`: none. It copies a perk Hypixel sells with
  a rank; not ours to give away.
- **Third person camera distance** (noammaddons). Searched `camera distance|zoom out`: none. A look few would touch.
- **Explosive Shot damage per enemy**, **party join sound**, **favorite Abiphone contacts**, **hotbar that does not wrap
  when scrolling**: none found here; each is for a handful of players, or a `/sbu rule` on the chat line does it.
- **A list of players whose chat you never see** (nofrills `BlockList`, kept on the PC, with import). Searched
  `ignore list|block list|blocked players|mute.*player`: none; `/sbu mute` is for sounds. Hypixel's own `/ignore` does
  this for most players.
- **No "Confirm Command Execution" screen** (nofrills). Searched `confirm command|command execution`: none. Not looked
  into further: it removes a safety screen of the game.
- **Best Mithril or Titanium block to mine** (bbsm `MithrilGuide`). Searched `titanium|best.*block`: commission targets
  and the Efficient Miner map only. Mining was not this part's subject; left for the mining study.
- **Mine it or skip it** on entering a mineshaft (bbsm). Ours names the kind, its corpses, keys and profit
  (`/sbu shafts`, `mining.corpse_profit`). The verdict rests on corpse counts from a Discord, which nobody proved.

Dropped by rule, not by size: carry trackers (athen; parity row `combat-carry` already waits for Marc), every automatic
party message (iq no-pre, chest cap, ability and Limbo announcements, devonian kick and Safari lines, nofrills Pre
Message), auto requeue, auto sprint, auto tip, slot binding, wardrobe, pet, loadout and fusion keys that click a menu
slot, middle click override, blocked pickaxe ability, Kuudra box through walls, statistics upload (drt), IRC (athen).

## Looked at and already ours

- **athen:** colored enchants, item age and hex, cake years, item value, Kat, command keys with conditions, shortcut wheel, mob highlight, text replacements, lobby already visited, sound list, Ichor Pool area, tooltip scroll, rarity backgrounds, slayer card, timers, records, minibosses, cocoons, attunement and Vengeance, laser, bigger drops, all Kuudra helpers (build, Fresh Tools, splits, supplies, perks, health, recap, pods).
- **devonian:** Diana guesses and trackers, golem place and result, eyes placed, Garden cards, pest and visitor profit, Crop Fever, Bazaar order marks and canceled orders, book combining, Century Cake, chat copy, repeats, peek and waypoints, command aliases, protection, slot locks, searchbar, pickup log, pet card, quiver, ping, TPS, speed, absorption, Wither Shield, stacking enchants, Spring Boots, zoom, crosshair in third person and centered, every hider, Lotus pity, Chocolate Factory advice.
- **noammaddons:** auction listing price, Gyro area, party invites and roster, time until you can rejoin, Etherwarp preview, storage browser, inventory search, mask timers, pet card, stat bars, scoreboard look, sound list, Trevor (without its ESP and auto accept), blessings, splits, damage numbers, own name tag, skipped front view.
- **nofrills:** price and info tooltips, chat rules, command keys and shortcuts, menu buttons, skill tracker, held item look, what a click does, recipe key, streamer mode, mouse lock, vacuum, plot borders, greenhouse, shard tracker, honeycomb timers, lasso cue, fog, all slayer helpers (pillars, egg sacs, glyph line, chalices by effect ping, spawn and kill times), Kuudra chest value and crate order, commissions, corpses, Scatha, shaft sharing on the Share key.
- **stella:** pet card, stat bars, menu buttons, slot locks, profile viewer, Soulflow on the accessory; its dungeon routes went through #1457.
- **bbsm:** guide lines around walls, Glacite and mineshaft routes, the kinds of mineshaft you entered (`/sbu shafts`), corpse and gemstone profit, missing upgrades, pickaxe ability on the cooldown card.
- **birdaddon:** all of it is the M4 boss (bear, bow, decoys, Thorn stun, rabbits, own marks per phase): #1457 and `dungeons.spirit_bear`, `/sbu room` marks in boss rooms.
- **chud:** commissions, powder and the pickaxe ability as cards; outdated source for 1.21.5.
- **iq:** pearl throws, supply and pile marks, supply times, build card, Fresh Tools, Kuudra health, stun pods, danger floor, splits and bests, profit with keys, essence and pet, chest capacity at Vesuvius, Archfiend Helmet results, arrows, perk dimming, Limbo time, wardrobe overview.
- **drt:** run history for dungeons and Kuudra, chest offers remembered, Croesus marks and profit, Kismet cost, key cost; its loot window with search is a nicer screen for the same data, and its sharing needs their server.
- **skyblockaddons-fix3dll:** every one of its about 130 switches has a home here (bars, slot locks, Zealots, dragon and slayer trackers, deployables, Fetchur, Trevor, compact tab list, equipment, pickup log, backpack preview, Discord status); the fancy warp menu was part A's.

## Our own open points, by the same bar

None of the eleven mods has any of the six. That alone says how often players ask for them.

| Open point | Build? | Why |
| --- | --- | --- |
| **Settings per island** (design in `docs/audits/options/everyday.md`) | **No** | A large change (a new layer in `SettingsStore`, the settings screen, packs, search, diagnostics, and the unanswered question of the feature switch) for something no small mod and no large rival has. What players need of it is there: features have island scopes, HUD places, the tab list and the scoreboard lines have a list per island, command keys have conditions, the held HUD layer is per island. Athen has "where it works" only for keys, chud one "mining islands only" switch. A normal player would not notice in a normal week; the few who would can already hide a card per island in the HUD editor. |
| **Sorting players, and the dungeon list, in `/sbu tablist`** | **No** (both) | Sorting: nobody reads 80 names in a hub for an order, and in a run there are five. SkyblockAddons, the classic compact list, never sorted; only SkyHanni does. Dungeon list: only a player who already made section choices would see that they do not hold in a run, and every section of that list (team, puzzles, score, deaths, secrets) is a card of ours there. The list itself is not proven on Hypixel yet ("Not verified yet" in `ui-toolkit.md`): prove the usual list first, then look again. |
| **A drag position for the tab list** | **No** | It shows only while Tab is held, in the one place every player expects it. Of all rivals only Skysoft moves it; none of these eleven does. Narrow rows and the side for players already answer "it covers too much". |
| **Death and rare drop effects** | **Death: no. Rare drop: yes, small** | A death already has the game's message and our callouts; a sound for it is a joke feature (Skysoft only). The rare drop effect is the one cheap thing here: the audit's reason against it ("needs a new hook in `platform`") is out of date, since `api.render.ItemFlourish` exists for `dungeons.save_animation`. One switch in the rare drop alert, off by default, S. It is a rider, not a batch item. |
| **Crosshair in third person** | **No: already built** | `performance.hud_fixes.back` "Show crosshair in back view" and `.front` "Show crosshair in front view" (`platform/mixin/HudCrosshairMixin.java`). Strike it from the Open list in `docs/audits/options/everyday.md` (lines 49 and 94 to 95). |
| **A question before `/cf` without mixin or cookie** | **No** | It needs a new guard that stops a command the player typed, and it stops them for something that is rarely a real loss: the Cookie has its own warning a day and an hour before it ends, and opening the factory without a mixin costs nothing by itself. Our own lesson from the playtest is to stay quiet unless there is something to act on now. If anything, one line "No Hot Chocolate Mixin" on the panel `items.chocolate_factory` already draws beside the menu: no guard, S, and only once its text is proven. None of the eleven mods has it; devonian only marks the best upgrade. |
