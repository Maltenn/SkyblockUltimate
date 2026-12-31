# Collection log (`everyday.collection_log`)

Asked for by Marc on 2026-12-19, after the community mod Rare Drops Tracker ("an Old School
RuneScape style collection log for Hypixel SkyBlock"). Ours is written from scratch: that mod
ships no licence, so we took ideas only and read none of its data into ours.

Every rare drop on the profile is filed into the slot of the boss, floor or place it came from.
The log keeps how many came, when and at which kill count the first and the last arrived, and
shows a banner for each new slot. A drop that fits no slot is still kept, under **Discovered**.

## Using it

- `/sbu dyes` ([Dyes](dyes.md)) takes the dyes you had from this log.
- `/sbu log` opens the log; `/sbu log <words>` opens it searching every slot.
  Tabs along the top, the tab's sources on the left (with `filled/size` and a bar), the source's
  slots as item icons on the right. Empty slots are veiled. Hover a slot for the count, the date
  and kill count of the first one, the last kill count, the drop rate and how lucky it was
  ("1 in 500 · dry ×3.1"). Arrow keys move between sources (up, down) and tabs (left, right);
  typing searches; Backspace and Esc edit or clear the search; Esc again closes.
- Click a slot to pin it, up to five (the oldest goes first). The card **Pinned drops** then shows the ones
  you can get where you are (the right island, slayer or floor): how many kills since the last one, the drop
  rate with your Magic Find and, for a drop without an RNG meter you do not have yet, how many players would have it
  after your kills ([your drop chances](drop-chances.md)). The tooltip of a slot says it too. Without a pin there is no card. Pins are kept per profile.
- The banner (HUD widget **Collection log banner**, top centre) names the item, its source and
  `filled/size`, and **always ends with the item in its own slot of the log's row** (up to nine slots). **Look of the drop
  card** (`banner_look`, also **New drop** in the setup tour) has four: **Door** (the default: two stone doors slide apart,
  the item stands in the light, flies into its slot, and they shut before the banner goes), **Party** (a large name over
  a dark band without a panel; in both the item builds itself from its own blocks), **Into the
  slot** (only the row, with the rate) and **Plain card** with the whole log's count over the same row (Classic starts with it). Door and Party
  stay at least 4.5 seconds, so that the item gets there. With Reduce motion each of them stands still with everything in its
  place, the door open. Both are an `Element.Reveal`: 232 x 80, drawn by `core.ui.Reveal` from the time since it began,
  and never outside of that box (`RevealTest`).
- Several queue. Nothing shows in a run or boss fight: what fell there comes after it. What still waits at a warp
  comes three seconds after the arrival. An open reward chest shows its drops at once.
- `/sbu log kc <boss> <kills>` sets a kill count, for kills from before the mod was installed
  (a short name such as `revenant`, `f7`, `kuudra`, or words from the full name).
  `/sbu log add <item>` and `/sbu log remove <item>` fill or clear a slot by hand.
  An unknown boss or item is named in the answer and changes nothing.

Settings (`everyday.collection_log.`): `banner` `new` (default), `all` or `off`; `banner_look` `door` (default),
`card` (Classic's), `party`, `slot` or `look` (door or card, by the theme); `seconds` the
banner stays (6); `sound` for a new slot (SoundChoice grammar, default `level_up`, `none` for
silence); `chat` a local line with the details on hover (off). While the banner is on screen, the rare drop
notice, slayer and Ghost lines and the corpse notice stay quiet about the same drop. If you hide the banner
in the HUD editor, they speak as before.

Values and triggers for rules, widgets and later Lucas's quests and achievements:
`collection.filled`, `collection.size`, `collection.view`, `collection.banner`;
`collection.logged` on every drop and `collection.new_slot` on a new slot, with `item`, `item_id`,
`count`, `total`, `source`, `tab`, `filled`, `size`, `log_filled`, `log_size`, `kc`, `first`,
`kills_since_last` and `one_in` when known.

## Where drops come from

The feature reads no chat itself. It listens to the drop triggers that other features fire from
their checked patterns, so every drop pattern stays in one place (rule 14):

| Trigger | Feature | Drops |
| --- | --- | --- |
| `drop.rare` | everyday.chat_alerts (also while its alerts are off) | Every RARE, VERY RARE, CRAZY RARE, INSANE, PRAY TO RNGESUS and PET DROP line |
| `cakes.soul_found` | everyday.cake_counter | A Cake Soul from a slice of cake |
| `slayer.drop` | combat.slayer_profit | Slayer boss drops |
| `fishing.treasure_catch`, `fishing.area_drop` | fishing | Treasure and area drops |
| `garden.pest_drop`, `garden.fever_drop`, `garden.visitor_rare_reward` | garden | Pest, Crop Fever and visitor drops |
| `mining.corpse_valuable` | mining.corpse_profit | Valuable corpse loot |
| `zealots.eye_dropped` | combat | Summoning Eyes |
| `foraging.tree_gift` (field `bonus`), `gifts.reward`, `dragon.loot` | foraging, everyday, combat | Tree Gift bonuses, gift rewards, dragon loot. Only what has a slot: the common rest is no discovery |

The same drop reported by two features inside 1.5 s is logged once.

**Reward chests.** Dungeon and Kuudra chest loot has no chat line. While a reward chest menu is
open, and for 4 s after it closes, an item that arrives in the inventory and has a slot is logged
as that chest's loot. The floor is the Croesus run page that was open before the chest
(`Master Catacombs - Floor VII`), else the run just finished (`dungeon.run_finished`,
`kuudra.run_done`, kept 10 minutes). Both menu titles are in `CollectionPatterns`
(`menu.collection.reward_chest`, `menu.collection.run_page`), OBSERVED against SkyHanni
InstanceChestAPI.kt.

**Unnamed books.** `RARE DROP! Enchanted Book` names no enchant. The book that arrives within 3 s
says which. [Rare drops](everyday.md#full-names) reads its enchantment within a second and names the
drop; without a book the drop is kept as a discovery.
The log keeps the drop tables' id (`SMITE;6`); the game's `ENCHANTMENT_SMITE_6` fills the same slot.

**High Class Archfiend Helmet.** A drop it doubled fills the slot twice, a drop it deleted not at all.
Dyes you find or lootshare are logged from their own announcement.

**Kill counts** come from the kill triggers named in each source: `slayer.boss_slain` (by boss),
`dungeon.boss_defeated` (won runs only, by floor, F and M together), `kuudra.run_done`, `fishing.species_caught`,
`mining.corpse_looted`, `garden.pest_kill`, `diana.creature_dug`, `dragon.down` and
`area_boss.killed`. A drop's kill count is the count when it arrived.

The quest is named with its tier (`Revenant Horror V`), so a slayer's `match` allows one. A sea creature
counts only for the water it belongs to (`species` in the script's output, from our own `sea_creatures.csv`).

**What older versions filed wrong** (found on 2026-12-30 in Marc's log: 9 Revenant Shards under Discovered, 0 kills
after 121 bosses) is put right when the log loads. A discovered drop that has exactly one slot by now moves into it; one
that several bosses share stays, because nobody knows whose it was. Slayer kills are raised once to what the slayer
tracker counted, and catches are counted again from the species tracker. When a drop came among kills nobody counted is
not known: its slot says no kill count, and the count since the last one starts at the repair.

**Shared items** (a Summoning Eye drops from Zealots and from Voidgloom) go to the source the
player is fighting: the current slayer quest (`slayer.boss`), the floor, then the island
(compared through `Islands.id`); then an empty slot before a filled one.

## The catalogue

Each catalogue slot keeps its storage key and an immutable empty row. Publishing a view reuses
those rows for empty slots and reads obtained items from the current profile. A drop's normalized
name keys also serve duplicate detection, slot lookup and discovery. No profile counts or times
are stored in the shared catalogue.

`features/everyday/src/main/resources/skyblockultimate/collection_log.json`: 8 tabs (Slayers,
Dungeons, Kuudra, Fishing, Mining, Farming, Combat, Misc), 39 sources, 554 slots, each with the
SkyBlock id, the name and the drop chance where known.

It is built by `python3 -I tools/collection/build_catalog.py <NotEnoughUpdates-REPO checkout>`.
The drop tables (which mob drops what, and how often) come from
[NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO), MIT License,
Copyright (c) 2020 Moulberry; the notice is kept in the JSON. Which sources exist, their grouping,
kill counts and places are ours (`GROUPS` in the script). Drops at 5 % or more and compacted
materials are left out, and so are Attribute Shards without a rate, which are caught in a hunt and not dropped; the log is for rare drops, and Discovered still records the rest. Kuudra's
chest loot is not in those tables, so its source is a short hand list of names checked against
the repo's item names. Rerun the script when the repo gains a drop table, and update the size in
`CollectionLogTest`.

Each profile's log is JSON in the `collection_log` tracker label `log` (per-profile file,
crash-safe saving). A damaged label is kept as `log.damaged` and a fresh log starts.

## Better than

None of SkyHanni, Skyblocker or SBO has a collection log; they track drops per activity
(slayer profit, Diana, Croesus). Against Rare Drops Tracker, ours:

- logs every drop, not only catalogued ones (Discovered), so nothing is lost while the
  catalogue catches up;
- shows the drop rate and how lucky each first drop was, from the NEU drop chances;
- reuses our checked drop patterns and kill triggers instead of its own chat parsing, and
  credits reward-chest loot only when the item really arrives;
- fires triggers that rules, widgets and the future quests and achievements can use;
- searches every slot from the command line or the screen, follows the live log while open,
  and draws in the blocky overhaul look with the open slide, staggered cells and the queueing
  banner.

Still behind: no manual "pin a target" HUD tracker yet, and no import of Rare Drops Tracker's
saved logs (its file format would need a recording).

## Not verified yet

Everything depends on live text read by the features above. The playtest step
`collection-log` (`/sbu playtest`) checks a slayer drop, a reward chest and the screen. Unknown
until then: whether an item claimed from a reward chest reaches `ItemGained` within 4 s, and
whether a pet drop's rarity can be told apart (today an Epic and a Legendary pet of the same kind
fill the first empty one).
