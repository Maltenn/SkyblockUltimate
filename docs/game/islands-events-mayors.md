# Islands, Locations, Travel, Calendar, Events and Mayors

> Sources: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Time Systems, Calendar and Events (+/UI), Events, Mayor Election (+/UI, /Events/Year 88-100, 241-260), Minister Election, Candidate Aura, Aatrox, Cole, Diana, Diaz, Finnegan, Foxy, Marina, Paul, Derpy, Scorpius, Candidate Jerry (+/Perkpocalypse), Dante, Barry, Election Room, Community Center, Locations, Hub Island, Private Island, Islands, Galatea, Backwater Bayou, Crimson Isle, Crystal Hollows, Dwarven Mines, Dungeon Hub, Jerry's Workshop, The Garden, Stranded, Fast Travel (+/UI), Travel Scrolls, Abiphones (+/UI pages), Udel, Commands, Hub Selector (+/UI), Christopher, Dark Auction, Jacob's Farming Contest, Hoppity's Hunt, Spooky Festival, Traveling Zoo, Fishing Festival, Mining Fiesta, Carnival, Season of Jerry, New Year Celebration, Starlyn Contest, Mythological Ritual, Year of the Pig/Seal/Witch, SkyBlock Anniversary, Shen's Auction, Event Stand, Alpha Hypixel Network, changelogs 2026-01-22, 2026-02-24, 2026-03-23, 2026-03-31.
>
> Reliability notes. The wiki's last edits reach 2026-12. Election history pages on the wiki only run to about year 257 (the data pages were not kept up), so "who is mayor now" must come from the game or an API, not from the wiki. Items marked `[unverified]` are not supported by the wiki pages read (mostly scoreboard / tab-list wording, API endpoints and mod-side suggestions).

## Overview

SkyBlock is a set of separate instance types ("islands"), all reached from a Private Island and the Hub. The Hub was completely rebuilt on 2026-02-24 (update 0.24.2: "lanes" per skill, Minecraft 1.21.9+ required, many NPCs moved). Newer islands: Galatea (0.23, foraging, only the Moonglade Marsh part exists so far), Backwater Bayou (fishing; re-added 2025-03-12), Glacite content (Dwarven Base Camp, Glacite Tunnels and Mineshafts), the Garden (farming plots), the Rift. Stranded (a profile gamemode locked to Private Island + Garden) was declared end-of-life on 2025-08-13; its last update was 2026-02-24.

Everything time-driven runs on the SkyBlock clock: one SkyBlock year is 124 real hours (5 d 4 h), so scheduled events, the yearly mayor election, Jacob's Contest, the Dark Auction, Hoppity's Hunt and Starlyn Contests are all deterministic functions of the Unix time. Only mayor-dependent things (which perks are active, bonus events) need outside data. For a mod this is the cheapest, safest high-value area: an offline clock model plus one mayor lookup gives every countdown players ask for.

## Mechanics

### 1. SkyBlock clock and calendar

| Unit | SkyBlock | Real time |
| --- | --- | --- |
| Hour | 60 min | 50 s |
| Day | 24 h | 20 min (1200 s) |
| Month | 31 days | 620 min = 10 h 20 min (37 200 s) |
| Season (3 months: Early X, X, Late X) | 93 days | 31 h |
| Year | 12 months = 372 days | 124 h = 5 d 4 h (446 400 s) |
| Decade / century | 10 / 100 years | 1240 h / 12 400 h |

