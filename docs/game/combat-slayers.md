# Combat and Slayers

> Sources: Minecraft Wiki (MCW), read 2026-12-25, with revision ids: Damage Calculation (903661), Combat (885883), Ferocity (901922), Crit Chance (901914), Health (899935), Health Regen (904526), Mana (841199), Defense (902010), Mob Types (889192), Mob Modifiers (822421), Weather (898252), Spider's Den (866765), Broodmother (891629), Arachne (899203), Arachne's Brood (891560), Arachne's Keeper (891564), Slayer (897613), RNG Meter (892146), the six boss pages (Revenant Horror 892174, Tarantula Broodfather 904638, Sven Packmaster 904456, Voidgloom Seraph 900305, Inferno Demonlord 902880, Riftstalker Bloodfiend 903277), the six Slayer skill pages, Maddox the Slayer (882332), Maddox Batphone (900216), Aatrox (891538). Patch notes [0.28](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_8), [0.27.3](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/November_17) and [0.27.2](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/October_6), searched for combat. Menu texts and lines marked *(Fandom)* are from the Fandom wiki, snapshot of 2026-12-14. *(ours)* marks our own sums.

> **Brought up to date 2026-12-25 to patch 0.28.** These guides are newer and win where they differ: [slayers.md](guides/slayers.md), [bestiary.md](guides/bestiary.md), [dragons-and-the-end.md](guides/dragons-and-the-end.md), [magic-find-pet-growth.md](guides/magic-find-pet-growth.md). Not checked again: the Maddox menu texts below, which are from Fandom and partly from before 0.27.3.

## Overview

Combat is the "kill mobs for loot and Combat XP" half of SkyBlock. Around it sit four systems a mod can read:

- **Stats and damage math**: weapon damage, Strength, Crit, Ferocity, Ability Damage, Mana, Defense, True Defense, Health. All have closed-form formulas (below).
- **Bestiary**: per-mob kill tracking with tier rewards and a global milestone ladder.
- **Slayers**: the main repeatable boss system. The player buys a quest from Maddox, kills a mob type until a Combat XP bar fills, a boss spawns where the last mob died, the player kills it before a timer runs out. Six lines: Zombie (Revenant Horror), Spider (Tarantula Broodfather), Wolf (Sven Packmaster), Enderman (Voidgloom Seraph), Blaze (Inferno Demonlord), Vampire (Riftstalker Bloodfiend, Rift only).
- **The End and Spider's Den bosses** outside Slayer: Ender Dragons (summoned with Summoning Eyes), End Stone Protector, Zealots (Eye farming), Broodmother, Arachne.

What the 2026 updates changed for a mod:

- **0.24.2 (February):** Maddox moved to the new Hub Tavern.
- **0.26.1 (July):** many attacks now deal a fixed amount of true damage instead of a share of your health.
- **0.27 (August):** shorter Bestiary families.
- **0.27.2 (October):** new mob levels, Combat XP and coins on almost every mob. A slayer boss itself gives only 5 Combat XP.
- **0.27.3 (November):** every slayer drop rolls on its own at a flat chance, and Magic Find works on nearly all mob drops. Boss name tags show who spawned them.
- **0.28 (December):** Wolf Slayer rebuilt, with a Tier V. Revenant, Tarantula and Sven have five tiers, Voidgloom and Inferno four. Slayer bosses and their mobs glow for their owner, and slayer quests come first on the sidebar.

**Old constants are the main risk.** A level, health or XP number from a guide or mod made before October 2026 is probably wrong.

## Mechanics

### Damage formula (melee and bow)

All percentages as decimals. Inputs come from the SkyBlock Menu stat breakdown with the weapon held. Bestiary Strength for the target mob is added to Strength.

```
InitialDamage = (5 + WeaponDMG) * (1 + Strength/100) * (1 + CritDamage/100 if crit)
Additive      = 1 + (sum of all additive buffs in percent) / 100
FinalDamage   = floor( InitialDamage * Additive * (product of all multiplicative buffs) * damage reduction )
```

- **Which buff is which cannot be read from the item text.** MCW keeps a list per item. Some examples:

| Additive (all summed) | Multiplicative (each its own factor) |
| --- | --- |
| Combat level; damage enchantments (Sharpness, Smite, Power, First Strike, Giant Killer, Execute...); Habanero Tactics +20 or +25 with slayer weapons | Halberd of the Shredded (+250% is x3.5) |
| Golden Dragon's Legendary Treasure, up to +250; Lion, Tiger, Zombie and Ender Dragon pets | Hedgehog on pests (x2), Loving |
| Warden Helmet, +20 per 25 Speed; Tuxedo; Final Destination +100; Crimson stacks +10 each; Ring of Love +100 | Implosion Belt (x1.25), Extra Infliction |
| Tarantula Armor, every 4th hit: +200; Primordial Armor, every 3rd hit: +150 (unconfirmed) | Reaper Armor on mobs that are not undead (x0.01) |

- **Combat level:** +4% per level up to 50, then +1% per level. Level 50 is +200%, level 60 is +210%.
- **Enchantments with a condition:**
  - Giant Killer: 0.1 / 0.2 / 0.3 / 0.4 / 0.6 / 0.9 / 1.2% for each percent of health the target has above yours, capped at 5 / 10 / 15 / 20 / 30 / 45 / 65%.
  - Titan Killer: 2 / 4 / 6 / 8 / 12 / 16 / 20% per 100 Defense of the target, capped at 6 / 12 / 18 / 24 / 40 / 60 / 80%.
  - Execute: 0.2 / 0.4 / 0.6 / 0.8 / 1 / 1.25% per percent of missing health.
  - Prosecute: 0.1 / 0.2 / 0.3 / 0.4 / 0.7 / 1% per percent of health left.
- **Boss damage cap:** many bosses have a threshold, and only a tenth of the damage above it counts. The additive part applies before the cap, some multiplicative effects (Extra Infliction) after it. Arachne instead takes at most 1,000 per hit and the Broodmother 5% of her health.
- Added after everything, and still scaled by Crit Damage *(Fandom)*: End Stone Bow, One Punch (Dragon Essence perk), Soul Eater.
- Check a calculator against a live weapon before shipping it.
- **Crit:** base Crit Chance 30%, +0.5% per Combat level, so 60% at most from the base. Base Crit Damage 50; Spider and Wolf Slayer levels add to it. Crit Chance above 100% is hidden in the normal view but works (Overload); the stat breakdown shows it as "Flat".

**Damage indicator:**

| Hit | Looks like |
| --- | --- |
| Normal | `123` in grey |
| Critical | `✧123,456✧`, a white to red gradient |
| Tarantula or Primordial Armor bonus hit | a `+` at the end, such as `✧123,456✧+` |
| Ring of Love | a pink `❤` at the end |
| Fire Aspect, Venomous, Thunderlord or Thunderbolt | the number alone, in its own colour |

The display clamps at 2,147,483,647 *(Fandom)*.

### Ability Damage

```
AbilityDamage = BaseAbilityDamage * (1 + (Intelligence/100) * AbilityScaling) * (1 + BonusAbilityDmgStat/100)
```

The additive and multiplicative buffs from above apply too, with exceptions: Dragon Rage ignores the additive part. Examples, base damage and scaling:

