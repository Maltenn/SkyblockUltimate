# Mining (Hypixel SkyBlock)

> **Brought up to date 2026-12-25 to patch 0.28.** The how-to guides are newer and own the player tables: [mining-chapters](guides/mining-chapters.md), [heart-of-the-mountain](guides/heart-of-the-mountain.md), [commissions](guides/commissions.md), [crystal-hollows](guides/crystal-hollows.md), [glacite-tunnels](guides/glacite-tunnels.md), [forge](guides/forge.md). Menu texts marked *(Fandom)* are older than 0.24 and not seen live by us.

> Sources: Minecraft Wiki (MCW), page (revision), read 2026-12-25: Block Strength (890961), Breaking Power (880126), Mining (897198), Mining Speed (903934), Mining Fortune (901970), Gemstone Fortune (900557), Pristine (897204), Mining Spread (901422), Mining Wisdom (901204), Mining Fiesta (889332), Dwarven Mines (902256), Golden Goblin (891900), Fallen Star (869446), Powder Ghast (883009), Goblin Raid (869460), Raffle (869310), Mithril Gourmand (831442), Better Together (860361), Gone with the Wind (855275), Fortunate Freezing (857208), Crystal Hollows (902259), Heat (870200), Cold (873834), Glacite Mineshafts (904604), Fossil Excavator (885092), Gemstone Slot (884885), Drill (901169), Fuel (901465), Bal Pet (902066), Tungsten Regulator (885098); patch notes 0.27.2 (864524), 0.27.3 (878636), 0.28 (902630). Item and pet numbers: NotEnoughUpdates-REPO (MIT). Menu texts: Fandom UI pages (The Forge/UI 620222, Glacite Mineshafts/UI 512218 and the snapshot of 2026-12-14). Everything else: the guides above.

## Overview

Mining is a gathering skill (max level 60) built around two systems: a custom block-breaking system on "Mining Islands" (stats Mining Speed and Breaking Power replace vanilla tool speed), and the Heart of the Mountain (HotM) skill tree, which is fed by three powders. Progression, in order:

