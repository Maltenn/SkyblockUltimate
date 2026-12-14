# Combat and Slayers

> Sources (community Fandom wiki, fetched 2026-12; the fetch tool returned stored copies, some incomplete):
> [Slayer](https://hypixel-skyblock.fandom.com/wiki/Slayer),
> [Damage Calculation](https://hypixel-skyblock.fandom.com/wiki/Damage_Calculation),
> [Bestiary](https://hypixel-skyblock.fandom.com/wiki/Bestiary),
> [Revenant Horror](https://hypixel-skyblock.fandom.com/wiki/Revenant_Horror),
> [Sven Packmaster](https://hypixel-skyblock.fandom.com/wiki/Sven_Packmaster),
> [Voidgloom Seraph](https://hypixel-skyblock.fandom.com/wiki/Voidgloom_Seraph),
> [Inferno Demonlord](https://hypixel-skyblock.fandom.com/wiki/Inferno_Demonlord),
> [Riftstalker Bloodfiend](https://hypixel-skyblock.fandom.com/wiki/Riftstalker_Bloodfiend),
> [Spider's Den](https://hypixel-skyblock.fandom.com/wiki/Spider%27s_Den).
> Researched 2026-12 from the community wiki; game updates may have changed details.
>
> **Coverage warning.** The web-fetch budget ran out after 12 successful fetches. Not fetched: Tarantula Broodfather / Spider Slayer, Ender Dragon, Dragon Fights Guide, Arachne, Effective Health, Defense, Ability Damage, Stats. Those sections are marked **[unverified]** and come from general game knowledge, not from the wiki. They need a follow-up pass before anyone relies on them. Several fetched pages were also incomplete (see Open questions).

## Overview

Combat is the "kill things for loot and Combat XP" half of SkyBlock. Slayers are the main repeatable boss system on top of it. The player buys a quest from Maddox the Slayer, kills ordinary mobs of one type until a Slayer XP bar fills, then fights a boss that spawns where the last mob died. Bosses drop crafting materials, enchanted books, runes, pets and cosmetics, plus Slayer XP that levels each of the six Slayer lines.

Progression sketch:

- Early: Revenant Horror (zombies, Graveyard / Crypts), Tarantula Broodfather (Spider's Den), Sven Packmaster (Howling Cave / pond near the Ruins).
- Mid: Voidgloom Seraph (The End, Zealots and Endermen), Inferno Demonlord (Blaze, Crimson Isle).
- Rift: Riftstalker Bloodfiend (vampires, costs Motes instead of coins).
- The End dragon fights and Spider's Den bosses (Broodmother, Arachne) are separate, non-Slayer combat content.

Slayer bosses are gated in a chain: each line needs a lower tier of another line (see Unlock chain).

## Mechanics

### Damage and stats (partial; the wiki page did not contain the full formula)

What the Damage Calculation page does confirm:

- Structure: Final Damage = Initial Damage x Damage Multiplier, with a few bonuses added after the multiplication. The wiki's worked example (Initial 426.65, Giant Killer capped at 30%, multiplier 3.78, Final 10160) does not reconcile by simple multiplication, so the exact combination is unclear.
- Inputs: weapon damage, Strength (plus Bestiary Strength on bestiary mobs), Crit Damage, summed enchantment values, Combat level, weapon ability bonus, armor set bonus.
- Multiplier sources: Warden Helmet, Golden Dragon legendary treasure perk, Lion pet King of the Jungle, tuxedo sets, Final Destination set.
- Added after the multiplier (and scaled by Crit Damage on crits): End Stone Bow, One Punch dragon essence perk, Soul Eater.
- Fire Aspect style enchants deal a percentage of final damage.
- Giant Killer scales with (enemy HP - player HP) / player HP, with a cap (about 30% in the example). Marked unconfirmed by the wiki.
- Sharpness and Snipe became additive (patch 0.7.1). The "20% of Strength as base damage" rule was removed in 0.11.5.

**[unverified, general knowledge]** commonly cited form:
`damage = (5 + weapon_damage + floor(strength/5)) * (1 + strength/100) * (1 + crit_damage/100 if crit) * (1 + additive_bonuses/100) * multiplicative_bonuses`.
Crit chance caps at 100%. Effective HP = health * (1 + defense/100). Damage reduction = defense / (defense + 100). True defense ignores that reduction. Ability damage = base * (1 + intelligence/100) * (1 + ability_scaling * intelligence/100) * ability_bonuses. Ferocity: each 100 gives one extra guaranteed attack, the remainder a chance of one. Health regen is about 1.5% of max health per ~2 s with Vitality/Mending modifiers. Mana regen ~2% of max mana per second. Verify all of this against the Effective Health, Defense, Ability Damage and Stats pages before coding anything.

### Mob levels and nametags **[unverified]**

Mob nametags look like `[Lv100] Name 1M/1M❤`: level in brackets, mob name, current/max health with a heart. Health uses K/M/B suffixes. Mobs whose level exceeds a threshold relative to the player's combat damage do not change format. Slayer bosses use a different style (see What the game shows).

### Bestiary

- Tracks kills for 214 mobs (per the wiki). Talk to Bramass Beastslayer to start.
- Kill credit goes to the top 5 damage dealers. In dungeons and Kuudra, credit is shared within the instance/party. Sea creatures always credit the fisher.
- Each mob has a family; each family has a kill cap and one of 7 "brackets" that set cumulative kills per tier. Examples: basic overworld mobs (Zombie, Spider, Creeper) max tier 5 at 200 kills, bracket 1 (tier 1 at 20 kills). Crypt Ghoul: tier 15 at 40,000 kills. Garden pests: tier 15 at 250 kills. Arachne: tier 20 at 500 kills.
- Tier rewards per mob: bonus Magic Find and Strength against that mob, extra coins on death, chance of bonus XP orbs. Numeric values were not on the page.
- Milestones (every family milestone): +1 Health. Every 10 milestones: +10 SkyBlock XP. Every 5 milestones: Stone Sword Combat XP rising from 5,000 (milestone V) to 750,000 (milestone VC). Rewards are stored until claimed in the menu.
- Combat Wisdom does not boost this XP; Pet XP boosts do.
- Menu names were not on the page (**[unverified]** the commands are `/bestiary` and menus titled "Bestiary", then a location category, then the family).

### Slayer system

**Maddox the Slayer**: under the Tavern at about -75, 66, -56 (Hub). Remote access: Maddox Batphone (unlocked at Wolf Slayer level 3) or an Abiphone contact. The Rift version (Maddox the Slayer in Stillgore Chateau) and the Maddox Badphone serve the Vampire line.

**Quest flow**

1. Open Maddox (or the Batphone call), pick a boss line and tier, pay coins (Motes in the Rift).
2. Only one quest per dimension can be active.
3. Kill the line's mob type. Each kill grants "Combat XP" toward the quest bar, shown on the scoreboard.
4. From Tier III up, each kill has a chance to spawn a miniboss worth more XP (and bonus tokens at Slayer level 6).
5. When the bar fills, the boss spawns where the last mob died. It cannot spawn near the Village (Hub) and entering the village despawns it.
6. Kill it before the timer ends (typically 3 minutes for Revenant, 4 for Sven). Otherwise the quest fails.

**Costs, tiers and requirements (Slayer page and boss pages)**

| Tier | Zombie / Spider / Wolf / Enderman coins | Blaze coins | Notes |
| --- | --- | --- | --- |
| I | 2,000 | 10,000 | Blaze I needs Voidgloom Tier III |
| II | 7,500 | 25,000 | |
| III | 20,000 | 60,000 | Minibosses begin |
| IV | 50,000 | 150,000 | |
| V | 100,000 (Revenant only, Atoned Horror) | none | |

Combat XP needed to spawn the boss (Stone Sword Combat XP bar):

| Boss | I | II | III | IV | V |
| --- | --- | --- | --- | --- | --- |
| Revenant | 150 | 1,440 | 2,400 | 4,800 | 6,000 |
| Voidgloom | 2,750 | 6,600 | 11,000 | 22,000 | n/a |
| Inferno | 6,000 | 14,400 | 18,000 | 36,000 | n/a |

Slayer XP granted per boss tier: Revenant 5 / 25 / 100 / 500 / 1,500. Voidgloom 5 / 25 / 100 / 500. Inferno 5 / 25 / 100 / 500. Bloodfiend 10 / 25 / 60 / 120 / 160.

**Unlock chain**: Spider needs Revenant II. Wolf needs Tarantula II. Enderman needs Sven IV. Blaze needs Voidgloom III. Vampire needs the Secured Globulate Timecharm plus Combat levels. Revenant tier requirements: II needs Stone Sword Combat V, III needs X, IV needs XV, V needs XXV and Zombie Slayer 7.

**Slayer levels (XP thresholds)**

| Line | Level XP |
| --- | --- |
| Zombie | 5, 15, 200, 1,000, 5,000, 20,000, 100,000, 400,000, 1,000,000 |
| Wolf | 10, 30, 250, 1,500 (rest not fetched) |
| Vampire | 20, 75, 240, 840, 2,400 |
| Spider, Enderman, Blaze | not on fetched pages |

Rewards: every level gives a permanent stat boost. Level 6: Auto-Slayer (Zombie, Spider, Wolf) and +3 main-token drops from minibosses. Level 7: quests cost 4% less. Level 8: a path perk and a Bartender mixin. Enderman has a level 9 perk.

**Other rewards**: Bits per boss kill 2 / 5 / 8 / 12 / 15 by tier. Combat Wisdom +1 for a first kill of a tier at I-III, +2 at IV, none at V, max +30.

**RNG meter ("RNGesus")**: unlocked per boss line after killing its Tier III. Select one drop. XP from Tier III-V bosses fills the meter. At 100% that drop is guaranteed on the next boss kill. Other drops do not reset the meter. Since 0.19.12 it re-selects your previous drop automatically. Example costs: Pestilence Rune 13,000 Slayer XP; Warden Heart over 3.6 million.

### Revenant Horror (Zombie)

| Tier | Level | HP | Damage | Ability |
| --- | --- | --- | --- | --- |
| I | 10 | 500 | 15 | Life Drain |
| II | 70 | 20k | 25 | Pestilence (AOE each second, shreds armor 25%) |
| III | 310 | 400k | 120 | Enrage |
| IV | 610 | 1.5M | 400 | Explosive Assault, Thermonuclear (tier assignment unclear) |
| V Atoned Horror | n/a | 10M | 2,400 | Redemption |

- General: immune to potions and arrows (arrows heal it). Regenerates when it has not hit a player recently. Slam-dunk true damage if boss or target stands on one block too long (III+). Despawns after 3 minutes. Tier III/IV: after 40 s it turns Mad, 5 s later Enraged for 12 s (faster, much harder hits).
- Atoned Horror: immune to ability damage, Death's Touch and Bonemerang. Regenerates 1/1000 of max HP per second (double with Derpy). TNT circle under the target each second; being hit heals the boss 500k. Below 1/3 HP it throws TNT twice as often for the rest of the fight. After 30 s it stops, runs a 5 s "Boom!" countdown with expanding bedrock, then lightning kills everything within 7 blocks (ignores End Stone Sword and Mithril Coat).
- Minibosses (from killing Zombie Sprites, Tier III+): Revenant Sycophant (T3, 24k HP, 300 XP), Revenant Champion (T4, 90k, 600 XP), Deformed Revenant (T4, 480k, 1,200 XP), Atoned Champion (T5, 600k, 900 XP), Atoned Revenant (T5, 2.4M, 1,600 XP).
- Drops (Slayer-level gate and rarity): Revenant Flesh guaranteed (1-3 / 9-18 / 30-50 / 50-64 / 63-64 by tier); Foul Flesh (lvl 1, 20%); Pestilence Rune I (lvl 2, 5%); Undead Catalyst (lvl 3, 1%); Smite VI book (lvl 4, 1%); Beheaded Horror (lvl 5, under 1%); Revenant Catalyst (lvl 6, 1%); Snake Rune I (lvl 6, under 1%); Scythe Blade, Smite VII, Shard of the Shredded (lvl 7, under 1%); Revenant Viscera (lvl 7, 20%, 1-2); Warden Heart (lvl 7, about 0.01%).

### Tarantula Broodfather (Spider) **[unverified, page not fetched]**

Spider's Den boss. Tiers I-IV (a Tier V "Primordial" style boss was not confirmed). Needs Revenant Slayer II to unlock. The Tarantula Broodfather page failed to load. Known from the other pages: killing it grants Spider Slayer XP, drops Tarantula Web, Toxic Arrow Poison, Spider Catalyst, Bite Rune, Tarantula Talisman, Primordial Eye, Fly Swatter, Digested Mosquito (names appeared in search results: Tarantula Web, Tarantula Silk, Tarantula Catalyst, Toxic Arrow Poison, Primordial Eye, Tarantula Talisman). Rates, HP, XP, cost per tier were not retrieved. Tier costs likely match the Zombie line (2,000 / 7,500 / 20,000 / 50,000) but that is a guess.

### Sven Packmaster (Wolf)

- Spawn: pond next to the Mountain near the Ruins (farm wolves in Howling Cave; a Lead brings a wolf to the pond).
- Slayer XP values mentioned: 5, 25, 100, 500 (per-tier assignment unclear).
- Timer above head counts down from 4 minutes. Despawns and fails if time expires or it enters the village.
- Tier III and IV at 50% HP: it slows, stops regenerating, is protected, and spawns one pup per second for 5 seconds (each pup 10% of max HP; they drown in water).
- Regenerates if it has not hit a player; slam-dunk true damage; immune to ability and ranged damage.
- Minibosses (from wolf kills, Tier III+): Pack Enforcer, Sven Follower, Sven Alpha **[unverified names, stats not fetched]**. Drops and tier stats not on the page.

### Voidgloom Seraph (Enderman)

| Tier | HP | Damage | Slayer XP | Shield hits |
| --- | --- | --- | --- | --- |
| I | 300k | 1,200 | 5 | 15 |
| II | 12M | 5,000 | 25 | 30 |
| III | 50M | 12,000 | 100 | 60 |
| IV | 210M | 21,000 | 500 | 100 |

- **Dissonance** (all tiers): teleports behind or beside you, more often if you stand still.
- **Malevolent Hitshield**: appears at 2/3 and 1/3 HP. You must remove the shield hits (any bow arrow removes one hit; Ferocity against it is divided by 4). The boss deals extra damage while it is up in later tiers.
- **Yang Glyphs**: Tier II from 6M HP; Tier III/IV from 2/3 HP. The boss holds a beacon about 2 s then throws it nearby. You must touch it within 5 s or take 1000x max HP true damage (a kill). Not thrown while the shield is up.
- **Nukekubi Fixations** (floating heads): Tier III from 1/3 HP (16.67M); Tier IV from 70M HP. Look at each head for 0.5 s to destroy. DPS doubles per extra living head: T3 800 / 3,200 / 9,600 / 25,600 / 64,000, T4 2,000 / 8,000 / 24,000 / 64,000 / 160,000 for 1-5 heads.
- **Broken Heart Radiation** (T4): at 175M, 105M and 35M HP the boss is invulnerable 8 s while beams rotate. Touching a beam: 25% of your HP true damage and a stacking -12% Vitality for 90 s. Standing outside the beams: 10% max HP true damage twice per second.
- Immune to Aspect of the Dragons, Ice Spray Wand and water. Most arrows do no damage (only Juju Shortbow and Terminator hurt it).
- Minibosses (Enderman Sprites, T3+): Voidling Devotee (12M HP, 800 XP), Voidling Radical (17M, 2,000 XP), Voidcrazed Maniac (52M, 5,000 XP). Voidling Fanatics/Extremists spawn near Zealot areas but are suppressed near the Seraph.
- Drops: Null Sphere guaranteed (2-3 / 14-24 / 60-80 / 105-155); Twilight Arrow Poison about 20%; Summoning Eye about 1%; Awakened Summoning Eye (since May 2024) about 0.12% (T2), 0.16% (T3), 0.20% (T4); Byzantium Dye between 0.0000067% and 0.0001%.

### Inferno Demonlord (Blaze, Crimson Isle)

| Tier | Cost | Combat XP | Requirement | HP | Slayer XP |
| --- | --- | --- | --- | --- | --- |
| I | 10,000 | 6,000 | Voidgloom III | 2.5M | 5 |
| II | 25,000 | 14,400 | Inferno I | 10M | 25 |
| III | 60,000 | 18,000 | Inferno II | 45M | 100 |
| IV | 150,000 | 36,000 | Inferno III | 150M | 500 |

- Tier I: Immolate true damage each second; Demonsplit at 50% HP. Tier II: Hellion Shield and fire pillars. Tier III: "DDR Apocalypse" fire pits (200% max HP per second). Tier IV: splits at 2/3 and 1/3 HP.
- **Attunements**: Ashen, Spirit, Auric, Crystal. The Hellion Shield rotates every 8 correct hits in the order Ashen, Spirit, Auric, Crystal. Wrong weapons take 99% less damage. Matching daggers: Twilight, Firedust, Kindlebane, Mawdredge, Pyrochaos, Deathripper. You switch by changing the dagger mode (right-click, "ability" on the dagger).
- **Demons**: Quazii (wither skeleton look, only Spirit and Crystal) and Typhoeus (pigman look, only Ashen and Auric). HP/damage by tier: 500k / 2,500, 1.75M / 8,000, 5M / 15,000, 10M / 30,000. Quazii T3 spinning beam (70% max HP true damage, heals demon 20%). Typhoeus T4 fire trail (60% max HP). Suffocation (5% of demon health true damage) ignores the shield.
- **Fire pillars** (T2 from 50% HP every 20 s; T3 from 2/3 HP): a 4-block pillar appears; hit it 8 times within 7 s with a Wisp pet active or everyone takes 1000x max HP true damage. Wither Cloak Sword and Mithril Coat can block it.
- Drops and minibosses: not on the page.

### Riftstalker Bloodfiend (Vampire, Rift)

| Tier | HP (hearts) | Motes | Slayer XP | Steak Stake threshold (HP) |
| --- | --- | --- | --- | --- |
| I | 625 | 2,000 | 10 | 125 |
| II | 1,100 | 4,000 | 25 | 220 |
| III | 1,800 | 5,000 | 60 | 360 |
| IV | 2,400 | 7,000 | 120 | 480 |
| V | 3,000 | 10,000 | 160 | 600 |

- Requires Stone Sword Combat 25 plus the previous tier's sprite kill.
- Drains hearts over time (0.5/s at T1 to 1.5/s at T5). Spectral Form (bat teleport), Mania (immune, punishes players outside the safe ring), Twinclaws and Stonewrath with Clotgoyles (T2+), Impel and Killer Spring (T3), Blood Ichor (T5, destroy within 25 s).
- Steak Stake does +1000 Rift Damage once the boss is at or below the threshold HP.
- Drops: Coven Seal (guaranteed, 8-10 at T1 to 64-128 at T5); Quantum book bundle and Soultwist Rune I (20%); Bubba Blister, Fang-tastic Chocolate Chip (15%); Guardian Lucky Block (10%); The One bundle (3%); McGrubber's Burger, Unfanged Vampire Part (2%); Sangria Dye (under 1%).

### Spider's Den, Broodmother, Arachne

From the Spider's Den page: reached by a Launchpad behind the Graveyard at Combat level 1 or by the Spider's Den portal. Mobs: Splitter (spawns 2 silverfish), Weaver, Dasher, Voracious, Jockey spiders, skeletons, silverfish, slimes (only while it rains; rain naturally falls there). Mini-boss Broodmother at the top: drops Spider Talisman and Luxurious Spool. Rick (Flint Bros.) is in the gravel ravine. A Launchpad at the top goes to the Blazing Fortress.
**[unverified]** Arachne: summoned in Arachne's Keep with an Arachne's Calling (normal) or Arachne's Keeper Fragment (stronger version), used on the altar; drops Arachne Fragment, Arachne's Keeper Fragment, Spider Hat/Arachne's Calling/Arachne Fragment related items. Bestiary max tier 20 at 500 kills. HP and phases not retrieved.

### The End: Zealots and Dragons **[unverified, pages not fetched]**

- Zealots (Enderman variant, Zealot Bruiser, special Zealots) spawn in the Dragon's Nest and drop Summoning Eyes (about 1 in 420 normally) and Remnant of the Eye.
- Dragon fight: place 8 Summoning Eyes on the altars (at most 8 eyes; with fewer, the fight can still start with an eye each, as eyes are placed in empty altar frames; a player places an eye by right-clicking the frame; dragon spawns when all frames have eyes). Dragon types: Protector, Old, Wise, Unstable, Young, Strong, Superior (about 1/20 per fight, highest chance of best loot), plus Holy added later. Each has different stat bonuses.
- Loot: participants get a score from damage dealt (and eye placement bonus); drops are weighted by that score. Top damage gets guaranteed fragments of the dragon type, pet drops (Ender Dragon pet, Golden/other rare pets) with weights, dragon armor pieces, Dragon Claw, Ender Dragon pet legendary chances. Exact weight formula and chat messages were not retrieved.

## What the game shows

Confirmed from the wiki (mostly paraphrase; exact wording was not on the pages):

- **Chat on rare drop**: a coloured chat message and a sound play (for example the RARE DROP style lines). Exact wording is unconfirmed.
- **Scoreboard**: shows the active quest and its progress. Wiki says only "The scoreboard shows the quest and progress"; exact lines are not on the fetched pages. **[unverified]** Typical shape: `Slayer Quest` header, boss name with tier (for example `Revenant Horror III`), then `(123/2,400) Combat XP` while killing, then `Slay the boss!` once spawned, and a quest-failed or complete line afterwards.
- **Boss timer**: the wiki says Sven shows a countdown above its head. The boss nametag also shows the owner. **[unverified]** the format is `Spawned by: <name>` on an armour-stand line above the boss, with another stand carrying `☠ Revenant Horror <hp>❤`.
- **Chat for quest flow [unverified wording]**: `SLAYER QUEST STARTED!` followed by `» Slay <n> Combat XP worth of <mob>.`, `SLAYER QUEST COMPLETE!` with `» Talk to Maddox to claim...`, `NICE! SLAYER BOSS SLAIN!`, `SLAYER QUEST FAILED!`, `RNG Meter - <n>% Complete`. The exact RNG meter text should be captured in game logs.
- **GUIs**: Maddox menu (boss line choose, tier choose, confirm), Slayer overview (levels, XP, RNG Meter drop selection), Bestiary (location categories, per-mob tier/progress and milestone claim).
- **Entities**: Slayer bosses are armour-stand-labelled mobs. Minibosses and demons/Nukekubi heads are entities with their own names (Quazii, Typhoeus, Voidling..., Revenant...). Beacons for Yang Glyphs are visible blocks/entities. Fire pillars are block structures.
- **Sound**: Rare drop sound; boss hit sounds. Not detailed.

## Where a mod can help

Ordered roughly by value:

1. **Slayer quest HUD**: boss type/tier, kills to spawn estimate (from XP-per-kill and scoreboard progress), boss HP, fight timer, spawn owner. Data: scoreboard lines, boss nametag armour stands, chat messages.
2. **Slayer stats tracker**: bosses killed per tier, time per boss, profit per hour (drops, coins spent), XP/hour. Data: chat messages, quest cost from the Maddox GUI, drop messages, bazaar/AH prices.
3. **Boss highlight**: outline the owned boss and own minibosses; hide other players' bosses. Data: nametag "Spawned by" ownership line.
4. **Voidgloom helpers**: Nukekubi head counter and warning, Yang Glyph beacon highlight (the thrown beacon entity), hit-shield counter, laser phase warnings (Broken Heart at 175M/105M/35M), phase warnings by boss HP. Highlights and warnings are info display; automated looking or auto-attacking is **rules risk**.
5. **Inferno helpers**: current attunement display (from shield colour in the boss name), "use this dagger now" reminder, pillar timer. Auto-swapping daggers is **rules risk**.
6. **Revenant Atoned Horror**: "Boom!" countdown alert and safe distance indicator.
7. **RNG meter overlay**: percentage and expected kills left for the chosen drop. Data: Slayer menu tooltip and chat lines.
8. **Batphone reminders / auto quest start**: reminder only; any automatic Maddox calls or auto re-queuing is **rules risk** (macro-like).
9. **Slayer XP/level calculator**: XP to next level using the threshold tables above.
10. **Bestiary tracker**: progress per mob in the area, kills to next tier, tier-milestone reminders. Data: Bestiary GUI tooltips, tablist/lore.
11. **Mob health/level tags**: parse `[Lv..] Name hp/maxhp❤` for damage-per-kill or kill-time ETA.
12. **Damage and EHP calculator**: show effective HP and estimated hit damage for held weapon; needs the formulas verified first (see Open questions).
13. **Dragon fight tools**: eye counter on the altars, dragon type HUD, loot weight/score estimate, spawn announcements. Info only; auto-placing eyes is **rules risk**.

## Open questions

- The complete damage formula, Effective Health, Defense, True Defense, Ability Damage, Mana, Ferocity and Health Regen pages were not fetched. The Damage Calculation page itself has no usable numbers; use an authoritative source before implementing.
- Exact chat wording for slayer quest start/complete/fail, boss spawn, and RNG meter messages was not on the fetched pages. Capture from the live game.
- Exact scoreboard lines and the boss nametag layout (including "Spawned by:") are unconfirmed.
- Tarantula Broodfather (tiers, T5, mechanics, drops), Sven Packmaster tier stats, drops and minibosses were not retrievable.
- Inferno Demonlord drops and minibosses are not on the wiki page (it has "More Info Needed" markers).
- Slayer level XP thresholds for Spider, Enderman, Blaze and the full Wolf table.
- Bestiary Magic Find / Strength numbers, menu titles and the 7-bracket kill table.
- The End dragon fight, Zealot, eye rates, loot weight system, and dragon types; Arachne and Broodmother numbers.
- Tier IV/V quest costs: the Revenant page gives 50,000 and 100,000; other lines' Tier IV may differ.
- Revenant Tier IV ability assignment (Explosive Assault vs Thermonuclear) is ambiguous on the page.
- Time-limited effects (Mayor perks, Derpy, Aatrox, Slayer-cost modifiers) may change numbers.
