# Game text audit, 2026-12-24

Rule 14 check of every piece of game text added or changed since the [audit of 2026-12-21](../../2026-12-21/README.md):
about 1,100 patterns, the text compared without a pattern, 57 data tables, island scopes, sounds and commands. 18 areas,
one report each beside this page. Proof was, in this order: Marc's recordings of 2026-12-14 and 2026-12-17 (private,
never committed), then a reference mod that reads the same text live. Nothing here was checked in the live game.

## Would have been dead or wrong live, most players first

| What | Why | Report |
| --- | --- | --- |
| Mana cost of a held item read as 0 | The live line ends with a private-use icon | [api1](api1.md) |
| Favourite pets not recognised in the Pets menu, Exp Share and item level | The live name starts with a star | [api1](api1.md), [items2](items2.md) |
| Slayer bosses never counted as bosses (card, health, Voidgloom, Blaze and Revenant guides) | Live tags have no skull | [engine](engine.md) |
| Slayer RNG meter, slayer level and tiers not read from the menus | The numbers are on the next line | [combat2](combat2.md) |
| No price for renamed enchantment books, books by name and seven shards | The game kept the old ids | [data](data.md) |
| Warps to Lotus Atoll, Torrhus and others unknown | Missing in our lists, present in the live menu | [scopes](scopes.md), [world2](world2.md) |
| Protector, Broodmother and dragon never read from the tab list | They are lines under `Area:`, not widgets | [combat1](combat1.md) |
| Stats and Guide menus taken for Bazaar products | The title pattern was too wide | [engine](engine.md) |
| Empty Croesus runs never cleared, unopened Kuudra runs not counted | Capital letter; no status line at all | [dungeons2](dungeons2.md) |
| Carnival prompts without keys | Each choice is on its own line | [everyday2](everyday2.md) |
| Mining weight had no XP with Mining maxed | A maxed skill shows only the total | [minefish](minefish.md) |

What could not be proven, most players first, with a walk to settle it: [unproven texts](../../../unproven-text.md).

## Second round (2026-12-25)

12 more passes over the joined result (`r2-*.md`): Marc's recordings replayed through all features, a review of every
fix, SkyHanni 9.8.0 for the sidebar, what the reference mods changed since October, and patterns older than the last
audit. The review found no wrong fix. Newly found, dead or wrong live, most players first:

| What | Why | Report |
| --- | --- | --- |
| "God Potion Off" while one was running | The tab footer says it in words | [replay2](r2-replay2.md), [replay1](r2-replay1.md) |
| Chat lines of Crimson Isle faction members not seen as player chat | Their badge follows the name | [old1](r2-old1.md), [mutate](r2-mutate.md) |
| Your own slayer miniboss never announced | The live line has no "SLAYER" | [replay2](r2-replay2.md) |
| Collection tier numbers missing, Crafted Minions wrong, Bits per cookie 20 % low, Fairy Souls guide half read | Tests used made-up pages | [replay1](r2-replay1.md), [replay2](r2-replay2.md) |
| Slayer progress lost, objective lost with four of eight arrows, server not read in dungeons | The sidebar cuts long lines and adds words | [board](r2-board.md) |
| Pages of starred backpacks unknown | The star is part of the title | [drift1](r2-drift1.md) |
| Power Stone tiers, labels of Bazaar books | Arabic levels, other words | [old2](r2-old2.md) |
| Mining ticks of 7 gemstones | Strengths from before patch 0.27.3 | [drift2](r2-drift2.md) |
| Raw ids of shards and books in the recipe viewers | Old ids, new names | [platform](r2-platform.md) |

## Third round (2026-12-25)

What only shows with real server data: a replay with menus cut in half ([live](r3-live.md)) and the output of 42 features
put beside the recorded page by hand ([compare](r3-compare.md)).