- Epoch (main server): Early Spring 1, Year 1, 00:00 = 2019-06-11 17:55:00 UTC = Unix `1560275700`.
- Month order: Early Spring (ESP), Spring (SP), Late Spring (LSP), Early Summer (ESU), Summer (SU), Late Summer (LSU), Early Autumn (EAU), Autumn (AU), Late Autumn (LAU), Early Winter (EW), Winter (WI), Late Winter (LWI). Wiki abbreviations in its timers: ESP, SP, LSP, ESU, SU, LSU, EAU, AU, LAU, EWI, WI, LWI.
- Formulas, with `s = now_unix - 1560275700`: `year = floor(s/446400)+1`; `dayOfYear0 = floor((s mod 446400)/1200)`; `month0 = floor(dayOfYear0/31)`; `dayOfMonth = dayOfYear0 mod 31 + 1`; `hour = floor((s mod 1200)/50)`; `minute = floor(((s mod 1200) mod 50)*60/50)`.
- Worked example: at snapshot time 2026-12-14 (Unix about 1797218200) this gives Year 531, 14th of Early Winter (the wiki's own pages carry an in-page clock widget; years 402-486 are referenced by upcoming Year-of events, so the year numbering above is consistent).
- SkyBlock days start at real minute :55, :15 or :35 (a day is 20 real minutes). A given SkyBlock date moves 4 real hours later each year, cycling through 6 real-time slots.
- Day/night: day 6:00 AM to 7:00 PM (13 h); night 7:00 PM to 6:00 AM (11 h). Crimson Isle ghasts spawn 9 PM to 5 AM. Spooky mobs, the Headless Horseman and high-level skeletons spawn at night.
- Other time zones used: Hypixel server time is US Eastern (EST/EDT). It drives Fetchur's daily quest reset (midnight ET), the Kuudra Follower Helmet donation cost (day of year in ET) and Advent Calendar day unlocks (midnight ET).
- Dungeon Journals use a separate "Ancient Era" (AE) year system with no known conversion; ignore it for the clock.
- The Alpha Hypixel Network (test server) has its own occasional clock offset, and its own separate mayor elections; ignore unless a user plays there. As of 2024-04-09 the alpha was briefly +210 SkyBlock days then later matched the main server again.

### 2. Calendar of events

Fixed yearly events (SkyBlock date, same every year):

| Event | SkyBlock window | Real duration | Notes |
| --- | --- | --- | --- |
| New Year Celebration | Late Winter 29-31 | 1 h | Baker NPC at the Event Stand; one New Year Cake per event; New Year Cake Bag bought from Baker for 250 000 coins holds 54 cakes (+1 HP per unique cake). The only event Dante did not cancel. |
| Traveling Zoo | Early Summer 1-3 and Early Winter 1-3 | 1 h each, every 2 d 14 h | Oringo sells 3 of 6 pets (Lion, Monkey, Elephant, Giraffe, Blue Whale, Tiger); one is Legendary, rotating on a fixed sequence; two others are random Common to Epic. |
| Spooky Festival | Autumn 29-31 | 1 h | Mobs drop Green Candy (10 % base) which may convert to Purple Candy; spooky mobs at night; Fear Mongerer arrives 1 h before (announcing 3, 2 and 1 days) and leaves 1 h after. Foxy can schedule extra festivals; extra festivals are also common around real Halloween. |
| Season of Jerry | Late Winter 24-26 (Season page says day 24; attackers spawn on the 23rd) | 1 h event | Jerry's Workshop (Winter Island) is open all of Late Winter (about 11 h) and during real December; for bonus events it is open only about 3 h (1 h before to 1 h after). |
| Mayor election booth opens | Late Summer 27, 00:00 | until Late Spring 27 | 5 candidates revealed. |
| Mayor election over | Late Spring 27, 00:00 | instant | New mayor and minister take office. |
| Hoppity's Hunt | listed as Early Spring 1 to Late Spring 31 in the Events table (the Hunt page says "just under 3 months") | about 31 h in the calendar GUI | Chocolate Eggs spawn at 7 AM, 2 PM and 9 PM SkyBlock (Breakfast/Lunch/Dinner); max 6 active; 9 eggs per real hour, 279 per Hunt. Real-time: Breakfast at XX:00:50, :20:50, :40:50; Lunch XX:06:40, :26:40, :46:40; Dinner XX:12:30, :32:30, :52:30. Chocolate Factory is available year-round. |
| Dark Auction | every 3rd SkyBlock day, at midnight (SkyBlock day 1, 4, 7 ... of the year; 124 per year) | a few minutes | Real time usually minute :55 of every hour. |
| Jacob's Farming Contest | every 3rd SkyBlock day (days 2, 5, 8 ...; 124 per year) | 20 min (one SkyBlock day) | Real time XX:15 to XX:35. |
| Harvest Feast | Early Autumn 1 to Late Autumn 31 | 31 h | New since 0.24.4 (2026-04-28). With Finnegan's Grand Feast it runs all year. |
| Starlyn Contest (Galatea) | every SkyBlock day | 20 min | Roughly 3 per real hour. |

Year-cycle events (12-year cycle, shop at the Hub Well): Year of the Pig (Early Spring 1, Year 479 per the wiki timer), Year of the Seal (Year 486), Year of the Witch (Year 476; added 2026-01-30). The wiki's countdown boxes list Year of the Witch at Y476, Pig at Y479, Seal at Y486 (add 12 each cycle). Witch: Agnes and Alcina in the Village, ingredients drop from mobs (5-50 % by mob type, e.g. Pixie Dust 50 % from Elusive mobs); Pig: Piggy and Shiny Pigs around Village, Farm, Combat Settlement; Seal: Lukas the Aquarist, Beach Ball minigame, Fishy Treats.

Calendar-only events (not in the Events menu because they are too frequent): Jacob's Contest, Dark Auction, Starlyn Contest.

Real-calendar annual events: SkyBlock Anniversary / Party Time (around June 10-11; NPC Simon gives Crab or other Hat of Celebration; recent years last 7 days with a temporary skill XP buff), The Great Spook (October, varies; Fear mechanic quests with Tyashoi Alchemist), Udel's Abiphone Keynote (on real Apple events; Udel in Scarleton sells new 100M-coin models), Advent Calendar (25 days in December, day unlocks at midnight ET), Bingo events (monthly, separate Bingo profile), Raffle events (Incredible Raffle Box) and Century Cakes.

Mayor-triggered events (occur only if the relevant perk is on a mayor, minister or Jerry's Perkpocalypse):

| Event | Source perk | Timing | Details |
| --- | --- | --- | --- |
| Mythological Ritual | Diana: Mythological Ritual | whole term (also Jerry rotation) | Griffin Pet, Ancestral Spade (Archaic and Deific upgrades); burrow chain max length 4 (+2 Erudite, +2 Archaic, +4 Deific); each burrow 75 % creature, 25 % treasure; creatures unlock by Griffin rarity (Minos Hunter, Siamese Lynx at Common ... Sphinx, Minos Inquisitor at Legendary). |
| Fishing Festival | Marina: Fishing Festival | 12 times: SkyBlock days 1-3 of every month starting Early Summer 1 after she takes office; 1 real hour; interval 28 SB days = 9 h 20 min | Starts at 6 AM SkyBlock. Sharks: Nurse (Fishing 5, 2 500 HP), Blue (10, 25 000), Tiger (18, 250 000) and a harder fourth; Shark Bait +20 % chance. |
| Bonus Fishing Festival | Foxy: Extra Event | Late Summer 22-24 | Same shape; Jerry's Perkpocalypse adds one 18 SB hours (15 real minutes) after rotation to Marina perks. |
| Mining Fiesta | Cole: Mining Fiesta (or Jerry's rotation) | the whole term since 0.27.2 (2026-10-06); before that five events of 2 h 20 min | +25 Mining Wisdom, +25 % Mining Fortune (instead of +75 and double drops), Refined Minerals and Glossy Gemstones five times rarer than before. |
| Carnival | Foxy: Chivalrous Carnival | whole term | Hub zone at about (-85, 71, -20); 3 minigames (Fruit Digging, Zombie Shootout, Catch a Fish), each costs 5 Carnival Tickets and pays 1 Carnival Token per 100 points; warp `/warp carnival`. |
| Stonk Exchange / Stonks Auction | Diaz: Stock Exchange | whole term | Chance of Stock of Stonks; trade at the Trade Center (`/warp stonks`). |
| Party Chests | Foxy: A Time for Giving | during Spooky Festival | Party Chests replace Trick or Treat Chests. |

Jacob's Contest rules: Farming X required, talk to Jacob once, 100 of the crop to qualify; three crops per contest; brackets Bronze 60 %, Silver 30 %, Gold 10 %, Platinum 5 %, Diamond 2 % (with Finnegan's GOATed: 70/40/20/10/5 %). Rewards: Jacob's Tickets (10-35), Carnival Tickets, Turbo-Crop I book, Bits (40-80). Server restarts are delayed during a contest.

Shen's Auction (Auction House basement): new auction every SkyBlock year. Shen's Auction (Museum milestone 10) is fixed: Artifact of Control (20 winners), Pandora's Box (40), Shen's Regalia (80). Shen's Special (milestone 20): 2 random of Priceless the Fish, Giant Fishing Rod, Clover Helmet, Racing Helmet, Dirt Rod, Wizard Wand; Diaz Volume Trading adds 2 more items (Hoe of No Tilling, Knuckle Sandwich, Puzzle Cube and others).

### 3. Dark Auction

- Location: Wilderness (Hub), around (91, 75, 176); NPC Sirius, also Bob; Scorpius appears when he is mayor.
- Entry: at least 400 000 coins in purse. It is its own world per server cycle; on 2026-01-22 the number of Dark Auction instances per cycle was raised about 3x.
- 5 items per auction (8 with Scorpius's Darker Auctions, gone since 2026-12-07). Each item is shown 5 s before bidding opens; bidding lasts 10 s and resets on every bid; only fixed bid steps; losing bids are refunded; a winner who disconnects is charged and gets the item in Jerry's Lost & Found.
- Round 1, 3 and 4 candidates include Ender/Wither/Nether Artifact (min bid 20M/10M/10M), Midas' Sword (100k), Magic 8 Ball (20M), Sirius' Personal Phone Number (1M), Hocus-Pocus Cipher (10M), Travel Scroll to Dark Auction (1M), Eccentric Painting Bundle (20M), Epic/Legendary Turtle, Parrot, Jellyfish pets (0.5M-10M), Dark Purple Dye (20M, about 0.25 % per round). Round 2: a tier-6 book (Sharpness, Giant Slayer, Protection, Growth, Power at 500k, Vicious V at 10M). Last round: Flower Minion (2.5M, always).
- Message for an unbid item: `[NPC] Sirius: No one made any bids! Let's move on to the next item.` (colour codes `&e[NPC] &6Sirius&f: ...`).
- Scorpius Bribe (only if you voted for him): payout by profile playtime at claim: under 50 h 50 000; 50-100 h 100 000; 100-150 h 250 000; 150-300 h 500 000; 300 h+ 1 000 000 coins.

### 4. Mayors, ministers, elections

Timing:
- One election per SkyBlock year with 5 candidates. Opens Late Summer 27 00:00 of year Y ("Year Y Election"), closes Late Spring 27 00:00 of year Y+1; the winner's term runs from that moment until the end of the next election (Late Spring 27 of year Y+2). First election: year 88 (update 0.9), won by Diana. So at any time one election is open (from LSU 27 to LSP 27, 8+ months) while the previous mayor still serves.
- Special candidates run when the election year is divisible by 8, in a cycle of three: Scorpius, Derpy, Jerry. **Scorpius was found guilty on 2026-12-07 and can never run again; who takes his turn (next in Year 552) is not known.** Anchors from wiki data: Scorpius 240, Derpy 248, Jerry 256. Rule: `idx = (Y/8) mod 3`, 0 = Scorpius, 1 = Derpy, 2 = Jerry (consistent with Jerry elections 112, 136, ... and Derpy 120). Dante replaced Derpy in 128. The wiki marks the future table "speculated". Jerry's Perkpocalypse timetable pages exist for terms 113, 137, ... 473 (step 24 years; the page title is the term year, one more than the election year). Example from the rule: Year 531 is not divisible by 8, so the election opening in Late Summer of Year 531 is regular; the next special election is year 536 (Derpy), then 544 (Jerry).
- Special candidates have all their perks and appear rightmost; they have never lost.
- Voting: teleport pad at the back of the Community Center (Village, around (4, 71, -97)) to the Election Room (around (6, 48, 108)); you are kicked out 2 s before the election ends. One vote per account (not profile); can be changed while open; vote weight depends on Fame Rank, Voter's Badge upgrades, doubled by Artifact of Control. Clerk Seraphine runs it (Clerk Goon during Dante's election).
- Regular candidates: Aatrox, Cole, Diana, Diaz, Finnegan, Foxy, Marina, Paul. Special: Derpy, Jerry, Scorpius. One-time: Dante (year 128), Technoblade (after The Uprising), Aura (see below). Retired: Barry (removed Aug 2022). Barry's perks gave +15 % spell damage etc.; he was elected in Year 188.
- Perk distribution (before each election): a candidate who just served resets to 1 random perk; a candidate who did not win keeps perks and has a 50 % chance to gain one more (100 % if they did not gain one last time). Max 4 perks for regular candidates. Each candidate also has one randomly chosen Minister perk (not for specials), re-rolled each time they appear.
- Winner gets all shown perks until the next election ends. The runner-up becomes Minister with only that one Minister perk, active alongside. Neither mayor nor minister runs the next year, except Diaz's Long Term Investment (minister re-appears next election with all perks). A special mayor means no minister (Nancy placeholder in the Community Center). Tie behaviour unknown. If no mayor is set, an NPC says `[NPC] Mayor <Name>: Hello!!`.
- Year 241: Finnegan appeared in the results with 0 votes the first time (added in 0.16.1).

Perks per candidate (latest wiki data; the exact set shown varies per election):

| Candidate | Perks (name: effect) |
| --- | --- |
| Aatrox (Slayer) | SLASHED Pricing: starting slayer quests half price. Slayer XP Buff: +25 % Slayer XP. Pathfinder: rare drops 20 % more often (against slayer bosses, `newMF = oldMF*1.2 + 20`). |
| Cole (Mining) | Prospection: mining minions 25 % faster. Mining XP Buff: +60 mining wisdom on public islands. Mining Fiesta: the whole term is a Fiesta since 0.27.2 (+25 mining wisdom, +25 % Mining Fortune). Molten Forge: forge time -25 % (applies when starting a forge). |
| Diana (Pets/Griffin) | Mythological Ritual: sells Griffin Pet and Ancestral Spade (Spade 5 000 coins + 32 Gold Ingots; Griffin 25 000 coins). Pet XP perk: +25 Pet Growth since patch 0.28 (2026-12-08; +35 % pet XP before). The wiki's mayor page calls it Pet XP Buff, the patch notes Frenzied Growth. Sharing is Caring: +2 Exp Share slots and +10 % rate (seen as a minister perk). |
| Diaz (Economy) | After the June/July 2024 rework: Long Term Investment, Volume Trading (Shen's Special gets 2 extra items; only affects the next auction because Shen's refreshes Late Spring 1 and mayors start Late Spring 27), Stock Exchange (Stonks Auction), Shopping Spree (daily NPC buy limits 10x, also trades; not Kiara's shop). Old perks (Barrier Street +25 % bank interest) were replaced. Not in Perkpocalypse since 2024. |
| Finnegan (Farming) | Farming Simulator: 25 % chance Mathematical Hoes and Cultivating count twice. GOATed: Jacob brackets include more players (Bronze 70 %, Silver 40 %, Gold 20 %, Platinum 10 %, Diamond 5 %). Pelt-pocalypse: 1.5x pelts from Trevor, new trapper mob, Talbot's shop. Blooming Business: Garden visitors give Fine Flour and appear more, +10 % Copper (Brass since 0.28). |
| Foxy (Events) | Sweet Benevolence: +30 % Candy, Gifts and Chocolate from duplicate rabbits in their events (older: Sweet Tooth +20 % candy, Benevolence 2.5x gifts from Jerry's attack event). Extra Event: one additional event (Spooky Festival, Mining Fiesta or Fishing Festival). A Time for Giving: Party Chests/Gifts. Chivalrous Carnival: year-long Carnival. Foxy is not in Perkpocalypse. |
| Marina (Fishing) | Fishing XP Buff: +50 fishing wisdom on public islands. Luck of the Sea 2.0: +15 sea creature chance. Fishing Festival (see events). Double Trouble: +0.1 double hook chance per 1 sea creature chance. |
| Paul (Dungeons) | Marauder: dungeon reward chests 20 % cheaper. EZPZ: +10 bonus score (an S+ F6/F7 run can have at most 9 deaths, 10 with a Legendary Spirit). Benediction: blessings 25 % stronger. |
| Derpy (special, 4 perks) | TURBO MINIONS!!!: minions double output. AH CLOSED!!!: Auction House closed while elected (current wording; older: "Quad Taxes"). DOUBLE MOBS HP!!!: all monsters double health (not the Magma Boss). MOAR SKILLZ!!!: +50 % skill XP. |
| Jerry (special) | Perkpocalypse: activates all perks of another mayor every 18 SB days (6 real hours); rotation order randomised per term among Aatrox, Cole, Diana, Finnegan, Marina, Paul. Statspocalypse: +10 % to Combat and Misc stats (additive). Jerrypocalypse: hidden Jerries from logging, farming, mining, killing (6-minute spawn cooldown; needs 4 h profile playtime; works on Private Island too). |
| Scorpius (special, gone since 2026-12-07) | Bribe (coins, playtime scaled, see above) and Darker Auctions (8 items). |

Retired one-time mayors: Dante (Year 128 election): perks revealed after election - Economy Restoration (double AH/Bazaar taxes, 10 % tax on NPC shop prices, per-minute chat fee, island travel toll, not `/warpforge`), Increase Security (goons block public buildings unless wearing Happy Mask/Dante Talisman; Zoo, Spooky and Jerry events cancelled; New Year kept; elections replaced by Dante elections), Freedom; ended by The Uprising (Resistance Movement; Technoblade became mayor). Candidate Aura (served years 458-468 per the wiki; page marked historical as of 2026-01-19): Mayor Elections were replaced from 2025-11-28 by the Minister Election (7 player ministers voted in "The People's Voting"; top 3 write their own perks) and switched back to Mayor Elections on 2026-01-12. Aura's perks included Fundraising (7 coins per chat message, Fast Travel cost 2 000 coins except Hub/Island/Garden, doubled Bazaar tax and slayer spawn cost), Minion Union, Universal Income, Work Better (+50 magic find globally), Work Harder (+10 % mob HP/damage), Work Smarter (+50 % skill/dungeon/slayer XP). The Minister Election end message was `ATTENTION! The #th Minister Election has concluded!` followed by the top 7 players.

Mayor events that depend on in-game year and perks are therefore data you must read, not derive.

### 5. Islands and locations

Access summary (wiki Locations/Fast Travel; "Req" = unlock):

| Island / area | Req and notes | Key content |
| --- | --- | --- |
| Private Island | start; `/is`, `/warp home` | Jerry, Hub portal, minions, Island Browser via Christopher (Village, sometimes disabled). Guest limit by rank (Default 1, VIP 3, MVP higher; upgradeable). `/visit <player>` gives Social XP. Stranded profiles have only this and the Garden. |
| The Hub (Village, Forest, Farm, Graveyard, Mountain, Wizard Tower, Mining District, Fishing Outpost, Wilderness, Ruins, Combat Settlement, Carnival, Museum, Community Center ...) | portal from Private Island; `/hub`, `/warp hub` | Auction House (+ Shen's Auction), Bank, Bazaar Alley (Bazaar needs SkyBlock Level 7), Builder's House, Community Center (Elizabeth, Seraphine, Biblio; election), Museum, Abiphones & Co. (Alda sells Abiphone Basic), Event Stand at about (-3, 70, -43), Hub Well, Hub Crypts, Taylor's Shop, Trade Center. Dark Auction needs 400k coins. Hub Selector NPC at (-5.5, 69, -22.5). 79 fairy souls. |
| Dungeon Hub | portal at (-45, 88, 13) first, then `/warp dungeon_hub` (aliases dungeons, dhub, dh) | Mort, Malik, Ophelia, Guildford (Hub Racing), Croesus, Kuudra entrance via Crag; fall damage disabled; 7 fairy souls. |
| The Barn / Mushroom Desert (Farming Islands) | Barn Farming I; Desert Farming V | Farmhand, Windmill; Desert Settlement, Oasis, Trapper's Den (Trevor), Jake's House, Glowing Mushroom Cave (Moby). |
| The Park | access chain of quests (Foraging Tutorial for Birch Park; Into the Woods for Spruce Woods; A Helping Hand for Dark Thicket and Howling Cave; Trials of Fire for Savanna Woodland; The Rebuild for Jungle Island) | Charlie, Vanessa, Gustave, Melancholic Viking, Old Shaman Nyko, Ryan, Funk, Melody, Molbert, Juliette. |
| Galatea | Foraging XII; portal from The Park; `/warp galatea` | Moonglade Marsh is the only open part (Torrhus Canyon and Lunarise "coming soon"); Tangleburg (Swoop, David Hunterborough, Oden, Albert, Pounce, Talia), Murkwater Loch (Agatha, Jaeger), Fusion House (Kysha), SwampCut Inc. (Amaury), Murkwater Outpost (Rosemary), Evergreen Plateau (Auryon), Reaches, Wetlands, Wyrmgrove Tomb; Tree Gifts (rewards by % of tree you cut: 10 %, 20 % +50 %, 33 % +100 %), Fig and Mangrove trees (toughness 7 and 50, ordered cut styles; mismatch -50 % Sweep), Heart of the Forest, Hunting, Starlyn Contests, Trial of Blue Flames; 12 fairy souls. |
| Gold Mine / Deep Caverns | Mining I / Mining V (travel scrolls) | Rusty, Lazy Miner, Rhys; Deep Caverns layers since patch 0.28: Lapis Quarry, Redstone Caverns (with the Piglin's Den), Slimehill, Diamond Reserve ([guide](guides/mining-chapters.md)). |
| Dwarven Mines | Mining 12 and Rhys's quest; Heart of the Mountain starts here | The Forge, Royal Palace, Commissions, Fetchur, Dwarven Village, Dwarven Base Camp and Glacite Tunnels/Mineshafts (`/warp basecamp`). |
| Crystal Hollows | Heart of the Mountain IV (Locations page says tier III); entry warp unlocks automatically on first visit and Dulin's quest makes the pass free | Crystal Nucleus, structures random per server (Jungle, Mithril Deposits, Goblin Holdout, Precursor Remnants, Magma Fields, Fairy Grotto), Khazad-dum. |
| Spider's Den | Combat I | Arachne, Broodmothers, Spider Mound. |
| The End | Combat XII (Void Sepulture Combat XXV; Zealot Bruiser Hideout XX) | Dragon fights, Dragon's Nest, Void Sepulture. |
| Crimson Isle | Combat XXII | Factions (Mages/Barbarians), Scarleton, Dragontail, Kuudra via Forgotten Skull, Aura's Lab, Smoldering Tomb, Wasteland; 29 fairy souls. Replaced Blazing Fortress. |
| The Garden | SkyBlock Level 5; `/warp garden` | 24 plots, Garden levels 1-15 (10 SB XP each), visitors, pests, Jacob, Anita, Carpenter. |
| Backwater Bayou | fishing island; reached by the Ship Navigator at the Fishing Outpost (Hub) or `/warp bayou` (`backwater`) once the scroll is bought (Junker Joel, Fishing 5, 8 Busted Belt Buckles) | Junker Joel (junk fishing with Junk Sinker: Rusty Coin, Busted Belt Buckle, Old Leather Boot, Moby-Duck), Roddy (rod parts), Hattie (hotspots); sea creatures Alligator, Banshee, Bayou Sludge, Dumpster Diver, Titanoboa, Trash Gobbler; 5 fairy souls. |
| Jerry's Workshop (Winter Island) | open only in Late Winter (and real December); `/warp jerry`, `winter`, `workshop`, `/savethejerrys` | Frosty (Snow Cannon), Einary's Emporium, Terry (rod reforges), Sherry; Defend Jerry's Workshop (5 rounds, snowballs only vs magma cubes); winter sea creatures only here since 2026-03-23; 5 fairy souls. |
| The Rift | `/warp rift` (scroll from Roger for 5 000 Motes), Wizard Tower warp; Rift Guide `/riftguide` in the Rift | Village Plaza, Wyld Woods, Black Lagoon, Colosseum, Dreadfarm, Mountaintop, Stillgore Chateau, West Village, Rift Gallery, Living Cave etc. |
| Limbo | AFK or too many commands | Holding area. |
| Kuudra's Hollow / Kuudra runs | via Dungeon Hub (Crag) or Forgotten Skull on Crimson Isle | Kuudra tiers; instance-based. |

Decorative placeable islands (Private Island crystals): Nether Wart (radius 5), Roofed Forest (bats, 20), Desert (16), Pond (fishing crystal, 15), Farming (wheat, 6), Winter (Snow Minions +5 %, gift each SB year; 0.03 % from Red Gifts). Placing 5 unique ones earns an achievement. Island appears 15 blocks ahead.

Hub Selector UI (title "SkyBlock Hub Selector"): items named `SkyBlock Hub #N` with lore `Players: x/80`, `Server: <name>`, `Full!`, `Already connected!`, `Click to connect!`. Warping to a random or small server is for VIP and up.

Removed or replaced: Floating Islands (replaced by The Park), Blazing Fortress (replaced by Crimson Isle), Colosseum (disabled 2020).

### 6. Travel

Commands (wiki Commands/Fast Travel): `/warp <id>` opens Fast Travel or warps, `/travel` works the same way as `/warp`; `/hub` = `/warp hub`; `/is` = `/warp home` = `/warp island`; `/warp dungeon_hub`; `/warpforge` (same as `/warp forge`); `/savethejerrys`; `/visit <player>` (alias `/guest`; not for co-op members); `/calendar` and `/events` open Calendar and Events; `/vieweventrewards` opens Event Rewards; `/call` (Abiphone, TAB complete since 0.24.3); `/locraw` (JSON for the current server); `/sbmenu`, `/pets`, `/wardrobe`, `/ec`, `/bz`, `/ah`; `/riftguide` (inside the Rift); `/sbadvent` (Advent Calendar). `/lobby` leaves SkyBlock's current lobby logic, unlike `/hub`.

Fast Travel warps (command: requirement; aliases):
- Private Island `/warp home`: always.
- Hub: `/warp hub` (village, `/hub`), `/warp museum` (Museum scroll), `/warp da` (Dark Auction scroll; Epic), `/warp castle` (Ruins; Epic scroll), `/warp crypt` or `crypts` (Epic; recipe unlocked via Zombie Slayer 4), `/warp elizabeth` (Community Center, free), `/warp taylor` (Taylor's Shop, cosmetics, free), `/warp wizard_tower` (alias wizard, wiz, tower; Rare scroll from Grumblefoot 11 111 coins), `/warp carnival` (only during Carnival), `/warp stonks` (Diaz's Trade Center, free).
- Dungeon Hub: `/warp dungeon_hub` (dungeons, dhub, dh) after first portal use.
- Farming: `/warp barn` (scroll: Potato collection 6), `/warp desert` (Cocoa 5), `/warp trapper` (alias trap; Talbot for 100 pelts), `/warp glowing` (Glowing Mushroom Cave; Moby shop, 64 Full Chum Bucket and 32 Glowing Mushroom; added 2026-03-23).
- Park: `/warp park` (scroll from Charlie/quest), `/warp jungle` (Melancholic Viking 70 000 coins; Epic), `/warp howl` (Epic, drops from Soul of the Alpha 0.035 % and Howling Spirit 0.02 %).
- Galatea: `/warp galatea` (Tangleburg's Path, unlocked when you first go; Rare), `/warp murkwater` (also `murk`, `loch`; recipe from Mangrove Log 1; added 2025-06-05).
- Mining: `/warp gold` (Coal 6), `/warp deep` (Redstone 7), `/warp dwarves` (also `mines`, `dmines`; Commission Milestone IV reward or Rusty), `/warp forge`, `/warp basecamp` (base, camp, glacite, tunnel, tunnels, gt), `/warp crystals` (hollows, ch; automatic after first visit), `/warp nucleus` (cn; Commission Milestone VI or Rusty; rarity lowered to Rare Oct 2025).
- Combat: `/warp spider`, `/warp top` or `nest` (Epic, Broodmother 0.03 %), `/warp arachne` (Epic; 5 000 Spider Essence from Spider Tamer), `/warp end`, `/warp drag` (Unstable Dragon, needs Dragon Weight 250), `/warp void` (Enderman Slayer 4 recipe), `/warp isle` (crimson, nether; Glowstone Dust 4), `/warp smold` (Blaze Slayer 4), `/warp kuudra` or `skull` (Dusty scroll from Kuudra), plus `wasteland`, `scarleton`, `dragontail` scrolls that are currently unobtainable (Bingo players get all).
- `/warp garden` (SkyBlock Level 5), `/warp jerry` (open only in winter), `/warp rift`, `/warp bayou`.
- Rarity: Travel Scrolls are Rare (anyone) or Epic (need MVP+ rank to use). Fast Travel menu has Advanced Mode (right-click warps, extra EPIC scroll warps) and Paper Icons toggles.
- Aspect of the End style teleports work on public islands but you are pulled back if you go too far from spawn.
- Failed profile-switch message: `There is no escape!` (when travelling off the Private Island after a backend failure).

Abiphone: Abiphone Basic from Alda (Abiphones & Co., Hub); other models from Udel or Nuvian (Scarleton, Crimson Isle). Models: Basic, X (Red, Blue), XI (Yellow, Green), XII (Amber, Amethyst), XIII (Jade, Sapphire), XIV (Orange, Black, Purple), Flip (Dragon, Nucleus, Volcano), Flip+ (Flower, Clockwork, Lunar) and the Bingo AⒷiphone. Right-click an NPC with it to add a contact (+10 SkyBlock XP per unique contact); 80 contacts exist, max slots 92 (Abiphone Contacts Trio gives +3 slots, up to 25 uses = +75; Abicases +1/+2; 9f Network relays up to +2). Features by model: Contact Directory (all), Do Not Disturb (XII+), Snake (XIII+), Tic Tac Toe (XIV+), Ringtones (Flip+), Speed Dial (Flip+ models; left-click calls the chosen NPC). Contact Directory menu titled "Contacts Directory" with filters All Contacts / Not Added / Completed Quest but Not Added and sorts Alphabetical / Difficulty / Usual Location; each entry shows `Difficulty: Easy/Medium/Hard` and `Usual location`. Useful call contacts for travel and events: Maddox (slayer quests from anywhere), Oringo (Traveling Zoo stock preview one hour ahead), Jacob, Elizabeth, Seraphine (added 2026-03-31) and many more. Failure chat messages begin `[✆] ` (formatted `&7[&b✆&7]`), e.g. `This NPC is already in your contacts list!`. Udel's Keynote models: 2022 XIV Enormous (+Black, +Purple), 2023 Flip Dragon/Nucleus/Volcano, all 100M coins.

## What the game shows

Chat (colour codes as stored in the wiki, `&` = section sign):

| Source | Message |
| --- | --- |
| Election vote | `&d&l▬▬▬▬▬` bar, then `You voted for/changed your vote to <mayor> in the Year [#] Elections!` / `As a <Fame Rank>, your vote counts for [#].` (with `(doubled by Artifact of Control)` when applicable) / `<Mayor> now has [#]% of votes with [#] votes!` The vote-weight line has a hover: `Increase your Fame Rank by spending Bits & Gems in the Community Shop!` |
| Election end | `A Event: Mayor Elections <year>! A` (with obfuscated `A`) then `The election room is now closed. Clerk Seraphine is doing a final count of the votes...`, then `<Mayor> is elected Mayor for the year, gg!`, `<Minister> came in 2nd and is the Minister, lesser gg!`, `Seraphine counted votes from <#> different players.`, `Everybody unlocks exclusive perks!` |
| Election closed | clicking the ballot box: `The election booth is closed!` |
| Mayor placeholder | `[NPC] Mayor <Name>: Hello!!` (disabled mayor) |
| New Year | `The New Year's Celebration event is starting in 1 day!`; start: `A Event: New Year's Celebration! A`, `Everyone is having a party in the Village!`, `Go there and talk to the Baker to get your New Year's Cake!`; end: `A Happy New Year to Everyone! A` |
| Spooky Festival | start: `SPOOKY FESTIVAL has started! Mobs everywhere has a chance to drop Candy!`; during: `SPOOKY FESTIVAL The event is active! Kill mobs to collect Candy, which can be traded in for cool items in the Village!`; Bat Piñata: `SPOOKY FESTIVAL A Bat Piñata has appeared! It's dropping candies!`; Bat Firework: `<player> launched a Bat Firework in the Village. It's dropping candies for everyone!`; end: `SPOOKY FESTIVAL The event has ended! The Fear Mongerer is selling cool items in the Hub for a limited time! Candy Contest results will arrive shortly.`; cancel: `The Bonus Spooky Festival has been cancelled! Keep an eye on the Calendar to see the latest events and cancellations!` |
| Traveling Zoo | outside Hub: `The Traveling Zoo is visiting the SkyBlock Hub!` + `CLICK HERE to shop for exotic pets!`; in Hub: `Oringo has brought his Traveling Zoo shop in town!` + `Acquire exclusive pets! Visit Oringo at the hub plaza, in front of the Flower House!`; entering Hub later: `Oringo brought exotic pets for sale at the hub plaza, in front of the Flower House!` |
| Fishing Festival | `FISHING FESTIVAL The event starts in 2 days!` (about 55 min earlier), `... in 1 day!` (about 35 min earlier), `The festival is now underway! Break out your fishing rods and watch out for sharks!`, `The festival has concluded! Time to dry off and repair your rods!` (the countdown messages are about 15 real minutes early) |
| Mining Fiesta | `MINING FIESTA The event starts in 2 days!` / `1 day!`; start and end messages not documented on the wiki |
| Dark Auction | `[NPC] Sirius: No one made any bids! Let's move on to the next item.` (other start/bid messages not on the wiki) |
| Carnival | `Zombie Shootout game complete` result box; `CARNIVAL GOALS COMPLETE`; end box `<n>th Carnival Results` with per-game best scores and place, `CLICK HERE to claim your rewards!` |
| Jacob's Contest | result chat line may mis-state the bracket if it changed in the last second; Jacob's NPC dialogue shows the actual bracket. Contests also appear in the tab list and Jacob's menu. |
| Minister Election (historic) | `ATTENTION! The #th Minister Election has concluded!` / `Your winners are:` / `1st: <name>` ... `7th: <name>` |
| Abiphone | `[✆] This NPC is already in your contacts list!` and variants |
| Aura (historic) | `There is no escape!` is unrelated (profile switch error) |
| Hoppity's Hunt | egg spawns are announced in chat (exact text not documented on the wiki) |

Menus (titles and slot contents, from /UI pages):
- Calendar and Events (5 rows): row 2 and 3 show upcoming events with items Jukebox ("Election Booth Opens", "Election Over!"), Pumpkin (`Spooky Festival`, lore `Starts in: 0d 0h 0m 0s`, `Event lasts for 01h 00m 00s!`), Traveling Zoo (Oringo head), Snowball (`Season of Jerry`), Enchanted Cake (`New Year Celebration`), Hoppity Head (`Hoppity's Hunt`, `Event lasts for 31h!`). Slot 5,1 `Event Rewards` (Block of Gold, "View and claim rewards obtained through participating in Events!"), 5,2 current mayor head, 5,6 `Calendar` (Clock: `Opens the full SkyBlock Calendar.`), 5,7 `Chocolate Factory`. The first page lists the next 14 events. The second GUI "Calendar" has one page per month (the wiki says 30 days per page; months have 31) with icons: Paper = No events, Enchanted Nether Brick = Dark Auction, Lime Dye = current day, Enchanted Snow Block = Jerry's Workshop opens, Enchanted Wheat = Jacob's Farming Contest. Unclaimed event rewards keep for 10 SkyBlock years.
- Fast Travel (6 rows, title `Fast Travel`): slot 2,2 Private Island (`/warp home`, `Click to warp!`), 2,3 SkyBlock Hub (`Right-Click to warp! Left-Click to open!`), 2,4 Dungeon Hub, 2,5 The Barn, 2,6 The Park, 2,7 Galatea (`Learn about Hunting, chop down rare trees, and compete in the Starlyn Contests!`), 2,8 Gold Mine, 3,3 Deep Caverns, 3,4 Dwarven Mines, 3,5 Crystal Hollows, 3,6 Spider's Den, 3,7 The End, 4,3 Crimson Isle, 4,4 The Garden, 4,5 The Rift (`Free infusions: 3/3`), 4,6 Backwater Bayou, 4,7 Warp to Jerry's Workshop (`Island is closed until Winter!`), 6,1 Island Browser, 6,6 Advanced Mode toggle, 6,9 Paper Icons toggle. Lock text: `Warp not unlocked!`, `Scroll bought in Dark Auction!`, `Scroll crafted from recipe!`, `Scrolls drops from boss!`, `Scroll found on Crimson Isle!`. Island lines: `Main skill: <skill>`, `Island tier: <roman>`. Sub-menus: Hub Warps, The Farming Islands Warps, The Park Warps, Galatea Warps, Dwarven Mines Warps, Crystal Hollows Warps, Spider's Den Warps, The End Warps, Crimson Isle Warps. A mod can read this menu to learn which warps are unlocked.
- Election (3 rows, five candidates at columns 1, 3, 5, 7, 9): each head named `<Name>` with lore `Candidate / Year <n>`, perks in their rarity-coloured lines, `Last elected: <n>y ago`, `You may change your vote at any time until the election ends!`, `Click to vote for <Name>!`. Special: `This is a SPECIAL candidate! It rarely appears!`. After the election the "Mayor <Name>" screen lists `Perks List`, `The listed perks are available to all players until the closing of the next elections.` and a Jukebox `Mayor Election Results, Year <n>` with `percent ○ votes | name` lines.
- Hub Selector (`SkyBlock Hub Selector`), Island Browser (Christopher; sometimes disabled with `This feature is currently disabled!`), Contacts Directory (Abiphone), Event Rewards.
- Tab list and scoreboard: SkyBlock date and time (e.g. "Late Winter 24th"), location line with the zone marker, purse, bits and event timers; the wiki confirms only that SkyBlock time shows in the sidebar and that upcoming Jacob contests show in the tab list. Exact text, widget names and the `Mayor`/`Election` tab widgets are `[unverified]` here.
- `/locraw`: confirmed command; the exact `mode` values per island are `[unverified]` on the wiki (use SkyHanni/Skyblocker data).

Entities: Event NPCs stand at the Event Stand (Baker, Oringo, Fear Mongerer, Jerry); Fear Mongerer's stand becomes a giant pumpkin; during Zoo a yard appears; during Season of Jerry a Christmas tree; Dante's stand was boarded grey. Mayors appear in the Community Center with name tags `Mayor <Name>`.

## Where a mod can help

Prioritised, with the data each needs:

1. SkyBlock clock + event countdown HUD (no rules risk). Pure arithmetic from Unix time using the epoch above; show date/time, next Dark Auction (every 3 days at day 1, 4, 7 ...: `ceil(dayIndex/3)`), Jacob's Contest (days 2, 5, 8 ...), Starlyn Contest (each day), Zoo, Spooky Festival, Season of Jerry, New Year, Hoppity eggs (7 AM, 2 PM, 9 PM), election open and close, and 6-hour Perkpocalypse boundaries. Resync with the scoreboard date to cope with clock drift. Make it cheap: compute once per second, no per-frame work.
2. Mayor and minister panel (no rules risk): read the current mayor and perks from the Calendar and Events menu head (slot 5,2), the Community Center NPCs and the election results screen; chat-parse the election-end messages; optionally an external election API `[unverified]`. Show active perks, minister perk, countdown to booth open, special-candidate years via `Y mod 8` and `(Y/8) mod 3`, vote reminders and a vote-weight hint.
3. Perk-aware overlays: highlight Aatrox discounts and Pathfinder effect in slayer UIs, Diaz Shen's items and Shopping Spree limit, Derpy HP or XP warnings, Cole/Marina wisdom in stat summaries, Finnegan GOATed in Jacob bracket display, Paul Marauder in chest profit.
4. Event reminders and notifications: configurable toast/sound for the next Dark Auction (with purse threshold 400 000 check), Jacob's Contest start with the crops of the day parsed from the tab list, Fishing Festival/Mining Fiesta start (the 2 days / 1 day chat lines give early warning), Mythological Ritual toggles, Jerry's Workshop open window, Carnival.
5. Location awareness and per-island profiles (no rules risk): detect island with `/locraw` or the tab-list area line and switch HUD layouts; remember the Fast Travel lock state by reading the Fast Travel menu once (item lore `Warp not unlocked!`).
6. Warp helper: searchable list of all `/warp` ids and which are unlocked, a keybind that sends one `/warp <id>` per user press (acceptable single user action). Timed or looped auto-warping is automation: rules risk.
7. Travel Scroll and Abiphone planner: show the best unlock path for each scroll (collection requirement, NPC, cost from the Travel Scrolls table) and which contacts you are missing (Contact Directory filter "Not Added").
8. Calendar overlay inside the vanilla Calendar and Events GUI: month page with computed event icons (more reliable than the in-game 14-event window).
9. Cosmetic and QoL tie-ins: Taylor's Shop warp `/warp taylor`, Fire Sale reminder via Elizabeth (`/warp elizabeth`).
10. Performance (user asked for FPS ideas that fit this mod): avoid per-frame string parsing of the scoreboard and tab list; parse on the incoming packet and cache; draw HUD timers from cached strings that update once per second; lazy-load island and mayor data only on island change; use a single scheduled tick rather than one per widget.
11. Event waypoints (static Oringo, Fear Mongerer, Sirius, Baker, Event Stand coordinates above) are display only; burrow or hidden-Jerry finders are information tools other mods ship, but any auto-dig or auto-click is rules risk.

## Open questions

- Current mayor, minister and perk set at the snapshot date: wiki election data stops around year 257; the live source must be read in game or from a feed `[unverified]`.
- Whether the special-candidate cycle (Scorpius 240, Derpy 248, Jerry 256 ...) shifted during the Aura/Minister Election period (years 458-468): wiki marks the timetable "speculated".
- Exact scoreboard lines, tab-list widget names and `/locraw` mode strings for every island are not on the wiki.
- Dark Auction start chat lines and Mining Fiesta start/end lines are not documented.
- Hoppity's Hunt calendar window: Events table says Early Spring 1 to Late Spring 31, the Hunt page says "just under 3 months"; and the egg announcement message text is not given.
- Whether Season of Jerry runs days 23-26 or 24-26, and the Jerry's Workshop open window in real December.
- Tie behaviour in elections, and whether Diaz's perks listed in old election data (Barrier Street) are fully removed.
- Rift access requirements and Kuudra's Hollow details were only touched.
- Galatea's remaining islands (Torrhus Canyon, Lunarise) are "coming soon"; any newer island after 2026-04 is not on the wiki.
