# Mining (Hypixel SkyBlock)

> **Out of date in places (organizer, 2026-12-21):** this file is a Fandom snapshot from 2026-12-14. Since then: 0.28 (2026-12-08) rebuilt the Gold Mine as the Golemforge and opens the Dwarven Mines after Deep Caverns Chapter IV, with no Mining XII or Rhys quest ([guides/mining-chapters.md](guides/mining-chapters.md), [guides/islands-and-travel-scrolls.md](guides/islands-and-travel-scrolls.md)). Older rules still written below: Front Loaded is still in HotM tier IV and Warm Hearted is called **Cold-Hearted** (both per the 2024-08-20 notes, [guides/heart-of-the-mountain.md](guides/heart-of-the-mountain.md)); every emissary opens at Milestone I since 0.20.6 and Milestone V/VI Mining XP is disputed (1.2M/1.6M on the Minecraft Wiki, [guides/commissions.md](guides/commissions.md)); Crystal Hollows notes are in [guides/crystal-hollows.md](guides/crystal-hollows.md). Fossil Dust became **Fossil Essence** in 0.24.4 (2026-04-28; a scrap costs 100 essence, spent at Researcher Beryl), and since 0.24.5 (2026-05-06) Helix and Claw Fossils come only from the Crystal Nucleus, so the Excavator holds six fossils ([guides/glacite-tunnels.md](guides/glacite-tunnels.md)). The guides win where the two differ.

> Sources: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Mining, Mining Speed, Block Strength, Breaking Power, Mining Fortune, Pristine, Mining Spread, Gemstone Fortune, Heart of the Mountain (+ /List, /Abilities, /UI), Commissions, Emissaries/UI, Dwarven Mines, The Forge (+ /Table, /UI), 2x Powder, Gone with the Wind, Better Together, Goblin Raid, Mithril Gourmand, Raffle, Fallen Star, Powder Ghast, Golden Goblin, Mithril/Gemstone/Glacite Powder, Crystal Hollows (+ /Special Locations), Crystal Nucleus, Fairy Grotto, Khazad-dûm, Metal Detector, Scatha, Heat, Cold, Cold Resistance, Glacite Tunnels, Glacite Mineshafts (+ /UI), Frozen Corpses, Dwarven Base Camp, Glacite Walker, Fossils, Fossil Excavator (+ /UI), Chisels, Suspicious Scrap, Drills, Gemstone Slot, Gemstone Gauntlet, Pickonimbus 2000, Bal Pet, Gold Mine, Deep Caverns, Mining Fiesta, Changelog 2025/October 10 and 15.

## Overview

Mining is a gathering skill (max level 60) built around two systems: a custom block-breaking system on "Mining Islands" (stats Mining Speed and Breaking Power replace vanilla tool speed), and the Heart of the Mountain (HotM) skill tree, which is fed by three powders. Progression, in order:

1. Coal Mine, Gold Mine (Mining 1), Deep Caverns (Mining 5): vanilla-style ores, early gear.
2. Dwarven Mines (since 0.28 after Deep Caverns Chapter IV, talk to Rhys in the Diamond Reserve; before that Mining 12 and his quest): Mithril, Titanium, commissions, events, the Forge (HotM 2), Mithril Powder.
3. Crystal Hollows (HotM 4): gemstones, Gemstone Powder, treasure chests, Crystal Nucleus runs, Perfect Gemstone forging.
4. Dwarven Base Camp and Glacite Tunnels (HotM 7): Glacite, Umber, Tungsten, Glacite Powder, cold mechanic, Glacite Mineshafts (instanced), Frozen Corpses, fossils.

Mining Islands (custom mining): Gold Mine, Deep Caverns, Dwarven Mines, Crystal Hollows, Glacite Mineshafts, The End, Crimson Isle, Kuudra's Hollow. Mining Speed and Breaking Power do not apply on Private Island, Garden, Park, Hub, Farming Islands, Catacombs (these use vanilla breaking). The server gives permanent Mining Fatigue on custom-mining islands so it can drive break animations itself; breaking time is therefore server-side (ping adds 1-2 ticks).

Current state (Dec 2026): the HotM tree was fully reworked in 0.20.6 (Peak of the Mountain renamed Core of the Mountain, many perks renamed/moved/removed, Vein Seeker replaced by Tunnel Vision). HotM reset has been free since 2025-07-08. Pity systems: Glacite Mineshaft pity since 0.20.1, `/pity` menu added 0.23.5 (2025-10-15). The old Dwarven Mines pages in memory (Powder Ghast Puncher commission, Goblin Killer/Star Powder perks, 5-hour pass) are outdated.

## Mechanics