| What | Why |
| --- | --- |
| Seven menu cards could miss half of a page (Museum, Gifts, Garden shops, Hoppity's Collection, both weights, Greenhouse) | In 67 of 1,197 recorded menus the items came over two ticks. Capture now waits for the whole menu (`MenuArrival`) |
| 35 rows for one God Potion | `/effects` lists each of its effects |
| "No Bits left to earn" at every start | The first reading counted as news |
| A stack taken from an open sack subtracted twice | The chat summary came six seconds later |
| Next special mayor one year early | The election of a year decides the next one |
| "Salvage: safe" on dungeon accessories and the Dungeonbreaker, a class icon priced as a Water Bottle | They share a lore line or an id |

The seven features that landed the same night (PR 1428) got the same check ([garden and everyday](r4-a.md), [mining and fishing](r4-b.md)): the zoo pet
shortly before a zoo, "Not Unlocked!" on a new Garden and a friend's Vanquisher were wrong.

24 features that read a menu we have no recording of stay unchecked against a real page: listed in [compare](r3-compare.md).

What nobody could prove is in one ranked list for a live playtest: [unproven-text.md](../../../unproven-text.md).

## Fifth round (2026-12-25)

The features that landed the same night, issue #1445. Dungeons (PR 1433): [bosses, puzzles, terminals](r5-dun1.md),
[map, score, rooms](r5-dun2.md), [loot, Kuudra, next floor](r5-dun3.md). No recording holds a dungeon run, so the proof
is Odin, Skyblocker and SkyHanni. Wrong live: the next floor's XP was not read from the Dungeoneering menu, and level 0
stayed unknown. Both fixed.

The third batch of features (PR 1441): [bank and chat](r5-par1.md), [fishing and Kuudra mana](r5-par2.md),
[events, Diana, rabbits](r5-par3.md), [pets, minions, Greenhouse](r5-par4.md), [Bingo, Derpy, gifts](r5-bat1.md),
[slayer and Rift](r5-bat2.md), [mining and trackers](r5-bat3.md). Wrong live, most players first: a notice that Derpy closes the Auction House (he now takes four times the
taxes), Bingo goals with a tier, George's page counter in the title, an empty RNG Meter, the Demonlord's circled letters,
two old item ids. Some examples held amounts from our recordings; they are made up now.

Rounds 12 and 13 of the rival gaps (PR 1443): [garden, foraging, mining](r5-riv1.md), [items](r5-riv2.md),
[everyday and chat](r5-riv3.md), [combat, fishing, world](r5-riv4.md). Wrong live, most players first: the filter for
Bazaar order lines missed the `[Bazaar] ` in front, "This menu has been throttled!" stayed in chat, `/warp safari` was on
the wrong island, pest and Bal shards had no price, and another player's Personal Vault counted as your own.

## Sixth round (2026-12-25)

[Dungeons](r6-dun.md) (PRs 1450, 1459, 1473), the batch of PR 1469 ([combat to foraging](r6-fight.md),
[items to world](r6-items.md), [everyday and engine](r6-every.md)) and rounds 14 and 15 of the rival gaps (PR 1476:
[combat to mining](r7-rvc.md), [items and everyday](r7-rvi.md), [garden, world, engine](r7-rvw.md)). Wrong live, most
players first: Bazaar group lists such as "Mining ➜ Coal" counted as the product's own page, gemstones were missed by pins
and the order guard, some warp keys left a cocooned rare mob without asking, the "no spade particles" hint came beside a known
burrow, Maxor's crystals are announced in a subtitle and not in chat, and `tab:` tasks never read a section's header.
Not compared again, because the mods are not in `sources/`: the Kuudra and Ichor Pool texts from Athen and IQ, and
`contacts.tsv`.

The looks branch (PR 1479) and the fixes in PRs 1480 and 1483 had no wrong game text. The new rule that tells a Bazaar page
from other "X ➜ Y" menus was replayed over our recordings: each Bazaar page there keeps its type, and none of the Stats,
Tasks and Bestiary pages takes it. Two playtest checks still quoted old words of our own cards (Fossil, Rare crops); corrected.

## Lessons

- A menu can arrive over two ticks. Ask `MenuChanged.contentsArrived()`, which capture now holds back until it is whole.
- SkyHanni removed `ScoreboardPattern.kt` after 9.8.0. Check sidebar text against the tag `9.8.0`, not the newest version.
- Lore keeps the icons Hypixel puts behind numbers. A whole-line pattern for lore needs them optional.
- A menu often splits a label and its value over two lines. Test with a recorded page, not a made-up one.
- The sidebar cuts long lines anywhere. Read what is left of a word, too.
- Replay the recordings through a new feature before calling it done. It found faults that careful reading had missed.
- An example nobody can find in a recording or a reference mod is a guess, whatever its label says.
