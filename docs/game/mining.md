# Mining (Hypixel SkyBlock)

> Sources (community wiki, fetched 2026-12; the fetch budget ran out after 4 pages, so this file is PARTIAL):
> - https://hypixel-skyblock.fandom.com/wiki/Mining
> - https://hypixel-skyblock.fandom.com/wiki/Heart_of_the_Mountain
> - https://hypixel-skyblock.fandom.com/wiki/Crystal_Hollows
> - https://hypixel-skyblock.fandom.com/wiki/Dwarven_Mines
>
> Confidence markers used below: **[wiki]** = read on the pages above. **[prior]** = from general game knowledge, NOT verified in this research pass; verify before coding against it.
> Not fetched (budget exhausted): Commissions, The Forge, Glacite Mineshaft/Tunnels, Mining Speed/Fortune stat pages, Drills, Gemstones, Pets, Fossils, Scatha, Fairy Grotto page. Game updates may have changed details.

## Overview

Mining is a core SkyBlock skill. Players break ore with pickaxes/drills for resources, Mining XP (max level 60) and, in the "mining islands", Heart of the Mountain (HotM) progression. Progression path: Coal Mine / Gold Mine / Deep Caverns (early) -> Dwarven Mines (HotM, commissions, Forge, Mithril/Titanium) -> Crystal Hollows (gemstones, Nucleus, temporary instanced servers) -> Glacite Tunnels / Mineshafts (Glacite, corpses, fossils, late game). Mining feeds the Forge (tools, refined materials), gemstone-slot gear, and powder, which is spent on HotM perks.

Mining locations [wiki]: Coal Mine, Gold Mine, Deep Caverns, Dwarven Mines, Crystal Hollows, Crimson Isle, Mushroom Desert, Spider's Den, The End, Private Island, Jerry's Workshop. Deep Caverns sub-areas [wiki]: Gunpowder Mines, Lapis Quarry, Pigman's Den, Slimehill, Diamond Reserve, Obsidian Sanctuary.

## Mechanics

### Skill level and stats [wiki]
- Max Mining level 60. Mining Fortune: +4 per level for levels 1-14, then +2 per level for 15-60. Defense: +1 per level for 1-14, none after.
- Spelunker (skill reward): +4 Mining Fortune per level; ore drop multiplier 2x at levels 1-25, 3x at 26-50, 4x at 51-60; not applied to Redstone or Lapis.
- Mining Speed mostly comes from gear: Sorrow armor +50/piece, Flamebreaker +25/piece, Heat armor +10/piece, Expert Miner full set +2 per Mining level.
- XP per block (examples) [wiki]: Stone/Cobble 1, Sand 3, Diamond Ore 10, Obsidian 20, Gold Block 20, Mithril 45, Titanium 100, Gemstone 70.

### Core stats [prior]
| Stat | Meaning |
| --- | --- |
| Mining Speed (shown with the pickaxe symbol) | Higher = faster block breaking. Break time is roughly (block strength x 30) / mining speed ticks; the vanilla minimum of 4 ticks applies, which is why very high speed plateaus ("instant mining" is relative to that floor). Exact formula not verified. |
| Breaking Power | Minimum tier needed to break a block. Mithril needs 4 [wiki], Titanium needs 5 [wiki]. Gemstones: Ruby/Amber/Amethyst/Jade/Sapphire need ~4-7 depending on type [prior]; Glacite blocks need higher [prior]. |
| Mining Fortune | Chance for extra drops, 100 = one guaranteed extra. Variants [prior]: Ore Fortune, Block Fortune, Dwarven Metal Fortune (Mithril/Titanium), Gemstone Fortune, plus Glacite-specific (SubZero Mining +101 on Glacite [wiki]). |
| Pristine | [prior] Chance when mining a gemstone to get a higher-quality (Flawed/Fine/Flawless) drop instead of the lower one. Not verified in this pass. |
| Mining Spread | [prior] Chance/amount for adjacent blocks to also break; per the wiki, Vein Seeker's Mining Spread only affects Hard Stone and is disabled if Mole is disabled [wiki]. |
| Mining Wisdom | Extra Mining XP (Seasoned Mineman +15 [wiki]). |
| Cold | Glacite-area stat; Warm Hearted gives +10.2 cold resistance [wiki]. In Glacite Tunnels, cold builds up and has to be managed [prior]. |

