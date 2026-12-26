# Fishing, Foraging and Hunting

> **Brought up to date 2026-12-25 to patch 0.28 (2026-12-08).** For how to play, and for the full tables, the guides are newer and win: [fishing.md](guides/fishing.md), [fishing-outpost-chapters.md](guides/fishing-outpost-chapters.md), [foraging.md](guides/foraging.md), [hunting.md](guides/hunting.md). This file keeps what a mod developer needs: rules, names, texts, menus. Lines marked *(old)* come from the Fandom snapshot and were not checked again.

> Sources: the guides above, and the Minecraft Wiki (MCW), read 2026-12-25 with revision: Sea Creatures 904348, Trophy Fishing 886963, Fishing 900592, Fishing Hotspots 901142, Fishing Bait 901069, Rod Parts 899474, Fishing Festival 903097, Weather 898252, Backwater Bayou 902284, Moby 893999, Odger 900335, Foraging 896995, Heart of the Forest 898673, Starlyn Contest 873610, Agatha 903836, Rosemary 883365, Moonglade Marsh 903688, The Park 902311, Hunting 881886, Attributes 898556, Commands 903914, and single creature pages; patch notes 0.28 (902630). Chat texts: our pattern catalogue ([game-state.md](../game-state.md)) and SkyHanni-REPO `SeaCreatures.json` (MIT). Item lore: NotEnoughUpdates-REPO (MIT). Rest: Fandom, full-text snapshot 2026-12-14.

## Overview

- **Fishing** (skill, max level 50): cast a rod into water or lava. After a wait the bobber is hooked; reeling in gives an item (fish, treasure, junk) or a **sea creature** you must kill for loot and Fishing XP. Treasure rolls are "GOOD CATCH / GREAT CATCH / OUTSTANDING CATCH". Lava fishing on the Crimson Isle unlocks **Trophy Fish**, the Lotus Atoll has **Trophy Frogs** (0.25). Rods take three **rod parts** (hook, line, sinker) at Roddy in the **Backwater Bayou**. Order of islands: Hub, Bayou (Fishing V), Lotus Atoll (X), Moonglade Marsh and Torrhus Canyon, Crimson Isle (XXVII).
- **Foraging** (skill, base cap 50, up to **57**: Fig, Mangrove and Helix Log IX, two levels at Agatha, two at Miria): chop trees for XP and logs. The endgame is **Galatea** with two live islands: **Moonglade Marsh** (Foraging XII; Fig and Mangrove) and **Torrhus Canyon** (since 0.27, 2026-08-04; Heart of the Forest 4; Helix). Lunarise is named but not released. Systems: the **Sweep** stat (logs per hit), the cutting order, **Tree Gifts**, **Forest and Desert Whispers**, **Heart of the Forest** (8 tiers), **Starlyn Contests** by **Agatha** and **Miria**, and chapters by **Hina** and **Helia**.
- **Hunting** (skill, max level **50** since 0.27, 25 before): capture **Attribute Shards** from creatures (Forest, Water, Combat) with lassos, fishing nets, huntaxes and black holes, salts, huntraps and, in the **Critter Safari** (Hunting XV), capsules. Shards sit in the **Hunting Box**, then are **syphoned** to level an **Attribute** (I to X, permanent) or **fused** into other shards. The data lists **326 shards**.

## Mechanics

### Fishing skill and stats

| Topic | Details |
| --- | --- |
| Level rewards | Each level: +1 Fishing Speed (Treasure Chance before 0.28), +4% damage to sea creatures (+200% at 50), Health, coins, SkyBlock XP. Totals at 25: about 1.3M coins, 200 SkyBlock XP. At 50: 17.3M coins, 700 SkyBlock XP |
| Coin treasure | Max coins = BaseMax x (1 + FishingLevel / M), M = 2.5 in water; lava pays half. Base yields 1,000 to 21,000 water, 500 to 10,500 lava *(old, community test)* |
| Fishing Speed (☂) | Useless above the island cap: **Hub 100, Backwater Bayou 200, Lotus Atoll 250, Crimson Isle 350, elsewhere 300**. Wait ticks = Base - (FS / Cap) x Base; Base is random from 200 to 400 (Lure lowers the upper end), 20 ticks a second. A short bite delay remains, 2.5 s on average; Quick Bite cuts it |
| Sea Creature Chance (α, SCC) | Percent chance that a catch is a sea creature. **Base 20.** Much lower on the Private Island and in the Garden, which the Stats menu does not show |
| Double Hook Chance (⚓) | Two sea creatures at once. Giant Fishing Rod +10, Titan Line +2, hotspot +2, the three Hook attributes (Loch, Crimson, Bayou Biter) up to +5 each on their islands |
| Trophy Chance (♔) | Final chance = base x (1 + Trophy Chance / 100), capped at 150 (2.5 times). Called Trophy Fish Chance before |
| Treasure | GOOD 89%, GREAT 10%, OUTSTANDING 1%. Blessed Bait, Blessing and a Rare or better Hermit Crab raise the last two. Some items override one tier or everything (Festive Sinker: 5% of all catches) |
| Junk | With a Junk Sinker in the Bayou all treasure becomes Junk (Rusty Coin, Busted Belt Buckle, Old Leather Boot), the currency of Junker Joel |
| Bait | Used up **only on a successful catch** since 2026-02-24; the item lore says "Consumes on Catch". Taken from the sack first, then the inventory. Bait-saving chances add up to at most 81% |
| Weather | On most islands from xx:35 to xx:55 UTC: +25 Fishing Speed, every third time extreme with +50 (02:35, 05:35 and so on). Vanessa sells rain in Birch Park for 5,000 coins a minute: +25 Fishing Speed, no longer any effect on squids |
| Damage | Fishing rods deal double damage to sea creatures; only the Prismarine Bow's arrows hurt them. **Shielded** ones take 1 per hit: count hits, not health |
| Other | No Fishing XP for kills on the Private Island. Runic sea creatures drop a Wake Rune in 50% of cases. Two pieces of any Hunter Armor, or a Treasure Hook, stop sea creatures; a Tera Shell Necklace or a Treasure Hook stops trophies |

### Sea creature spawning

