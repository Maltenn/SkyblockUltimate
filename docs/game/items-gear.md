# Items, gear and item upgrades

> Sources (community wiki, fetched 2026-12): [Rarity](https://hypixel-skyblock.fandom.com/wiki/Rarity), [Accessories](https://hypixel-skyblock.fandom.com/wiki/Accessories), [Magical Power](https://hypixel-skyblock.fandom.com/wiki/Magical_Power), [Pets](https://hypixel-skyblock.fandom.com/wiki/Pets), [Pet Items](https://hypixel-skyblock.fandom.com/wiki/Pet_Items), [Enchantments](https://hypixel-skyblock.fandom.com/wiki/Enchantments), [Reforging](https://hypixel-skyblock.fandom.com/wiki/Reforging), [Recombobulator 3000](https://hypixel-skyblock.fandom.com/wiki/Recombobulator_3000), [Hot Potato Book](https://hypixel-skyblock.fandom.com/wiki/Hot_Potato_Book), [Experimentation Table](https://hypixel-skyblock.fandom.com/wiki/Experimentation_Table).
> Researched 2026-12 from the community wiki; game updates may have changed details.
>
> **Reliability warning.** The fetch budget ran out after 12 successful page fetches (the proxy allows 100 per hour, shared). Several pages came back as summaries with the stat tables missing. Sections marked **[wiki]** are confirmed from fetched wiki text. Sections marked **[recalled]** come from general knowledge of the game and were NOT verified on the wiki this session; treat them as hypotheses and check them against the in-game tooltip or the Hypixel API before coding against them. Not fetched at all: Dungeon stars, Gear Score, Armor sets, Equipment, Reforge Stones list, Power Stones/Maxwell, Wardrobe, Abiphone, Wands, weapon progression, Art of War/Peace and the other books, Wood Singularity, Transmission Tuner, Etherwarp, Gemstones, Drill/rod parts, Pet XP table.

## Overview

Almost everything a player does in SkyBlock ends up as an item with a long tooltip: a name coloured by rarity, a stat block, enchantments, abilities, and a bottom line such as `LEGENDARY SWORD`. Progression is largely "get a better base item, then stack upgrades on it". Upgrades are layered:

1. Base item (crafted, dropped, bought) with a base rarity.
2. Rarity upgrade (Recombobulator).
3. Reforge (Blacksmith random, Reforge Stone, or Reforge Anvil).
4. Enchantments (table, books, Ultimate enchant, Experimentation Table books).
5. Stat books and consumables (Hot Potato / Fuming Potato Books, Art of War, etc.), gemstones, dungeon stars, tuners.
6. Around the item: pets (with pet items), accessories (Accessory Bag, Magical Power, Powers), armor sets, equipment slots.

Players of every stage touch this: early players chase reforges, enchant levels and talismans; mid-game players optimize pets, Magical Power and dungeon stars; end-game players min-max every field. A mod that reads tooltips and the player's inventory can add a great deal of value (profit calculators, missing-upgrade warnings, accessory optimizers).

## Mechanics

### Item anatomy

**Rarities [wiki: order and Recombobulator chain; recalled: colours]**

| Rarity | Colour (Minecraft code) | Notes |
| --- | --- | --- |
| COMMON | white (`§f`) | Recomb -> Uncommon |
| UNCOMMON | green (`§a`) | |
| RARE | blue (`§9`) | |
| EPIC | dark purple (`§5`) | |
| LEGENDARY | gold (`§6`) | |
| MYTHIC | light purple/pink (`§d`) | Some items have Mythic as base rarity (Divan's Drill, Cake Soul, Plasma Bucket, certain dyes and Rift items) |
| DIVINE | aqua (`§b`) | Replaced the old SUPREME. Only the Celestial Starstone has Divine as base |
| SPECIAL | red (`§c`) | Wiki: changed from pink to red in 2020. Used for non-obtainable-by-normal-means / event / quest items |
| VERY SPECIAL | dark red (`§4`) | Recombobulator target of SPECIAL and ULTIMATE items |
| ULTIMATE | listed by wiki between Very Special and Admin; used for some items; special Recomb rules (see below) |
| ADMIN | admin-only items |

Order given by the wiki: COMMON, UNCOMMON, RARE, EPIC, LEGENDARY, MYTHIC, DIVINE, SPECIAL, VERY SPECIAL, ULTIMATE, ADMIN. Pets only use Common..Mythic (Mythic is rare, and pets cannot be recombobulated).

**Rarity line.** The last lore line is `<RARITY> <ITEM TYPE>` in rarity colour and bold, for example `LEGENDARY SWORD`, `EPIC BOW`, `MYTHIC HELMET`. A recombobulated item shows an obfuscated (scrambled) `a` glyph in front of the rarity, in the form `§l§ka§r §d§lMYTHIC ... §l§ka` [recalled]. Item types that appear in that line include SWORD, BOW, LONGSWORD, WAND, AXE (often the tool types are `PICKAXE`, `DRILL`, `GAUNTLET`, `SHOVEL`, `HOE`, `FISHING ROD`, `FISHING WEAPON`), `HELMET`, `CHESTPLATE`, `LEGGINGS`, `BOOTS`, `NECKLACE`, `CLOAK`, `BELT`, `GLOVES`/`GAUNTLET` (equipment), `ACCESSORY`, `HATCESSORY`, `DUNGEON ...` prefixes (for example `DUNGEON SWORD`, `DUNGEON HELMET`), `REFORGE STONE`, `PET`, `COSMETIC`, `ARROW`, `ITEM`, `DUNGEON ITEM` [recalled; confirm in game].

**Recombobulator 3000 [wiki].**
- Source: dropped from Obsidian/Bedrock post-boss chests on Catacombs floors I-VII, or as a collection reward after 250 boss kills. Chest entry cost is listed as 6,000,000 coins (was 5,000,000 before patch 0.18.5).
- Applied at a Reforge Anvil. Raises rarity by one tier, once per item. It does not count as a reforge; reforge stats scale with the new rarity.
- Chain: Common -> ... -> Mythic -> Divine; Divine -> Special; Special -> Very Special. Ultimate (and Very Special base items) generally cannot be recombobulated except the wiki mentions Centauri Sprite on AHN as an exception.
- Pets cannot be recombobulated. Putting a recombobulated item into a sack or selling on the Bazaar resets its rarity (the item is stackable, so the flag is lost).
- Auto Recombobulator: items it processes count as already recombobulated.
- No chat message wording found on the wiki page.

**Item IDs and NBT [recalled; important for mods].** Every SkyBlock item carries a `custom_data` / `ExtraAttributes` compound (the exact component path varies with Minecraft version; since 1.20.5 it is the `minecraft:custom_data` component). Typical fields:

| Field | Meaning |
| --- | --- |
| `id` | SkyBlock item ID (for example `HYPERION`, `ASPECT_OF_THE_END`, `ENCHANTED_DIAMOND`). `PET` for pets, `ENCHANTED_BOOK` for books. |
| `uuid` | Unique ID for non-stackable items; absent on stackables. Copied items share it, which Hypixel uses against dupes. |
| `timestamp` | Creation time string (for example `12/14/26 3:04 PM`). |
| `enchantments` | Map of enchant id (lowercase, for example `sharpness`) to level. For an Enchanted Book the same map holds the book's enchant. |
| `modifier` | Reforge id (for example `fabled`, `jaded`). |
| `rarity_upgrades` | `1` if recombobulated. |
| `hot_potato_count` | 0-10 normal, 11-15 means Fuming books used (10 + fuming). |
| `upgrade_level` / `dungeon_item_level` | Dungeon stars. Stars 6-10 on the master star track appear as `upgrade_level` values greater than 5 (`dungeon_item_level` carries 0-5 base). |
| `gems` | Gemstone slots and their gem/quality (for example `JASPER_0 = FLAWLESS`, `unlocked_slots`). |
| `ability_scroll` | List of applied wither scrolls. |
| `art_of_war_count`, `artOfPeaceApplied`, `farming_for_dummies_count`, `polarvoid_book_count`, `bookworm`... | Book counters |
| `wood_singularity_count`, `tuned_transmission` | Singularity and Transmission Tuner counters |
| `ethermerge`, `power_ability_scroll` | Etherwarp merge / Wither impact style flags |
| `drill_part_upgrade_module`, `drill_part_fuel_tank`, `drill_part_engine`, `drill_fuel` | Drill parts and fuel |
| `rod_part`: `line`, `hook`, `sinker` | Fishing rod parts |
| `donated_museum` | Item was donated; museum items become soulbound-like |
| `soulbound` / `donated_museum` / `dungeon_item` flags | Binding information |
| `petInfo` (JSON string) | Pet type, tier, exp, held item, candy used, skin, `active` flag |
| `runes`, `dye_item`, `skin` | Cosmetics |

Because the API for these varies by version, the mod should isolate NBT access behind one adapter class.

**Soulbound.** Soulbound items cannot be traded; co-op soulbound can be passed within the co-op. Shown as lore lines `* Soulbound *` or `* Co-op Soulbound *` [recalled].

### Reforging [wiki]

- **Blacksmith reforge:** random pick among equally likely options for the item type (weapon, armor, tool, bow, rod); you only learn the result after paying. First reforge costs 10 Coal; later reforges cost by rarity: Common 250, Uncommon 500, Rare 1,000, Epic 2,500, Legendary 5,000, Mythic 10,000, Divine 15,000, Special 25,000, Very Special 50,000 coins.
- **Reforge Stones:** items giving a specific, usually stronger, reforge on armor/weapons/tools. Applied through Malik the Blacksmith (at dungeon entrances) or a Reforge Anvil on the private island. Drop from mining, dungeon post-boss chests and many mobs.
- **Reforge Anvil:** private-island block; does advanced stone reforging, and since 2021 basic reforges too.
- Reforge stats scale with item rarity (each rarity has a stat row), and are hidden in a tooltip block `(Reforge Name)` in the item name prefix, plus lore lines `Fabled Bonus` etc. The wiki stat tables were not readable. Well-known examples [recalled]: Sharp/Spicy/Fabled/Withered/Giant/Jaded/Ancient/Necrotic/Fleet/Heroic/Suspicious (weapons), Renowned/Giant/Ancient/Jaded/Loving (armor), Fruitful/Blessed/Bountiful/Great (tools). Stats per rarity are a table of 5 or 7 columns on each reforge.
- **Reforge restrictions:** accessories no longer have reforges; Accessory Powers replaced them in update 0.13 (April 2022) [wiki].

### Enchantments [wiki unless stated]

- **Standard enchants** have levels I to V (some up to VII, X and beyond for specific ones). Most are applied at an Enchantment Table, whose menu only offers up to level V.
- **Ultimate enchants:** purple/pink in tooltip, applied at an anvil using an Enchanted Book, only one per item (a new one overwrites the old), for example Soul Eater, Chimera, Wisdom, Last Stand, Legion, One For All, Rend, Swarm, Wise, Combo, Bank, No Pain No Gain, Ultimate Jerry [recalled names].
- **Higher levels (VI, VII, higher)** are not offered by the table; they come from Experimentation Table books, Dark Auction, Tomioka and similar sources.
- Crafted enchanted books are one level below the table maximum (except when max is I). Books can be combined for free with no anvil use added.
- Level costs: most max-tier enchants cost 30-50 levels, First Strike IV up to 75. Removing an enchant costs the same XP and grants Enchanting skill XP. Conflicting enchants replace each other (Drain replaces Life Steal).
- **Bookshelf Power** caps at 20; an enchanted bookshelf counts as 15 regular ones.
- **Stat values by level (examples from the wiki):**

| Enchant | Item | Per level I..max |
| --- | --- | --- |
| Sharpness | sword | +5, 10, 15, 20, 30, 40, 50 % melee damage (I-VII) |
| Critical | sword | +10, 20, 30, 40, 50, 70, 100 % crit damage |
| Protection | armor | +4, 8, 12, 16, 20, 25, 30 Defense |
| Growth | armor | +15 Health per level (to +105 at VII) |
| Infinite Quiver | bow | 3-30 % chance not to use an arrow (I-X) |
| Efficiency | pickaxe | +30 Mining Speed at I, +50 at II, up to +210 at X |
| Fortune | pickaxe | +10, 20, 30, 45 Mining Fortune (I-IV) |
| Power | bow | +8, 16, 24, 32, 40, 50, 65 % bow damage |
| Lure | rod | 5-30 % faster max catch time (I-VI) |

- **Stacking enchants [recalled]:** Champion (combat XP in a counter), Compact (blocks mined), Cultivating (crops harvested), Expertise (fishing kills), Hecatomb (dungeon kills), Absorb, Toxophilite (bow kills). They show a counter line like `Champion X` plus `Champion XP: ...` / progress inside lore. Level thresholds are per enchant tables (not fetched).
- **Where else enchants are obtained:** Enchantment Table (levels I-V), Experimentation Table books, Dark Auction, Bazaar (enchanted books sell as `Enchanted Book` items named by enchant and level), drops, crafting.

### Experimentation Table [wiki]

Gives Enchanting XP and enchanted books/bottles. Two add-on games must be done before the main game.

| Add-on | Type | Tiers (XP per note/number; max total) |
| --- | --- | --- |
| Chronomatron | repeat a growing colour+note sequence; ends on a miss or at 49 chains; rewards stop at 15 | High 3 colours (1,500; 22,500); Grand 5 (2,500; 37,500); Supreme 7 (3,500; 52,500); Transcendent 8 (4,500; 67,500); Metaphysical 10 (6,000; 90,000). High needs Enchanting 20 |
| Ultrasequencer | numbers flash on a grid, click them in order; fixed repeating colour pattern; max at the 20-number round | Supreme 7x3 (3,500; 70,000); Transcendent 7x4 (5,000; 100,000); Metaphysical 9x4 (7,000; 140,000). Needs Enchanting 25 |
| Superpairs (main) | matching pairs with limited clicks and time; rewards are XP, enchanted books or experience bottles | Beginner 7x2 up to Metaphysical 7x4; completion XP 75k (Beginner) to 600k (Metaphysical); add-on clicks doubled at the top tier |

- One free game per day; extra games cost 100/200/400 levels or 150/300/500 Bits. Daily reset at 00:00 GMT.
- Progress is lost on a server reboot mid-game.
- Wiki notes that mods (Danker's, NEU) can automate these games. Automating clicks is macro-like; do not do this.

### Hot Potato and Fuming Potato Books [wiki]

- Up to 10 Hot Potato Books, plus up to 5 Fuming Potato Books (15 total), applied at an anvil.
- Armor: +4 Health and +2 Defense per book (10 books: +40 HP, +20 Def; 15 books: +60 HP, +30 Def).
- Weapons/axes: +2 Damage and +2 Strength per book (10: +20/+20; 15: +30/+30).
- Blaze pet perk "Fusion-Style Potato" doubles these bonuses.
- Lore display: not confirmed on the wiki; in game the stat shows with yellow `(+N)` suffix on the stat line and the item name gets a yellow star count in the form `(+20 Strength)`; Fuming adds a red/gold marker [recalled]. Read the NBT `hot_potato_count` instead of parsing lore.

### Other item upgrades (not fetched; names and effects recalled)

- **Stat books (names only; effects NOT verified):** Art of War (sword Strength, once per item), Art of Peace (once per item), Farming for Dummies (farming gear, up to 5), Bookworm's Favorite Book, Polarvoid Book, Jalapeno Book. Each leaves a counter in the item NBT. Look up exact effects on the wiki before implementing.
- **Wood Singularity** (+3 Defense/ stat boost for armor; one per item), **Transmission Tuner** (+Tuned Transmission increases Aspect of the End/Void teleport distance by 1 block each, up to 4), **Etherwarp Conduit/Merger** (adds the Etherwarp ability to AOTV), **Gemstones** (slots on Mining/Dungeon/crafted gear with Rough/Flawed/Fine/Flawless/Perfect tiers), **Drill parts** (Fuel Tank, Engine, Upgrade Module), **Rod parts** (Line, Hook, Sinker). All recalled, all need verification.

### Dungeon stars and Gear Score (not fetched; recalled)

- Dungeon items can be starred up to 5 times with Essence (types vary by armor set/weapon), marked as red/gold stars after the item name (`✪`). Master Stars (First to Fifth) add stars 6-10 as the master-star track, using Catacombs Master Stars items. The item name shows `✪✪✪✪✪➊` style markers.
- Each star multiplies base stats (about +10% per star before master stars, with stars 6-10 adding the same again on the dungeon-stat portion), but exact numbers need verification.
- **Gear Score** is a number shown in lore as `Gear Score: 616 (1234)` where the second number counts stars and gems; it is derived from base stats, enchants, reforge and stars. The wiki page was not read.

### Pets [wiki unless stated]

| Fact | Value |
| --- | --- |
| Rarities | Common, Uncommon, Rare, Epic, Legendary, Mythic (Legendary pets have 3 perk abilities, Mythic 4) |
| Pet score per rarity | Common 1, Uncommon 2, Rare 3, Epic 4, Legendary 5, Mythic 6 |
| Max level | 100 (Golden Dragon 200) |
| Magic Find from pet score | 10 score +1, 25 +2, 50 +3, 75 +4, 100 +5, 130 +6, 175 +7 |
| Carrot Candy XP | Simple 20,000; Great 100,000; Superb 500,000; Ultimate 1,000,000; max 10 candies used per pet; Ultimate = 8 Superb + Ultimate Carrot Candy Upgrade (8,000 Bits) |
| Kat | Upgrades a pet's rarity by one tier for coins plus items over a wait time; costs vary per pet; Kat Flower (500 Bits) skips a day. Example: Enderman Cortex Rewriter 1,000,000 coins |

- **XP and levelling [recalled]:** pets gain XP in the skill they are matched to (combat pets in combat, mining in mining, etc.), and a pet's XP is shared with Exp Share holders. Level 100 requires ~5.6M XP at Common up to ~25.4M at Legendary; Golden Dragon level 200 needs additional ~210M XP. Exact thresholds not verified. The pet menu (`/pets`) shows `Progress to Level N` with a progress bar and total XP.
- **Pet items [wiki]:** Tier Boost (Legendary; +1 rarity up to Legendary; not Griffin or Wisp), Textbook (Intelligence +100%), Washed-Up Souvenir (+5 Sea Creature Chance), Reaper Gem (8 Ferocity for 5 s on kill), Lucky Clover (+7 Magic Find), Exp Share (unequipped pets with it get 25% of equipped pet's XP), Minos Relic (all pet stats +33.3%), Antique Remedies (Strength +80%), Crochet Tiger Plushie (+35 Bonus Attack Speed), Quick Claw (every 2 levels +1 Mining Speed and Fortune), Serrated Claws (+25 Crit Damage), Bubblegum (double deployable duration), Dwarf Turtle Shelmet (knockback immunity), Bigger Teeth (+10 Crit Chance), Sharpened Claws (+15 Crit Damage), Spooky Cupcake (+30 Strength, +20 Speed). A pet item is consumed on use, and replacing it destroys the old one.
- **Pet skins and Autopet [recalled]:** skins are cosmetic and change the pet's head; the `/autopet` menu (a Pets menu option, requires a purchased `Autopet Rules` feature through Bits/Coins) lets players define rules like "when in the Mining Islands equip X" and shows chat message of the form `Autopet equipped your [Lvl 100] Wither Skeleton! VIEW RULE`.
- **Active pet display [recalled]:** the tab list `Pet:` widget shows the active pet, its level and a progress line, for example `[Lvl 100] Ender Dragon` followed by `XP: ...`. Wording unconfirmed.
- **Playstyle pets [recalled]:** Combat: Ender Dragon, Tiger, Lion, Black Cat; Mining: Scatha, Mithril Golem, Rock; Farming: Elephant, Rabbit, Mooshroom Cow; Foraging: Monkey, Giraffe; Fishing: Flying Fish, Blue Whale, Megalodon; Dungeons: Golden Dragon; Enchanting: Sheep, Ocelot (uncertain).

### Accessories [wiki unless stated]

- Effects and Magical Power only apply from the player's inventory or Accessory Bag; ender chest, backpacks, vaults and island chests do not count.
- **Family rule:** only the highest-rarity member of an upgrade family (Talisman -> Ring -> Artifact -> Relic -> Heirloom -> Chronomicon) counts for stats and Magical Power. Exceptions are Personal Compactors and Deletors, though only one of each type grants Magical Power.
- **Magical Power per rarity:** Common 3, Uncommon 5 [recalled], Rare 8, Epic 12, Legendary 16 [recalled], Mythic 22; wiki says Special accessories give extra rules (recalled: Special 3, Very Special 5). Hegemony Artifact gives double. Abicases give 1 extra MP per 2 contacts. Dungeon accessories give double MP inside Dungeons. Totals as of SkyBlock 0.20.5: 121 accessories give at most 1,709 MP, +138 from dungeon accessories (1,847 in Dungeons). Each MP is 1 SkyBlock XP.
- Recombobulating an accessory raises its MP by one rarity step. Head-worn accessories (hatcessories) give stats but no MP; if also in the bag they can count twice.
- **Powers** (Maxwell/Thaumaturgy, replaced accessory reforges in 0.13): you choose a power stone-based Power at Maxwell; its stat bonus scales with MP. **Tuning:** stats are assigned with tuning points scaled by MP; **Enrichments:** one per accessory (Legendary/Mythic only), +small stat, cost 5,000 Bits from Elizabeth. The stat scaling formula for Powers was blank on the wiki; do not hardcode, read the Maxwell menu or `/accessorybag` totals.
- **Rift accessories (Abicase etc.)** not covered; Abicase has model variants that grant MP by contact count.

### Armor, equipment and weapons (not fetched; recalled outline)

- **Full set bonus examples:** Superior Dragon (+5% all stats), Necron/Storm/Goldor/Maxor (Wither Armor, Wither Shield ability), Shadow Assassin (Shadow Warp), Final Destination (Slayer, Enderman), Crimson sets (Dominus, Hollow, Fervor, Terror, Aurora) with Crimson stacking, Divan (Mining), Mastiff (Health), Armor of Magma, Strong Dragon, Young Dragon (speed), Perfect Armor (Defense), Lapis Armor, Mushroom/Farm armor (farming fortune), Squire/Merc/Ancient/Conjuring armor (Dungeon floor armor). Bonuses and exact numbers must be re-read from the wiki armor pages before coding.
- **Wardrobe:** 18 slots across 2 pages of saved armor; opens with `/wardrobe` or the SkyBlock menu; it keeps items safe. Equipping swaps armor.
- **Equipment:** 4 slots (necklace, cloak, belt, gloves/bracelet) in the SkyBlock Menu `Your Equipment and Stats`.
- **Weapons by stage (recalled):** early Aspect of the End / Aspect of the Dragons / Midas Sword; mid Hyperion/Scylla/Astraea/Valkyrie (Wither Blades), Juju Shortbow, Terminator, Livid Dagger, Giant's Sword; end Mythic weapons. Abiphone: Rift phone with contacts, Abicase. Wands, Power Orbs (Radiant, Mana Flux, Overflux, Plasmaflux) provide area buffs; Fire Veil Wand burns mobs.

## What the game shows

(Wording from memory unless stated; confirm in game.)

- **Item tooltip:** name line in rarity colour, with reforge prefix (`Fabled Hyperion`), dungeon stars after the name, stat lines `Damage: +310`, `Strength: +190 (+30) (+10)`. Stats in parentheses with colour show Hot Potato (yellow), Reforge (blue), gems (light purple), stars (dark gray).
- **Enchants:** a blue (or gold for Ultimate) comma-separated block under stats.
- **Bottom:** `<RARITY> <TYPE>`.
- **Chat:** Wiki gave no chat wording. Recalled forms: `You reforged your ... into a ...!`, `Your Pet leveled up to level ...!`, `Autopet equipped your ...`, `You summoned your ...`, `You despawned your ...`.
- **GUIs (titles recalled):** `Reforge Item`, `Anvil`, `Enchant Item`, `Experimentation Table`, `Chronomatron (High)`, `Ultrasequencer (Supreme)`, `Superpairs (Grand)`, `Pets`, `Accessory Bag`, `Heart of the Mountain`, `Wardrobe (1/2)`, `Your Equipment and Stats`, `Accessory Bag Thaumaturgy` (Maxwell), `Auction House`, `Bazaar`.
- **Pet info:** NBT `petInfo` includes type, tier, `exp`, `heldItem`, `candyUsed`, `skin`; the sidebar does not show the pet; the tab list does.
- **Scoreboard/tab:** no direct scoreboard element for items. Tab list has an active-pet widget (see above) and a stats widget showing totals.
- **Magical Power** is displayed at the top of the Accessory Bag menu (`Magical Power: N`) and in the Maxwell menu; `Selected Power:` and tuning points appear there [recalled].

## Where a mod can help

Prioritised. "Data" is what it reads.

1. **Accessory bag helper (high value, safe).** Show total MP, missing accessories, upgrade-family duplicates, cost per MP, and highlight recomb/enrichment missing. Data: Accessory Bag GUI, item NBT (`id`, rarity line), static item DB. Display only.
2. **Item tooltip extras (safe).** Show craft cost, lowest BIN price, Bazaar value for items and enchants; show total "upgrade value" (potatoes, stars, enchants). Data: NBT + price API (Hypixel Auction and Bazaar endpoints).
3. **Item-upgrade audit (safe).** Warn when a held item lacks Recombobulator, hot potatoes, stars, gem slots, or a better reforge; tab-complete missing enchants. Data: NBT counters.
4. **Pet tools (safe).** HUD with active pet level and XP, pet-XP-per-hour, warn when wrong pet for the activity, Kat upgrade timer. Data: tab list widget, `/pets` GUI, chat messages.
5. **Enchant book price overlay and profit calculators** for the Experimentation Table and Enchanting (XP, Superpairs reward prices). Data: GUI items and Bazaar.
6. **Reforge advisor.** Suggest the best reforge for the item and rarity; show Reforge Stone cost. Data: item type + static table.
7. **Experimentation Table solvers (rules risk).** Chronomatron/Ultrasequencer/Superpairs solvers that highlight answers. Display-only highlights are widely tolerated in the community, but any auto-clicking is automation and is banned. Treat as "gray area; no automation".
8. **Armor set / equipment overview** showing set bonuses and missing equipment slots; wardrobe quick-swap (swapping via key press is allowed if it is a single click action per key press; no loops).
9. **Gear score and stats comparison** of two items shown in tooltips.
10. **Item protection (rules-safe)** that blocks accidental sell/drop of valuable items (high stars, MP accessories). 

## Open questions

- Exact colour codes per rarity were not on the wiki page; verify from live tooltips (the mod can read the rarity colour directly from the lore's text style).
- Magical Power for Uncommon/Legendary/Special/Very Special and the Power stat formula were missing from the fetched pages.
- Whether a recombobulated item still shows the scrambled glyphs in the rarity line in the current client version.
- Dungeon stars, Master stars, Gear Score, Wood Singularity, tuners, gemstones, drill and rod parts, armor sets, weapons, Wardrobe, Abiphone, Power Orbs and Pet XP tables were not read (fetch budget exhausted); another pass is needed.
- Item NBT field names above are recalled and may differ in the Minecraft 26.3 data-component layout.
- Exact chat messages and menu titles were not found on the wiki.