Ore regeneration [prior]: mined ore turns to bedrock/stone placeholder and respawns after some seconds (varies per block type); in Dwarven Mines and Crystal Hollows ores are generated and replaced by the server. Not verified.

### Heart of the Mountain (HotM) [wiki]
- Menu title: **Heart of the Mountain**. Open from SkyBlock Menu, the Stone Pickaxe/mining menu, or `/hotm`.
- Tier XP (cumulative): T1 0, T2 3,000, T3 12,000, T4 37,000, T5 97,000, T6 197,000, T7 347,000, T8 557,000, T9 847,000, T10 1,247,000.
- HotM XP sources: commissions (up to 400 in Dwarven Mines/Crystal Hollows, 750 in Glacite Tunnels), active mining events, Nucleus runs. First four commissions each day give 900 XP while below tier 10; at tier 10 they give powder instead.
- Tokens of the Mountain unlock perks; not enough to unlock everything. Maxing everything costs 45 tokens, and Peak of the Mountain grants tokens (levels 1, 5, 7, 10 -> 1, 1, 1, 2 per the table below).
- Powder types: Mithril (Dwarven Mines perks), Gemstone (Crystal Hollows perks), Glacite (Glacite perks). Max totals to buy everything: 16,384,458 Mithril, 24,790,045 Gemstone, 24,135,070 Glacite, 45 tokens.
- Reset: first free, then 100,000 coins; tier and Peak levels kept; spent powder/tokens returned except Peak powder.
- Powder sources: perks (Daily Powder, Front Loaded, Goblin Killer, Star Powder, Daily Grind, Dust Collector, Powder Buff), Peak of the Mountain mining bonuses, commissions at tier 10, mining, treasure chests, Powder Ghasts.

#### Peak of the Mountain (tier 5, requires Efficient Miner) [wiki]
| Lvl | Cost | Effect |
| --- | --- | --- |
| 1 | automatic at tier 5 | +1 pickaxe ability level, +1 token |
| 2 | 50k Mithril | +1 forge slot |
| 3 | 75k Mithril | +1 commission slot |
| 4 | 100k Mithril | +1 Mithril Powder per Mithril mined |
| 5 | 125k Mithril | +1 token |
| 6 | 500k Gemstone | +2 Gemstone Powder per Gemstone mined |
| 7 | 750k Gemstone | +1 token |
| 8 | 1M Glacite | +2 Glacite Powder per Glacite mined |
| 9 | 1.25M Glacite | +10% Glacite Mineshaft spawn chance |
| 10 | 1.5M Glacite | +2 tokens |

#### Pickaxe abilities [wiki]
| Ability | Tier | Effect |
| --- | --- | --- |
| Pickobulus | 2 | Right-click, explosive projectile mines ores in radius 2/2/3; cooldown 120s/110s/110s. |
| Mining Speed Boost | 2 | Right-click, +200%/300%/400% Mining Speed for 15/20/25s; cooldown 120s. |
| Vein Seeker | 6 | Right-click, points to nearest Gemstone vein + Mining Spread 2/3/4 for 12/14/16s; cooldown 60s. |
| Maniac Miner | 6 | Spends all mana for a bonus per 10 mana used. |
| Gemstone Infusion | 10 | 25/50/75% boosts to stats based on tool gemstone slots; 14/16/18s duration, 140s cooldown. |
One pickaxe ability is active at a time (selected in the HotM menu) [prior].

