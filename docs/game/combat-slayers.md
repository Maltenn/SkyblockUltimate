# Combat and Slayers

> Sources: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Damage Calculation, Defense, Effective Health, True Defense, Ability Damage, Ferocity, Crit Damage, Crit Chance, Health, Health Regen, Mana, Combat Mechanics, Combat, Slayer, Maddox the Slayer (+ /UI, Rift version, Batphone), RNG Meter (+ /UI/Slayer, /UI/Zombie Slayer), Revenant Horror, Tarantula Broodfather, Sven Packmaster, Voidgloom Seraph, Inferno Demonlord, Riftstalker Bloodfiend, Zombie/Spider/Wolf/Enderman/Blaze/Vampire Slayer, Minibosses, Bestiary (+ /UI), Mobs, Mob Modifiers, Spider's Den, Broodmother, Arachne, Ender Dragon, Dragon's Nest, Zealot, Zealot Bruiser, Summoning Eye, End Stone Protector.

> **Out of date in places (organizer, 2026-12-18):** this file is a Fandom snapshot from before 0.27.2 and 0.28 for slayer numbers. Current spawn XP, boss HP, Sven's 0.28 rework and Tier V, and the change history are in [guides/slayers.md](guides/slayers.md); it wins where the two differ.

## Overview

Combat is the "kill mobs for loot and Combat XP" half of SkyBlock. Around it sit four systems a mod can read:

- **Stats and damage math**: weapon damage, Strength, Crit, Ferocity, Ability Damage, Mana, Defense, True Defense, Health. All have closed-form formulas (below).
- **Bestiary**: per-mob kill tracking with tier rewards and a global milestone ladder.
- **Slayers**: the main repeatable boss system. The player buys a quest from Maddox, kills a mob type until a Combat XP bar fills, a boss spawns where the last mob died, the player kills it before a timer runs out. Six lines: Zombie (Revenant Horror), Spider (Tarantula Broodfather), Wolf (Sven Packmaster), Enderman (Voidgloom Seraph), Blaze (Inferno Demonlord), Vampire (Riftstalker Bloodfiend, Rift only).
- **The End and Spider's Den bosses** outside Slayer: Ender Dragons (summoned with Summoning Eyes), End Stone Protector, Zealots (Eye farming), Broodmother, Arachne.

State after the 2025-2026 updates worth knowing: Maddox moved to a new spot under the redesigned Hub Tavern (2026-01-30); Slayer RNG meters use a per-drop Slayer XP target; Awakened/Ender Slayer 7 style items were pulled from some meters (2025-07-31 changelog: "Smite 7 and Ender Slayer 7 removed from the RNG Meter, replaced by their endcap items"); the max Bestiary tier is now 412.8 (Aug 2026); Tarantula and Revenant have Tier V; Sven got Tier V (Packmaster Soul) in 0.28 (2026-12-08); Voidgloom and Inferno still top out at Tier IV.

## Mechanics

### Damage formula (melee and bow, Damage Calculation page)

All percentages as decimals. Inputs come from the SkyBlock Menu stat breakdown with the weapon held. Bestiary Strength for the target mob is added to Strength.

```
InitialDamage    = (5 + WeaponDMG) * (1 + Strength/100)
DamageMultiplier = 1 + CombatLevelBonus + Enchants + WeaponBonus      (all additive)
FinalDamage      = floor( InitialDamage * DamageMultiplier * (1 + ArmorBonus) * (1 + CritDamage/100 if crit) )
```

- `CombatLevelBonus` = Combat level x 4% (see Combat table: +4% damage per level, +0.5% crit chance per level, max level 60).
- `Enchants` is the SUM of damage enchant values (Sharpness, Smite, Bane of Arthropods, Ender Slayer, Cubism, Impaling, Dragon Hunter, First Strike, Triple-Strike, Power, Snipe, Giant Killer, Titan Killer, Execute, Prosecute...).
- `WeaponBonus` = "+X% more damage" weapon abilities and armor set bonuses worded that way, also the Ring of Love. Armor bonuses like Tarantula "double damage every 4th hit" are the separate `ArmorBonus` factor.
- Special enchant formulas on the page: Giant Killer = min(((EnemyHP - PlayerHP)/PlayerHP) x per-percent value, cap) with a 30% cap at V; Titan Killer = EnemyDef/100 x multiplier; Execute = (MaxHP-CurHP)/MaxHP x multiplier; Prosecute = CurHP/MaxHP x 0.1 x level.
- Part of the Multiplier: Warden Helmet, Golden Dragon Legendary Treasure, Lion King of the Jungle, Tuxedo sets, Final Destination set. Added after everything (and still scaled by Crit Damage on crits): End Stone Bow, One Punch (Dragon Essence perk), Soul Eater.
- Fire Aspect-like enchants deal their % of the final hit.
- The wiki's own worked example (Strength 271, Crit 215%, Combat 17, Giant Killer capped at 30%) does not reconcile with the formulas printed above it; treat the formula block as the reference and verify on a live weapon before shipping a calculator [unverified in detail].
- Patches: 0.7.1 made Sharpness/Snipe additive; 0.11.5 removed "20% of Strength as base damage"; sword swapping carry-over patched 2021-05-27.
- Crit: base Crit Chance 30% (+0.5% per Combat level, +1% at Spider Slayer 7; max base 61%); base Crit Damage 50% (Spider and Wolf Slayer levels add to it). On crit the hit is multiplied by `1 + CD/100`. Crit chance above 100% is not shown but works (Overload etc.). Mastiff armor halves crit effectiveness.
- Damage indicator: grey number normally; crits are a white-to-red gradient with a star on each side; Ring of Love adds a heart. The display clamps at 2,147,483,647.
- Slayer bosses, Arachne (cap 1,000 per hit), Broodmother (cap 300 per hit for most weapons) have damage caps or special immunities (see each boss).

### Ability Damage

```
AbilityDamage = BaseAbilityDamage * (1 + (Intelligence/100) * AbilityScaling) * (1 + BonusAbilityDmgStat/100)
```

Examples of scaling: Aspect of the Dragons 0.1 (12,000 base), Golem Sword 1, Voodoo Doll 1, Leaping Sword 1, Ink Wand 1, Midas Staff 0.3, Wither blades (Implosion 10,000 base) 0.3, Fire Veil Wand 0.35, Jerry-chine Gun 0.2, Giant's Sword 0.05. Base ability damage grows with Enchanting level (0.5% per level), stars (+2% per star), Loving reforge (+5%), Renowned reforge (1% most stats), Chimera (+20% per level, up to +100%, copies pet stats), beacons (+1% to +5%), Mayor Jerry (+10%).

### Ferocity