| Item | Base | Scaling | Item | Base | Scaling |
| --- | --- | --- | --- | --- | --- |
| Aspect of the Dragons | 12,000 | 0.1 | Midas Staff | up to 43,400 | 0.3 |
| Implosion, Wither Impact | 10,000 | 0.3 | Fire Veil Wand | 15,000 | 0.3 |
| Ice Spray Wand | 17,000 | 0.1 | Fire Fury Staff | 42,000 | 0.3 |
| Spirit Sceptre | 2,000 | 0.2 | Staff of the Volcano | 24,000 | 0.3 |
| Giant's Sword | 100,000 | 0.05 | Jerry-chine Gun | 500 | 0.2 |
| Voodoo Doll | 1,500 | 1 | Ink Wand | 10,000 | 1 |

In the Catacombs the base damage grows with your Catacombs stat bonus.

### Ferocity

Each point is a 1% chance for an extra hit, and every full 100 is a sure one: 250 Ferocity hits three times in all and has a 50% chance for a fourth hit. Works for melee and arrows, not magic. Does not trigger Life Steal or Drain. Melee Ferocity fails beyond 6 blocks from the target. The maximum is 500. The Voidgloom Seraph takes only a quarter of your Ferocity while its Hitshield is down, and Ferocity does not get through the Inferno Demonlord's shield.

### Defense, Effective Health, True Defense

```
DamageReduction = Def / (Def + 100)
EHP             = HP * (1 + Def/100)
TrueDamageReduction = TrueDef / (TrueDef + 100)      (same shape; EHP vs true damage uses TrueDef)
```

Defense does not reduce true damage, True Defense does not reduce normal damage. Some attacks ignore True Defense as well (Quazii's beam and Typhoeus's trail).

Base Health is 100. Permanent sources: Farming up to +242, Fishing +192, Carpentry +50, SkyBlock Level +5 per level and 5 more at every tenth level, slayer levels +86 in all, Bestiary milestones (+1 each). Absorption is temporary and does not regenerate.

### Health regeneration

```
HealPerTick = (MaxHealth/100 + 1.5) * (HealthRegen/100)       base interval 1 second, base Health Regen 100
```

The interval was 2 seconds on Fandom; MCW says 1 second. Zombie Slayer VIII gives +30 Health Regen. Health Regen does not change healing from abilities; that is Mending. Since 0.26.1 killing your own slayer boss also heals you: 40 / 80 / 120 / 160 / 200 Health per second by tier, for 6 to 10 seconds by slayer level (not the Bloodfiend).

### Mana

- Max Mana = 100 + Intelligence (1 per point).
- Regen = 2% of max mana per second (base). Orbs and flares multiply it: Mana Flux x1.5, Overflux x2, Plasmaflux and SOS Flare x2.25.
- Overflow Mana (from Soulflow accessories) is a separate pool, used only when normal Mana is not enough; it does not regenerate and survives lobby switches. The most one conversion gives is 780. Mana is shown on the action bar next to HP and Defense.
- Some abilities cost a % of max mana (End Stone Sword, Staff of the Rising Sun 10%).

### Mob levels, types, modifiers

- Mobs show a health indicator and a level above their head. **Since 0.27.2 level, Combat XP, coins and experience orbs come from one formula over health and damage,** so all four move whenever a mob is rebalanced. The least a mob gives is 5 Combat XP. Mobs spawned on the Private Island give none.
- Mob types decide which damage enchantment applies. `/mobtypes` opens the list, after you have talked to Ike in the Spider's Den:

| Type | Enchantment | Type | Enchantment |
| --- | --- | --- | --- |
| Undead, Skeletal, Wither | Smite | Cubic | Cubism |
| Ender | Ender Slayer | Infernal | Smoldering |
| Arthropod | Bane of Arthropods | Magmatic | Pyroclasm |
| Animal | Butcher | Aquatic | Impaling |
| Airborne | Gravity | Woodland | Woodsplitter |

- Types with their own tool: Pest (vacuum), Glacial (pickaxe or drill), Woodland (axe or huntaxe). Shielded mobs take a number of hits, not damage.
- More types without an enchantment: Arcane, Construct, Critter, Elusive, Frozen, Humanoid, Mythological, Spooky, Subterranean, Timid.
- Modifiers: **Corrupted** (2x damage and, on Fandom, 3x health; drops Corrupted Fragments and Sulphur; from a Totem of Corruption or a Sulphur block, sometimes by itself on the Crimson Isle) and **Runic** (mostly 4x health and more damage, drops runes). Bosses and minibosses normally have neither, but MCW names Arachne and, unconfirmed, the Broodmother as exceptions for Runic. Dungeon-only: Flaming, Stormy, Speedy, Fortified, Healthy, Healing.

### Combat skill

Combat XP from mobs is multiplied by Combat Wisdom. Rewards for each level: +0.5% Crit Chance, damage (above), Magic Find, coins and SkyBlock XP. Max level 60.

| Combat level | Opens |
| --- | --- |
| I | Spider's Den |
| V, X, XV, XXV | slayer Tiers II, III, IV, V |
| XII | The End |
| XX | Zealot Bruiser Hideout |
| XXII | Crimson Isle |
| XXV | Void Sepulture |

Magic Find per level is 0.1 up to 10, 0.2 to 20, 0.3 to 30, 0.4 to 40 and 0.5 to 60, which makes 20 in all.

### Bestiary

Every threshold, family end and reward is in [guides/bestiary.md](guides/bestiary.md). What a mod needs to know:

- 360 families, 5,135 tiers, 513 milestones after 0.28 *(ours, from the kill tables)*. The live menu of 2026-12-14 shows a SkyBlock XP maximum of 5,665, which fits 5,155 tiers, so read the total from the menu. A milestone is every 10 tiers.
- A family has one of **8 kill brackets**, or one of 5 for critters, and ends at tier 5, 10, 15, 20 or 25. Total kills:

| Tier | B1 | B2 | B3 | B4 | B5 | B6 | B7 | B8 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 5 | 200 | 50 | 20 | 15 | 7 | 7 | 7 | 5 |
| 10 | 3,000 | 750 | 300 | 75 | 30 | 25 | 20 | 20 |
| 15 | 40,000 | 10,000 | 4,000 | 1,000 | 400 | 250 | 100 | 50 |
| 20 | 100,000 | 25,000 | 10,000 | 3,000 | 1,000 | 750 | 500 | 100 |
| 25 | 1,000,000 | 250,000 | 100,000 | 25,000 | 10,000 | 7,500 | 3,000 | 200 |

- **Each tier** gives +3 Magic Find and +3 Strength against that family, +2% coins, more experience orbs and 1 SkyBlock XP. Pests and critters have other rewards.
- **Each milestone** gives Health, every 5th Combat XP (from 5,000 up to 1,000,000), every 10th 10 SkyBlock XP. Rewards wait in the menu until claimed. Combat Wisdom does not raise them.
- **Kill credit:** helping is enough; the 0.19.2 notes name the five who dealt the most damage. Your own sea creature always counts. In the Catacombs some mobs count for the party, in Kuudra all do. If the camera has not moved for a long time (one hour on MCW, unconfirmed) kills do not count.
- **The caps were cut in 2026.** Kills for the last tier: Zealot and Voidling Fanatic 10,000; Dragon 250; End Stone Protector, Arachne and Broodmother 100; Arachne's Keeper 250; Crypt Ghoul 25,000; Wolf 4,000; Golden Ghoul 1,000; all eight Private Island families 50.
- Slayer bosses have no family.
- Places named in the menu *(Fandom)*: Private Island, Hub, The Farming Islands, Garden, Spider's Den, The End, Crimson Isle, Deep Caverns, Dwarven Mines, Crystal Hollows, The Park, Galatea, Spooky Festival, The Catacombs, Fishing, Mythological Creatures, Jerry, Kuudra. The Critter Safari has a page of its own, `(1/2) Bestiary ➜ Critter Safari`.