#### Perks by tier [wiki] (max level, effect)
- Tier 1-2: Mining Speed (+1,000 at 50), Mining Fortune (+250 at 50), Titanium Insanium (+7% Titanium chance at 50), Quick Forge (30% less forge time at 20), Mining Speed Boost, Pickobulus.
- Tier 3: Daily Powder (first ore each day, up to 4,000 at 101), Luck of the Cave (+50% rare occurrence at 45), a Fallen-Star-related speed/fortune perk (+200 speed, +170 fortune at 31; name not on page).
- Tier 4: Efficient Miner (chance to mine up to 6 adjacent ores, lvl 100), Seasoned Mineman (+15 Mining Wisdom), Orbiter (exp orbs), Front Loaded (first 2,500 ores/day +100 speed, +100 fortune, +2 base powder), Mining Madness (+50/+50), Sky Mall (random daily buff), Precision Mining (+30% speed on ores with a particle target).
- Tier 5: Goblin Killer (extra Mithril from goblins; Golden Goblin 200), Star Powder (+3 Mithril Powder per Mithril ore near Fallen Stars), Peak of the Mountain.
- Tier 6: Mole (extra adjacent Hard Stone, up to 10 at 191), Gemstone Mining Speed (+755 at 141), Gemstone Mining Fortune (+104 at 21), Lonesome Miner (+27.5% stat boosts in Crystal Hollows at 46), Great Explorer (+100% treasure chance at 21), Vein Seeker, Maniac Miner.
- Tier 7: Powder Buff (+51% powder gain at 51), Mining Speed II (+2,040 at 51), Mining Fortune II (+255 at 51).
- Tier 8: Daily Grind (extra powder on first daily commission, up to 5,000), Dust Collector (+21% powder), Strong Arm (+505 speed on Tungsten/Umber), Warm Hearted (+10.2 cold), No Stone Unturned (+25.5% Suspicious Scrap chance), Keen Eye (glowing Hard Stone worth 250 Glacite Powder), Mineshaft Mayhem (random buff entering mineshafts).
- Tier 9: SubZero Mining (+101 fortune on Glacite), a mineshaft-finding perk (+15.75% at 21), Eager Adventurer (no details).
- Tier 10: Gemstone Infusion, Dead Man's Chest, Frozen Solid, Gifts from the Departed, Rags to Riches, Hazardous Miner (details not on page).

