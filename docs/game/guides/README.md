# How-to guides: how to do everything in SkyBlock

The area files one level up say **what** each part of the game is. The guides here say **how to
do it**: step by step, in a good order, with the traps, and with when each fact last changed.
They feed the progression quests (docs/progression/), the ghost guide and NPC features, and the
in-game guides menu (#54).

Asked for by Marc (2026-12-15): research that runs around the clock, combining YouTube guides,
both community wikis and Hypixel's patch notes, and keeps track of what is current.

## Sources, in order of trust for "what is true now"

1. **Patch notes**: Hypixel's SkyBlock changelogs (hypixel.net forum threads, mirrored on both
   wikis as `Changelog/<year>/<Month day>`). They date every change, so they decide what is
   current.
2. **The two community wikis** (the official wiki.hypixel.net closed in July 2026):
   - Fandom: <https://hypixel-skyblock.fandom.com/wiki/SkyBlock>
   - Minecraft Wiki: <https://hypixelskyblock.minecraft.wiki/>
   Read both; where they disagree, the newer edit with a patch note behind it wins, and the
   disagreement goes in the guide's "Open questions".
3. **YouTube guides**: good for order, routes, costs in practice and traps; often out of date.
   Note the upload date, and check each claim against the patch notes after that date.
4. **Live game**: `/sbu record` captures settle anything the others leave open.

## How a guide is written

- One file per topic, named after the goal (`abiphone-contacts.md`). Copy the header of
  [abiphone-contacts.md](abiphone-contacts.md): topic, area file, **Checked** date, **Current as
  of** (latest patch that touched the topic), and every source with a link and, for wiki pages,
  the revision id.
- Sections: the short version (steps), the full detail (tables), "What changed when" (from patch
  notes), "For the mod" (quest, guide and timer ideas), "Open questions".
- Facts in our own words. Never copy wiki prose or transcripts wholesale; quote at most a few
  words. Video claims carry a timestamp `[v mm:ss]`.
- Mark anything that only one source says, or that sources contradict.

## How the research runs

Two roles, run by scheduled tasks (see [research-log.md](research-log.md) for each run):

- **Researchers** (one to three per run) each take the next topic from the list below whose
  status is `todo` (highest priority first), read both wikis, the patch notes for that topic and
  one or two recent YouTube guides, write or extend the guide, and set the status to `draft`.
- **Organizer** (daily) reads the newest patch notes on both wikis, marks every guide a patch
  touched as `stale` with the reason, checks drafts against each other and the area files, moves
  outdated claims into "What changed when", and sets checked drafts to `current`. It also adds
  new topics to the list when patch notes add content.

Reach: YouTube and the Fandom wiki block cloud fetches, so runs use the built-in browser on
Marc's PC when it is open. **[read-sources.md](read-sources.md)** has the working steps for both wikis (whole
pages with revision ids) and YouTube transcripts. A run that cannot reach a source says so in the log instead of guessing.

A status starting with `taken` means a run is on it now: pick another topic. When nothing is `todo` or `stale`, take the
`draft`, or else the guide with the oldest Checked date, and settle its open questions.

## Coverage

Status: `todo`, `draft` (written, or a point that decides what to do is unconfirmed), `current` (a second reader checked it
against both wikis and patch notes; it may still list open questions that do not change what a player does), `stale` (a later patch changed it). Priority: what new players and the progression
quests need first.