### Skill, levels and rewards
- Total Mining XP: 3,022,425 (L25), 55,172,425 (L50), 111,672,425 (L60).
- Spelunker (level reward): +4 Mining Fortune per level, max +240 at L60 (the old "ore multiplier" claim is wrong). Defense rewards total 36 (L25), 86 (L50), 106 (L60). Cumulative SkyBlock XP 200 / 700 / 1,000, coins 1.33M / 17.26M / 27.17M.
- Access: Gold Mine L1, Deep Caverns L5, Dwarven Mines and Crystal Hollows L12 (plus quests/HotM). Many reforge stones unlock at set levels (e.g. L14 Dwarven Treasure, L15 Diamonite, L18 Pure Mithril, L20 Titanium Tesseract, L21 Dwarven Geode, L24 Gleaming Crystal, L26 Petrified Starfall, L27 Blazen Sphere, L30 Amber Material/Frigid Husk/Jaderald).
- Glacite Armor full set (Expert Miner): +2 Mining Speed per Mining level.
- XP per block: cobblestone 1, sand 3, end stone 3, coal ore 5, iron 5, gold ore 6, lapis/redstone 7, emerald 9, diamond ore 10, diamond block 15, obsidian 20, Dwarven Gold 20, Mithril 45, Gemstone 70, Titanium 100.
- Mining Wisdom boosts: Seasoned Mineman (HotM), Silverfish pet, Mining Fiesta (Cole's whole term since patch 0.27.2 of 2026-10-06: +25, with +25 % Mining Fortune instead of double drops, and Refined Minerals and Glossy Gemstones five times rarer than before; their exact odds are unpublished), Booster Cookie, XP potion.

### Block breaking (formulas)
- Break time (ticks, 1 tick = 0.05 s, rounded to nearest): `ticks = round(BlockStrength * 30 / MiningSpeed)`.
- Softcap: damage per tick is capped at 7.5x block strength, so minimum is 4 ticks (0.2 s). Mining speed needed to reach softcap: `ceil(20/3 * strength)`.
- Instant mining (breaks within one tick, ignoring the softcap): needs Mining Speed >= 30 x strength (60 x strength for ores).
- Block strength examples (strength / softcap / instant): Netherrack 8/54/240; Stone 15/101/450; Cobblestone 20/134/600; Hard Stone 50/334/1,500; Dark Hard Stone 100/667/3,000; End Stone 30/201/1,800; Obsidian 500/3,334/30,000; vanilla ores 30/201/1,800; Pure ores 600/4,001/36,000; Gray Mithril 500/3,334; Green Mithril 800/5,334; Blue Mithril 1,500/10,001; Titanium 2,000/13,334; Tungsten and Umber 5,600/37,334; Glacite 6,000/40,001; Ruby 2,300; Jade/Amber/Amethyst/Sapphire/Opal 3,000; Topaz 3,800; Jasper 4,800; Onyx/Aquamarine/Citrine/Peridot 5,200 (the high-end values are marked unconfirmed on the wiki).
- Mining Speed has no cap. Sources: pickaxe/drill base, Efficiency (up to +110, Stonk +130, +210 with Silex), reforges, armor/equipment, HotM perks, pets, Amber gemstones, Polarvoid books, Titanium Talisman line (+15/30/45/60), events, Haste potions.
- Ore-specific speeds (Mithril Golem pet, Mithril Pickaxe line) are not boosted by the Mining Speed Boost ability.
- Reported maximum visible Mining Speed on the wiki: about 8,990 without multipliers/temporary bonuses, 42,160 with everything.

### Breaking Power (BP) per block
| BP | Blocks |
| --- | --- |
| 1 | Coal ore, cobblestone, end stone, nether quartz ore, netherrack, stone, Chloronite |
| 2 | Iron ore, lapis ore |
| 3 | Pure coal/iron/lapis/diamond/emerald/gold/redstone, diamond ore, emerald ore, gold ore, redstone ore |
| 4 | Hard Stone, Mithril ore, Obsidian |
| 5 | Titanium ore |
| 6 | Ruby gemstone block/shard |
| 7 | Amber, Amethyst, Jade, Opal, Sapphire |
| 8 | Sulphur ore, Topaz |
| 9 | Umber, Tungsten, Glacite blocks; Jasper, Aquamarine, Onyx, Citrine, Peridot |

(The old note "Mithril needs 4, Titanium 5" is confirmed.) Tools: Wooden/Golden/Pioneer/Stonk 1; Rookie/Stone 2; Iron/Promising 3; Diamond/Lapis 4; all Mithril pickaxes (Fractured, Bandaged, Mithril, Refined) 5; Titanium line 5-6 (item tooltips) ; Bingonimbus 7; Pickonimbus 2000 and Gemstone Gauntlet 8; Zoom 10. Drills: Mithril SX-R226 5, SX-R326 6, Titanium DR-X355 7, X455 8, X555/X655 9, Ruby TX-15 7, Gemstone LT-522 8, Topaz KGR-12 9, Jasper X 9, Divan's Drill 10. Pocket Iceberg (Scraped reforge) +1 BP; Maniac Miner ability +1 BP. BP also raises damage dealt to Glacial mobs (Glacite Walker/Bowman/Caver/Mage/Mutt) with pickaxe/drill/gauntlet. Hitting a block you cannot break shows how much BP is needed.

### Fortune family
- Mining Fortune: 100 = one guaranteed extra drop, remainder is chance for the next (130 = 2x guaranteed, 30% for 3x). Does not apply to Stone but does to Cobblestone. Variants stack additively: Block Fortune, Ore Fortune, Dwarven Metal Fortune (Mithril/Titanium; Tungsten/Umber via Metal Head), Gemstone Fortune (applies only to gemstones, shown max 589).
- Gemstone Fortune sources: Gem Lover (HotM), Front Loaded (tier IV, x3 Gemstone Powder, +150 Gemstone Fortune and +250 Mining Speed on the first 2,500 gems a day; still in the tree per the 2024-08-20 notes), drills (Ruby 60, Gemstone 80, Topaz 100, Jasper 120, Scatha pet +125 on drills), Lapidary enchant (+10 to +50 and +20 to +100 Mining Speed on gemstones), Jungle Amulet +10, Dwarven O's Gemstone Grahams (+2 each, max +10).
- Pristine (stat, symbol shown as sparkle): each point is +1% chance per Rough gem mined to upgrade it to Flawed (Flawed is 80 Rough worth of value, per the commission note). Applied after Mining Fortune, and Fortune then applies to the resulting Flawed gems. Expected drop = `Base * (1 + MF/100) * (1 + Pristine * 0.79)`. Sources: Prismatic enchant (0.5 per level, max 2.5), Topaz gemstones in slots (Perfect Topaz +2 to +2.2), Armor of Divan with Topaz, Mining Master (HotM, 0.1-1.1), Bal pet (+2/+3 in Magma Fields), Glacite Golem pet (+1 per corpse looted in the current mineshaft), Pendant of Divan (+0.25 in mineshafts). Gems from Pristine do not progress Gemstone collection commissions. Wiki max total 21.35.
- Mining Spread (symbol quarter-blocks; cap 10,000): value <= 100 is the percent chance an adjacent block also breaks; above 100 the leading digits are guaranteed extra blocks and the last two digits are the chance of one more (145 = 1 guaranteed + 45% for another; 1231 = 12 guaranteed + 31%). Disabled on Private Island. Efficient Miner (HotM) gives +3 to +303 (not on gemstones); Mole gives +50 to +401.76 only on Hard Stone; Armadillo pet adds +300 on Hard Stone; Sheer Force ability +200. Extra blocks from Efficient Miner do not use drill fuel. Mole and Efficient Miner do not trigger inside protected Crystal Hollows structures (the ones that house crystals).
- Mining Wisdom raises Mining XP; Cold Resistance, Heat Resistance are stats for the two environmental hazards below.

### Heart of the Mountain (current tree, post-0.20.6 rework)
Unlock: before 0.28 Rhys' quest (15 of any enchanted ore), now with the Dwarven Mines ([guide](guides/mining-chapters.md)). Open via SkyBlock Menu, the Mining skill menu, or `/hotm` (also inside Dwarven Mines/Crystal Hollows). Tier XP: T1 0; T2 3,000; T3 12,000; T4 37,000; T5 97,000; T6 197,000; T7 347,000; T8 557,000; T9 847,000; T10 1,247,000 (cumulative; per-tier 3k, 9k, 25k, 60k, 100k, 150k, 210k, 290k, 400k). Each tier also gives SkyBlock XP (e.g. T4 75, T5 90, T7 130).

HotM XP sources: commissions (Dwarven Mines 100 at tier 1, 200 at tier 2, 400 from tier 3; Crystal Hollows 400; Glacite Tunnels 750), events, Crystal Nucleus runs (800). First 4 commissions each day give +900 HotM XP while tier < 10; at tier 10 they give powder instead (+1,600 Mithril, +3,200 Gemstone or +4,000 Glacite). Commissions reset at midnight server time (ET).

Tier rewards seen in the menu: T4 grants 2 tokens, +1 forge slot, access to Crystal Hollows; T5 2 tokens + forge slot (Core of the Mountain is available from tier 5); T7 3 tokens + forge slot. Total maximum build costs per wiki: 12,808,220 Mithril, 32,550,666 Gemstone, 37,479,533 Glacite Powder and 45 tokens, but not everything can be unlocked. Powder cap per type: 2 billion. Reset: no cost, returns spent powder and tokens, keeps tier and Core levels (powder put into Core is not refunded); not possible if the only unlocked perk is Mining Speed. Perk levels get +1 from a Blue Cheese Goblin Omelette drill part (shown as the "max with Blue Cheese" row).

Perk formulas use **destination level n**. Level 1 costs one token and no powder for ordinary perks.
From paid level L ≥ 1 the next standard step costs `floor((L+2)^e)`. Sum individually rounded
steps from n = 2 through L for spent powder. Ignore the Blue Cheese bonus.
Core follows its separate schedule below. With Efficient Miner at 100, the table plus Core
reproduces all three wiki totals above exactly. This checks the indexing but individual prices
and caps still need a menu capture. The displayed cap and next price take priority.

| Tier | Perk (max lvl) | Effect | Cost formula |
| --- | --- | --- | --- |
| 1 | Mining Speed (50) | +20 Mining Speed per level | (n+1)^3 [Mithril] |
| 2 | Mining Speed Boost (3), Pickobulus (3) | pickaxe abilities, see below | tokens |
| 2 | Precision Mining | particle target on ores/metals: +30% speed when aimed | token |
| 2 | Mining Fortune (50) | +2 MF per level | floor((n+1)^3.05) [Mithril] |
| 2 | Titanium Insanium (50) | 2.1% to 7.1% chance Mithril turns to Titanium | floor((n+1)^3.1) [Mithril] |
| 3 | Luck of the Cave (45) | rare-occurrence chance (golden goblin, powder ghast, fallen star) +15% to +51% in Dwarven Mines; needs Mining Speed Boost | floor((n+1)^3.07) [Mithril] |
| 3 | Efficient Miner (100) | Mining Spread +3 to +303 | floor((n+1)^2.6) [Mithril] |
| 3 | Quick Forge (20) | forge time -10.5% to -30% (30% at 20; formula min(30, 10 + 0.5 lvl + 10*floor(lvl/20))) | floor((n+1)^3.2) [Mithril] |
| 4 | Sky Mall | random buff each SkyBlock day (weights below) | token |
| 4 | Old School (20) | Ore Fortune +5 per level (max 105 with Blue Cheese) | floor((n+1)^4) [Gemstone] |
| 4 | Professional (140) | +55 to +755 Mining Speed on gemstones (50 + 5/level) | floor((n+1)^2.3) [Gemstone] |
| 4 | Mole (200) | +50 to +401.76 Mining Spread on Hard Stone | floor((n+1)^2.17883) [Gemstone], unverified |
| 4 | Gem Lover (20) | Gemstone Fortune 20 + 4/level (24-104) | floor((n+1)^4) [Gemstone] |
| 4 | Seasoned Mineman (100) | Mining Wisdom +5.1 to +15.1 | floor((n+1)^2.3) [Gemstone] |
| 5 | Daily Grind | first daily commission per island: +500 powder x HotM level | token |
| 5 | Core of the Mountain (10) | see table below | powder, irreversible |
| 5 | Daily Powder | first ore of the day: +500 powder x HotM level of that type | token |
| 6 | Tunnel Vision, Maniac Miner | pickaxe abilities | tokens |
| 6 | Blockhead (20) | Block Fortune +5 per level | floor((n+1)^4) [Gemstone] |
| 6 | Subterranean Fisher (40) | Fishing Speed 5 + 0.5/lvl, Sea Creature Chance 1 + 0.1/lvl on Mining Islands (UI: Crystal Hollows and Glacite Tunnels after 0.21.1 on all islands) | floor((n+1)^3.07) [Gemstone] |
| 6 | Keep It Cool (50) | Heat Resistance +0.4 per level (max 20.4) | floor((n+1)^3.07) [Gemstone] |
| 6 | Lonesome Miner (45) | Strength, Crit Chance, Crit Damage, Defense, Health x +5% to +27.5% on Mining Islands | floor((n+1)^3.07) [Gemstone] |
| 6 | Great Explorer (20) | treasure chest chance +20% to +100% in Crystal Hollows, 1-5 fewer locks | floor((n+1)^4) [Gemstone] |
| 7 | Speedy Mineman (50) | +40 Mining Speed per level (max 2,040 with Blue Cheese) | floor((n+1)^3.2) [Gemstone] |
| 7 | Powder Buff (50) | +1% to +51% powder from every source (3% shown per level per formula note) | floor((n+1)^3.2) [Gemstone] |
| 7 | Fortunate Mineman (50) | +3 Mining Fortune per level (max 153) | floor((n+1)^3.2) [Gemstone] |
| 8 | Miner's Blessing | +30 Magic Find on all Mining Islands | token |
| 8 | No Stone Unturned (50) | Suspicious Scrap chance in mineshafts +0.5% per level | floor((n+1)^3.05) [Glacite] |
| 8 | Strong Arm (100) | +5 Mining Speed per level when mining Tungsten/Umber | floor((n+1)^2.3) [Glacite] |
| 8 | Steady Hand (100) | Gemstone Spread +0.1 per level in mineshafts | floor((n+1)^2.6) [Glacite] |
| 8 | Cold-Hearted (50; renamed from Warm Hearted 2024-08-20) | Cold Resistance +0.4 per level | floor((n+1)^3.1) [Glacite] |
| 8 | Surveyor (20) | mineshaft find chance in Glacite Tunnels +0.75% per level | floor((n+1)^4) [Glacite] |
| 8 | Mineshaft Mayhem | random buff on entering a mineshaft | token |
| 9 | Metal Head (20) | Dwarven Metal Fortune +5 per level (Tungsten/Umber) | floor((n+1)^4) [Glacite] |
| 9 | Rags to Riches (50) | Mining Fortune +4 per level in mineshafts | floor((n+1)^3.05) [Glacite] |
| 9 | Eager Adventurer (100) | Mining Speed +4 per level in mineshafts | floor((n+1)^2.3) [Glacite] |
| 10 | Gemstone Infusion, Sheer Force | pickaxe abilities | tokens |
| 10 | Crystalline (50) | chance mineshaft contains a Crystal +0.5% per level | floor((n+1)^3.3) [Glacite] |
| 10 | Gifts from the Departed (100) | +0.2% per level chance of an extra item when looting a corpse | floor((n+1)^2.45) [Glacite] |
| 10 | Mining Master (10) | Pristine +0.1 to +1.1 | (n+7)^5 [Glacite], unverified |
| 10 | Dead Man's Chest (50) | +1% per level chance to spawn 1 extra Frozen Corpse | floor((n+1)^3.2) [Glacite] |
| 10 | Vanguard Seeker (50) | +1% per level on Fairy (Vanguard) mineshaft weight | floor((n+1)^3.1) [Glacite] |

Some max levels above are inferred from the UI ("Level 1/20" etc.) or per-level formulas; the HotM menu is authoritative. Perk costs per tier are paid in Mithril (tiers 1-3), Gemstone (4-7) or Glacite Powder (8-10).

Sky Mall buffs (rolled every SkyBlock day, per player): +100 Mining Speed, +50 Mining Fortune, +15% powder, -20% ability cooldown (each 22.73% chance, weight 5); 10x Golden/Diamond Goblin chance, 5x Titanium drops (each 4.55%, weight 1). The wiki note says the 15% powder buff does not apply to chests.

Mineshaft Mayhem buffs (equal 20%): +5% Suspicious Scrap chance, +100 Mining Fortune, +200 Mining Speed, +10 Cold Resistance, -25% pickaxe ability cooldown.

Core of the Mountain levels:
| Lvl | Cost | Reward |
| --- | --- | --- |
| 1 | free at tier 5 | +1 token, +25 SB XP |
| 2 | 50,000 Mithril | +1 token |
| 3 | 100,000 Mithril | +1 commission slot |
| 4 | 200,000 Gemstone | +1 Mithril Powder per Mithril mined |
| 5 | 300,000 Gemstone | +1 token |
| 6 | 400,000 Gemstone | +2 Gemstone Powder per gemstone mined |
| 7 | 500,000 Gemstone | +1 token |
| 8 | 750,000 Glacite | +3 Glacite Powder per Glacite mined |
| 9 | 1,000,000 Glacite | +10% Glacite Mineshaft spawn chance |
| 10 | 1,250,000 Glacite | +2 tokens |
(Forge slots come from HotM tiers 2 (start with 2), 3, 4 and, per the Forge page, Core level 2 in older text; UI shows T4, T5 and T7 each give a slot, so the slot count is best read from the Forge menu: up to 7 slot buttons exist.)

Pickaxe abilities (one active at a time; right-click; cooldown starts on use, persists across lobby swaps, resets to 0 when entering a mineshaft; abilities on Core/Blue Cheese upgrades only, not powder):
| Ability | Tier | Effect | Cooldown |
| --- | --- | --- | --- |
| Mining Speed Boost | 2 | +200%/250%/300% Mining Speed for 10/15/20 s | 120 s |
| Pickobulus | 2 | throw pickaxe, explosion mines all ores within 3 blocks | 60/50/40 s |
| Tunnel Vision | 6 | +30/40/50% rare-occurrence chance (Golden Goblins, Fallen Stars, Powder Ghasts, Worms, Mineshafts) for 30 s | 120/110/110 s |
| Maniac Miner | 6 | +1 BP and stacking +5/10/15 Mining Fortune per block for 25/30/35 s; 20 mana per block | 60 s |
| Gemstone Infusion | 10 | +100% effectiveness of gemstones in drill slots for 20/25/30 s | 120 s |
| Sheer Force | 10 | +200 Mining Spread for 20/25/30 s | 120 s |
Cooldown reducers: Sky Mall -20%, Mineshaft Mayhem -25%, drill fuel tanks 2/4/6/10%, Bal pet Chimney -10%.

Powder facts: Mithril Powder from Mithril blocks 1 (gray/cyan clay), 2 (prismarine), 5 (light blue wool) base; Golden Goblin 200, Diamond Goblin 400, Mithril Grubbers 250/500/1,000/5,000, Powder Ghast 50-100 per hit (page text says 100-250), plus commissions, events, Fetchur, Puzzler, Dark Monolith, Nucleus at tier 10. Gemstone Powder from gemstones, Crystal Hollows chests/commissions, Nucleus (2,000-7,000 at tier 10 instead of HotM XP). Glacite Powder from Glacite, commissions, Frozen Corpses, fossil dust events, donating fossils to Dr. Stone (30,000 each, +60,000 for all 8). Buffs are additive except attributes and 2x Powder: Powder Buff, Sky Mall, Spicy Goblin Omelette (+20%), pets (Mithril Golem, Scatha, Glacite Golem up to +20%), Mithril drills +20/+40%, gemstone drills +5/10/15/20%, Royal equipment reforge +15% from Dwarven Mines events, Powder Pumpkin +15% for 1 hour, Fallen Star +2 per Mithril.

### Commissions
- Issued by the King in the Royal Palace and by emissaries; completed tasks reward Mining XP, HotM XP and powder. Start with 2 slots, third after 100 commissions (Milestone III), another via Core level 3. Slots 1&3 and 2&4 share quest pools, no duplicates. Crystal Hollows has a separate set of 4; Glacite Tunnels uses Emissary Lissandra.
- Rewards: Dwarven Mines 5-10k Mining XP, 500 Mithril Powder (1,000 at HotM 10); Crystal Hollows 10-20k XP, 1,000 Gemstone Powder (2,000 at HotM 10); Glacite Tunnels 12.5-25k XP, 1,500 Glacite Powder (3,000 at HotM 10).
- Milestones: I (5 completed) Emissaries Carlton (Rampart's Quarry) and Ceanna (Cliffside Veins), +100k XP; II (25) Wilson (Royal Mines), Lilith (Lava Springs), +200k; III (100) Fraiser (Upper Mines), Eliza (Dwarven Village), +1 slot, +400k; IV (250) Travel Scroll to Dwarven Mines, +800k; V (500) Royal Pigeon, +1.6M; VI (750) Travel Scroll to the Crystal Nucleus, +2.4M.
- Dwarven Mines list (area chosen from Cliffside Veins, Lava Springs, Rampart's Quarry, Royal Mines, Upper Mines): Glacite Walker Slayer (50), Goblin Slayer (100), Mithril Miner (350), [Area] Mithril (250 in area), Titanium Miner (15), [Area] Titanium (10 in area), Treasure Hoarder Puncher (damage 10 times), Goblin Raid (participate), Goblin Raid Slayer (20 goblins during raid), Golden Goblin Slayer (1), Raffle (participate), Lucky Raffle (20 tickets), Star Sentry Puncher (10 punches), 2x Mithril Powder Collector (500 powder during 2x Powder). Starter set: First Event, Mithril Miner (50 then 150 then 350), Titanium Miner (2), Mines Slayer (50 creatures). Removed: Powder Ghast Puncher.
- Crystal Hollows list: [Gemstone] Collector (1,000; types Amber, Amethyst, Jade, Ruby, Sapphire, Topaz), Automaton Slayer (13 in Precursor Remnants), Sludge Slayer (25 in Jungle), Team Treasurite Member Slayer (13 in Mithril Deposits), Goblin Slayer (13 in Goblin Holdout), Yog Slayer (13 in Magma Fields), Chest Looter (3 chests), Thyst Slayer (5 in Jungle), Hard Stone Miner (1,000), [Gemstone] Crystal Hunter, Boss Corleone Slayer (1).
- Glacite Tunnels list: [Material] Collector (1,500; Aquamarine, Citrine, Glacite, Onyx, Peridot, Tungsten, Umber), Mineshaft Explorer (1), Corpse Looter (2), Scrap Collector (1), Maniac Slayer (10 Maniacs in mineshafts).
- Notes: Compact and Efficient Miner count toward collection commissions; Pristine counts only Flawed drops as one each. Commission Mining XP is multiplied by XP boosts, milestone XP is not.

### Dwarven Mines
- Sub-areas: Dwarven Village (Rhys, Bubu pickaxes, Bulvar tier-12 mining minions, Banker Broadjaw, Lumina, Fragilis, Geo/gemstone grinder), The Forge, Forge Basin, Gates to the Mines, Palace Bridge, Royal Palace, Royal Mines, Aristocrat Passage, Hanging Court, Divan's Gateway, Far Reserve, Goblin Burrows, Miner's Guild, Great Ice Wall, The Mist, Abandoned Quarry, Grand Library, Barracks of Heroes, Lava Springs, Cliffside Veins, Rampart's Quarry, Upper Mines, The Lift, Royal Quarters. Rail system (Station Master / Ticket Masters) for a small fee. Gwendolyn sells the Crystal Hollows pass. Travel Scroll to the Forge: fast travel requires Mining 15; `/warpforge` needs a consumed scroll; Fred can be called via Abiphone.
- Mobs: Goblin family (Weakling, Knifethrower, Fireslinger, Murderlover, Pitfighter, Creeperlobber, Superprotectron), Ice Walkers/Glacite Walkers (Great Ice Wall, 888 HP, 1,000 defense, take pickaxe damage scaling with BP), Golden/Diamond Goblin, Powder Ghast, Star Sentry, Treasure Hoarder, Ghost (The Mist).
- Golden Goblin: 1/50 from a thrown Goblin Egg, 1/1,000 (0.1%) per ore mined (Mithril/Gemstone/Titanium/Dwarven Gold), 1/10,000 per Hard Stone; despawns after 30 s; drops 500 Mithril Powder (wiki table says 200 base); Luck of the Cave, Tunnel Vision and Sky Mall raise chances. Message: "A Golden Goblin has spawned!".
- Events happen about every 20 minutes (Active, Passive, Random). A chat notice comes 20 s before.
| Event | Type | Details |
| --- | --- | --- |
| 2x Powder | Passive | all three powders doubled (also from commissions, Daily Powder even though message shows the base amount) |
| Gone with the Wind | Passive | 15 min; facing the wind gives +300 (green ≈) or +600 (dark green ≈) Mining Speed, 0 for white; scoreboard/compass shows wind |
| Better Together | Passive | 20 min; +250 Mining Speed and +20 Mining Fortune per player in your zone, max 5 players |
| Mithril Gourmand | Active | 10 min; Don Expresso wants 200 Tasty Mithril, 10+ personally for rewards, 2x rewards if 200 delivered; `/tptodonexpresso`; rewards 10k Mining XP, 40 HotM XP, 20,000 Mithril Powder, 50 powder per delivered item |
| Raffle | Active | tickets spread around Royal Palace/Divan's Gateway/Far Reserve; min about 5 players; deposit 10-40 tickets; 3 random winners get 3x; base 10,000 Mithril Powder since 2025-10-10, +10 per ticket |
| Goblin Raid | Active | kill 1,000 goblins (end message says 2,250) in 10 min; Superprotectrons count 10 kills; 25+ kills for bonus; success 20k Mining XP, 100 HotM XP, 1,000 Mithril Powder; fail bonus 10k XP, 50 HotM XP, 500 powder; 50 powder per kill |
| Fallen Star | Random | ~5 min 40 s; ore and Mithril Powder +2 per block (additive, after multipliers), Starfall drops, Star Sentries; crash locations Royal Mines, Far Reserve, Goblin Burrows, Upper Mines, Rampart's Quarry, Great Ice Wall, Cliffside Veins |
| Powder Ghast | Random | at Divan's Gateway, Rampart's Quarry, Cliffside Veins or Forge Basin; immune to melee ("The Powder Ghast is immune to melee damage! Try arrows!"); 100-250 powder per arrow hit |
- Fairy souls: 11 listed in the Dwarven Mines.

### The Forge
- Requires HotM 2; recipes unlock at HotM tiers 2-10. Slots appear as "Slot #1".."Slot #7" in the menu. Processes cannot be cancelled. Quick Forge reduces durations (max 30%); mayor Cole's Molten Forge perk gives a further 25% for processes started during his term. Upgrading an item (drills, lantern) in the Forge keeps its reforge/enchants. A mini Forge also exists in the Crystal Hollows.
- Recipes by HotM requirement (cost, time). Refining: Refined Diamond (2 Enchanted Diamond Block, 8 h), Refined Mithril (160 Enchanted Mithril, 6 h), Refined Titanium (16 Enchanted Titanium, 12 h), Refined Tungsten and Refined Umber (160 enchanted, 1 h, need Tungsten/Umber collection III). Tier 2: Fuel Canister (2 Ench. Coal Block, 10 h), Bejeweled Handle (3 Glacite Jewel, 30 s), Drill Motor (1 Ench. Iron Block, 3 Ench. Redstone Block, 1 Golden Plate, 10 Treasurite, 1 d 6 h at tier 3), Golden Plate (2 Ench. Gold Block, 5 Glacite Jewel, 1 Refined Diamond, 6 h), Mithril Plate (5 Refined Mithril, 1 Golden Plate, 1 Ench. Iron Block, 1 Refined Titanium, 18 h), Gemstone Mixture (4 Fine each of Jade/Amber/Amethyst/Sapphire + 320 Sludge Juice, 4 h, tier 4), Perfect gemstones (5 Flawless + the matching Crystal, 20 h; tier 5 for Jasper/Ruby/Jade/Sapphire/Amber/Topaz/Amethyst/Opal, tier 7 for Onyx/Citrine/Aquamarine/Peridot), Perfect Plate (Umber+Tungsten+Mithril Plate, 30 min, tier 10), Glacite Amalgamation (4 Fine each of the Glacite gems + 256 Ench. Glacite, 4 h), Diamonite (3 Refined Diamond, 6 h), Pocket Iceberg (5 Glacite Jewel, 6 h), Power Crystal (256 Starfall, 2 h), Dwarven Geode (128 Ench. Cobblestone + 64 Treasurite, 6 h), Petrified Starfall (512 Starfall, 6 h), Pure Mithril (2 Refined Mithril, 6 h), Titanium Tesseract (1 Refined Titanium + 16 Ench. Lapis, 6 h), Scorched Topaz (128 Ench. Hard Stone + Flawless Topaz, 6 h, tier 5), Gleaming Crystal (32 Glossy Gemstone + Refined Mithril + 2 Refined Diamond, 6 h), Amber Material (12 Fine Amber + Golden Plate, 6 h), Frigid Husk (4 Glacite Amalgamation + Flawless Onyx, 6 h), Mithril equipment and Titanium equipment (3 Ench. Mithril, 1 h; Titanium versions 4.5 h need 16 Refined Mineral), Beacons II-V (20 h, 1 d 6 h, 1 d 16 h, 2 d 2 h), Titanium Talisman/Ring/Artifact/Relic (14 h, 20 h, 1 d 12 h, 3 d), Travel Scroll to the Dwarven Forge (48 Mithril, 80 Titanium, 16 Ench. Ender Pearl, 25k coins, 5 h), Travel Scroll to the Base Camp (Flawless Onyx, 16 Ench. Pearl, 500k, 10 h), Tungsten/Umber Plate (4 Refined + Glacite Amalgamation, 3 h, tier 7), Tungsten/Umber Key (192 Ench. + Handle, 30 min), Chisels (see fossils), Dwarven Handwarmers/Metal Talisman/Portable Campfire/Tungsten Regulator (tier 8), Pendant of Divan (Shattered Locket + Perfect Plate + 10 Divan Fragment, 7 d, tier 10), Relic of Power (Artifact of Power + 4 Perfect Plate, 8 h, tier 10), Skeleton Key (tier 10), Secret Railroad Pass (Flawless Ruby, 2 Refined Mithril, 8 Corleonite, 30 s, tier 7 + talk to Dulin).
- Drills: Mithril SX-R226 (Drill Engine, 3 Refined Mithril, Fuel Tank, 4 h, tier 3), SX-R326 (30 s, tier 4), Ruby TX-15 (1 h, tier 3), Gemstone LT-522 (30 s, tier 4), Titanium DR-X355 (2 d 16 h, tier 5), X455/X555/X655 (30 s each, tier 5/5/6), Topaz KGR-12 (tier 5), Jasper X (tier 6), Divan's Drill (Divan's Alloy + DR-X655 + 50M coins, 2 d 12 h, tier 7); parts: Mithril-Infused Fuel Tank 10 h, Titanium-Infused 1 d 1 h, Gemstone Fuel Tank 30 h, Perfectly-Cut 2 d 2 h, engines Mithril-Plated 15 h, Titanium-Plated 1 d 6 h, Ruby-Polished 20 h, Sapphire-Polished 20 h, Amber-Polished 2 d 2 h, omelettes Goblin 18 h, Pesto/Sunny Side/Spicy 20 h (tier 4/6/5), Blue Cheese 20 h (tier 6).
- Pets: Ammonite (Helix Fossil + 300k, 3 d, tier 3), Mole (Claw Fossil + 300k, 3 d, tier 3), T-Rex, Spinosaurus, Goblin, Ankylosaurus, Penguin, Mammoth (fossil + Flawless gem, 7 d, tier 7). Divan armor pieces 23 h each (tier 6). Gemstone equipment (Amethyst Gauntlet, Jade Belt, Sapphire Cloak, Amber Necklace: 32 Glossy Gemstone + 2 Flawless, 24 h, tier 5).
- Item stats (drills): see section Drills below.

### Crystal Hollows
- Entry: HotM 4. Pass from Gwendolyn for 10,000 coins lasts 6 hours (the timer runs outside the Hollows too); permanent free access after Dulin's quest (HotM 7 and Secret Railroad Pass line). Ender pearls into the Hollows kick you out with "You have been teleported out of the Crystal Hollows because you did not have a valid pass!".
- Structure: 621x157x621 bedrock-bounded map, the same tunnel layout in every lobby, special locations randomized per lobby, Nucleus at the exact centre (about 512/106/512). Blocks become air when mined (no bedrock replacement). Hard Stone replaces Stone. Ores auto-smelt. Raised yields: coal 4, lapis 9, redstone 22, emerald 4, diamond 4.
- Five main regions, each with a gemstone and a crystal task: Jungle (Amethyst; Jungle Temple parkour with a Jungle Key from the Key Guardian; Odawa village; Sludges, Kalhuiki), Mithril Deposits (Jade; Mines of Divan with Metal Detector treasure hunt and Keepers; Team Treasurite, Boss Corleone), Precursor Remnants (Sapphire; Lost Precursor City with all 6 Automaton Parts or Precursor Apparatus; Automatons), Goblin Holdout (Amber; Goblin Queen's Den, give any goblin egg to King Yolkar unseen), Magma Fields (Topaz; Khazad-dûm, defeat Bal; below Y=64). Ruby is everywhere; Jasper only in three Fairy Grottos per lobby (1/200 fairy soul fishing, twice) and later mineshafts. Wishing Compass points to Khazad-dûm; Ruby and Jasper crystals come from chests/butterflies/Nucleus and are used only for forging.
- Heat (Magma Fields and Khazad-dûm, shown in the sidebar): +0.1 per tick in Magma Fields, +0.2 in Khazad-dûm, +1 from fire, +3 from lava, +1 per tick above 90; decreases 1/s outside, 5/s in water, 10 from a water bottle; at 100 you take increasing true damage; Heat Armor gives full immunity; Heat Resistance slows gain; Bal pet reduces by 4 per kill.
- Worms/Scatha: 1/600 per break in a 2-high tunnel line, 80% Worm, 20% Scatha, 30 s cooldown; message "You hear the sound of something approaching..."; Scatha drops Fine gems, Worm Membrane, pet 0.04-0.24%.
- Treasure and loot chests: mined treasure chests spawn rarely (not near the bedrock wall), open by hitting the critical-particle target 5 times in a row (aim slightly above the particles; a ping sounds on hit), last about 1 min; loot chests in structures give about 2x gemstones/powder and always contain the same items per lobby; 3-6 rolls per chest, 5% rare chest; Crystal Serendipity attribute can double ("SERENDIPTOUS! Your Crystal Serendipity attribute doubled your rewards!"). Great Explorer perk lowers locks and raises chance; Metal Detector shows "TREASURE" with a distance counter on the action bar.
- Crystal Nucleus: five crystals (Jade, Amber, Amethyst, Sapphire, Topaz) placed on statues give a Crystal Loot Bundle with 14-20 rolls, one Fine of each main gem, and 800 HotM XP (or 2,000-7,000 Mithril/Gemstone Powder at HotM 10); Mole pet +1 roll, Diamond essence "High Roller" +1. Chat: "✦ You placed the <type> Crystal! Keep exploring the Crystal Hollows to find the rest!" and "You've earned a Crystal Loot Bundle!". There is a Nucleus RNG Meter (menu path Skills > Mining > HotM > RNG Meter; 1,000 Nucleus XP per run; weight multiplier 1 + min(2*stored/required, 2)). Notable drop chances per roll: Pickonimbus 2000 3.26%, Helix Fossil 1.3%, Divan's Alloy 0.0055%, Quick Claw 0.016%, Flawless Jasper 0.0016%.
- Structures: roughly 100+ small structures (Trapped Throne, Dragon Skull, Tavern copy, Dark Auction copy, Spider's Den tower, Abandoned Lift, Ruby Bridge, Dragon's Lair, Miniature Forge, Giant Campfire topaz, Precursor Throne Hall rich in Sapphire). The reset/cave-in schedule is not described in the wiki snapshot (the older "5 hour server reset" claim is unverified; the pass lasts 6 h).

### Glacite Tunnels, Base Camp and cold
- Dwarven Base Camp (beyond the Great Ice Wall): requires HotM 7, Dulin's quest, forge a Secret Railroad Pass, give it to a Ticket/Station Master. NPCs: Dr. Stone (Fossil Research Center), Cold Enjoyer, Emissary Lissandra, Scardius, Scout Plinius, Sor'Hen. Campfire removes 20 Cold per second. Zone hints: "Talk to Dr Stone.", "Talk to Pilnius.", "Talk to Sor'Hen.", "Enter the Glacite Tunnels.".
- Cold: +1 per 5 s in Glacite Tunnels (+25% faster inside mineshafts; Maniac hits add +1). Cold Resistance (1 CR = 1% slower buildup). Mining Speed penalty: 0.5% per Cold above your Cold Resistance; Speed cap -25% per 25 Cold. At 100 Cold you die (mineshaft UI says kicked out at "-100 ❅ Cold"; displayed as negative). Reset by entering the Base Camp or a mineshaft. Reducers: Portable Campfire (-50), Tungsten Regulator (-1 per 500 fuel), Penguin pet; Phoenix Rekindle saves; Mammoth Wooly Coat. Cold Resistance sources: Cold-Hearted, Frozen Skin (Alex), Reaper Pepper (up to 5), Glacite Golem and Mammoth pets, Ice Cold enchant.
- Resources: Glacite (BP 9), Umber, Tungsten, Mithril, Titanium, Hard Stone, glacite gems Onyx/Aquamarine/Citrine/Peridot. Drill fuel: most blocks 1, Aquamarine/Onyx/Citrine/Peridot 2, Glacite/Tungsten/Umber 3.
- Mineshaft spawning: base chance 0.05% (1 in 2,000) per block with pity: counter starts at 2,000 and each block lowers it (Titanium -8, gemstone/Tungsten/Umber/Glacite -4, Mithril -2 per Glacite Tunnels page; the Mineshafts page lists gemstones/Titanium as 8 and metals as 4: inconsistent, treat as unconfirmed). Surveyor and Core 9 raise the odds; Tunnel Vision +30-50%. A portal appears for 30 s with chat/title "MINESHAFT! A mineshaft portal spawned nearby!" and a hologram "<name> Mineshaft Portal" with purple particles.
- Mineshaft menu "Glacite Mineshaft": Enter Mineshaft button (Iron Pickaxe), Mineshaft Info; friends can be warped in during the first minute. Types (17): Titanium, Tungsten, Umber, Jade, Amber, Topaz, Sapphire, Amethyst, Jasper, Ruby, Opal, Onyx, Peridot, Citrine, Aquamarine, Fairy (Vanguard corpse, gold veins), Littlefoot's Den. Base 1/17 each; if the last mined block matches a type it rises to 1/3. Gemstone types have 25% to be a crystal variant (+0.5% per Crystalline level). Ids like TITA_1, JADE_2, JASP_C. Instance events: 2x Powder, Better Together, Fortunate Freezing, Gone with the Wind. Teleports mostly disabled; Grappling Hook works; dying sends you to Base Camp and you cannot re-enter. Leaving (entrance or Ascension Rope) pays Glacite Powder: 1,000 base + 500 per Scrap + 250 per corpse + 10 per Cold endured.
- Frozen Corpses: 1-3 per shaft (+1 with Dead Man's Chest). Lapis (free, 50%): 500 Glacite Powder, 100 HotM XP, 3-6 loot rolls; Umber (key, 25%) and Tungsten (key, 25%): 5,000 powder, 1,000 HotM XP; Vanguard (Skeleton Key, always in the Fairy shaft): 25,000 powder, 5,000 HotM XP. Loot includes Fine/Flawed Glacite gems, goblin eggs, enchanted metals, Glacite Jewels, Bejeweled Handles, Suspicious Scrap, gem Crystals, Ice Cold, Frozen Scute (added 2025-10-10), Frostbitten Dye 1/250,000. Mammoth pet Corpse Crusher gives Mining Fortune per corpse; Glacite Golem gives Pristine per corpse.
- Suspicious Scrap drops: 0.5% per ore/metal/gem broken in mineshafts, halving with each scrap already found (1/200 * 2^n); boosted by Paleontologist (2.5-12.5%), No Stone Unturned, Mineshaft Mayhem (+5%). Message "EXCAVATOR! You found a Suspicious Scrap!".
- Fossil Excavator (Fossil Research Center; dust, Helix and Claw details predate 0.24.4, see the note at the top): menu "Fossil Excavator" with Start Excavator button ("Place your Chisel and a Suspicious Scrap in the relevant slots to start excavating! ... Slots not filled!"), "Fossil Dust Exchange" (500 Fossil Dust = 1 Suspicious Scrap), "Chisel Gemstone Guide". Chisel charges 16 / 18 / 20 / 22 (Chisel HotM 7, Reinforced 8, Glacite-Plated 9, Perfect 10; each gets one more gem slot, Perfect has 3). Chisel gem effects (30/40/50/60/100% by tier): Aquamarine extra charge, Citrine highlights treasure, Onyx extra treasure, Peridot Fossil Dust; repeated gems add. Each scrap has a 10% chance of a fossil (8 fossils equally likely); 10-14 non-fossil drops. Minimum charges per fossil: Tusk 8, Webbed 10, Clubbed 11, Spine 12, Claw/Footprint 13, Helix/Ugly 14; 18 charges guarantee all with a solver. Fossils: donate to Dr. Stone (25,000 Mining XP, 10 SB XP, 30,000 Glacite Powder each), forge pets, or use as 50,000 fuel.

### Gear
- Pickaxe line (stats from the update feature list): Rookie (BP2, +150 speed), Promising (BP3, speed from blocks mined), Zombie, Lapis (BP4, double XP chance), Jungle (BP5, Sludge Juice), Fractured/Bandaged/Mithril/Refined Mithril (BP5, speed 225/250/300/350, MF 2/4/7/10), Rusty/normal/Polished Titanium (Mining Fortune on Titanium +25/+50/+100), Pickonimbus 2000 (HotM 4, BP8, +750 speed, 2,000 uses, only pickaxe with durability), Gemstone Gauntlet (HotM 6, BP8, +800 speed, 5 gem slots: Jade/Amber/Topaz/Sapphire/Amethyst, kills charge a meter), Zoom (BP10).
- Drills (BP / Mining Speed / MF / HotM): SX-R226 5/450/15/T3; SX-R326 6/600/20/T4; DR-X355 7/700/25/T5; X455 8/900/40; X555 9/1,200/70; X655 9/1,600/120/T6; Divan's 10/1,800/150/T7; gemstone drills: Ruby 7 (150, 800 on gems, MF 60), Gemstone LT-522 8 (300), Topaz 9 (450), Jasper 9 (600). Drills need Fuel (action bar), parts via Drill Anvil: tanks 10k/25k/50k/100k fuel (-2/4/6/10% ability cooldown); engines +75/150/250/400/600 speed (MF +5/15/30/50/100); modules Goblin Omelette (25% no fuel), Pesto (75%), Sunny Side (+50 MF, 4x fuel), Spicy (+20% powder), Blue Cheese (+1 level on all HotM perks), Tungsten Regulator, Starfall Seasoning.
- Armor: Glacite, Goblin, Lapis, Heat (heat immunity), Flamebreaker, Yog, Sorrow, Divan (best), Mineral/Glossy Mineral (Block Fortune). Equipment: Mithril, Titanium, Gemstone equipment, Dwarven Handwarmers, Pendant of Divan.
- Gemstone slots: slot types ruby (health), amethyst (defense), jade (Mining Fortune), sapphire (intelligence), amber (Mining Speed), topaz (Pristine), jasper (strength), opal (true defense), onyx (crit damage), aquamarine (fishing speed), citrine (foraging fortune), peridot (farming fortune), plus combat/defensive/mining/universal slots. Apply and remove at the Gemstone Grinder (Geo). Removal costs 1 / 100 / 10,000 / 100,000 / 500,000 coins by tier. Tiers: Rough, Flawed, Fine, Flawless, Perfect (a Perfect forge takes 5 Flawless).
- Pets: Scatha (+125 Gemstone Fortune on drills, up to 125 MF, powder), Bal (MF 1 per level, Pristine in Magma Fields, ability cooldown -10%), Glacite Golem, Mammoth, Armadillo (Hard Stone spread), Mole (Nucleus +1 roll, mining stats), Silverfish (XP), Snail, Goblin, Mithril Golem.
- Mining Events also include Mining Fiesta (mayor Cole).

## What the game shows

Exact strings verified on the wiki (colour codes dropped):
- Powder events (all three events share the format):
  - Warning: `⚑ The <Event> event starts in 20 seconds!` followed by `This is a passive event! It's happening everywhere in the Dwarven Mines!` (or Crystal Hollows). For active events: Mithril Gourmand says `Click here to teleport to Garry and prepare!`.
  - Start block (dashed line, centred): `2X POWDER STARTED!` / `Passive Active Event` / `Everybody gets twice as much powder of all types!`; `GONE WITH THE WIND STARTED!` / `The cavern is windy today! Mining in the direction of the wind will give +600⸕ Mining Speed.`; `BETTER TOGETHER STARTED!` / `... gain +250 ⸕ Mining Speed and +20 ☘ Mining Fortune for each player in the same zone as you! (Max 5 players)`; `MITHRIL GOURMAND STARTED!` / `Active Mining Event` / `Don Expresso wants some Tasty Mithril from the <location>.` ... `Bring 200 Tasty Mithril to him at the Dwarven Village!`.
  - End block: `2X POWDER ENDED!`, `GONE WITH THE WIND ENDED!`, `BETTER TOGETHER ENDED!`, `MITHRIL GOURMAND ENDED!` (adds `You didn't participate...` if applicable), `GOBLIN RAID ENDED!` with `WOW! All 2,250 goblins were slain in M:SS!`, `OOF! Players weren't able to push back the goblin invasion within 10 minutes!`, `BONUS! You killed N/25 goblins!`, and reward lines `+20,000 Mining Experience`, `+100 HotM Exp`, `+1,000 Mithril Powder`.
  - Raffle cancel: `The Raffle event was cancelled because there are not enough players on this server!`. Superprotectron: `A nearby Superprotectron is defending this goblin!` and `... defends this goblin against ability damage!`.
- Fallen Star: `✯ A Fallen Star has crashed at <location>! Nearby ore and Powder drops are amplified!`
- Golden Goblin: `A Golden Goblin has spawned!`. Powder Ghast: `The sound of pickaxes clashing against the rock has attracted the attention of the POWDER GHAST!` then `Find the Powder Ghast near the <location>!`; melee: `The Powder Ghast is immune to melee damage! Try arrows!`.
- Scatha/Worm: `You hear the sound of something approaching...`.
- Crystal Hollows: pass fail message above; Nucleus messages above; chest message `SERENDIPTOUS! Your Crystal Serendipity attribute doubled your rewards!`.
- Mineshaft: `MINESHAFT! A mineshaft portal spawned nearby!` (also a centre-screen title with the same text); scrap: `EXCAVATOR! You found a Suspicious Scrap!`.
- Pickaxe ability lore text (item tooltips): `Pickaxe Ability: Mining Speed Boost RIGHT CLICK`, `Grants +200-300% ⸕ Mining Speed for 10-20s.`, `Cooldown: 120s`; the same format for Pickobulus, Tunnel Vision, Maniac Miner, Gemstone Infusion, Sheer Force. Cooldown-ready and used-ability chat lines are not on the wiki [unverified]; a Pickaxe Ability tab widget was made default on some Mining Islands (0.23.5).
- Sidebar: Heat (Crystal Hollows) is shown on the scoreboard; wind direction during Gone with the Wind; Cold shown as `❄ Cold` (menus describe `-100 ❅ Cold`). Zone names from the Zone texts: "Dwarven Mines", "The Forge", "Crystal Hollows", "Magma Fields", "Fairy Grotto", "Glacite Tunnels", "Glacite Mineshafts", "Dwarven Base Camp". Powder lines on the scoreboard/tab are not documented on the wiki [unverified; mods commonly read the tab list "Powders:" widget].
- Action bar: drill fuel remaining, Metal Detector `TREASURE` plus distance in metres.
- Menus (GUI titles from the /UI pages):
  - `Heart of the Mountain`: perk items named like `Mining Speed`, with lore `Level 1/50`, `Cost`, `Requires Tier N`, `Resets in: #h #m` for Daily perks; tier markers `Tier 5` (red glass pane) with lore `Rewards +2 Token of the Mountain +1 Forge Slot +90 SkyBlock XP`; navigation arrows `Scroll Up`/`Scroll Down`; page ids like hotm-page-2. Core of the Mountain lore `Level 1/10`.
  - `Commissions` (4 slots: `Commission #1`..`#4` Book and Quill with name, description, `Rewards - # Mithril Powder - +# Mining Exp`, a progress bar and `#%`), `Commission Milestones` (Map), `Switch Type` (Paper, `Currently viewing: Dwarven Mines`; toggles Dwarven/Crystal Hollows/Glacite).
  - `The Forge`: furnaces `Slot #1`..`#7` ("Click to select a process!"), `Forge Recipes` book with recipe-book percent ("0/116" at the time of the UI page). `Select Process` categories: Refining, Forging, Tools, Gear, Reforge Stones, Drill Parts, Perfect Gemstones, Pets, Other, plus a search sign. Recipe tooltips list `Items Required` and `Duration`.
  - `Glacite Mineshaft`, `Fossil Excavator`, `Fossil Dust Exchange`, `Chisel Gemstone Guide`.
- Tab list: Crystal Hollows crystal status is shown in the tab list as Not Found (red), Not Placed (yellow), Placed (green). Other widgets (Commissions, Forges, Powders, Pickaxe Ability, Event) exist per community mods; wiki does not describe the format [unverified].
- Entities: Powder Ghast (ghast), Golden/Diamond Goblins, Star Sentries, Treasure Hoarders, Superprotectron (iron golem), mineshaft portal holograms, Frozen Corpses (armor-stand style), treasure chests with critical-particle targets.

## Where a mod can help

1. Powder and HotM tracker (info only). Powders per hour, session totals, spend planner from the formulas above (cost = floor((n+1)^exp)), current Core level, token count and next tier XP. Relies on tab/scoreboard powder lines, `Heart of the Mountain` menu lore and chat gains (`+N Mithril Powder` style lines [unverified]).
2. Commission HUD and daily tracker. Reads the four commissions with percent (menu/tab widget), notifies on completion, shows the "first four per day" 900 XP bonus and Daily Grind/Daily Powder availability (`Resets in`). Add area-specific commission hints (Crystal Hollows gemstone collector type, mineshaft corpse looter).
3. Forge timers and recipe helper. Slot timers read from the `The Forge` menu or tab widget with a ready alert; recipe browser with cost from Bazaar prices (profit/hour using the durations table), Quick Forge adjusted time (min(30, 10 + 0.5L + 10*floor(L/20))).
4. Mining stat calculator and block overlay. Using block strength table: show break time, whether the block can be broken with current BP, softcap and instant-mine thresholds; highlight blocks the tool cannot break; show the best tool for a given block. Relies on held-item tooltip (Mining Speed, BP) and block ids.
5. Pickaxe ability cooldown HUD with ready sound and cooldown modifiers (Sky Mall -20%, Mineshaft Mayhem -25%, fuel tank, Bal -10%). Relies on item lore, chat; rules-wise display only.
6. Event HUD and alerts for the Dwarven Mines/Crystal Hollows (20 s warning message, 2x Powder timer 20 min cycle, Gone with the Wind arrow/colour by facing the wind - display only, Better Together player count, Raffle ticket counter, Goblin Raid kills and Superprotectron highlight).
7. Crystal Hollows tools: pass timer (6 h), crystal status from tab list, waypoint helper for structure coordinates shared in chat, treasure chest highlight and a lockpick target indicator (displaying where particles are is gray area; auto-aim or auto-click is a rules risk), Metal Detector distance helper, heat meter, Scatha/Worm alert, Nucleus run tracker.
8. Glacite/mineshaft tools: Cold meter and campfire/Regulator warnings, mineshaft pity estimator (counter from block types), portal 30 s timer, corpse locator/loot tracker (keys needed per corpse type), cold-aware leave bonus calculator, Suspicious Scrap probability.
9. Fossil excavator solver: shows fossil shapes against the grid and the best next click; the wiki implies solver mods exist (18 charges guarantee). This is information assistance only if it does not click for you; auto-clicking would be a rules risk.
10. Profit and market overlays: gem tier conversion value (Flawed = 80 Rough), Perfect Gemstone forge profit, Frozen Corpse and Nucleus RNG expected value, Pristine/Fortune expected-drop calculator (formula above), HotM perk worth.
11. FPS optimizations specific to mining: reduce particle cost from Powder Ghast/Fallen Star/critical particles (hide non-target particles), cull rendering of Mining Fatigue block-damage overlays and other-player break animations, lightweight highlight rendering for gemstone veins and waypoint lines, throttle tab/menu parsing to changes only, cache block-strength lookups. Relies on client-side render hooks; no game-rule impact.
12. Rules risk (do not build): auto-mining, auto-aim at chest particles or Golden Goblins, auto-click excavator, auto Pickobulus/ability use, macros for drill refuel, any teleport automation. Hypixel allows information displays but not input automation.

## Open questions

- Exact chat/scoreboard/tab text for: forge completion, commission completion, pickaxe ability ready, powder gains, Sky Mall daily roll, Crystal Hollows cave-in/server reset warnings (the pass is now 6 h, old 5 h claim unconfirmed).
- Tab list widget formats (Commissions, Forges, Powders, Pickaxe Ability) are not on the wiki; verify in game.
- Mole perk cost formula and max level (page says InfoNeeded), Mining Master cost/levels, exact max levels of several perks.
- Forge slot unlock tiers: the Forge page (old text mentions Peak level 2) conflicts with the HotM UI (T4/T5/T7 reward lines).
- Mineshaft pity increments disagree between the Glacite Tunnels and Glacite Mineshafts pages.
- Golden Goblin Mithril Powder (200 vs 500) and Powder Ghast per hit (50-100 vs 100-250) differ between pages.
- Which drops/numbers changed in update 0.24.2 (the Frozen Corpse page is marked outdated for the loot table); loot weights above are for orientation only.
- Pickaxe table for BP of the Titanium pickaxes (Breaking Power page lists 5, item tooltips in the update page list 6).
- Block strength for the high-tier gemstones and metals is flagged "confirm" on the wiki.