### Slayer system

How to start, what to bring, prices, spawn XP, health, damage and mobs to farm are in [guides/slayers.md](guides/slayers.md). This part holds what a mod reads or computes.

**Maddox the Slayer.** Hub Tavern basement, at about -83.5, 68, -129.5. Remote access: Maddox Batphone (id `AATROX_BATPHONE`; recipe at **Zombie Slayer III** since 0.28: 7 Enchanted Cobblestone, 1 Enchanted Redstone, 1 Enchanted Iron; call cooldown 20 seconds) or an Abiphone contact, for which he takes a Batphone. No reception in Dungeons and the Rift. Vampire quests use Maddox in Stillgore Château (Rift) or the Maddox Badphone (Batphone plus 8 Coven Seals).

**Quest flow.**
1. Choose line and tier in the Maddox menu, pay Coins (Motes in the Rift). One active quest; Fandom says one per dimension.
2. Kill the matching mob type. Each kill adds the mob's Combat XP (shown on the scoreboard; Settings has "Dynamic Slayer Sidebar", which shows the kills left from recent kills). One mob fills at most 75% of the bar.
3. Tier III and up: minibosses. Each valid kill has a 20% chance (30% with Wolf Slayer VIII), but only after another 19% of the bar since the last one and at least 1 second later. The progress is stored on the quest, so changing the lobby does not reset it. The stronger kind comes 1 time in 5; 1 in 8 for Sven IV, 1 in 3 for Tarantula V. Up to 5 damage dealers get the XP. They leave after 60 seconds without a fight.
4. At full bar the boss spawns where the last mob died. It cannot spawn near the Hub Village, and entering the Village despawns it (quest fails).
5. A timer shows above the boss head: 3 minutes (Revenant, Tarantula), 4 minutes (Sven, Voidgloom). Fail on timeout or death. After a server restart the boss is gone but the bar stays full: the next valid kill spawns it again.
6. Slayer XP comes with your own finished quest only. You can hurt another player's boss or miniboss only if you have unlocked that tier yourself.
- Boss common traits: immune to Knockback; rapid regeneration if it has not hit a player for a while; a "slam dunk" with true damage if boss or target stays in the same block.
- **Drops roll one by one since 0.27.3,** so one boss can give many items. Magic Find applies, also from Looting. The token drop is always there: Revenant Flesh, Tarantula Web, Wolf Tooth, Null Sphere, Derelict Ashe, Coven Seal.
- **Auto-Slayer** needs Zombie, Spider and Wolf Slayer all at VI. It claims the XP and starts the next quest of the same type and tier, paying from purse, then bank. Since 0.28 it has three modes: disabled, only on success, on success and fail.
- With all three at VI, minibosses drop 3 more tokens. With all three at VII, quests cost 4% less.
- Aatrox as mayor: "SLASHED Pricing" (half price), "Slayer XP Buff" (+25% Slayer XP), "Pathfinder" (+20 Magic Find, doubled on slayer bosses).

**Unlock chain.** Revenant II opens Tarantula, Tarantula II opens Sven, Sven IV opens Voidgloom, Voidgloom III opens Inferno. The Vampire line needs a Sven kill: Tier III on MCW's boss page (903277), Tier II on its Slayer page. Maddox in the Rift also wants to be shown a Healing Melon first. The Maddox menu tooltips: "Slay Revenant Horror II!", "Slay Tarantula Broodfather II!", "Slay Sven Packmaster IV!", "Slay Voidgloom Seraph III!", "Only inside The Rift!". A sixth-row slot in the menu reads "Not released yet!" (a planned seventh line; the Guardian Slayer was put on pause in 0.27.3, another new one is planned for 2027). Tier V needs the line's Slayer level VII and Combat XXV.

**Names and levels on the bosses.** Slayer levels changed in 0.27.2 (Voidgloom IV was Lv7,240 on MCW, Atoned Horror Lv1,580):

| Boss | I | II | III | IV | V |
| --- | --- | --- | --- | --- | --- |
| Revenant Horror | 7 | 44 | 137 | 217 | 377, named Atoned Horror |
| Tarantula Broodfather | 26 | 79 | 193 | 251 | 372, then Conjoined Brood 446 |
| Sven Packmaster | 38 | 88 | 184 | 258 | 512, named Packmaster Soul |
| Voidgloom Seraph | 185 | 393 | 534 | 655 | |
| Inferno Demonlord | 436 | 551 | 695 | 825 | |
| Riftstalker Bloodfiend | 10 | 11 | 12 | 13 | 14 |

The Sven page prints other levels above its drop tables (27 / 75 / 167 / 231 / 487), probably from before 0.28. Do not match a boss by its level.

**Minibosses** (level, health, Combat XP, token drops):

| Line | From Tier III | Tier IV | Tier V |
| --- | --- | --- | --- |
| Zombie | Revenant Sycophant, Lv114, 50k, 513, 1 | Revenant Champion, Lv179, 250k, 1,074, 2; Deformed Revenant, Lv217, 500k, 1,302, 5 | Atoned Champion, Lv271, 1M, 2,032, 2; Atoned Revenant, Lv329, 2.5M, 2,467, 5 |
| Spider | Tarantula Vermin, Lv143, 100k, 643, 1 | Tarantula Beast, Lv210, 500k, 1,260, 2; Mutant Tarantula, Lv251, 750k, 1,506, 5 | Primordial Jockey, Lv304, 1.75M, 2,280, 4; Primordial Viscount, Lv342, 3M, 2,565, 8 |
| Wolf | Pack Enforcer, Lv207, 500k, 931, 1 | Sven Follower, Lv260, 1.25M, 1,560, 2; Sven Alpha, Lv296, 2M, 1,776, 5 | Follower Soul, Lv320, 3M, 2,400, 4; Primal Soul, Lv396, 10M, 2,970, 8 |
| Enderman | Voidling Devotee, Lv373, 7.5M, 1,678, 1 | Voidling Radical, Lv448, 15M, 2,688, 2; Voidcrazed Maniac, Lv512, 30M, 3,072, 5 | |
| Blaze | Flare Demon, Lv381, 8.75M, 1,714, 1 | Kindleheart Demon, Lv456, 17.5M, 2,736, 2; Burningsoul Demon, Lv522, 35M, 3,132, 5 | |

**Slayer XP per boss.** 5 / 25 / 100 / 500 / 1,500 for Tiers I to V; Vampire 10 / 25 / 60 / 120 / 150. Bits by tier: 2 / 5 / 8 / 12 / 15.