| Topic | File | Priority | Status | Checked |
| --- | --- | --- | --- | --- |
| Every Abiphone contact | [abiphone-contacts.md](abiphone-contacts.md) | high | current (all 85 contacts with place, requirement and item source, relays, history; open: whether Kaus and Rollim need their own faction) | 2026-12-25 |
| Raising SkyBlock Level fast (every XP source) | [skyblock-level.md](skyblock-level.md) | high | current (nine categories, 58,388 XP, maximums from our live menu recording of 2026-12-14, route by stage; open: stats above level 500) | 2026-12-25 |
| First day: from new profile to first minion upgrades | [first-day.md](first-day.md) | high | current (the 0.28 start step by step with coordinates, first purchases, 15 easy crafts, traps, Combat VIII through Ike's mob types; open: whether the starter minion counts as a craft) | 2026-12-28 |
| Fairy souls: all of them, by island and route | [fairy-souls.md](fairy-souls.md) | high | current (all 295 souls, compared by script with three lists, gates, route, Tia; open: five Hub souls and Park #10 not seen in game) | 2026-12-25 |
| Unlocking every island and Fast Travel scroll | [islands-and-travel-scrolls.md](islands-and-travel-scrolls.md) | high | current (every gate and way in, all scrolls with cost, portals, traps; open: whether the Forge warp still needs Mining XV, Kuudra scroll below Infernal) | 2026-12-28 |
| Skills 0 to 50 the cheapest way, each skill | [skills.md](skills.md) | high | current (13 skills: caps, Wisdom, XP per block, mob XP formula, order, what buying Alchemy and Carpentry costs, George's ten pets priced; open: whether Flawless gemstones pay Carpentry XP, measured XP per hour after 0.27.2; prices of 2026-12-31 from one reader) | 2026-12-31 |
| Collections that unlock key recipes | [collections.md](collections.md) | medium | current (all 91 collections (792 tiers, 3,168 XP), key unlocks, boss collections) | 2026-12-25 |
| Slayers: first boss of each, gear and order | [slayers.md](slayers.md) | high | current (six lines: unlocks, costs, bosses after 0.28, gear per tier, traps; open: Vampire unlock, Sven III and IV damage) | 2026-12-25 |
| Dungeons: entry to F7, class picks, gear by floor | [dungeons.md](dungeons.md) | high | current (entry, classes, every boss from the Entrance to F7, item levels; Giga Heal settled at 20 hits, 42 on M3; open: Terracotta count, what parties ask in Accessory Power) | 2026-12-27 |
| Mining Remastered: Golemforge and Deep Caverns chapters | [mining-chapters.md](mining-chapters.md) | high | current (all 39 tasks with places, costs and order, shopping list, traps; open: Golemheart respawn times) | 2026-12-25 |
| Heart of the Mountain and powder, best path | [heart-of-the-mountain.md](heart-of-the-mountain.md) | medium | current (tiers, XP sources, checked token plan, every perk cost, powder; open: Maniac Miner cap, two boost scopes) | 2026-12-25 |
| Commissions and Dwarven Mines progression | [commissions.md](commissions.md) | medium | current (every task with traps, milestones, claim places, Kings, Fetchur, Puzzler, what each event pays, the wiki's event forecast; open: forecast not compared with the live game, raid and Gourmand goals) | 2026-12-29 |
| Crystal Hollows: Nucleus run and gemstones | [crystal-hollows.md](crystal-hollows.md) | medium | current (access, crystals, Nucleus, gems, chests, lobby life; open: Jungle Temple key details) | 2026-12-25 |
| Glacite Tunnels, mineshafts and fossils | [glacite-tunnels.md](glacite-tunnels.md) | medium | current (Cold, shafts, corpses, keys, scrap, fossils, traps; open: Dr. Stone powder) | 2026-12-25 |
| Garden: levels, visitors, milestones, pests | [garden.md](garden.md) | high | current (route, levels, milestones of all 13 crops, visitors, what they pay by rarity and which requests are cheap, pests with 1 coin a kill since 0.27.2, Composter; open: Garden levels for the later visitor upgrades, whether the crop changes the Brass) | 2026-12-26 |
| Jacob's contests: medals and brackets | [jacobs-contests.md](jacobs-contests.md) | medium | current (schedule, brackets, preparation order, Anita costs, Personal Bests, what each place pays, what a medal is worth and which upgrades pay back, prices of 2027-01-01 from one reader; open: typical scores per bracket, how fast Anita's items sell over a whole day) | 2027-01-01 |
| Fishing: rods, sea creatures and trophy fish | [fishing.md](fishing.md) | medium | current (rods, parts, baits, creature pools, trophy fish and frogs, frog pity, one counted XP per hour; open: roll order) | 2026-12-25 |
| Fishing Outpost chapters for new players | [fishing-outpost-chapters.md](fishing-outpost-chapters.md) | medium | current (all nine tasks in the live menu's order with places, costs, catch odds, Dolphin Pet, Bayou overview) | 2026-12-25 |
| Crimson Isle: factions, reputation and minibosses | [crimson-isle.md](crimson-isle.md) | medium | current (questlines, choosing a faction, every reputation source, minibosses and what each kill is worth, keys, what the board pays, prices of 2027-01-02 from one reader; open: Bladesoul's respawn time, kills per hour, Suus and Sirih cooldowns) | 2027-01-01 |
| The Rift: every Enigma Soul and Timecharm | [rift.md](rift.md) | medium | current (8 Timecharms in order, all 52 Enigma Souls, puzzles, Walk of Fame, traps; open: Plaza Fleespook start) | 2026-12-25 |
| Museum: donations and milestones | [museum.md](museum.md) | medium | current (milestones, chains, price ladder, route; prices of 2026-12-23) | 2026-12-25 |
| Pets: leveling, Kat upgrades, best pets per area | [pets.md](pets.md) | medium | current (pet XP, what a level 100 pet costs per XP, Kat with materials, cheapest Pet Score route with prices of 2026-12-30, best pet per job; highest score 536; open: Pet Growth on candy and Fann) | 2026-12-30 |
| Accessories and Accessory Power, cheapest path | [accessories.md](accessories.md) | high | current (cheap accessories in steps, slots, Powers, tuning, spending order, about 2,260 AP at most; open: whether small Compactors take a recombobulator, new Sea Creature recipes only from one wiki) | 2026-12-27 |
| Magic Find and Pet Growth after the 0.27.3 and 0.28 reworks | [magic-find-pet-growth.md](magic-find-pet-growth.md) | low | current (Magic Find after 0.27.3, every source, cheap order with prices of 2026-12-30, the most against one mob, mobs that ignore it, RNG meters, Pet Growth; open: Pet Growth stacking rests on players' sums, no clean test) | 2026-12-30 |
| Minions: best setups and upgrades | [minions.md](minions.md) | medium | current (68 minions, cheapest slot path, payback, fuels, Tier XII sellers; open: what unlocks slot 33) | 2026-12-25 |
| Bestiary milestones | [bestiary.md](bestiary.md) | low | current (brackets, rewards, a 17-stop route to milestone 90, all 360 families; open: kills per hour) | 2026-12-25 |
| Hoppity's Hunt and the Chocolate Factory | [hoppity.md](hoppity.md) | medium | current (factory order, egg odds, pity, best islands, residents, Hitman, what counts for pity, what a prestige costs; open: odds below factory level VI) | 2026-12-26 |
| Events calendar: what to do at each event | [events-calendar.md](events-calendar.md) | medium | current (dates to Year 538, every event with order, brackets and costs; open: gift pile damage) | 2027-01-02 |
| Mayors: which perks change what you should do | [mayors.md](mayors.md) | low | current (every mayor perk by perk, ministers, votes, planner to Year 536; Diaz with Marina as minister to 2027-01-06, the Year 535 ballot with first votes, how perks carry over counted from all elections since Year 370; update after the count of 01-06 03:15 UTC and when voting opens on 01-07 10:15 UTC) | 2027-01-02 |
| Making money at each stage | [making-money.md](making-money.md) | high | current (order by budget, rates by stage with sample size, what each slayer boss is worth after its fee, value per kill, crops and NPC prices of 2026-12-31, 178 recorded Revenant V, death protection; open: whether tracker sites leave out the fee for every slayer) | 2026-12-31 |
| Foraging: the Park, Galatea and Heart of the Forest | [foraging.md](foraging.md) | medium | current (Hub to Helix Trees, what a point of Sweep costs, gear, Heart of the Forest path, contests and what they pay, prices of 2026-12-30; open: income before the endgame, two small shop questions) | 2026-12-30 |
| Hunting: shards, attributes and fusion | [hunting.md](hunting.md) | medium | current (every shard source, tools, syphon table, fusion chains, attributes by activity, Safari; open: Hunting Fortune formula) | 2026-12-25 |
| Bingo profiles | [bingo.md](bingo.md) | low | current (rules, first hours, points and lines, goals counted over 34 cards, Lucky Looter after 0.27.3, shop order, the January 2027 card with a plan; open: how that card plays) | 2026-12-29 |
| The Private Island: size, tools, storage, visitors | [private-island.md](private-island.md) | low | current (size, menus, tools, limits, storage, portals, co-op risks, alpha blocks marked as not live; open: Creeper block damage) | 2026-12-25 |
| Quests from NPCs across islands (one per island) | [npc-quests.md](npc-quests.md) | medium | current (quests on every island with place, cost and reward, what 0.28 removed; open: five Crystal Hollows rewards) | 2026-12-25 |
| Dungeon runs: puzzles, secrets and an S+ score | [dungeon-runs.md](dungeon-runs.md) | high | current (a run from start to chest, every puzzle, secrets, score and S+ needs; open: late-time loss on F7) | 2026-12-25 |
| Master Mode: floors, gear and stars | [master-mode.md](master-mode.md) | medium | current (M1 to M7, M7 phases and jobs, drops and chest sums; open: base XP of M4, M6 and M7) | 2026-12-25 |
| Kuudra: gear, roles and phases per tier | [kuudra.md](kuudra.md) | medium | current (tiers, keys, phases, roles, perks, prestige costs, chests; open: lair health, best setup after 0.26.1) | 2026-12-25 |
| Gear by stage: armor, weapons and equipment | [gear-progression.md](gear-progression.md) | high | current (one buying order with class split, weapons, armor, helmets and Accessory Power compared by our own damage sums; open: helmets inside dungeons; prices of 2026-12-24) | 2026-12-28 |
| Upgrading items: reforges, stars, gems, books and recombobulators | [item-upgrades.md](item-upgrades.md) | high | current (upgrade order by coins per stat, reforges, stars, gems, resale; prices of 2026-12-24 from one reader) | 2026-12-25 |
| Enchanting and the Experimentation Table | [enchanting.md](enchanting.md) | medium | current (enchants by stage, sources above V, ultimates, all Experiments; open: anvil cost over an existing enchant) | 2026-12-25 |
| The Forge: what to make and when | [forge.md](forge.md) | medium | current (all live recipes, slots, speedups, profit per slot hour, what sells on the Auction House, own parts, forged pets, drill order; prices of the week to 2026-12-31 from one reader; open: how fast auctions sell over a whole day) | 2026-12-31 |
| Diana and the Mythological Ritual | [diana.md](diana.md) | medium | current (burrows, spades, Griffin steps, 12 creatures, gear, income; open: Griffin price 5,000 or 25,000) | 2026-12-25 |
| Dragons and The End | [dragons-and-the-end.md](dragons-and-the-end.md) | medium | current (Zealots with pity, dragons, Protector, altar, Ender Nodes, each with what it pays; prices of 2027-01-02 from one reader; open: kills and nodes per hour) | 2027-01-02 |
| Bazaar, Auction House and Dark Auction | [trading.md](trading.md) | high | current (Bazaar, Auction House, trades, Dark Auction, nine flips, scams, time fees and how the daily limit counts; open: winning bids since January 2026) | 2026-12-26 |
| Booster Cookies, Bits, Fame, potions and God Potions | [cookies-bits-potions.md](cookies-bits-potions.md) | medium | current (cookie, 24 Bits items by coins per Bit, God Potion, brewing, mixins to craft, permanent food by coins per SkyBlock XP, Time Pocket income; prices of 2026-12-31 from one reader; open: whether a new Fame Rank pays Bits for old cookies at once, Adrenaline VI sell price) | 2026-12-31 |
| The Greenhouse: mutations and chips | [greenhouse.md](greenhouse.md) | medium | current (growth, all mutations, analyzer, chips, upgrades; best first layouts, what one harvest and a plot earn with prices of the week to 2027-01-01 from one reader; open: water for Soggybuds, whether Cropie Armor still drops Squash there) | 2027-01-01 |
| Dead Man's Hunt: the community riddles since 0.27.2 | [dead-mans-hunt.md](dead-mans-hunt.md) | low | current (start, shopping list with prices, the six solved riddles with traps, Spirit effect four ways, replacing a lost Journal; open: riddles 7 to 14 and the reward; look at the wiki page and the forum guide on each organizer run) | 2027-01-02 |
| Dojo, Melody's Harp and other skill tests | [skill-tests.md](skill-tests.md) | low | current (Dojo, Harp, five races with goals and rewards; open: Dojo ranks below S from mod code only) | 2026-12-25 |
| Ironman, Stranded and co-op profiles | [profile-types.md](profile-types.md) | medium | current (Ironman order, Stranded, co-op rules, conversion; open: absence days before a kick in a two-player co-op) | 2026-12-25 |

### Announced, not in the game yet

From Hypixel's [year recap of 2026-12-25](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_25). Do not write these up as live. When a patch releases one, the organizer
moves it to the table above as `todo` with the priority here, or sets the named guide to `stale`.

| Topic | Planned for | What is known | Then |
| --- | --- | --- | --- |
| Pale Citadel | Q1 2027, the next major update | A combat island with a raid, custom mobs, a queue instead of the Party Finder and coins as a direct reward, as developers described it during 2026 ([Minecraft Wiki](https://hypixelskyblock.minecraft.wiki/w/Pale_Citadel), read 2026-12-27; it may change). Older names: Castle Ashwood, Ashwood Citadel. No entry requirement or date yet | New guide, high |
| Skeleton Slayer | Q1 2027 | Fought in an instance, with custom models, built around ranged damage. The Minecraft Wiki names the boss Dreaded Occultist | [slayers.md](slayers.md) `stale`, high |
| Dojo and Mirrorverse changes | Q1 2027 | Lower requirements or another way to progress, for players with a high ping. The Minecraft Wiki's roadmap also names the Chicken Race | [skill-tests.md](skill-tests.md) and [rift.md](rift.md) `stale`, medium |
| Quest system, first steps | Q1 2027 | No quest named | [npc-quests.md](npc-quests.md) `stale`, medium |
| Mobdoku | Q1 2027 | Optional daily puzzle in Torrhus Canyon | New guide or a part of [skill-tests.md](skill-tests.md), low |

A second main fishing island is **not** on the 2027 roadmap, though Hypixel says that may change. Four major updates are planned for the year.