### Dwarven Mines [wiki]
- Areas: Dwarven Village, Gates to the Mines, Royal Palace (+ Royal Mines below), Rampart's Quarry, Lava Springs, Cliffside Veins, Upper Mines, Abandoned Quarry, Goblin Burrows, The Mist, the Forge.
- Mithril veins need Breaking Power 4; titanium appears occasionally while mining Mithril and needs BP 5.
- King (Royal Palace) hands out commissions: rewards HotM XP, Mining XP, Mithril Powder, items. Specific commission list NOT retrieved. From general knowledge [prior]: types are "<Ore> Miner" (Mithril Miner, Titanium Miner, Lava Springs Mithril, Cliffside Veins Titanium, Upper Mines Mithril, Rampart's Quarry Mithril/Titanium, Royal Mines Mithril/Titanium), Goblin Slayer, Glacite Walker, "Star Sentry Puncher", "Treasure Hoarder Puncher", "Goblin Raid Slayer", "Powder Ghast Puncher", "Ice Walker Slayer", "Golden Goblin Slayer"; confirm before use.
- Forge [wiki]: unlocked at HotM tier 2; refines ores and casts items; activities consume materials and real time. Forge slots grow with Peak of the Mountain level 2 (+1) [wiki]. Recipes/durations not retrieved. [prior] Examples: Refined Mineral, Refined Mithril, Refined Titanium (about 20 h), Mithril Plate, Drill Motor, Fuel Tank, Divan's Drill, etc.; durations range from minutes to days; Quick Forge reduces by up to 30%.
- Mobs [wiki]: Ghosts in The Mist (invisible, about 1M HP), Goblins (Weakling/Knifethrower/Flameslinger) in Goblin Burrows, Superprotectrons in raids, Powder Ghast (Mithril Powder per hit), Star Sentries around Fallen Stars.

#### Dwarven Mines events [wiki]
| Event | Effect |
| --- | --- |
| 2x Powder | Doubles Mithril Powder gains (including Powder Ghasts). |
| Gone with the Wind | Random wind direction; facing it gives up to +600 Mining Speed; scoreboard shows a compass. |
| Better Together | +500 Mining Speed, +50 Mining Fortune within 20 blocks of other players. |
| Goblin Raid | Kill 1,000 Goblins in 5 min; 25+ kills for extra rewards; failure halves rewards; Superprotectrons protect goblins and give 10 kills when destroyed. |
| Mithril Gourmand | Don Expresso wants 200 Tasty Mithril in 10 min; 10+ gives extra rewards. |
| Raffle | Collect Raffle Tickets around the area, deposit in the box; everyone rewarded, three lucky players get 3x; more tickets = better odds. |
A chat message appears ~20 s before a location-specific event so players can teleport to Garry [wiki].

### Crystal Hollows [wiki unless marked]
- Size 621 x 157 x 621, bedrock-bounded; Magma Fields always generates; each main location houses a crystal requiring a task.
- Entry: Crystal Hollows Pass 10,000 coins from Gwendolyn, lasts 5 hours, timer runs even outside the Hollows; message to renew ~1 minute before expiry (clickable).
- Server resets every 5 hours (15 in-game days) with a cave-in; four warnings before, the first being "You can hear mighty rumbles and explosions in the distance...". Players are sent to Gwendolyn in the Dwarven Mines.
- Khazad-dum can spawn anywhere; small random structures (Deep Caverns replica, dragon skull, Dark Auction replica, mini Forge, old Tavern copy).
- Gemstones spawn inside Hard Stone, the primary gemstone source. Fairy Grotto: 3 per lobby (changelog 2021).
- Treasure chests: spawn anywhere except near bedrock walls; open by hitting the critical-particle target 5 times in a row; loot chests give about 2x the gemstones/powder, 5% rare loot chest.
- [prior] Zones: Jungle (Jungle Temple, Odawa), Mithril Deposits (Mines of Divan with Metal Detector treasure finding, Divan), Precursor Remnants (Lost Precursor City, Robot parts, Precursor Remnant crystal/Sludge), Goblin Holdout (Goblin Queen's Den, King Yolkar), Magma Fields (Magma Boss/Crystal Nucleus bridge). Crystal Nucleus at center: place the 5 crystals (Amethyst, Jade, Amber, Sapphire, Topaz) via the Nucleus run to earn loot. Gemstone types: Ruby, Amber, Amethyst, Jade, Sapphire, Topaz, Jasper, Opal, Citrine, Aquamarine, Onyx, Peridot [prior], with quality tiers Rough/Flawed/Fine/Flawless/Perfect.

### Glacite, mineshafts, fossils (not fetched)
[prior] Glacite Tunnels are in the Dwarven Mines area (Great Glacite Lake, Glacite Walkers, Corleone). Glacite Mineshafts are instanced; they contain corpses (Lapis, Umber, Tungsten, Vanguard) opened with a key; Tungsten and Umber are Strong Arm targets [wiki]. Mineshaft types (Amber, Citrine, Onyx, ...) and fossil excavation (Fossil Dust, Excavator) need verification from the wiki.

### Gear (not fetched)
[prior] Drills (Mithril Drill, Titanium Drill, Gemstone Gauntlet, Divan's Drill) with upgradable Engine/Fuel Tank/Drill Motor parts and fuel; Pickonimbus (Gold Mine/Dwarven item, durability); mining pets (Scatha, Bal, Mole? - unverified); gemstone slots on gear accept gems that add stats; Sky Mall perk gives a random daily buff (location-specific).

## What the game shows

Mostly unconfirmed; the wiki gave little exact text. Verify in game.
- Chat: Crystal Hollows cave-in warning starts "You can hear mighty rumbles and explosions in the distance..." [wiki]. Pass-expiry warning is clickable to renew [wiki]. Event notices about 20 s before a location event [wiki]. [prior] Treasure chest: "You uncovered a treasure chest!"; commission completion "Commission Complete! Visit the King to claim your rewards!"; pickaxe ability: "You used your Mining Speed Boost Pickaxe Ability!" and "Your Mining Speed Boost is now available!"; forge done: "Your <item> has finished forging!" - all [prior], wording unconfirmed.
- Scoreboard [wiki]: Gone with the Wind adds a wind compass line. [prior] lines: "Mithril Powder: N", "Gemstone Powder: N", "Glacite Powder: N", zone line (e.g. "Dwarven Mines", "Crystal Hollows"), and event name lines.
- Tab list [prior]: widgets/sections for Commissions (name + percent), Powders, Forges (slot status/time left), Pickaxe Ability cooldown, Event info. Exact format unconfirmed.
- GUIs: "Heart of the Mountain" [wiki]; [prior] "Commissions", "Forge"/"Item Casting", "Crystal Hollows Pass" shop, drill parts anvil-like menu.
- Entities: Powder Ghast, Star Sentry, Goblins, Superprotectron, Ghost, Golden Goblin [wiki]; treasure chests shown with particles ("critical" particles as target) [wiki]. Fallen Stars appear near Star Powder events.

## Where a mod can help

Priority order (all are information display unless marked).
1. Powder/HotM tracker HUD: current Mithril/Gemstone/Glacite powder and per-hour gain, spending progress against HotM perk costs (costs listed above). Relies on scoreboard/tab widget and Heart of the Mountain menu item lore.
2. Commissions HUD: tab-list commission names and percent; completion chat message; day-count for the first-four daily bonus (900 XP / Daily Powder). Relies on tab widget + chat.
3. Forge timers: read Forge menu/tab widget, notify when a slot finishes, show time left. Relies on Forge widget + completion chat.
4. Pickaxe ability cooldown and ready alert (Mining Speed Boost, Pickobulus, Vein Seeker, Gemstone Infusion); cooldowns from the table above. Relies on chat messages and item lore.
5. Crystal Hollows: pass/server timer (5 h from pass purchase, cave-in warnings), structure/crystal waypoints from coordinate chat, chest highlight (treasure chest particles/entities) and "Great Explorer" aware. Waypoint rendering of treasure chests is info only; automatic clicking is a rules risk.
6. Event HUD: current Dwarven Mines event (2x Powder, Gone with the Wind direction, Better Together proximity, Goblin Raid counter, Mithril Gourmand, Raffle), with notification 20 s before. Relies on chat/scoreboard.
7. Mining stats/break-time calculator: block strength vs Breaking Power check on held tool (highlight blocks you cannot break), time to break from Mining Speed. Relies on tooltip stats and block ids.
8. Gemstone/mineshaft tools: corpse locator, mineshaft finder timer, frozen corpse loot tracker, profit per hour (Bazaar prices) for powder/gems/forge crafts.
9. Forge profit calculator: recipe cost vs Bazaar/AH value per hour.
10. Rules risk: auto-mining, auto-aim on treasure chest particles, auto Pickobulus/ability use, "fuel" macros - do not build. Gemstone vein "solvers" that highlight are display-only but treat aim assists as a rules risk.

## Open questions
- Full commission list and exact rewards (Commissions page not fetched).
- Forge recipes and durations (Forge page not fetched).
- Exact formulas: Mining Speed to break ticks, block strength table, Pristine, ore regen times, soft cap.
- Glacite Tunnels/Mineshaft types, corpse keys, fossil mechanics, Great Glacite Lake.
- Crystal Hollows zone contents, Nucleus crystal rules, Metal Detector solution, Robot parts, Fairy Grotto, Bal, Scatha and other pets.
- Drills, Pickonimbus, gemstone slot rules.
- Exact scoreboard/tab/chat wording for every item above.
- Sources are cached copies of the Fandom pages with unknown retrieval dates; some noted inconsistencies (e.g. Pickobulus prerequisite listed circularly with Quick Forge).