**Slayer level XP thresholds** are in [guides/slayers.md](guides/slayers.md#after-the-first-kills-levels-and-drops). The two MCW pages disagree on Spider level I (5 or 10).

**Level rewards (stats are permanent).**

| Line | L1 | L2 | L3 | L4 | L5 | L6 | L7 | L8 | L9 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Zombie | +2 HP | +2 HP | +3 HP | +3 HP | +4 HP, Revenant Minion | +4 HP | +5 HP | +5 HP, +30 Health Regen, Zombie Brain Mixin | +6 HP, Reaper Gem |
| Spider | +1 CD | +1 CD | +1 CD | +1 CD | +2 CD, Tarantula Minion | +2 CD | +2 CD, Survivor Cube | +3 CD, +5 Alchemy Wisdom, Spider Egg Mixin | +3 CD |
| Wolf (0.28) | +1 Speed | +2 HP | +1 Speed | +2 HP, Sven Minion | +1 CD | +3 HP | +2 CD | +1 Speed, minibosses 30% instead of 20%, Wolf Fur Mixin | +5 HP |
| Enderman | +1 HP | +2 Int | +2 HP | +2 Int | +3 HP | +5 Int | +4 HP | +4 Int, RNGesus enchantments in Superpairs +15%, End Portal Fumes | +5 HP, +5 Tracking |
| Blaze | +3 HP | +1 Str | +4 HP | +1 True Defense | +5 HP | +2 Str | +6 HP | +2 True Defense, +20% pet XP from Gabagool for Wisps, Gabagoey Mixin | +7 HP, Inferno Fuel Block 10 Bits cheaper |
| Vampire | +20 Rift Time | +30 | +45 | +60 | +80 | | | | |

HP is Health, CD is Crit Damage. Every level also gives:

- **SkyBlock XP:** 15, 25, 35, 50, 75, 100, 125, 150, 150.
- **Magic Find against that boss** since 0.27.3: +1 for each of levels 1 to 8, +2 for level 9. Vampire: +1 for levels 1 to 4, +2 for level 5.

The first kill of each tier gives Combat Wisdom for good: +1 for Tiers I to III, +2 for IV and V, +38 in all.

**RNG Meter ("Slayer RNG Meters", Maddox menu item "RNG Meter", or `/rng` and `/rngmeter`, without a cookie since 0.27.2).** Opens per line with a Tier III kill. Slayer XP from Tier III, IV and V fills it (the Pity attribute adds 1 to 10%). One selected drop per line.

```
RequiredXP    = 50,000 / BaseDropChance in percent        (22,500 for Vampire; dyes are set by hand)
FinalDropRate = BaseDropRate * (1 + MagicFind/100) * (1 + 2 * min(StoredXP, RequiredXP) / RequiredXP)
```

`BaseDropChance` is the best one among the tiers you have beaten, so the price of an item can fall after a first Tier V. At or above RequiredXP the selected drop is certain on the next boss that can drop it. Other drops do not change the meter; the selected one resets it. The previous selection comes back by itself.

| Zombie example | XP | Zombie example | XP |
| --- | --- | --- | --- |
| Foul Flesh | 5,000 | Scythe Blade | 250,000 |
| Undead Catalyst, Revenant Shard | 50,000 | Snake Rune | 333,333 |
| Revenant Catalyst | 100,000 | Beheaded Horror, Festering Maggot | 500,000 |
| Pestilence Rune, Smite VI | 200,000 | Matcha Dye | 25,000,000 |

These follow from the flat chances *(ours)*; older lists such as 3,093 for Foul Flesh or 75,000,000 for a dye are from before 0.27.3. A rare drop's chat line shows your Magic Find. More: [guides/magic-find-pet-growth.md](guides/magic-find-pet-growth.md#rng-meters-luck-you-can-plan).

### Slayer drops (flat chances since 0.27.3)

"Level" is the Slayer level the drop needs, "from" the lowest tier. The chance is the same in every tier unless two are given. Keep all of this in the data repository, not in code.

**Tokens and dyes**

| Line | Token, Tiers I to V | Dye |
| --- | --- | --- |
| Zombie | Revenant Flesh 1-2 / 4-8 / 8-16 / 16-32 / 32-64 | Matcha |
| Spider | Tarantula Web, the same amounts | Brick Red |
| Wolf | Wolf Tooth, the same amounts | Celeste |
| Enderman | Null Sphere 2-4 / 8-16 / 16-32 / 32-64 | Byzantium |
| Blaze | Derelict Ashe 8-16 / 16-32 / 32-64 / 64-96 | Flame |
| Vampire | Coven Seal 4-8 / 8-16 / 16-32 / 32-64 / 64 (64-128 before 0.27.3) | Sangria |

Dye chance: 0.00004 / 0.0001 / 0.0002 / 0.0004 / 0.001% by tier. Sangria: 0.004 / 0.005 / 0.0067 / 0.01 / 0.02%.

**Zombie**

| Drop | From | Level | Chance |
| --- | --- | --- | --- |
| Foul Flesh (1 / 1 / 2 / 3) | II | none | 10% |
| Pestilence Rune | II | 2 | 0.25% |
| Undead Catalyst | II | 3 | 1% |
| Revenant Catalyst | II | 6 | 0.5% |
| Revenant Shard | III | 3 | 1% |
| Smite VI | III | 4 | 0.25% |
| Beheaded Horror | III | 5 | 0.1% |
| Paragon Shard | IV | 5 | 0.1%, Tier V 0.2% |
| Snake Rune | IV | 6 | 0.15% |
| Festering Maggot | IV | 6 | 0.1% |
| Scythe Blade | IV | 7 | 0.1%, Tier V 0.2% |
| Revenant Viscera | V | 7 | 10% |
| Shredded Sinew | V | 7 | 0.1% |
| Severed Hand | V | 7 | 0.075% |
| Warden Heart | V | 7 | 0.02% |

**Spider**

| Drop | From | Level | Chance |
| --- | --- | --- | --- |
| Toxic Arrow Poison (8 / 16 / 32 / 64) | II | 1 | 5% |
| Spider Catalyst | II | 2 | 1% |
| Bite Rune | II | 3 | 0.25% |
| Tarantula Catalyst | III | 4 | 0.5% |
| Bane of Arthropods VI | III | 4 | 0.25% |
| Fly Swatter | III | 5 | 0.25% |
| Tarantula Talisman | III | 6 | 0.25% |
| Paragon Shard | IV | 5 | 0.1%, Tier V 0.2% |
| Darkness Within Rune | IV | 6 | 0.25% |
| Vial of Venom | IV | 6 | 0.1% |
| Digested Mosquito | IV | 7 | 0.1% |
| Tarantula Silk | V | 7 | 5% |
| Primordial Shard | V | 7 | 1% |
| Shriveled Wasp | V | 7 | 0.2% |
| Ensnared Snail | V | 7 | 0.075% |
| Primordial Eye | V | 7 | 0.02% |

**Wolf (0.28)**

| Drop | From | Level | Chance |
| --- | --- | --- | --- |
| Hamster Wheel (1 / 2 / 3 / 4) | II | 1 or 2 (MCW has both) | 5% |
| Spirit Rune | II | 2 | 0.25% |
| Furball | III | 3 | 1% |
| Critical VI, Butcher VI | III | 4 | 0.25% each |
| Red Claw Egg | III | 5 | 0.2% |
| Slayen't Ring | III | 6 | 0.15% |
| Paragon Shard | IV | 5 | 0.1%, Tier V 0.2% |
| Couture Rune | IV | 6 | 0.15% |
| Bowl of Fresh Air | IV | 6 | 0.1% |
| Overflux Capacitor | IV | 6 or 7 (MCW has both) | 0.1% |
| Grizzly Salmon | IV | 7 | 0.1% |
| Golden Tooth | V | 7 | 10% |
| Packmaster Shard | V | 7 | 1% |
| Ever Regenerating Heart | V | 7 | 0.15% |
| Nature Spirit, Pointy Eye | V | 7 | 0.075% each |
| Soul of the Omega | V | 7 | 0.03% |
| Plasma Nucleus | V | 8 | 0.02% |

**Enderman**

| Drop | From | Level | Chance |
| --- | --- | --- | --- |
| Twilight Arrow Poison (16 / 32 / 64) | II | 1 | 5% |
| Summoning Eye | II | 2 | 1% |
| Endersnake Rune | II | 2 | 0.25% |
| Mana Steal I | III | 2 | 2.5% |
| Transmission Tuner | III | 3 | 2.5% |
| Null Atom | III | 4 | 5% |
| Hazmat Enderman | III | 4 | 1% |
| Big Brain III | III | 4 | 0.25% |
| Pocket Espresso Machine | IV | 4 | 0.5% |
| Smarty Pants I | IV | 5 | 2% |
| End Rune | IV | 5 | 0.5% |
| Handy Blood Chalice | IV | 5 | 0.25% |
| Paragon Shard | IV | 5 | 0.1% |
| Sinful Dice | IV | 6 | 0.25% |
| Exceedingly Rare Ender Artifact Upgrade | IV | 6 | 0.05% |
| Etherwarp Merger | IV | 7 | 0.5% |
| Void Conqueror Enderman Skin | IV | 7 | 0.25% |
| Enchant Rune, End Stone Idol, Judgement Core | IV | 7 | 0.075% each |

**Blaze**

| Drop | From | Level | Chance |
| --- | --- | --- | --- |
| Enchanted Blaze Powder (2 / 8 / 16) | II | 1 | 5% |
| Bundle of Magma Arrows | II | 1 | 5% |
| Wisp's Ice-Flavored Water I Splash Potion | II | 1 | 2.5% |
| Lavatears Rune, Mana Disintegrator | II | 2 | 2.5% each |
| Scorched Books | II | 2 | 1% |
| Gabagool Distillate (4 / 16 / 32) | II | 3 | 5% |
| Kelvin Inverter | II | 3 | 2.5% |
| Inferno Demonlord Shard | II | 3 | 2% |
| Scorched Power Crystal | III | 4 | 2.5% |
| Archfiend Dice | III | 4 | 1% |
| Smoldering VI | III | 4 | 0.25% |
| Fine Opal Gemstone (1-2) | IV | 5 | 2.5% |
| Paragon Shard | IV | 5 | 0.1% |
| Duplex I | IV | 6 | 2% |
| Fiery Burst Rune | IV | 6 | 0.25% |
| High Class Archfiend Dice | IV | 7 | 0.25% |
| Subzero Inverter, Wilson's Engineering Plans | IV | 7 | 0.1% each |
| Sharpness VII | IV | 7 | 0.05% |

**Vampire**

| Drop | From | Level | Chance |
| --- | --- | --- | --- |
| Quantum III bundle, Soultwist Rune | II | 2 | 10% each |
| Bubba Blister, Fang-tastic Chocolate Chip | II | 3 | 7.5% each |
| Guardian Lucky Block | III | 4 | 5% |
| McGrubber's Burger | IV | 5 | 2.5% |
| Unfanged Vampire Part | IV | 5 | 1% |
| The One bundle | V | 5 | 1.75% |

**Slayer Fragments** (0.28) come from Tier IV and V minibosses, only with the Packmaster Shard's attribute, and ignore Magic Find.

### Revenant Horror (Zombie)

Health, damage and gear: [guides/slayers.md](guides/slayers.md#revenant-horror-zombie). Signals for a mod:

- Abilities stack up by tier: Life Drain (I), Pestilence (II: area damage every second, 25% less armour), Enrage (III and IV: "Mad" after 40 s, "Enraged" 5 s later, for 12 s, much harder hits).
- Immune to potion effects and to the abilities of the Aspect of the Dragons and Ice Spray Wand. Arrows do nothing and heal it; the Voodoo Doll does not work either.
- **Tier V, the Atoned Horror:** immune to all ability damage, Death's Touch and Bonemerang. It heals 1/1000 of its maximum health per second. Every second a circle appears under its target and a TNT follows; a hit heals the boss by 500,000. Below 1/3 of its health the TNT comes twice as often, and that stays even if it heals.
- **Lightning:** after 30 s the Atoned Horror stops, bedrock spreads around it and the text "Boom!" stands above its head. A hidden 5 s countdown follows, then lightning kills everything within 7 blocks, also through the End Stone Sword and Mithril Coat.

### Tarantula Broodfather (Spider)

Numbers and gear: [guides/slayers.md](guides/slayers.md#tarantula-broodfather-spider).

- **Web of Lies** at 66% and 33% health from Tier III: 2 / 3 / 4 Egg Sacs with 3 / 6 / 9 health each. Teleports are off until they are broken; if not, Primordial Hatchlings come. Their chat line is in [game-state.md](../game-state.md) (`chat.combat.tarantula_hatchlings`).
- **Bat Barrage** from Tier IV: Primordial Bats deal 0.1% of your maximum health per second each (0.2% at Tier V). The boss is immune to magic damage while they live.
- **Noxious Paralysis** at Tier V also turns off Absorption.
- **Tier V has two bosses in a row:** the Broodfather with 10M, then the Conjoined Brood with 20M. The quest is finished after the second. The price is paid once.
- Immune to the abilities of the Aspect of the Dragons and Ice Spray Wand.

### Sven Packmaster (Wolf), rebuilt in 0.28

Everything written before December 2026 about pups, water and "Protected" is out of date. Numbers and gear: [guides/slayers.md](guides/slayers.md#sven-packmaster-wolf-reworked-in-028).

- Immune to all ability and ranged damage, at every tier.
- **Maul:** area damage every second, with 10 / 50 / 200 / 400 true damage from Tier II to V.
- **Bloodfrenzy stacks** each add 50% to Maul's true damage and make Howl reach farther. Where the count is shown is not known yet; record it.
- **Ferocious Charge:** the boss stops for 2 s, then leaps. Every 5 s, 0.25 s less for each stack.
- **At 50% health** it calls 1 / 2 / 3 / 4 Alpha Pups (Tiers I to IV), each worth 25% damage resistance. All four at Tier IV make it immune.
- **Howl,** from Tier III: 3 s long, a hit every 0.25 s, within 4 blocks plus 2 for each stack, at most 20. A right click with the Edible Mace, Shaman Sword or Pooch Sword stops it and halves the stacks.
- **Tier V, Packmaster Soul:** four Alpha Chiefs. The boss hides in one; 1M damage to that one forces it out for 5 s. At 40M it turns invisible before each change, at 20M it stops hiding.

### Voidgloom Seraph (Enderman)

Numbers and gear: [guides/slayers.md](guides/slayers.md#voidgloom-seraph-enderman).

| Phase | Tier II | Tier III | Tier IV |
| --- | --- | --- | --- |
| Hitshield, at the start and at | 8M, 4M | 33.3M, 16.7M | 140M, 70M |
| Hits on the shield (Tier I: 15) | 30 | 60 | 100 |
| Yang Glyphs from | 6M | 33.3M | 140M |
| Nukekubi heads from | | 16.7M | 70M |
| Broken Heart lasers at | | | 175M, 105M, 35M |

- **Dissonance**: teleports behind or beside you; area damage within 6.5 blocks, not at Tier I.
- **Malevolent Hitshield**: every hit counts one, whatever its damage, and every arrow does too. At Tiers III and IV the boss gains 2,000 damage per second for every 3 s the shield is up. Purple particles surround it.
- **Yang Glyphs**: holds a beacon 2 s, throws it; stand beside or on it within 5 s or everybody in the fight dies. Not thrown while the shield is up.
- **Nukekubi Fixations**: look at a head for 0.5 s to destroy it, also through walls; it hisses. Each head deals 600 (Tier III) or 1,500 (Tier IV) per second, doubled for every other head alive. For 1 to 5 heads that is 600 / 2,400 / 7,200 / 19,200 / 48,000 or 1,500 / 6,000 / 18,000 / 48,000 / 120,000 in all *(ours)*.
- **Broken Heart Radiation**: the boss sits for 8 s. After 2 s it is immune and sends out four groups of beams, 20 blocks long, turning clockwise for 6 s. A beam costs 800 true damage and 12 Vitality for 90 s, and that adds up. Outside the reach of the beams you lose 10% of your health twice per second. Glyphs and heads can come in this phase.
- Bows other than the Juju Shortbow and Terminator only take hits off the shield.
- MCW's history (2024) mentions a rare Awakened Summoning Eye drop, but the current drop table does not have it.

### Inferno Demonlord (Blaze, Crimson Isle)

Numbers and gear: [guides/slayers.md](guides/slayers.md#inferno-demonlord-blaze-crimson-isle).

- **Immolate:** fixed true damage every second since 0.26.1, in three steps at 100 / 66 / 33% health: 45 / 65 / 115 (I), 65 / 130 / 190 (II), 80 / 160 / 320 (III), 385 / 575 / 955 (IV).
- **Hellion Shield attunements** from Tier II: ASHEN, SPIRIT, AURIC, CRYSTAL, in this order, changing after every 8 correct hits. Wrong attunement means 99% less damage. Match the mode of your Slayer daggers: Firedust, Kindlebane and Pyrochaos for Ashen and Auric; Twilight, Mawdredge and Deathripper for Spirit and Crystal.
- **Demons**: Quazii (Spirit and Crystal only, looks like a Wither Skeleton), Typhoeus (Ashen and Auric only, looks like a Pigman). Health 500k / 1.75M / 5M / 10M. From Tier II they take turns: after 8 correct hits one becomes immune and the other can be hurt. Quazii's beam (Tier III up): 1,500 true damage, and it heals him by 20%. Typhoeus's trail: 1,350.
- **Fire Pillars** from Tier II, every 20 s: a fireball for 3.5 s, then a pillar of 4 blocks. Hit it 8 times within 7 s or everybody in the fight dies. It loses a block for every two hits. No Wisp pet needed since 0.26.1.
- **DDR Apocalypse** from Tier III in the last third: up to 5 marked places of orange terracotta near you turn to fire after 1.5 s, for 950 or 2,865 true damage per second.

### Riftstalker Bloodfiend (Vampire, Rift only)

Numbers and gear: [guides/slayers.md](guides/slayers.md#riftstalker-bloodfiend-vampire-rift).

- It drains 0.5 / 1 / 1 / 1 / 1.5 hearts per second. Below 20% health (125 / 220 / 360 / 480 / 600) a Steak Stake adds 1,000 Rift Damage.
- **Mania:** immune for 26 s, although the menu says 22. Tier I at 50% health, Tier II at 60%, Tier III and up twice, at 75% and 40%. Stand in the green ring inside the red circle.
- **Twinclaws** from Tier II, every 7 s. **Clotgoyles** come after Mania and take a heart of your maximum each until they are dead.
- **Impel** from Tier III: the boss orders CLICK UP, CLICK DOWN, JUMP or SNEAK; 2.5 s at Tier III, 2 s above.
- **Killer Spring** after the second Mania from Tier III: click it left and right in turn; 15 s or everybody dies.
- **Blood Ichor** at Tier V: destroy it within 25 s. A Twinclaw thrown at it breaks it.
- No minibosses, no mixin. Each boss drops 1,000 Motes.

### Spider's Den, Broodmother, Arachne

- Reach: Launch Pad behind the Graveyard once Combat level I, Portal, or Travel Scroll (separate sub-server). 19 fairy souls. NPCs: Haymitch, Rick, Grandma Wolf, Shaggy, Bramass Beastslayer, Archaeologist, Spider Tamer, Ike, Michael.
- Sub-regions: Spider Mound (weaker mobs, Broodmother at the top), Grandma's House, Gravel Mines, Michael's Crib (mob types), Arachne's Burrow (higher spiders; Arachne's Keeper drops an Arachne's Calling every time), Archaeologist's Camp (relics), Arachne's Sanctuary (Arachne altar at -282, 49, -178).
- Mobs: Dasher (dashes), Splitter (spawns silverfish on death), Weaver (shoots web), Voracious (high HP and damage), Spider Jockey (skeleton rider), Silverfish, Flint Skeleton (at the Dragon Skeleton, at night), Rain Slime and Toxic Rain Slime (rain or thunderstorm).
- **Weather:** from xx:35 to xx:55 every hour, like the other islands. Rain: +25 Fishing Speed, +2.5 Sea Creature Chance, +5 Combat Wisdom. Every third one is a thunderstorm: +50, +5 and +10, and Toxic Rain Slimes.
- **Broodmother**: Lv41, 3,000 HP, 125 damage. One hit takes at most 5% of her health, so she needs at least 20 hits *(ours)*. **Since 0.27.2 she is back 2.5 minutes after the kill** (10 before). Status text and time left: Slain (2.5 to 2 min), Dormant (2 to 1.5), Soon (1.5 to 1), Awakening (1 min to 30 s), Imminent (under 30 s), Alive. Drops: Enchanted String, Enchanted Spider Eye and Spider Talisman 100%, Travel Scroll to Spider's Den Top of Nest 25%, Luxurious Spool 10%; 307 Combat XP. No Tarantula Pet since 0.27.3. Spawns 4-5 cave spiders on death. On Stranded she has 100,000 HP and no cap.
- **Arachne**: weak version Lv87, 20,000 HP, 300 damage, summoned by placing 4 Arachne's Callings; strong Lv143, 100,000 HP, 600 damage, summoned with 1 Arachne Crystal. (The ids still say 300 and 500, the old levels: `ARACHNE_300`, `ARACHNE_500`.) At most 1,000 damage per hit. At 50% and 20% HP she splits into 10, then 20 Arachne's Brood (4,000 HP or 20,000 HP) and returns when they die. Venom Shot if she has not hit you for about 6 s (poisons you toward about 1% HP, survives death). Not killed in 10 minutes: "Arachne is bored with your feeble attempt!" and despawn. Needs Combat 15 for the strong one. Immune to magic damage and arrows. Can come back Runic.
  - Dialogue lines (current lesser version): "[BOSS] Arachne: Ahhhh...A calling...", "For me...", "That smell...human flesh...and blood.", "Fresh meat, raw and juicy.", then "A befitting welcome!", "Spiders in my Den, can you count to ten?", "A rough fight!", "I have to stretch my legs.", "Arise my children!", defeat "No, this is impossible...", "I will be back, even stronger!"; Venom Shot message *(Fandom)* "Arachne used Venom Shot on you hitting you for # damage and infecting you with venom."
  - Loot (lesser): Arachne Fragment, Luxurious Spool, 8 Spider Essence, Soul String (1, or 5-6 for the first four places) 100%; Arachne Shard 25%, Arachne's Fang and armor pieces 10% each, Tarantula Pet (Common) 2.5%; 217 coins, 652 Combat XP. Strong: 30 Spider Essence, Soul String (1-3, or 30-32 for the first four, +12 if you placed the crystal), Dark Queen's Soul (sure if you placed the crystal, 50% for the first two places), Arack, armor pieces and Arachne Shard 25% each, Tarantula Pet (Common) 5%; 357 coins, 1,072 Combat XP.

### The End: Dragons, Zealots, End Stone Protector

Odds, loot tables, eye strategy and gear are in [guides/dragons-and-the-end.md](guides/dragons-and-the-end.md). What a mod reads:

**Dragon's Nest.** Entrance Dragon's Gate. During a fight the gate is sealed; damaging it opens it with these chat lines: "The Dragon's Gate is weakening!" (300,000 damage), "...is starting to budge!" (550,000), "...is nearly open!" (800,000), "...has opened!" (1,000,000), each with `☬` in front. The three lower amounts are from Fandom. Altar: 8 End Portal Frames; placing an eye gives you a Sleeping Eye, with which you can take the eye back until the dragon spawns; afterwards it is a Remnant of the Eye. Chat when placed: `☬ <player> placed a Summoning Eye! (n/8)`, the 8th adds "Brace yourselves!". Dragon Egg respawns about a minute after a kill. Gregory the Opportunist appears during fights.

**Summoning Eyes.** From Special Zealots (always), Voidgloom II to IV (1%), Voidling Fanatics (1 in 2,500), Voidling Extremists (1 in 1,250) and the Draconic Altar. Each recombobulated eye among the eight raises the Superior chance by 12.5%, so eight make it certain.

**Dragons.** Protector, Old, Wise, Unstable, Young, Strong 16% each, Superior 4%. There are no Holy dragons (Holy armor and fragments exist as items only). The variant is announced in chat. Rush deals 2,000 and 550 true damage, Fireball and Lightning 1,700 and 200 true damage (fixed amounts since 0.26.1), touching the dragon 2,000 plus half your health. Six Ender Crystals appear at 6 of 12 places, heal the dragon by 0.3% per second within 32 blocks, count as 1,000 damage each and come back up to 3 times.

**Loot Quality ("Dragon Weight").** `Quality = Base + 100 * EyesPlaced + 100 * (YourDamage / FirstPlaceDamage)`, Base by damage place: 300, 250, 200, 125, 110, 100 (6 to 8), 90 (9 to 10), 80 (11 to 12), 70 below that, 10 for less than 1 damage. At most one major item for each dragon. Needed quality: Legendary Ender Dragon pet **500** (0.025% per own eye), Power VII 450 (Superior, 1%), Epic pet 449 (0.125% per eye), Dragon Horn 448, Aspect of the Dragons 447, Dragon Claw 446, Chestplate 410, Leggings 360, Dragon Scale 296, Helmet 295, Boots 290, Travel Scroll 250. The rest becomes fragments (22 each), Enchanted Ender Pearls (15) and Ender Pearls (5). MCW marks the loot part as needing confirmation.

**Zealots.** Lv73, 13,000 HP, 1,250 damage, 109 Combat XP, 4 Ender Pearls; Bruisers 65,000 HP, 2,500 damage, 172 Combat XP, 8 pearls. Neutral unless summoned by a dragon. A wave of 16 spawns every 11 seconds at fixed spots and stops while the egg is away. 2% hold an Ender Chest and drop one more item. Special Zealot: 1 in 420 per Zealot kill, 1 in 380 per Bruiser, and **certain after 400 kills without one** (pity since 0.27.2, one counter for both, shown by `/pity`). It has normal Zealot health (13,000 since 2024, 2,000 before) and a name tag. The eye always belongs to the player who spawned it. Fandom's older bonuses (x2 after 420 kills, +11% with more than one hit) are not in MCW's current table. Chat: "A special Zealot has spawned nearby!" (green text, purple Zealot) and later "RARE DROP! Summoning Eye", with a Wither sound at the spawn.

**End Stone Protector**: 5,000 Zealot kills in the lobby since the last one; every 1,000 kills the chat says "You feel a tremor from beneath the earth!" and the body rises; at 5,000 "The ground begins to shake as an End Stone Protector rises from below!" and it appears 20 s later. 5M HP, 150 defense, 1,200 damage, 2,325 Combat XP. Tab widget phases: Resting, Dormant, Agitated, Disturbed, Awakening, Summoned. Quality = Base (200, 175, 150, 125, 110, then 100 and less) + your Zealot kills (max 100) + 50 x damage share. Drops: Tier Boost Core (250, 0.2%), Protection VII (240, 1%), its shard (240, 100%), Crystal Fragments, Enchanted End Stone. **The Golem Pets and the End Stone Rose are gone since 0.28.**

## What the game shows

Only strings that a wiki explicitly prints are given as exact; everything else is marked. **Patterns the mod really uses, with their confidence, are in [game-state.md](../game-state.md); that catalogue wins over this list.** The menu texts are from Fandom and older than 0.27.3: names and layout should hold, but health, odds and drop counts in the samples are old, the Auto-Slayer button now has three modes, and Hypixel removed the words for how rare a drop is from mob drop lists.

**Maddox menu (title "Slayer"; confirmed from /UI).** Slots: row 2 col 2..8 = Revenant Horror (Rotten Flesh, `☠ Revenant Horror`, lore "Abhorrent Zombie stuck between life and death for an eternity.", "Click to view boss!"), Tarantula Broodfather (Cobweb; lore "Monstrous Spider who poisons and devours its victims."; locked line "Slay Revenant Horror II!"), Sven Packmaster (Raw Mutton; "Slay Tarantula Broodfather II!"), Voidgloom Seraph (Ender Pearl; "Slay Sven Packmaster IV!"), Riftstalker Bloodfiend (Redstone; "Only inside The Rift!"), Inferno Demonlord (Blaze Powder; "Slay Voidgloom Seraph III!"), plus a Block of Coal "Not released yet!". Row 4: Auto-Slayer (Gray Dye "Auto-Slayer"), Slayer Leaderboards (Experience Bottle), Global Combat Wisdom Buff (Wheat; "Total Buff: +0 ☯ Combat Wisdom", "Tier I, II, III grant +1 ☯ Combat Wisdom. Tier IV grants +2"), Slayer Bonus Rewards (Powered Rail; "LVL 6 Earn +3 of any boss's main token drop when slaying its mini-bosses", "LVL 7 Slayers are 4% cheaper"; both need Zombie, Spider and Wolf), RNG Meter (Painting; "Your RNG Meter fills with Slayer XP every time you defeat a Tier III or higher!"). Close at row 4 col 5.
**Boss submenu (e.g. "Revenant Horror")**: slots Revenant Horror I..V (names Beginner, Strong, Challenging, Deadly, Excruciating) with lore `Health: ???`, `Damage: ???` until the tier has been attempted, `Reward: 5 Zombie Slayer XP + Boss drops`, `Cost to start: 2,000 coins`, `Click to slay!`, and for locked tiers `Requires Combat Level V!` / X / XV / XXV. Also "Boss Leveling Rewards" (progress bar and `Zombie Slayer XP to LVL 1: 0/5`), "Boss Drops" ("one out of 13 possible drops"), "Slayer Recipes" ("26 recipes"). Confirm menu: title "Confirm", Lime Clay "Confirm" ("Kill Zombies to spawn the boss! Click to start quest!"), Red Clay "Cancel". Drops sub-menu lines: `Tier I amount: 1 to 3`, `Minimum: Tier I`, `Odds: Guaranteed` / `Occasional (20%)`. Level rewards sub-menu: `Zombie Slayer LVL 1, Noob`, `Rewards: +2 Health`, "Reward is secret! Reach LVL 3 to reveal!". Ranks: Noob, Novice, Skilled/Alum, Destroyer, Bulldozer, Savage, King Hunter / Pest Control Genius / Deathripper etc.
**Maddox call dialogue** (Abiphone/Batphone): first "✆ Ring...", "✆ Ring... Ring...", "✆ Ring... Ring... Ring...", then a greeting ending in `[OPEN MENU]`: "[NPC] Maddox: ✆ Hello?", "✆ Hey, what do you need?", "✆ How does a lobster answer? Shello!"; no answer lines in red: "✆ No answer.", "✆ Please leave your message after the beep.", "✆ The phone keeps ringing, is it broken?", "✆ Seems like it's not picking up!", "✆ HEY IT'S NOT PICKING UP STOP TRYING!"; "It's too late now, the phone line is off! Call again!"; "There is no reception in here!". First meeting: "Do you thirst for adventure?"
**RNG Meter menu**: title "Slayer RNG Meter" with items "RNG Meter" per boss; boss meter title e.g. "Revenant Horror RNG Meter", buttons per drop with `Odds: ... (6.2679%)`, `Slayer XP: 0/7,977`, `Click to select!`; header "Stored Slayer XP: 0"; "You don't have an RNG drop selected. Choose one to start progressing towards it!".
**Chat**: wiki confirms these exact lines: `[BOSS] Arachne: ...` lines above; `A special Zealot has spawned nearby!`; `RARE DROP! Summoning Eye`; dragon altar lines `☬ <name> placed a Summoning Eye! (n/8)`; Dragon's Gate lines; `You feel a tremor from beneath the earth!`; `The ground begins to shake as an End Stone Protector rises from below!`; `Arachne is bored with your feeble attempt!`. Slayer lines the wikis do not have, proven by other mods or our recordings: `SLAYER QUEST STARTED!`, `SLAYER QUEST COMPLETE!` (alone when the quest completes at once), `NICE! SLAYER BOSS SLAIN!`, `SLAYER QUEST FAILED!`, `SLAYER QUEST CANCELLED!`, `SLAYER MINI-BOSS <name> has spawned!`, `RNG Meter - 12,500 Stored XP`, `➜ Talk to Maddox to claim your Wolf Slayer XP!`, and drops such as `VERY RARE DROP! ... (+208 ✯ Magic Find)`. Still not proven: `» Slay <n> Combat XP worth of <mob>.`
**Scoreboard**: header `Slayer Quest` (recorded live), boss name and tier, progress such as `(1,777/10k) Combat` (recorded live), `(1,200/2,400) Combat XP` or `38/40 Kills`, then `Slay the boss!`. Since 0.28 a slayer quest comes before other quests on the sidebar. The Settings page lists a "Dynamic Slayer Sidebar" option ("view the required number of kills based on recent mob kills in the sidebar").
**Tab list widgets** (Settings page): a "Slayer" widget (icon Maddox Batphone; shown in locations with mobs for slayers; "information about your slayer progress"); widgets for the Broodmother (`Broodmother: Soon`), the dragon and its eyes, and End Stone Protector stages (see above; the stage words are from the wikis and not recorded).
**Boss entity**: nametag with the boss name and HP, and a timer countdown above the head; Sven showed "Calling the pups!" then "Protected" before the 0.28 rework (record again); Atoned Horror shows "Boom!"; Revenant Mad/Enraged state is visual. Owner line: `Spawned by: <player>`, and the form `<player>'s SLAYER BOSS` that other mods read (probably from the name tag change in 0.27.3). Boss and minions glow for their owner since 0.28.
**Mobs**: health indicator and level above the head; mob level numbers for bosses in the tables above (e.g. Voidgloom IV Lv655). They moved for almost every mob in 0.27.2, so never use them as identity.
**Damage popup**: see the table under [the damage formula](#damage-formula-melee-and-bow): grey digits, crits as a gradient between `✧`, `+` for a Tarantula or Primordial bonus hit, `❤` for the Ring of Love.

## Where a mod can help

1. **Slayer quest HUD and tracker.** Boss type/tier, XP bar, kills-to-spawn estimate (Combat XP per mob table), boss HP, countdown (3 or 4 minutes), miniboss alert. Data: scoreboard, boss and armor stand nametags, chat. The next miniboss is possible after 19% more of the bar. Stats tracker: kills per tier, time per boss, profit per hour (cost from Maddox cost table, drops from rare-drop chat and bazaar prices), RNG meter percent from the GUI tooltip.
2. **Boss highlight and ownership filter**: outline your own boss and minibosses, dim others. The game itself makes yours glow since 0.28, so the value left is in dimming the rest and in marking minibosses. Info only.
3. **Voidgloom helper**: hitshield counter (arrows count), Yang Glyph beacon highlight (5 s warning), Nukekubi head count and look-direction cue, Broken Heart phase alerts at 175M/105M/35M. Auto aim or auto break glyphs is **rules risk**.
4. **Inferno helper**: attunement color from shield, "use dagger X now" cue, pillar timer (7 s, 8 hits), DDR pit warnings. Auto swapping daggers is **rules risk**.
5. **Revenant and Tarantula warnings**: Atoned Horror "Boom!" 5 s countdown and 7-block radius circle; Enraged state timer (40 s, 5 s, 12 s); Broodfather egg sacs and Web of Lies HP thresholds; Backstab warning; Sven Howl, Bloodfrenzy stacks and pup phase (needs a new recording since 0.28).
6. **RNG meter overlay** with required XP = 50,000 / base chance in percent and expected kills left, Magic Find included; slayer XP/level calculator using the threshold table.
7. **Combat stats calculators**: EHP, damage reduction, expected hit damage for the held weapon (formulas above; verify against live values), Ferocity hits per second, mana pool, ability damage preview from Intelligence and scaling.
8. **Bestiary tracker**: kills to next tier and total using the 8-bracket table and the critter one; milestone claim reminder; per-area summary. Data: Bestiary GUI tooltips.
9. **Dragon fight tools**: eye counter on altars, variant announcement HUD, loot quality estimate from damage rank and eyes placed, crystal destroy reminders, Special Zealot spawn counter (1/420, certain after 400 kills), Zealot kill counter toward End Stone Protector (5,000), Gregory presence. Auto placing eyes is **rules risk**.
10. **Spider's Den timers**: Broodmother status from the nametag text (Slain, Dormant, Soon, Awakening, Imminent, Alive), rain and thunderstorm times (xx:35 to xx:55), Arachne altar location.
11. **Mob tag parsing**: level and HP from the nametag for kill-time ETA and "can I one-shot this" hints.
12. **Maddox shortcuts**: a "call Maddox" keybind and a reminder when the Batphone is off cooldown; auto-restarting quests beyond the built-in Auto-Slayer is **rules risk** (macro-like).

## Open questions

- Chat and name tag texts of the new Sven fight (Howl, Bloodfrenzy count, pups, Alpha Chiefs), and of the first miniboss and boss spawn. Capture from a live client.
- The exact armor-stand layout of slayer bosses, and whether both owner forms (`Spawned by:` and `'s SLAYER BOSS`) are in use now.
- The stage words in the End Stone Protector's tab widget.
- Spider Slayer level 1 threshold: 5 (MCW Slayer page) or 10 (MCW Spider Slayer page).
- What opens the Vampire line: Sven III (MCW boss page) or Sven II (MCW Slayer page). Plan for III.
- Damage of Sven III and IV: 600 and 800 (MCW) or 800 and 1,200 (0.28 notes).
- Is the Wolf RNG meter back on? It was switched off at the release of 0.28. Very likely yes: the Minecraft Wiki copied its menu with the Tier V drops on 2026-12-16.
- Health regeneration every second (MCW) or every two (Fandom).
