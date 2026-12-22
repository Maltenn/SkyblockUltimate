# Fishing, Foraging and Hunting

> **Out of date in places (organizer, 2026-12-22):** the fishing part of this file is a Fandom snapshot from 2026-12-14 that mostly predates 0.25 (2026-05-26) and 0.28 (2026-12-08). Read these from [guides/fishing.md](guides/fishing.md) instead: rod stats and Lily Pad tiers (Champions VI, Legends VIII), rod parts and Roddy's removal cost by rarity, baits (Dark and Light Bait are now Epic and Legendary Bait; bait is used only on a successful catch since 0.24.2), sea creature pools, HP and XP, the 15% roll for hotspot, shark and spooky creatures (no weight multipliers any more), and speed caps by island. Fishing levels give Fishing Speed and sea creature damage, not Treasure Chance. The Lotus Atoll with its Trophy Frogs (0.25) and Torrhus Canyon (0.27) are live. The personal sea creature cap and whether trophy fish roll before sea creatures are disputed between the wikis. The guide wins where the two differ.

> Sources: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Fishing, Fishing Speed, Fishing Rods, Rod Parts, Fishing Bait (+ /UI/Guide), Sea Creatures (+ /List/Water, /List/Lava, /UI/Guide), Trophy Fish, Trophy Fish Chance, Odger (+ /UI), Hotspot, Backwater Bayou, Hattie, Junker Joel, Roddy, Moby, Fishing Festival, Double Hook Chance, Charm, Foraging, Foraging Fortune, Foraging/Skill UI, Galatea, Moonglade Marsh, Sweep, Heart of the Forest (+ /UI, /List), Token of the Forest, Forest Whispers, Tree Gifts (+ /List), Agatha, Starlyn Contest, Swoop, Hina (+ /UI), Axes, Fig Log, Moonglade Beacon, Forest Essence shop, Hunting, Hunting/Skill UI, Hunting/Leveling Rewards, Hunting Box (+ /UI), Attributes (+ /UI, /List/*), Attribute Fusion (+ /UI), Attribute Transfer/UI, Lassos, Fishing Nets, Black Holes, Huntraps, Huntaxes, Hunting Toolkit, Salts, David Hunterborough, Kysha, Hunter Fortune.

Reading notes: wikitext stat templates lose some numbers in the snapshot (for example many attribute "per level" values show as X). Where two wiki pages disagree this is flagged. The Fishing/Foraging/Hunting content changed heavily in 2025 (0.22 "Backwater Bayou" on 2025-03-12, 0.23 "Galatea/Hunting" on 2025-06-05), and again in 2026 (Hotspots in Jerry's Workshop 2026-03-23, Abiphone contacts 2026-03-23).

## Overview

- **Fishing** (skill, max level 50): cast a rod into water or lava. After a wait the bobber is hooked; reeling in gives an item (fish, treasure, junk) or a **sea creature** you must kill for loot and Fishing XP. Treasure rolls are "GOOD CATCH / GREAT CATCH / OUTSTANDING CATCH". Lava fishing (Crimson Isle, Crystal Hollows lava) unlocks **Trophy Fishing**. Since 0.22 (2025-03-12) rods have three **rod parts** (hook, line, sinker) applied at Roddy in the **Backwater Bayou**, the first dedicated fishing island, which also introduced **Hotspots** and Junk fishing.
- **Foraging** (skill, base cap 50, up to 54 via collections and Agatha in this snapshot; 57 per the Minecraft Wiki now, see guides/skills.md): chop trees for XP and logs. The 2025 rework moved the endgame to **Galatea / Moonglade Marsh** (the only released Galatea island in this snapshot; Torrhus Canyon came out with 0.27 on 2026-08-04, Lunarise is announced): Fig and Mangrove trees, the **Sweep** stat (logs per swing), the tree-cutting "style" order, **Tree Gifts**, **Forest Whispers**, **Heart of the Forest** (skill tree), daily **Starlyn Contests** run by **Agatha**, and **Hina's chapters**.
- **Hunting** (skill, max level 50, wiki calls it "THE BEST skill"): capture **Attribute Shards** from creatures (forest, water, combat categories) with lassos, fishing nets, huntaxes + pocket black holes, salts and huntraps. Shards are stored in the **Hunting Box**, then **syphoned** to level an **Attribute** (I to X) that gives a permanent passive stat, or **fused** at the Fusion Machine into new shards. Hunting replaced the old item-bound "attributes" (revamped 2025-06-05).

## Mechanics

### Fishing skill and stats

| Topic | Details |
| --- | --- |
| Level rewards | Each level: Treasure Hunter (Treasure Chance +0.1 per level, to +5 at 50), +2 to +4 Health, coins, SkyBlock XP. Cumulative at 25: +2.5 TC, 67 HP, 30,475 coins, 200 SB XP. At 50: +5 TC, 192 HP, 1,406,475 coins, 700 SB XP. All fishing content unlocked by level 45 (35 excluding Crimson Isle). |
| Coin treasure | Max coins = BaseMax x (1 + FishingLevel / M), M = 2.5 water, 5 lava. Base coin yield 1,000-21,000 water, 500-10,500 lava (community test). |
| Fishing Speed (symbol ☂) | Cap 300 (350 on the Crimson Isle). Wait ticks = BaseTicks - (FS / Cap) x BaseTicks, BaseTicks random between 200 and (400 - 200 x Lure reduction), 20 ticks/s. FS at/over cap gives 0 ticks. After the fish approaches, a random 1-4 s countdown (not affected by FS) remains before it can be reeled; Quick Bite cuts it up to 25%, Flash can skip it (higher with Mythic Flying Fish Pet). |
| Sea Creature Chance (α, SCC) | The chance a catch is a sea creature. Lower on a Private Island. |
| Double Hook Chance (⚓, DHC) | Chance to catch two sea creatures at once. Sources: Marina's Double Trouble perk, Giant Fishing Rod (+10%), Titan Line (+2), Hotspot (+2), Attributes (Loch Hook from Nessie shard on foraging islands, Crimson Hook from Lord Jawbus shard on combat islands, Bayou Biter from Titanoboa shard in the Bayou; +0.5 to 5 each), Burnt Texts pet item (+5 but -50 FS). Older Fishing page text still says "Giant Fishing Rod 50%": the stat page says +10%. |
| Trophy Fish Chance (♔) | Multiplier: final = base x (1 + TFC/100), cap 150 (2.5x). |
| Treasure | Base split of treasure rolls: GOOD CATCH 89%, GREAT CATCH 10%, OUTSTANDING CATCH 1% (Blessed Bait, Blessing enchant, Rare+ Hermit Crab pet raise the upper two). In some places a 25% chance rolls from a pond-unique loot pool. |
| Junk | A Junk Sinker replaces all treasures with Junk (Rusty Coin, Busted Belt Buckle, Old Leather Boot, Moby-Duck), traded to Junker Joel. |
| Misc rules | Baits are consumed on every cast (refunded if the cast is cancelled; bait is taken automatically from inventory or Fishing Bag). Sea creatures take 2x damage from fishing rods/weapons, can only be hurt by arrows from the Prismarine Bow. Kills on Private Island give no Fishing XP. Combat XP buffs apply to sea creature XP. Runic sea creatures 50% Wake Rune. Aug 2025: no need to move the camera occasionally any more. |

### Sea creature spawning

- Location is decided by the **bobber block**, not the player.
- **Caps**: 60 per server (30 on Galatea, wiki marks that "confirm"); personal cap 20 in the Crystal Hollows and 5 on the Crimson Isle. When capped you only catch items. Magma Slug (its split children) and Water Hydra count once. Sea creatures despawn after 6 minutes or if the owner leaves the server (Baby Magma Slug excepted).
- **Weight system**: catch rate = weight / sum of weights of all available creatures (Plhlegblast is separate: flat chance). Multipliers (multiplicative): Whale/Light/Dark Bait 1.25x (only creatures with base weight < 400; Light by day, Dark by night), Shark Bait 1.2x (festival), Spooky Bait 1.15x, Hotspot Bait 1.5x, Phantom Hook 2x (spooky), Hotspot Hook 2x, Common Hook 1.25x (Common rarity), Shark Scale Armor 1.25x (festival), Squid Hat 2x (Squid, Night Squid, Plhlegblast), Megalodon Pet 1.2x, Mythic Hermit Crab 1.2x-1.5x (hotspot), Bat Pet 1.25x (spooky), Tracking stat (Legendary/Mythic), Doug perks Shark Sonar V / Spooky Hook V 1.1x, Drake Piper I 1.1x (Reindrake).
- Players deal only 1% to legendary sea creatures belonging to others for the first 5 s.
- Fishing Festival timing: when Marina is mayor, 3 SkyBlock days (1 real hour) every 28 days (9h20m real); Foxy bonus festival 22nd-24th Late Summer.

### Fishing rods

| Rod | FS | SCC | Notes | Level | Source |
| --- | --- | --- | --- | --- | --- |
| Challenging Rod | +75 | +2% | Prismarine/Sponge/Speedster/Ice/Chum etc. rods were converted into rod parts or this rod | 10 | craft |
| Rod of Champions | +90 | +4% | 1 gem slot | 15 | Lily Pad VII |
| Winter Rod | +75 | - | +5 SCC in Jerry's Workshop | 10 | Sherry |
| Rod of Legends | +105 | +6% | | 20 | Lily Pad IX |
| Rod of the Sea | +110 | +7% | | 24 | craft |
| Giant Fishing Rod | +20 | - | DHC +10% | - | Shen's Auction |
| Starter Lava Rod | +8 | - | | 10 | Odger |
| Magma Rod | +40 | +6% | TFC +10% | 27 | Magmafish IV |
| Inferno Rod | +60 | +10% | TFC +15% | 30 | Magmafish VIII |
| Hellfire Rod | +180 | +14% | TFC +20% | 35 | Magmafish XII |
| Topaz Rod | +50 | +2 | The Forge | - | |
| Bingo Lava Rod | +100 | +15% | TFC +10% | - | Bingo |
| Dirt Rod | +15 | - | fishes on dirt (gimmick) | - | Shen's Auction |

The Trophy Fish Chance page gives the newer TFC numbers per rod (Starter Lava +5, Magma +15, Inferno +20, with per-star bonuses); the Fishing page text (10/15/20%) is the older wording. Best progression listed by the wiki: Challenging (10) -> Champions (15) -> Legends (20) -> Sea (24+); lava Magma (27) -> Inferno (30) -> Hellfire (35+).

### Rod parts (three per rod, applied at Roddy, removal costs 50,000 coins)

- **Hooks**: Common Hook (L5, +25% Common sea creatures), Hotspot Hook (L20, +100% hotspot creatures), Phantom Hook (L21, +100% spooky creatures, 1% drop from Phantom Fisher), Treasure Hook (L25, only items and treasure; Junker Joel).
- **Lines**: Speedy Line (L5, +10 FS), Shredded Line (L20, +250 damage +50 ferocity; dropped by Grim Reaper 1% per Rod Parts page, Loch Emperor 2% per Fishing page, pages disagree), Titan Line (L35, +2 DHC, craftable).
- **Sinkers**: Junk Sinker (L5, +10 TC in Bayou, treasure becomes junk), Prismarine Sinker, Sponge Sinker, Chum Sinker (Moby), Festive Sinker (5% gifts; Sherry), Icy Sinker (materialises ice; drop of Frozen Steve; older text said +200% winter creatures), Stingy Sinker (10% no bait use), Hotspot Sinker (L20, doubles hotspot bonuses). Prismarine Sinker also gives Prismarine drops anywhere.

### Baits (consumed per cast)

Minnow +25 FS, Fish +45 FS, Spooky +25 FS and +15% spooky, Carrot (Carrot King), Spiked +6 SCC, Dark/Light (rare creatures at night/day), Blessed (+15% double items), Ice (+20% winter creatures), Frozen (+35%, Glacial Cave treasure), Shark (+20% festival sharks), Hot (+5 TFC), Corrupted (-50% FS, lures Obfuscated 1), Worm (+60 FS, Crystal Hollows, only worms), Glowy Chum (+25 FS, +3 SCC, +2 chums; Moby), Whale (+30 FS, +10% double drops, rare creatures; crafted from Fish+Light+Dark+Blessed), Golden (+4 TC, Seal's Treat Bag), Treasure (+10 FS +2 TC; Junker Joel), Hotspot Bait (hotspot creatures x1.5), Wooden Bait (next GOOD CATCH hooks a Rare Fishing Shard; Rosemary, 100 Forest Essence). Obfuscated 1/2/3 also act as bait for the next Obfuscated. Bait Guide menu: `/bait`.

### Fishing gear highlights

Armor progression by Fishing level (SCC per piece): Angler 1%, Salmon (13) 1.5%, Sponge (17) 1.8%, Diver's (20) 2%, Shark Scale (24) 2.5%, Slug Boots (27) / Moogma Leggings (28) / Flaming Chestplate (33) / Taurus Helmet (35) 3% each with -5% damage taken and 1.1x damage dealt vs lava sea creatures, Thunder Armor (36) 4%, Magma Lord Armor (45) 4.5%. Hunter Armor (Odger rewards) gives TFC +5/+10/+20/+30; Odger's Teeth give SCC +0.5/1/1.5/2% and TFC +1/2/3/4%. Bait Ring 5% and Spiked Atrocity 10% bait save; Fish Affinity Talisman +10 FS. Pets: Dolphin, Flying Fish, Ammonite, Squid, Megalodon. Bronze Hunter armor set bonus "Peace Treaty" (mutual immunity with sea creatures, you cannot catch them): can be used to avoid creature fights.

### Fishing locations (hub coordinates x, y, z)

Fairy Pond 116,65,135 (Sea Witch fairy armor, 5%); Fishing Outpost 152,68,47 (clay); Mountain Lake -69,68,26 (Carnival when Foxy has Chivalrous Carnival); Oasis (Mushroom Desert, Oasis Sheep/Rabbit); Private Island (lower chance, no XP; Fishing Crystal gives prismarine); The Park lake -292,84,-41 (Squid Pet; rain from Vanessa 5k coins/min makes Night Squids available without Dark Bait); Jerry Pond in Jerry's Workshop (late winter only, winter creatures); Treasure Hoarder's Cave / Upper Mines lake (Treasurite); Crystal Hollows (Magma Fields, Goblin Holdout, Mithril Deposits/Precursor Remnants/Jungle, Fairy Grotto holds fishing fairy souls: 5 fairy souls are fishing-only); Crimson Isle lava; Murkwater Shallows/Depths on Galatea; Backwater Bayou (via Ship at the Fishing Outpost; 5 fairy souls).

### Backwater Bayou (added 2025-03-12)

NPCs: **Junker Joel** (6.5,72,4.5; gives Junk Sinker, trades Junk), **Roddy** (21.5,78,-23.5; applies rod parts, Abiphone contact needs Torn Cloth), **Hattie** (17,71,14; explains hotspots). Exclusive sea creatures: Trash Gobbler, Dumpster Diver, Banshee, Bayou Sludge, Alligator, Titanoboa (see table). Travel scroll to the Bayou exists. Moby (Glowing Mushroom Cave at 206,43,-500) teaches "reverse chumming": sea creatures drop Chum, collected in an Empty Chum Bucket.

### Hotspots

Temporary particle rings over water or lava while you fish inside. After talking to Hattie they spawn in the Backwater Bayou (2 at a time), Hub (2), Spider's Den (1), Jerry's Workshop (2, added 2026-03-23, wiki marks unsure) and Crimson Isle (3). Last roughly 2 minutes (wiki "confirm"). One buff each: +15 FS, +5 SCC, +2 DHC, +5 TFC or +1 TC (doubled by Hotspot Sinker). They also unlock special creatures (table below). Combined Hotspot Bait x Hotspot Hook x Mythic Hermit Crab = 3.6x weight.

### Sea creatures

Format: name (level, rarity, HP, fishing level, base weight). Rarity c/u/r/e/l/m = common...mythic. Exact chat message in quotes.

**Water, anywhere**
| Creature | Lv, rarity, HP | FL | Wt | Chat message |
| --- | --- | --- | --- | --- |
| Squid | 1 c, 50 | 1 | 1,200 | "A Squid appeared." |
| Sea Walker | 4 c, 100 | 1 | 800 | "You caught a Sea Walker." |
| Night Squid | 6 c, 4,000 | 3 (night or Park rain; Dark Bait listed) | 1,100 | "Pitch Darkness reveals a Night Squid." |
| Sea Guardian | 10 c, 5,000 | 5 | 600 | "You stumbled upon a Sea Guardian." |
| Sea Witch | 15 u, 6,000 | 7 | 700 | "It looks like you've disrupted the Sea Witch's brewing session. Watch out, she's furious!" |
| Sea Archer | 15 u, 7,000 | 9 | 550 | "You reeled in a Sea Archer." |
| Rider of the Deep | 20 u, 20,000 | 11 | 400 | "The Rider of the Deep has emerged." |
| Catfish | 23 r, 26,000 | 13 | 250 | "Huh? A Catfish!" |
| Carrot King | 25 r, 32,000 | 14 (Carrot Bait) | 300 | "Is this even a fish? It's the Carrot King!" |
| Agarimoo | 35 r, 55,000 | 15 (Empty Chumcap Bucket) | 950 | "Your Chumcap Bucket trembles, it's an Agarimoo." |
| Sea Leech | 30 r, 60,000 | 16 | 160 | "Gross! A Sea Leech!" |
| Guardian Defender | 45 e, 76,000 | 17 | 130 | "You've discovered a Guardian Defender of the sea." |
| Deep Sea Protector | 60 e, 150,000 | 18 | 88 | "You have awoken the Deep Sea Protector, prepare for a battle!" |
| Water Hydra | 100 l, 500,000 | 19 | 18 | "The Water Hydra has come to test your Strength." |

(Sea Creature Guide also lists Mithril Grubber, Abandoned Quarry, Lv15 uncommon, and Monster of the Deep; not tabulated on the list page.)

**Oasis** (FL 10, uncommon L10, 6,000 HP): Oasis Rabbit w300 "An Oasis Rabbit appears from the water"; Oasis Sheep w700 "An Oasis Sheep appears from the water" (message for sheep not shown).
**Crystal Hollows water**: Water Worm (Lv20 r, 50k HP, FL15, Goblin Holdout) "A Water Worm surfaces!"; Poisoned Water Worm (Lv25 r, 75k, FL17, Goblin Holdout) "A Poisoned Water Worm surfaces!"; Abyssal Miner (Lv150 l, 2M HP, FL24, Mithril Deposits/Precursor Remnants/Jungle, w90; chat line not shown).
**Spooky (Spooky Festival, also whenever Fear Mongerer is in the hub)**: Scarecrow (9 c, 4.5k, FL9, w1000) "Phew! It's only a scarecrow."; Nightmare (24 r, 35k, FL14) "You hear trotting from beneath the waves, you caught a Nightmare"; Werewolf (50 e, 50k, FL17) "It must be a full moon, it's a Werewolf!"; Phantom Fisher (160 l, 1M, FL21) "The spirit of a long lost Phantom Fisher has come to haunt you."; Grim Reaper (190 l, 3M, FL26, w25) "This can't be! The manifestation of death himself!"
**Winter (Jerry's Workshop / Jerry Pond, late winter)**: Frozen Steve (7 c, FL1) "Frozen Steve fell into the pond long ago, never to resurface... until now!"; Frosty (13 c, FL1) "Its a Snowman! It looks harmless."; Grinch (21 r, FL13) "The Grinch stole Jerry's Gifts...get them back!"; Nutcracker (50 e, 4M HP, FL28) "You found a forgotten Nutcracker laying beneath the ice."; Yeti (175 l, 2M, FL25, w100) "What is this creature!?"; Reindrake (100 m, FL35, w25) "A Reindrake forms from the depths."
**Fishing Festival**: Nurse Shark (6 c, 2.5k, FL5) "A tiny fin emerges from the water, you've caught a Nurse Shark..."; Blue Shark (20 r, 25k, FL10) "You spot a fin as blue as the water it came from, it's a Blue Shark."; Tiger Shark (50 e, 250k, FL18) "A striped beast bounds from the depths, the wild Tiger Shark!"; Great White Shark (180 l, 1.5M, FL24) "Hide no longer, a Great White Shark has tracked your scent and thirsts for your blood!" Drops: Shark Fins, Shark Teeth, Carnival Ticket, Megalodon Pet (Tiger epic, Great White legendary).
**Backwater Bayou**: Trash Gobbler (8 c, 2k, FL5, w750) "The Trash Gobbler is hungry for you!"; Dumpster Diver (15 u, FL5) "A Dumpster Diver has emerged from the swamp!"; Banshee (10 r, 17.5k, FL10) "The desolate wail of a Banshee breaks the silence."; Bayou Sludge (25 e, 20k, FL15) "A swampy mass of slime emerges, the Bayou Sludge!"; Alligator (120 l, 600k, FL20, w50) "A long snout breaks the surface of the water. It's an Alligator!"; Titanoboa (240 m, 45M HP, FL30, w10; message not shown; shard gives Bayou Biter).
**Hotspot water**: Frog Man (10 c, FL5, w1000) "Is it a frog? Is it a man? Well, yes, sorta, IT'S FROG MAN!!!!!!"; Snapping Turtle (30 r, FL10, w250) "A Snapping Turtle is coming your way, and it's ANGRY!"; Blue Ringed Octopus (275 l, 4M, FL35, w25) "A garish set of tentacles arise. It's a Blue Ringed Octopus!"; Wiki Tiki (400 m, 75M HP, FL40, w5).
**Galatea (Moonglade Marsh)**: Stridersurfer (21 r, 20k, FL17, w5000) "You caught a Stridersurfer."; Bogged (10 c, FL5, w5000) "You've hooked a Bogged!"; Wetwing (18 u, FL7) "Look! A Wetwing emerges!"; Tadgang (8 r, FL9, w1500) "A gang of Liltads!"; Ent (14 e, 25k, FL12, w500) "You've hooked an Ent, as ancient as the forest itself."; The Loch Emperor (150 l, 800k, FL20, w100) "The Loch Emperor arises from the depths."; Nessie (302 m, 2M HP, FL25, w25; message not shown; Nessie Shard gives Loch Hook). Wiki says fixed drops list for Galatea is incomplete.

**Crystal Hollows lava**: Flaming Worm (50 r, 100k, FL19, Precursor Remnants) "A Flaming Worm surfaces from the depths!"; Lava Blaze (100 e, 400k, FL20, Magma Fields) "A Lava Blaze has surfaced from the depths!"; Lava Pigman (100 e, 450k, FL22, Magma Fields) "A Lava Pigman arose from the depths!"
**Crimson Isle lava** (all FL27+; weight, message):
| Creature | Lv, rarity, HP | FL | Wt | Chat message |
| --- | --- | --- | --- | --- |
| Magma Slug | 200 u, 500k | 27 | 1,600 | "From Beneath the lava appears a Magma Slug." |
| Moogma | 210 u, 750k | 28 | 1,200 | "You hear a faint Moo from the lava... A Moogma appears." |
| Lava Leech | 220 r, 1M | 30 | 600 | "A small but fearsome Lava Leech emerges." |
| Pyroclastic Worm | 240 r, 1.2M | 31 | 400 | "You feel the heat radiating as a Pyroclastic Worm surfaces." |
| Lava Flame | 230 r, 1M | 33 | 360 | "A Lava Flame flies out from beneath the lava." |
| Fire Eel | 240 r, 2M | 34 | 280 | "A Fire Eel slithers out from the depths." |
| Taurus | 250 e, 3M | 35 | 160 | "Taurus and his steed emerge." |
| Plhlegblast | 300 m, 500M | 36, Plhlegblast Pool | 0.1% replace (0.2% Squid Hat) | "WOAH! A Plhlegblast appeared." |
| Thunder | 400 m, 35M | 36 + Novice Trophy Fisher | 40 | "You hear a massive rumble as Thunder emerges." (red, bold) |
| Lord Jawbus | 600 m, 100M | 45 + Adept Trophy Fisher | 8 | "You have angered a legendary creature..." then "Lord Jawbus has arrived" |
Lava hotspot: Fried Chicken (30 c, FL14) "Smells of burning. Must be a Fried Chicken."; Fireproof Witch (75 r, FL16) "Trouble's brewing, it's a Fireproof Witch!."; Fiery Scuttler (475 l, 4M, FL37, w25) "A Fiery Scuttler inconspicuously waddles up to you, friends in tow."; Ragnarok (666 m, 125M, FL47, w5) "The sky darkens and the air thickens. The end times are upon us: Ragnarok is here."
Notable loot: Thunder 2% Attribute Shard (Thunder Shard), Lord Jawbus 2% Attribute Shard plus Magma Lord Fragment, Bobbin' Scriptures 4%, Radioactive Vial 0.5%; Fiery Scuttler Scuttler Shell 0.1%; Ragnarok Chain of the End Times 2.5%, Brimstone Handle 2%. Lava creatures give Magmafish and Carmine Dye (1/2.5m-1/50k).

Sea creature XP (Fishing): Squid 75, Sea Walker 150, Night Squid 270, Sea Guardian 250, Water Hydra high; Crimson ones 730 (Magma Slug) up to 12,000 (Thunder) and 40,000 (Lord Jawbus). Squid/Sea Walker are Zombie-slayer relevant (Sea Walker, Monster of the Deep, Water Hydra count for Zombie Slayer; Lava Flame counts for Blaze Slayer).

### Trophy Fishing (Crimson Isle lava)

- 18 trophy fish; each has Bronze, Silver, Gold, Diamond. Rolling: every fish whose requirement you meet is rolled (rarest first, alphabetical ties); if none hits, normal sea creature/loot is rolled. Tier roll after choosing a fish: Diamond 0.2%, then Gold 2%, then Silver 25%, else Bronze (effective 0.2 / 1.996 / 24.451 / 73.353%). Charm enchant (2-10% per level, needs Enchanting 25; Charm I from Pyroclastic Worm 1%) scales the top three tiers (+10% at V). Midas Lure and Radiant Fisher perks (Odger shop/Perk) give +2-20% for Gold/Diamond.
- Pity: the 100th catch of a fish guarantees Gold, the 600th guarantees Diamond, if that tier was never caught (Diamond pity was 1,000 until 2024-11-24).
- Gold and Diamond catches give 15 and 30 Bits (times Bits multiplier). Catching all four tiers of a fish gives SkyBlock XP.
- Sources of TFC: Hot Bait +5, Hunter Armor (+5/+10/+20/+30 by Odger tier), rods, Odger's Teeth, Epic Kuudra Pet, Trophy Hunter attribute, Charm enchant, hotspots.

| Fish | Rarity | Requirement | Base chance |
| --- | --- | --- | --- |
| Blobfish | c | none | 25% |
| Sulphur Skitter | c | player within 4 blocks of Sulphur Ore | 30% |
| Steaming-Hot Flounder | c | bobber within 2 blocks of a Geyser (white particles) in Blazing Volcano | 20% |
| Gusher | c | 7-16 minutes after a Volcano eruption | 20% |
| Obfuscated 1 | c | Corrupted Bait, also drops from corrupted creatures | 25% |
| Slugfish | u | 20 s between cast and reel (10 s with Slug Pet) | 15% |
| Flyfish | u | bobber in Blazing Volcano, at least 8 blocks below the player | 8% |
| Obfuscated 2 | u | use Obfuscated 1 as bait | 20% |
| Lavahorse | r | none | 4% |
| Mana Ray | r | Mana at least 1,200 | Mana/1000 (1.2% at 1,200) |
| Vanille | r | Starter Lava Rod with no enchantments (rod parts, reforges, gems, Wet Books allowed) | 8% |
| Volcanic Stonefish | r | bobber in Blazing Volcano | 3% |
| Obfuscated 3 | r | use Obfuscated 2 as bait | 10% |
| Karate Fish | e | bobber in the Dojo | 2% |
| Moldfin | e | bobber in Mystic Marsh or Scarleton | 2% |
| Skeleton Fish | e | bobber in Burning Desert or Dragontail | 2% |
| Soul Fish | e | bobber in Stronghold | 2% |
| Golden Fish | l | after 8 min of fishing, chance rises 0% to 100% at 12 min, rolled each second; not affected by TFC. Hook the golden head repeatedly: "The Golden Fish escapes your hook but looks weakened." then "The Golden Fish is weak!" then reel in (timer resets). Gold Bait attribute reduces the timer | - |

Odger (NPC at -374,207,-811 in Odger's Hut) rewards: Novice (15 trophy fish at Bronze+): Bronze Hunter Armor, Odger's Bronze Tooth, Bronze Trophy Fishing Sack, Thunder sea creature unlock; Adept (Silver+ of all fish): Silver upgrades, Silver Sack, Lord Jawbus; Expert (Gold+ of all): Gold upgrades; Master (all tiers of all): Diamond upgrades, Diamond the Fish. Odger also fillets all trophy fish in the inventory into Magmafish (e.g. Blobfish 4/8/12/16, Lavahorse 12/16/20/24, Flounder/Stonefish 20/28/40/60, Obfuscated 1 16/24/32/48, Obfuscated 2 40/60/80/120, Sulphur Skitter/Slugfish/Mana Ray 40/60/80/120, Flyfish/Gusher/Moldfin/Skeleton/Soul 32/48/64/96, Karate 40/60/80/120, Vanille 80/120/160/240, Golden Fish and Obfuscated 3 400/700/1000/1300 for Bronze/Silver/Gold/Diamond). A Lost Rewards Shop rebuys lost gear (Bronze Hunter pieces 100,000 coins; Starter Lava Rod 10,000).

### Foraging

**Park access quests** (hypixelskyblock.minecraft.wiki The_Park and Quests, 2026-12-22). Amounts are wiki-only.

- Foraging Tutorial — Lumber Jack, 20 Oak Logs for Birch Park.
- Into the Woods — Charlie, 64 Birch Logs for Spruce Woods and the Park Travel Scroll.
- A Helping Hand — Kelly, 128 Spruce Logs for Dark Thicket.
- The Campfire Cult — Ryan, Trial of Fire I then 256 Dark Oak Logs for Savanna Woodland.
- The Rebuild — Worker Xavier then Melody, 512 Acacia Logs for Jungle Island.
- Mole Problems — Molbert, Galatea at Foraging XII. The wiki lists 512 Jungle Logs but SkyHanni tracks traps, so the helper omits the amount.

**Skill**: levels 1-50, plus 4 extra (cap 54): Fig Log and Mangrove Log collection IX (150,000 each) give one level each; Agatha milestone IV sells two more (250 coupons + 2 Starlyn Prize, then 500 coupons + 5 Starlyn Prize). Logger gives +4 Foraging Fortune per level (216 total at 54). Cumulative rewards: level 25 = 36 Strength, 100 FrF, 1,334,100 coins, 200 SB XP; level 50 = 86 Strength, 200 FrF, 17,259,100 coins; level 54 = 94 Str, 216 FrF, 27,259,100 coins, 820 SB XP. Early levels unlock Birch Park (1), Spruce Woods (2), Dark Thicket (3), Savanna Woodland (4), Jungle Island (5); Galatea needs Foraging 12 (travel scroll to Galatea / Murkwater Loch).

**XP per block**: flowers 1; Oak/Birch/Spruce/Jungle/Acacia/Dark Oak logs 6 each (Forest, Birch Park, Spruce Woods, Jungle Island, Savanna Woodland, Dark Thicket); Fig Log 15; Mangrove Log 20. Boosts: Ocelot pet +30 wisdom, potion/God potion +20, Booster Cookie +25, Moonglade reforge +1-6, Efficient Forager and Forest Training perks. XP from Starlyn Contest rewards ignores Foraging Wisdom.

**Foraging Fortune** (☘): every 100 = one guaranteed extra log (150 = double plus 50% triple). Also separate Fig Fortune and Mangrove Fortune stats on Galatea. Sources: skill +216, Agatha milestones, Forest Essence shop Lumberjack up to +20, Monkey pet (up to +60), Frog pet, Jade Dragon pet, Bee pet, Moonglade Beacon (each of up to 5 stacks +5 Fig/Mangrove Fortune for 20 min, stackable more with Signal Enhancers; tuned by matching color, speed and pitch of a beat at the South Reaches), Refined Dark Cacao Truffle, Park Armor.

**Sweep** (∮): number of logs broken per swing. Trees have toughness (Fig 7, Mangrove 50); trees with toughness 0 give logs = Sweep (cap 35). Approximate formulas: Fig logs = 3.21 x ln(Sweep - 1.355) - 1.441; Mangrove logs = 3.32 x ln(Sweep - 40.986) - 6.589. Thrown axes have a 50% Sweep penalty (reduced by Missile and Precursor Drone). Cutting parts of a tree in the wrong order halves Sweep: Fig Tree: trunk then branches; Mangrove Tree: branches, trunk, then roots. Agatha warns you below 50 Sweep: "Mangrove Trees are too tough for you yet, try getting at least 50∮ Sweep!". Sweep sources: Heart of the Forest Sweep (up to +50), Sweep Booster (+10 axe, +3 armor, +2 equipment), Fig Armor / Canopy Armor (+6 per piece), First Impression ultimate enchant (+1..+5 on melee, double on first hit of a tree), Strong Arms/Strong Legs/Fig & Mangrove Sharpening attributes, Tree milestones (Swoop), Hunting milestones, Agatha's Power (+1..5%), Personal Best perks, Jade Dragon pet, Treecapitator +25, Figstone Splitter and Fig Hew (grow with logs cut on Galatea).

**Axes**: Rookie Axe (Lumber Merchant), Promising, Sweet, Efficient, Spruce Axe (+50 FrF in Park), Seriously Damaged Axe (Amaury 5,000 coins; 7 Sweep) and Decent Axe (24 Sweep), Fig Hew (rare, 7 Sweep, grows to +20), Figstone Splitter (epic, 24 Sweep, grows to +20), Treecapitator (epic, Sweep 25, +100 FrF in Park; Jungle Log VII). SwampCut Inc. (Amaury) also sells Canopy Armor. Axe abilities are chosen in Heart of the Forest and shared by all axes.

**Trees, gifts, berries**: Fig Trees (upper Moonglade Marsh: West/North/South Reaches, Evergreen Plateau, Tangleburg, Verdant Summit), Mangrove Trees (lower: wetlands, Murkwater, Moonglade's Edge). A **Tree Gift** is awarded after the tree is completely cut; reward size scales with your share of the cutting: 10% share = gift, 20% = 50% more, 33% = 100% more; tree size multiplier 1x-20x. Guaranteed per Fig gift: 2 Forest Essence, 1,000 Foraging XP, 10 HotF XP, 0-1 Tender Wood, 60 Forest Whispers; Mangrove: 3 Forest Essence, 1,250 XP, 10 HotF XP, 0-1 Vinesap, 60 Whispers. Chance loot (Fig / Mangrove): Phanpyre shard 11.8%, Phanflare shard 7.1%, Stretching Sticks 10% (Fig) / Deep Root 4% (Mangrove), Dreadwing shard 1.2%, Sweep Booster 1%, Foraging Wisdom Booster 0.3% / 0.5%, First Impression I 0.25% / 0.4%, Missile I 0.15% / 0.2%, Hummingbird shard 0.15% / 0.25%, Chameleon shard 0.08%, Tree the Fish 0.05%, Fading White Rune (Fig) / Fading Green Rune (Mangrove) 0.02%. Berry bushes (Lushlilac): 1 Lushlilac, 25 Foraging XP, 100 Whispers, 10% chance of a Birries spawn. Swoop's milestones for Fig/Mangrove gifts at 10/50/250/500/1,000/2,500/5,000 gifts give Sweep (Fig +1 each, Mangrove +2 each: +7 / +14 total), Foraging XP (to 112,000 / 209,000) and SB XP.

**Forest Whispers**: the currency of Heart of the Forest. Sources: cutting trees, Tree Gifts, berries, Agatha contests (2,500 to 20,000 per contest). **Forest Essence**: spent at Rosemary (Murkwater Outpost): Trapped (traps +1-5% faster), Axed (+2% axe stats, 10,000), Extreme Pressure, Lumberjack (+2 FrF per tier, up to +20), Tasty (berry items +2-10%), Forest Training (+2/4/6 wisdom), Wooden Bait (100).

**Heart of the Forest (HotF)** (menu "Heart of the Forest", also `/hotf`; unlocked via Hina; resetting is free since 2025-07-03, refunds whispers; Center of the Forest is permanent). XP from Tree Gifts and Starlyn Contests; each tier gives Tokens of the Forest (max 13 from tiers + 2 more via whispers, per Token page) and SB XP (Tier 1: 1 token, 35 XP; Tier 2: 2 tokens, 45 XP; Tier 3: 60; Tier 4: 75; Tier 5: 90; Tier 6: 110). Level cost of leveled perks is (NextLevel+1)^exponent whispers.
- Tier 1: **Sweep** (max 50, +1 per level; cost (L+1)^3; total about 1.76M whispers).
- Tier 2: **Damage Boost** axe ability (double damage on Galatea 10 s, cooldown 120 s down to 100 s), **Strength Boost** (+2 per level, max 100, foraging islands), **Foraging Fortune** (+3 per level, max 150), **Speed Boost** (+1/level, max 50), **Axe Toss** (no throw Sweep penalty 10 s).
- Tier 3: **Luck of the Forest** (Tree Gifts +0.5% loot per level, max 40 levels = 20%), **Daily Wishes** (up to level 100; list page says 200 whispers per level, max 40,000, wiki marks "confirmation needed"; the menu text shows 400 whispers at level 1; applies to the first log type cut each day on Galatea), **250 Gifts** (first 250 gifts per day +1% loot per level and extra whispers).
- Tier 4: **Lottery** (daily random: +50 Fig Fortune, +50 Mangrove Fortune, +10 Sweep or +50 Helix Fortune, with Sweep and Helix seen live on 2026-12-14 and 2026-12-17), **Foraging Madness** (+10 Sweep, +50 FrF), **Deep Waters** (Pressure Resistance +1 per level, max 50), **Efficient Forager** (Foraging Wisdom 5.1 to 15), **Collector** (berries and island resources 2% per level for a double, max 50), **Early Bird** (+20 Sweep and +100 FrF for the first 250 trees each day; menu shows "Trees Remaining: 250" and a reset timer), **Precision Cutting** (particle on a log in each nearby tree; cutting it gives +10 Sweep on that hit).
- Tier 5: **Monster Hunter** (+40 whispers per hunted monster), **Center of the Forest** (levels 1-5: +1 axe ability level and a token each, free), **Tree Whisperer** (+200 whispers per Tree Gift).
- Tier 6: **Homing Axe** (thrown axes home in on trees), **Forest Strength** (0.1% of Strength as FrF and Sweep, caps at 1,000 Strength), **Hunter's Luck** (+1 Hunter Fortune per level, max 50), **Galatea's Might** (+0.5% combat stats), **Essence Fortune** (0.5% double Forest Essence), **Forest Speed** (0.2% of Speed as FrF and Sweep, caps at 500), **Maniac Slicer** (throw consumes all mana; +1 Sweep per 100 mana for 15 s; cooldown 60 s).
- Tier 7: **Half Empty** / **Half Full** (paired toggles giving stats near a player with the opposite perk, +25 Sweep within 16 blocks), **Ricochet** (thrown axe may bounce to a nearby tree).

**Agatha and Starlyn Contests** (Agatha at -648.5,89,-3.5, Murkwater Loch; requires Swoop, David Hunterborough and Kysha chats first; contest every SkyBlock day, 20 real minutes, one per real hour; Abiphone contact since 2026-03-23, she calls with "You reached the <rarity> bracket with # points!"). Points: Tree Gift 10, per 100 Fig logs 3, per 100 Mangrove logs 6; sea creature 10, fishing treasure 25, any catch 4; combat kill 8; Lushlilac 9, Sea Lumies 2; hunted creatures 3 to 45 depending on species (Verdant/Azure 3, Mossybit/Cod 6, Coralot/Salmon/Lumisquid/Spike 15, Shellwise/Mudworm shard 45, others 30). Hunter Fortune affects points. Brackets (July 2025 values): Common 25 points, Uncommon 250, Rare 1,000, Epic 2,000 (10% Starlyn Prize), Legendary 3,000 (20%), hidden Mythic 5,000, Divine 8,000, Special 12,000. Rewards scale (Common: 10 coupons, 2,500 Whispers, 10 Forest Essence, 10,000 Foraging XP, 100 HotF XP, 15 Bits; Legendary: 30 coupons, 12,500 Whispers, 50 Essence, 50,000 XP, 700 HotF XP, 75 Bits). The first 3 contests per real day give 1,200 HotF XP. Agatha's Coupons buy: Milestone I Agatha's Power (1-5% Sweep, 20-60 coupons), Fig/Mangrove Fortune (4 to 200), Personal Bests, Frog Pet, Moonglade Talisman/Ring/Jewel/Artifact; milestone thresholds 50, 500, 1,500, 5,000 coupons give Foraging XP, Forest Essence, +2 FrF and more whispers from contests (+50%/+100%/+150%/+200%). Tips from wiki: Berry Enjoyer attribute plus berries are the cheap route to high brackets.

**Hina** (Tangleburg's Path, -553.5,110,-16.5): after Foraging 12 she grants Heart of the Forest ("HEART OF THE FOREST has been unlocked! Open your SkyBlock Menu to find it.") and 7 chapters of tasks in menu "Hina's Chapters" (tasks 3/5/7/9/12/15/18 for chapters 1-7; chapter rewards include HotF XP, Foraging XP, shards, whispers). Chapter 1: talk to Swoop, use Fusion Machine, talk to David; rewards 200 HotF XP, Phanpyre/Cod/Lapis Zombie shards.

**Galatea map** (Moonglade Marsh, 12 fairy souls): Tangleburg (village: Swoop, David Hunterborough, Albert, Oden, Pounce, Talia; Salvage Old Attributes), Fusion House (Kysha), Tangleburg Library (Loras), Bank (Banker Bonsai), SwampCut Inc. (Amaury), Murkwater Loch (Agatha, Jaeger), Murkwater Outpost (Rosemary), Red House (Coral donates The Fish for Fishing XP/Respiration), Evergreen Plateau (Auryon, lasso tutorial), South Reaches (Moonglade Beacon, Trial of Blue Flames), Moonglade's Edge (Dax, huntraps tutorial), Forest Temple (donate coins and Enchanted Fig Logs to gain Foraging Fortune), Wyrmgrove Tomb (Chillshot/Chillblade), Tomb Floodway (Flexbone fishing), Stride-Ember Fissure (Stridersurfer), Kelpwoven Tunnels (Spike), Drowned Reliquary (Tidetot, Seacurse, Hydrospear), Squid Cave (Lumisquid), Dragon's Lair (Jade Dragon egg), Tranquility Sanctum (Bambuleaf spring/summer, Mochibear autumn/winter).

### Hunting

- **Skill**: 50 levels, 55,172,425 total XP to L50. Each level +1 Hunter Fortune, coins, SB XP, and **Charming** (charm chance to capture a shard when killing a mob: +0.04% per level to 2%). Level XP examples: I 50, II 125, III 200, IV 300, V 500 ... X 3,500, XX about 100k+, L 4,000,000 for the last level. XP per capture by shard rarity: common 75, uncommon 150, rare 300, epic 500, legendary 1,000 (wiki notes some syphon amounts are inconsistent). Extra XP from David's trap/salt milestones and Lushlilac/Tender Wood/Vinesap collections.
- **Menus**: Hunting Skill menu -> **Hunting Box** (`/huntingbox`; slot "Search Shards", "Sort" (ID low-high, high-low, New Shards), "Mass Syphon" (golden apple), chest at top swaps to **Attribute Menu**). Attribute Menu: Search Attributes, "Filter by SkyBlock Skill" (No filter, Combat, Fishing, Farming, Foraging, Mining, Taming, Enchanting, Hunting, Global), Sort (ID low/high, Highest Level, Lowest Level), Attribute Transfer anvil (moves attributes from old items), Advanced Mode (needs 30 unique attributes). Shards can be right-clicked in the box to take out; right-clicking a held shard syphons it to the box.
- **Syphon thresholds** (Hunting level needed): Common 0, Uncommon 5, Rare 10, Epic 15, Legendary 20 (exceptions: pre-existing attributes have none, except Attack Speed 20; Bayou Biter none). Shards to max (level X): Common 96, Uncommon 64, Rare 48, Epic 32, Legendary 24 (per-level: Common 1,3,5,6,7,8,10,14,18,24; Uncommon 1,2,3,4,5,6,7,8,12,16; Rare 1,2,3,3,4,4,5,6,8,12; Epic 1,1,2,2,3,3,4,4,5,7; Legendary 1,1,1,2,2,2,3,3,4,5). About 192 attributes exist (Common 30, Uncommon 32, Rare 49, Epic 34, Legendary 47 in the lists).
- **Methods**: Forest (Lasso: Abysmal (Auryon), Vinerip (Vinesap II), Entangler (IV), Everstretch (VI); stamina bar over the mob, "REEL" prompt when around 20% (wiki confirm); right-click to pull; some mobs have several bars, e.g. Dreadwing, Cinderbat); Water (Fishing Net: Basic (Sea Lumies I, one free from Jaeger), Medium (V), Turbo (IX); damage from Pull stat); Combat (huntaxe + pocket black hole: Worn Huntaxe - Genesis (Vinesap I) to Prime Huntaxe - Nex Titanum (IX); Vis Temperata caps damage at 50% of enemy health and prevents killing; Absorptio copies up to 25% of a weapon's stats; Small/Medium Pocket Black Hole (Albert) sucks mobs under 10% HP; not allowed in the Catacombs); Salts (consume with left click; "SALT: Like the sea in a bite!" then "You can now charm monster Shards for <N>h!"; chance per kill Lushlilac 0.5%, Lushlilac Bonbon 0.625%, Prime 0.75%, Exalted 1%, Oceandy 1.25% (sea creatures), Candycomb 1.25% (dungeon mobs); time not used offline); Huntraps (Small to Astral from Tender Wood I/III/V/VII/IX; one shard after about 24 h at a location with shard mobs); Hunting Toolkit (1M coins from David; holds every tool and 5 huntraps).
- **Fusion**: Fusion Machine in the Fusion House or via Kysha's Abiphone contact; menu "Fusion Box" ("Shards: #"). Pick a shard, then others; results (1 to 3) shown to choose. Inputs required: 5 shards normally, 2 for Reptile/Amphibian/Elemental family shards, 1 for a Chameleon fusion. Output: ID and Chameleon fusion 1 shard, Special fusion 2. ID fusion keeps category and rarity of the first input; Chameleon fusion gives the next 3 IDs of the second input; Pure Reptile attribute can double outputs.
- **Attributes**: stat in a category (Forest/Water/Combat) and skill tag; many conditional (e.g. Nocturnal Animal: Sweep during night). Notable foraging/fishing/hunting ones: Fig/Mangrove Sharpening, Strong Arms/Legs, Unity is Strength, Moonglade Mastery, Berry Enjoyer, Berry Mogul (salts +10% duration), Hunter's Suppress, Hunter's Pressure, Hunter's Fang, Eelastic, Forest Trap, Fisherman (bait save 1% per level), Creature Fisher (SCC), Fishing Speed (+3 per level), Trophy Hunter (TFC), Sea Wisdom, Lucky Rod (fish treasure shards), Gold Bait, Infection (corrupted creatures), Cheapstake (+% coins from treasure), Yummy, Bucket Lover (chums), Blazing Fortune (MF on lava creatures), Loch Hook / Crimson Hook / Bayou Biter (DHC), Hunter's Karma, Echo attributes boosting other families.
- **David Hunterborough** (Tangleburg, -593.5,114,-13.5): milestones for **David's Cloak** (menu: Attribute Menu, Attribute Stacks, Combat/Water/Forest hunts, Trap Hunts, Salt Hunts) giving Sweep, Hunter Fortune (up to +30), Strength, Health, Foraging Fortune, wisdom and rarity upgrades. **Kysha** (Fusion House): "Congratulations! You permanently unlocked the <shard> attribute!" after the first syphon.
- Hunter Fortune ☘ (more shards): +1 per Hunting level (50), David's Cloak (to +30), Kuudra cores +1/+2/+3, HotF Hunter's Luck, Karma attributes (rarity-specific).

### Current state notes

- Old rods were converted (Prismarine, Sponge, Speedster, Ice, etc.) into rod parts; using a leftover shows "This rod is broken and cannot be used to fish!" (wiki unsure of exact text).
- The official wiki closed July 2026; this data is the community copy, with latest page revisions around Nov 2026.

## What the game shows

**Chat (exact strings)**
- Sea creature spawn lines: see the tables above (for example "Huh? A Catfish!", "WOAH! A Plhlegblast appeared.", "You hear a massive rumble as Thunder emerges.", "You have angered a legendary creature..." followed by "Lord Jawbus has arrived").
- Golden Fish: "The Golden Fish escapes your hook but looks weakened.", "The Golden Fish is weak!".
- Salt: "SALT: Like the sea in a bite!" / "You can now charm monster Shards for <N>h!".
- Black hole in dungeons: "Pocket Black Holes cannot be placed inside The Catacombs!".
- Heart of the Forest unlock: "HEART OF THE FOREST has been unlocked! Open your SkyBlock Menu to find it."
- Kysha: "Congratulations! You permanently unlocked the <name> attribute!"
- Agatha phone: "Hey, the results for my latest contest are in! You reached the <rarity> bracket with <n> points!"; warning "Hey! You should probably stick to Fig Trees!" / "...try getting at least 50∮ Sweep!"
- Odger quest dialogue is in broken-speech lines ("Fish trophy like fish. But not same."). NPC lines use the `[NPC] Name: text` format.
- Trophy fish catch / "GOOD CATCH!" / "GREAT CATCH!" / "OUTSTANDING CATCH!" lines: wording of the trophy line is not on the snapshot ([unverified]: format "TROPHY FISH! You caught a <fish> <TIER>."). The wiki names the treasure tiers only.
- Shard capture lines ("You caught a ... Shard") are not documented ([unverified]).

**Entities**: sea creatures are mobs with tags like "[Lv100] Water Hydra" (wiki lists levels); bobber status holograms (timer) added 0.19.2; Hotspots are particle rings; lasso adds a stamina bar over the mob with a REEL prompt; Black Hole is a deployable.

**Menus (GUI titles, slot contents from /UI pages)**
- "Fishing Skill" (Fishing Rod, level panes showing Treasure Hunter and ??? sea creature unlocks), "Foraging Skill" (Logger, Access to areas), "Hunting Skill" (Charming), "Heart of the Forest" (tier panes "Tier N", perks "HotF Locked", "Token of the Forest" count, Forest Whispers count, Hina's head).
- "(1/3) Sea Creature Guide" (`/scg`): each creature item shows "[Lvl N] Name, RARITY", Drops, Requirements (Fishing Skill N, Water/Lava, Nighttime, bait, zone).
- "Bait Guide" (`/bait`): each bait item has "Consumes on Cast" and Source (collection).
- "Trophy Fishing" (Odger): per fish gray dye "Undiscovered" and "How to catch" text, Fillet Trophy Fish (Magmafish), "Trophy Fishing Rewards" (e.g. "Novice Trophy Fisher ... Caught 0 / 15", Adept and Expert and Master show "Caught 0 / 18"), "Lost Rewards Shop".
- "Hunting Box", "Attribute Menu", "Attribute Transfer", "Fusion Box", "Hina's Chapters", "Hina - Chapter N", "Agatha" shop, Junker Joel and Roddy menus.

**Scoreboard / tab**: Crimson Isle area names used for trophy fish zones (Blazing Volcano, Burning Desert, Mystic Marsh, Stronghold, Dojo, Scarleton, Dragontail), Galatea zone names (Tangleburg, Murkwater Loch, ...). Time of day shown by sun/moon in the sidebar (night 7 pm to 6 am). Tab-list widgets for these skills are not documented on the wiki snapshot ([unverified]).

## Where a mod can help

1. **Sea creature alert and highlighter** (safe, chat and entity tags): sound/title for the dangerous or valuable ones (Thunder, Lord Jawbus, Ragnarok, Plhlegblast, Water Hydra, Sea Emperor-class, Yeti, Reindrake, Great White, Titanoboa, Wiki Tiki, Nessie). Data: spawn messages above, nametag "[Lv] name".
2. **Sea creature cap counter**: count owned creatures (personal cap 5 on Crimson Isle, 20 Crystal Hollows), show "capped" state and the 6-minute despawn timer (safe).
3. **Trophy fish tracker and calculator**: per fish/tier counts, 100th/600th pity counter, per-fish requirements shown (zone, mana, rod type), current TFC and resulting chances (formula above), Magmafish value, Golden Fish timer and reel-in cue. Data: chat message when caught, Odger menu (Caught x / 18). Safe.
4. **Fishing HUD**: catches/hour, XP, treasure tier counts, double hook count, loot value (Bazaar/Auction APIs), bait/bait-save tracking. Safe.
5. **Hotspot highlighter and waypoint** (particle detection, buff type via Hattie text): safe display.
6. **Bite cue** (sound/visual when the bobber is hooked; hologram timer): safe if display only. **Rules risk**: auto-reel, auto-cast or auto-fishing is banned; never send the right-click.
7. **Weight / catch-rate calculator**: given bait, hook, pet, armor, zone and fishing level, show the odds of each sea creature using the weights table (safe).
8. **Foraging tools** (safe): Sweep calculator (logs per swing for Fig/Mangrove from the formulas), tree-style helper that shows the required cutting order (trunk, branches, roots) and warns of the 50% penalty, Early Bird 250-tree counter, daily Lottery/Daily Wishes reminders, Tree Gift counter and Swoop milestones, Heart of the Forest planner (whisper costs: formulas (L+1)^k), Starlyn Contest timer and point tracker (contest starts every real hour for 20 min), Moonglade Beacon helper (match color, speed, pitch; display only). **Rules risk**: automatic tree cutting/axe throwing, macros.
9. **Hunting helper** (safe): Hunting Box overlay with shards needed to next level (table above), unsyphoned shard counts, missing attribute list by category/skill, fusion planner that previews 2/5-input outputs, hunter fortune breakdown, capture/charm chance display, salt duration timer, huntrap 24 h timer. **Rules risk**: automating lasso REEL, black hole placement or fusion clicking.
10. **Event reminders**: Fishing Festival (every 28 SkyBlock days when Marina is mayor), Spooky Festival, Winter fishing season (late winter only), Starlyn contest start, Hotspot spawns.
11. **FPS and cosmetic modules** (per the project owner: cosmetics and FPS optimisations in scope): hide or cull sea creature mobs not owned by you, particle culling for hotspot/tree gift effects, name-tag declutter for Galatea mobs, show only the bobber hologram. These do not need game data beyond entity ownership and particle types.

## Open questions

- Exact chat text for trophy fish catches, GOOD/GREAT/OUTSTANDING CATCH lines, shard capture and lasso REEL messages; boss bar or title use (none documented).
- Abyssal Miner, Oasis Sheep, Titanoboa, Wiki Tiki, Reindrake, Nessie and Great White Shark spawn messages are missing from the list tables (some are shown on Spooky/Winter pages without text).
- TFC numbers for rods (Trophy Fish Chance page vs Fishing page differ); Shredded Line drop source (Grim Reaper vs Loch Emperor); whether Daily Wishes numbers (400/day at level 1 vs 200 per level) match; Hotspot duration and Jerry's Workshop count.
- Hunting: full shard list per category (the Attributes/List pages hold about 192 entries; only skill-relevant ones were kept here), and which shards are Forest/Water/Combat per entry; exact lasso REEL threshold (20%, wiki "confirm").
- Tab list / scoreboard widgets for Foraging, Hunting and Fishing are not on the snapshot.
- Torrhus Canyon and Lunarise (later Galatea islands) are unreleased; sea creature and foraging data for them does not exist yet.
