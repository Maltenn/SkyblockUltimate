# Islands, Locations, Travel, Events, Calendar and Mayors

> Sources (community Fandom wiki, researched 2026-12; game updates may have changed details):
> [Time Systems](https://hypixel-skyblock.fandom.com/wiki/Time_Systems),
> [Events](https://hypixel-skyblock.fandom.com/wiki/Events),
> [Mayor Election](https://hypixel-skyblock.fandom.com/wiki/Mayor_Election),
> [Locations](https://hypixel-skyblock.fandom.com/wiki/Locations),
> [Dungeon Hub](https://hypixel-skyblock.fandom.com/wiki/Dungeon_Hub),
> [Islands](https://hypixel-skyblock.fandom.com/wiki/Islands) (private-island decorative islands only).
>
> **Reliability note.** The fetch budget ran out after about 12 pages and several page names failed (Mayor, SkyBlock_Calendar, Fast_Travel, Hub_Island, Calendar_and_Events, Travel_Scrolls, Commands were not readable). Statements marked **[wiki]** come from pages actually read. Statements marked **[background]** are from general game knowledge (pre-2026) and were NOT verified against the wiki; treat them as hypotheses to confirm in game or from the Hypixel API / NEU repo. The "Locations" page is clearly outdated (it still lists a pre-0.7 Dark Auction threshold, no Galatea, no Backwater Bayou).

## Overview

Hypixel SkyBlock is split into many "islands" (separate server instances) plus a Hub-centred set of zones. A new player starts on their Private Island, goes through the portal to the Hub, and unlocks further areas via skill levels, collections, quests and coins. On top of the map there is a fast SkyBlock clock (one year = 124 real hours) that drives seasonal events, a yearly mayor election that changes global perks, and mayor-specific events (Diana, Marina, Cole, Foxy). For a mod, the calendar and mayor systems are the highest-value part: they are deterministic from the clock (events) or readable from the API/chat (mayor), and players constantly need "when is X" answers.

## Mechanics

### SkyBlock clock and calendar [wiki: Time Systems]

| Unit | SkyBlock | Real time |
| --- | --- | --- |
| Hour | 60 min | about 50 seconds |
| Day | 24 h | 20 minutes |
| Month | 31 days | 620 min (10 h 20 min) |
| Season (Early / Mid / Late = 3 months) | 93 days | 31 h |
| Year | 12 months, 372 days | 124 h (5 d 4 h) |

- Epoch: 1 Early Spring, Year 1, 00:00 = 2019-06-11 17:55:00 UTC (Unix 1560275700). Current SB year = floor((now - 1560275700 s) / 446400 s) + 1 (446400 s = 124 h). Day length 1200 s, month 37200 s.
- Seasons: Spring, Summer, Autumn, Winter; each has three monthly parts: Early X, X, Late X. So 12 months in order: Early Spring, Spring, Late Spring, Early Summer, Summer, Late Summer, Early Autumn, Autumn, Late Autumn, Early Winter, Winter, Late Winter.
- SB days begin at :55, :15 or :35 past the real hour (on the main server), because a day is 20 minutes.
- A given SB date shifts by 4 real hours each year, cycling through 6 real-world times.
- The wiki notes a separate "Ancient Era" dating used in Dungeon Journals, not convertible.

### Scheduled calendar events [wiki: Events]

| Event | When (SkyBlock) | Duration | Notes |
| --- | --- | --- | --- |
| New Year Celebration | Late Winter days 29-31 | 1 hour (real, about 3 SB days) | Baker NPC gives New Year Cake; New Year Cake Bag purchasable |
| Traveling Zoo | Early Summer and Early Winter, days 1-3 | 1 hour real | Oringo sells exclusive pets |
| Spooky Festival | Autumn days 29-31 | 1 hour real | Mobs drop candy; trade to Fear Mongerer (he is present about 3 h: 1 h before to 1 h after) |
| Season of Jerry | Late Winter days 24-26 | 1 hour real | Winter Island (Jerry's Workshop) is open the whole of Late Winter |
| Election booth opens | Late Summer day 27 | until Late Spring day 27 next year | Vote for 1 of the candidates |
| Election over | Late Spring day 27 | instant | New mayor takes office |
| Dark Auction | every 3 SB days = once per real hour, starts at minute :55 | few minutes | NPC Sirius near Tia the Fairy; four bidding rounds, last item is always a Flower Minion; needs coins in purse (older wiki text says 400,000 minimum) |
| Party Time! | 2020-06-11 one-off | 24 h | Historic; ignore |

Other recurring things (not on the pages read, **[background]**): Jacob's Farming Contest every 3 SB days (about once per real hour, 20 min active, at minute :15 style offsets) with crops of the day; Cult of the Fallen Star (Dark Auction-like "special" event during mayors/Votes, approx. Early Autumn?) unverified; bank interest paid at the start of each SB season/every 31 SB days (uncertain); Fishing Festival and Mining Fiesta are mayor events (below). Verify each in the in-game Calendar menu.

Mayor-driven events [wiki: Events]:

| Event | Mayor | Timing |
| --- | --- | --- |
| Mythological Ritual (Griffin burrows, mythological creatures) | Diana | whole term |
| Fishing Festival (Sharks) | Marina or Foxy | first 3 days of each SB month (about 1 real hour) |
| Mining Fiesta (1.5x mining XP, double ore drops, Refined Minerals) | Cole or Foxy | all of Early Autumn |

In game, SkyBlock Menu > "Calendar and Events" lists everything, and an Event Stand in the Village shows it too [wiki].

### Mayors and elections [wiki: Mayor Election]

Timing:
- One election per SB year (124 real hours). Candidates are revealed at Late Summer 27, 00:00; voting closes and the result applies at Late Spring 27, 00:00 of the following year. So a mayor term runs Late Spring 27 to the next Late Spring 27 (and the voting phase overlaps the end of the previous term).
- First election: Year 88 (update 0.9).
- Special candidates join in years divisible by 8. Speculated rotation: Scorpius (360, 384...), Derpy (368, 392...), Jerry (376, 400...). Wiki says current year was 377 at its last edit.

Voting:
- Enter the Election Room via the teleport pad in the Community Center (Hub) while voting is open.
- One vote per account (not profile). Weight depends on Fame Rank; the Artifact of Control doubles it. You may change your vote while the booth is open.
- Chat on voting (paraphrased, exact text unconfirmed): confirmation naming your candidate and election year plus your vote weight; vote totals with percentage and count; room closed, Clerk Seraphine is counting; results announcing mayor and minister and total voters.

Minister system:
- The runner-up becomes Minister and gets ONE randomly chosen perk of their own (never from a special mayor), active alongside the mayor's perks.
- Mayors and Ministers cannot run in the next election (exception: Diaz's Long Term Investment perk brings the Minister back).
- If a special mayor wins, no Minister (Nancy is a placeholder).
- Tie behaviour: unknown.

Candidates and perks:

| Mayor | Perks (wiki unless marked) |
| --- | --- |
| Aatrox | Slayer quest starts cost half; +25% Slayer XP; rare drops 20% more often (an "Pathfinder"/"Slayer XP Buff"/"Pathfinder"-style naming; exact perk names [background]: SLASHED Pricing, Slayer XP Buff, Pathfinder) |
| Diaz | Long Term Investment (minister returns next election with all perks), Volume Trading (doubled Shen's items, two extra Shen's Special auctions), Stock Exchange (chance at Stock of Stonks), Shopping Spree (10x NPC daily buy limits) |
| Diana | Mythological Ritual (burrows/creatures; Spade, Ancestral Spade), Lucky! (extra luck on Diana drops), Pet XP Buff, Sharing is Caring [background; perk list for Diana not read from the wiki] |
| Marina | Fishing Festival, Luck of the Sea 2.0 (sea creature chance), Fishing XP Buff, Double Trouble [background] |
| Cole | Mining Fiesta, Prospection, Molten Forge (forge time reduction), Mining XP Buff, Mining Fiesta [background] |
| Paul | Marauder (cheaper dungeon chests), EZPZ (extra dungeon score), Benediction (blessing buff) [background]; also historically the "Cult/Fallen Star" link is unconfirmed |
| Finnegan | Farming Simulator, GOATed (Jacob's), Pelt-pocalypse, Blooming Business [background] |
| Foxy | Sweet Tooth, A Time for Giving, Party Time, Fishing Festival or Mining Fiesta style events (Foxy enables both) [background] |
| Derpy (special) | 4x taxes, double minion output, double monster HP, +50% skill XP; (named "Turbo Minions", "Moar Skill Points", "Quad Taxes", "Doubling Down" background) |
| Jerry (special) | Perkpocalypse (another mayor's perks every 18 SB days = 6 h), Statspocalypse (+10% most stats), Jerrypocalypse (reveals hidden Jerries) |
| Scorpius (special) | Bribe (voters for a winning Scorpius get 50,000 to 1,000,000 coins), Darker Auctions (7 rounds with special items) |
| Dante (one-time, retired) | Economy Restoration (double AH/Bazaar taxes, 10% shop tax, 5 coins/min for chatting, 2-coin island toll), Increase Security; all votes counted for him; election events cancelled |
| Technoblade (one-time) | +50% skill XP, Blood God Shrine, tax removal etc. |
| Barry (retired) | spell damage, enchant cost, wisdom bonuses |

Mayor identities beyond the table (Finnegan, Foxy, Paul, Cole, Marina, Diana exact perk names) should be re-read from the Hypixel API `/v2/resources/skyblock/election` (JSON lists mayors, perks, with descriptions), which is the authoritative data source and needs no scraping of the wiki.

### Islands and locations

Private Island [wiki: Locations]: start island; Jerry (the Guide), portal to Hub, minions, customizable. Decorative crystal islands you can spawn on it: Nether Wart, Roofed Forest, Desert, Pond, Farming, Winter (Winter adds a yearly gift, speeds Snow Minions 5%); 5 unique earns an achievement [wiki: Islands].

Hub / Village [wiki]: shops, Bank, Library, Auction House, Bazaar Alley, Community Center (election room), Event Stand, Museum [background]. Hub zones from the Locations page and others:

| Area | Requirement (wiki) | Key NPCs / resources |
| --- | --- | --- |
| Forest | none | Lumberjack; oak |
| The Park (Birch Park) | Foraging I | Charlie, Vanessa; birch; |
| Howling Cave | - | Old Shaman Nyko; wolves |
| Spruce Woods | Foraging II | Gustave, Melancholic Viking |
| Dark Thicket | Foraging III | Ryan |
| Savanna Woodland | Foraging IV | Melody, Funk |
| Jungle Island | Foraging V | Romero, Juliette |
| Graveyard | - | Pat; zombies |
| Spider's Den | Combat I | Rick, Haymitch; spiders, Broodmothers (slayer) |
| Blazing Fortress | Combat V | Elle of the Nether; blazes |
| The End | Combat XII | Pearl Dealer, Guber, Gregory; endermen, dragon |
| Coal Mine / Gold Mine | Mining I | Lazy Miner, Gold Forger, Iron Forger |
| Deep Caverns (Gunpowder Mines, Lapis Quarry, Pigmen's Den, Slimehill, Diamond Reserve, Obsidian Sanctuary) | Mining V for Gunpowder Mines | Lift Operator, Walter, Rhys |
| Dwarven Mines | Mining XII (older rule) | King, Rhys, Fetchur; titanium/mithril/glacite |
| Farm / The Barn | Farming I | Farmhand |
| Mushroom Desert | Farming V | |
| Wilderness | - | Tia the Fairy, Fisherman, Wizard |
| Dark Auction area | coin threshold | Sirius |
| Winter Island | open only in Late Winter | Frosty, Jerrys |
| Dungeon Hub | see below | Mort, Malik, Ophelia, Guildford |
| Limbo | Wizard Portal or AFK | |

Dungeon Hub [wiki]: portal at (-45, 88, 13) in the south-west of Hub Island (stairs), or Fast Travel after first use. Hosts all dungeon shops and entries; fall damage disabled; Guildford runs Hub Racing (three routes: Crystal Core, Giant Mushroom, Precursor Ruins; four race types each) giving Wither Essence / Cat Talisman upgrades.

Newer / other islands, all **[background]**, not verified by the wiki pages I could read: Crimson Isle (Combat/Nether, Kuudra, factions Mages/Barbarians, Reputation), Crystal Hollows (Mining, Nucleus, Heart of the Mountain), Jerry's Workshop (Winter Island), Garden (Farming, visitors, plots), The Rift (Wyld Woods, Dreadfarm etc.), Backwater Bayou (fishing hub, Junker Joel), Galatea (foraging island with Tree Gifts, Fig/Mangrove), The Farming Islands (Barn, Mushroom Desert), Kuudra's Hollow. The in-game Fast Travel menu is the authoritative list.

### Travel [background; Fast_Travel and Travel_Scrolls pages were unreadable]

- Commands: `/hub`, `/is` (island), `/warp <name>` (e.g. `/warp hub, spider, end, park, dungeon_hub (or dhub), deep, forge, mines, crimson, desert, nest, castle, museum, garden, trapper, wizard, ...`), `/visit <player>`, `/play sb`, `/lobby`, `/pets`, `/bz`, `/ah`, `/calendar`? (unconfirmed). Warps unlock via Travel Scrolls (consumable or from NPC/collection), usually bought from Mort? (unconfirmed) and activated by consuming them.
- Fast Travel menu in SkyBlock Menu lists unlocked destinations; clicking warps.
- Hub portals: private island portal to Hub; Wizard Portal leads to Limbo; Dungeon portal (above).
- Abiphone (Jacob/Gift, phone contacts) lets you call NPCs; unconfirmed here.

## What the game shows

Data a mod can read (mostly **[background]**, only Tab/scoreboard concepts are common knowledge; wording unconfirmed unless quoted from the wiki):

- **Scoreboard sidebar**: shows SkyBlock date (e.g. "Late Winter 24th"), in-game time with day/night icon, current location with a bullet ("⏣ Village") , purse, bits, and event lines when active (e.g. "Event: ..." timers). Title is "SKYBLOCK". Date and time line gives the calendar position precisely and lets a mod resync its own clock.
- **Tab list**: "Area: Hub", server name ("Server: mini123X"), widgets: "Event" / "Election" ? (unverified). Use the player-list widget parser used by SkyHanni/Skyblocker.
- **Location packet**: `/locraw` returns JSON with `gametype: SKYBLOCK`, `mode` such as `hub`, `dynamic` (private island), `combat_1` (Spider's Den), `combat_3` (The End), `farming_1`, `foraging_1`, `dungeon_hub`, `dwarven_mines`, `crystal_hollows`, `winter` (Jerry's Workshop), `crimson_isle`, `rift`, `garden`, `dark_auction`. These mode identifiers are the stable island keys (confirm with `/locraw` in game).
- **Chat**: election messages (vote confirmation, totals, "room closed / Clerk Seraphine is counting", results) as paraphrased above; event start/stop broadcasts; Dark Auction "starting" message [wiki says Sirius appears near Tia]; Spooky/Zoo messages unconfirmed.
- **GUI**: SkyBlock Menu > "Calendar and Events", "Fast Travel", election booth GUI listing candidates and perks; hub Event Stand.
- **NPC entities**: Sirius, Oringo, Fear Mongerer, Baker, Clerk Seraphine are armour-stand/ player NPCs with name tags above them.
- **Sounds/particles**: none notable known.

## Where a mod can help

1. **Calendar / event timer HUD** (high value, no rules risk): compute SB date from the epoch above, show countdowns to Spooky Festival, Traveling Zoo, Season of Jerry, New Year, Dark Auction (every :55), Jacob's Contest, election open/close. Relies on epoch math plus the scoreboard date for drift correction.
2. **Mayor / minister display and election helper** (no rules risk): fetch `api.hypixel.net/v2/resources/skyblock/election` (public, no key), show current mayor, minister perk, active perks, time to election and candidates with perk descriptions; remind on election open. Parse election chat for vote confirmation.
3. **Event-aware reminders**: Fishing Festival (first 3 days of each month if Marina/Foxy), Mining Fiesta (Early Autumn if Cole/Foxy), Mythological Ritual (Diana), Jerry's Perkpocalypse (18 SB day cycle).
4. **Island/location tracker**: read `/locraw` or scoreboard location; per-island profiles for features; auto-hide HUD elements.
5. **Warp helper**: list unlocked warps and their commands, quick-travel keybind that sends `/warp x` on user press (a single user-initiated command is fine; auto-warping on a timer would be automation, **rules risk**).
6. **Dark Auction timer and coins-needed warning**: shows next auction and purse threshold.
7. **Mayor-aware tooltips**: highlight Aatrox discounts, Diaz Shen's auctions, Derpy tax changes in profit calculators.
8. **Event waypoints** (Fear Mongerer, Oringo, Sirius location): static markers. Waypoints to burrows or hidden Jerries are information display but borderline for Diana solvers: SkyHanni/Skyblocker ship them, so likely acceptable (check Hypixel's current modding policy); automated digging is **rules risk**.

## Open questions

- Exact chat wording for every event and the election, plus sidebar and tab-list lines, was not obtainable from the wiki pages read.
- Complete per-mayor perk names and numbers for Diana, Marina, Cole, Paul, Finnegan, Foxy were not fetched; use the Hypixel election API as the source.
- Current warp names, unlock scrolls, and Abiphone mechanics: pages unreadable; confirm in game.
- Dark Auction coin threshold (400,000 vs current), Jacob's Contest, Cult of the Fallen Star, bank interest timing: not covered by pages read.
- Newer islands (Galatea, Backwater Bayou, Kuudra Hollow, etc.) and any post-2025 additions are not documented here.
- Wiki states current year 377; this may be stale, compute from the epoch instead.