Each point is a 1% chance for an extra hit; every full 100 is a guaranteed extra hit (250 Ferocity = 3 hits guaranteed on top of the first... the wiki's wording: 250 gives "100% chance to strike three times and 50% to strike a fourth"). Works for melee and arrows, not magic. Does not trigger Life Steal or Syphon. Melee Ferocity fails beyond 6 blocks from the target. It is listed as capped at 500 in the stat infobox. Voidgloom Seraph divides effective Ferocity by 4 while its Hitshield is down (the shield-hit text says -75%). Arachne has a damage cap so Ferocity is useless against it.

### Defense, Effective Health, True Defense

```
DamageReduction = Def / (Def + 100)
EHP             = HP * (1 + Def/100)
TrueDamageReduction = TrueDef / (TrueDef + 100)      (same shape; EHP vs true damage uses TrueDef)
```

Defense does not reduce true damage, True Defense does not reduce normal damage. EHP/s uses the same multiplier on regen. Base HP 100 (more from Farming, Fishing, Carpentry, Bestiary +2 per Bestiary level, SkyBlock Levels, Slayer levels, Catacombs, Growth, etc.). Absorption is temporary and does not regen.

### Health regeneration

```
HealPerTick = (MaxHealth/100 + 1.5) * (HealthRegen/100)       every 2 seconds, base Health Regen 100
```

(page is flagged "Outdated" on the wiki; Zombie Slayer 8 gives +50 Health Regen).

### Mana

- Max Mana = 100 + Intelligence (1 per point).
- Regen = 2% of max mana per second (base).
- Overflow Mana (from Soulflow accessories) is a separate pool consumed only after normal Mana runs out; it does not regenerate and survives lobby switches. Mana is shown on the action bar next to HP and Defense.
- Some abilities cost a % of max mana (End Stone Sword, Staff of the Rising Sun 10%).

### Mob levels, types, modifiers

- Mobs show a health indicator and a level above their head; levels come from SkyBlock's own classification. Mobs spawned on the Private Island give no Combat XP.
- Mob types decide which damage enchant applies: Undead/Skeletal/Wither (Smite), Ender (Ender Slayer), Arthropod (Bane of Arthropods), Cubic (Cubism), Infernal (Smoldering), Aquatic (Impaling), Airborne (Gravity), Woodland (Woodsplitter). Pest, Glacial and Woodland mobs need specific tools (vacuum, pickaxe/drill, axe).
- Modifiers: **Corrupted** (3x HP, 2x damage, drops Corrupted Fragment/Sulphur; via Totem of Corruption or Sulphur), **Runic** (about 4x HP, more damage, drops runes; Arachne and Broodmother can spawn runic, Broodmother runic has 24,000 HP). Dungeon-only: Flaming, Stormy, Speedy, Fortified, Healthy, Healing.

### Combat skill

Combat XP from mobs is multiplied by Combat Wisdom. Slayer minibosses grant it too. Per level rewards: +0.5% crit chance, +4% damage, coins and SkyBlock XP; Spider's Den access at level I. Max level 60. Required Combat levels for Revenant tiers II-V: V, X, XV, XXV.

### Bestiary

- Tracks 214 mobs in the text (the GUI shows 218 families in one menu snapshot); needs the NPC Bramass Beastslayer first (also in Spider's Den).
- **Kill credit**: top 5 damage dealers. Dungeon mobs and Kuudra mobs share credit within the instance; sea creatures always credit the fisher. No camera movement for a few minutes means no credit. Not tracked: Kuudra before the revamp, Bal, Reindrake; level-1 Cow/Chicken/Sheep/Pig/Zombie merged into minions.
- **Brackets** (cumulative kills per tier, 7 brackets). Selected tiers:

| Tier | B1 | B2 | B3 | B4 | B5 | B6 | B7 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 20 | 5 | 4 | 2 | 1 | 1 | 1 |
| 5 | 200 | 50 | 20 | 15 | 7 | 7 | 7 |
| 10 | 3,000 | 750 | 300 | 75 | 30 | 25 | 20 |
| 15 | 40,000 | 10,000 | 4,000 | 1,000 | 400 | 250 | 100 |
| 20 | 100,000 | 25,000 | 10,000 | 3,000 | 1,000 | 750 | 500 |
| 25 | 1,000,000 | 250,000 | 100,000 | 25,000 | 10,000 | 7,500 | 3,000 |

(full 25-row table on the Bestiary page; the in-game family entry shows kills to next tier and total.)
- **Tier rewards** per family: Magic Find and Strength against that mob, extra coins on death, chance of extra XP orbs.
- **Milestones**: each family-tier gained is one milestone. Per milestone +1 Health (listed "+2 Health per Bestiary level" on the Health page, so the two conflict; unclear). Every 10 milestones +10 SkyBlock XP. Every 5 milestones Combat XP: V 5,000; X 10,000; XV 20,000; XX 30,000; XXV 45,000; XXX 50,000; XXXV 65,000; XL 80,000; XLV 100,000; L 125,000; LV 150,000; LX 175,000; LXV 200,000; LXX 250,000; LXXV 300,000; LXXX 350,000; LXXXV 400,000; XC 500,000; XCV 750,000; from C onward 1,000,000 each. Rewards are stored until claimed. Combat Wisdom does not boost it, pet XP boosts do. Cap Aug 2026: tier 412.8 (milestone 410), 65,605,000 Combat XP total.
- Family caps (max tier / max kills / bracket), area-relevant:
  - Spider's Den: Arachne 20/500/7; Arachne's Brood 15/1,000/4; Arachne's Keeper 15/400/5; Broodmother 15/400/5; Dasher, Silverfish, Splitter, Voracious, Weaver spiders 15/10,000/2; Gravel Skeleton and Spider Jockey 15/4,000/3; Rain Slime 15/1,000/4.
  - The End: Dragon 20/1,000/5; Endstone Protector 20/500/7; Enderman 25/25,000/4; Endermite 25/10,000/5; Obsidian Defender 25/10,000/5; Seer 25/10,000/5; Voidling Extremist 15/4,000/3; Voidling Fanatic 25/25,000/4; Zealot 25/25,000/4.
  - Hub: Crypt Ghoul 15/40,000/1; Golden Ghoul 15/4,000/3; Old Wolf 15/4,000/3; Wolf 15/40,000/1; Zombie Villager 15/1,000/4; Graveyard Zombie 5/200/1.
  - Private island mobs (Bat, Creeper, Enderman, Skeleton, Slime, Spider, Witch, Zombie) and farm animals: 5/200/1. Garden pests 15/250/6 (Field Mouse 15/100/7). Deep Caverns mobs 10/3,000/1.
  - Crimson Isle examples: Blaze 20/3,000/4; Smoldering Blaze 20/25,000/2; Ashfang 20/500/7; Millennia-Aged Blaze 15/4,000/3.
- Locations tab list (menu categories): Private Island, Hub, The Farming Islands, Garden, Spider's Den, The End, Crimson Isle, Deep Caverns, Dwarven Mines, Crystal Hollows, The Park, Galatea, Spooky Festival, The Catacombs, Fishing, Mythological Creatures, Jerry, Kuudra.

### Slayer system

**Maddox the Slayer.** Hub Tavern basement, now at about -83.5, 68, -129.5 (moved 2026-01-30 from -74, 65, -50 after the Hub redesign). Remote access: Maddox Batphone (craft recipe unlocked at Wolf Slayer 3; 7 Enchanted Cobblestone, 1 Enchanted Redstone, 1 Enchanted Iron; internal id AATROX_BATPHONE; call cooldown 20 seconds) or an Abiphone contact. No reception in Dungeons and the Rift. Vampire quests use Maddox in Stillgore Chateau (Rift) or the Maddox Badphone (Batphone plus 8 Coven Seals).

**Quest flow.**
1. Choose line and tier in the Maddox menu, pay Coins (Motes in the Rift). One active quest per dimension.
2. Kill the matching mob type. Each kill adds the mob's Combat XP (shown on the scoreboard; Settings has "Dynamic Slayer Sidebar" showing kills left from recent kills).
3. Tier III+ quests: kills can spawn minibosses worth much more XP. A miniboss kill counts toward up to 5 damage dealers. Minibosses despawn if left alone.
4. At full bar the boss spawns where the last mob died. It cannot spawn near the Hub Village, and entering the Village despawns it (quest fails).
5. A timer shows above the boss head: 3 minutes (Revenant, Tarantula), 4 minutes (Sven, Voidgloom). Fail on timeout, death, or server restart (restart: boss despawns, quest set to 1 XP from spawning).
6. Other players cannot get Slayer XP from your boss; since 2021-05-31 a player must have killed that tier once to be able to damage someone else's boss.
- Boss common traits: immune to Knockback; rapid regeneration if it has not hit a player for a while; "slam-dunk" true damage and pull if boss or target stays in the same block (green damage number with an up arrow, critical sound; applies from Tier III); Looting does not apply; sword-swapping fixed.
- Token drop is always guaranteed (Revenant Flesh, Tarantula Web, Wolf Tooth, Null Sphere, Coven Seal, Derelict Ashe), other drops and runes are on separate tables, so up to three distinct drops are possible.
- If an Auto-Slayer is on (unlocked at Zombie/Spider/Wolf level 6), after a successful kill the next quest of the same line is started automatically, paying from purse then bank; toggled in the Maddox menu. A 2019 "quest start" cooldown no longer exists; a Mayor Derpy or Aatrox perk can change costs (Aatrox perks are Slayer-oriented).
- Slayer discounts: -4% cost at level 7 of Zombie, Spider and Wolf; old 5% Bartender's Brewery discount is gone.

**Unlock chain (Slayer page).**

| Line | Boss | Requirement |
| --- | --- | --- |
| Zombie | Revenant Horror | default; Combat level for T2-T5: V / X / XV / XXV (V also needs Zombie Slayer 7) |
| Spider | Tarantula Broodfather | Revenant Horror II |
| Wolf | Sven Packmaster | Tarantula Broodfather II |
| Enderman | Voidgloom Seraph | Sven Packmaster IV |
| Blaze | Inferno Demonlord | Voidgloom Seraph III |
| Vampire | Riftstalker Bloodfiend | Secured Globulate Timecharm; Combat for higher tiers |

The Maddox menu tooltips: "Slay Revenant Horror II!", "Slay Tarantula Broodfather II!", "Slay Sven Packmaster IV!", "Slay Voidgloom Seraph III!", "Only inside The Rift!". A sixth-row slot in the menu reads "Not released yet!" (a planned seventh line).

**Cost and Combat XP to spawn.** Tiers I/II/III/IV: 2,000 / 7,500 / 20,000 / 50,000 coins for Zombie, Spider, Wolf, Enderman; Tier V (Revenant, Tarantula) 100,000. Blaze 10,000 / 25,000 / 60,000 / 150,000. Costs rose 2021-05-31 (T1 100 to 2,000, T2 2,000 to 7,500, T3 10,000 to 20,000).

| Boss | I | II | III | IV | V |
| --- | --- | --- | --- | --- | --- |
| Revenant | 100 | 1,000 | 2,500 | 5,000 | 10,000 |
| Tarantula | 250 | 650 | 1,500 | 3,000 | 10,000 |
| Sven | 750 | 2,000 | 5,000 | 10,000 | 20,000 |
| Voidgloom | 2,750 | 6,600 | 11,000 | 22,000 | n/a |
| Inferno | 6,000 | 10,000 | 14,000 | 28,000 | n/a |

(Table updated 2026-12-18 to the values after 0.27.2 and 0.28, from guides/slayers.md. Before: Revenant 150 / 1,440 / 2,400 / 4,800 / 6,000, Tarantula V 6,000, Sven 250 / 650 / 1,500 / 3,000, Inferno II-IV 14,400 / 18,000 / 36,000.)

A mob gives at most 75% of the Combat XP needed (anti slayer-trading patch). Miniboss share of bar (Minibosses page): Sycophant 12.5%, Champion 12.5%, Deformed 25%, Atoned Champion 15%, Atoned Revenant 26.7%; Vermin 30%, Beast 30%, Mutant 50%; Pack Enforcer 10%, Follower 8.3%, Alpha 16.7%; Devotee 7.3%, Radical 6.8%, Maniac 22.7%.

**Slayer XP per kill by tier.** I/II/III/IV/V = 5 / 25 / 100 / 500 / 1,500 (Zombie and Spider V = 1,500); Vampire 10 / 25 / 60 / 120 / 160. Boss Combat XP given on death: 50 / 100 / 200 / 500 (Revenant V 2,000).

**Slayer level XP thresholds.**

| Line | L1 | L2 | L3 | L4 | L5 | L6 | L7 | L8 | L9 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Zombie | 5 | 15 | 200 | 1,000 | 5,000 | 20,000 | 100,000 | 400,000 | 1,000,000 |
| Spider (Slayer page) | 5 | 25 | 200 | 1,000 | 5,000 | 20,000 | 100,000 | 400,000 | 1,000,000 |
| Wolf / Enderman / Blaze | 10 | 30 | 250 | 1,500 | 5,000 | 20,000 | 100,000 | 400,000 | 1,000,000 |
| Vampire | 20 | 75 | 240 | 840 | 2,400 | max 5 | | | |

(The Spider Slayer page itself prints 10/25/200/1,000 for levels 1-4: the two pages disagree on level 1.) Two thousand Tier IV quests (about 100M coins) take one line to level 9 without bonuses.

**Level rewards (stats are permanent).**

| Line | L1 | L2 | L3 | L4 | L5 | L6 | L7 | L8 | L9 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Zombie | +2 HP | +2 HP | +3 HP | (secret on page) | | | | +50 HP, +50 Health Regen, Warden Helmet recipe, Zombie Brain mixin | |
| Spider | +1 CD | +1 CD | +1 CD, Spider Catalyst | +1 CD | +2 CD, Tarantula Minion I | +2 CD | +2 CD (and +1% crit chance) | +3 CD, +10 Attack... (stat "aw"), Spider Egg mixin | +3 CD |
| Wolf | +1 Speed | +2 HP | +1 Speed, Maddox Batphone | +2 HP | +1 CD | +3 HP | +2 CD | +1 Speed, lose 5% fewer coins on death, Wolf Fur mixin | +5 HP |
| Enderman | +1 HP | +2 Int | +2 HP | +2 Int | +3 HP | +5 Int | +4 HP | +4 Int, Superpairs RNGesus +15%, End Portal Fumes mixin | +5 HP, +5 Tracking |
| Blaze | +3 HP | +1 Str | +4 HP | +1 True Defense | +5 HP | +2 Str | +6 HP | +2 True Defense, +20% pet XP feeding Wisps Gabagool, Gabagoey mixin | +7 HP, Inferno Fuel Block 10 bits cheaper |
| Vampire | +20 Rift Time | +30 | +45 | +60 | +80 | | | | |

Every level also gives SkyBlock XP (15, 25, 35, 50, 75, 100, 125, 150, 150). Level 6 on Zombie/Spider/Wolf: Auto-Slayer plus +3 token on minibosses. Level 7: 4% cheaper quests. Level 8: a unique perk and a Bartender mixin (God Potion add-on; Vampire has no mixin). Enderman has a level 9 perk. Combat Wisdom: first kill of Tier I, II, III of any line +1 each, Tier IV and V +2 each; max +34 per this snapshot (older sources said +30; the Minecraft Wiki Slayer page says +38 after Sven Tier V, see guides/slayers.md). Bits per boss kill by tier: 2 / 5 / 8 / 12 / 15.

**RNG Meter ("Slayer RNG Meters", Maddox menu item "RNG Meter").** Unlocked per line after a Tier III kill. Slayer XP from Tier III, IV, V kills fills the meter (Pity attribute gives up to 1.1x). Select one drop per line.

```
FinalDropRate = BaseDropRate * (1 + 2 * min(StoredXP, RequiredXP) / RequiredXP)
```

At or above RequiredXP the selected drop is guaranteed on the next boss kill. Required XP for a drop is about 500 / BaseChance (check: Pestilence Rune 6.2679% needs 7,977; Revenant Shard 1.3608% needs 36,742; Foul Flesh 16.1616% needs 3,093; Matcha Dye shows 0.0008% and 75,000,000). Unselected drops do not reset the meter; getting the selected one resets it. Choosing a cheaper drop keeps overflow XP. Since 0.19.12 the previous selection is re-selected automatically. Drops under 5% final rate are boosted by Magic Find (every non-guaranteed slayer drop chat message shows your Magic Find even when it did not apply). Zombie examples (Slayer XP needed): Foul Flesh 3,093; Pestilence Rune I 7,977; Undead Catalyst 24,750; Revenant Catalyst 49,500; Revenant Shard 36,742; Smite VI 124,370; Beheaded Horror 310,925; Snake Rune 332,250; Festering Maggot 367,424; Matcha Dye 75,000,000.

### Revenant Horror (Zombie)

Boss levels and HP: T1 Lv10 500 HP, 15 dmg/s; T2 Lv70 20,000, 25; T3 Lv310 400,000, 120; T4 Lv610 1.5M, 400; T5 Atoned Horror Lv1580 10M, 2,400. Abilities (each tier keeps earlier ones): T1 Life Drain (drains your HP from range), T2 Pestilence (AOE every second, shreds armor 25%), T3 Enrage ("Mad" after 40 s, "Enraged" 5 s later for 12 s, faster and much harder hitting; T3 and T4), T5: Redemption (heals rapidly), Explosive Assault (TNT), Thermonuclear (charge-up explosion).
- Immune to potion effects, abilities of Aspect of the Dragons and Ice Spray Wand; arrows heal it; Voodoo Doll useless. Timer 3 minutes. Atoned Horror: immune to all ability damage, Wither Skeleton pet Death's Touch and Bonemerang; heals 1/1000 max HP per second (double with Derpy); a TNT circle under the target every second, a hit heals the boss 500,000; at 1/3 HP it throws TNT twice as often for the rest of the fight; after 30 s it freezes, bedrock expands, a hidden 5 s countdown with the text "Boom!" above its head, then lightning kills everything within 7 blocks (bypasses End Stone Sword and Mithril Coat). A safe TNT-proof spot exists at -138, 42, -141 in Hub Crypts.
- Minibosses: Revenant Sycophant (T3, 24,000 HP, 300-360 XP, 1 Flesh); Revenant Champion (T4, 90,000, 600, 2-3 Flesh); Deformed Revenant (T4, 360k or 480k, 1,200, 5 Flesh); Atoned Champion (T5, 600,000, 900, 2 Flesh); Atoned Revenant (T5, 2.4M, 1,600, 5 Flesh).
- Drops (level to see it / odds; amounts by tier T1-T5): Revenant Flesh guaranteed (1-3, 9-18, 30-50, 50-64, 63-64); Foul Flesh L1 (about 16%, from T2); Pestilence Rune I L2 (0.67 / 2.61 / 6.33 / 5.42% T2-T5... shown as T2-T5); Undead Catalyst L3 (about 2% T2-T3, 0.6-1.7% T4-T5); Severed Hand L4 (0.4-0.8%); Beheaded Horror L5 (0.08-0.16%); Revenant Catalyst L6 (about 1%); Snake Rune I L6 (0.14-0.16%, T4-T5); Scythe Blade L7 (0.06-0.1%); Revenant Viscera L7 (T5 only, 1-2, 13.77%); Revenant Shard (T3+, 0.8-1.4%); Shredded Sinew L7 (T5, 0.06%); Warden Heart L7 (T5, 0.01%); Matcha Dye 0.0000067% (T1) to 0.0002% (T5); Smite VI (RNG, 0.4%) and Festering Maggot are also in the meter.

### Tarantula Broodfather (Spider)

| Tier | Lvl | HP | Dmg/s | Ability |
| --- | --- | --- | --- | --- |
| I | 10 | 750 to 1,000 (page lists both) | 35 | Backstab: leaps behind you; hits from behind +50% damage |
| II | 90 | 30,000 | 55 | Backstab +75%; Noxious Paralysis: your Vitality -25%, and -0.5% Speed cap every fifth hit (stacking) |
| III | 470 | 900,000 | 260 | Backstab +100%; Paralysis -50% Vitality, -1% Speed; Web of Lies at 66% and 33% HP (webs disable teleport until 2 Egg Sacs with 3 HP each are broken, else broodlings hatch) |
| IV | 770 | 2.4M | 530 | Backstab +125%; Paralysis -75%; Web (3 sacs, 6 HP, at 1.6M and 800k); Bat Barrage from 66% (boss immune to magic; each bat costs 1% max HP per second) |
| V | 2012 | 10M (+20M Conjoined Brood = 30M total) | 3,500 (7,000 Conjoined) | Backstab +150%; Paralysis -99% Vitality, -2% Speed; Web (4 sacs, 9 HP, at 6.7M and 3.3M); Bat Barrage (Primordial Bats, 2%/s); Till Death Do Us Part: on death fuses with the Primordial Broodmother into the Conjoined Brood (2x HP and damage, only passive abilities) |

Immune to Aspect of the Dragons and Ice Spray abilities; Tier V is immune to ability damage and regenerates like Atoned Horror. Timer 3 minutes. Minibosses (from killing Spiders, T3+): Tarantula Vermin 54,000 HP (300 XP), Tarantula Beast 144,000 (600), Mutant Tarantula 576,000 (1,200), Primordial Jockey 1M (T5), Primordial Viscount 4M (T5). Drops (Tarantula Web guaranteed 2-4 / 4-8 / 16-32 / 32-48 / 64): Toxic Arrow Poison (about 15-18%), Bite Rune I (0.7-6.5%), Spider Catalyst (L2, 0.2-2%), Tarantula Silk (L2, T5 20%), Bane of Arthropods VI book (L4, about 0.2-0.4%), Tarantula Catalyst (L4), Fly Swatter (L5, 0.08-0.2%), Vial of Venom (L6), Tarantula Talisman (L6), Digested Mosquito (L7, 0.06%), Shriveled Wasp, Ensnared Snail, Primordial Eye (L7, T5 0.02%), Darkness Within Rune I, Brick Red Dye (0.0000001% at T1 up to 0.000004% at T5). Several of these chances are flagged "confirmation needed" on the wiki. Tip: Tarantula Armor gets more defense vs spiders with kills (10,000 kills recommended for T4); Spider Shortbow or better for Egg Sacs.

### Sven Packmaster (Wolf)

| Tier | Lvl | HP | Dmg/s | True dmg/s | Notes |
| --- | --- | --- | --- | --- | --- |
| I | 20 | 2,000 | 60 | 0 | Agile |
| II | 100 | 40,000 | 80 | 10 | True Damage |
| III | 430 | 750,000 | 180 | 50 | Call the pups |
| IV | 700 | 2M | 440 | 200 | Call the pups |

Pre-0.28 numbers. Since 0.28 (2026-12-08): HP 10k / 500k / 2.5M / 10M, damage 200 / 400 / 800 / 1,200 (patch notes), plus Tier V Packmaster Soul (60M HP); see guides/slayers.md.

At 50% HP (Tier III/IV) the Packmaster slows, stops regenerating, is protected, shows "Calling the pups!" then "Protected" over its head, and spawns 1 pup per second for 5 seconds (each has 10% of the boss max HP). Killing all pups resumes normal behaviour. Pups drown in water (the pond by the Mountain near the Ruins is the standard farm spot; grind wolves in Howling Cave and bring one with a Lead). Immune to all ability damage and ranged damage. Timer 4 minutes (3 min before 2019-10-17). Letting it hit you every 15 seconds prevents regeneration. Minibosses: Pack Enforcer (T3, 45,000 HP, 100-150 XP), Sven Follower (T4, 120-125k, 250), Sven Alpha (T4, 480k, 500). Drops: Wolf Tooth guaranteed (1-3, 9-18, 30-50, 50-64); Hamster Wheel (about 16%, T2+); Spirit Rune I (L2, 0.7 / 2.7 / 6.4%); Critical VI book (L4, 0.4-0.8%); Furball (L4, 0.8-1.6%); Red Claw Egg (L5, 0.04-0.12%); Couture Rune I (L6, T4 0.24%); Grizzly Salmon and Overflux Capacitor (L7, T4 0.06% / 0.04%); Celeste Dye (0.0000067% to 0.0001%).

### Voidgloom Seraph (Enderman)

| Tier | Lvl | HP | Dmg/s | Slayer XP |
| --- | --- | --- | --- | --- |
| I | 270 | 300,000 | 1,200 | 5 |
| II | 1,936 | 12M | 5,000 | 25 |
| III | 4,080 | 50M | 12,000 | 100 |
| IV | 8,660 | 210M | 21,000 | 500 |

- **Dissonance**: teleports behind or beside you; half its DPS as AOE.
- **Malevolent Hitshield**: shield with N hits (the Slayer UI value rises per tier; first-pass notes 15/30/60/100), reduced per hit regardless of damage (every arrow counts one). Boss gets +3,000 damage per second while it is up. Ferocity against the boss is divided by 4 while the shield is NOT up.
- **Yang Glyphs** (T2+): holds a beacon about 2 s, throws it; touch it within 5 s or take 1,000 x max HP true damage (instant death). Not thrown while shield is up.
- **Nukekubi Fixations** (T3+): heads travel to random spots near you, float; look at a head for 0.5 s to destroy it. Each head deals DPS that doubles per other living head (first-pass: T3 800 / 3,200 / 9,600 / 25,600 / 64,000 for 1-5 heads, T4 2,000 / 8,000 / 24,000 / 64,000 / 160,000).
- **Broken Heart Radiation** (T4): at 175M, 105M and 35M HP the boss is immune and casts rotating beams; a beam touch is 25% of your HP as true damage and a stacking Vitality debuff; Yang/Nukekubi can still be thrown in this phase but Dissonance deals 0.
- Immune to Aspect of the Dragons, Ice Spray Wand and water; most arrows do nothing (only Juju Shortbow and Terminator damage it), each arrow still removes one shield hit. Timer 4 minutes. Voidling Fanatic and Extremist spawns suppressed nearby. A Tier III kill unlocks Blaze Slayer.
- Minibosses (Endermen): Voidling Devotee (T3, 12M HP, 800 XP, 1 Null Sphere), Voidling Radical (T4, 17M-25M, 1,500-2,000, 2 Null Sphere), Voidcrazed Maniac (T4, 52M-75M, 5,000, 5 Null Sphere).
- Drops (level; amounts/chances; T1-T4 columns): Null Sphere guaranteed (2-3, 14-24, 60-80, 105-155); Twilight Arrow Poison (about 13-15%, T2+); Endersnake Rune I (rare, 2.4% T3, 5.3% T4); Summoning Eye L1 (0.67 / 0.6 / 0.56% for T2/T3/T4); Mana Steal I book (L2); Transmission Tuner (L3); Null Atom, Hazmat Enderman (L4); Pocket Espresso Machine (L4, 0.39% T4); Smarty Pants I, End Rune I (L5); Handy Blood Chalice (L5, 0.18%); Sinful Dice (L6, 0.46%); Exceedingly Rare Ender Artifact Upgrade (L6, 0.03%); Void Conqueror Enderman Skin, Etherwarp Merger (0.42%), Judgement Core (0.06%), Enchant Rune I, Ender Slayer 7 book (0.01%) at L7; Byzantium Dye (0.0000067% to 0.0001%). The old "Awakened Summoning Eye" idea from the first pass does not appear on the drop table now.

### Inferno Demonlord (Blaze, Crimson Isle)

| Tier | Cost | Combat XP | Requirement | HP | Slayer XP |
| --- | --- | --- | --- | --- | --- |
| I | 10,000 | 6,000 | Voidgloom III | 2.5M | 5 |
| II | 25,000 | 14,400 | Inferno I | 10M | 25 |
| III | 60,000 | 18,000 | Inferno II | 45M | 100 |
| IV | 150,000 | 36,000 | Inferno III | 150M | 500 |

- **Immolate** (all tiers): true damage each second, 100 plus a % of your max HP depending on boss HP: T1 5% / 8% at 66% / 12% at 33%; T2 and T3 5 / 10 / 15%; T4 15 / 25 / 35%.
- T1 **Demonsplit**: splits into Quazii and Typhoeus. T2 **Hellion Shield** + **Fire Pillars**. T3 **DDR Apocalypse**: 5 pits near you turn to fire after 1.5 s, standing in it costs 200% max HP per second as true damage.
- **Hellion Shield attunements**: ASHEN, SPIRIT, AURIC, CRYSTAL. Wrong attunement = -99% damage; the shield switches attunement every 8 hits. Match the attunement on your Slayer daggers (Firedust, Kindlebane, Mawdredge, Pyrochaos, Deathripper, Twilight) by switching dagger mode.
- **Demons**: Quazii (Spirit and Crystal only), Typhoeus (Ashen and Auric only); HP 500k / 1.75M / 5M / 10M, damage 2,500 / 8,000 / 15,000 / 30,000 by tier; Quazii T3 beam, Typhoeus T4 fire trail; Suffocation ignores the shield.
- **Fire Pillars**: boss forms a fireball for 3.5 s and throws it nearby; a 4-block pillar appears; left-click it 8 times within 7 s (Wisp pet recommended) or everyone dies.
- Minibosses (Blaze, T3+): Flare Demon (9M-12M HP, 1,200 XP, 1 Ashe, T3), Kindleheart Demon (17.5M, 2,400, T4), Burningsoul Demon (50M, 8,000, T4). Combat XP per mob: Bald Blaze 10, Blaze/Mutated Blaze/Bezal 120, Smoldering Blaze 240, Millennia-Aged Blaze 660, Ashfang 2,000.
- Drops: Derelict Ashe guaranteed (6-8, 12-22, 60-80, 110-155); Enchanted Blaze Powder (about 12-21%); Lavatears Rune I (1%); Wisp's Ice-Flavored Water splash; Bundle of Magma Arrows; Mana Disintegrator (L2); Scorched Books (L2); Kelvin Inverter (L3); Blaze Rod / Glowstone / Magma Cream / Nether Wart Distillate (L3, 4.6-5.1%), Gabagool Distillate (2.5-2.8%); Scorched Power Crystal and Archfiend Dice (L4); Fire Aspect III book, Fiery Burst Rune I, Flawed Opal Gemstone 240-400 (L5, T4); Duplex I (L6); High Class Archfiend Dice (0.25%), Wilson's Engineering Plans (0.09%), Subzero Inverter (0.09%) at L7; Flame Dye. Level rewards include four slayer dagger tiers, Wisp upgrade stones, Burststopper items and Destruction/Annihilation cloaks (equipment).

### Riftstalker Bloodfiend (Vampire, Rift only)

| Tier | HP (hearts) | Cost (Motes) | Slayer XP | Steak Stake threshold (HP) |
| --- | --- | --- | --- | --- |
| I | 625 | 2,000 | 10 | 125 |
| II | 1,100 | 4,000 | 25 | 220 |
| III | 1,800 | 5,000 | 60 | 360 |
| IV | 2,400 | 7,000 | 120 | 480 |
| V | 3,000 | 10,000 | 160 | 600 |

Requires Stone Sword Combat 25 and prior tier kills. It drains hearts (0.5/s at T1, 1/s T2-T4, 1.5/s T5). Mechanics: Spectral Form, Mania (immune; punishes standing outside the safe ring), Twinclaws and Stonewrath with Clotgoyles (T2+), Impel and Killer Spring (T3), Blood Ichor (T5). Steak Stake does +1,000 Rift Damage once the boss is under its threshold. No minibosses, no mixin. Motes dropped by the boss can pay the quest cost. Drops: Coven Seal guaranteed (8-10 at T1 up to 64-128 at T5), Quantum bundle and Soultwist Rune I 20%, Bubba Blister and Fang-tastic Chocolate Chip 15%, Guardian Lucky Block 10%, The One bundle 3%, McGrubber's Burger and Unfanged Vampire Part 2%, Sangria Dye under 1%. Vampire and Enderman are the only island-exclusive Slayers.

### Spider's Den, Broodmother, Arachne

- Reach: Launch Pad behind the Graveyard once Combat level 1, Portal, or Travel Scroll (separate sub-server). 19 fairy souls. NPCs: Haymitch, Rick, Grandma Wolf, Shaggy, Bramass Beastslayer, Archaeologist, Spider Tamer.
- Sub-regions: Spider Mound (weaker mobs, Broodmother at the top), Grandma's House, Gravel Mines, Arachne's Burrow (spiders drop Arachne's Calling), Archaeologist's Camp, Arachne's Sanctuary (Arachne altar at -282, 49, -178).
- Mobs: Dasher (dashes), Splitter (spawns silverfish on death), Weaver (shoots web), Voracious (high HP and damage), Spider Jockey (skeleton rider), Silverfish, Gravel Skeleton, Rain Slime and Toxic Rain Slime (only in rain/thunder).
- Weather cycle: 40 min clear, 20 min rain; rain gives +50 Fishing Speed, every third rain is a thunderstorm with +3 Sea Creature Chance and Toxic Rain Slimes.
- **Broodmother**: Lv12, 6,000 HP, 250 damage, damage cap 300 per hit. Respawns exactly 10 minutes after the previous kill; status text steps: Slain (10-9 min), Dormant (9-6), Soon (6-3), Awakening (3-1), Imminent (under 1), Alive. Drops String, Spider Eye, Spider Talisman (100%), Luxurious Spool 5%, Tarantula Pet (epic 0.02%, legendary 0.008%), Travel Scroll to Spider's Den Top of Nest 0.03%; spawns 4-5 cave spiders on death. Also appears in Stranded with 100,000 HP.
- **Arachne**: weak version Lv300, 20,000 HP, 300 damage, summoned by placing 4 Arachne's Callings; strong Lv500, 100,000 HP, 6,000 damage, summoned with 1 Arachne Crystal. Damage cap 1,000 per hit (Livid Dagger backstab bypasses). At 50% and 20% HP she splits into 10 then 20 Arachne's Brood (4,000 HP or 20,000 HP) and returns when they die. Venom Shot if she has not hit you for about 6 s (poisons you toward about 1% HP, survives death). Not killed in 10 minutes: "Arachne is bored with your feeble attempt!" and despawn. Needs Combat 15 for the strong one. Immune to magic damage and arrows. Can spawn Runic.
  - Dialogue lines (current lesser version): "[BOSS] Arachne: A befitting welcome!", "Spiders in my Den, can you count to ten?", "A rough fight! ... Arise my children!", defeat "No, this is impossible... I will be back, even stronger!"; Venom Shot message "Arachne used Venom Shot on you hitting you for # damage and infecting you with venom."
  - Loot (lesser): Arachne Fragment, Luxurious Spool, 8 Spider Essence, strings and eyes 100%; Soul String by damage rank; Arachne Shard 25%, Arachne's Fang and armor pieces 10% each, Tarantula Pet (epic) 2%; 2,000 coins, 200 Combat XP. Strong: 30 Spider Essence, Soul String (30-32 + 12 per crystal for top 5), Dark Queen's Soul (100% if you placed a crystal, 50% top 3), Arack 25%, armor pieces 25%, Arachne Shard 25%, Tarantula Pet (legendary) 2%; 8,000 coins, 400 Combat XP.

### The End: Dragons, Zealots, End Stone Protector

**Dragon's Nest.** Entrance Dragon's Gate. During a fight the gate is sealed; damaging it opens it with these chat lines: "The Dragon's Gate is weakening!" (300,000 damage), "...is starting to budge!" (550,000), "...is nearly open!" (800,000), "...has opened!" (1,000,000), each prefixed with a purple symbol. Altar: 8 End Portal Frames; placing an eye converts it to a Sleeping Eye (retrievable until the dragon spawns); unused Sleeping Eyes become Remnant of the Eye after the dragon spawns. Chat when placed: `☬ <player> placed a Summoning Eye! (n/8)`, the 8th adds "Brace yourselves!". Dragon Egg respawns about a minute after a kill. Gregory the Opportunist appears during fights.

**Summoning Eyes.** Sources: Special Zealot 100% drop after the 1/420 spawn; Voidgloom Seraph II-IV (0.67 / 0.6 / 0.56%); Voidling Extremist 0.04%; Draconic Altar sacrifices (about 1-5%). Recombobulating at least 7 eyes guarantees a Superior dragon. Kat upgrades an Ender Dragon pet epic to legendary with 8 eyes and 400M coins.

**Dragon variants** (each 16% except Superior 4%; flying level, HP, damage, defense, speed):

| Dragon | HP | Dmg | Def | Speed | Note |
| --- | --- | --- | --- | --- | --- |
| Protector | 9M | 1,100 | 85 | 140% | Protective Scales (reduced damage) |
| Old | 15M | 1,100 | 18 | 130% | Highest HP, slowest |
| Wise | 9M | 2,200 | 25 | 140% | Fireball and Lightning +20%, more often |
| Unstable | 9M | 1,100 | 25 | 140% | 3,000 contact damage; implosion on death (2,000) |
| Young | 7.5M | 1,100 | 18 | 225% | Fastest, lowest HP |
| Strong | 9M | 1,100 | 25 | 140% | Rush and Contact +20% |
| Superior | 12M | 1,650 | 30 | 180% | All abilities weaker; +15% attacks; Dragon Horn |

There are no Holy dragons (Holy armor/fragments exist as items only). The variant is announced in chat. Dragon fight attacks: Rush (2,000 damage + 55% of your HP as true damage), Fireball (1,700 + 20% HP true), Lightning (1,700 + 20% HP true; blocked by a roof block), contact (50% HP + 2,000). Under 50% HP attacks deal +50%. 5 Ender Crystals spawn in 5 of 10 spots; a crystal within 32 blocks heals the dragon 0.3% per second; destroying one gives a Crystal Fragment and 1,000 damage credit; they respawn 1-2 min later up to 3 times. After a while it summons hostile Zealots. First kill SkyBlock XP: Superior 50, others 25.

**Dragon Weight (loot).** `Weight = Base + 100 * EyesPlaced + 100 * (YourDamage / FirstPlaceDamage)` where Base by damage rank: 1st 300, 2nd 250, 3rd 200, 4th 125, 5th 110, 6th-8th 100, 9th-10th 90, 11th-12th 80, 13th-25th 70, others with over 1 damage 70, under 1 damage 10. Major loot thresholds (weight needed / base chance): Dragon Helmet 295 / 30%, Chestplate 410 / 30%, Leggings 360 / 30%, Boots 290 / 30%; legendary Ender Dragon pet 450 / 0.01% per eye placed; epic pet 449 / 0.05% per eye; Dragon Horn 448 / 30% (Superior only); Aspect of the Dragons 447 / 3% per eye (non-Superior); Dragon Claw 446 / 2% per eye; Dragon Scale 296 / 30% (Young only); Travel Scroll to Dragon's Nest 250 / 35% (Unstable only); Pearlescent Dye separate roll 0.001% (0.002% Superior). A won item subtracts its weight. Leftover weight converts to Dragon Fragments (22 each), Enchanted Ender Pearls (15), Ender Pearls (5). Drops are affected by Magic Find and Pet Luck.

**Zealots.** Level 55, 13,000 HP, 1,250 damage, neutral Endermen unless dragon-summoned. A wave of 16 spawns every 11 seconds (spots set), stops while the egg is respawning. Ender Chest zealots hold a chest and drop extra. Special Zealot: 1/420 (0.2381%) per normal Zealot kill (Zealot Bruiser 1/380, 65,000 HP, 2,500 damage, in Zealot Bruiser Hideout). Multipliers: more than one hit x1.111, 420 (378 if multi-hit) kills without one x2, 630 x3, 840 x4, Enderman pet lvl 100 x1.25, Zealuck I-V x1.02-1.10, Tracking, Enderman Slayer 9 x1.15 (Bruisers). Special Zealot: 2,000 HP, always drops a Summoning Eye, plays the wither spawn sound, and the player who spawned it always gets the Eye (stash if full). Chat: "A special Zealot has spawned nearby!" (green text, purple Zealot) and later "RARE DROP! Summoning Eye". Normal drops: 2-4 Ender Pearl, Enchanted Ender Pearl 2% (Bruiser 4%), Pearlescent Dye 0.00001%; 40 Combat XP.
**End Stone Protector**: 5,000 Zealot kills in the lobby since the last one; every 1,000 kills the chat says "You feel a tremor from beneath the earth!" and the body rises; at 5,000 "The ground begins to shake as an End Stone Protector rises from below!" and it appears 20 s later. 5M HP, 150 defense, 1,200 damage. Tab widget phases: Resting, Dormant, Agitated, Disturbed, Awakening, Summoned. Weight = Base (1st 200, 2nd 175, 3rd 150, 4th 125, 5th 110, 6-8 100 ...) + ZealotsKilled (max 100) + 50 x damage share. Drops Tier Boost Core (250 weight, 0.2%), legendary Golem Pet (235, 0.6%), epic Golem Pet (220, 2%), End Stone Rose, Crystal Fragments, Enchanted End Stone.

## What the game shows

Only strings that the wiki explicitly prints are given as exact; everything else is marked.

**Maddox menu (title "Slayer"; confirmed from /UI).** Slots: row 2 col 2..8 = Revenant Horror (Rotten Flesh, `☠ Revenant Horror`, lore "Abhorrent Zombie stuck between life and death for an eternity.", "Click to view boss!"), Tarantula Broodfather (Cobweb; lore "Monstrous Spider who poisons and devours its victims."; locked line "Slay Revenant Horror II!"), Sven Packmaster (Raw Mutton; "Slay Tarantula Broodfather II!"), Voidgloom Seraph (Ender Pearl; "Slay Sven Packmaster IV!"), Riftstalker Bloodfiend (Redstone; "Only inside The Rift!"), Inferno Demonlord (Blaze Powder; "Slay Voidgloom Seraph III!"), plus a Block of Coal "Not released yet!". Row 4: Auto-Slayer (Gray Dye "Auto-Slayer"), Slayer Leaderboards (Experience Bottle), Global Combat Wisdom Buff (Wheat; "Total Buff: +0 ☯ Combat Wisdom", "Tier I, II, III grant +1 ☯ Combat Wisdom. Tier IV grants +2"), Slayer Bonus Rewards (Powered Rail; "LVL 6 Earn +3 of any boss's main token drop when slaying its mini-bosses", "LVL 7 Slayers are 4% cheaper"), RNG Meter (Painting; "Your RNG Meter fills with Slayer XP every time you defeat a Tier III or higher!"). Close at row 4 col 5.
**Boss submenu (e.g. "Revenant Horror")**: slots Revenant Horror I..V (names Beginner, Strong, Challenging, Deadly, Excruciating) with lore `Health: ???`, `Damage: ???` until the tier has been attempted, `Reward: 5 Zombie Slayer XP + Boss drops`, `Cost to start: 2,000 coins`, `Click to slay!`, and for locked tiers `Requires Combat Level V!` / X / XV / XXV. Also "Boss Leveling Rewards" (progress bar and `Zombie Slayer XP to LVL 1: 0/5`), "Boss Drops" ("one out of 13 possible drops"), "Slayer Recipes" ("26 recipes"). Confirm menu: title "Confirm", Lime Clay "Confirm" ("Kill Zombies to spawn the boss! Click to start quest!"), Red Clay "Cancel". Drops sub-menu lines: `Tier I amount: 1 to 3`, `Minimum: Tier I`, `Odds: Guaranteed` / `Occasional (20%)`. Level rewards sub-menu: `Zombie Slayer LVL 1, Noob`, `Rewards: +2 Health`, "Reward is secret! Reach LVL 3 to reveal!". Ranks: Noob, Novice, Skilled/Alum, Destroyer, Bulldozer, Savage, King Hunter / Pest Control Genius / Deathripper etc.
**Maddox call dialogue** (Abiphone/Batphone): "[NPC] Maddox: ✆ Hello?", "✆ Hey, what do you need?", "✆ How does a lobster answer? Shello!"; no answer lines in red: "✆ No answer.", "✆ Seems like it's not picking up!", "✆ HEY IT'S NOT PICKING UP STOP TRYING!"; "It's too late now, the phone line is off! Call again!"; "There is no reception in here!". First meeting: "Do you thirst for adventure?"
**RNG Meter menu**: title "Slayer RNG Meter" with items "RNG Meter" per boss; boss meter title e.g. "Revenant Horror RNG Meter", buttons per drop with `Odds: ... (6.2679%)`, `Slayer XP: 0/7,977`, `Click to select!`; header "Stored Slayer XP: 0"; "You don't have an RNG drop selected. Choose one to start progressing towards it!".
**Chat**: wiki confirms these exact lines: `[BOSS] Arachne: ...` lines above; `A special Zealot has spawned nearby!`; `RARE DROP! Summoning Eye`; dragon altar lines `☬ <name> placed a Summoning Eye! (n/8)`; Dragon's Gate lines; `You feel a tremor from beneath the earth!`; `The ground begins to shake as an End Stone Protector rises from below!`; `Arachne is bored with your feeble attempt!`. Slayer rare-drop message was added 2019-10-15 ("chat message + sound FX when getting a rare Slayer drop") and shows Magic Find. Quest start/complete/fail lines, boss spawn line and RNG meter messages are NOT on the wiki [unverified]; commonly seen strings (`SLAYER QUEST STARTED!`, `SLAYER QUEST COMPLETE!`, `NICE! SLAYER BOSS SLAIN!`, `SLAYER QUEST FAILED!`, `» Slay <n> Combat XP worth of <mob>.`) must be captured in game.
**Scoreboard**: the wiki only says the scoreboard shows the quest and progress; exact lines [unverified] (typical: header `Slayer Quest`, boss name and tier, `(n/N) Combat XP`, then `Slay the boss!`). The Settings page lists a "Dynamic Slayer Sidebar" option ("view the required number of kills based on recent mob kills in the sidebar").
**Tab list widgets** (Settings page): a "Slayer" widget (icon Maddox Batphone; shown in locations with mobs for slayers; "information about your slayer progress"); widget for End Stone Protector stages (see above).
**Boss entity**: nametag with the boss name and HP, and a timer countdown above the head; Sven shows "Calling the pups!" then "Protected"; Atoned Horror shows "Boom!"; Revenant Mad/Enraged state is visual. Spawn-owner text ("Spawned by:") is not on the wiki [unverified].
**Mobs**: health indicator and level above the head; mob level numbers for bosses in the tables above (e.g. Voidgloom T4 Lv8660).
**Damage popup**: grey digits, crits gradient with stars, Ring of Love heart (Combat Mechanics).

## Where a mod can help

1. **Slayer quest HUD and tracker.** Boss type/tier, XP bar, kills-to-spawn estimate (Combat XP per mob table), boss HP, countdown (3 or 4 minutes), miniboss alert. Data: scoreboard, boss and armor stand nametags, chat. Stats tracker: kills per tier, time per boss, profit per hour (cost from Maddox cost table, drops from rare-drop chat and bazaar prices), RNG meter percent from the GUI tooltip.
2. **Boss highlight and ownership filter**: outline your own boss and minibosses, dim others. Info only.
3. **Voidgloom helper**: hitshield counter (arrows count), Yang Glyph beacon highlight (5 s warning), Nukekubi head count and look-direction cue, Broken Heart phase alerts at 175M/105M/35M. Auto aim or auto break glyphs is **rules risk**.
4. **Inferno helper**: attunement color from shield, "use dagger X now" cue, pillar timer (7 s, 8 hits), DDR pit warnings. Auto swapping daggers is **rules risk**.
5. **Revenant and Tarantula warnings**: Atoned Horror "Boom!" 5 s countdown and 7-block radius circle; Enraged state timer (40 s, 5 s, 12 s); Broodfather egg sacs and Web of Lies HP thresholds; Backstab warning; Sven pup phase.
6. **RNG meter overlay** with required XP = 500 / base chance and expected kills left; slayer XP/level calculator using the threshold table.
7. **Combat stats calculators**: EHP, damage reduction, expected hit damage for the held weapon (formulas above; verify against live values), Ferocity hits per second, mana pool, ability damage preview from Intelligence and scaling.
8. **Bestiary tracker**: kills to next tier and total using the 7-bracket table; milestone claim reminder; per-area summary. Data: Bestiary GUI tooltips.
9. **Dragon fight tools**: eye counter on altars, variant announcement HUD, dragon weight/loot estimate from damage rank and eyes placed, crystal destroy reminders, Special Zealot spawn counter (1/420 with pity multipliers), Zealot kill counter toward End Stone Protector (5,000), Gregory presence. Auto placing eyes is **rules risk**.
10. **Spider's Den timers**: Broodmother status from the nametag text (Slain, Dormant, Soon, Awakening, Imminent, Alive), rain and thunderstorm cycle (40/20 minutes), Arachne altar location.
11. **Mob tag parsing**: level and HP from the nametag for kill-time ETA and "can I one-shot this" hints.
12. **Maddox shortcuts**: a "call Maddox" keybind and a reminder when the Batphone is off cooldown; auto-restarting quests beyond the built-in Auto-Slayer is **rules risk** (macro-like).

## Open questions

- Exact chat and scoreboard strings for slayer quest start, boss spawn, completion, failure and RNG meter progress (wiki does not list them; capture from a live client).
- The "Spawned by" nametag format and the exact armor-stand layout of slayer bosses.
- Whether Bestiary milestone health is +1 per milestone (Bestiary page) or +2 per Bestiary level (Health page); family total 214 vs 218.
- Spider Slayer level 1 threshold (5 on the Slayer page, 10 on the Spider Slayer page) and Spider LVL 7-8 stat details (Slayer page shows +1% crit at 7).
- Voidgloom Hitshield hit counts per tier and Nukekubi DPS numbers (taken from the earlier pass; the full Behavior text was cut off in this read).
- Miniboss HP/XP mismatches between boss pages and the Minibosses page (Deformed Revenant 360k vs 480k, Voidling Radical 17M vs 25M, Maniac 52M vs 75M, Flare Demon 9M vs 12M).
- Tarantula Broodfather T1 HP (750 vs 1,000) and many drop chances are marked "confirmation needed".
- Giant Killer details in the damage formula and the wiki's worked example mismatch; Health Regen page is flagged outdated.
- Slayer drop tables in the Tarantula and Sven RNG meter UI pages were not read in full (Wolf/Spider/Enderman/Blaze/Vampire meter costs).
- Exact Maddox tier V requirements for Zombie in 2026 (Zombie Slayer 7 plus Combat 25) and any current Mayor-perk effects on slayer costs.