- What spawns is decided by the **bobber's place**, the liquid and the Fishing level, not by where the player stands.
- **Caps:** 60 per server (30 on Galatea) and **10 per player on every island** since 0.24.5 (2026-05-06); a double hook can make it 11. Magma Slug (with its split children) and Water Hydra count once. At the cap the game says "There is not enough space for another Sea Creature! Kill some to make space for new ones!" and you only catch items.
- They despawn after 6 minutes or when the owner leaves the server (Baby Magma Slug does not).
- Players deal only 1% to legendary sea creatures caught by others for the first 5 seconds.

**How one is picked** (a developer's answer quoted by MCW, 2026-10-29):

1. Liquid and island give the pool.
2. A **lucky pool** (hotspot, shark, spooky) replaces it with 15% plus boosts. If several hit, one of them is picked at random.
3. Creatures whose requirement is not met fall out.
4. Weighted roll: chance = weight / sum of weights. Weight boosts multiply each other.
5. Fixed chances override the table: Agarimoo 15%, Carrot King 5%, Plhlegblast 0.1%.

| Boost | Effect |
| --- | --- |
| Common, Uncommon, Rare, Epic Hook; bait of the same rarity | x1.25 weight for that rarity |
| Puddle Jumper Hook | x5 for the Puddle Jumper |
| Squid Hat | x2 for Squid and Inkling, and for Plhlegblast's fixed chance |
| Drake Piper I | x1.1 for the Reindrake |
| Tracking (Legendary, Mythic, Whale Bait: +25 for their group) | more Legendary and Mythic weight |
| **Hotspot** roll: Tonic Mixin +10, Hook, Bait and Mythic Hermit Crab +20 each | up to 85% |
| **Shark** roll: Shark Sonar V +5, Bait, Legendary Megalodon and Shark Scale Armor +20 each | up to 80% |
| **Spooky** roll: Spooky Savant V +5, Spooky Bait +15, Hook and Mythic Bat +20 each | up to 75% |

The fishing guide has 90% for hotspots and 80% for spooky from the 0.25 notes. The wiki pages of December and the item data (Spooky Bait lore: +15%) say 85% and 75%.

**When the event pools are open**

- **Sharks:** Fishing Festival, the first three days of **every SkyBlock month** (1 real hour) while Marina is mayor with that perk; the 22nd to 24th of Late Summer with Foxy's Extra Event; also in Jerry's Perkpocalypse.
- **Spooky:** while the Fear Mongerer stands in the Hub.
- **Winter creatures:** Jerry's Workshop, where nothing but winter creatures and hotspot catches bites since 0.24.3.

### Rods, parts and bait

All stats, levels and recipes: [guides/fishing.md](guides/fishing.md#rods). What a feature must know:

- **Water line:** Fishing Rod, Challenging Rod, Rod of Champions (Lily Pad VI), of Legends (VIII), of the Sea. **Lava line:** Starter Lava Rod, Magma, Inferno, Hellfire (Trophy Chance 5 / 15 / 20 / 25, plus stars). Also Topaz, Giant, Dirt (fishes on dirt) and Bingo Lava Rod (its Trophy Chance bonus is gone).
- **The Challenging Rod's lore asks for Fishing 5**, as do two MCW pages; the rod page's 10 looks old.
- **Rod lore** has one line each for hook, line and sinker: `ථ Hook NONE`, `ꨃ Line NONE`, `࿉ Sinker NONE`.
- Old rods (Winter, Prismarine, Sponge, Speedster, Ice, Phantom and others) are broken. Their lore says "This rod is broken and cannot be used to fish. Bring it to Roddy in the Backwater Bayou to convert it into a new rod!"
- **Taking a part off** costs by rarity: 10,000 coins for Common up to 1,000,000 for Divine.
- **Hooks:** Common, Uncommon, Rare, Epic, Spooky (was Phantom), Hotspot, Puddle Jumper, Treasure (no sea creatures, no trophies). **Lines:** Speedy, Trophy, Shredded (+250 damage, +50 Ferocity; 2.5% from the Grim Reaper since 0.27.3), Titan (Fishing 30). **Sinkers:** Junk, Prismarine, Sponge, Icy, Chum, Festive, Stingy, Lotus, Hotspot.
- **Bait names changed in 0.28:** Dark Bait is **Epic Bait**, Light Bait is **Legendary Bait**. New: Common, Uncommon, Rare, Mythic Bait and Bait Boxes of 160. Obfuscated 1 and 2 also work as bait, for the next Obfuscated fish. Wooden Bait (Rosemary, 100 Forest Essence) makes the next GOOD CATCH hook a Rare fishing shard.
- **Gear:** Angler, Backwater, Shark Scale, the lava pieces, Thunder, Magma Lord; Hunter Armor for trophies. Table in the guide.

### Fishing places

| Place | What is special |
| --- | --- |
| Hub: Fishing Outpost and other water | six Hub creatures only (0.28); Gerald's chapters, Angler Marvin's challenge. The Hub was rebuilt on 2026-02-24, so older coordinates are wrong |
| Backwater Bayou | six Bayou creatures, Junk, rod parts, hotspots |
| Lotus Atoll | six Lotus creatures, Trophy Frogs |
| Moonglade Marsh | six creatures in water, Stridersurfer in the lava of the Stride-Ember Fissure, Flexbone in the Tomb Floodway |
| Torrhus Canyon | six creatures from Fishing XV |
| Jerry's Workshop | winter creatures, Glacial Cave treasure |
| Crimson Isle lava | lava creatures, Trophy Fish, Plhlegblast Pool |
| Crystal Hollows | worms in Goblin Holdout (water) and Precursor Remnants (lava), Blaze and Pigman in the Magma Fields, Abyssal Miner in Mithril Deposits, Precursor Remnants and Jungle |
| Oasis (Mushroom Desert), Abandoned Quarry (Dwarven Mines) | Oasis Sheep and Rabbit; Mithril Grubber |
| Treasure Hoarder's Cave (Upper Mines), The Park, Private Island | basic pool or own treasure; no Fishing XP on the Private Island |

### Backwater Bayou

Travel by the Ship at the Fishing Outpost (Rusty Ship Engine from Gerald's chapters) or the travel scroll. NPCs: **Junker Joel** (6.5 72 4.5; Junk trades), **Roddy** (23.5 78 -24.5; rod parts, his Abiphone contact wants Torn Cloth from a Banshee), **Hattie** (17.5 71 14.5; hotspots), **Jonesy** (7 chapters, 38 tasks), Researcher Gilbert, Captain Baha, Carly. 5 fairy souls. First visit in chat: "NEW AREA DISCOVERED!", the area name, then lines that start with ■.

**Moby** (Glowing Mushroom Cave, 206 43 -500) teaches reverse chumming: sea creatures drop Chum, collected in an Empty Chum Bucket near the water.

### Hotspots

Rings of particles over water or lava. They appear once you have talked to Hattie, last about **4 minutes**, and move. At a time: 1 in the Spider's Den and The Park, 2 in the Bayou, Jerry's Workshop, Lotus Atoll and Torrhus Canyon, 3 in the Hub, 4 on the Crimson Isle. Each gives one of +15 Fishing Speed, +5 Sea Creature Chance, +2 Double Hook Chance, +5 Trophy Chance, +1 Treasure Chance; the Hotspot Sinker doubles it. A sound marks one that appears; "The Fishing Hotspot faded away..." marks the end. The one in Hotspot Haven gives a chance of Giant Water Bug Shards instead. Tags: `HOTSPOT` and the bonus line, for example `+5α Sea Creature Chance`.

### Sea creatures

**The six-step pools.** Rarity decides the weight: Common 5,000, Uncommon 2,875, Rare 1,500, Epic 500, Legendary 100, Mythic 25 (50 / 28.75 / 15 / 5 / 1 / 0.25%). FL is the Fishing level. HP, XP and averages for the islands: [guides/fishing.md](guides/fishing.md#sea-creatures).

**Mob levels changed too.** 0.27.2 recomputed level, coins and XP of every sea creature (Lord Jawbus 600 to 597, Grim Reaper 190 to 312, Reindrake 100 to 186), so never match a creature by its level.

| Pool | Creature (rarity, FL) and catch message |
| --- | --- |
| **Hub** (all FL 1) | Sea Walker (c) "You caught a Sea Walker."; Sea Archer (u) "You reeled in a Sea Archer."; Sea Leech (r) "Gross! A Sea Leech!"; Outpost Protector (e) "You have awoken the Outpost Protector, prepare for a battle!"; Hub Guardian (l) "You've discovered a Hub Guardian of the sea."; Water Hydra (m) "The Water Hydra has come to test your strength." |
| **Backwater Bayou** (all FL 5) | Trash Gobbler (c) "The Trash Gobbler is hungry for you!"; Dumpster Diver (u) "A Dumpster Diver has emerged from the swamp!"; Banshee (r) "The desolate wail of a Banshee breaks the silence."; Bayou Sludge (e) "A swampy mass of slime emerges, the Bayou Sludge!"; Alligator (l) "A long snout breaks the surface of the water. It's an Alligator!"; Titanoboa (m) "A massive Titanoboa surfaces. Its body stretches as far as the eye can see." |
| **Lotus Atoll** (all FL 10) | Atoll Croaker (c) "An inquisitive Atoll Croaker takes the bait!"; Lotus Guardian (u) "A Lotus Guardian emerges, ready to protect the Atoll."; gorF (r) "What even is that?! A... gorF?"; Drowned Captain (e) "A Drowned Captain takes hold of your bobber!"; Puddle Jumper (l) "A Puddle Jumper is preparing for liftoff—cast your rod into it and hold on tight!"; Frog Prince (m) "Bow down before the Frog Prince... or pay the hefty price!" |
| **Moonglade Marsh** | Bogged (c, 5) "You've hooked a Bogged!"; Wetwing (u, 7) "Look! A Wetwing emerges!"; Tadgang (r, 9) "A gang of Liltads!"; Ent (e, 12) "You've hooked an Ent, as ancient as the forest itself."; The Loch Emperor (l, 20) "The Loch Emperor arises from the depths."; Nessie (m, 25) "You've caused a disturbance in the loch. Could it be... Nessie?". Lava: Stridersurfer (r, 17), alone in its pool, "You caught a Stridersurfer." |
| **Torrhus Canyon** (all FL 15) | Haggard (c) "A Haggard stumbles to the shore, ready for a fight!"; Brineling (u) "A Brineling interrupts you with a stream of bubbles!"; Sprawl (r) "A Sprawl emerges from the blue, and it's looking for you!"; Torrid (e) "The laughter of a Torrid echoes through the air."; Silkbreeze (l) "Something zips through the air - it's a Silkbreeze!"; Giant Isopod (m) "A Giant Isopod was dredged up from the depths!" |
| **Jerry's Workshop** | Frozen Steve (c, 1) "Frozen Steve fell into the pond long ago, never to resurface...until now!"; Frosty (u, 1) "It's a snowman! He looks harmless."; Grinch (r, 13, Shielded) "The Grinch stole Jerry's Gifts...get them back!"; Nutcracker (e, 18, 400,000 HP) "You found a forgotten Nutcracker laying beneath the ice."; Yeti (l, 25, 2M HP, 3,500 XP) "What is this creature!?"; Reindrake (m, 35, 2,500 hits, 4,650 XP) "A Reindrake forms from the depths." |
| **Spooky** | Jumpin' Jack (c, 6) "Watch out! It's Jumpin' Jack."; Scarecrow (u, 9) "Phew! It's only a Scarecrow."; Nightmare (r, 14) "You hear trotting from beneath the waves, you caught a Nightmare."; Werewolf (e, 17) "It must be a full moon, a Werewolf appears."; Phantom Fisher (l, 21, 1M HP, 3,140 XP) "The spirit of a long lost Phantom Fisher has come to haunt you."; Grim Reaper (m, 26, 3M HP, 7,800 XP) "This can't be! The manifestation of death himself!" |
| **Sharks** (no Common or Mythic: 57.8 / 30.2 / 10.1 / 2%) | Nurse Shark (u, 5, 2,500 HP, 220 XP) "A tiny fin emerges from the water, you've caught a Nurse Shark."; Blue Shark (r, 10, 25,000 HP, 650 XP) "You spot a fin as blue as the water it came from, it's a Blue Shark."; Tiger Shark (e, 18, 250,000 HP, 1,485 XP) "A striped beast bounds from the depths, the wild Tiger Shark!"; Great White Shark (l, 24, 1.5M HP, 3,200 XP) "Hide no longer, a Great White Shark has tracked your scent and thirsts for your blood!" |
| **Hotspot, water** | Frog Man (c, 5) "Is it a frog? Is it a man? Well, yes, sorta, IT'S FROG MAN!!!!!!"; Inkling (u, 7) "You get an inkling that you've caught... an Inkling!"; Snapping Turtle (r, 10) "A Snapping Turtle is coming your way, and it's ANGRY!"; Manta Ray (e, 19) "A majestic creature rises from the water. It's a Manta Ray."; Blue Ringed Octopus (l, 35) "A garish set of tentacles arise. It's a Blue Ringed Octopus!"; Wiki Tiki (m, 40, 75M HP, 14,800 XP) "The water bubbles and froths. A massive form emerges- you have disturbed the Wiki Tiki! You shall pay the price." |
| **Hotspot, lava** | Fried Chicken (c, 14) "Smells of burning. Must be a Fried Chicken."; Volcanic Snail (u, 17) "You feel a burning sensation as you reel in a Volcanic Snail!"; Fireproof Witch (r, 22) "Trouble's brewing, it's a Fireproof Witch!"; Magma Pillar (e, 31) "A Magma Pillar rises from the lava."; Fiery Scuttler (l, 37, 10M HP, 5,820 XP) "A Fiery Scuttler inconspicuously waddles up to you, friends in tow."; Ragnarok (m, 47, 125M HP, 15,300 XP) "The sky darkens and the air thickens. The end times are upon us: Ragnarok is here." |

**Pools with their own weights**

| Pool | Creature: rarity, FL, weight, message |
| --- | --- |
| **Basic water** (islands without their own pool) | Squid: c, 1, 1,200, "A Squid appeared."; Sea Witch: u, 7, 700, "It looks like you've disrupted the Sea Witch's brewing session. Watch out, she's furious!"; Rider of the Deep: u, 11, 400, "The Rider of the Deep has emerged."; Catfish: r, 13, 250, "Huh? A Catfish!" |
| **Added to the basic pool** | Oasis Sheep: u, 10, 700, "An Oasis Sheep appears from the water."; Oasis Rabbit: u, 10, 300, "An Oasis Rabbit appears from the water."; Mithril Grubber: u, 6, 385, "A leech of the mines surfaces... you've caught a Mithril Grubber." (also Medium, Large, Bloated); Water Worm: r, 15, 300, "A Water Worm surfaces!"; Poisoned Water Worm: r, 17, 300, "A Poisoned Water Worm surfaces!"; Abyssal Miner: l, 24, 90, 2M HP, "An Abyssal Miner breaks out of the water!" |
| **Fixed chance** | Carrot King: r, 14, Carrot Bait, "Is this even a fish? It's the Carrot King!"; Agarimoo: r, 15, Empty Chumcap Bucket, "Your Chumcap Bucket trembles, it's an Agarimoo."; Plhlegblast: m, 36, its pool, 500M HP, "WOAH! A Plhlegblast appeared." |
| **Crystal Hollows lava** | Flaming Worm: r, 19, 180, "A Flaming Worm surfaces from the depths!"; Lava Blaze: e, 20, 36, "A Lava Blaze has surfaced from the depths!"; Lava Pigman: e, 22, 36, "A Lava Pigman arose from the depths!" |

**Crimson Isle lava**

| Creature | Rarity, HP | FL | Weight | Chat message |
| --- | --- | --- | --- | --- |
| Magma Slug | u, 500k | 27 | 1,600 | "From beneath the lava appears a Magma Slug." |
| Moogma | u, 750k | 28 | 1,200 | "You hear a faint Moo from the lava... A Moogma appears." |
| Lava Leech | r, 1M | 30 | 600 | "A small but fearsome Lava Leech emerges." |
| Pyroclastic Worm | r, 1.2M | 31 | 400 | "You feel the heat radiating as a Pyroclastic Worm surfaces." |
| Lava Flame | r, 1M | 33 | 360 | "A Lava Flame flies out from beneath the lava." |
| Fire Eel | r, 2M | 34 | 280 | "A Fire Eel slithers out from the depths." |
| Taurus | e, 3M | 35 | 160 | "Taurus and his steed emerge." |
| Thunder | l, 35M | 36 and Novice Trophy Fisher | 40 | "You hear a massive rumble as Thunder emerges." (red, bold) |
| Lord Jawbus | m, 100M | 45 and Adept Trophy Fisher | 8 | "You have angered a legendary creature... Lord Jawbus has arrived." (one line) |

**Other lines.** Reindrake, to everybody: "WOAH! [player] summoned a Reindrake from the depths!" (or "TWO Reindrakes"), and "DEFEATED! A Reindrake was slain and dropped all its loot!". Nutcracker: "CRACK! A Toy Soldier has come to protect the Nutcracker!".

**Gone from the game** (names still appear in old lists and in our catalogue): Night Squid is now Inkling and Sea Guardian is Jumpin' Jack (0.25); Guardian Defender and Deep Sea Protector gave way to Hub Guardian and Outpost Protector (0.28).

**Loot worth an alert** (0.27.3): Thunder Fragment 50%; Lord Jawbus: Magma Lord Fragment 50%, Bobbin' Scriptures 2.5%, Radioactive Vial 1.25%; Ragnarok: Brimstone Handle 1.5%. **Elusive** creatures (all Legendary and Mythic ones) always give their Attribute Shard.

### Trophy fishing (Crimson Isle lava)

The table of all 18 fish with place, chance and Magmafish: [guides/fishing.md](guides/fishing.md#trophy-fish-crimson-isle-lava). What a tracker needs:

- **Conditions a mod can check:** Mana 1,200 or more (Mana Ray, Mana / 1,000 percent), bobber out 20 s or more (Slugfish; 10 s with a level 100 Slug Pet), 8 blocks above the bobber (Flyfish, Volcano), 2 blocks from a geyser (Flounder), 4 blocks from Sulphur Ore (Skitter), unenchanted Starter Lava Rod (Vanille; reforge, gems, rod parts and Wet Books are fine), bait (Obfuscated 1 to 3), area (Dojo, Mystic Marsh or Scarleton, Burning Desert or Dragontail, Stronghold, Blazing Volcano).
- **Gusher:** 10 to 15 minutes after an eruption in MCW's list, 7 to 16 in its own condition table below it.
- **Rolls:** every fish whose condition is met is rolled, rarest first, ties by alphabet. Then the tier: Diamond 0.2%, else Gold 2%, else Silver 25%, else Bronze. Together 0.2 / 1.996 / 24.451 / 73.353%. Charm VI makes the three steps 0.224 / 2.24 / 28%. Midas Lure (Marigold, Gold) and Radiant Fisher (Gemma, Diamond) add 2 to 20%.
- **Order against sea creatures is disputed** between two MCW pages (see the guide's open questions).
- **Pity per fish:** Gold on the catch after 100 without one, Diamond after 600. Each count starts again with its own tier.
- Each Gold gives 15 Bits and each Diamond 30, before multipliers. The first catch of a tier gives 4 / 8 / 16 / 32 SkyBlock XP.
- **Golden Fish:** can surface after 8 minutes of nonstop fishing, certain at 12; the tab list shows it. Hook it until "The Golden Fish escapes your hook but looks weakened.", again until "The Golden Fish is weak!", then reel in. Not in lava half a block deep. The Gold Bait attribute takes 30 to 300 s off.

**Odger** (-373.5 207 -810.5): Novice (15 fish at Bronze or better) unlocks Thunder; Adept (all 18 at Silver or better) unlocks Lord Jawbus; Expert (Gold) and Master (every tier). He fillets trophy fish into Magmafish. His Lost Rewards Shop sells lost gear again, from 10,000 coins for the Starter Lava Rod and 100,000 for a Bronze piece.

**Trophy Frogs** (Lotus Atoll, 12 kinds, Researcher Ribery): Diamond 0.4%, Gold pity 50, Diamond 150 since 0.28 (Common Frog 100 and 300). See the [guide](guides/fishing.md#trophy-frogs-lotus-atoll).

### Foraging

**Park access quests** (MCW The_Park and Quests, 2026-12-22; islands need Foraging I to V in this order).

- Foraging Tutorial: Lumber Jack, 20 Oak Logs for Birch Park.
- Into the Woods: Charlie, 64 Birch Logs for Spruce Woods and the Park Travel Scroll.
- A Helping Hand: Kelly, 128 Spruce Logs for Dark Thicket.
- The Campfire Cult: Ryan, Trial of Fire I then 256 Dark Oak Logs for Savanna Woodland.
- The Rebuild: Worker Xavier then Melody, 512 Acacia Logs for Jungle Island.
- Mole Problems: Molbert, 512 Jungle Logs, then place his traps and free him later. SkyHanni tracks only the traps, so our helper omits the amount.

**Skill:** 57 levels. Each gives +4 Foraging Fortune (Logger), 1 to 2 Strength, coins and SkyBlock XP. Totals: level 25 = 36 Strength, 100 Fortune, 200 SkyBlock XP; 50 = 86, 200, 700 (55,172,425 XP); 57 = 100, 228, 910 (91,572,425 XP). Fig and Mangrove Log IX need 150,000 logs each, Helix Log IX 250,000.

**XP per block:** flowers 1; every Hub and Park log 6; Fig Log, Lushlilac and Sea Lumies 15; Ruby Veilshroom 16; Mangrove Log 20; Helix Log 25. Contest XP ignores Foraging Wisdom.

**Foraging Fortune** (☘): 100 is one sure extra log. Fig, Mangrove and Helix Fortune count for one wood.

**Sweep** (∮): logs per hit, in **steps** (table in the [guide](guides/foraging.md#how-much-sweep-you-need)), at most **20 logs** a hit on Galatea and 36 in the Hub and Park. The logarithmic formulas of 2025 no longer hold. Toughness: Park and Hub 0, Fig 10 (branches 5), Mangrove 50 (branches 25), Helix 150. A thrown axe and a wrong order each halve Sweep, and both can stack. Order: Fig trunk, then branches; Mangrove branches, trunk, roots; Helix beige logs, then red. Swoop's menu switches the "Sweep Details" chat lines on. **Break speed uses the Stats menu's Sweep only**; bonuses against one tree add logs, not speed. **Timber:** 1 point is 1% to fell the whole tree with the first melee hit.

**Axes, armor and other gear:** [guide](guides/foraging.md#gear-by-stage). Names to know: Promising Axe, Treecapitator, Seriously Damaged Axe, Fig Hew, Decent Axe, Figstone Splitter, Helix Chopper; Park, Canopy, Fig and Helix Armor. Axe abilities are chosen in the Heart of the Forest, shared by all axes, and do not work in the Hub.

**Tree Gifts:** paid when the tree is completely down. Own share of 10% = gift, 20% = half again, 33% or more = double; tree size multiplies 1x to 20x. Forest Essence 2 / 3 / 4, Heart XP 10 / 20 / 30 for Fig / Mangrove / Helix; all drops in the [guide](guides/foraging.md#tree-gifts). Swoop's milestones: 10, 25, 100, 250, 500, 1,000, 2,500 gifts per wood, with Sweep, XP and SkyBlock XP. Trees with a **Tree Protection Order** cannot be cut; a Pot of Honeycomb calls a critter to them.

**Whispers:** **Forest Whispers** (Fig, Mangrove, berries, Agatha) pay Heart tiers 1 to 3, **Desert Whispers** (Helix, floor drops, Miria) tiers 4 to 8. **Forest Essence** is spent at Rosemary (Murkwater Outpost, -703.5 162 3.5): Trapped (traps 1 to 5% faster), Axed (+2% axe foraging stats, 5,000), Extreme Pressure (+3 Pressure Resistance a step, to 30), Lumberjack (+2 Fortune a step, to 20), Tasty (berry items 2 to 10% stronger), Forest Training (+2 / 4 / 6 Wisdom), Wooden Bait (100), Frog's Spirit (5,000), Common Hunting Wisdom Booster (250), Drone Mod: Grungle (2,500).

**Heart of the Forest (HotF)** (menu "Heart of the Forest", `/hotf`; unlocked by Hina). **8 tiers** at 0 / 3,000 / 12,000 / 37,000 / 97,000 / 197,000 / 347,000 / 547,000 total XP, 15 tokens, 2 more from Center of the Forest. Tiers give 35, 45, 60, 75, 90, 110, 130, 180 SkyBlock XP. Tier 4 opens Torrhus Canyon. A reset gives back whispers and tokens, except what went into Center of the Forest. What to take first: [guide](guides/foraging.md#heart-of-the-forest).

Cost of the step to level *n*, rounded down (for a planner; MCW 898673):

| Tier | Perks | Cost of level *n* |
| --- | --- | --- |
| 1 | **Sweep** (+1, max 50) | (n+1)^3 |
| 2 | **Luck of the Forest** (0.5% loot, max 40); **Foraging Fortune** (+3, max 50 levels); **Collector** (2% double berries and island resources, max 50); axe abilities **Damage Boost** and **Axe Toss** (10 s, cooldown 120 to 100 s) | ^3.07; ^3.05; ^2.9 |
| 3 | **Deep Waters** (+1 Pressure Resistance, max 50); **Hunter's Luck** (+1 Hunting Fortune, max 50); **Galatea's Might** (+0.5% combat stats on foraging islands, the Park too since 0.28, max 50) | ^2.9; ^3.2; ^3.2 |
| 4 | **Iron Lungs** (+1 Respiration, max 50); **250 Gifts** (first 250 gifts a day: +1% loot a level, 20 more whispers, max 40); **Daily Wishes** (400 Forest or 800 Desert Whispers a level for the first wood cut that day, max 100); one level each: **Lottery**, **Foraging Madness** (+10 Sweep, +50 Fortune), **Early Bird** (+20 Sweep, +100 Fortune for the first 250 trees a day), **Precision Cutting** (marked log: +10 Sweep on that hit) | ^2.9; ^3.07; 200 + 18n |
| 5 | **Tree Whisperer** (+200 Forest Whispers per Fig or Mangrove gift); **Center of the Forest** (level 1 free, then 50,000 and 100,000 Forest, 200,000 and 300,000 Desert); **Free Trial** (Basic Safari Ticket in the first gift of the day) | fixed |
| 6 | **Forest Fisher** (Fishing Speed 5 + 0.5 a level, SCC 1 + 0.1, max 40); **Strength Boost** and **Speed Boost** (+2, max 50); **Starlyn Supreme** (+0.2% points, max 100); **Efficient Forager** (Wisdom 5 + 0.1 a level, max 100); **Homing Axe**; axe ability **Maniac Slicer** (all mana, +1 Sweep per 100, 15 to 35 s) | ^3.07; ^3.1; ^2.6; ^2.6 |
| 7 | **Half Full** and **Half Empty** (+1 Fortune and +0.4 Sweep a level per player on the island with the other one, 5 players at most, max 25); **Ricochet** (1% a level, max 10) | ^4.1; ^5.5 |
| 8 | **Forest Speed** (0.2% of Speed as Fortune and Sweep, to 500 Speed) and **Forest Strength** (0.1%, to 1,000 Strength), max 50; **Essence Fortune** (0.5% double essence, max 50); **Two-for-one** (0.25% for a second Safari Ticket at Miria, max 100); **Timber** (+0.1, max 10); **Monster Hunter** (+25 whispers per critter); **Beekeeper** (daily honeyhive effect) | ^3.4; ^3.2; ^2.45; (n+7)^5 |

"^3.07" is short for (n+1)^3.07. Lottery picks one of +50 Fig, Mangrove or Helix Fortune or +10 Sweep each SkyBlock day, 25% each (Sweep and Helix seen live on 2026-12-14 and 2026-12-17).

**Starlyn Contests** (Agatha -648.5 89 -3.5 in Murkwater Loch, after the talks with Swoop, David and Kysha; Miria -655 98 220 in Torrhus Canyon). One per SkyBlock day, **20 real minutes, back to back: three an hour**. Both can be played at the same time. Hunting Fortune does **not** change points (since 0.23.5): a creature counts once. Brackets COMMON, UNCOMMON, RARE, EPIC, LEGENDARY and the hidden MYTHIC, DIVINE, SPECIAL; Agatha 25 / 250 / 1,000 / 2,000 / 3,000 / 5,000 / 8,000 / 12,000 points. The first 3 of a real day give 1,200 more Heart XP, at tier 8 whispers instead. The two hosts keep only 28 unclaimed rewards together. Points, rewards and Miria's brackets: [guide](guides/foraging.md#starlyn-contests).

**Agatha's shop:** milestones II to V at 100, 500, 1,500 and 3,000 coupons earned (+2 Fortune and +50% more whispers from her contests each). Agatha's Power gives **+5 to +25 flat Sweep** for 200 coupons in all, Fig and Mangrove Fortune go to +200 for 4,755 coupons each.

**Hina** (Tangleburg's Path, -553 110 -16): after her talk "HEART OF THE FOREST has been unlocked! Open your SkyBlock Menu to find it." and 7 chapters, 69 tasks, in the menu "Hina's Chapters" (3 / 5 / 7 / 9 / 12 / 15 / 18 tasks). **Helia** in Torrhus Canyon has 7 more.

**Moonglade Marsh map** (13 fairy souls): Tangleburg (village: Swoop, David Hunterborough, Albert, Oden, Pounce, Talia; Salvage Old Attributes), Fusion House (Kysha), Tangleburg Library (Loras), Tangleburg Bank (Banker Bonsai), SwampCut Inc. (Amaury), Murkwater Loch (Agatha, Jaeger), Murkwater Outpost (Rosemary), Red House (Coral, who wants to see 15 "the Fish" items), North Reaches (Alan, Kiara), Evergreen Plateau (Auryon, lasso tutorial), South Reaches (Moonglade Beacon, Trial of Blue Flames), Moonglade's Edge (Dax, huntraps; launch pad to Torrhus Canyon), Forest Temple (donors gain Foraging Fortune), Wyrmgrove Tomb (Chillshot, Chillblade), Tomb Floodway (Flexbone), Stride-Ember Fissure (Stridersurfer), Kelpwoven Tunnels (Spike), Drowned Reliquary (Tidetot, Seacurse, Hydrospear), Squid Cave (Lumisquid), Dragon's Lair (Jade Dragon), Tranquility Sanctum (Bambuleaf in spring and summer, Mochibear in autumn and winter), Restless Cave (wolves, new in 0.28).

### Hunting

- **Skill:** 50 levels, 55,172,425 XP. Each level: +1 **Hunting Fortune** (called Hunter Fortune before 0.27), +0.04 **Charm Chance** (2 at level 50), coins, SkyBlock XP. XP comes **per hunted shard**: 75 / 150 / 300 / 500 / 1,000 by rarity; ten times that when charmed, a quarter when fused; half for Ghosts and Glacite Walkers. The Safari pays 5,000 per different critter, 185,000 a visit at most.
- **Menus:** Hunting Skill menu, **Hunting Box** (`/huntingbox`; "Search Shards", "Sort" (ID low to high, high to low, New Shards), "Mass Syphon" (golden apple), the chest at the top swaps to the **Attribute Menu**). Attribute Menu: Search Attributes, "Filter by SkyBlock Skill" (No filter, Combat, Fishing, Farming, Foraging, Mining, Taming, Enchanting, Hunting, Global), Sort (ID low/high, Highest Level, Lowest Level), Attribute Transfer anvil (from old items), Advanced Mode (needs 30 unique attributes). Left-click syphons a shard, right-click takes it out; right-clicking a held shard puts it into the box. Attributes can be switched off one by one.
- **Syphon levels** (Hunting level): Common 0, Uncommon 5, Rare 10, Epic 15, Legendary 20. Attributes older than the skill have no requirement, except Attack Speed (Inferno Demonlord Shard): **15**.
- **Shards to level X:** Common 96, Uncommon 64, Rare 48, Epic 32, Legendary 24. Per level: Common 1,3,5,6,7,8,10,14,18,24; Uncommon 1,2,3,4,5,6,7,8,12,16; Rare 1,2,3,3,4,4,5,6,8,12; Epic 1,1,2,2,3,3,4,4,5,7; Legendary 1,1,1,2,2,2,3,3,4,5. **326 shards** (56 / 81 / 87 / 53 / 49), 325 of them attributes (Chameleon has none).
- **Lasso** (Forest): Abysmal, Vinerip, Entangler, Everstretch. A stamina bar stands over the creature, one per rarity step; right-click at `REEL` (near 20% stamina, unconfirmed). Too early, too late or looking away frees it.
- **Fishing Net** (Water): Basic, Medium, Turbo, Gigantic, with 5 / 25 / 50 / 100 Pull. Works under water on Galatea and the Lotus Atoll.
- **Huntaxe and Pocket Black Hole** (Combat): the axe (Worn, Sharpened, Reinforced, Savage, Prime) cannot kill and copies up to 25% of the stored weapon. The hole (Small, Medium, Large) takes mobs under 10% health, 2 s per rarity step, and lives 180 s, starting again with each catch. Not in the Catacombs.
- **Salts:** consumed with a left click; the timer stands still offline. Charm Chance: Lushlilac 0.5 (8 h), its Bonbon 0.625 (12 h), Prime 0.75 (18 h), Exalted 1 (24 h); Oceandy 1.25 (sea creatures, 12 h) and Candycomb 1.25 (Catacombs, 12 h) add to those; Brine Tonic 2.5 (Galatea sea creatures, 24 h). **Elusive** mobs always give their shard.
- **Huntraps** (Small to Astral, up to 5 placed): the shard is rolled when you place the trap and its rarity sets the time: **8 to 12 h Common, 10 to 15, 12 to 18, 14 to 21, 16 to 24 h Legendary**, before up to 70% off.
- **Hunting Toolkit** (1M coins at David, `/huntingtoolkit`): one of each tool and the five traps in one menu.
- **Fusion** (Fusion House, or Kysha's Abiphone contact): two shards in, up to three results to pick one from. Needs 5 of a shard, 2 for the Reptile, Amphibian and Elemental families, 1 Chameleon. **Special** recipes give 2. **ID** fusion gives 1: two categories offer the next shard of both; in the same category the rarer shard counts. **Chameleon** offers the next three IDs after the other shard. Pure Reptile can double an output. "Smart Fusion" only looks at attributes you have not maxed.
- **David Hunterborough** (Tangleburg, -593.5 114 -13.5) teaches the hunts and gives **David's Cloak** with seven milestone tracks (100 Sweep, 30 Hunting Fortune, 5 Hunting Wisdom at the end). Prices, shops, chains and which attributes to raise first: [guides/hunting.md](guides/hunting.md).

## What the game shows

**Chat (exact strings).** Keys, sources and confidence are in [game-state.md](../game-state.md); this is the overview.
- Sea creature lines: the tables above. A double hook adds "It's a Double Hook! Woot woot!" or "Double Hook!".
- Treasure: "GOOD CATCH! You found a Fish Bait.", "GOOD CATCH! You caught 4x Enchanted Raw Fish!", "GREAT CATCH! You caught 133,431 Coins!".
- Trophies: "TROPHY FISH! You caught Lavahorse SILVER!" (icon U+E02A in front), "TROPHY FROG! You caught a Common Frog BRONZE.", "NEW DISCOVERY: Cave Frog DIAMOND".
- Golden Fish: "You spot a Golden Fish surface from beneath the lava!", "The Golden Fish escapes your hook but looks weakened.", "The Golden Fish is weak!", "The Golden Fish swims back beneath the lava...".
- Hotspot end: "The Fishing Hotspot faded away...". Cap: "There is not enough space for another Sea Creature! Kill some to make space for new ones!"
- Shards: "LASSO! You caught x2 Hideonleaf Shards!", "GREAT CATCH! You caught Water Snake Shard x3!", "LOOT SHARE! You received 2x Birries Shards for assisting Finch!", "CHARM! You charmed the Haggard and received 1 Haggard Shard!", "FLOOR DROP! You found Mossybit Shard on the ground!", "SHARD! Your contribution earned you the End Stone Protector Shard!", "FUSION! You obtained Cinderbat Shard x2! NEW!", "You sent 6 Birries Shards to your Hunting Box."
- Salt: "SALT: Like the sea in a bite!" / "You can now charm monster Shards for <N>h!"; at the end "SALT: Your Lushlilac has expired!".
- Black hole in dungeons: "Pocket Black Holes cannot be placed inside The Catacombs!".
- Heart of the Forest: "HEART OF THE FOREST has been unlocked! Open your SkyBlock Menu to find it."; Lottery: "New day! Your Lottery buff changed!" then "New buff: Gain +10∮ Sweep.".
- Trees: "TREE GIFT", "You helped cut 15.2% of the Mangrove Tree.", "TIMBER! You felled the entire Fig Tree!". Sweep details: "Sweep Details: 142.5∮ Sweep", "  Wrong Style: -50% Sweep 3.47 Logs Cut the trunk first!".
- Contests: "[NPC] Agatha: You reached the RARE Bracket in my contest!", "[NPC] Agatha: You earned a total of 2,506 points!", "PERSONAL BEST: You increased your Fig Collection by ... during the contest!". By phone: "Hey, the results for my latest contest are in! You reached the <rarity> bracket with <n> points!". Warnings: "Hey! You should probably stick to Fig Trees!" *(old)* and "Mangrove Trees are too tough for you yet, try getting at least 50∮ Sweep!".
- Kysha: "Congratulations! You permanently unlocked the <name> attribute!".
- Odger's quest lines are in broken speech ("Fish trophy like fish. But not same."). NPC lines use the `[NPC] Name: text` format; Abiphone calls put ✆ in front of the text.

**Entities:** sea creatures have tags like "[Lv597] Lord Jawbus"; the bobber has a hologram with the time left (`1.2`) and `!!!` on a bite; hotspots are particle rings with a tag; a tree shows `FIG TREE 88%` and who cuts it; the lasso adds a stamina bar (20 spaces in two colours) and `REEL`; the Black Hole is a deployable with a timer tag.

**Menus (GUI titles, slot contents)**
- "Fishing Skill", "Foraging Skill" (Logger), "Hunting Skill", "Heart of the Forest" (tier panes "Tier N", perks "Level 3/50", "HotF Locked", "Token of the Forest" and whisper counts, Hina's head).
- "(1/3) Sea Creature Guide" (`/scg`, `/seacreature`, `/seacreatureguide`, `/fishingbosses`): each creature shows "[Lvl N] Name, RARITY", Drops, Requirements (Fishing Skill N, Water/Lava, bait, zone).
- "Bait Guide" (`/bait` *(old: not in MCW's command list)*): effect and source of each bait. Bait lore now has "Consumes on Catch", before 0.24.2 "Consumes on Cast".
- "Trophy Fish" or "Trophy Fishing" (Odger): `Bronze ✔ (12)`, `Diamond ✖` per fish, gray dye "Undiscovered" with "How to catch", Fillet Trophy Fish (Magmafish), "Trophy Fishing Rewards" (e.g. "Novice Trophy Fisher ... Caught 0 / 15", the others "Caught 0 / 18"), "Lost Rewards Shop". Ribery: "Trophy Frogs".
- "Hunting Box" ("Owned: 1,204 Shards", "Syphon 2 more shards to level up!", "Requires Hunting Level 15!"), "Attribute Menu", "Attribute Transfer", "Fusion Box", "Shard Fusion", "Confirm Fusion" ("Required to fuse: 5"), "Hunting Toolkit" ("Status: EMPTY"), "Hina's Chapters", "Hina - Chapter N", "Agatha" shop, Junker Joel and Roddy menus.

**Scoreboard and tab:** Crimson Isle area names are the trophy fish zones (Blazing Volcano, Burning Desert, Mystic Marsh, Stronghold, Dojo, Scarleton, Dragontail); Galatea shows its own (Tangleburg, Murkwater Loch, ...). Time of day is the sun or moon in the sidebar (night 7 pm to 6 am). Sidebar: `Agatha's Contest 5m28s`, `Miria's Contest 0m35s`, in the Safari `Captured Mobs: 14`. Tab: `Agatha's Contest:`, `Forest Whispers: 25,271`, `Sweep: ∮142`, `Volcano:`, and the Golden Fish timer.

## Where a mod can help

Many of these are built by now; [parity.md](../parity.md) has the state of each.

1. **Sea creature alert and highlighter** (safe, chat and entity tags): sound/title for the dangerous or valuable ones (Thunder, Lord Jawbus, Ragnarok, Plhlegblast, Water Hydra, The Loch Emperor, Yeti, Reindrake, Great White, Titanoboa, Frog Prince, Giant Isopod, Wiki Tiki, Nessie). Data: spawn messages above, nametag "[Lv] name". For Shielded ones show hits left.
2. **Sea creature cap counter**: count owned creatures (personal cap 10 on every island), show the "capped" state (the game has a chat line for it) and the 6-minute despawn timer (safe).
3. **Trophy fish tracker and calculator**: per fish/tier counts, pity after 100 and 600 catches (frogs 50 and 150), per-fish requirements shown (zone, mana, rod type), current Trophy Chance and resulting chances (formula above), Magmafish value, Golden Fish timer and reel-in cue. Data: chat message when caught, Odger menu (Caught x / 18). Safe.
4. **Fishing HUD**: catches/hour, XP, treasure tier counts, double hook count, loot value (Bazaar/Auction APIs), bait/bait-save tracking, Fishing Speed against the island cap. Safe.
5. **Hotspot highlighter and waypoint** (particle detection, buff type from the hotspot's tag): safe display.
6. **Bite cue** (sound/visual when the bobber is hooked; hologram timer): safe if display only. **Rules risk**: auto-reel, auto-cast or auto-fishing is banned; never send the right-click.
7. **Weight / catch-rate calculator**: given bait, hook, pet, armor, zone and fishing level, show the odds of each sea creature: first the 15% pool rolls, then the weights (safe).
8. **Foraging tools** (safe): Sweep calculator (next step of logs per hit), tree-style helper that shows the required cutting order (trunk, branches, roots; beige then red on Helix) and warns of the 50% penalty, Early Bird 250-tree counter, daily Lottery/Daily Wishes reminders, Tree Gift counter and Swoop milestones, Heart of the Forest planner (whisper costs: table above, two currencies), Starlyn Contest timer and point tracker (a new contest every 20 minutes; "1 of 3 bonus contests today"), Moonglade and Torrhus Beacon helper (match color, speed, pitch; display only). **Rules risk**: automatic tree cutting/axe throwing, macros.
9. **Hunting helper** (safe): Hunting Box overlay with shards needed to next level (table above), unsyphoned shard counts, missing attribute list by category/skill, fusion planner that previews 2/5-input outputs, Hunting Fortune breakdown, capture/charm chance display, salt duration timer, huntrap timer with a time range by rarity. **Rules risk**: automating lasso REEL, black hole placement or fusion clicking.
10. **Event reminders**: Fishing Festival (days 1 to 3 of each SkyBlock month when Marina is mayor), Spooky Festival, winter fishing in Jerry's Workshop, Starlyn contest start, Hotspot spawns, extreme weather.
11. **FPS and cosmetic modules** (per the project owner: cosmetics and FPS optimisations in scope): hide or cull sea creature mobs not owned by you, particle culling for hotspot/tree gift effects, name-tag declutter for Galatea mobs, show only the bobber hologram. These do not need game data beyond entity ownership and particle types.

## Open questions

- Whether sea creatures or trophy fish roll first; the top of the hotspot (85 or 90%) and spooky roll (75 or 80%).
- Levels, HP and XP of the winter, spooky, hotspot and Crystal Hollows creatures without numbers above: not read since 0.27.2 changed them.
- `REEL` threshold (20%, wiki "confirm"); the exact Hunting Fortune formula.
- Whether `/bait` still opens the Bait Guide.
- Live recordings for the lines marked `observed` or `unverified` in [game-state.md](../game-state.md).