1. Coal Mine, then the Golemforge (the old Gold Mine) with three chapters and the Deep Caverns with four: vanilla-style ores, early gear. Since 0.28 chapters open these islands, not Mining levels.
2. Dwarven Mines (after Deep Caverns Chapter IV, talk to Rhys in the Diamond Reserve; before 0.28 this needed Mining XII and his quest): Mithril, Titanium, commissions, events, the Forge (HotM 2), Mithril Powder.
3. Crystal Hollows (HotM 4): gemstones, Gemstone Powder, treasure chests, Crystal Nucleus runs, crystals for Perfect gems.
4. Dwarven Base Camp and Glacite Tunnels (HotM 7 and Dulin's quest): Glacite, Umber, Tungsten, Glacite Powder, Cold, Glacite Mineshafts (instanced), Frozen Corpses, fossils.

Islands with custom breaking: Golemforge, Deep Caverns, Dwarven Mines with the Glacite Tunnels, Crystal Hollows, Glacite Mineshafts, The End, Crimson Isle, Kuudra's Hollow. Vanilla breaking (no Mining Speed or Breaking Power): Private Island, Garden, Park, Hub, Farming Islands, Rift. MCW also lists Spider's Den, Galatea, Backwater Bayou, Lotus Atoll and the dungeons as not vanilla-like, but drills are not listed as working there. The server gives permanent Mining Fatigue on custom-mining islands so it can drive break animations itself; breaking time is therefore server-side (ping adds 1-2 ticks). The 2026-12-16 alpha (not live) moves instant breaking of vanilla ores in the Hollows and mineshafts to the client.

History that explains old guides: the HotM tree was fully reworked in 0.20.6 (2024-09-17; Peak of the Mountain renamed Core of the Mountain, Vein Seeker replaced by Tunnel Vision, Goblin Killer and Star Powder removed). Resetting the tree has been free since 2025-07-08. The `/pity` menu came in 0.23.5 (2025-10-15). Weather replaced the event Gone with the Wind in 0.27.2 (2026-10-06).

## Mechanics

### Skill, levels and rewards
- Total Mining XP: 1,175 (L5), 9,925 (L10), 3,022,425 (L25), 55,172,425 (L50), 111,672,425 (L60).
- Spelunker (level reward): +4 Mining Fortune per level, max +240 at L60. Defense rewards total 36 (L25), 86 (L50), 106 (L60). Cumulative SkyBlock XP 200 / 700 / 1,000, coins 1.33M / 17.26M / 27.3M.
- Levels no longer gate the mining islands. What still needs a level: reforging and every reforge stone (Mining V since 0.28), the `/warp forge` scroll (XV), and single reforge stones (e.g. L14 Dwarven Treasure, L15 Diamonite, L18 Pure Mithril, L20 Titanium Tesseract, L21 Dwarven Geode, L24 Gleaming Crystal, L26 Petrified Starfall, L27 Blazen Sphere, L30 Amber Material/Frigid Husk/Jaderald).
- Glacite Armor full set (Expert Miner): +2 Mining Speed per Mining level.
- XP per block: cobblestone 1, sand 1 (3 before 0.28), end stone 3, gravel 4, coal, iron and nether quartz ore 5, gold ore 6, lapis, redstone and glowstone 7, emerald 9, diamond ore 10, obsidian 20, Pure Coal, Gold and Diamond 20, Mithril 45, Gemstone 70, Titanium 100.
- Mining Wisdom boosts: Seasoned Mineman (up to 15.1), Silverfish pet (30), Compact (10), Booster Cookie (25), XP Boost potion (up to 20), Marigold's Dwarven Training (10), Cole's Mining XP Buff (+60 on public islands).
- **Mining Fiesta** (Cole's perk): since 0.27.2 it runs for his **whole term** and gives +25 Mining Wisdom and +25% Mining Fortune. It no longer doubles drops. Refined Minerals (ores, metals) and Glossy Gemstones (gems) drop at `Breaking Power of the block / 5,000`, times 1 + bonuses. See [mayors](guides/mayors.md).

### Block breaking (formulas)
- Break time (ticks, 1 tick = 0.05 s, rounded to nearest): `ticks = round(BlockStrength * 30 / MiningSpeed)`.
- Softcap: damage per tick is capped at 7.5x block strength, so minimum is 4 ticks (0.2 s). Mining speed needed to reach softcap: `ceil(20/3 * strength)`; MCW's tables add 1 where that is a whole number.
- Instant mining (breaks within one tick, ignoring the softcap): needs Mining Speed of 30 x strength, or more than 60 x strength for ores, gemstones, Dwarven Metals and Obsidian.
- **Penalty:** breaking takes 5 times as long when your feet are off the ground, or your head is in water without Aqua Affinity. The two do not stack.
- Since 2026-11-11 a half-broken block keeps its progress when you look away or swap blocks.
- Mining Speed has no cap. Sources: pickaxe/drill base, Efficiency, reforges, armor/equipment, HotM perks, pets, Amber gemstones, Polarvoid books, Titanium Talisman line (+15/30/45/60), weather (+100 or +250), events, Haste potions.
- Ore-specific speeds (Mithril Golem pet, Mithril Pickaxe line) are not boosted by the Mining Speed Boost ability.

| Block | Strength | Softcap | Instant |
| --- | --- | --- | --- |
| Netherrack (MCW's strength table prints 4, its tick tables fit 8) | 8 | 54 | 241 |
| Stone / Cobblestone | 15 / 20 | 101 / 134 | 450 / 600 |
| End Stone | 30 | 201 | 1,801 or 900, MCW prints both |
| Vanilla ores, quartz ore | 30 | 201 | 1,801 |
| Hard Stone / its terracotta variants | 50 / 100 | 334 / 667 | 1,500 / 3,001 |
| Obsidian, Sulphur Ore, gray Mithril | 500 | 3,334 | 30,001 |
| Pure ores | 600 | 4,001 | 36,001 |
| Green / light blue Mithril | 800 / 1,500 | 5,334 / 10,001 | 48,001 / 90,001 |
| Titanium | 2,000 | 13,334 | 120,001 |
| Ruby | **2,500** | 16,667 | 150,001 |
| Amber, Amethyst, Jade, Opal, Sapphire | 3,000 | 20,001 | 180,001 |
| Topaz | **3,500** | 23,334 | 210,001 |
| Jasper, Onyx, Aquamarine, Citrine, Peridot | **4,000** | 26,667 | 240,001 |
| Tungsten, Umber | 5,600 | 37,334 | 336,001 |
| Glacite | 6,000 | 40,001 | 360,001 |

The bold values changed in 0.27.3 (before: Ruby 2,300, Topaz 3,800, Jasper 4,800, the four Tunnel gems 5,200).

### Breaking Power (BP) per block
| BP | Blocks |
| --- | --- |
| 1 | Coal ore, cobblestone, end stone, nether quartz ore, netherrack, stone, Chloronite |
| 2 | Iron ore, lapis ore |
| 3 | Pure coal/iron/lapis/diamond/emerald/gold/redstone, diamond ore, emerald ore, gold ore, redstone ore |
| 4 | Hard Stone, Mithril ore, Obsidian |
| 5 | Titanium ore |
| 6 | Ruby gemstone block/shard, Anthill |
| 7 | Amber, Amethyst, Jade, Opal, Sapphire |
| 8 | Sulphur ore, Topaz |
| 9 | Umber, Tungsten, Glacite blocks; Jasper, Aquamarine, Onyx, Citrine, Peridot |

(The mining-chapters guide found Pure Coal and Pure Copper easier than BP 3 on the Golemforge.) Tools: Wooden/Golden/Pioneer/Stonk 1; Stone, Copper, Golemheart Ripper and Golemheart Extractor 2; Iron/Promising/Zombie 3; Diamond 4; Fractured, Bandaged, Mithril, Refined Mithril, Rusty Titanium and Jungle 5; Titanium and Polished Titanium 6; Bingonimbus 7; Pickonimbus 2000 and Gemstone Gauntlet 8; Zoom 10. Drills are in [Gear](#gear). Pocket Iceberg (Scraped reforge) +1 BP; Maniac Miner ability +1 BP, so 12 is the most. BP also raises damage dealt to Glacial mobs (Glacite Walker/Bowman/Caver/Mage/Mutt): 1 BP counts like 150 Damage, and these mobs are immune to items without BP. Hitting a block you cannot break shows how much BP is needed.

The Rookie Pickaxe became the Golemheart Ripper and the Lapis Pickaxe the Golemheart Extractor in 0.28. **Their internal ids are still `ROOKIE_PICKAXE` and `LAPIS_PICKAXE`.**

### Fortune family
- Mining Fortune: 100 = one guaranteed extra drop, remainder is chance for the next (130 = 2x guaranteed, 30% for 3x). No effect on the Private Island. Variants stack additively: Block Fortune, Ore Fortune, Dwarven Metal Fortune (Mithril, Titanium, Tungsten, Umber), Gemstone Fortune (gemstones only; MCW's current sum of all sources is 564, its infobox still says 589). It also counts for blocks broken by Mining Spread.
- Gemstone Fortune sources: Front Loaded (+150 on the first 2,500 gemstones a day), Gem Lover (24-100), drills (Ruby 60, Gemstone 80, Topaz 100, Jasper 120), Scatha pet (+100, on drills only), Lapidary (+10 to +50), Gemma's Rhinestone Infusion (2-20), Jungle Amulet +10, Dwarven O's Gemstone Grahams (+2 each, max +10), Fiesta Fortune attribute (5-50 in a Mining Fiesta). MCW's source table still prints Lapidary as 20-100, which is its Mining Speed.
- Pristine (stat, symbol shown as sparkle): each point is +1% chance per Rough gem mined to upgrade it to Flawed (worth 80 Rough). Fortune then applies to Rough and Flawed alike. Expected drop in Rough = `Base * (1 + (MF + GF)/100) * (1 + Pristine * 0.79)`, Base 3-5. Sources: Prismatic (0.5 per level, max 2.5), Topaz gemstones in slots (up to 2.2 each), gemstone drills (0.5 / 1 / 1.5 / 2), Mining Master (0.1-1.1), Bal pet (up to 3 in Magma Fields), Glacite Golem pet (+1 per corpse looted in the current mineshaft), Pendant of Divan (+0.25 in mineshafts). A Flawed gem counts as one, not 80, for collector commissions. MCW max total 21.35.
- Mining Spread (symbol quarter-blocks; cap 10,000): value <= 100 is the percent chance an adjacent block also breaks; above 100 every full 100 is a guaranteed extra block and the rest is the chance of one more (145 = 1 guaranteed + 45% for another; 1231 = 12 guaranteed + 31%). It works on blocks, ores and metals, **not on gemstones** (those use Gemstone Spread). Extra blocks do not spread again, give Mining XP, and never come from under your feet unless you look down; half-broken blocks are taken last (0.28). Efficient Miner (HotM) gives +3 to +303; Mole gives +50 to +401.76 only on Hard Stone; Armadillo pet up to +300 on Hard Stone; Snail pet up to +400 on blocks; Glossy Mineral Armor up to +600 on blocks and ores; Sheer Force ability +200. Extra blocks from Efficient Miner do not use drill fuel. Mole and Efficient Miner do not trigger inside protected Crystal Hollows structures (the ones that house crystals).
- Pure ore base drops since 0.28: 4 of coal, iron, gold, emerald, diamond, quartz (was 5); redstone 16-20 and lapis 16-36 (was 9).
- Mining Wisdom raises Mining XP; Cold Resistance and Heat Resistance are stats for the two environmental hazards below.

### Heart of the Mountain
Tree layout, every perk with its levels, costs, token plan and abilities: [guides/heart-of-the-mountain.md](guides/heart-of-the-mountain.md). What a mod needs:

- **Unlock:** on entering the Dwarven Mines. Open with `/hotm`, the SkyBlock Menu or the Mining skill menu.
- **Tier XP (cumulative):** T2 3,000; T3 12,000; T4 37,000; T5 97,000; T6 197,000; T7 347,000; T8 557,000; T9 847,000; T10 1,247,000. SkyBlock XP per tier 35, 45, 60, 75, 90, 110, 130, 180, 210, 240.
- **Tokens per tier:** 1, then 2 each, but 3 at T7: 20 in all, plus 5 from Core. **Forge slots:** T2 opens the Forge with 2, T3 to T7 add one each, so 7. Core gives none since 0.20.6.
- **HotM XP sources:** commissions (Dwarven Mines 100 / 200 / 400 at HotM 1 / 2 / 3+; Crystal Hollows 400; Glacite Tunnels 750), first 4 commissions a day +900 each, Raffle 200, Goblin Raid 200-250, Mithril Gourmand 200-220, Nucleus run 800, corpses 100 / 1,000 / 5,000, mineshaft exit 500, each new fossil 5,000. At tier 10 all of this becomes powder. The day changes at midnight New York time.
- **Rules:** a perk costs 1 token to unlock and needs an unlocked neighbour (above, below, beside). A reset is free, returns powder and tokens, and keeps the tier and Core; powder in Core is never refunded. Saved trees (Loadouts) swap with a 10-minute cooldown since 0.26. Powder cap per type: 2 billion.
- **Powder by tier:** Mithril for tiers 1-3, Gemstone 4-7, Glacite 8-10.
- **Cost formula, destination level n:** level 1 costs only the token. Level n costs `floor((n+1)^e)` with the exponent e of the perk (table in the guide); Mining Master uses `(n+7)^5`. Sum individually rounded steps from n = 2 through L for spent powder. The Blue Cheese Goblin Omelette adds one level to every unlocked perk; ignore it for costs (the menu then shows one level more than the maximum). With Core the totals are 12,808,220 Mithril, 32,550,666 Gemstone and 37,479,533 Glacite Powder, which checks the indexing; the price shown in the menu takes priority.
- **Core of the Mountain** (from T5, no token): levels 1-10 cost 0; 50,000 and 100,000 Mithril; 200,000 / 300,000 / 400,000 / 500,000 Gemstone; 750,000 / 1,000,000 / 1,250,000 Glacite. Rewards in order: +1 token; +1 ability level; +1 commission slot; +1 Mithril Powder per Mithril; +1 token; +2 Gemstone Powder per gemstone; +1 token; +3 Glacite Powder per Glacite; +10% mineshaft chance; +2 tokens.
- **Quick Forge:** `min(30, 10 + 0.5 lvl + 10*floor(lvl/20))` percent, so 19.5% at 19 and 30% at 20.
- **Changed perks:** Miner's Blessing gives +1 Crystal Nucleus drop since 0.27.3, no Magic Find any more. The Cold Resistance perk is **Warm Heart** (+0.4 a level); "Cold-Hearted" was only an alpha name of 2024-08-20. Dead Man's Chest gives 0.5% per level since 0.24.2. Front Loaded is still in tier 4. Great Explorer **adds** 0.2 to 0.96 percentage points to the 0.2% chest chance.

Sky Mall buffs (rolled every SkyBlock day, per player): +100 Mining Speed, +50 Mining Fortune, +15% powder, -20% ability cooldown (each 22.73% chance, weight 5); 10x Golden/Diamond Goblin chance, 5x Titanium drops (each 4.55%, weight 1). The 15% powder buff counts only for mining, not for chests, commissions or events.

Mineshaft Mayhem buffs (equal 20%): +5% Suspicious Scrap chance, +100 Mining Fortune, +200 Mining Speed, +10 Cold Resistance, -25% pickaxe ability cooldown.

Pickaxe abilities (one active at a time; right-click; the cooldown starts on use, blocks all other abilities, persists across lobby swaps, and resets to 0 when entering a mineshaft). Level 2 comes from Core 2, level 3 from Blue Cheese:
| Ability | Tier | Effect | Cooldown |
| --- | --- | --- | --- |
| Mining Speed Boost | 2 | +200%/250%/300% Mining Speed for 10/15/20 s; drills use no fuel meanwhile | 120 s |
| Pickobulus | 2 | throw pickaxe, explosion mines all ores within 3 blocks | 60/50/40 s |
| Tunnel Vision | 6 | +30/40/50% rare-occurrence chance (Golden Goblins, Fallen Stars, Powder Ghasts, Worms, Mineshafts) for 30 s | 120/110/110 s |
| Maniac Miner | 6 | +1 BP and stacking +5/10/15 Mining Fortune per block for 25/30/35 s; 20 mana per block | **120 s** |
| Gemstone Infusion | 10 | +100% effectiveness of gemstones in tool slots for 20/25/30 s | 120 s |
| Sheer Force | 10 | +200 Mining Spread for 20/25/30 s | 120 s |

Cooldown reducers multiply: Sky Mall 20%, Mineshaft Mayhem 25%, drill fuel tanks 2/4/6/10%, Pickaxe Cooldown attribute 1-10%. The Bal pet's Chimney (10%) is gone: 0.27 (2026-08-04) replaced it with Cannibal, which only adds damage to Bal.

**Powder facts:** Mithril Powder per block 1 (gray wool/cyan clay), 2 (prismarine), 5 (light blue wool); Golden Goblin 500, Diamond Goblin 1,000 Mithril and 1,000 Gemstone, Mithril Grubbers 250/500/1,000/5,000, Powder Ghast 100-250 per hit, Fetchur 2,500, Puzzler 2,500, Fallen Star +2 per Mithril, commissions, events, Dark Monolith. Gemstone Powder from gemstones, Hollows chests (no Mithril Powder in chests since 0.20.6), commissions, Nucleus at tier 10. Glacite Powder from Glacite, commissions, corpses, Glacite Maniacs 50, Littlefoot 10,000, mineshaft exits, the Excavator, Fossil Muncher 25,000 a day, new fossils for Dr. Stone (20,000 or more each). Bonuses add up (Powder Buff, drills, pets, Powder of One to the People accessories 2.5-10%, Spicy Goblin Omelette 20%, Sky Mall, weather 10%); only 2x Powder doubles the total. Since 0.27.2 the bonuses also count for Grubbers and Golden and Diamond Goblins. Which bonus counts where: [guide](guides/heart-of-the-mountain.md#powders).

### Commissions
Tasks, groups, NPC places and the daily routine: [guides/commissions.md](guides/commissions.md). In short:

- First talk with the King (2 slots), third slot at Milestone III (100 commissions), fourth with Core level 3. Each island (Mines, Hollows, Tunnels) has its own set. No duplicates. Slots do not share pools since 0.20.1; instead every set has two task groups and you always hold at least one of each.
- Rewards: Dwarven Mines 5-10k Mining XP, 500 Mithril Powder; Crystal Hollows 10-20k, 1,000 Gemstone Powder; Glacite Tunnels 12.5-25k, 1,500 Glacite Powder. Double powder at HotM 10, where the first four a day add 1,600 / 3,200 / 4,000 instead of 900 HotM XP.
- Milestones at 5 / 25 / 100 / 250 / 500 / 750 commissions: all emissaries and Royal Compass / XP only / slot / Dwarven Mines scroll / Royal Pigeon / Crystal Nucleus scroll. Mining XP 100k / 200k / 400k / 800k / **1.2M / 1.6M**.
- Dwarven Mines names: Glacite Walker Slayer (50), Goblin Slayer (100), Mithril Miner (350), [Area] Mithril (250), Titanium Miner (15), [Area] Titanium (10), Treasure Hoarder Puncher (10 hits), Star Sentry Puncher (10 hits), Goblin Raid, Goblin Raid Slayer (20), **Elusive Goblin Slayer** (1 Golden or Diamond Goblin; "Golden Goblin Slayer" before 0.24.3), Raffle, Lucky Raffle (20 tickets), 2x Mithril Powder Collector (500). [Area] is Cliffside Veins, Lava Springs, Rampart's Quarry, Royal Mines or Upper Mines. Starter set: First Event, Mithril Miner (50, then 150), Titanium Miner (2), Mines Slayer (50 creatures).
- Crystal Hollows names: [Gemstone] Gemstone Collector (1,000; Amber, Amethyst, Jade, Ruby, Sapphire, Topaz), Automaton Slayer (13), Sludge Slayer (25), Team Treasurite Member Slayer (13), Goblin Slayer (13), Yog Slayer (13), Chest Looter (3), Thyst Slayer (5), Hard Stone Miner (1,000), [Gemstone] Crystal Hunter, Boss Corleone Slayer (1).
- Glacite Tunnels names: [Material] Collector (1,500; Aquamarine, Citrine, Glacite, Onyx, Peridot, Tungsten, Umber; the tab list writes `Onyx Gemstone Collector`), Mineshaft Explorer (1), Corpse Looter (2), Scrap Collector (1), Maniac Slayer (10).
- Notes: Compact and Mining Spread count toward collector commissions; Pristine counts each Flawed drop as one; items sent to the stash count since 2026-03-04. Commission Mining XP is multiplied by Wisdom, milestone XP is not.

### Dwarven Mines
- Sub-areas: Dwarven Village and Dwarven Tavern (Rhys, Bubu pickaxes, Bulvar tier-12 mining minions, Banker Broadjaw, Lumina, Geo/gemstone grinder), The Forge, Forge Basin, Gates to the Mines, Palace Bridge, Royal Palace, Royal Mines, Royal Quarters, Aristocrat Passage, Hanging Court, Divan's Gateway, Far Reserve, Goblin Burrows, Ironman's Guild, Great Ice Wall, The Mist, Abandoned Quarry, Grand Library, Barracks of Heroes, Lava Springs, Cliffside Veins, Rampart's Quarry, Upper Mines, The Lift, Dwarven Base Camp, Fossil Research Center, Glacite Tunnels, Grandpa Wolf's Cave, Great Glacite Lake. MCW lists both "Miner's Guild" and "Ironman's Guild"; check the sidebar. Rail system (Station Master / Ticket Masters) for a small fee. Gwendolyn sells the Crystal Hollows pass. `/warp forge` needs a consumed scroll and Mining XV; Fred can be called via Abiphone.
- Location ids: island `mining_3`, zone id `DEEPER_CAVERNS`. The Tunnels and Base Camp are on the same island.
- Mobs: Goblin family (Goblin, Weakling, Knifethrower, Fireslinger, Murderlover, Pitfighter, Creeperlobber, Superprotectron), Glacite Walkers (Great Ice Wall, 888 HP, 1,000 defense), Golden/Diamond Goblin, Powder Ghast, Star Sentry, Treasure Hoarder, Ghost (The Mist).
- Golden Goblin: 1/1,000 per Dwarven Metal, Pure Ore or gemstone mined (Hollows too), 1/10,000 per Hard Stone; from a thrown Goblin Egg 2% (Green 2.5%, Yellow 3.33%, Red 5%, Blue 10%). 3.33% of them are Diamond Goblins. 3 HP, killed only by the player who spawned it, gone after 30 s. Luck of the Cave, Tunnel Vision and Sky Mall raise the chance, Tracking does not. Message: "A Golden Goblin has spawned!".
- Events happen about every 20 minutes (Active, Passive, Random). A chat notice comes 20 s before.
| Event | Type | Details |
| --- | --- | --- |
| 2x Powder | Passive | 15 min; all three powders doubled (also from commissions, Daily Powder even though message shows the base amount) |
| Better Together | Passive | 18 or 20 min (MCW prints both, the chat says 20); +250 Mining Speed and +20 Mining Fortune per player in your zone, max 5 players |
| Mithril Gourmand | Active | 10 min; Don Expresso wants 100-200 Tasty Mithril (30% per Mithril in the named area), 10+ personally for rewards; when full he leaves after 1 min; `/tptodonexpresso`; 9,500 Mithril Powder + 50 per item, 20,000 + 100 per item if the lobby fills him, 220 HotM XP; with fewer than 10 handed in 200 powder and 200 HotM XP (MCW 831442) |
| Raffle | Active | 3 min; Royal Palace, Divan's Gateway or Far Reserve; needs 10 players; fewer than 10 tickets pays nothing; 10,000 Mithril Powder + 25 per ticket, 3x for three winners (chance by share of tickets); 200 HotM XP |
| Goblin Raid | Active | 5 min; the lobby must kill 500-1,000 raiders; Superprotectrons (12 hits) count 10; with 25+ own kills 10,000 Mithril Powder, 20,000 if the lobby wins, and 250 HotM XP; with fewer 2,000 and 200 HotM XP; always + 50 per own kill (MCW 869460) |
| Fallen Star | Random | ~5 min 40 s; ore and Mithril Powder +2 per block (additive, after multipliers), Starfall drops, Star Sentries; crash locations Royal Mines, Far Reserve, Goblin Burrows, Upper Mines, Rampart's Quarry, Great Ice Wall, Cliffside Veins |
| Powder Ghast | Random | 1/5,000 per Mithril broken by anybody, 10 min cooldown; at Divan's Gateway, Rampart's Quarry, Cliffside Veins or Forge Basin; 50 HP, arrows only; 100-250 powder per hit; leaves one minute after the last hit |
- **Gone with the Wind is gone.** MCW dates its removal to 0.27.2 (2026-10-06); the patch notes do not name it, but it is missing from MCW's current event lists too.
- **Weather** (since 0.27.2, all mining islands) runs by the real clock: xx:35 to xx:55 every hour, a Breeze (+100 Mining Speed, +25 Mining Fortune, +25 Fishing Speed). Every third one, 02:35 UTC and every three hours after, is stronger: +250, +50, +50 and 10% more powder from mining. It is called Mist (Dwarven Mines, Mithril), Rockfall (Hollows, Gemstone) or Snowstorm (Tunnels, Glacite).
- Fairy souls: 15 in the Dwarven Mines, three of them in the Base Camp and Tunnels ([guide](guides/fairy-souls.md)).

### The Forge
All 123 recipes with times and tiers, drills, parts and what pays: [guides/forge.md](guides/forge.md). Rules a mod needs:

- Opens at HotM 2 with 2 slots, one more at each tier from 3 to 7 (7 in all). Slots appear as "Slot #1".."Slot #7". A process cannot be cancelled; finished items wait. "Claim All" since 2025-09-02.
- Speed: Quick Forge up to 30% (also changes running items), Cole's Molten Forge 25% (only items started in his term); both multiply. Kinetic on the Gemstone Gauntlet takes up to 2.5 s per kill off all slots, the Enchanted Clock one hour every 48 hours.
- Typical times: refining 1 h (Tungsten, Umber), 6 h (Mithril), 8 h (Diamond), 12 h (Titanium); Golden Plate 6 h, Mithril Plate 18 h, Drill Motor 30 h, Gemstone Mixture 4 h; reforge stones 6 h; modules 18 h; Perfect gems 20 h; fossil pets 7 days; Mole, Ammonite and Precursor Drone 3 days.
- Since 0.20.6 only the **first** drill of a line takes long (SX-R226, TX-15 and DR-X355: 4 h each) and only the first engine and tank (24 h each). Every upgrade after that takes 30 s and uses up the item before. Tungsten and Umber Keys take 30 s, the Skeleton Key 30 min.
- Upgrading a drill keeps its reforge, enchants and parts. The Titanium accessories lose their modifiers.
- A small copy of the Forge exists as a Crystal Hollows structure *(Fandom)*.

### Crystal Hollows
Crystals, Nucleus drops, chests and routes: [guides/crystal-hollows.md](guides/crystal-hollows.md).

- Entry: HotM 4. Pass from Gwendolyn for 10,000 coins lasts 6 hours (the timer runs outside the Hollows too); permanent free access after Dulin's quest (HotM 7). Ender pearls into the Hollows kick you out with "You have been teleported out of the Crystal Hollows because you did not have a valid pass!".
- **Lobby life:** no new players from day 19 (about 6 h 20 min), closes for all on day 35 (about 11 h 40 min); from day 19 it also shuts down below 4 players. Read the day from the world, not the sidebar.
- Structure: 621x157x621 bedrock-bounded map, the same tunnel layout in every lobby, special locations randomized per lobby, Nucleus at the exact centre (about 512/106/512). Blocks become air when mined (no bedrock replacement). Hard Stone replaces Stone. Ores auto-smelt. Base yields: coal, emerald and diamond 4-6, lapis and redstone 9-14.
- Five main regions, each with a gemstone and a crystal task: Jungle (Amethyst; Jungle Temple parkour with a Jungle Key from the Key Guardian or Odawa; Sludges, Kalhuiki), Mithril Deposits (Jade; Mines of Divan with Metal Detector treasure hunt and Keepers; Team Treasurite, Boss Corleone), Precursor Remnants (Sapphire; Lost Precursor City with all 6 Automaton Parts or Precursor Apparatus; Automatons), Goblin Holdout (Amber; one goblin egg to King Yolkar for King's Scent, 20 min, lost in water, then the Goblin Queen's Den), Magma Fields (Topaz; about Y 64 and lower). Khazad-dûm with Bal can lie under any region. Ruby is everywhere; Jasper only in three Fairy Grottos per lobby and in mineshafts. Ruby and Jasper crystals are used only for forging.
- Wishing Compass (one use each): Jungle Temple only with a Jungle Key in the inventory, else Odawa; King Yolkar, or the Queen's Den with King's Scent; Mines of Divan; Lost Precursor City; Khazad-dûm; the Nucleus with all five crystals found and not placed.
- Heat (sidebar): one tick every `1 + Heat Resistance/100` seconds. +0.1 per tick at Y 64 and lower in the Hollows (Y 63 in the Magma Fields), +0.2 in Khazad-dûm, +1 on fire, +3 in lava. Fire at 90, growing true damage at 100. Falls by 1/s outside, 5/s in water, 10 from a water bottle or potion; full Heat Armor is immune. A Bal pet (Epic 3, Legendary 4 at level 100) reduces it per kill. The older "+1 per tick above 90" is gone.
- Worms/Scatha: 1/600 per Hard Stone in a tunnel at least 2 high, 80% Stoneworm, 20% Scatha, 30 s cooldown; message "You hear the sound of something approaching...". Since 0.27.3 a Scatha drops 32 Flawed of each of Amethyst, Jade, Sapphire, Amber and Topaz and 4 Worm Membrane; since 0.28 the pet is Common at 0.75%.
- Treasure and loot chests: dug chests come from Hard Stone at 0.2% base plus up to about 1 point from Great Explorer and 0.5 points from a Legendary Scatha; open by hitting the critical-particle target 5 times in a row (aim slightly above the particles; a ping sounds on hit), last about 1 min; loot chests in structures always contain the same items per lobby; 3-6 rolls per chest, 5% high tier; Crystal Serendipity can double ("SERENDIPTOUS! Your Crystal Serendipity attribute doubled your rewards!"). Metal Detector shows "TREASURE" with a distance counter on the action bar.
- Crystal Nucleus: five crystals (Jade, Amber, Amethyst, Sapphire, Topaz) placed on statues give a Crystal Loot Bundle with 14-20 rolls, one Fine of each of seven gems (Ruby, Amethyst, Jade, Amber, Sapphire, Topaz, Jasper), and 800 HotM XP (or 2,000-7,000 Mithril/Gemstone Powder at HotM 10). Extra rolls: Miner's Blessing and Gemma's High Roller +1 each, Mole pet 1% per level, box attributes. Chat: "✦ You placed the <type> Crystal! Keep exploring the Crystal Hollows to find the rest!" and "You've earned a Crystal Loot Bundle!". There is a Nucleus RNG Meter (menu path Skills > Mining > HotM > RNG Meter *(Fandom)*; 1,000 Nucleus XP per run; weight multiplier 1 + min(2*stored/required, 2)).
- Structures: roughly 100+ small structures (Trapped Throne, Dragon Skull, Tavern copy, Dark Auction copy, Spider's Den tower, Abandoned Lift, Ruby Bridge, Dragon's Lair, Miniature Forge, Giant Campfire topaz, Precursor Throne Hall rich in Sapphire) *(Fandom)*.

### Glacite Tunnels, Base Camp and cold
Spawn weights, shaft types, corpse loot, milestones, fossils and shops: [guides/glacite-tunnels.md](guides/glacite-tunnels.md).

- Dwarven Base Camp (beyond the Great Ice Wall): requires HotM 7, Dulin's quest, forge a Secret Railroad Pass, give it to a Ticket/Station Master. NPCs: Dr. Stone and Researcher Beryl (Fossil Research Center), Cold Enjoyer, Emissary Lissandra, Scardius, Scout Plinius, Sor'Hen; in the Tunnels Grandpa Wolf (corpse milestones, `/corpsemilestones`) and the Fossil Muncher. Campfire removes 20 Cold per second. Zone hints: "Talk to Dr Stone.", "Talk to Pilnius.", "Talk to Sor'Hen.", "Enter the Glacite Tunnels.".
- Cold: one point every `5 * (1 + ColdResistance/100) / (1 + Vulnerability)` seconds. Vulnerability is 0 in the Tunnels, grows by 0.25 every 150 s in a mineshaft, and is 3 in the Great Glacite Lake. Maniac hits add 1, Littlefoot hits 3. Mining Speed penalty: 0.5% per Cold above your Cold Resistance; Speed cap -25% per 25 Cold. At 100 Cold you die (displayed as negative). Set to 0 by the Base Camp or changing island; +1/s in warm places. Reducers: Portable Campfire (50), Tungsten Regulator, Penguin pet; Phoenix Rekindle saves; the Mammoth pet stops Cold from hits.
- **Tungsten Regulator:** 1 Cold or Heat per **500** fuel: the item text in NotEnoughUpdates-REPO (2026-12-24) and MCW's own item page say so. MCW's Cold page followed on 2026-12-30, its Heat page still prints 100.
- Resources: Glacite, Umber, Tungsten, Mithril, Titanium, Hard Stone, gemstones Onyx/Aquamarine/Citrine/Peridot and the Hollows gems. Drill fuel: most blocks 1, Aquamarine/Onyx/Citrine/Peridot 2, Glacite/Tungsten/Umber 3.
- Mineshaft spawning: chance per block `(1 + modifiers) / (2,000 - counter - value of this block)`, certain at 2,000. Values since 0.23.5: Tunnel gems (Aquamarine, Citrine, Onyx, Peridot) **10**, Hollows gems and Titanium 8, Tungsten, Umber and Glacite 4, Mithril 2, Hard Stone 0; half for blocks from Mining Spread or Pickobulus. Modifiers: Surveyor up to 15% (15.75% with Blue Cheese), Core 9 10%, Tunnel Vision 30-50%. The counter does not grow for one minute after a portal in the same lobby. The portal stays 30 s.
- Mineshaft menu "Glacite Mineshaft": Enter Mineshaft button (Iron Pickaxe), Mineshaft Info; friends with HotM 7 can be warped in during the first minute. 17 types in 29 layouts; the type of the last mined block has weight 750 against 100 for each other type (31.9%). Seven gem types (Jasper, Ruby, Opal, Onyx, Peridot, Citrine, Aquamarine) have 25% (up to 50.5%) to be a crystal variant. Ids like TITA_1, JADE_2, JASP_C, FAIR_1, LITT_L. Instance events: 2x Powder, Better Together, Fortunate Freezing (+2 Mining Fortune per Cold). Teleports mostly disabled; Grappling Hook works; dying sends you to Base Camp and you cannot re-enter. Leaving alive (entrance or Ascension Rope) pays 1,000 Glacite Powder + 500 per Scrap + 250 per corpse + 10 per Cold, and 500 HotM XP.
- Frozen Corpses: 2 per shaft, a third half of the time, more with Dead Man's Chest; one in the Fairy shaft. Lapis (free, 50%): 1,000-2,000 Glacite Powder, 100 HotM XP; Umber and Tungsten (own key, 25% each): 5,000-10,000 powder, 1,000 HotM XP; Vanguard (Skeleton Key, only in the Fairy shaft): 25,000-50,000 powder, 5,000 HotM XP. Keys work from the inventory. Loot tables were rewritten in 0.24.2 and there is a corpse RNG Meter. Frostbitten Dye: Lapis 1/250,000, Tungsten and Umber 1/25,000, Vanguard 1/10,000.
- Suspicious Scrap: 1/200 per ore/metal/gem broken in mineshafts, halving with each scrap already found there (1/(200 * 2^n)), no cap; boosted by Paleontologist (2.5-12.5%), No Stone Unturned (up to 25%), Scrappy Shard, Mineshaft Mayhem (+5%). Message "EXCAVATOR! You found a Suspicious Scrap!". A scrap also costs 100 Fossil Essence at Beryl.
- Fossil Excavator (Fossil Research Center): needs a Chisel (never used up) and one scrap. Charges 16 / 18 / 20 / 22 (Chisel HotM 7, Reinforced 8, Glacite-Plated 9, Perfect 10) with 0 / 1 / 2 / 3 gem slots, +1 from Beryl's Sleight Of Hand. Chisel gems work at 30/40/50/60/100% by tier and add up: Aquamarine extra charge, Citrine highlights treasure, Onyx extra treasure, Peridot Fossil Essence. Each scrap has a 10% chance of a fossil, spread over **six** kinds since 0.24.5; 10-14 other drops. Tiles, so fewest charges: Tusk 8, Webbed 10, Clubbed 11, Spine 12, Footprint 13, **Ugly 16**; 18 charges guarantee all with a good solver. Helix and Claw come from the Crystal Nucleus.
- Fossil Dust became **Fossil Essence** in 0.24.4 (2026-04-28), spent at Researcher Beryl. Fossils: first of each kind to Dr. Stone (25,000 Mining XP, 5,000 HotM XP, 100 essence, 10 SB XP and at least 20,000 Glacite Powder), one a day to the Fossil Muncher (25,000 powder, 100 essence), forge pets, salvage, or 50,000 fuel.

### Gear
- Pickaxe line (item texts, 0.28): vanilla Wooden +25, Stone +50, Iron +80, Golden +150, Diamond +100 Mining Speed; Golemheart Ripper (BP2, +25) and Extractor (BP2, +50), for Golemhearts; Promising (BP3, +50, and +10 per 100 blocks up to +250), Zombie (BP3, +190), Jungle (BP5, +330, HotM 4, Sludge Juice), Fractured/Bandaged/Mithril/Refined Mithril (BP5, speed 225/250/300/350, MF 2/4/7/10, HotM -/2/2/3), Rusty/normal/Polished Titanium (Mining Fortune on Titanium +25/+50/+100), Bingonimbus 2000 (BP7, +1,500, MF 100), Pickonimbus 2000 (HotM 4, BP8, +750 speed, breaks after 2,000 uses), Gemstone Gauntlet (HotM 6, BP8, +800 speed, 5 gem slots; Kinetic shortens Forge timers per kill).

| Drill | HotM | BP | Speed | Fortune | Extra |
| --- | --- | --- | --- | --- | --- |
| Mithril SX-R226 / SX-R326 | 2 / 3 | 5 / 6 | 450 / 600 | 15 / 20 | +20% / +40% Mithril Powder |
| Ruby TX-15 | 4 | 7 | 150 | 60 gem | 0.5 Pristine, +5% Gemstone Powder |
| Gemstone LT-522 | 4 | 8 | 300 | 80 gem | 1 Pristine, +10% |
| Topaz KGR-12 | 5 | 9 | 450 | 100 gem | 1.5 Pristine, +15% |
| Jasper X | 6 | 9 | 600 | 120 gem | 2 Pristine, +20% |
| Titanium DR-X355 / X455 / X555 | 5 | 7 / 8 / 9 | 700 / 900 / 1,200 | 25 / 40 / 70 | |
| Titanium DR-X655 | 6 | 9 | 1,600 | 120 | takes a Topaz |
| Divan's Drill | 7 | 10 | 1,800 | 150 | |

The four gemstone drills add 800 Mining Speed on gemstones.

- Drills need Fuel (action bar), parts via Drill Anvil (Jotraeline in the Forge Basin, Geonathan at the Nucleus): tanks 10k/25k/50k/100k fuel (-2/4/6/10% ability cooldown); engines +75/150/250/400/600 speed (MF +5/15/30/50/100); modules Goblin Omelette (25% no fuel), Pesto (75%), Sunny Side (+50 MF, 4x fuel), Spicy (+20% powder), Blue Cheese (+1 level on all HotM perks), Tungsten Regulator, Starfall Seasoning (+25 speed, +10 MF, doubled near a Fallen Star).
- Fuel per item: Goblin Egg 2,000, Biofuel 3,000, Green Egg and Coalroot 5,000, Yellow and Red Egg, Volta and Oil Barrel 10,000, Blue Egg and Sunflower Oil 20,000, any fossil 50,000.
- Armor: Prospector, Lapis (0.28, crafted), Glacite, Goblin, Heat (heat immunity), Flamebreaker, Yog, Sorrow, Divan (best for gems), Hardened Diamond (Mining Spread 25-100 since 0.28), Mineral/Glossy Mineral (Block Fortune, Mining Spread up to 400/600). Equipment: Speckled (0.28), Mithril, Titanium, Gemstone equipment, Dwarven Handwarmers, Pendant of Divan.
- Gemstone slots: slot types ruby (health), amethyst (defense), jade (Mining Fortune), sapphire (intelligence), amber (Mining Speed), topaz (Pristine), jasper (strength), opal (true defense), onyx (crit damage), aquamarine (fishing speed), citrine (foraging fortune), peridot (farming fortune), plus combat/defensive/mining/universal slots. Item text `[◯]`: the icon colour is the gem, the bracket colour the tier (white, green, blue, dark purple, gold); a locked slot is dark gray throughout, an empty open one has a gray icon. Apply and remove at the Gemstone Grinder (Geo). Removal costs 1 / 100 / 10,000 / 100,000 / 500,000 coins by tier. Tiers: Rough, Flawed, Fine, Flawless, Perfect (a Perfect forge takes 5 Flawless and the gem's crystal).
- Pets, Legendary level 100: Scatha (100 Speed, 125 MF, 100 Gemstone Fortune on drills, +50% chest chance on the item, 0.5 percentage points in practice, +20% Gemstone Powder), Bal (100 MF, 150 Heat Resistance, 3 Pristine in Magma Fields), Glacite Golem (125 Speed, 10 Cold Resistance, up to +100 MF in mineshafts, +20% Glacite Powder), Mithril Golem (25 MF, +200 Speed on Mithril, +20% Mithril Powder), Mole (150 Speed, 25% more Scavenged Items, one more Nucleus roll), Goblin (100 Ore Fortune, +250 Speed on ores, +50% rare eggs), Armadillo (+300 spread on Hard Stone), Snail (+400 spread on blocks), Silverfish (30 Mining Wisdom, 150 Speed), Mammoth, Copper Golem (early game). See [pets](guides/pets.md).

## What the game shows

Exact strings from the wikis (colour codes dropped). Our own patterns with their proof level are in [game-state.md](../game-state.md); where that table and this list differ, the table wins:
- Mining events (all share the format):
  - Warning: `⚑ The <Event> event starts in 20 seconds!` followed by `This is a passive event! It's happening everywhere in the Dwarven Mines!` (or Crystal Hollows). Active events (Goblin Raid, Mithril Gourmand) say `Click here to teleport to Garry and prepare!`.
  - Start block (dashed line, centred): `2X POWDER STARTED!` / `Passive Active Event` / `Everybody gets twice as much powder of all types!`; `BETTER TOGETHER STARTED!` / `... gain +250 ⸕ Mining Speed and +20 ☘ Mining Fortune for each player in the same zone as you! (Max 5 players)`; `MITHRIL GOURMAND STARTED!` / `Active Mining Event` / `Don Expresso wants some Tasty Mithril from the <location>.` ... `Bring 100-200 Tasty Mithril to him at the Dwarven Village!` / `Bring 10 personally and you'll receive extra rewards.` (the line shows the real number); `GOBLIN RAID STARTED!` / `Mining Event` / `Kill all 500 goblins to win!` / `Earn extra rewards by slaying at least 25 yourself!` / `Go to The Forge (or talk to Garry)`; `FORTUNATE FREEZING STARTED!` / `Gain +2 ☘ Mining Fortune for every 1 ❄ Cold!` (mineshafts).
  - Gone with the Wind (removed in 0.27.2) used the same format; only old recordings hold it.
  - Gourmand end: `Don Expresso is leaving in 1 minute! Make sure to feed him everything you have before he leaves!`, or `... in 20 seconds!` with `[Teleport to Don Expresso]`.
  - End block: `2X POWDER ENDED!`, `BETTER TOGETHER ENDED!`, `MITHRIL GOURMAND ENDED!` (adds `You didn't participate...` if applicable), `GOBLIN RAID ENDED!` with `WOW! All 2,250 goblins were slain in M:SS!`, `OOF! Players weren't able to push back the goblin invasion within 10 minutes!`, `BONUS! You killed N/25 goblins!`, and reward lines `+20,000 Mining Experience`, `+100 HotM Exp`, `+1,000 Mithril Powder` (goal, minutes and amounts of these *(Fandom)* examples are from before 0.23.5; the raid now lasts 5 minutes).
  - Raffle cancel: `The Raffle event was cancelled because there are not enough players on this server!`. Superprotectron: `A nearby Superprotectron is defending this goblin!` and `... defends this goblin against ability damage!`.
- Fallen Star: `✯ A Fallen Star has crashed at <location>! Nearby ore and Powder drops are amplified!`
- Golden Goblin: `A Golden Goblin has spawned!`. Powder Ghast: `The sound of pickaxes clashing against the rock has attracted the attention of the POWDER GHAST!` then `Find the Powder Ghast near the <location>!`; melee: `The Powder Ghast is immune to melee damage! Try arrows!`.
- Scatha/Worm: `You hear the sound of something approaching...`.
- Crystal Hollows: pass fail message above; Nucleus messages above; chest message `SERENDIPTOUS! Your Crystal Serendipity attribute doubled your rewards!`.
- Mineshaft: `MINESHAFT! A mineshaft portal spawned nearby!` (also a centre-screen title with the same text) or `WOW! You found a Glacite Mineshaft portal!`; leaving: `BYE! You got a +<Amount> Glacite Powder bonus for leaving a Mineshaft before you died!`; scrap: `EXCAVATOR! You found a Suspicious Scrap!`.
- Cold: `BRRR! It's getting colder in here...` (Vulnerability +0.25), then at -25 `BRRR! It's getting really cold in here! But you've got to keep moving...`, -50 `BRRR! It's so cold that you can barely feel your fingers. Moving is getting difficult...`, -75 `BRRR! Your movement slows to a crawl as the cold threatens to take over. Time to get out of here...`, -90 `BRRR! You're freezing! All you can think about is getting out of here to a warm campfire...` with the title `FROSTBITE!` / `Find warmth before you freeze to death...`; death `☠ You froze to death.`; campfire `The warmth of the campfire reduced your ❄ Cold to 0!`.
- Heat: title `DANGER` / `You have entered the Magma Fields`; at 90 the titles `You are heating up!`, `You are starting to burn!`, `You are melting!`, `Time to leave!`; death `You burned to death.`.
- Sky Mall: `New day! Your Sky Mall buff changed!` and `New buff: Gain +100 ⸕ Mining Speed.`.
- New area: `NEW AREA DISCOVERED!` / `Dwarven Mines` / `■ Mine rare ores.`.
- Pickaxe ability lore text (item tooltips): `Pickaxe Ability: Mining Speed Boost RIGHT CLICK`, `Grants +200-300% ⸕ Mining Speed for 10-20s.`, `Cooldown: 120s`; the same format for Pickobulus, Tunnel Vision, Maniac Miner, Gemstone Infusion, Sheer Force. Chat: `You used your Pickobulus Pickaxe Ability!` and `Pickobulus is now available!` (our patterns). A Pickaxe Ability tab widget was made default on some Mining Islands (0.23.5).
- Sidebar: `Heat: 14♨` or `Heat: IMMUNE` (Crystal Hollows); `Cold: -15❄` (menus describe `-100 ❅ Cold`); in events `Event: RAFFLE`, `Zone: Goblin Burrows`, `Remaining: 1 goblin`, `Your kills: 85 ☠`, `Remaining: 80 Tasty Mithril` or `Remaining: FULL`, `Your Tasty Mithril: 70 (+70)`; the shaft id (such as `JASP_C`). Zone names from the Zone texts: "Dwarven Mines", "The Forge", "Crystal Hollows", "Magma Fields", "Fairy Grotto", "Glacite Tunnels", "Glacite Mineshafts", "Dwarven Base Camp". Powder amounts are in the tab list widget "Powders:" (`Mithril: 99,918`).
- Boss bar during events: `PASSIVE EVENT GONE WITH THE WIND RUNNING FOR 00:09` (old example, same format for the others).
- Action bar: drill fuel remaining, Metal Detector `TREASURE` plus distance in metres.
- Menus (GUI titles from the /UI pages):
  - `Heart of the Mountain`: perk items named like `Mining Speed`, with lore `Level 1/50`, `Cost`, `Requires Tier N`, `Resets in: #h #m` for Daily perks; tier markers `Tier 5` (red glass pane) with lore `Rewards +2 Token of the Mountain +1 Forge Slot +90 SkyBlock XP`; navigation arrows `Scroll Up`/`Scroll Down`; page ids like hotm-page-2. Core of the Mountain lore `Level 1/10`.
  - `Commissions` (4 slots: `Commission #1`..`#4` Book and Quill with name, description, `Rewards - # Mithril Powder - +# Mining Exp`, a progress bar and `#%`), `Commission Milestones` (Map), `Switch Type` (Paper, `Currently viewing: Dwarven Mines`; toggles Dwarven/Crystal Hollows/Glacite).
  - `The Forge`: furnaces `Slot #1`..`#7` ("Click to select a process!"), `Forge Recipes` book with recipe-book percent ("0/116" at the time of the UI page; 123 recipes now). `Select Process` categories: Refining, Forging, Tools, Gear, Reforge Stones, Drill Parts, Perfect Gemstones, Pets, Other, plus a search sign. Recipe tooltips list `Items Required` and `Duration`.
  - `Glacite Mineshaft`: `Enter Mineshaft` / `Click to enter!`, `Mineshaft Info!` *(Fandom, 2024)*.
  - `Fossil Excavator` *(Fandom)*: Start Excavator button ("Place your Chisel and a Suspicious Scrap in the relevant slots to start excavating! ... Slots not filled!"), `Chisel Gemstone Guide`, and before 0.24.4 `Fossil Dust Exchange` (500 Fossil Dust = 1 Suspicious Scrap). Scrap is now bought at Beryl; whether that button still exists is unchecked.
  - `Pity` menu (`/pity`); its title and lore are [unverified].
- Tab list: Crystals widget `✔ Placed` (green), `Not Placed` (yellow), `✖ Not Found` (red); mods also read `✔ Found`. Commissions `Goblin Slayer: 40%`; Forges `1) Refined Diamond: 2h 5m`, `2) LOCKED`, `EMPTY`, `Ready!`; Powders `Gemstone: 37,670`; Frozen Corpses ` Lapis: NOT LOOTED`; Pity `Glacite Mineshafts: 640/2,000`; Mining Event `Mining Event: Goblin Raid` or `Not announced`, `Ends in: 5m 30s`. The Pickaxe Ability widget's lines are [unverified].
- Entities: Powder Ghast (ghast), Golden/Diamond Goblins, Star Sentries, Treasure Hoarders, Superprotectron (iron golem), mineshaft portal holograms, Frozen Corpses (armor-stand style), treasure chests with critical-particle targets.

## Where a mod can help

1. Powder and HotM tracker (info only). Powders per hour, session totals, spend planner from the formulas above (cost = floor((n+1)^exp)), current Core level, token count and next tier XP. Relies on tab powder lines, `Heart of the Mountain` menu lore and chat gains (`+N Mithril Powder` style lines [unverified]).
2. Commission HUD and daily tracker. Reads the four commissions with percent (menu/tab widget), notifies on completion, shows the "first four per day" 900 XP bonus and Daily Grind/Daily Powder availability (`Resets in`). Add area-specific commission hints (Crystal Hollows gemstone collector type, mineshaft corpse looter).
3. Forge timers and recipe helper. Slot timers read from the `The Forge` menu or tab widget with a ready alert; recipe browser with cost from Bazaar prices (profit/hour using the durations table), Quick Forge adjusted time (min(30, 10 + 0.5L + 10*floor(L/20))).
4. Mining stat calculator and block overlay. Using block strength table: show break time, whether the block can be broken with current BP, softcap and instant-mine thresholds; highlight blocks the tool cannot break; show the best tool for a given block. Relies on held-item tooltip (Mining Speed, BP) and block ids.
5. Pickaxe ability cooldown HUD with ready sound and cooldown modifiers (Sky Mall -20%, Mineshaft Mayhem -25%, fuel tank, Pickaxe Cooldown attribute). Relies on item lore, chat; rules-wise display only.
6. Event HUD and alerts for the Dwarven Mines/Crystal Hollows (20 s warning message, 2x Powder timer, 20 min cycle, weather by the clock, Better Together player count, Raffle ticket counter, Goblin Raid kills and Superprotectron highlight).
7. Crystal Hollows tools: pass timer (6 h), lobby age (day 19 and 35), crystal status from tab list, waypoint helper for structure coordinates shared in chat, treasure chest highlight and a lockpick target indicator (displaying where particles are is gray area; auto-aim or auto-click is a rules risk), Metal Detector distance helper, heat meter, Scatha/Worm alert, Nucleus run tracker.
8. Glacite/mineshaft tools: Cold meter and campfire/Regulator warnings, mineshaft pity estimator (counter from the tab list, block values above), portal 30 s timer, corpse locator/loot tracker (keys needed per corpse type), cold-aware leave bonus calculator, time to freeze from the formula above, Suspicious Scrap probability.
9. Fossil excavator solver: shows fossil shapes against the grid and the best next click; the wiki names solver mods (18 charges guarantee). This is information assistance only if it does not click for you; auto-clicking would be a rules risk.
10. Profit and market overlays: gem tier conversion value (Flawed = 80 Rough), Perfect Gemstone forge profit, Frozen Corpse and Nucleus RNG expected value, Pristine/Fortune expected-drop calculator (formula above), HotM perk worth.
11. FPS optimizations specific to mining: reduce particle cost from Powder Ghast/Fallen Star/critical particles (hide non-target particles), cull rendering of Mining Fatigue block-damage overlays and other-player break animations, lightweight highlight rendering for gemstone veins and waypoint lines, throttle tab/menu parsing to changes only, cache block-strength lookups. Relies on client-side render hooks; no game-rule impact.
12. Rules risk (do not build): auto-mining, auto-aim at chest particles or Golden Goblins, auto-click excavator, auto Pickobulus/ability use, macros for drill refuel, any teleport automation. Hypixel allows information displays but not input automation.

## Open questions

- Exact chat text for: a finished Forge item, a completed commission, powder gains, and the Crystal Hollows closing warnings (the guide only describes "rumbling" and "the ground cracks").
- Pickaxe Ability tab widget lines, and the title and lore of the Pity menu.
- Instant-mine speed of End Stone: 900 or 1,801, MCW prints both.
- Does the Fossil Excavator menu still have an exchange button since Fossil Essence, and is the guild in the Dwarven Mines called "Ironman's Guild" or "Miner's Guild" on the sidebar?
