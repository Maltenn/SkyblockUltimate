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

A status starting with `taken` means a run is on it now: pick another topic.

## Coverage

Status: `todo`, `draft` (written, not cross-checked), `current` (checked against both wikis and
patch notes), `stale` (a later patch changed it). Priority: what new players and the progression
quests need first.

| Topic | File | Priority | Status | Checked |
| --- | --- | --- | --- | --- |
| Every Abiphone contact | [abiphone-contacts.md](abiphone-contacts.md) | high | draft (0.27.3 and 0.28 changes added; Fandom and in-game checks still open) | 2026-12-16 |
| Raising SkyBlock Level fast (every XP source) | [skyblock-level.md](skyblock-level.md) | high | draft (0.28 maximums worked out from patch notes and item data, minions 3,443 and Museum 3,698 added 2026-12-24; wiki task page still at 0.27.2; no Fandom or video) | 2026-12-24 |
| First day: from new profile to first minion upgrades | [first-day.md](first-day.md) | high | draft (0.28 rules; minion unlock tiers corrected for 0.28 on 2026-12-24; no video or Fandom read) | 2026-12-24 |
| Fairy souls: all of them, by island and route | [fairy-souls.md](fairy-souls.md) | high | draft (295 per Minecraft Wiki after 0.28; Deep Caverns count disputed; 2026-12-15 fishing-soul bug fix added; Hub souls 24 and 26 corrected 2026-12-23; no Fandom or video) | 2026-12-23 |
| Unlocking every island and Fast Travel scroll (0.28: Dwarven Mines open after Deep Caverns Chapter IV; new Park and Moonglade scrolls) | [islands-and-travel-scrolls.md](islands-and-travel-scrolls.md) | high | draft (0.28 gates; Deep Caverns chapter tasks, Fandom and video still open) | 2026-12-17 |
| Skills 0 to 50 the cheapest way, each skill | [skills.md](skills.md) | high | draft (0.28; caps above 50, XP per block, Superpairs table, Alchemy route; no Fandom or video) | 2026-12-17 |
| Collections that unlock key recipes (0.28: new Copper Ingot, mining reworks) | [collections.md](collections.md) | medium | draft (every collection from the game data 0.28.0.13 with max tier and key unlocks, 0.28 moves; boss collections not read, total count 86 vs 91 disputed; no Fandom or video) | 2026-12-20 |
| Slayers: first boss of each, gear and order (0.28: Wolf Slayer Tier V) | [slayers.md](slayers.md) | high | draft (0.28 Sven rework and Tier V; spawn XP after 0.27.2; Sven damage settled from patch notes; Vampire unlock disputed; no Fandom or video) | 2026-12-18 |
| Dungeons: entry to F7, class picks, gear by floor | [dungeons.md](dungeons.md) | high | draft (0.28 Hub entrance, 0.27.3 dungeon rarities; boss notes for F1 to F3 thin; no Fandom or video transcript) | 2026-12-18 |
| Mining Remastered: Golemforge and Deep Caverns chapters (0.28; 2026-12-15 fixed a Golemforge Chapter I softlock, some chapter quests, Eleanor's Slippers obtainable again) | [mining-chapters.md](mining-chapters.md) | high | draft (all 39 listed tasks with Mining XP and rewards, Golemheart and Gertrude costs, 12-15 fixes; Deep Caverns count 20 vs 21, no Fandom or video) | 2026-12-18 |
| Heart of the Mountain and powder, best path | [heart-of-the-mountain.md](heart-of-the-mountain.md) | medium | draft (tier table, HotM XP sources, perks with cost exponents, abilities, Core levels, powder sources and boosts, recommended path; 0.28 gate only; Front Loaded settled by the 2024-08-20 notes (organizer 2026-12-21); reset cost and Core tokens disputed; no Fandom or video) | 2026-12-20 |
| Commissions and Dwarven Mines progression | [commissions.md](commissions.md) | medium | draft (rewards per island and HotM tier after 0.23.5, every commission on all three islands, milestones, emissary and King coordinates, Fetchur cycle, Puzzler, event powder, 0.28 access; milestone V/VI XP disputed; no Fandom or video) | 2026-12-20 |
| Crystal Hollows: Nucleus run and gemstones (alpha 2026-12-16, not live: vanilla ores insta-mine client-side) | [crystal-hollows.md](crystal-hollows.md) | medium | draft (access, all five crystals with requirements, Nucleus rolls and RNG Meter, gem table with 0.27.3 strengths, chests, weather, Scatha after 0.28; Mining XII gate disputed, Front Loaded settled 2026-12-21; no Fandom or video) | 2026-12-21 |
| Glacite Tunnels, mineshafts and fossils (alpha 2026-12-16, not live: Hard Stone and vanilla ores insta-mine client-side in mineshafts) | [glacite-tunnels.md](glacite-tunnels.md) | medium | draft (access, Base Camp NPCs, Cold, mineshaft spawn and pity math, type weights, corpses with keys, RNG Meter and Grandpa Wolf milestones, scrap, Excavator, fossils after the 0.24.4/0.24.5 Fossil Essence changes, Beryl's shop; corpse powder, Dr. Stone powder and Ugly charges disputed; no Fandom or video) | 2026-12-21 |
| Garden: levels, visitors, milestones, pests (0.28: Copper renamed Brass; Oct 2026: visitor queue up to 10) | [garden.md](garden.md) | high | draft (level XP table, milestone tables, Oct 2026 visitor rework, 0.28 Brass; visitor timer and pest coins disputed; no Fandom or video) | 2026-12-19 |
| Jacob's contests: medals and brackets | [jacobs-contests.md](jacobs-contests.md) | medium | draft (rules, brackets and rewards, Anita's shop with level-cap and fortune tiers, Personal Bests, Zorro's Cape, pre-contest prep, history 2020 to 0.28; GOATed Platinum/Diamond, flower crops and medal totals disputed; 0.24 shop change list unread; no Fandom or video) | 2026-12-21 |
| Fishing: rods, sea creatures and trophy fish (0.25 Lotus Atoll and Trophy Frogs; 0.28 Hub and Bayou rework) | [fishing.md](fishing.md) | medium | draft (rod, part and bait tables after 0.28, creature pools with chances and XP, average XP per island, all 18 trophy fish and 12 frogs with pity, ranks; Lily Pad tiers, Ship access and event-pool maximums settled from patch notes 2026-12-22; roll order, personal cap, hotspot counts and Common Frog pity disputed; winter and Crystal Hollows weights unread; no Fandom or video) | 2026-12-22 |
| Fishing Outpost chapters for new players (0.28) | [fishing-outpost-chapters.md](fishing-outpost-chapters.md) | medium | draft (all 9 tasks with rewards, costs and catch odds, Dolphin Pet steps at Kat, Ship steps, Bayou chapters overview; Angus's place, Fishing V rule and whether Ship owners can do them are open; no Fandom or video) | 2026-12-22 |
| Crimson Isle: factions, reputation and Kuudra | [crimson-isle.md](crimson-isle.md) | medium | draft (both questlines, every reputation source with place and cooldown, titles, key prices with discount, minibosses after 0.26.1 and 0.27.2, Kuudra tiers and phases, armor gates; respawn times, Suus and Sirih cooldowns, later prestige costs and Kuudra HP open; Fandom only for Kuudra and the 0.20.9 notes, no video transcript) | 2026-12-22 |
| The Rift: every Enigma Soul and Timecharm | [rift.md](rift.md) | medium | draft (all 52 souls with coordinates and method in unlock order, all 8 charms with totals, Barry's answers, all five mirror puzzles, Shen's buttons, necklace after 0.27.3; Mirrored price settled 2026-12-23; Walk of Fame rooms unread, Mirrorverse minimum disputed; Fandom only for the Mirrorverse, no video) | 2026-12-23 |
| Museum: donations and milestones (0.24.2 restructure; 0.28 maximum 3,698 XP) | [museum.md](museum.md) | medium | draft (all milestones, bank gates, counts and XP per category and stage, chains, price ladder from one snapshot of 247 donations; which armor changed in 0.28, chain depth and bid limits open; Expert and later prices unread; Fandom only an old copy, no video) | 2026-12-23 |
| Pets: leveling, Kat upgrades, best pets per area (0.28: Pet Growth, Common-only drops) | [pets.md](pets.md) | medium | draft (XP factors and tables, Pet Growth sources, Fann cost per XP, all Kat price groups, Pet Score route, best pet per job, 0.28 drops and George prices; how Pet Growth stacks and the off-skill factor need a recording; Fandom only an old copy, no video, no XP per hour) | 2026-12-23 |
| Accessories and Magical Power, cheapest path (0.27.3 bag revamp; Magical Power renamed Accessory Power in 0.26.1) | [accessories.md](accessories.md) | high | draft (0.27.3 revamp from alpha notes and item pages, 0.28 accessory moves, slot table to 290, multiplier table, free-accessory list; enrichment value and Rift Prism disputed; no Fandom or video) | 2026-12-19 |
| Magic Find and Pet Growth after the 0.27.3 and 0.28 reworks | magic-find-pet-growth.md | todo | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Minions: best setups and upgrades (0.28: seven new minions, hoppers moved to Gold) | [minions.md](minions.md) | medium | draft (68 minions and 798 tiers from the item data, cheapest path to every slot, payback per tier, every boost, fuel and upgrade, all Tier XII sellers, coins per day from two price sources; prices disagree, slot 33 and the Sponge ratio open; crop prices unread; no video, Fandom only an old copy) | 2026-12-24 |
| Bestiary milestones | bestiary.md | todo | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Hoppity's Hunt and the Chocolate Factory (0.27.1: factions, Chocobits, doubled Mythic and Divine odds) | [hoppity.md](hoppity.md) | medium | draft (employee, upgrade and prestige costs, simulated days per prestige, egg clock, odds and pity, residents by island, Hitman prices, shop order with coins per billion; Shrine wording, pity rules, offline production and Hitman gates open; no video, Fandom only an old copy) | 2026-12-24 |
| Events calendar: what to do at each event | [events-calendar.md](events-calendar.md) | medium | draft (next dates to Year 536, brackets, shops and prices per event, Zoo rotation, Year of the Seal/Witch/Pig dates, 0.27.2 whole-term Mining Fiesta, Scorpius gone since 2026-12-07; year-of dates worked out from anchors, a few shop prices disputed; Fandom only one old page, no video) | 2026-12-24 |
| Mayors: which perks change what you should do | mayors.md | todo | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Making money at each stage (0.27.3 crop NPC nerf; 0.28 death loss 10%) | [making-money.md](making-money.md) | high | draft (methods by stage with measured gross rates and sample sizes, NPC price changes 0.27.3 and 0.28, death-loss rules; final crop prices partly from alpha, rate sites disagree; no Fandom or video) | 2026-12-19 |
| Foraging: the Park, Galatea and Heart of the Forest | foraging.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Hunting: shards, attributes and fusion | hunting.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Bingo profiles | bingo.md | todo | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Private Island building with the latest Minecraft blocks (alpha 2026-12-16, Builder's "Experimental" tab; write once live) | private-island.md | todo | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Quests from NPCs across islands (one per island) | npc-quests.md | todo | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Dungeon runs: puzzles, secrets and an S+ score | dungeon-runs.md | high | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Master Mode: floors, gear and stars | master-mode.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Kuudra: gear, roles and phases per tier | kuudra.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Gear by stage: armor, weapons and equipment | gear-progression.md | high | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Upgrading items: reforges, stars, gems, books and recombobulators | item-upgrades.md | high | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Enchanting and the Experimentation Table | enchanting.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| The Forge: what to make and when | forge.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Diana and the Mythological Ritual | diana.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Dragons and The End | dragons-and-the-end.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Bazaar, Auction House and Dark Auction | trading.md | high | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Booster Cookies, Bits, Fame, potions and God Potions | cookies-bits-potions.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| The Greenhouse: mutations and chips | greenhouse.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Dojo, Melody's Harp and other skill tests | skill-tests.md | low | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
| Ironman, Stranded and co-op profiles | profile-types.md | medium | taken (2026-12-24, thread "Finish the SkyBlock guides") | |
