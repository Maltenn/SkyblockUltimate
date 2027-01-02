# Everyday HUD

## Enchanted Clock

Open **Enchanted Time Clock** anywhere in SkyBlock to learn the charges on this profile.
Using a charge advances one activity by an hour. Each activity recharges independently in
48 hours, including time offline. The menu panel shows local ready times, Ready, Problem
or Charging when the time is unreadable. New names appear under their menu label.

The layout starts with the card hidden. Enable it to see ready activities and the next
charge once one is ready or less than an hour away. Hold details for the other known
activities with a time or status. Each activity has its own switch. Turning one off
keeps its clock running quietly and removes it from the display and rules.

A confirmed use sets an exact deadline. A minute reading gives the displayed number
of minutes. For whole hours we wait through the rounding window, so 20 hours means
up to 21 hours, capped at 48. A consistent finer time survives a coarser reading.
Contradictory times and explicit statuses correct the record. Problem cannot be used
and never alerts. A first Ready reading is silent.

When tracked charges return, one small line names them together. Charges due in the
same minute wait for the last one. After a warp or time offline the reminder waits
for the profile ID. Sound starts off. **Remind me every**
(`repeat_minutes`, 0 to 60, 0 by default) names a charge that still waits again after that many minutes, until you use it.

**Follow-up** — After a Forge use, `mining.forge` can still run an hour late until
its next tab reading. This feature only tracks the clock charges.

## Text replacements (`everyday.text_replace`)

On by default on SkyBlock. Nothing changes until you add a rule. Try
`/sbu replace add red apple => &aPear`. Both “Red Apple!” and “✦red apple” now
show a green Pear. “Red apples” stays as written. Use `/sbu replace where 1 chat,tooltip`
to limit the first rule to those two places. See the [command guide](customization.md#text-replacements).
`/sbu replace edit` opens the same rules in the [editor](ui-toolkit.md#editor-for-the-players-own-lists): add, change, order, switch off and delete.
Give rules a **Group** there to keep them together under one heading, whose switch turns them all on or off.

The first matching position wins, then the longest phrase there, then list order.
Replacement text is never matched again. The start of a match supplies its colour,
formatting, hover and click. The next untouched character resumes its own style.
Rules see streamer aliases. A change that would restore a masked value is discarded.
Lines that run commands on click are protected, as are local chat feedback, typed text,
signs, mod screens and cards. Full-message copy, search, recordings and game readers
keep the original. Copying just the visible wrapped row still copies that row.

Only the displayed sidebar rows, tab names, chat, item tooltips and name tags participate.
Server menus always keep the item title. Mod tooltip additions, including prices, are
outside the pass. The current account's rules survive warps and profile changes.
A damaged file under `config/skyblockultimate/text-replacements/` is set aside
with a unique `.damaged-` suffix and the list starts empty.

Each active place indexes literals by first code point and remembers 128 lines of
offsets, without holding click or hover data. Lines over 4,096 UTF-16 units or edits
exceeding 256 matches or 8,192 output units are left alone. No game pattern is needed.

## SkyBlock in my language (`everyday.game_language`)

Off by default. Shows SkyBlock's short, fixed texts in German, Spanish or French when Minecraft is set to it, and in any language from the
player's own file. Display only, nothing leaves the PC: [languages.md](languages.md).

## Copy screenshots (`everyday.screenshots`)

Turn on **Copy screenshots** in Settings on SkyBlock. Press your normal screenshot key
(default F2) and wait for **Copied** on the saved-picture line before pasting. The original
file link still works. Streamer mode copies exactly what was visible, including any visible names.
The mod never uploads the image, changes the file or copies pictures from `/sbu note`.

One background worker reads finished files. The newest key press takes priority over waiting
copies even if the saves finish out of order. A busy clipboard gets three more tries after
40, 80 and 120 ms. **Not copied** means the save succeeded but copying failed or was superseded.

Check **Screenshot clipboard** in `/sbu diagnostics` after using the key once. Until then
the hook reports unavailable because it hasn't fired yet. Windows uses the game's JNA and a 32-bit
bitmap. macOS uses the system AppleScript utility. Linux needs `/usr/bin/wl-copy` on Wayland
or `/usr/bin/xclip` with a local X display. No AWT is started. Missing support leaves vanilla
alone. The switch defaults to off.

### Your screenshots (`/sbu screenshots`)

Shows the game's `screenshots` folder, newest first, whether or not copying is on. Click **View** on
the saved-picture line, or type `/sbu screenshots last`, to open the newest one large. The arrow
keys and Newer or Older move on. Copy puts it on the clipboard, Delete asks once more, Folder opens it on
your computer.

**Edit** cuts the picture to an area or covers one, such as a name or your coins. A covered area is
filled with one solid colour, so nothing can be read back. Undo with the button or Ctrl+Z. **Save copy**
writes `<name>_edit.png` beside the original, which never changes. Pictures load on a background thread
and nothing is uploaded.

## Profile viewer (`everyday.profile`, `/sbu pv`)

Run `/sbu pv` or `/sbu profile` on SkyBlock. Left-click a tab in the local chest to see
what your client has learned. Only tabs with known data appear alongside Profiles.
Right-click leaves the page unchanged. Hover over an entry for its source and age. Back retraces your
choices. Close or Escape leaves the viewer. No server clicks, API requests or key are involved.
If the sheet is empty, open /skills, /wardrobe, /pets, /accessories or /equipment first.

Overview includes currencies, fairy souls, collection log fill and the value of known items.
Prices follow `prices.valuation`, including NPC values on restricted profiles. The wardrobe
estimate covers worn armor, so it substitutes for incomplete armor prices. The held item
already belongs to inventory. All known sacks contribute even though only the top 27 appear.
Skills combines Your Skills, tab and action bar readings with the current training rate.
The average needs Farming, Mining, Combat, Foraging, Fishing, Enchanting, Alchemy, Taming,
Carpentry and Hunting. Known fractional progress counts. Combat lists slayers and dungeon
classes. Items and pets show their own SkyBlock pictures, slayers and classes their usual icon and
profiles your own head. Gear shows armor, equipment, held item and active pet. Wardrobe shares a page with
accessories. Inventory keeps the hotbar at the bottom.

**Museum, Bestiary, Garden, Minions and Collections** have their tabs along the bottom. They show what those features saved for the profile
from menus and the tab list, read when you open the viewer: donations by category, maxed mobs by area with the kills left
of the closest ones, garden level, plots, visitors and crop milestones, unique crafts and the tiers still missing. Counts
cover the pages you have opened, and the entries say so. Another profile shows these pages as of the last time you opened
the viewer on it, with one line per entry.

**Collections** shows progress toward tiers. The **Collection log** on Overview tracks drops (`/sbu log`).
Open a category in `/collection` to see how many are maxed and hover for the eight closest next tiers.
The totals cover only saved readings. Undiscovered items without a goal are left out. Older readings and
individual pages count even before the category is known. Reopen the category to group them.
The remaining slots show the closest open collections across all categories, ranked by fraction of the
next goal reached, then name. Hover for the amount, how much is left and the first known reward.
A `~` marks counted or rounded amounts. The time on a group is its most recent menu reading.
Reopen the viewer to refresh from the last save. Turning off Collection progress leaves that save available.

Use `/sbu pv list` or select Profiles, then pick a profile. You can also type its name, for
example `/sbu pv alpha-Apple`. Two profiles of one name, such as those of two accounts in one co-op, are `Apple` for the
account you play and `Apple-other` for the other one. The current profile keeps a tracker sheet. Other profiles
retain overview, skills, combat and gear names in the hidden `everyday.profile.sheets`
setting. The viewer defaults on and `everyday.profile.profiles_kept` defaults to 12 (1–30).

### Net worth

Open the gold block in slot 8 of `/sbu pv` on the active profile. Profiles stays at slot 7.
The breakdown appears after a reading. Hover for the largest stacks, missing price count,
pricing method and age. The oldest contributing reading sets the category age. A warning
marks stale readings. Reopen missing menus to fill gaps. The optional card shows the total
and sellable portion. Nothing is uploaded or requested.

- Purse comes from the sidebar. Bank uses the tab balance, including the full co-op share.
  The ≈ sign reflects rounding of k, M and B balances.
- The newest sighting of each fingerprint counts once. For ties, worn armor, equipment and
  inventory precede wardrobe, accessories and pets in that order. The equipped wardrobe column is skipped, and the
  active pet only counts through the pets menu. Another order in the Pets menu (Sort) puts other pets on every page:
  the pets read before count until as many pages are read again. Rift snapshots leave armor and inventory alone.
- Sacks use known quantities and the oldest entry time. Ender Chest pages and
  backpacks count item by item once you have opened them (from the
  [storage preview](prices.md#backpack-and-ender-chest-previews-379), which keeps them), with your
  price choice and their own age. An item with its own id counts once, even before you reopen the
  page you took it from. Stacks without one can count twice until then. Donated museum value is
  separate by default, follows the museum's valuation and lacks per-item detail.
- **Count island chests** (`networth_chests`, on by default) uses [Island chests](prices.md#island-chests)
  while that feature is on. Each chest keeps its own age through warps and restarts. Co-op contents
  are shared like the bank. Guest chests never enter the total. Reopen older chests for copy details.
  Moved stacks without a fingerprint can count twice until you reopen both places. The first reading,
  even weeks later, and subsequent chest estimates update the milestone silently. Upgrade estimates
  refresh on close. Bare prices follow your price choice.
- **Count gear upgrades** (`networth_upgrades`, on by default) adds each copy's [estimated resale share](prices.md#estimated-value-parts-itemsvalue-462)
  to the bare price you chose. Hover a category for its upgrade subtotal. Missing upgrade prices
  and missing item prices are listed separately. Each missing price contributes zero.
  Cosmetics, pets, books and Bazaar goods get no upgrade premium. NPC valuation ignores upgrades.
- Soulbound and Co-op Soulbound lore lock the whole copy, including upgrades. Equipment names alone
  give a bare sellable estimate until Equipment and Stats shows the full piece. Worn armor uses
  its own upgrades. The wardrobe total can only fill an incomplete bare reading with upgrades on.
- Each saved copy keeps its last upgrade amount and missing part count. Prices that arrive while
  the item is in memory update the estimate. Reopen a page after a restart to refresh its upgrades.
  Older saves start bare and fill in on the next reading. That change, price updates and setting
  changes set the milestone baseline silently. With storage features off, the viewer reads
  Ender Chest, Backpack and Personal Vault menus directly.
- The Personal Vault counts as a place of its own. The quiver and the fishing, bait and potion bags count once you
  have opened them, essence from its balances, and the shards in your Hunting Box at what `/sbu` last valued it.
- Placed minions and their storage, the candy bag, toolkits and Rift inventory remain uncounted.

Search settings under `everyday.profile`. `networth` defaults on. `networth_price` defaults
to `auto` (normal valuation). `instant_sell` tries Bazaar sell, BIN then NPC. `sell_order`
uses Bazaar buy then BIN. `lowest_bin` prefers BIN over Bazaar sell. Ironman, Stranded,
Bingo, the NPC price choice and NPC valuation use NPC prices for individual items in every mode.
`networth_museum` and `networth_card` default off. `networth_soulbound` defaults on.
Turning it off preserves the split and removes bound value from the total.
`networth_top` defaults to 5 (1–10), `networth_stale_hours` to 72 (1–720).
`networth_step` defaults to 0 (off). See [widget values and the crossing trigger](customization.md#profile-viewer).
`profile.known_worth` keeps its original scope.

Pending live recordings include solo and co-op bank suffixes, worn wardrobe columns,
active pet lore, a borrowed museum item and an Ironman profile.

**Later: other players.** Pages consume version 1 of `ProfileSheet`. A future
`SheetSource.remote(name)` alongside `own(key)` could fetch a sheet another player explicitly
opted in to publish. Sharing would default off under [backend privacy rules](backend.md).
No Hypixel key is needed. There is no remote reader or uploader today.

Record Your Skills names and lore including max levels and Hunting, the Skills widget with
percentages, fractions and MAX, and join lines and modes on Ironman, Stranded and Bingo.
Check the ten skills against the latest in-game average.

## Client-thread costs (2026-12-21)

The [replay results](own-cost.md) cover all 43 Everyday features. The following work now depends
on what changed.

- Quick navigation prepares the visible buttons once per island and settings combination. Each
  menu still checks its type and title against live patterns. No menu or item stack is retained.
- Weather scans each immutable tab snapshot once. Two-read text memos skip repeated checks on
  tab and sidebar lines and player badges. Observation times and profile-icon recall still refresh
  when the same text returns. Spooky reuses its matcher until the catalogue pattern changes.
- Extra stats skips unchanged speed and vitals polls. Island changes force a fresh reading, and
  equipment, pet, stat and setting changes update independently. Active effects picks the first
  visible timer and the limited card rows in one pass.
- Rare drops keep the same history format. The [collection log](collection-log.md) shares empty
  slots across updates. Party range warnings discard expired cooldowns when adding a new warning.

## Text audit (2026-12-17)

The [source table](game-state.md#everyday-pattern-sources) identifies the reference reader
for each observed form. Additional accepted variants still need live recordings. The Hub
guide includes optional steps for messages without a reference.

- Effect timers accept hours in clock times and distinguish Regular and MAX repellent.
  A paged menu cannot clear timers for effects on other pages. A splash without a duration
  needs tab or menu evidence for a countdown.
- Chat filters recognise decimal heals, seasonal lobby arrivals, Bazaar progress, named
  fairies and Sky Mall notices. Personal dungeon deaths still pass through.
- Quiver counts include free Jax forging. Time Tower uses the hours in the activation line.
  The beacon recognises the no-power message and active stat marker.
- The XP reader assumes 100 XP per level when the tab shows only a progress numerator.
  A level without progress does not seed the bar.
- Auction prices include starting bids. Bits recognise the cookie-menu link after a rank
  bonus. Thaumaturgy finds the total in lore even if the breakdown item is renamed.

## Mayor and election

Pin the Mayor and election card in `/sbu hud` to keep it visible. Its place, shared with events and reminders, is at the scoreboard's foot. With `everyday.mayor.soon_minutes` (0, off) at 5 it
also comes up for five minutes after voting opens, during the final five minutes, for five minutes after the
result and within five minutes of Jerry's perk changes. Hold Left Alt for details, including
perk names, the minister's perk and the predicted special candidate and election year.
The switch is `everyday.mayor.enabled`.

The card ranks the top two by votes from Hypixel's public election data. Enable the Election
tab widget for more recent percentages. Each visible percentage replaces that candidate's
API estimate. Missing vote totals leave the lead unknown.
**2nd brings** is the one perk the runner-up would have as minister (the one with the star on the ballot). `EZPZ, stands again` means that the
leader has Long Term Investment, so his minister may stand in the next election with all perks. The row stays away while a special candidate
is first or second: then there is no minister. It also stays away while second place has the same number as the first or the third (the tab
list shows whole percent). Not shown: Diaz in second place with Long Term Investment among the perks would stand again too, which the wiki
lists as a bug ([mayors.md](game/guides/mayors.md)). Voting in year Y opens on Late
Summer 27 and ends on Late Spring 27 of Y+1. The special every eight years is a prediction
from the [calendar cycle](game/islands-events-mayors.md#4-mayors-ministers-elections); the card
names it as the game does, by the year the ballot closes (`Derpy Y537` opens in Year 536).

Jerry's timer runs without a Calendar visit. His borrowed perks change every six hours,
with four hours in the last step. Opening Calendar and Events can identify the borrowed
mayor for that step, also after a warp. The order is random, so the name clears at each rotation.

**A new mayor** is told on the login card ([Waiting for you](#waiting-for-you-everydaywaiting)). Jerry's six hour steps are not.

**Minister in the calendar** (`everyday.mayor.calendar`, on): Calendar and Events lists only the mayor's
perks, so the minister and their one perk follow under them in the same tooltip. The lines stay away while the
election data is unknown, from an older term or about another mayor, and if the game ever names the minister itself.

The core service checks the keyless v2 election endpoint every 20 minutes on SkyBlock
and at booth transitions. It keeps a disk copy and backs off on failure. At handover,
the outgoing mayor expires even offline. A stale response is checked again after one
minute until `lastUpdated` passes the boundary.

| Values | Meaning |
| --- | --- |
| `mayor.known`, `mayor.name`, `mayor.perks` | Confirmed officeholder and comma-separated perk names |
| `minister.name`, `minister.perk` | Empty when no minister is known |
| `mayor.jerry_mayor`, `mayor.jerry_seconds` | Borrowed mayor if seen and seconds to rotation or term end |
| `mayor.perk.<perk_id>.active` | Includes minister and identified Jerry perks. For example, `mayor.perk.mining_fiesta.active`. Check `mayor.known` before treating false as confirmed. Only `mythological_ritual` has no value while it is not known (no election data yet, or Jerry without a borrowed mayor), because the Diana helpers rest on a "no" |
| `election.open`, `election.seconds` | Voting status and seconds until the booth closes or reopens |
| `election.leader`, `election.leader_percent` | Leading candidate and percentage from 0 to 100 while known |
| `election.year`, `election.special_candidate` | Current or upcoming ballot year and predicted name, empty in regular years and in those that were Scorpius' (gone since 2026-12-07; his successor is not known) |

The perk values stay when the mayor panel is off: slayer prices, minion estimates, the carnival and Diana
features read them. The `pet.*` values stay in the same way without the pet panel.

Rules can listen for `mayor.changed` and `minister.changed` (fields `previous`, `name`),
`election.opened` and `election.closed` (`year`), `election.closing_soon` (`seconds`, five
minutes left) and `mayor.jerry_rotated` (zero-based `step`). Initial readings are silent.

```
/sbu widget add Mayor {mayor.name} | {mayor.perks}
/sbu rule add vote trigger election.closing_soon do sound ping
```

## Before Derpy (`everyday.derpy_ready`)

A mayor with **QUAD TAXES!!!** takes four times the taxes from the moment he takes office, and nobody knows the winner before.
So this goes by the candidate who leads the vote: one chat line, 24 hours before voting closes, such as
`If Derpy wins, AH and Bazaar taxes are 4x in 1d · 2 auctions still open · minions make double, so empty them first`.
A second line comes in the last hour, only while you still have auctions running. Both come once per election and
profile, also after a warp or restart. It stays silent when he is behind, when his perks do not include Quad Taxes,
when no votes are known, or on a profile that never opened the Auction House (Ironman, new players).

The auction count is what Manage Auctions showed when you last opened it, minus sales announced in chat. Without a
look there it is left out. The minion part needs his Turbo Minions perk.

| Setting | Default | Effect |
| --- | --- | --- |
| `hours` | 24 | How long before voting closes, 1 to 72 |
| `last_call` | on | The second line in the last hour |

The trigger `everyday.quad_taxes_soon` carries `mayor`, `seconds` and `auctions`.
**Not verified yet:** the Manage Auctions page and its `Ends in` lines (no recording), and whether an
auction that was already running pays the new tax. His perks are from our recording of 2026-12-17; the old AH CLOSED!!! is
gone from the game.

## Advent Calendar (`everyday.advent`)

In December, days of the Advent Calendar that you can open and took no gift from are tinted. Once a day a small line
says that a new day is ready. It only comes if you opened a gift this December, not on a day you already looked at
the calendar, and it stops after three days without a look. Settings: `mark` (on) and `reminder` (off).

The texts come from our recording of 2026-12-14. **Not verified yet:** when a new day unlocks (we assume midnight in
New York: on 14 and 17 December the last open day was that date). The first gift can still be taken on a later day. The second
and third need 2 and 5 gifts given to other players and 20k and 50k Skill Exp on that very day, and expire after it (recorded
2026-12-17). A day with one gift opened therefore counts as done, although the menu still says `Click to open!`. The calendar is per account while our
memory is per profile, so a reminder can come once on a second profile until you open the calendar there.

## Hidden Jerries (#332)

`everyday.jerry.enabled` defaults on across SkyBlock, including the Private Island. During
Jerrypocalypse, gathering or killing mobs can reveal a Hidden Jerry. The card below Mayor
counts down from the announcement, then shows Ready for two minutes. Pin it to see Waiting
when the mayor is unknown. A recent Golden replaces the session line for one minute.

A matching line overrides missing or stale mayor data, also after a warp, until another non-Jerry mayor is named.
Lines less than five seconds apart count once. A confirmed inactive perk hides the card and
silences alerts while detection continues. With no mayor information or live evidence, a saved
spawn less than 30 minutes old can still show the timer. Only an active perk or live find arms
notifications. Expiry while offline never produces a catch-up alert.

Each profile saves the spawn time, colour totals, shortest gap and learned duration. With
learning enabled, a gap of at least 60 seconds and at most 24 hours can shorten the current
estimate, even across restarts. Longer waits never increase it. Timing assumes wall-clock
seconds. We cannot check any minimum profile playtime requirement.

| Rule value | Meaning |
| --- | --- |
| `jerry.state` | `off`, `unknown`, `cooldown` or `ready` |
| `jerry.cooldown_left` | Seconds left, zero when ready, absent when off or unknown |
| `jerry.ready` | True in the ready state |
| `jerry.since_last`, `jerry.last_colour` | Seconds since the last find and its colour (green, blue, purple, golden), absent before the first |
| `jerry.cooldown`, `jerry.cooldown_learned` | Seconds in use and whether learning shortened them |
| `jerry.session`, `jerry.total`, `jerry.golden` | Session count, saved profile count and session Golden count |
| `jerry.per_hour` | Tracker rate rounded to one decimal |

Rules receive `jerry.found` with `colour`, `gap_seconds` (−1 for the first) and `session`,
`jerry.golden` with `session`, and `jerry.ready` once on expiry with `since_seconds`.

Under `everyday.jerry`, `cooldown_seconds` defaults to 360 (60–1800). `learn`, `hud`,
`ready_title` and `golden_alert` start on. `ready_sound`, `ready_chat` and `found_sound` start off.

### Not verified yet

During a Jerry term, use `/sbu record` while chopping logs for 20 minutes. Check

- Exact lines for each colour, alternate wording, duplicate announcements and any hover text.
- Actual cooldown, offline time, server switches and whether profiles share an account timer.
- Announcements across islands, especially the Private Island and Garden, and Golden rarity.

Separate work covers Jerry Box value
or profit, Season of Jerry and Jerry's Workshop timers.

### Jerry marker (`everyday.jerry_marker`)

On by default across islands. To avoid scanning mobs outside Jerry's term, the marker requests
reads only during Jerrypocalypse, for ten minutes after a find in chat, or while your Jerry
remains on the board. The chat fallback works with the timer off. It adds no alerts.

When no explicit owner line exists, MobReader reads the owner from the parsed name and compares
it to your full username ignoring case. A leading `a` is stripped only for the `Jerrya` ending.
The mob's name stays intact. The nearest four matching Jerries fit on the board.

Under `everyday.jerry_marker`, `enabled`, `outline`, `line`, `golden_beam` and `hud`
default on, `mark` ([marks](marks.md)) can add the name. Each body gets its colour outline and Golden gets a short column that walls hide. The line and label guide
you to your nearest Jerry. The card shows e.g. **Green Jerry** 12 m ahead left, plus up or
down at four blocks of height difference, positive Hits and a count of additional Jerries.
It uses compass words without a view angle. Turn on `others` for other players' outlines only.

`jerry.marker_armed` indicates active demand. With your Jerry in sight, read `jerry.visible`
(count), `jerry.nearest_colour` (lowercase), `jerry.nearest_distance` (metres to one decimal,
updated at half-metre steps), `jerry.nearest_direction` and `jerry.nearest_hits`.
`jerry.spotted` supplies `colour` and rounded `distance` once per new own ID. `jerry.killed`
supplies `colour` on its death. Both ignore Jerries present on the first scan after activation,
island or profile changes.

**Not verified yet** — Record all four tags with glyphs, especially Blue and Purple, and
check whether Hits falls on each hit. Confirm the paired `a…Jerrya` owner, compare your
`ownedByPlayer` flag with a lobby mate's, and check villager body, box and read range.

**Not done yet** — Marks stop at read range. The line follows scans and can trail fast movement
by a few ticks. No aiming, attacks, clicks, box pricing or profit tracking.

## Pause all trackers (`everyday.tracker_pause`)

One key (Controls, unbound) or `/sbu tracker pause` stops every tracker that counts time and gains, and the same again
goes on. The key answers with one line. The card "Trackers Paused" is off by default (`/sbu hud`). It survives a warp, not a restart of the game.
Lists of what you own or found (critters, Safari runs, collections) go on, also while hunting coins and shards stand still.

- **It stops:** coins, skill XP, my profit lists, slayer kills and profit, Zealots, Ghosts, Ender Nodes, Trevor's pelts, sack value, trees cut, powder, commissions, gemstones,
  wood, shards and other hunting loot, treasure chest loot, treasure fishing, Frozen Treasure, Diana loot, Hollows treasure chests, Beach Ball, Timite, pest profit, Rift Motes, and fishing profit with its costs. Neither the session, the day nor the total moves.
- **It does not stop** what is no gain per hour: kills since the last rare drop, collections, records, levels and goals,
  sea creature, Diana mob and trophy counts, and profit counted per run (Kuudra, corpses, Nucleus, fossils, dragon fights, experiments) or per trade (Bazaar).
- `/sbu pause` is something else: it switches the whole mod off for a while.
- For features: count gains with `Tracker.count`, state with `Tracker.add`. `count` returns false while paused, and the
  clock of a tracker that uses it stops too. Time starts again with the first gain after the pause.

## Your XP beside level costs (`everyday.level_cost`)

Under a menu line such as `50 Exp Levels` or `Starting cost: 350 XP Levels` stands "You have 84", green for enough and red
for too few. With too few a second line says what is missing: "Missing 5,185 XP · 1 Grand Bottle". The count needs your
Enchanting level (Your Skills or the tab list), because each level gives 5% more from a bottle. Titanic Bottles are named when
they cost less in total. Other bonuses are left out, so it can be one too many. A book's own `Apply Cost` gets no line, and the Rift neither, where the game shows time as the level.
The level comes from the experimental `PlayerPosition.experienceLevel()`. Not checked live.

## Bank interest (`everyday.bank_interest`)

Says when coins in the purse belong in the bank. One line in the hour before interest ("Interest in 58m · 6M in
your personal account adds 120k"), only if a deposit adds at least `min_gain` (10k), once per payout. The card comes up
for the last ten minutes; the details key shows it any time, with the next payout and what was earned on this profile.
Before the mod has seen the bank (tab list or menu), the line goes by the purse alone, from `min_purse` (1M).

- **When:** interest comes as a SkyBlock season begins, every 31 hours. The countdowns of the recordings of 2026-12-14
  and 2026-12-17 end there to the second, so no tab widget is needed. The expected amount is the tab list's own where it
  shows one.
- **How much:** each bracket of the balance at its rate, times the Museum bonus, read from "Information" in the bank. A
  co-op member's own account has the same brackets at a fifth of the size. The sum matches both projections of the
  recording to the coin. The list of transactions shows that the balance at the payout counts: a deposit made between two
  payouts earned in full, and interest already paid was not counted twice.
- Before the bank was opened once, the brackets of the Starter account count, which every account pays: "at least".
- Only brackets of 0.1% and more count as a reason to go. If the menu projects another payout than we do, that
  account stays silent until the menu agrees again.
- Balances come from the tab list's Bank line. Without it, a balance from the bank menu counts for one hour, not past a
  payout and not once a deposit or withdrawal was opened: co-op members, Auto-Slayer and dungeon chests move coins too.
  An unknown balance means silence. A co-op's projection needs both accounts.
- Works the same on Ironman and Bingo. A Stranded profile hears nothing before its bank was opened once.
- **In the bank:** "Deposit Coins" says what the purse would add and how much room is left at which rate. "Bank Account
  Upgrades" says what the next account adds at your balance and when it has paid for itself, Enchanted Gold Blocks at the
  Bazaar price (left out on Ironman).

**Coins lost on death** (`death`): a death takes 10% of the purse. One line when that is at least `min_loss` (500k), on
arrival somewhere dangerous, or anywhere at the moment the Cookie Buff ends. Then quiet until the purse was emptied, and
at most once a day, and not while a slayer boss is up, as the interest line. A player with fewer coins hears of it too while nearly everything they own (purse and bank) is in the
purse: from a loss of a twelfth of it on, 2,000 coins at least ("A death costs up to 6k of your purse · the bank is safe").
For them the Hub counts as dangerous, because of its Graveyard. That needs a known bank balance, `min_loss` at its default,
and a profile with a banker (not Stranded). Silent with a Cookie Buff, a Piggy Bank (inventory, or the Accessory Bag page you last opened),
Emerald Armor, a Phoenix above Epic or two pieces with Bank V; a Cracked Piggy Bank (95%) and single Bank pieces lower
the amount. Silent too in dungeons, Kuudra, the Rift, Glacite Mineshafts and the Safari, and while the Cookie Buff is unknown.

Coins per hour leaves bank transfers out: a deposit or withdrawal in chat is paired with the purse change of the
same size within five seconds, whichever comes first. Shortened amounts (`56.2M`) match within a tenth of their unit.
What you pay at the Bazaar (instant buy or buy order) and the Auction House is left out the same way, because those coins
turned into items, and a refunded order is no income. **Count what I buy** (`everyday.coin_tracker.purchases`, off) puts it
back in for flippers. The card says "Purse/h" and "Purse gain": it is no profit, drops you still hold are not in it.
[Slayer profit](combat-fishing.md#slayer-profit-338) and [Earnings](#earnings) count those at their selling price.
The Purse row of Earnings stays the plain purse change. The Auction House line is known from one item only.

Settings under `everyday.bank_interest.`: `remind` (on), `remind_minutes` (60), `min_gain`, `min_purse`, `death`, `min_loss`,
`menu_lines`. Values: `bank.interest_seconds`, `interest_expected`, `interest_last`, `interest_total`, `deposit`,
`deposit_gain`, `deposit_soon`, `death_loss`. Triggers: `bank.interest` (coins, account, away) for a payout,
`bank.interest_soon` (minutes, deposit, gain, personal) and `bank.death_risk` (loss, purse, cookie_ended).

**Not verified yet:** a transfer from start to end, the interest line in chat, the payout after a reminder, what a new solo profile's bank menu says, and the Phoenix' rarity name.

## Archfiend Dice (`everyday.dice_ledger`)

Counts every roll of both Archfiend Dice, the sixes and sevens, and the coins in and out, per profile,
for the session and all time. The card is hidden until you show it in `/sbu hud`; then it appears for a
while after a roll. Reset with `/sbu tracker reset everyday.dice_ledger`.

- **Out:** the roll, and the price of the dice when a 6 or 7 takes it. **In:** the payout of a 6, and the
  Archfiend Dye of a 7 at lowest BIN after the listing fee and claim tax.
- Roll cost and payout come from the lore of the dice in your inventory. Before it was seen, the amounts
  in `DiceTier` count: 666,666 and 6,666,666 a roll, 15M and 100M for a 6. The lore shows 666.7k and 6.7M.
- A missing dye price makes the result "at least", a missing dice price "at most", both "about".
- "A six pays for" is how many rolls one six pays for, after the lost dice. It is no chance or advice.

Values: `dice.rolls`, `sixes`, `sevens`, `coins_in`, `coins_out`, `net`, `net_text`, `total_rolls`,
`total_net`, `total_text`, `break_even`, and `normal` and `high` per dice. Trigger `dice.rolled`: dice
(`normal` or `high`), number, paid, earned, net, unpriced.

## Archfiend Helmet (`everyday.helmet_ledger`)

Counts what your High Class Archfiend Helmet doubled and deleted, item by item, per profile (#1504). The card is
hidden until you show it in `/sbu hud`; then it appears for a while after a doubled or deleted drop, with the coins
won and lost and the four items that moved the most coins.

- `period` picks this mayor's term (default), this session or all time. The all-time result stands
  below the other two. `/sbu tracker reset everyday.helmet_ledger` starts a new session.
- Prices are today's (NPC prices on Ironman, Stranded and Bingo), before tax and fees. An item nobody knows a price
  of says "No price" and is left out of the coins.
- The amount in the line is what dropped: `DOUBLED … x3` won three more, `DELETED … x3` lost three.
- A pet needs the color of its name for a price. A dye counts only when its broadcast names you.
- It counts from the version that brought it. A profile keeps up to 400 different items.

The Rare drops card keeps its own small session row, which only knows drops that have a drop line.
Values: `helmet_ledger.doubled`, `deleted`, `net` for the chosen time.

**Not verified live:** both lines are read by SBO and Feesh, not yet by us. Whether a pet's name keeps its color there is unknown.

## Frozen Treasure (#820, `everyday.frozen_treasure`)

On by default in Jerry's Workshop. Each announcement counts one treasure. The tracker
uses a quantity in the line if present, otherwise it measures the first matching inventory
gain within two seconds. A repeat of the same line within 300 ms counts once. A second
find of the same item replaces its pending measurement.

Sack finds stay marked unmeasured. Once the profile has a measurement for that item,
the tracker uses the average of its measured amounts for missed finds (marked ~).
Until then their amount and value are unknown. A matching pickup from another source
in those two seconds can affect the measurement.

### Treasure in the ice

In the Glacial Cave a box marks ice whose treasure you can see. Rare items get a gold box with their
name. Like SkyHanni's highlighter it goes by the invisible stand that carries nothing but the item on
its head. The difference: we check the line of sight from your eyes to the item on every read (five
times a second), past clear ice and glass only. A treasure behind stone or packed ice
is never marked, counted or named. Players' heads are skipped. `highlight` (on) and
`highlight_color` (`CC7AA2F7`, RGB or ARGB hex) change it. `frozen_treasure.in_sight` counts the marks.

### Settings

Under `everyday.frozen_treasure`, `hud` and `cave_only` default on. The card itself is hidden until you
show it in `/sbu hud`. It then waits for the first session find and hides after five minutes without a find or Compact
proc. When the sidebar area is unknown it can appear anywhere on the island.
The compact HUD shows two lines. Hold the HUD details key for the full list, ordered
by value and limited by `rows` (5 by default, 1–12).
`rare_items` is a comma-separated list, initially Einary's Red Hoodie. `rare_title`
enables a three-second pop-up notice and sound by default. `chat` defaults to `keep`.
`compact` shows the item and its session count and hides Compact procs. `hide` hides
both messages. All three modes count the same finds.

### Values and rules

Use `/sbu tracker reset everyday.frozen_treasure` to clear the session and keep profile
totals and learned averages. Under `frozen_treasure.` the values are

- `finds` this session, `finds_total` on this profile, `last_item` and `since_last` in seconds.
- `coins` for priced quantities and `coins_per_hour` after a minute of active time.
  Both follow profile valuation, including NPC prices on Ironman, Stranded and Bingo.
- `compact` procs and `ice` equivalent. Ice counts as 1, Packed Ice as 9, Enchanted Ice
  as 160 and Enchanted Packed Ice as 25,600. Each proc adds 160 ice and no coins.
- `unmeasured` counts missed measurements, including estimates. `unpriced` counts finds
  missing a price or a usable quantity. `cave` reports whether the area is Glacial Cave.
  The card also uses internal `show` and `breakdown` values.

Rules can listen for `frozen_treasure.found` (item, id, session, finds),
`frozen_treasure.measured` (item, amount), `frozen_treasure.compact` (session)
and `frozen_treasure.rare` (item, session). Session counts are per item for finds
and rare alerts, and across all procs for Compact. Item ids derived from names are
provisional until prices load.

### Not verified yet

Record several finds for the exact wording, article, amount, colours and any second
line, plus Compact on ice. Compare real quantities with inventory gains within two
seconds and with sacks enabled. Check the sidebar for Glacial Cave inside and at the
entrance, and that a box appears on treasure in clear ice and none on ice without. Confirm the live mode `winter` (still unconfirmed in the island dataset).

## Great Spook Primal Fears (everyday.great_spook)

During October's Great Spook, a Primal Fear summon, a Math Teacher or Public Speaking
prompt, or positive Fear in tab Stats starts tracking on any SkyBlock island. No calendar
download is required. The card hides after 15 minutes without activity. Session counts remain.

The Math Teacher answer appears after the question. Hover for a reminder to type it yourself.
The Public Speaking Demon gets a short hint. Both are display only (SAFE, on by default).
Nothing is typed, copied, clicked or sent. Unsupported expressions leave chat unchanged.

The timer starts at the summon and estimates `max(15, 360 − 3 × Fear)` seconds using live
Fear (SkyHanni TheGreatSpook.kt; the 15 seconds from the wiki page Primal Fear, 2026-12-28). Without the stat the timer uses the full
base and marks the time with "~". Add Fear to the tab Stats widget for exact timing. Changing
islands keeps the timer. Ready gives one two-second notice per spawn, never on initial load.

Under `everyday.great_spook`, `hud`, `math`, `speaking_hint` and `ready_notice` start on.
`sound` starts off with ping and bell available. Adjust `base_seconds` (60–900, default 360)
and `seconds_per_fear` (0–10, default 3) if measured timing differs.

Use [the values and triggers](customization.md#great-spook) for the card, participation,
Fear, countdown, readiness, session and profile summons, math count and last answer.
The three triggers fire on summon, ready and successful math evaluation.

### Not verified yet

Check the Fear glyph and line, both prompts, chat formatting, cooldown and island transfer
during October. Record other tasks verbatim. There is no event end time or chat suggestion.

## Spooky Festival chests (#754, `everyday.spooky`)

Enabled across SkyBlock by default. A Trick or Treat Chest or Party Chest announcement
plays a bell and shows a two-second title, even during a bonus festival. If you miss the
title behind a menu, the card below Hidden Jerry shows how long ago the chest appeared.
The 30-second highlight is a display choice. The actual chest lifetime is unknown.
Repeat lines for the same kind within two seconds count once. Counts track announcements,
not openings. Nothing changes chat or marks the world.

The sidebar countdown takes priority over the calendar. With neither source, a chest
keeps the card active for five minutes without an end estimate. The meter tracks the
elapsed part of an hour. After two chests, the average divides active session time by
chests. Average, points gained and the final score go on after a warp; the **Chest** highlight does not,
because that chest stands on the server you left. The candy rows disappear when the footer reading disappears. Points gained start
at the first reading and reset when points fall. The final score and rank stay visible
for five minutes and are saved as `last_candy` and `last_position` for a known profile.

**The next bracket and the night.** With candy in the footer the card leads with the points to the next bracket and the pace
that takes in the time left (`To Gold: 110 · 3/min`), then when the spooky mobs are out: they come from 7 pm to 7 am and
drop most of the candy. The night is counted from the SkyBlock clock and ends with the festival. The six brackets (100, 1,000,
1,500, 1,750, 2,000 and 5,000 points) are from the Minecraft Wiki only: compare them with the reward line of one festival.
We do not say which bracket still owes you its SkyBlock XP, since no text we know shows it.

Under `everyday.spooky`, `title`, `hud` and the `candy` rows start on, with bracket and night among them. Set `sound` to
`bell` (default), `ping`, `rare` or `off`. Set `window_seconds` from 5 to 120.
`party_only` starts off and limits only the title and sound.

| Rule value | Meaning |
| --- | --- |
| `spooky.active`, `spooky.seconds_left` | Festival detected and time remaining when known |
| `spooky.chest_up`, `spooky.since_chest`, `spooky.last_chest` | Highlight active, age in seconds and kind (`trick` or `party`). Age and kind require a chest |
| `spooky.chests`, `spooky.party_chests`, `spooky.chests_total` | Session count, Party subset and saved profile total |
| `spooky.candy_green`, `spooky.candy_purple`, `spooky.candy_points` | Current footer counts and score |
| `spooky.final_candy`, `spooky.final_position` | Score and rank for five minutes after the result |

`spooky.chest` sends rules `kind`, `session`, `total` (session until identified),
`seconds_since` (−1 for the first) and `seconds_left` (−1 if unknown).
`spooky.result` supplies `candy` and `position`. Both fire even with alerts muted.

### Not verified yet

Record a festival with the optional Hub playtest step. Check both chest lines, spacing,
trailing text, who receives them, chest location, object type, lifetime and whether two
can coexist. Capture the last minute and a bonus festival on the sidebar. Check the
footer layout, numbers above 999, any required tab widget and the centred result.
Start, active, end, cancel, Bat Piñata and Bat Firework announcements still need samples.
No patterns for those announcements are registered.

## Beach ball (`everyday.beach_ball`)

For the Year of the Seal. Nothing is read or shown until the game's BOUNCE BONANZA line says that a ball is up. From
then on the card counts the bounces towards 40, where a ball pays its full 20 Fishy Treats, and a ring on the ground
with the count shows where to stand. The ring turns green once you are on it. After the result the card shows
bounces and treats, the session, treats per ball and per hour, and leaves after 30 seconds.

**The count** is the game's own, from the action bar ("Bounces: 8"), as soon as it stands there; it stays right when the ball is lost in a
crowd. Until then, and for a ball without it, the bounces are counted from the flight.

**Whose ball.** The one that appeared within the last five seconds and is closest to you, at most 8 blocks away. Older
balls and those farther away belong to others. The ball in hand is then followed by its entity until the result line, a
warp, or three seconds without it.

**Where it lands.** Stands are read every four ticks. `BeachBallFlight` fits a curve through all reads since the last
bounce and takes the point where the ball is as low as at your bounces. With one bounce seen, the next flight needs two
reads instead of three. A jump does not lift the ring. The path of a giant ball is not guessed: it shows the time left of
its 60 seconds, and its bounces when the ball is found.

| Under `everyday.beach_ball` | Default | Effect |
| --- | --- | --- |
| `enabled` | On | Everything below |
| `landing` | On | The ring and the count beside it |
| `full_line` | On | One small line at 40 bounces |

Values start with `beach_ball.`: `up`, `giant`, `bounces`, `seconds_left`, `best` (saved per profile, own balls only),
`last_bounces`, `last_treats` (30 seconds), `balls`, `treats`, `treats_per_hour`, `worth` (this session), `treats_total`.
`worth` stays empty while Fishy Treats have no price. The `beach_ball.done` trigger gives `bounces`, `treats`, `giant`
and `session`.

### Not verified yet

The chat lines come from SkyHanni, the ball's skin from its data repository, the 40 bounces from the wiki. The giant ball got a
new skin by 2026-12-28; the old one still counts. Not seen live: the action bar while a giant ball is up, the landing spot, how the ball flies after a slanted hit, who gets the start line of a giant ball, and which islands
allow a ball (the feature works on all of them).

## Gifts (#812, `everyday.gifts`)

Give or open gifts anywhere in SkyBlock. The card shows the session while holding a gift
or for three minutes after gift activity. It stays hidden until there is a use, reward
or positive unique count. Open Generow to sync from any item in his menu.

A single White, Green, Red or Party Gift lost outside menus counts if you held that type
in the last two seconds. A single manual drop can look the same. Larger losses such as
stack drops, trades or stash moves never count. A disconnect refund or wrong-recipient
line reverses the newest use within two minutes. An inventory gain alone changes nothing.

Each reward line counts once within 500 ms, including gifts opened for you. Coins count
at face value. The card adds item worth and subtracts the cost of gifts used, using
the profile's prices (NPC on Ironman, Stranded and Bingo). Missing reward prices contribute
zero and show as unpriced. Missing gift prices also contribute zero, so net can be high.
Skill XP and extra North Stars are separate counts.

**Who already got one.** While you hold a White, Green or Red Gift, the name plate of every player you gifted has a
green tick. Names come from the `+1 Unique Gift given!` line and are saved per profile (the newest 3,000). Hypixel's own
sign over a player, green before your first gift and red after it, corrects the list, also for gifts from before the mod
was installed: it has to float over the same player for three reads and be the only tag there, and a green
one never undoes a gift given since the last warp. With `players` on `new` a
star marks everybody not on the list instead, Ironman and Bingo players left out. It is not the default, because
somebody you gifted before installing the mod would get a star too until their sign was read.

### Settings

| Under `everyday.gifts` | Default | Effect |
| --- | --- | --- |
| `enabled` | On | Track gifts across islands |
| `hud` | On | Show the card during gifting, once you show it in `/sbu hud` (hidden by default) |
| `held_only` | Off | Require a gift in hand for the card |
| `players` | `done` | Name plates while a gift is held: `done` ticks players you gifted, `new` stars the others, `off` |
| `unique_goal` | 600 | Choose 1 to 5000 players. The default comes from SkyHanni's 2023 counter |
| `rare_line` | On | One small line for Santa and Party rewards only |
| `goal_line` | On | One small line when a new unique gift reaches the goal |

### Values and rules

All values start with `gifts.`. Session values clear on profile change or tracker reset.

| Values | Meaning |
| --- | --- |
| `used`, `used_white`, `used_green`, `used_red`, `used_party` | Uses after refunds |
| `rewards`, `rewards_rare`, `rewards_sweet`, `rewards_santa` | All rewards and selected rarities. Santa includes Party |
| `coins`, `item_value`, `cost`, `net`, `unpriced` | Coins, item proceeds, gift cost, profit and lines missing a price |
| `used_total`, `net_total` | Saved profile totals once identified |
| `north_stars`, `xp` | Extra stars and summed skill XP |
| `unique`, `unique_goal`, `unique_left` | Profile count from Generow plus new unique lines, target and remaining players (minimum zero) |
| `last_reward`, `last_rarity`, `active` | Reward text, lower-case rarity and card visibility |

The `gifts.reward` trigger gives `rarity`, `kind`, `item` (key, unknown name or skill),
`amount`, `coins`, `partner` and `session`. The `gifts.used` trigger gives `type`, `session`
and `total`. The `gifts.unique` trigger gives `player`, `count` and `left`. Only a live
crossing fires `gifts.goal` with `count` and `goal`. Sync and profile load stay silent.

### Not verified yet

Use `/sbu record` with `/sbu playtest start events full`. Check which side receives
`gift with`, whether placing produces one held `ItemLost`, and the refund wording and
matching `ItemGained`. Capture stack amounts, North Star prefix and order, Party Gift
ID and PARTY TIER lines. Check Generow's title, slot, lore and this year's unverified
goal. Compare profiles to see whether unique progress is account-wide as SkyHanni assumes.
Check when the green and red ꤥ signs show and that no other tag sits on the same player.
Gift chat filtering and collection log credit are follow-ups. Frozen Treasure and
Reindrake tracking belong to separate features.

## Jerry's Workshop (#856, `everyday.winter`)

Event Timers reminds you before Late Winter 1. Its `event.jerrys_workshop.seconds` and
`.active` follow Late Winter 1–31 and all of real December: one opening, joined with every Late Winter that touches it, so nothing
counts down to an island that is open. December is counted in US Eastern, as the Advent Calendar is; its first and last hours
were never watched. On the island the tab countdown takes priority,
including bonus openings. Without it we use the calendar end during Late Winter except
in real December. Arriving inside the warning window stays quiet.

The card shows closing time in the last 30 minutes, the latest Reindrake summoner for
90 seconds and defense after your total damage becomes positive. A double counts twice.
A catch line up to five seconds before the spawn suppresses your duplicate title.
Set a key to return to island spawn with `/sbu key when 1 winter.reindrake_active do warp winter`.
The mod never warps on its own. Outside the island, `everyday.season_locked.enabled` adds
an opening countdown to seasonal lock messages at most once per name every 30 seconds.

**Settings** under `everyday.winter.` apply immediately. `hud`, `close_alert` and
`reindrake_alert` start on. `defense_card` (the scoreboard says the wave and the damage already),
`wave_alert`, `sound` and `reindrake_own` start off. Set `close_card_minutes` (0–120), `close_alert_minutes` (1–60, default 5)
and `reindrake_seconds` (15–600).

**Values** under `winter.` include `workshop_closes_in` in seconds when known,
`reindrake_active`, `reindrake_by`, `reindrake_double`, `reindrake_own` during the window,
and `reindrakes_seen` for the visit. Sidebar values are `wave`, `next_wave` (seconds,
zero for Soon), `magma_left`, `damage`, `cube_damage` and `event_start` (seconds).
Triggers are `winter.closing` (seconds), `winter.reindrake` (player, double, own)
and `winter.wave` (wave).

[Sources by line](game-state.md#jerrys-workshop) include SkyHanni and Feesh for
the tab and spawn, Skyblocker for the catch, and SkyHanni for defense and season locks.

**Not verified yet** — Record the exact tab value and whether it appears in December,
ranked and unranked spawns, catch versus WOAH order, all six defense lines and locks
on other islands.

**Not done yet** — Island open status, Yeti and Reindrake catch counters and Frozen
Treasure highlighting. Warp stays key-only. Refined Jyrre is timed in [Active effects](#active-effects-283). For the Baker reminder see
[New Year Cakes](#new-year-cakes-everydaycakes).

## Active pet

Enable the Pet widget in SkyBlock's tab settings for regular XP updates. Open `/pets` on the
page containing your active pet to fill in the held item. The card shows name, level, rarity,
progress, XP/h and time to the next level. Hold Left Alt for the item. Pin the card in
`/sbu hud` to keep it visible between changes.

### Widgets and rules

```
/sbu widget add {pet.name} {pet.level} | {pet.xp_percent}% | {pet.xp_per_hour:short} XP/h
/sbu rule add cap trigger pet.max_level do sound ping
```

The other values are `pet.item` (display name, empty for no item), `pet.rarity`, `pet.max` and
`pet.next_level_seconds`. Unknown fields stay absent. Percent runs from 0 to 100.
The first sighting, switches and dismissals fire `pet.changed` with the previous and current
names in `previous` and `name`. Dismissal gives an empty name. A level increase on the same
pet fires `pet.level_up` with `name`, `previous` and `level`. Reaching the cap also fires
`pet.max_level` and prints one local warning. Restoring or equipping a maxed pet stays quiet.

### Where the numbers come from

The newest changed Pet widget, summon, Autopet or despawn message, active Pets menu slot, or active pet in Loadouts slot 21
wins. Reopening Loadouts after a swap updates the pet card independently of the saved loadout icon. Partial readings keep details for the same name. A different name clears the old
fields. Missing widgets and pages without the active slot provide no update. The captured
text cannot reliably tell two pets with the same name apart.

`config/skyblockultimate/pets.json` stores the last snapshot per profile UUID, using the
profile name when the UUID is unavailable. Names can coincide across accounts. No reading
is saved without a profile. Rates start fresh after restoring, switching, losing XP or a
gap over three minutes. Two live XP samples are needed. The rate uses elapsed real time
and gains across level boundaries. ETA divides the remaining XP by that rate.

The server fraction takes precedence. For percent-only readings and skipped levels,
`features/everyday/src/main/resources/skyblockultimate/pet-xp.txt` holds the XP costs
from the [community pet data](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/constants/pets.json).
The first entry is common level 1 to 2. Rarity offsets are 0, 6, 11, 16 and 20 for
legendary and above. Bingo uses 0. Golden, Jade and Rose Dragons repeat the final
cost up to 200. Other pets cap at 100. Rounded tab numbers can affect estimates.

The December 14 menu replay covers a maxed Ghoul on tab and in the Pets menu. Keep the
[reader keys](game-state.md) pending a recording with XP gains, a level crossing,
an equipped item, Autopet, summon and despawn.

## Chat channel

**Chat** shows where your next message will go. A server reply updates it after a command
or a calm chat tab click with `appearance.chat.tab_sends` enabled. A tab does not repeat the
command sent last, so going from All to Chat sends `/chat a` once. Incoming party or guild
messages alone never change it. Hover or hold the HUD details key for the party count or
`/chat a to leave`.

Under `everyday.chat_channel`, `show` defaults to `typing`. The card appears while chat is open
and for 10 seconds after a destination, label or risk change. With no chat screen signal the
change reminder still works. Choose `not_all` to keep non-All destinations visible or
`always` to include All and an unknown-channel hint. A remembered destination like **Guild?**
needs confirmation. Only the channel is saved per profile. Private conversations never resume
from disk.

**Party · no party** means a departure notice or a zero count. **DM Alex · 0:30** turns into
a warning at 30 seconds and shows **expired** at zero until the server moves you or a matching
DM refreshes the estimate. Both directions restart the five minutes. Officer warnings default
on (`warn_officer`). Enable `title_on_risky` for one title per risk episode.

**Unverified on Hypixel.** Record switches including the co-op name, both forced returns to
All, ranked and unranked conversation openings and DMs, the already-selected reply, all party
departures and joins, and the Party tab header. Check whether sending a DM extends the timer
and whether relogging keeps the destination. See [patterns](game-state.md) and [rules](customization.md).

## Quiver

Enable `everyday.quiver.enabled` and hold a bow to see a line like **1,234 Flint Arrow**,
a meter out of 2,880 and, during shooting, **~6 min**. Set `everyday.quiver.show` to
`always`, `bow_in_inventory` or `bow_held` (default). Spirit and Crypt dungeon bows
do not qualify. Visibility only affects the card.

Slot 9 lore corrects estimates from chat. An unnamed refill goes to the selected type only
when known. Opening Quiver replaces counts for types visible on that page, preserving other
types. Selection and counts survive restarts per profile in `quivers.json`. Rates use
falling lore samples from the past minute and reset on refills and switches.

Rules can read `quiver.arrow_type`, `quiver.arrows`, `quiver.percent`, `quiver.arrows_per_minute`
and `quiver.minutes_left`. The last two are absent without a measured rate.
`everyday.quiver.warn_at` defaults to 200 arrows and `everyday.quiver.warn_minutes` to 5 minutes.
Set either to zero to disable it. Reaching either limit warns once until a refill clears the
limit. The end of a dungeon or Kuudra run repeats the reminder if still low. The `quiver.low` trigger
provides `type`, `arrows` and `minutes_left` (−1 if unknown). Server warnings can still fire
the rule once without a second title, even with both local limits off.

The arrows are counted with the feature off too: Kuudra's arrow check and the ready-made Arrows line of the scoreboard
ask for them. Then there is no card, no slot count, no warning and no `quiver.low`.

While a bow is held the last hotbar slot shows arrows as a stack of 64 at most. `everyday.quiver.slot` (on)
writes the whole quiver there, such as **1.9k**, in red from `warn_at` down.

## Accessory Power

Patch 0.26.1 (July 2026) renamed Magical Power to Accessory Power (AP). Ids and rule names keep `magical_power`
and `mp`, the search finds both words, and the menus are read in both.

Open Your Bags with `/bags` to read AP and the selected power from the Accessory Bag button.
At Maxwell in the Hub, Accessories Breakdown gives the total, the selected slot names the power
and the Stats Tuning button gives the point counts. Open Stats Tuning for the split by stat.
The card remembers each profile separately. It stays hidden until it knows AP. A missing line
keeps the last reading. A Redstone lock means zero. Dungeon AP is ignored.
The per-stat bonus and tuning templates are in [Tuning overview](prices.md#tuning-overview-587-itemstuning).

The card shows the power's stat multiplier and the gap to the next point (one per 10 AP).
A warning puts unused points first. A `~` on that count means an estimate from AP minus the
last split. Auto-assignment suspends estimates until you reopen Stats Tuning. A `~` on AP means
the reading is old. Open Your Bags to refresh it. Power selection chat updates the name immediately.
The Loadouts menu names the power in use as well. When a loadout brought another one, the split counts as old
until you reopen Stats Tuning.

Under `everyday.magical_power`, `stale_days` defaults to 7 (0 disables the age mark, maximum 60).
`unassigned_alert` enables a title and a soft bell once per profile per session. `tooltip` shows
accessory AP and potential recombination gain. Both switches start on. `slots` (off) writes the AP on each
accessory in the Accessory Bag and the auction menus. Hegemony doubles AP, and an Abicase adds half your Abiphone
contacts once you have opened the phone. Other items use their displayed rarity; Special and Very Special give none
since patch 0.27.3 and show nothing.

Values under `accessory.` include `magical_power`, `power`, `power_multiplier`, `mp_to_next_point`,
`read_age_hours`, `tuning_points`, `tuning` (largest allocations first), `tuning_stale`,
`tuning_unassigned` and `tuning_exact` (true for a menu count). Unknown counts stay absent.

Triggers are `accessory.magical_power_changed` (previous, current, delta), `accessory.power_changed`
(previous, name), `accessory.tuning_point_gained` (points gained, unassigned or −1 if unknown)
and `accessory.tuning_unassigned` (points, once per profile per session). The first reading of a profile
after a game start is the baseline for the first and third. A warp between two readings does not matter.

```
/sbu widget add {accessory.power} | {accessory.magical_power} AP
/sbu rule add tuning trigger accessory.tuning_point_gained do title "Tuning points gained: {points}"
```

**Needs a live capture.** Record Your Bags, Accessory Bag Thaumaturgy and Stats Tuning titles and lore.
Check which of the two names stands on the bag and breakdown, the Redstone lock, the selected
marker, tuning button and stat lines, both power chat messages, auto-assignment and whether
dungeon doubling appears in the menus. See [the pattern list](game-state.md#accessory-power).

The bag and Maxwell are read with the feature off too, for Power Stones, the profile and the scoreboard: the values and
triggers stay, the card, the alert, the tooltip line and the slot marks go.

[What to buy next: items.accessories](prices.md#accessory-helper-926-itemsaccessories)

## Bits

With `everyday.bits.enabled`, open the SkyBlock Menu, Community Shop or Booster Cookie menu
to check Bits Available. This is the pool you can still earn. One card (off by default, add it in `/sbu hud`) shows the
Cookie Buff's time, **Off** in amber without one, and **Bits left to earn ~4.8k · 12h of play**; the Bits on hand, which
the sidebar has too, wait for the details key. In the Bits shop an item says its coins per Bit after the Bazaar tax or the
auction fees (`shop_value`, on), and nothing on Ironman. Until 2026-12-28 half of this was `items.cookie_bits`: its card's place,
also in packs and shared layouts, went to this one (`CardMoves`), and whoever had turned one of the two off keeps that
part quiet (`SettingMoves.oneBitsCard`).
The tilde marks an estimate, including a restored balance. Opening a menu refreshes the exact
count. **12k · no Cookie active** means the buff is off. **0** means the pool is empty: nothing left to earn until
the next Booster Cookie. The alerts compare with the stored pool, so a world change or restart never
repeats them, and the drain warning comes at most once a day.

Hours are play time at your measured pace. The rate uses complete intervals between gains
in the last three hours, ignoring gaps over 40 minutes. It needs two gains and elapsed time.
Spending and jumps over 5,000 never count. The first sidebar reading sets a baseline.
The `everyday.bits` tracker saves balances, earnings, rank, cookie yield, reading time and buff
expiry by profile ID. A single cookie between menu readings teaches its yield after adding back
earnings. Compounded bonuses, multiple cookies and results outside 0.5–3 times the rank
estimate are excluded from learning.

Under `everyday.bits`, set `warn_at` from 0 to 20,000 (default 500, zero disables the low
warning). It resets above 150% of the limit. Empty resets on refill. The switches
`empty_alert`, `drain_alert`, `no_cookie_alert` and `cookie_tooltip` default on. The tooltip
projects the whole stack's pool change and extra buff days. The line for an empty pool ends in **[Bazaar]**, which
opens the Booster Cookie's page; the [Help key](#help-key) does the same. It is offered only while the Cookie Buff
runs, because `/bz` needs it. Simultaneous warnings share one
title and one sound. Drain and waiting warn once per profile per session.

`everyday.bits.cookie_ending` (on) says once a day and once an hour before the Cookie Buff ends, with the Bazaar's price
for a new one (left out on Ironman) and the Bits it brings. In a dungeon, in Kuudra or with a slayer boss up it waits
until you are done. Saved per profile, so a warp or restart never repeats it. The trigger is `bits.cookie_ending`
with `minutes_left`.

Rules can read `bits.available`, `bits.available_exact`, `bits.per_hour`, `bits.hours_left`,
`bits.per_cookie`, `bits.fame_rank` and `bits.earning`. Triggers include `bits.low` (available,
hours_left or −1), `bits.empty` (exact), `bits.drain_before_cookie` (hours_left, cookie_hours,
more than 24 hours of buff remaining at projected depletion), `bits.waiting_no_cookie`
(available) and `bits.pool_gained` (amount, source of cookie, fame_rank or menu).

With `everyday.bits.gain_line` on (default), a silent three-second line shows
**+250 Bits · ~4.6k left to earn**. It leaves out the balance until the pool is known.
Set `gain_min` to 0–5,000 (default 100, zero shows every gain). Three gains of 40 give one
line for 120. Spending and warps preserve the sum. Changing profile or disabling the feature
clears it. The empty-pool notice takes priority and clears the sum too.

Each gain fires `bits.gained` with `amount` and, when known, the remaining `available`,
even with the line off. Unknown buff time allows the line and trigger. Only a confirmed active
buff updates the pool, session earnings and rate. An expired buff silences gains.

**Not verified yet.** Record whether `Bits: 500 (+25)` appears before the balance changes,
how much the half-hour payout gives, and whether dungeon and Kuudra sidebars show Bits.
Only the balance counts. A payout hidden until the next warp baseline gets no announcement.

## Local time

Add **Local time** in `/sbu hud` to see your PC clock, on SkyBlock, in the lobby and in any other world.
Under `everyday.local_time`, choose `format` (24h by default or 12h) and turn on
`seconds` for seconds. The clock follows system time zone changes on its next tick.

`format` is the one choice for the whole mod (`ClockFormat` in `api.time`): reminders, to-do tasks, the Enchanted Clock,
screenshots and the line above earlier chat write times the same way, also while the clock itself is off. Two things do not
follow it: times in chat have their own setting, and event times in tooltips take the way of the PC's language.

## Event timers and long events (#1341)

`SkyblockEvent` holds the events that follow the clock. Since 2026-12-24 that includes **Harvest Feast**
(Early Autumn 1 to Late Autumn 31, or all year while Finnegan's Grand Feast is active) and the **Year of the
Seal, Witch and Pig** (years 534, 536 and 539, then every twelfth, all year). Their reminders start off. Values:
`event.harvest_feast.seconds`, `event.year_of_the_seal.active` and so on.

**Fishing Festival** is on the card, and reminded, only while somebody in office holds the perk: the first three days
of every month (one real hour, every 10 h 20 min) until the term ends. With Foxy's **Extra Event** the one extra Fishing
or Spooky Festival stands on Late Summer 22 to 24; the perk's text in Hypixel's election data says which of the two.
`event.fishing_festival.seconds` has no value while none is coming. Features ask `Election.window(event, now)`, not
`SkyblockEvent` alone: the Spooky card and the Shark and Spooky Bait warnings do. What Jerry borrows is left out, his
festival does not follow the calendar. The monthly date agrees with our recording of 2026-12-14; the extra event is from
the wiki, and neither start has been watched live. SkyHanni reads such events in the open calendar only, Skyblocker
and Skysoft get them from a server of their own.

**Dark Auction and the purse** (`AuctionEntry`, #1437): the door asks for 400,000 coins in the purse. With less, the event's
name says so from five minutes before the start, on the card and in the one reminder: `Dark Auction · bring 400k in 4m 10s`.
No extra alert, and nothing at all while it cannot be acted on: an unread purse, a bank that would not cover the rest
(in a co-op both accounts count), or a Bingo or Stranded profile, which cannot join. On those two the event has no reminder and no place on the card; its
values and triggers go on. The amount is from both wikis; nobody has recorded being turned away at the door.

**One line for the New Year.** The reminder names the errand, `New Year cake at the Baker in 1m`, and the cake counter leaves its own
line out for ten minutes. Its last call ten minutes before the end stays. On Stranded the event keeps its name.

An event that runs for hours (`isLong()`) leads the card only for the first `soon_minutes`; after that it
stands behind whatever starts within the hour, so the Hunt or the Feast never hides the next Dark Auction.

**Traveling Zoo pet** (`everyday.event_timers.zoo_pet`, on): Oringo's Legendary pets follow a fixed order of six.
The card and the reminder name the pet ("Zoo · Lion"), and the zoo's icon in Calendar and Events adds what he asks,
the total with the items at Bazaar prices, and the cheapest Legendary in the Auction House, green when that is
cheaper. On Ironman and similar profiles only his price shows. The month pages name the pet on the zoo's days.
Value: `event.traveling_zoo.pet`. The order comes from the wiki and agrees with SkyHanni; it was not checked at
Oringo's shop yet.

**Reminders are off until you choose** (Marc, 2026-12-28). `everyday.event_timers.remind` stays on as the switch for all of
them, and every event has its own, `everyday.event_timers.remind.<event>`, all off. The card comes up only around events you
picked. Off too: the Garden's contest notice (`garden.contest.remind`), the Baker (`everyday.cakes.reminder` and `last_call`), the
Advent Calendar (`everyday.advent.reminder`), Hoppity's shop (`items.chocolate_shop.yearly_line`), the Star Cult
(`mining.dailies.cult_remind_seconds` and `cult_hud_minutes`) and the mayor card around an election (`everyday.mayor.soon_minutes`).
The triggers `event.starting_soon`, `event.started`, `garden.contest_soon` and `mining.cult_soon` still fire for your own rules. Whoever had
already set up when or of what they are reminded keeps the reminders they had: `SettingMoves.reminders`, once per settings file.

**More reminder times** (`everyday.event_timers.remind_earlier`, empty): `30m 10m` reminds at both before every event that is
switched on, besides the usual reminder. An event can have its own: `30m; dark auction 10m 5m; zoo 1h`. Part of a name is
enough. Joining after a time has passed says nothing, a warp loses and repeats none. The `event.starting_soon` trigger still fires once, at the usual time.

Checked against [the events guide](game/guides/events-calendar.md), the wiki's Event page and
skyblockprogress.com/events; the other timers agreed. Not seen live yet: the calendar menu in Year 534.

## Time Tower (#301)

Open the Chocolate Factory with `/cf` on any SkyBlock island. Once the Time Tower's charge
count is known, one row below Bits shows the active countdown, a full warning, or the charge
count and next recharge. The reader finds the item by name, regardless of slot. The menu
corrects predictions. Activation spends a charge and starts an hour of production boost.
Expiry comes from chat or the countdown, whichever comes first.

The default capacity is three, with one charge every eight hours. The menu supplies the
capacity and remaining times. At capacity, recharging stops until a charge is used. The
profile's `time_tower` tracker label stores deadlines and accumulated time at capacity.
Returning after a restart catches up missed charges and counts each eight hours spent
full as a wasted charge. These numbers are estimates between visits.

Values share the prefix `everyday.time_tower_`. Only `known` is available before a reading.

| Suffix | Meaning |
| --- | --- |
| `known` | Whether this profile has a charge reading |
| `charges`, `max` | Available charges and capacity |
| `next_charge`, `full_in` | Seconds to the next charge and to capacity. At capacity the first clears and the second is zero. Missing timers stay unknown. |
| `active` | Seconds of boost remaining, zero when inactive |
| `state` | `active`, `full`, `ready` or `charging`, in that order of precedence |
| `wasted` | Wasted charges this session, including newly detected offline waste |

Triggers use the same prefix. `activated` gives charges left. `expired` fires only with
charges left. `charge` gives `charges` and `max` when a charge arrives while inactive.
`full` gives `charges` when full and repeats while inactive. The factory menu mutes local
charge and full alerts. An active boost silences all reminders.

Under `everyday.time_tower`, `hud`, `title` and `sound` default on, `chat` off.
`full_alert` and `expired_alert` default on and use the channels that are on. The sound is a soft bell.
`charge_alert` defaults off and shows a small line, or a chat line with `chat` on.
`full_repeat_minutes` defaults to 0, one reminder each time it fills, and accepts up to 240. Muting alerts leaves rule triggers available.

### Not verified yet

- Record the Chocolate Factory title, Time Tower name and level, slot stability, charges,
  next-charge lore and active and inactive status lines.
- Capture the exact activation and expiry chat lines.
- Check capacity, recharge interval and boost duration, including effects of upgrades,
  Rift bonuses or mayor perks.

## Island Beacon (#408)

Open your Beacon on the private island to start the countdown. While powered, it speeds up
nearby minions and boosts a chosen profile stat. The mod finds the power lore anywhere in the
menu and remembers the deadline for the co-op profile. The timer continues on other islands
and while offline. Open the menu again after a refill, including one made by a co-op member.
The stat selection menu can update the stat without changing the timer. Bingo stays quiet.

The Beacon row shows time and the optional stat while active, time alone when low, and
**Empty** when power runs out. A first reading can arrive before the profile ID. It stays
in memory until the ID arrives. This feature is SAFE and enabled by default. It reads menus
and sends nothing to the server.

### Values and rules

Under `everyday.beacon_`, only `known` is available before the first power reading.
`state` is `active`, `low` or `empty`. `seconds_left` reaches zero when empty and
`ends_at` (Unix seconds) then disappears. `read_ago` counts seconds since the last power
reading. `stat` and `tier` appear when known.

Rules can use `everyday.beacon_read` and `everyday.beacon_low` with `seconds_left` and
`stat` (blank if unknown), or `everyday.beacon_empty` with `seconds_since` (zero for an
explicit off reading). Muting local alerts leaves these triggers available.

### Settings

Under `everyday.beacon.`, all switches but `chat` default to on. `hud` controls the row and
`show_stat` controls the stat. `warn_hours` defaults to 6 (0–72, zero disables the low
threshold). `low_alert` and `empty_alert` each warn once per deadline, including expiry
detected on return. Small changes of up to 90 seconds preserve warning history.
`empty_remind` adds one small line (a chat line with `chat` on) per profile per game session when
joining with an empty Beacon. The low warning rings a soft bell. `title`, `sound` and `chat` control local channels. Beacon menus mute alerts.

### Not verified yet

Use `/sbu record` on your island with power and, if possible, after it empties. Open the
stat sub-menu too. Check the titles, power item name and lore, boosted stat line, tier
location and active marker. Check whether visits to other islands also report
`private_island`, whether expiry produces chat, and how many hours one Power Crystal adds.

No tab-list widget is known. Tab reads, refill quantities and prices, minion profit impact,
active-slot highlighting and chat-based expiry detection are outside this version.

The effect in use is green in the Profile Stat Upgrades menu.

## Weather (#478)

`everyday.weather` is SAFE and on by default. The Weather card sits below the event timers.
It reads the Weather or Weather Forecast tab widget first and uses the sidebar as a fallback.
The first reading on arrival or after a server change is silent. Current readings expire after
90 seconds without confirmation or when the timer runs out. A prediction never counts as an
observed start.

The card shows your island's weather, intensity if known and time left, then the next change.
Wanted weather is accented. The card is on the HUD by default (since #763) and appears for ten
seconds when you arrive somewhere with weather running (a clear sky with only a forecast is no news),
for any weather on your island, shortly before any starts there (`start_minutes`), and for a wanted start soon on
another island. Otherwise it stays away; alerts are still only for wanted types. Hold the details key for up to three upcoming entries and the nearest wanted
forecast elsewhere, within the four-row limit. Click with chat open to cycle through islands.
Pin the card to keep it visible. After 30 seconds without a reading on a previously seen
island, the idle pinned card suggests turning on the tab widget.

Forecast times use real time. The card marks the best available source and leaves unknown
forecasts blank.

- **tab** uses the game's next weather, countdown and any intensity, up to three entries.
- **rule** uses the [Spider's Den cycle](game/combat-slayers.md). An observed rain start or
  end anchors 40 minutes clear and 20 minutes wet. Initially we count an ordinary rain as
  the first of three. A thunderstorm fixes the third slot. A phase mismatch or timing error
  over 90 seconds corrects the anchor.
- **~** means **learned**. On other islands we need two exact starts of the same type.
  We add the median interval (5 minutes to 24 hours) to the last start and estimate length
  from complete windows. Arrival during weather only bounds its start. The Park has no
  forecast because players can buy rain from Vanessa.

While away, you keep forecasts and briefly retain fresh observations. If wanted weather is
active or due soon elsewhere, type `/warp` or a prefix like `/warp sp`. Enter fills the
suggested command locally. Press Enter again yourself to send it. An active destination
wins, then the soonest forecast. Another hint provider can answer first. Weather never
sends a command or message to the server.

### Values and rules

- `weather.known` says whether there is a fresh local reading. `weather.type` is the id,
  `weather.name` the display name and `weather.active` true unless clear. Optional values
  are `weather.intensity` and `weather.seconds_left`.
- `weather.next_type`, `weather.next_seconds`, `weather.next_intensity` and
  `weather.forecast_source` (`tab`, `rule` or `learned`) describe the local forecast.
  Unknown fields are absent.
- For selected and seen types, `weather.<type>.active` describes this island and
  `weather.<type>.seconds` gives the soonest start across islands, zero while known active.
  For example, watch `weather.thunderstorm.seconds` while fishing elsewhere.
- `weather.starting_soon`, `weather.started`, `weather.ending_soon` and `weather.ended`
  carry `type`, `name`, `island`, `intensity` (zero if unknown), `seconds` and `source`.
  Observations use `tab` or `sidebar`. Muting alerts or omitting a type keeps rules working.

### Settings

All keys start with `everyday.weather.`.

| Setting | Default | Effect |
| --- | --- | --- |
| `types` | `thunderstorm,tropical_rain,blizzard` | Comma-separated wanted ids. Can include `rain` and `clear`. |
| `start_alert`, `start_minutes` | off, 2 | Warn before a forecast start on any island (0–30 minutes). |
| `alert_learned` | off | Include learned starts in warnings. |
| `started_alert`, `title` | on, off | Local start line, or a small notice instead with `title`. |
| `end_alert`, `end_minutes` | off, 1 | Warn before local weather ends (0–10 minutes). |
| `ended_alert` | off | Line on an observed end. |
| `sound`, `chat` | off, off | Ping for upcoming and observed starts, optionally repeat lines in local chat. |
| `hud` | on | Show the Weather card. |
| `warp_hint`, `warp_minutes` | on, 5 | Offer a local chat edit for active or upcoming weather (0–30 minutes). |
| `learned` | empty, hidden | Shared across profiles. Saves changed forecasts, anchor and history at most once a minute, up to eight windows per type per island and twelve islands. |

### Not verified yet

Use `/sbu record` on Spider's Den through a rain start and end and on each possible fishing
island through a change. Capture the widget name, header, all lines, countdown, next entries
and sidebar. Check intensity notation (I–V, 1–5, or Light, Moderate, Heavy and Severe mapped
to 1–4), the islands for Thunderstorm, Tropical Rain and Blizzard, and the real Spider's Den
cycle. Compare two servers to check the assumption of island-wide timing. Server changes
clear the live reading and keep forecasts. The [pattern keys](game-state.md#weather-478)
are local until the domain catalogue supports live overrides.

Outside #478 are a full-screen report, EventTimers or SkyblockEvent integration, automatic
or one-click command sending, Park rain forecasts, fishing speed and sea creature chance
in the fishing card, Rain Slime and thunder spark helpers, and Thunder Bottle charge
(`fish-thunder-bottle`). Add a guided playtest step later in the domain resource.

## Auctions

**Bids** shows up to four bids with their top price and time left. It appears within ten
minutes of an end or for one minute after an outbid. Pin it to see longer bids. Green means
leading, red with the word **Outbid** means outbid and a dash means unknown. Open Your Bids to refresh deadlines.
Placing a bid, a leading status, a bidder marked You or a matching top and personal bid
establishes the lead. A named bidder alone leaves it uncertain.

In a run or slayer fight an outbid, a sale and a listing that ran out [wait](settings-search.md#news-that-can-wait) and come on
one card after it. What you collected or bid on again meanwhile is left out. The end of an auction you lead is always on time.

When someone outbids you, one chat line gives the increase, the new top bid and how it compares
with the current lowest BIN. Your Bids and both Auction View pages remember which copy you saw.
The line names the closest priced group, such as recombobulated copies, 5+ or 10 stars, or a pet's
rarity, skin and level group. Books, runes and potions use their kind and level, cakes their year.
One unusually high listing gives way to the usual price.

If the price misses an upgrade, the line can still say **under** a cheaper group. It skips **over**
and stays silent when two copies with the same name differ. Older saves and chat alone can still
match ordinary items by ID or name. A generic pet or book price never counts.

Leading close to the end shows a pop-up notice without a sound.
The sound changes to a warning under two minutes. Repeated messages for one item and bidder
within five seconds count once. Further changes during the title cooldown still update
the card and [rules](customization.md). Use Hypixel's original CLICK to return to the auction.

`marks` (on) tints auctions by their status line: in Manage Auctions green for sold or ended and red
for expired, in Your Bids also orange where you are outbid. Not seen in the game yet.

The `auctions` tracker saves bids by display name on each profile. Identically named auctions
can overlap. Entries leave the card at the estimated end and are removed ten minutes later.
A long countdown (`1d 3h`) shows whole hours or days only, so the real end is up to that much later: such a bid
carries a `~`, stays until the latest possible end, and its reminder says `ends within 1h 01m`. Open Your Bids
in the last day for the exact time.
Without a known end they age out after fourteen days. The leading reminder is saved with
the bid so reopening a menu won't repeat it. [Text patterns](game-state.md#auctions)
await live verification.

**Your own auctions.** Hypixel says when an auction sells, not when its time runs out. Manage Auctions is
remembered per profile with every listing on its own, also two of one name. When the time of one is up, a small
notice says so once, also at the next login, and `auction.listing_ended` fires. It never comes early: with a rough
countdown it waits for the latest end. A sale in chat takes the listing out. Hypixel's line has the button, so ours adds nothing to a sale unless you were in a fight. An auction you cancel stays known
until you open Manage Auctions again. The notice does not say unsold, since it may have sold while you were away.

**To collect** (`to_collect`, on). What is over and still waits at the Auction House stands on the card until you collect
it: "2 auctions · 12.4M". A sale in chat and a listing whose time ran out add to it, the "You collected" line takes one off.
Manage Auctions is the truth: every page you open replaces what was known of it. The coins are the prices before the 1% tax
for collecting, and are left out while one auction only ran out of time, as only the menu says whether it sold. No text is
known for taking an unsold item back, so opening that auction counts as done; Manage Auctions brings it back if it was not.
Saved per profile, forgotten after 14 days without a look. Bids you won are not counted. Values: `auctions.to_collect` and
`auctions.to_collect_coins`. In a co-op anybody can collect for all. There those you saw a day ago or more stand in a line of
their own, "Seen 2d ago" instead of "To collect", and `auctions.to_collect_seen_days` has the days since the last of them. Manage Auctions makes it sure again.

## Waiting for you (`everyday.waiting`)

One card for the first minute of a session, so that logging in is one look instead of several notices:

```
Waiting for you
Auctions      3 to collect · 12.4M
Forge             2 items ready
Composter              Empty
+2 more · /sbu today
```

- **When.** After at least 30 minutes away from this profile (`away_minutes`). A warp, a crash, Limbo or a look into the lobby
  are shorter, and somebody back from those still knows. It stands for 20 seconds on screen (`seconds`), goes on through a warp, and goes
  earlier when all of it is done. In a dungeon run, Kuudra, a slayer fight or on another player's island it waits. Its
  seconds stand still in a run or fight; on a visit they run out, unless the card was not on screen yet: then it comes after the visit.
  Never on the Alpha network, and never the first time on a profile.
- **Ready** (green): auctions to collect, Bazaar orders, Forge items, Croesus runs, a pet at Kat, shop upgrades, contest rewards, Boss
  Collection rewards, new mob types at Ike, Enchanted Clock boosts.
- **New mayor** (`everyday.mayor.news`, on): once per term and profile, who took office with the minister, and one row more: two things their perks are
  good for, or what ended when that is this player's and nothing new is. Under Jerry, perks he brings back for six hours do not count as ended. Only for what this player does: slayers, Combat, Mining, Farming, Fishing, dungeons, Hunting or the Forge in the last
  14 days (50 XP gains of a skill on one island, 10 in Fishing), and perks that matter to everybody. While none of it is known, the two biggest. Playing when it changes, or
  back within half an hour: one line, `New mayor · Cole + Paul · /sbu today`, after a run or fight, on one profile only. The first mayor a profile meets is
  no news, and neither is the old one under the new year's date, which the election data can show for a while.
  `/sbu today` always names the mayor with up to four uses, and what ended while it is news.
- **Idle:** free Forge slots, a Community Shop upgrade that can start, Kat without a pet, an empty Composter, full minions.
- **Open today:** Fetchur, bonus commissions, Experiments, the Puzzler and faction quests, only those done in the last 14 days. The
  last three count as open again 24 hours after the last time, whatever hour they reset at.
- At most three lines, the most valuable first, then "+2 more · /sbu today", which lists all. A new mayor behind them is told in one line. Nothing waits: no card.

**`/sbu today`** shows it at any time and hides it again, then also with what still runs ("Before you leave": the best Forge job
for a free slot, the next Forge item, when the Composter is empty, when the next minion is full). Put it on a key with
`/sbu key set 1 sbu today`. With the card switched off in the HUD editor it answers in chat.

With **Do what is offered** bound, the last line is the warp for the first row that has one, not while you are there already or in a place a
warp would end. It shows that key, and one press sends that one warp ([help key](#help-key)).

**One voice.** While the card waits or stands, these notices stay silent: Forge ready, shop upgrade done, Kat done, Bazaar orders
ready, Boss Collections, Enchanted Clock ready and auction over (`api.feature.SessionCard`). What the card does not tell in the end still
comes as a notice. If another warp interrupts that wait, only the kind of news follows the player on the same profile.
Returning in time lets the card tell it. Otherwise a notice shows the current row once when the card ends, even during
a visit. A row that is gone by then stays silent. After five minutes on another player's island new notices no longer
wait for the card. An absence whose card was never on screen counts at the next login. Their triggers fire as always.
With the feature or the card switched off they all speak as before.

**What it knows.** Other features' values, nothing of its own, so a feature that is off has no row. Unknown means no row. Times go on by the
clock while you are away; minions say `~`, since somebody may have emptied one, and only minions you opened in the last 30 days
(one day in a co-op) count, without a hopper and without an unread chest beside them. The free Forge slots need the Forges widget in the tab list
once. Kat counts as free from the moment you collect a pet until you open her menu again: no text says that she took one. Things given up are left out: the
Composter after a week, the Forge after two, shop upgrades after a month. Visitors are left out, as they are only known in the Garden.

## Copy chat (286)

Open chat and right-click visible message text to copy it locally, even outside SkyBlock.
Nothing goes to the server. Empty space and empty results leave the clipboard and click alone.

| Right-click with | Clipboard |
| --- | --- |
| No modifier | Whole plain message across all wraps |
| Shift | Whole message with legacy `§` formatting codes |
| Ctrl | Just the clicked wrapped line, plain |
| Alt | Plain message followed by distinct plain hover texts in order, separated by blank lines |

Shift takes priority over Ctrl, then Alt. Whole messages drop the trailing `  ×N` repeat count.
Plain messages and hover text skip separator lines of ten or more `-`, `▬` or `=` characters.
Alt includes text tooltips such as invites, click hints and stats sent as text. It uses the existing
capture limit of eight text entries of up to 4,000 characters each and skips native item and entity hovers.

In `/sbu settings`, `chat.copy.enabled` and `chat.copy.modifiers` default on. Turn modifiers off
to always copy the plain message. `chat.copy.confirm` defaults to `hint` (a ping). Choose `chat`
for a ping and a local label with the first 200 copied characters on hover, or `off` for silence.

**Live check pending.** The mapped 26.4 jar exposes `ChatComponent.captureClickableText` and
`GuiMessage.Line.parent()`. Verify that the captured line resolves to the right parent while
scrolling, with roomy spacing, Oxanium, chat scaling and merged repeats. Check Hypixel's
separator characters and Windows/macOS modifier delivery, especially layouts where the OS takes Alt.
The optional hook logs once if the first chat screen closes without an observed right click.
If hit testing fails, the client logs it once and leaves the click alone.

## Lines our filters hid

`/sbu chat hidden` lists what our filters and your rules kept out of the chat: each kind once, newest first, with the
feature that hid it, how often, and its last line. **[Show again]** (or `/sbu chat hidden show <kind>`) switches that
kind back on; the other kinds stay hidden. A feature that hides several kinds under one switch has **[Settings]** there.
The last 300 lines stay in memory only: they are never saved and are gone when the game closes. A filter names its kind
with `ChatFilter.Filter.named`.

## Chat words (`everyday.chat_words`)

Off by default. Switched on, it colours your own name in what others write and plays a short sound.
`/sbu words add carry` adds a word and `/sbu words edit` opens the list, where each word has its colour,
chats (all, or any of public, party, guild, co-op, private), sound and volume. `/sbu words remove` and `list` do the rest.
The sound can be one of the mod's alerts, a few game sounds or one of your own files (`/sbu sound`), and plays as you choose
it. Any other game sound goes by name: `/sbu words sound game:entity.cat.ambient carry`.

A word counts in the message only, never in a sender's name or rank, in server and NPC lines or in what you
write yourself. It is found as a whole word in any case ("ice" is not in "price") unless **Whole word** is off. Where
two words overlap, the longest one wins. After a sound the same word stays quiet for `cooldown` seconds
(10 by default) and is only coloured. One line makes one sound. A line that a filter hides makes none.
`{me}` in the list stands for the name of your account.

## Ask before I disconnect (`everyday.leave_confirm`)

In a dungeon or Kuudra run, or with your slayer boss up, the first click on Disconnect turns the button into a question
(`Leave the dungeon run?`) and only a second click leaves. The question goes away after six seconds, and the second half of a double-click
does not count, nor does a key held down. Everywhere else, and once the run is over, Disconnect works at once. On by default. The button and what it does stay the
game's: only Fabric's screen events are used, and on any error the first click leaves. The value `everyday.leave_stake` holds what
is at stake, taken from `player.fight`. Closing the window is not asked about. Its game test (`pause_menu`) has not run yet. The end of a run comes from the dungeon
run stats and Kuudra splits; with those switched off it still asks after the run.

## Who wrote this line

Every chat line of the mod starts with `[SBU]`. Point at that name with the chat open: it says which feature wrote the line. A click
opens the settings of that feature, where it can be changed or turned off. A line of your own rule names the rule, and a click opens
the rule editor. Answers to a command and other lines of the mod itself have nothing to open. Buttons and hover texts a feature puts
into its line work as before. The click runs `/sbu settings <feature>` on your own client: nothing goes to the server.

For developers: a feature gets this by itself, through its `Alerts`, `Links`, `HelpOffers` or `ModCommands`. In `platform` a line is
written with `OwnChat` (`mod(...)` for the mod itself) or `alerts().forFeature(id)`; `OwnChatTest` and `AlertSpeakerTest` stop
anything else. Not checked in the game yet (`chat` game test, `speaker`).

## Recent alerts (`/sbu recent`)

Also behind **Recent** beside **Changed** in the settings (in a small window: search the settings for `alerts`). `/sbu alerts` names
both this list and the price alerts; with more words after it, it is about prices as before.

What the mod told you this session, newest first, up to 120: the words, how long ago and which feature said it. A sound stands
there only when it came without words. Beside the chosen one are the feature's own switch and up to six of its settings, those
about alerts first, so an alert that should not have come is switched off without looking for it. Alerts of your own rules and of the
mod itself have no switch there. Kept until the game closes, never saved. The list is the editor all lists share; its game test
(`lists`) has a check for it, not run yet.

## What a click does (`chat.click_target`)

Open chat and point at clickable text: one line under its tooltip says what the click does, such as `Runs /warp hub`,
`Types /visit Lumen`, `Opens hypixel.net/threads/1` or `Copies 12 70 -4`. It is amber when the command gives something
away or speaks for you (`/coopadd`, `/trade`, a chat message; the same list that guards shared key codes). It is left out when
the tooltip already names the command or address, but never for a risky one. Long text is cut, a website's name never is.
On by default. Only the drawn tooltip changes: the click, the message and what is copied stay as sent. Item and player tooltips
are left alone. The hook is optional; without it the sender's tooltip shows. The `chat` game test draws one, not run yet.

## Chat history (#604, `chat.history`)

Open chat and scroll past the **Earlier chat** divider to see the previous session. The client
keeps colours, formatting, click actions and hovers. Tabs and folds still apply. Restoring lines
doesn't replay chat alerts. Saved messages keep their arrival time even when chat times are off.
History works on all servers and in singleplayer.
A warp keeps the chat as it is: earlier chat is added once per connection to a server, not on every island.

Under `chat.history.`, `enabled`, `save` and `divider` default on. The live `limit` defaults to
900 messages (100–900). The newest `saved` messages (300 by default, 0–5,000 up to the live
limit) are saved on disconnect, shutdown and every 30 seconds when chat changes. Set `keep_days`
to 0 for no expiry or 1–30 days (default 7). Leave `save_private` off to exclude recognized
From and To messages. Minecraft already writes chat lines to `logs/latest.log`. This feature
keeps a separate local copy with interactive formatting and sends nothing to the server.

Files live in `config/skyblockultimate/chat-history/`, one per Minecraft account and server
with a backup. Hypixel aliases share a file. Singleplayer worlds share one and Realms share
another. Each file is capped at 2 MiB across at most 16 scopes. Components over 32 KiB or
unreadable after an update display as plain text.

Press Ctrl+F in the open chat, or type `/sbu chat find <words>`, to search all of it, restored and
folded lines included. A line is found when it holds every word, in any order; `from:name` keeps the
lines of one player or NPC. The words found are coloured and underlined. While you search, the tab row
picks whose chat to look in (All, Public, Party, Guild, Private, NPC, System), by click or with Tab.

Click a line to go to it, or press Enter for the lowest one in view (scroll or use Up and Down). The whole
chat returns with that line in the middle, marked for four seconds. When your tab does not show it, the
chat moves to one that does, without sending `/chat`. Escape goes back to where you were. What you had
typed before returns, and a search is never sent. Under streamer mode the lines found stay covered, and
what is covered cannot be searched. Turn it off with `chat.history.search`.

`/sbu chat history` shows how many messages are saved, their size and how many the chat shows. Add `clear` to erase
the current file and backup without clearing live chat. A missing limit hook leaves vanilla's
100 messages. If the chat view is unavailable, persistence stops. Check diagnostics for Chat history.
Widgets can read `chat.history_limit` and `chat.history_restored`. The `chat.history_restored`
trigger reports `count` and the newest line's `age_minutes` once per restored block.

**Not verified yet**

- Ranked Hypixel DMs including `[YOUTUBE]` in both directions on 26.x.
- One restore across join, limbo, lobby switches, warps and configuration transfers (unit tested since
  2026-12-24; the client game test plays one island change).
- Item hovers after a full restart and no flash on the unfocused HUD.

## Command autocomplete (#325)

On SkyBlock, type a command and a space, then use vanilla chat suggestions and Tab to fill the
argument. Try `/bz ench dia` for Enchanted Diamond. Only you send the line. Autocomplete sends no
packets and registers no server commands. The one line it corrects is `/viewrecipe`: any case, spaces and the
item's name work, with or without a page number (`/viewrecipe enchanted diamond 2`). Server suggestions follow
local matches, with duplicates removed. Other commands, including `/sbu`, keep their usual behaviour.

| Command | Suggestions |
| --- | --- |
| `/warp`, `/travel` | Destinations and aliases with island and scroll hints. Open Fast Travel to teach the list about locks. Unlocked destinations move up and your current island moves down. Epic scrolls show the MVP+ requirement until seen unlocked. |
| `/bz`, `/bazaar` | Bazaar search names with short buy and sell prices. |
| `/gfs`, `/getfromsacks` | Items seen in sack deposits or storage menus, followed by possible Bazaar items. These are clues, not a live count. A trailing space offers 1, 64, 160 and 640. |
| `/viewstash` | `item` and `material`. The one with something in it comes first, with the amount from the last chat reminder. |
| `/viewrecipe`, `/recipe` | Search by name or ID to fill an uppercase item ID. The catalog can include items without recipes. |
| `/call` | Your contacts from the Abiphone menu and previous calls first, then every known contact, each filled in as the name that works (`ahone` for Captain Ahone). |
| `/msg`, `/w`, `/tell`, `/message`, `/boop`, `/boo`, `/visit`, `/pv`, `/invite`, `/trade`, `/duel`, `/ah` | Previous recipients and players seen in DMs, party, co-op, guild, officer chat and the island tab list. |
| `/p`, `/party`, `/g`, `/guild`, `/f`, `/friend` | Each command's own subcommands, and after one [the names that fit it](#names-that-fit-the-command). |
| `/pk`, `/pp`, `/pt` | Party members, for the [short party commands](#short-party-commands-everydayparty_commands). |
| `/joininstance`, `/joindungeon`, `/joinkuudra` | Every floor and Kuudra tier. Type `f7`, `m7`, `t5` or `infernal`, Tab fills in `master_catacombs_floor_seven`. |
| `/show`, `/showitem`, `/showoff` | `item`, `pet` and each piece of armor and equipment. |

Exact matches and full prefixes come first, followed by word starts in order, substrings and
letters in sequence. Frequent and recent choices break ties. Item and Bazaar data come from
Hypixel's keyless feeds. Warp names use the signed island data plus extra travel destinations.
Cached data refreshes without rejoining. If chat opens before the first index is ready, type
another character to see the refreshed list.

In `/sbu settings`, `chat.autocomplete.enabled` defaults on. Under `chat.autocomplete`, turn off
`fuzzy` for prefix matching, `tooltips` for plain suggestions, or `learn` to ignore saved usage and
stop writing it. Menu, chat and tab observations are session context. With a known profile ID,
local history in `config/skyblockultimate/completions.json` keeps up to 500 entries per command
per profile, including recipient names, never DM bodies. Weight halves weekly. Toggle `warps`,
`items`, `contacts` and `players` independently. All switches default on. `limit` defaults to 50
local results and accepts 10–200. If the optional hook fails, vanilla chat remains available.
Check the command suggestions hook in `/sbu status`.

### Names that fit the command

| After | Names |
| --- | --- |
| `/p kick`, `transfer`, `promote`, `demote` | Your party only, once it is known |
| `/p accept` | Whoever invited you comes first, the newest at the top |
| `/p invite`, or `/p` and a letter | Everyone but your party |
| `/f remove`, `best`, `nickname` | Your friends |
| `/f accept`, `deny` | Players who asked |
| `/f add` | Everyone but your friends |
| `/g kick`, `promote`, `demote`, `setrank`, `transfer`, `member`, `mute`, `unmute` | Your guild. Mutes also offer `everyone` |
| `/g invite` | Everyone but your guild |

The party comes from the [party roster](#party-roster-565-everydayparty) and invites from [party
invites](#party-invites-everydayparty_invite). Friends are learned from `/f list`, page by page, and from chat
when you add or remove one. Guild members are learned from `/g list`. We never send these commands. While nothing is
known, all names seen so far are offered. Friend and guild names are stored in `completions.json` with
`learn` on, a player who left your guild stays until the file is deleted, and requests are kept until the game closes.

RNG meter commands have no suggestions: their list of ids is only in another mod's own web service. The Catacombs
entrance is missing for the same reason: no mod we read names its id.

For `/viewstash`, stash reminders are read even when they are not folded, and the reading survives a
warp. An overflow notice has no total, so it shows `something waiting`. Opening the stash menu or
sending `/pickupstash` clears the amounts until the next reminder. The `items` switch covers this row.

**Live check pending.** Record Hypixel's command tree, any red arguments and server suggestions
to merge. Check names versus IDs, spaces and amount placement for `/bz` and `/gfs`, IDs for
`/viewrecipe` and name spelling for `/call`. Capture sack menu titles and stored counts, and tab player
levels and ranks.
Check `/f list` and `/g list` teach the names, and which of the subcommands Hypixel already suggests by itself.
For `/viewstash`, check both words and that opening the stash
clears the amount (menu title `View Stash`).
Verify that Fabric's `ClientSendMessageEvents.COMMAND` observes typed commands on 26.4.

## Calculator (#383)

Type `=2.5m/4` in SkyBlock chat to see `= 625,000 (625k) · Enter fills it in` above the input.
Press Enter once to put `625000` in the box. You can edit it or cancel. A second Enter
uses normal chat behavior. The calculator never sends a message or command.

On a recognized number sign, type the expression directly on the first line. For example,
`3s+12` previews 204 below the sign. Enter fills the line locally and you still close the
sign yourself. Tab keeps its existing price suggestions. A caret row and a numeric prompt
are both required. Search, query and name prompts rule the sign out. A plain amount stays quiet.
If the box refuses a result, the hint adds `· too long` and vanilla handles the key.

### What it understands

- Use `k`, `m`, `b` and `t` for thousands through trillions, `s` for stacks of 64 and
  `e` for groups of 160, the base cost of many enchanted items. Use one suffix per number.
  Case does not matter. `2e` gives 320, while `2e+3` is scientific notation for 2,000.
- Write `.5`, `1,250,000` or `1_250_000`. Commas group three digits and underscores go between digits.
  Use `+`, `-`, `*`, `x`, `×`, `/`, `÷`, powers and parentheses. `2(3+4)` gives 14,
  `-2^2` gives −4 and `2^3^2` gives 512.
- `50%` is 0.5. Try `5m - 10%` for 4,500,000 or `15% of 2m` for 300,000.
  `ans*2` doubles the last applied answer, even across chat and signs.
- `purse` is the coins in your purse, so `purse/2` on a bid sign works. `sqrt`, `floor`, `ceil`, `round`,
  `abs`, `log`, `ln`, `sin`, `cos` and `tan` (degrees) take brackets: `sqrt(16)`.
- `/sbu calc 2.5m / 4` answers in chat, sends nothing and can sit on a command key.
- `/gfs enchanted coal 3*64` offers `/gfs enchanted coal 192` on Enter. A second Enter sends it. This works for
  `/gfs` and `/getfromsacks` only, rounds as on signs and leaves a line with a plain number alone.
- Expressions allow 256 characters and 32 nested groups. Warnings give a reason and a
  zero-based position in the expression, excluding the chat prefix. A warning offers no edit.

### Settings

`everyday.calculator.enabled` defaults to on in SkyBlock. The following settings use
the same `everyday.calculator.` prefix and take effect on the next edit.

| Setting | Default | Effect |
| --- | --- | --- |
| `chat` | on | Show chat hints. Slash commands are excluded. |
| `chat_prefix` | `=` | One to three characters. Other lengths fall back to `=`. |
| `chat_auto` | off | Also show valid math with a digit and an operator or suffix. Ignore errors in ordinary chat. |
| `chat_replace` | `result` | Insert the plain result, the full `equation` with grouped digits, or choose `off` for preview only. |
| `signs` | on | Offer edits on number signs. |
| `sign_round` | `down` | Round the inserted amount `down`, to `nearest` or `up`. Results outside 0 through 999,999,999,999,999 have no edit. |
| `commands` | on | Work out the amount at the end of `/gfs` and `/getfromsacks`. |
| `short_form` | on | Add a compact figure for magnitudes of at least 10,000. |

### Values and rules

`calculator.last` holds the numeric answer before display or sign rounding.
`calculator.last_text` holds the equation, for example `2.5m/4 = 625,000`.
Both clear on deactivation. The `calculator.applied` trigger carries `where` (`chat`,
`sign` or `command`), `expression` as typed without the prefix, and numeric `result`. Previews alone
do not update these. The feature infers acceptance when the next matching field text
equals the offered edit, so pasting that exact text can also count.

### For add-on authors: TextInputs

Own the subscription returned by `TextInputs.add(owner, provider)`. The experimental
service asks providers on the client thread in registration order until one returns a hint.
Chat has an empty list and line −1. Signs include four lines and the focused index.
Return a plain label of 1–80 characters, a theme tone and optionally a single-line local
replacement of 1–256 characters. The platform caches unchanged input. A failing provider
is reported and skipped. A broken screen hook logs once and disables hints for that editor
kind for the session.

### Not verified yet

Record lines 2–4 on a Bazaar buy-order amount sign, sell-offer price sign, Auction Create
price sign, auction bid sign, Get from Sacks or super-craft amount sign, and Auction House
search sign. Check all three [sign patterns](game-state.md#calculator-signs-383) and whether
each numeric sign already accepts `k` or `m`. Verify that Enter fills the sign without moving
or closing it, that 15 digits fit, and that Enter on a chat expression replaces without
sending. Check placement against the chat sheet and other mods' chat interfaces.

Outside this release are a hint health line in `/sbu status`, argument math in commands other
than `/gfs`, automatic edits on sign close, item prices, named
memories, a history list and a HUD widget.

## Active effects (#283)

Enable the hidden **Active effects** card below Bits in the HUD editor. It stays quiet in the
Rift and dungeons. Elsewhere it appears for a missing or low God Potion, an incomplete list,
a visible timer within ten minutes or an earlier configured warning. A healthy God Potion
with over a day left and no upcoming expiry leaves the screen clear.

The God Potion stands for its bundled effects. `/effects` lists them one by one with the
same time left, so four or more with one time are read as the God Potion. Mixins such as Hot Chocolate pause while
it is off. Other timers, including Pest Repellent and unfamiliar names, run independently.
The Cookie Buff stays with [Bits](#bits). Open `/effects` for exact times; the footer's whole days never replace a counted time that fits them. Only an unfiltered,
unpaged menu replaces the list. The footer count prompts you to open it if entries are missing. Without a God Potion the footer has another line ("You have 7 active effects. …"); the effects under it are read too.
Timed drinks set deadlines, and mixin drinks extend them. Untimed lines wait for a reading
instead of guessing a duration. Tab estimates yield to menu or chat for 60 seconds and
cannot cut a menu timer by more than a minute below an hour or an hour above it.
Absolute deadlines and warning history are saved in the profile tracker.

Consuming Moby-Duck: Collector's Edition starts a 60-minute timer. The game's “expires in”
lines correct it and “has expired” ends it. Because it can run long, the card shows `soon`
for up to five minutes past the estimate and `effects.next_seconds_left` reads 1 while waiting.
A Refined Bottle of Jyrre starts a 60-minute timer named `Refined Jyrre`, and another bottle starts it again. It is
not known whether `/effects` lists it, so a menu without it does not end the timer.
The `Salts` tab widget supplies the full list of active salts. Salt expiry chat ends the exact
name or a longer name starting with those words (Lushlilac matches Lushlilac Bonbon).
If no warning fired, expiry gives a fallback title. Both use the same `other` timer switches.

| Value | Meaning |
| --- | --- |
| `effects.count` | Active non-God timers, including hidden running mixins |
| `effects.god_seconds_left` | God Potion seconds, zero when off |
| `effects.next_name`, `effects.next_seconds_left` | Soonest visible timer including God Potion, empty and zero if none |
| `effects.state` | `idle` while unknown or suppressed, then in priority order `incomplete`, `expiring`, `god_off`, `ok` |

Rules receive `effects.expiring` with `name`, `seconds_left` and `group` (`god`, `mixin`, `other`)
once on reaching or crossing the threshold. `effects.ended` carries `name` and `group` on
expiry or removal. `effects.god_ended` also fires for God Potion, without fields.
Its local end alert is a fallback if the countdown warning never fired.

Settings under `everyday.effects`:

| Setting | Default and behavior |
| --- | --- |
| `warn_seconds` | 60, range 10 to 1800 |
| `title`, `sound`, `chat` | Two-second title and one soft bell on, local chat off |
| `god_warn` | On, including the God off row |
| `warn_mixins`, `warn_other` | Both on, independent of visibility and rule triggers |
| `show_mixins`, `show_other` | Mixins hidden, other timers shown |
| `max_rows` | 3, range 1 to 8, soonest first below God Potion |

### Not verified yet

- Record the Salts widget, salt expiry names and offline time. Saved deadlines keep running
  offline until the widget corrects them.
- Time the Moby-Duck consumption, countdown and expiry lines. Check whether the buff
  appears in Active Effects, the footer count or `/effects` and under what name.
- Record the `/effects` title, filters, page controls and remaining-time lore.
- Capture Active Effects widget and footer wording, non-God count and rounding at different durations.
- Capture God Potion, drink, buff, clear and expiry chat, including tiers and the TAB hint.
- Confirm bundled names, mixin names, stacking and whether mixins pause with God Potion off.
- Check offline countdowns, especially mixins. Assume wall time for running timers including
  God Potion. Cookie is assumed to continue too and remains independently tracked.

## Item ability cooldowns (308)

Add **Item ability cooldowns** in the HUD editor. The card sits below Active effects on any
SkyBlock island. Soonest comes first. Each meter fills as time passes, warns for the last
three seconds and shows Ready for one second. Extra rows count toward `+N more`. The card
updates every two ticks until the last row clears, then stops scheduling work.

The action bar confirms mana uses. We match the ability name to the held item's lore, keeping
each ability's costs and cooldown together. No known duration means no estimated timer.
The Gyrokinetic Wand's Gravity Storm has no mana line any more, so its sound starts the timer while the wand is held;
another player's pull nearby at that moment starts it too.
Plain right-clicks can start a no-mana ability with a lore cooldown. Soulflow is separate.
Chat about cooldowns or depleted charges replaces the remaining time and can recover a
missed use. We prefer a single active timer for the held item, then a unique eligible lore
block. Ambiguous messages are skipped. Repeated clicks cannot restart a running timer.

We assume lore includes visible reductions. A server correction with a known start or a
confirmed repeat in the final half-second can reveal a different duration. We learn differences
greater than 10% from lore. An earlier repeat is ignored as potential spam, and a late reuse
cannot distinguish cooldown from time spent waiting. Dungeon observations use separate
`dungeon/` names so Mage reductions do not replace outside lore. As the Mage of a dungeon run the
timer starts shorter at once: 25 % plus half your class level, with the level part doubled for the only
Mage (`dungeon.team_mage_reduction`, needs the Teammates feature). Wither Impact, Wither Shield, Speed Boost and Soulcry keep
their time. The server's own message still corrects it. We do not calculate Atomsplit reductions up front. Switching profiles clears timers and learned lengths.
Leaving SkyBlock drops running timers.

**Chicken Head.** `You laid an egg!` starts an `Egg` row of five seconds (the hat's lore) with
item `CHICKEN_HEAD`, the same values and the same triggers. It counts only while the head is
worn (`skyblock.armor_helmet`). Until the helmet has been read, for a moment after joining, the
line starts and hides nothing. Every egg line is proof of a new egg, so one that comes early
starts the timer over. A warp starts nothing and drops a running egg timer.
Five seconds is above `min_seconds` (1), so the row shows, and below `alert_min_seconds` (10), so
title and sound skip eggs even when they are on: an alert every five seconds is noise. Lower
`alert_min_seconds` to 5 to hear them, or use a rule on `cooldowns.ready`, which always fires.

Rules read `cooldowns.active` (Long count), `cooldowns.next_name` (String, empty when idle)
and `cooldowns.next_seconds_left` (Double, zero when idle). `cooldowns.state` is the immutable
`api.item.AbilityCooldowns.COOLDOWNS` snapshot, updated on start, correction and expiry.
`forItem(id)` returns the soonest entry with ability, item ID, start and ready times in
milliseconds. `cooldowns.used` carries `ability`, `item`, `seconds` and `cooldowns.ready`
carries `ability`, `item`. Display limits do not filter these, and they go on with the card off while
[Cooldowns on slots](prices.md#ability-cooldowns-on-slots-365) is on. The optional mining row reads
`mining.ability` and `mining.ability_left` and measures progress from the first observed
remaining time. Mining owns its alerts. It contributes no item values or triggers.

| Setting under `everyday.cooldowns` | Default | Effect |
| --- | --- | --- |
| `enabled` | true | Show the card and the ready alerts |
| `title` | false | One-second ready title |
| `sound` | false | Ready ping |
| `alert_min_seconds` | 10 | Minimum total duration for title and sound (0–600) |
| `min_seconds` | 1 | Minimum total duration to show (0–60) |
| `max_rows` | 5 | Visible rows (1–10) |
| `include_pickaxe` | true | Include the mining timer when available |
| `click_detection` | true | Estimate no-mana uses from clicks |
| `hide_egg_chat` | false | Hide `You laid an egg!` while the Chicken Head is worn |
| `learned` | empty | Hidden `name=seconds;...` observations |

### Unverified

- Record whether the 2026 mana expenditure is a separate segment with `Mana`, the glyph or both.
- Check `Ability:` and `Item Ability:`, leading symbols, activation spacing, decimal seconds
  and whether lore already reflects reductions inside and outside Dungeons.
- Verify seconds, punctuation and item coverage for `This ability is on cooldown for 4s.`
  and `No more charges, next one in 1.5s!`.
- Identify no-mana items and test refused clicks, which can still start a speculative timer.
- Check whether `HELD_ITEM` updates before the mana segment after a hotbar swap.
- Check that a second egg is possible exactly five seconds after the first.
- Follow up separately on Ragnarok casting and cancellation phases.

[Ability cooldowns on slots](prices.md#ability-cooldowns-on-slots-365) uses the same timers for item bars, menu text, tooltips and held values.

## Chat filter (#339)

Open `/sbu settings chat` and expand **Chat filter**. The first option is
`everyday.chat_filter.preset`. It defaults to `off`. Choose `quiet` to add the ten categories
marked below without changing any individual switches. Choose `off` again to return to your
own selection. Each ID below is a toggle under `everyday.chat_filter.`, off by default.
Existing settings carry over. Changes apply to the next line.

| ID | Hidden lines | Island | Quiet |
| --- | --- | --- | --- |
| `warping` | Warping and server transfers | Any | Yes |
| `profile` | Profile name, ID and welcome | Any | Yes |
| `ability_damage` | Ability hit totals | Any | No |
| `cooldowns` | Cooldowns and blocks in the way | Any | No |
| `lobby_joins` | Players joining a lobby | Any | Yes |
| `logins` | Friend and guild joins and leaves | Any | No |
| `kill_combo` | Kill combos and expiry, including comma- or dot-grouped counts as in ability folding | Any | Yes |
| `transactions` | Bank, Bazaar and auction progress ending in `...` | Any | Yes |
| `autopet` | Autopet swaps, including the view-rule link | Any | No |
| `heals` | Self heals and incoming heals | Any | No |
| `teleport_pads` | Pad transfers and missing destinations | Any | Yes |
| `show_off` | Public `/show` item and pet lines | Any | No |
| `slayer_quests` | Quest started and complete, boss slain, level and mini-boss credit lines | Any | No |
| `order_setup` | Bazaar orders set up or cancelled, the auction pickup hint | Any | No |
| `gifts` | Gift rewards, North Stars, unique gifts, refunds and gifts meant for someone else | Any | No |
| `npc_tips` | Jacob’s contest and accessory lines, Feast Chef Ted’s thanks | Any | No |
| `blocked_actions` | Slow down, please wait, not in combat, not salvageable, no Pests | Any | No |
| `snow_cannon` | Who mounted a Snow Cannon | Any | No |
| `pickaxe_ability` | Pickaxe ability used, expired and available | Any | No |
| `small_notices` | 0 coin interest, bait catches, Blessing drops, removed Power Orbs | Any | No |
| `burrows` | Dug Griffin Burrows, finished chains, coins and Griffin Feathers, never a mob or a rare drop | Any | No |
| `cheap_drops` | Rare drop and rare crop lines worth less than `cheap_drops_below` (10,000 coins) for the whole line | Any | No |
| `guild_exp` | Guild and event EXP | Any | Yes |
| `sky_mall` | Daily buff and message settings hint | Any, see `keep_useful` | No |
| `announcements` | Fire Sale, store and rank promotions | Any | Yes |
| `watchdog` | Announcement frame, ban totals and warning | Any | Yes |
| `deaths` | Other players’ deaths, never your own | Outside `dungeon` | No |
| `dungeon_class` | Solo class bonus, class stats and milestones | `dungeon` only | Yes |
| `dungeon_noise` | Locked or searched chests, idle levers and stones, blocked digging, Fairy revive stones | `dungeon` only | No |
| `achievements` | Achievement unlocks and rewards | Any | No |
| `blank_lines` | Whitespace and separators of at least ten `▬`, `-` or `=` characters | Any | No |
| `ads` | Other players' public messages containing advertising keywords | Any | No |
| `chest_notices` | Uncovered a chest, picked the lock or already looted | Any | No |
| `metal` | Metal Detector finds except Scavenged tools, plus the immediately following pickup prompt within one second (never routed, it names nothing) | Crystal Hollows | No |
| `spade` | Arrow hint, blocked path, missing burrow and defender warning | Hub | No |
| `tool_warnings` | Insufficient Breaking Power | Any | No |
| `radio` | Blazetekk™ Ham Radio signal lines, except the first after a drop | Any | No |
| `trees` | A tree too tough or still regenerating. The first line in a minute stays | Galatea, Torrhus Canyon | No |
| `hunting` | Mochibear, Invisibug and Frog comments, Swoop's hint about axes | Any | No |
| `captures` | `CAPTURE!` lines | Safari | No |
| `loot_share` | `LOOT SHARE` lines for assisting another player, shards or loot | Any | No |
| `lottery` | Daily Lottery and Beekeeper buffs and their settings hint | Any, see `keep_useful` | No |
| `hoppity` | A Chocolate Egg has appeared (the start of the hunt stays) | Any | No |
| `factory` | Promoted rabbits, barn capacity, chocolate per click | Any | No |
| `sacrifices` | Altar results of other players, never your own | Any | No |
| `parkour` | Start and checkpoints. The finish time, wrong checkpoints and cancellations stay | Any | No |
| `event_level` | Event level up with its level, Event Silver, blank lines and closing bar | Any | No |
| `network` | Hypixel tournaments, tipped players, Generosity | Any | No |
| `reminders` | Unclaimed season rewards with the NPC to visit, Legacy Items. Each shows once per game start | Any | No |
| `visitors` | Visitor arrivals, and what a waiting visitor says | Garden | No |

`cheap_drops` asks the price your profile uses, so Ironman, Stranded and Bingo compare NPC prices. A drop without a
known price stays, and so does every pet. SkyHanni hides a fixed list instead.

**Read hidden lines again:** `/sbu chat hidden` lists the kinds, `/sbu chat hidden find <words>` looks through the
lines of this session. Nothing is saved to disk.

The Hub spade switch takes priority over cooldowns for the shared blocked path warning.
The first active whole-line match wins. An unknown island permits the deaths filter and
disables both dungeon filters. Teammate deaths stay visible during a run. Ads checks only
the message after a public player name, ignoring case and matching whole words such as
`selling`, `carry` and `/visit`. Ordinary conversation can contain those words too.
Party, guild, officer, co-op and private messages bypass the ads filter.

`radio` hides repeats and every "signal is strong" line. When a known state changes to weak
or lost, that first line stays in chat, whatever its destination, because the bonus is halved
or gone. The first line after a start or a warp is only the baseline and is hidden: other
players are nearby there, so it is not news about your old signal. A radio that is
already weak or lost on arrival is not reported. The state is also read while the switch is off.

`keep_useful` (off) leaves daily buffs in chat where they do something: Sky Mall on the mining islands, Lottery
and Beekeeper on the Park, Galatea and Torrhus Canyon. While it is off, `sky_mall` and `lottery` hide their lines on every island.

`visitors` hides an NPC line only when that name waits in the Garden's tab list, arrived in the last minute or left
it within the last minute (their last words come after the offer is answered). Jacob, Anita and every other NPC
stay, and so do Beth, Maeve and Spaceman, who say something worth reading. It needs the Visitors feature and widget.

The bar above an event level up arrives before the filter can know what follows, so it stays unless `blank_lines` is on.

Hidden chat still feeds features (including pet tracking) and rules. There is no extra
trigger per hide because chat rules already see the original line. For one-off cases use
`/sbu rule` with `hide` or `replace`.

Every 20 ticks the feature publishes changes under `chat_filter.` for widgets and rules.
Counts survive island changes and clear on deactivation. The global `/sbu status` count
also includes hides by other filters.

| Value | Type | Meaning |
| --- | --- | --- |
| `hidden` | Long | Session total after the first hide |
| `hidden_<id>` | Long | Count for any ID above, absent until its first hide |
| `last_category` | String | Most recent matching ID |
| `last_line` | String | Most recent hidden text, up to 120 characters |
| `active` | Long | Current category count after switches, preset and island checks |

Turn on `everyday.chat_filter.hud` (default off) for a small card above the chat channel.
It shows the total and last category when the count changes and fades after idle time.

Not hidden: a slayer quest call (`RING...`), because the same line announces an Abiphone call.
Crystal Nucleus lines are folded by [Compact chat](#reward-summaries) and Arachne's by the Arachne helper.

### The one place that hides lines

Since 2026-12-28 (Marc, #1577) chat lines are hidden here and nowhere else in the chat settings. What moved here, with what each
player had chosen (`SettingMoves.chatFilter`):

- `tab_separators`, `tab_lobby`, `tab_ability`, `tab_ads`, `tab_sky_mall`, `tab_sacks`, `tab_travel`, `tab_presence` (all on): the
  kinds that only the **System** tab shows, before `appearance.chat.fold_<kind>`. The chat's look still does the work.
- `repeats` with its six settings: [Chat repeats](#chat-repeats-547-everydaychat_filterrepeats), before `everyday.chat_repeat`.
- `stash_repeats` and `stash_min`: [stash reminders](#stash-reminders-and-hub-selector), before under Compact chat.

With Chat filter off none of them hides anything. Whoever had it off before keeps chat as it was: it goes on once with every kind
of its own off. Compact chat still puts several lines into one and keeps the originals in the hover text, and a feature that
replaces a game message keeps the switch for that message (Pest profit, RNG meter, Trophy Fish and others).

### Destinations (#366)

Under `/sbu settings chat`, each of the 42 switches has a matching
`everyday.chat_filter.route_<id>` choice. The switch, quiet preset and island determine
which lines match. A destination alone never enables a category. Player rules that hide
or replace a line take priority. All features and rules still receive the original chat.

| Choice | Result | Duration under `everyday.chat_filter.` |
| --- | --- | --- |
| `hide` (default) | Remove from chat silently | None |
| `action_bar` | Show a separate HUD line above Hypixel’s changing stats | `route_line_seconds` defaults to 3, range 1–10 |
| `toast` | Show a card headed by the category at top right | `route_toast_seconds` defaults to 4, range 1–15 |

The first line appears immediately. Each category sends at most once a second. Extra
lines in that second share one follow-up showing the latest text and a count such as
`×3`. Every original routed line counts toward both `chat_filter.hidden` and
`chat_filter.routed`. The latter and `chat_filter.last_route` (latest selected destination
used for an incoming line) update with the other values every 20 ticks. Each delivery
fires `chat_filter.routed` with `category`, `destination` and the grouped `line`.

Both widgets have previews in `/sbu hud` and can be moved and scaled. New text replaces
the line. Identical visible messages refresh their timer and count repeats. The three
newest cards fit on screen at once, with the latest first. A fourth pushes out the oldest.
After four new cards in a second, up to ten wait for space. A full queue drops its oldest entry.

[Rules](customization.md#rules) can use `bar` or `toast` with optional `hide`.
This release leaves out vanilla overlay delivery, item icons, a dedicated slide animation,
custom rule durations or toast headings, and separate chat tabs. Routing adds no text patterns.

### Not verified yet

Use `/sbu record` in a busy Hub lobby and a dungeon with both destinations active.
Take screenshots at each GUI scale. Check the line sits above the changing action bar
and below hotbar text. Check for sidebar overlap and try top center if needed. Confirm
lobby joins and heals merge during bursts and the `×n` counts are easy to read.

The categories include reference examples and extra fallback wording. Check every line, especially bank, Bazaar
and auction progress, Sky Mall, Watchdog, Fire Sale and achievements. Check whether Watchdog
frames and blank lines arrive separately, how deaths read for kills, falls, burns and
suffocation, how dungeon class and chest lines read, and whether `/show` uses “has” for pets.

Use `/sbu record start`, deposit coins, place and claim a Bazaar order, create and cancel
an auction, use a teleport pad, enter the Dwarven Mines at a day change and play one dungeon
floor. Finish with `/sbu record stop` and scrub player names before sharing.

## Mute game sounds (`everyday.mute_sounds`)

On by default, and changes nothing until you turn a sound down. Use `/sbu mute` right after a sound annoyed you:
the list shows what you turned down, then up to 40 sounds of the last ten minutes, the latest first, with how long
ago and how often. For each: **Volume** (muted, 10, 25, 50% or normal), **Pitch** (every one, or one of the last four
heard, since Hypixel uses one sound for many things) and **Where** (everywhere, or the island you heard it on).
A new volume or pitch plays the sound once at that level.
Delete puts a sound back. New takes a sound's name, such as `entity.bat.ambient`.

`/sbu mute list` names what is turned down, `/sbu mute reset confirm` restores everything. **Edit** at **Sounds turned down**
in the settings opens the same list without the sounds just heard. Up to 60 are kept.

Our own features still hear a muted sound, so muting never breaks an alert, a timer or a puzzle helper. Menu clicks
and the mod's own alert sounds are not in the list: those have their own switches (`/sbu sound`). The list survives a
warp and is forgotten when the game closes. Where two settings turn the same sound down, the quieter one counts.

**Not verified yet:** Hypixel's pitches come in steps of 1/63, and one pitch covers half a step either way. Check on
the live server that a pitch picked from the list catches the same sound again (`/sbu playtest` step `mute_sounds`).

## Chat repeats (#547, `everyday.chat_filter.repeats`)

A switch of [Chat filter](#chat-filter-339) since 2026-12-28 (#1577), before a feature of its own (`everyday.chat_repeat`). Turn
it on in `/sbu settings chat filter` to hide returning lines on SkyBlock. In a sequence
of **A, B, A, B**, only the first A and B show, provided each line meets the length
limit and returns within the window. Each eligible copy renews its own timer, even
when hidden. The filter remembers the 64 most recently used lines and compares the
whole text exactly after colour removal.

Leave `adjacent` off with the overhaul. Its `appearance.chat.merge_repeats` merges
consecutive displayed copies within 10 seconds into a formatted line with a ×N
count and keeps click events. On vanilla chat, turn `adjacent` on to hide consecutive
copies too. This filter checks adjacency against the last arrival it saw, including
hidden lines. It never rewrites a message. Separator lines always stay, so a block keeps both edges.

Hover text protects item details and prompts by default. A click action alone
is invisible to the filter. Hidden copies still reach readers and rules. Filters
run in registration order and stop at the first hide or replacement. If Chat filter
hides a category first, Chat repeats never sees or counts that copy.

### Settings

The switch is `everyday.chat_filter.repeats`, the other keys start with `everyday.chat_filter.repeats_`.

| Key | Default | Effect |
| --- | --- | --- |
| `everyday.chat_filter.repeats` | Off | Enable display filtering and counts on SkyBlock |
| `window` | 10 | Seconds since the previous copy, 1–120 |
| `adjacent` | Off | Hide consecutive copies |
| `blank_lines` | Off | Hide empty or whitespace-only lines, which never enter the window |
| `keep_hover` | On | Pass lines with hover text through without tracking them |
| `min_length` | 3 | Ignore shorter lines, 0–50 characters, except for blank removal |
| `burst` | 0 | Fire once per line per window at this many copies, 1–100 or 0 to disable |

`chat_repeat.hidden` counts repeats hidden during this activation, excluding blanks.
`chat_repeat.last_line` holds up to 120 characters of the last repeated line.
`chat_repeat.last_count` records its count at that repeat, including the first copy
and any adjacent copies passed to the overhaul. Set `burst` to 5 to have a rule
listen for `chat_repeat.burst` with the full `line` and `count` on the fifth copy.

### Not verified yet

Record which Hypixel lines recur between other messages, whether prompt hover
text reaches the filter through `ChatFilterHook`, and how the overhaul merge
behaves in live chat. The guided chat step checks a repeated server error.

### Not done yet

Showing ×N on an earlier, non-adjacent line or in vanilla chat needs a chat
history API. The proposed follow-up is **Chat: counted merge for non-adjacent repeats**.
[Skysoft](mods/Skysoft.md) documents counted repeats and blank removal. Its source
was unavailable, so its timing and matching rules are unknown.

## Century party and cake (`everyday.century_guests`)

Two items of the Raffle of the Century work on other players. While one is in your hand, the players in view it
works on get a green arrow behind their name plate and an outline (`outline`, on). Nobody else is marked, and
everything leaves with the item.

- **Century Party Invitation** (`party`): the card counts the level colours still missing, names the nearest player
  for each and lists the colours nobody in view has. Colours come from the item's own list and players are
  compared by the SkyBlock level on their name plate.
- **Slice of cake** (`cake`): the players of the slice's team, nearest first. Teams are told by the colour of the
  ⛃ on the name plate; the gold one is the Extreme Banker emblem. A player who "has had too much cake today"
  loses the mark until midnight in New York, also after a warp.

A player's plate has to be drawn once before the outline can appear, and a
[player tag](combat-fishing.md#player-tags-combatplayer_tags) on the same player wins over the arrow and the outline.
The card shares the mayor card's place. Nothing is clicked or sent. Not verified live: the raffle runs in June, and
both items may not return.
## Bingo Card (`everyday.bingo`)

Only on a Bingo profile (the sidebar says so). Every other profile sees nothing of it.

**On the HUD:** goals done out of all, and the next two open goals. Before the Bingo Card menu was open once, the card
says to open `/bingo`. Pinned goals come first, then easy before hard, and goals the game still keeps secret last. Skill
levels, health, Fairy Souls and unique minions show how far you are, where the mod reads that number anyway. The HUD
details key shows six goals, how to do the first one, the nearest bonus ("Row 2 · 1 goal left, +5") and when the next
secret goal gets a hint. The card shares the mayor card's place and stays away in dungeons and Kuudra. A finished
goal leaves it with the game's own chat line; we add no message of our own.

**In the Bingo Card menu:** a tick on done goals, open ones tinted from easy to hard, and your place ("5%") on
community goals. A goal's tooltip says how players did it on an earlier card and from which month that tip is; for a
secret goal it says what the goal of that name was back then. Long tips continue with Shift. The panel beside the menu
has the nearest bonus, community places with the change since your last look ("Top 5%, was 12.5%"), and your open goals:
click one to pin it. Pinning is local, nothing is sent.

Two goals can have one name: the January 2027 card has "Taking Flight" for a Magical and for a Mystical Mushroom Soup. Each has
its own tip and pin, and the panel says what they ask for. The game's chat line names only the goal, so while both are open
the card keeps both until you open the Bingo Card again.

Settings: `pinned` (off: the card lists only pinned goals), `marks`, `tips`, `panel` (on). Values:
`everyday.bingo_goals_done`, `everyday.bingo_goals_left`. Trigger: `everyday.bingo_goal_done` with `goal`.

What a goal asks for always comes from the menu, so a new month needs no update. Only the tips are bundled
(`data/everyday/bingo_guides.tsv`, 194 goals since January 2025, from SkyHanni-REPO, MIT, licence beside it, and two of our own). Rebuild
with `tools/bingo/build_guides.py`. They are not complete and not checked live: a tip can be older than a game change.
The card and pins are kept per profile and forgotten 16 days after the last look.

A new minion you can craft right now is a line on this card: [Bingo minion crafts](prices.md#bingo-minion-crafts-itemsbingo_minions).
Level-ups in one line are part of [Compact chat](#compact-chat-594-everydaychat_compact).

Not checked live: no recording has a Bingo Card yet. The tooltip words of rows, columns, the diagonal and community
progress come from the community wiki. If one is different, that line is missing and the rest still works: the nearest
bonus is only named when all five goals of a line were read, its pane sits where we expect it and the state of its
community goal is known. A line also needs its community goal at tier I (the diagonal the one in the middle) ("1 goal + community").

## Fruit Bowl (`everyday.fruit_bowl`)

Hold a Fruit Bowl to see how many profile names it still needs and which ones. Long lists end in
"+4"; the HUD details key shows the rest. The card shares the mayor card's place and leaves when the
bowl is put away or complete, or when its lore cannot be read.

A small tick follows the name plate of players you already asked, so you do not click them twice
(`everyday.fruit_bowl.mark`, on). Only the game's own name plate changes, only while the bowl is in the
hand, and nobody else gets a mark. The last 300 players are kept per profile with the name they gave.
A new bowl that needs that name again drops the tick, so you can ask them again. A
[player tag](combat-fishing.md#player-tags-combatplayer_tags) on the same player wins over the tick.

Finishing the bowl shows one line. Found names and duplicates say nothing, the game does that in chat.
Nothing is clicked, sent or searched for you, and player names stay in the tracker file on your PC.

## Witches Stew (`everyday.witch_stew`)

In the Year of the Witch, the Hub menu "Witches Stew" gets a panel with how many stews you have eaten
and every ingredient the others still need, added up over all of them.

- Amounts read have / need. "Have" is your inventory plus your sacks. The largest gap comes first,
  what you already have comes last. `everyday.witch_stew.rows` (8) sets how many are listed, the rest
  fold into "+3 more".
- `×64` means the sack was never read, `12+/64` that you carry 12 and the sacks may hold more, and
  `~1,100/2,000` that the sack amount is rounded or older than Sack Contents trusts. **Open your sacks** says so once.
- An ingredient no item is known for shows its name and the need alone. A line without a readable amount
  shows as it stands in the lore.
- In the menu, eaten stews get a tick and stews you can hand in are gold (`everyday.witch_stew.marks`).
- When every stew is eaten, one short row says so.

The panel follows the menu as it changes. There is no card and no alert outside it, and no click is
blocked or sent. `stew.eaten`, `stew.ready` and `stew.missing` are there for widgets and rules while the
menu is open.

Not verified live: all text comes from SkyHanni's StewHelper.kt. Open questions are the last line of a stew
with missing ingredients, several ingredients on one stew, and whether the menu has pages (each page would
count alone). The optional Witches Stew playtest step names what to record.

## In water (`everyday.in_water`)

A small "In water" chip left of the hotbar for Stranded profiles, there only while your body is in water,
swimming or standing. It starts hidden: add it in `/sbu hud`. Nothing shows when you are dry, and other
profile types never see it. The profile type comes from the sidebar and is kept across warps.

Widgets and rules can use [`player.in_water`](customization.md#built-in-widgets-move-them-with-sbu-hud) on every
SkyBlock island and every profile type. A boat keeps you dry. The game client answers this itself: no game text and no
request to the server. [Low air](combat-fishing.md#low-air) is about breath with the head under water, so it
says nothing while you stand in a pond.

Not verified yet: the chip on a live Stranded profile (playtest step `in_water`).

## Stash reminders and Hub Selector

Under Compact chat, **Fold complete stash reminders** shows a line like
`Stash · 109 items (+9) · 2 types · Pick up`. The first reading has no change.
Items and materials have separate totals. An unchanged total with a new type
count still matters. A warp clears both readings and any unfinished reminder.
What of it is hidden is up to Chat filter: `stash_repeats` (on, reminders without news) and `stash_min` (0, smaller
stashes); with Chat filter off every reminder shows. The minimum includes its boundary. A lower reading is hidden but still counts
toward the next change. Shortening the inventory overflow notice is independent.

The original lines stay visible until both blank lines, the count, matching type
count and pickup link are present in order. Folding requires the same messages
at the top of chat and a single original action across the link. A missing action,
interruption or unfamiliar line leaves the originals alone. The summary inherits
the pickup action and hover. Nothing runs automatically. Both folds start on.
Visible summaries count toward `chat_compact.compacted` with kind `stash`.

**Hub occupancy** shows the player count on each readable SkyBlock Hub Selector
slot. An asterisk marks the current hub when its lore says `Already connected!`
(needs confirmation). Green means at most 20% full and red means at least 90%
full by default. Red wins if the thresholds overlap. Other slots keep their
usual background. The selector has no existing card, so there is no extra panel.
Dungeon Hub titles and lore still need a recording.

## Compact chat (#594, `everyday.chat_compact`)

On every SkyBlock island, Compact chat shortens these messages. Hover for
the original text. Features and rules still receive the original lines in order.

| Kind | Before | After |
| --- | --- | --- |
| Potion | BUFF! You were splashed by [MVP+] Alex with Agility IV! Press TAB or type /effects to view your active effects! | Potion Agility IV by Alex |
| Bestiary | BESTIARY, Zombie, rewards, Milestone 13➡14, closing border | Bestiary Zombie · Milestone 13➡14 |
| Coins | You sold Cicada Symphony Vinyl x1 for 650,000 Coins! | You sold Cicada Symphony Vinyl x1 for 650k Coins! |

Drinks and self splashes work too. A duration in the message appears as `· 3m`.
The potion hover points to `/effects` for exact times. Coins cover auction purchases,
NPC sales, allowances, Bazaar Sell Offer setup and Sirius's winning bid announcement.

For Bestiary, the opening border stays.
The closing border becomes the summary. Hover for the title and body, including
blank lines and rewards after the milestone. After 15 body lines the next ordinary
line passes through. The summary goes to local chat once if the block reaches that
limit, a player message arrives or two seconds pass after the title. Changing
island, profile or server or switching off also releases it. A title alone comes
back as a title.

The first filter to hide or replace a line wins. Normally Compact chat registers
before Chat filter and Chat repeats. Unmatched lines continue down the chain.
Only `blank_lines` runs after every other filter, so whatever folds a block still sees its edges.

### Reward summaries

All five switches start on. The game shows each original immediately. A summary replaces
only matching consecutive rows. A signed line, click, player interruption or missing row
prevents replacement. Every successful summary keeps the originals and their text details
on hover, even with `hover` off. Warping or changing profile clears pending groups.

- **Contest rewards** (`contest`) totals medals by tier, Jacob's and Carnival tickets separately,
  Turbo books, Bits and Overclockers. Unfamiliar indented rewards stay named. A wrapped claim
  needs a closing border. An unwrapped claim needs the final Bits line. Both expire after three seconds.
- **Level-ups** (`levels`: `bingo`, `always`, `never`; `bingo` by default) turns a bordered skill, SkyBlock or
  collection level-up into “Farming III➜IV · The Barn”: the level, then up to three new places, enchantments and
  recipes. The Bazaar and the Community Shop are left out. Hover for every reward. A line that does not belong to
  the block leaves all of it as it was. Starts are from SkyHanni; no recording has a whole block yet.
- **Nucleus** (`nucleus`) turns a bordered find into “Amethyst Crystal · 1/5” and a bordered
  vault notice into “Nucleus run done”. Placement and its exploration hint become one line.
  Professor Robot receipts show the part and remaining count. Loot, task lists and other NPC
  dialogue stay visible. Hover for the original wording.
- The **Chests** switch (`chests`) needs both borders, a chest heading and indented loot within three
  seconds. Powder, valuable items and unfamiliar drops stay named. Common drops can read
  as “4 more”. Blank lines and a REWARDS heading can appear inside the block.
- The **Rabbit finds** switch (`rabbits`) pairs the rabbit with its result and includes a preceding
  egg. A matching receipt can come before the rabbit, before the result or immediately after it.
  Hitman groups count actual finds within two seconds, up to eight per row. New Legendary,
  Mythic and Divine rabbits keep their names. Special bonuses keep their full wording.
- The **Experiments** switch (`experiments`) starts with the claim and first drop. For three seconds
  after the claim it totals Enchanting XP and lists four items, books and pets first.
  The value report from `items.experiment_profit` stays separate.

Try one chest, one experiment and one egg with recording on. Hover each summary and
check that every original appears once. Check spacing, icons and the order of the lines.

### Settings

Search `/sbu settings chat` for `everyday.chat_compact`. The switches `enabled`,
`potions`, `potion_by` (show the splasher), `bestiary` and `hover` start on.
Turning off hover removes details from potion, Bestiary and coin summaries.
`coins` starts off because replacing an amount restyles the whole line and loses
the game's colours. `coins_min` defaults to 10,000 and accepts 1,000 to 1,000,000,000.

### Values and triggers

`chat_compact.compacted` counts replacements this session, including each displayed update to a reward summary.
`chat_compact.last_kind` holds `potion`, `bestiary`, `coins`, `stash`, `chest`, `contest`, `nucleus`, `rabbit`, `level_up` or `experiment`. Changes publish every
20 ticks. The `chat_compact.bestiary` trigger gives the first nonblank body `line`,
`from` and `to` (both -1 without a milestone), and `closed_by` (`border`, `timeout`,
`other_filter` or `limit`, including interruptions and context resets).

### Not verified yet

Use `/sbu record` during the Hub `chat_compact` step. Capture these cases.

- A tier and a milestone with every line in order. Check the family, rewards,
  blank lines including any before the opening border, ➡ versus ➜, and whether
  the closing border has 64 ▬ characters. Check that player chat interrupts safely.
- A skill level-up just before or after the block, since it shares the border.
- A drink, self splash, splash from a ranked player and Poisoned Candy.
- An NPC sale, allowance, both Bazaar setup kinds, auction sale and Dark Auction win.

### Not done yet

Removing the opening border, preserving original styling in place and clickable
commands need platform support. This feature has no HUD card. Jacob claims,
experiment rewards, stash messages, other coin lines and other currencies (bits,
copper, motes and gems) are outside its scope. Bits gains belong to `everyday.bits`.

## Profile icons (#609, `everyday.profile_icons`)

On by default across SkyBlock. Player names in the tab list teach the mod which names
to mark with ♲ Ironman, Ⓑ Bingo or ☀ Stranded. The mark follows the name, before any
guild rank. Show-item lines and names already carrying an icon pass through.
`ChatFilter.Decision.insert` preserves the original colours, click and hover events and
leaves readers and rules the original line, skipping the edit if offsets cannot be trusted.

Under `everyday.profile_icons`, `enabled`, `ironman`, `bingo`, `stranded`, `public`,
`party`, `guild` (including Officer), `coop`, `private` and `hover` default on.
Hover explains the icon, for example “Ironman profile · seen in tab”.
`remember_minutes` defaults to 60 (0–240). Zero limits matches to the current lobby.
Up to 1,000 recent names carry across lobbies in memory. A normal tab entry clears an old mode.

`chat.profile_icons_ironman`, `chat.profile_icons_bingo` and `chat.profile_icons_stranded`
count current tab players. `chat.profile_icons_decorated` counts session insert requests,
including ones superseded by a later hide or replacement. `chat.profile_mode_seen` fires
once per name per session with `name` and lowercase `mode`.

**Not verified yet.** Record tab suffixes (especially Stranded and Bingo rank colours),
each chat channel, existing icons and the name’s click and hover on a live 26.x client.

## Chat Markdown (`everyday.chat_markdown`)

Off by default. In public, party, guild, officer, co-op and private player messages,
`**bold**`, `*italic*` and `~~strike~~` style just the words between the marks.
Nest them as in `**bring *two* rods**`. Keep marks against the words and start
at a word boundary. Maths, links, clickable delimiters, NPCs and server lines stay literal.
Use `\**literal**` to show the stars.

Bold uses Minecraft's bold stroke in both smooth and vanilla chat. Switching the font
rewraps old lines too. Smooth chat uses Minecraft's Unicode font for bold characters
missing from Oxanium. Custom fonts, colours, hover text and click actions stay attached.

Turn on `underline` for `__text__`, `spoilers` for `||text||` (hover the blocks to read)
or `underscore` for `_text_` italics. All three start off. With underscore italics on,
lowercase handles in the message can look like emphasis. Sender names are always excluded.
The display updates on setting changes. Sending, repeat matching and ordinary right-click
copy keep the marks. Ctrl copies the visible row. Chat format still controls sender order,
channel icons and time. Spoiler hover uses the text after streamer masking.

## Chat format (`everyday.chat_format`)

Off by default. Enabling it alone leaves chat untouched. Edit `order` to move or hide
parts. It starts as `level, emblem, island, rank, name, badge, guild_rank`. Omit a word
to hide that part. Blanks, duplicates and unknown words are ignored. The name returns
if omitted, and the separator and message always come last. On your private island,
`island` includes the guest mark and island rank. ADMIN, MOD and GM always stay.
YouTube stays unless you turn off `keep_youtube` and omit `rank`.

Use `level_brackets` to drop the brackets. Hiding a rank preserves the original name
colour. Set `name_colour` to `hypixel`, `level` (public level digits; players who show no level keep
their own colour), `white` or `gray`.
Switch channels independently with `public`, `party`, `guild` (also Officer), `coop`
and `private`. The shared `prefix` defaults to `full`. Use `short` for P >, G >, O > or C >
on player lines, or `hidden` to remove those prefixes. From and To always stay.
With `icon`, Party ☻, Guild ⚑, Officer ★, Friend ♥, Co-op ⌂ and NPC » show the
channel on hover. The `friend` and `npc` switches default on and only affect icons.

Set `time` from `off` to `24h`, `24h_seconds`, `12h` or `12h_seconds` for local arrival
time before the channel. Hover for the date and seconds. Restored lines keep their
times and repeats use the newest time. Only the first real row gets a time.
Separators, blank rows, centred rows (four leading spaces) and Earlier chat stay clear.

Prefix and time changes redraw existing lines. Right-click copies the stored message
with the full prefix and no time, Shift keeps colours and Ctrl copies the visible row.
Profile icons follow moved names. Other layout edits still affect stored text.
Party lines appear in Chat and All. Readers and recordings receive original server text.
`chat.format_changed` counts arrival requests, including those superseded by later filters.
Redrawing never adds to it. `chat.format_preview` shows the public sample with changes,
plus a Party sample for non-full prefixes. With `preview` on, a local sample appears
one second after the last edit. No trigger fires. Both values clear on disable.

**Needs recording.** Check Party, Officer and Co-op colours and any Friend messages
besides joins and leaves.

Defaults skip matching. Settings and island changes are cached. A separator check
and precompiled plain-text patterns locate original ranges only on candidate lines.
The platform preserves colours and events when moving them.

**Not verified yet.** Check public lines without levels (left alone), your own lines,
island ranks and guest marks at home and in the Garden, whether profile events cover
the name or whole author, private-use and surrogate-pair emblems, and guild ranks
with spaces or symbols.

**Not in this run.** Show-item and system lines, blacklist greying, Crimson faction
and Bingo level parts, name tags and drag-and-drop order.

## Guild bridge (#553, `everyday.chat_bridge`)

Name your guild's Discord bot to see who wrote each message. For example,
`Guild > [VIP] GuildBot [Bot]: Alex: hello` becomes `Guild > Discord [Alex]: hello`.
The default `guild` style keeps the Guild or Officer prefix and puts the author in
the guild rank brackets. Both stay in the Guild tab and avoid folding. A closing
`]` in the displayed name becomes `)`.

The `short` style shows `Discord > Alex: hello` under System. This follows the look
described in [SkyOcean](mods/SkyOcean.md). Its source was unavailable, so its
separator and matching rules are unknown.

Both styles are in colour: the channel as in guild chat, Discord in its own blue, and each
author in one colour that stays the same in every session. Hover the line for the original.
Web addresses stay clickable when the server made them links. We never make a link ourselves.

Only a configured sender in Guild or an enabled Officer channel qualifies. The filter
removes one leading `Discord > ` or `[Discord] ` using your label, then splits at the
first `: `, ` » ` or ` > `. The author must have 1–32 characters without `:`, `»` or
`>`, followed by a nonblank message. A lone URL, a status like `Bridge online`,
ordinary chat without a separator and all other senders pass through unchanged.
A player using a configured bot account can still trigger the split. Nothing is hidden.

### Settings

Under `everyday.chat_bridge.`, changes take effect on the next line.

| Setting | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Runs in SkyBlock. Turning it off clears the values. |
| `bots` | empty | Idle until set. Separate account names with commas or spaces. Case is ignored. |
| `officer` | on | Also handle Officer chat. |
| `style` | `guild` | Choose `guild` for the Guild tab or `short` for System. |
| `colour` | on | Off shows plain white text. |
| `name_colours` | on | Off gives every author the same colour. |
| `label` | `Discord` | After trimming, use 1–16 ASCII letters, digits or underscores. Invalid labels fall back to Discord. |

### Values and rules

`chat.bridge_last_name` holds the author, `chat.bridge_last_message` previews up to
120 characters and `chat.bridge_count` counts relayed lines this session.
Each replacement fires `chat.bridge_message` with `name`, full `message`, `bot` and
`channel` (`guild` or `officer`). A rule can alert when someone mentions you on
Discord. Existing chat readers and rules still receive the original line.

### Not verified yet

The guild format is observed. No reference reads the bot-specific body. Use
`/sbu record` in a guild with a bridge to capture rank, guild rank, emblem,
separators, labels, replies, attachments, edits, status lines and how long names
arrive, including spaces, dots and emoji.

### Not done yet

No automatic bot detection, cross-guild parsing (`[OtherGuild] name: ...`), reply
handling beyond the plain split (`Alex replying to Sam: ...`) or emoji shortcode
conversion. The feature sends nothing to chat or Discord.

## Connection (#346)

On Hypixel, including lobbies and Limbo, **Connection** appears under the boss bar during
trouble. Choose Always in the HUD editor to pin it. The card shows server ticks per second
(TPS) and ping in milliseconds. The title line carries the ping. Hold details for the last cause and age, meter, how far the ping
varies, average here, server id when known and the freezes there were. The shared HUD folds long cards after four lines in details,
so later rows may be hidden. A missing tick hook adds a hint to check `/sbu status`.

### Values and rules

All settings start with `everyday.connection.`. Defaults are `hud` on, `stall_ms` 600,
`lag_tps` 15, `ping_warn` 250, `window_seconds` 10 and `alert` off. Alerts share a 30-second
cooldown for chat and warning sound on sustained server lag or a network or server stall.

| Values under `connection.` | Meaning |
| --- | --- |
| `tps`, `tps_now`, `session_tps`, `tps_source` | Rolling, recent and session rates to one decimal, with rolling source `time` or `ticks` |
| `ping`, `jitter`, `ping_source` | Round trip and variation in ms, source `pong` or `listed` |
| `state` | `unknown`, `waiting`, a cause for ten seconds, `slow_server`, `high_ping` or `good` |
| `stall_ms`, `last_cause`, `since_stall` | Live or last length, last diagnosis and seconds since judgment |
| `network_stalls`, `server_stalls`, `client_stalls` | Counts on this server since arrival |

Unknown readings are absent. The first five seconds after joining or switching servers are quiet.
`connection.stall` fires once per diagnosis with `cause` and `millis`. `connection.server_lag`
passes `tps` after five seconds below the floor and rearms after ten seconds at least two
TPS above it. `connection.high_ping` passes `ping` after ten seconds above the limit and
rearms after ten seconds below it.

### How it measures

Packet arrivals are stamped on the network thread. TPS uses the change in the world's tick
counter over at least three seconds and three readings, capped at 20. Recent TPS uses two
readings at least 1.5 seconds apart. Without world time, heartbeat counts over elapsed windows
give an estimate. A pause first shows **No answer**. After recovery we wait for a time reading
at least a second later, up to five seconds. At least 80% of normal progress suggests
`network`, at most 60% suggests `server`. Between them the result is `unclear` unless a pong
took at least triple the median and at least 300 ms extra. Heartbeat catch-up supplies evidence
when time is unavailable. A client tick gap with steady packet arrivals suggests `client`.
These estimates can miss simultaneous problems or multiple gaps within one sample.

Ping is the median of up to 60 passive round trips over 15 seconds. Jitter is the median
absolute change between successive readings. Exact round trips require F3 network charts
or another mod requesting pings. Otherwise the card says **from tab list** or **No ping yet**. A listed 1 ms is Hypixel's
placeholder and counts as unknown.

**Outside this change** — no outgoing ping timer (architecture §10, requires Marc's decision),
automatic party replies (events cannot send chat), `/sbu tps`, graph, shared tick clock,
cross-session history or timing based on id sequences.

### Not verified yet

Record a busy Hub for two minutes with `/sbu record start`, opening the F3 network charts for
the second minute. Warp to an island and back, then try `/limbo` for 30 seconds. Ideally include
real lag in a full Hub or a Dungeon boss phase. Finish with `/sbu record stop` and scrub names.
Check for one heartbeat per tick and increasing ids, world-time packets every 20 ticks with
normal counter progress on islands, in lobbies, in dungeons and in Limbo, how accurate and
frequent own tab latency updates are, and the gap and counter jump during a warp.

## Pickup log (#358)

**Pickups** appears below Coins per hour anywhere in SkyBlock. Use the HUD editor to
switch it on or off. Signed quantities merge by item and direction, newest first.
Each line shows known coin value and marks sack contributions. Gain rates per minute
use the first and latest gain after three gains or a minute between gains. The header
totals visible rows. The footer shows net session coins and coins per active hour.

Under `everyday.pickup_log`, `lifetime` defaults to 8 seconds after the last change (2–60)
and `rows` to 8 (1–20). `sacks`, `shards`, `removed` (loss rows and triggers) and `session` (footer)
start on. Choose `market` (default) or `npc` for `price`. Set `min_value` to filter by absolute
row value (default 0). Hidden rows still count. `ignore` takes comma-separated names or IDs and
starts with the menu star, `SKYBLOCK_MENU`.

The watch nets moves, splits, armor and offhand swaps across slots 0–40 each tick.
A screen contributes only a net shift for matching sack transfers, keeping crafting,
storage and Bazaar activity out of the list. A new player object starts a fresh baseline.
Activation and island, server or profile changes start a three-second reload grace period.

Opposite inventory changes within ten seconds cancel up to the smaller quantity.
Items can go directly to sacks. Their chat summary can arrive about 30 seconds later,
even when another feature hides it. Only readable hover rows count. Unknown names stay
as text without an icon or price. Sack deposits offset inventory or menu losses, and
withdrawals including `/gfs` offset gains. Matching keeps up to 256 pending changes for
35 seconds. Unrelated opposite changes can cancel, and a late, truncated or unrecognized
message can leave an unmatched transfer.

### Values and rules

`pickup.last_item`, `pickup.last_item_id`, `pickup.last_count` and `pickup.last_value`
describe the last surviving change at receipt. Count and coins are signed.
`pickup.window_value`, `pickup.session_value`, `pickup.value_per_hour`,
`pickup.session_items` (gained quantity) and `pickup.panel` reflect corrections.
Profile changes clear the values.

`pickup.item` fires for each surviving gain, `pickup.lost` for losses with `removed` on
and `pickup.valuable` for one gain reaching `alert_value` (default 0 disables it,
maximum 1 billion). Each carries `item_id`, `item`, `count`, `value` and `source`
(`inventory`, `sacks` or `hunting_box`). Inventory changes fire immediately. Drops and withdrawals
can appear until matched. Corrections adjust live rows and session totals even when
the original row has expired. They cannot retract triggers already fired.

Shards that go straight into the Hunting Box count as pickups through `foraging.shard_gained`, also with the
shard tracker off. One that also shows in the inventory within two seconds counts once, and shards you send to the box are not
losses. Fusions are left out.

`coins` (on) adds one row for coins from mobs, which leaves out what a menu paid. Coins count toward the session at once,
but they only join a list that items have opened, so a purse that ticks up all the time does not keep the card on screen.

Outside #358 are individual pickups during screens, draggable columns and merging with `items.sack_changes`.

### Not verified yet

Use `/sbu record` for mob drops with and without a matching sack, a drop and re-pick,
a hotbar armor swap, an offhand swap, inventory-grid crafting, a Bazaar buy, a sack-menu
insert, `/gfs`, a lobby switch and an island warp. Compare the HUD and totals against
real drops. Check for false entries after reconciliation, sack delays against `SACK_MS`,
lobby reloads against `WARMUP_MS`, 26.4 equipment reads on Hypixel and hover name
resolution through `idForName`.

## My profit

`/sbu profit edit` opens every list on one screen. **New** asks for a list and an item (a name, an id
or `held`). A new list name starts a list. The heading of a list switches it off and on. Its
**Options** hold the name, the price, where it counts (anywhere, this island, this area), **Mob coins**
and the costs of this session. Each item has its own price and the count of this session, both to
correct by hand. Then add **My profit** in `/sbu hud`. It starts hidden, follows the most recent gain in a
matching list and goes quiet after three minutes. Click to cycle lists with results. Hold the
details key for counts, values, active time and items without a price.

Keep up to 10 lists with up to 60 items each. Names may include spaces and run to 32 characters.
Every step also works as a command:

| After `/sbu profit` | Effect |
| --- | --- |
| `edit` | All lists on one screen |
| `period today` | The card adds up `session`, `today`, `week`, `month` or `all` |
| `new Gems`, `add Gems Coal`, `add Gems held` | Start a list. The first item saves it |
| `list` | Show names, widget ids, price choices, items and how many saved lists cannot be read. The same as no word |
| `drop Gems <item>` | Take an item out. Use delete for the last one |
| `here Gems`, `anywhere Gems` | Add this island and current area, or remove all place limits |
| `price Gems offer`, `price Gems Coal 12.5` | Revalue all counts, for the list or one item |
| `coins Gems` | Also count coins from mobs and bounties, or stop |
| `cost Gems 250000`, `count Gems Coal 640` | Set what you spent, or correct a count, for this session |
| `reset Gems` | Start a fresh session on this profile. The day, week, month and lifetime stay |
| `copy Gems`, `paste` | Copy a local `sbu-profit1:` Base64 JSON code or import under a free name. Limit 16 KiB, configuration only, never executed or sent |
| `delete Gems` | Repeat within ten seconds. Clears this profile's totals and retires the id |

All values are **before tax**. `sell` uses instant Bazaar sell, `offer` the lowest sell offer,
`bin` lowest BIN, `npc` NPC sell, and a positive number fixes coins per item. `default` follows
profile valuation (NPC on Ironman). A missing source falls back to that valuation with a
`~` on the item. "No price" and the count without a price say what the sum leaves out.

**Periods.** Today, this week (from Monday) and this month begin on your computer's clock and are
counted all the time, whichever the card shows. They keep what the totals were when the period began, so
they survive restarts and start from now for lists that are older. The hourly rate uses the active time of
the same period. All time has no rate.

**Mob coins** counts each rise of the purse in the list's places. A rise while a menu is open, or within
three seconds of one, is a sale and does not count. Losses do not count either.

`everyday.custom_profit.trackers` is a strict JSON list. For example, this tracks two items
on all of the Dwarven Mines and in one Hub area. Live mode `mining_3` maps to `dwarven_mines`.
`"coins":true` adds mob coins and `"off":true` switches a list off. Both may be left out.
The command also keeps deleted ids as `{"retired":"gems"}` entries. Leave those in place.

```json
[{"id":"ore","name":"Ore","price":"default","items":{"COAL":"inherit","DIAMOND":"offer"},"places":{"dwarven_mines":[],"hub":["Coal Mine"]}}]
```

Inventory gains count where they happen. Transfers, withdrawals and quick drop/re-pick pairs
can correct them elsewhere. Menu buys never contribute. A delayed sack report uses its own
time window, including time before travel. Unreadable or abbreviated reports mark the session
**at least**. If you list the compacted product, raw counts consumed in the conversion come
out of the session, down to zero. With only raw listed, you keep the raw gains.
A Supercraft is not a find: what it made and used up is taken out of the sack reports of the next
minute.

Shards that go straight to the Hunting Box count from the chat line that names them, once. Moving shards between
inventory, Bazaar and box counts nothing.

`everyday.custom_profit.period` chooses what the card adds up: this session (default), today, this week, month or mayor,
or all time (no rate, as its time was never measured).

**Not done yet.** A drop that lands neither in the inventory, the sacks nor the Hunting Box.

**Live checks pending.** Track one ore, mine for two minutes and compare after the sack message.
Record a warp, a personal compactor and one Supercraft into the sacks. Check the delay across travel, whether
loss and product arrive on the same tick and how a Supercraft appears in sack reports. Kill a few mobs
with Mob coins on, then sell to an NPC: only the first may count.

## Skill goals

`/sbu skill farming 60` sets a goal, `/sbu skill farming off` removes it and `/sbu skill` lists them. Or open a skill's own
menu from **Your Skills** and click the level on the card beside it; **+1**, **+5**, **−1** and **Remove** change it. One goal
per skill, kept per profile. Only the ten skills with the common level table have goals (not Runecrafting, Social, Catacombs).

Alchemy and Carpentry levels can be bought: `/sbu skill alchemy 50` also opens a page with the
[cheapest brews or crafts](prices.md#buying-skill-levels-sbu-skill-alchemy-50), even before your XP is known (it then counts from level 0).

The Skill XP card then leads with the time left to the goal. It is off until you add it in `/sbu hud` or with **Show card** in
the settings: the action bar already shows every gain (Marc, 2026-12-28). Whoever moved or changed the card before keeps it. The details key adds XP per hour, XP left, actions left (from
your last ten gains), the next level and session XP. On reaching the goal one small line says so and the goal goes away.
`everyday.skill_tracker.goal_notice` turns the line off.

- **Exact XP** comes from Your Skills, which has to be opened once. After that the action bar keeps it up to date. The tab list
  is rounded, so it only gives a first guess, or a new start when it shows a higher level than we knew.
- **The rate belongs to one skill** and counts only the time spent on it. A break of over three minutes, another skill and a
  warp do not lower it.
- **Level cap.** With the XP for a level but the cap not raised (Taming, for example), the goal says so instead of a time.
- **Past the maximum.** Hypixel has no such levels. A goal there uses the common table (7.6M for level 61, 600k more each level,
  the step doubling every ten levels) and always says "past the maximum". `everyday.skill_tracker.past_max` (off) also shows
  the time to the next of these levels without a goal.

| Value | Meaning |
| --- | --- |
| `skill.level` | Hypixel's level of the skill trained last |
| `skill.hunting.level` | Your Hunting level, the same way. [Attribute levels](foraging.md#attribute-levels-foragingattributes) use it |
| `skill.mining.level` | Your Mining level, whatever you trained last; absent until known. The [reforge helper](prices.md) uses it |
| `skill.combat.level`, `skill.foraging.level`, `skill.enchanting.level`, `skill.alchemy.level`, `skill.fishing.level` | The same for these skills. [More damage](prices.md#more-damage-itemsdamage) uses them |
| `skill.goal_level`, `skill.goal_xp_left` | The goal and the XP to it, absent without one |
| `skill.goal_seconds`, `skill.goal_actions_left` | Time and actions left |

Trigger `skill.goal_reached` has `skill` and `level`.

**A maxed skill (recorded 2026-12-17).** `(5,183,244/0)` is the XP since the skill's own maximum, which can lie below 60:
at Foraging 57 the bar plus the XP up to level 57 is the total in Your Skills.

## Earnings

`everyday.earnings`, card hidden by default: add **Earnings** in `/sbu hud`. It adds up the money counters of the mod for
today, this week (from Monday), this month, this mayor, this session or all time. Click the card to change the time
(`everyday.earnings.period`), hold the details key for every row. `/sbu earned week` says the same in chat.

Counted: slayer, dragons, Kuudra, Ghosts, Ender Nodes, fishing, pests, visitors, wood, Tree Gifts, shards, ores, gemstones, treasure chests, corpses, fossils, Crystal Nucleus,
Dark Monoliths, Bazaar flips, experiments, crops, Diana, dungeon chests and gifts, each with the prices and rules of its own feature, at the price of the
moment. A counter whose feature is off adds nothing. **Purse change** stands apart and is not in the sum, as sold loot would
count twice. My profit lists are left out for the same reason.

- **Crops** are the farming tool's own counter times what one crop brings at that moment, with the parts of
  [Farming income](garden.md#farming-income) that are switched on. Pest loot is not in it.
- **Diana** takes each drop and each coin line when it comes. The Diana card prices its loot anew, so the two can differ later.
- **Wood** counts each log once: what a compactor makes of logs, or what goes from the inventory to a sack, adds nothing. Logs of a
  Tree Gift are wood. A sack message soon after the Bazaar was open is left out, also after a warp, as claimed orders fill the sacks too,
  and what you chopped in those seconds with it.
- **Tree Gifts** are everything but the logs. An amount the gift gives as a range counts once the item arrives.
- **Shards** are income when you find them: hunting, traps, salt, charms, loot share and so on. A shard you bought or moved to the
  Hunting Box is none. One out of a fusion is none either, as it is made of shards that counted already, and one you put into a
  fusion or an attribute takes nothing off. What fishing, pests, Diana or a Nucleus run count themselves is in their row alone.
  What else a hunt brings (**Other drops** on the Shards card) is not in the sum: no message proves where it came from.
- **[Ores](mining.md#ore-earnings)** count once at the price when mined. Compaction, transfers to sacks and Forge claims add nothing.
  The optional powder prices on the corpse and fossil cards are excluded from new Earnings entries.
- **Treasure chests** are the items and gems, not the powder. With **Count gems from chests** on in Gemstone profit, the gems are
  in that row instead.
- These counters begin with the version that brought them. Without a price nothing is added: the row is then too low, never a guess.
- **Dungeon chests** count once each: when a reward line in chat names something that was in the chest you just had open, or when
  the chest shows as opened after it was seen closed. Coins, key and Kismet Feather are taken off as in
  [Chest profit](dungeons.md#chest-profit-dungeonschest_profit). A chest with an item that has no price is left out.

**Past days:** the last 60 days with earnings are kept per profile, from the version that brought them. The details key adds the
last seven to the card for today or the week, `/sbu earned days` lists the last fourteen with what earned the most and the average. Days follow the PC's
clock. A day only counts while Earnings is on.

Values: `earned.session`, `earned.today`, `earned.week`, `earned.month`, `earned.mayor`, `earned.total`, `earned.yesterday`,
`earned.day_average` (days with earnings, without today) and `earned.best_day`.

### What pays you best

`/sbu earned` opens a page (#1709): coins an hour of each activity at your own pace, the best first, with the hours behind it, for this
session, today, the week, the month, this mayor or the last 60 days. `/sbu earned week` still says the sums in chat, now with the best three.
Nothing is on it that you did not do yourself: no figures from guides.

**Goal.** `/sbu earned goal 500m`, or an item such as `/sbu earned goal Hyperion`. The page and the command say what is left after purse and
bank, and how many hours of each activity that is, at your rates of the last 30 days. An item's price is asked again every time: what buying one
costs at the Bazaar, else its usual lowest BIN, the median of three days, so one absurd listing moves no goal. `/sbu earned goal off` removes it. In a co-op the shared bank counts and the line says how much of
it that is, as the others can spend it too. The bank comes from the tab list. While that does not show it, only the purse counts, and the line says so. On Ironman, Stranded and Bingo an
item has no price, so a goal is an amount there, and the rates are NPC prices.

**The time.** `Tracker.activeTime` is no clock for this: it only adds up gaps under three minutes between two gains. The counters were
checked one by one (2026-12-30):

| Counter | Tracker time for a rate | Loot counted twice | Costs | On the page |
| --- | --- | --- | --- | --- |
| Slayer | far too short: a boss credits itself in a moment, a quest over 3 minutes is no time at all | only a few mob coins: with a quest open during Diana they are in both rows | quest fees off | Slayer, gaps up to 10 minutes |
| Dragons | almost nothing: all in the moment the fight closes | no | eyes off | Dragons, up to 10 |
| Kuudra | nothing: one entry for a chest. Also counts while trackers are paused | no | keys and Kismets off | Kuudra, the time in the Hollow and up to 5 minutes between runs |
| Dungeon chests | nothing: chests are often opened hours later at Croesus | no | chest price, key, Kismet off | Dungeons, every run and up to 5 minutes between |
| Ghosts, Ender Nodes | fine | no | not known, so "before costs" | alone, up to 3 |
| Fishing | fine: every cast counts | shards claimed once | bait off | Fishing, up to 3 |
| Crops | fine | pest loot is not in it | none | Farming |
| Pests | runs while you farm, also away from the keyboard while pests are alive | no | sprays off | Farming |
| Visitors | nothing: one moment each | no | their items off | Farming, up to 5 |
| Wood, Tree Gifts | each fine alone, but it is the same hour | logs are wood only | not known, so "before costs" | Foraging, up to 3 |
| Shards | too short between catches | claimed once (`CountedOnce`) | traps and salt unknown, so "before costs" | Hunting, up to 5 |
| Ores, gemstones, treasure chests | mining or gains, gaps up to 5 minutes | compaction and chest loot counted once | before costs | Dwarven Mines outside Glacite areas, Glacite Tunnels including Base Camp, lake, research center and Mineshafts, or Crystal Hollows |
| Corpses, fossils, Nucleus | one payout can follow many minutes of work | their ore stays in the payout | keys, scrap and run items off | corpses and fossils in Tunnels, Nucleus in Hollows |
| Diana | about right | shards claimed once | not known, so "before costs" | Diana, up to 5 |
| Dark Monoliths | time between finds and mining | no | none | Dwarven Mines |
| Bazaar flips | orders fill while you do something else | only what was bought | cost and tax off | coins only |
| Experiments | a few a day, an hour of them does not exist | no | bottles and serum off | coins only |
| Gifts | follows later prices too, and has a season | no | the gifts off | coins only |

So Earnings has its own clock (`PayClock`), which begins with the version that brought it and never mixes older coins in:

- The time before a gain belongs to what earned it, the way there included, up to the longest gap of that activity. After a longer break it
  begins when you came to the island or last did something else.
- It stands still after a minute without moving, looking around, mining or earning, and while `/sbu tracker pause` holds.
- Two things done at once both get the time, so neither looks better than it is.
- Under half an hour an activity stands under **Too short to compare**, without a rate.
- **Luck:** the most that came in one go counts for a third of the rate at most. The row then says how much of the coins it was, the details
  show the plain rate too. When one find made everything, there is no rate. With three days of at least 20 minutes, the details have the middle day.
- Rates are before the Bazaar tax, like every counter here: 1.25% or less, the same for nearly everything.
- The Hollows and Mineshafts count awake time there. Fishing in the Hollows stops the automatic mining clock.
  Elsewhere a block mined or a payout marks the work. Commissions and powder have no coin value.
  Saved days keep their original totals and areas. Ore income starts with the first new gain.

Three one-hour checks by hand use example prices before tax and steady mining from minute zero to minute 60.
No single payout reaches the luck cap. These are examples, not live rates.

| Player | Hand calculation | Earnings for the hour |
| --- | --- | --- |
| Mithril | 120,000 raw at 800 per enchanted / 160 = 600,000 | Dwarven Mines 600,000, exact even if all 750 enchanted are made on the way |
| Titanium commission | 48,000 Mithril at 5 plus 1,600 Titanium at 100 = 400,000 | Dwarven Mines 400,000, exact. No extra coins for turning in the commission |
| Umber | 96,000 at 20 = 1,920,000 | Tunnels 1,904,000 if a Forge claim hides one 30-second sack of 800. Short by 16,000 or 0.83% |

Kept per profile and day for 60 days, in the label `paid` of the tracker `everyday.earnings`. Values: `earned.pays_best` and
`earned.pays_best_rate` (last 30 days), `earned.goal_left`. A new money counter goes into `Earnings.SOURCES` and into `PayActivity`, with the longest
gap that still is one stretch, or into `Earnings.ASIDE` with the reason. `PayTest` stops a counter that is in neither.

### Periods for every tracker

`Tracker.amount(TrackPeriod, counter)` and `activeTime(TrackPeriod)` (experimental) answer for every counter in the mod. Days follow
the computer's clock and time zone; a mayor's term follows the SkyBlock calendar. Totals never depend on the clock, but setting
it to another day starts the periods it left over. Only the current day, week, month and mayor are kept, so a profile file holds at most four more numbers per
counter. Periods begin with the version that brought them. A session reset leaves them alone; `replace` clears them.
## Collection progress (`everyday.collections`)

Open the page of a collection, such as **Sand Collection**, or type `/sbu collection sand`. While you gather it, a
card shows how much is left to the next tier, the time at your rate, and with the details key the rate and the first
reward. It leaves three minutes after the last gain. Nothing shows before you opened or named one.

- `/sbu collection sand 1m` sets an amount of your own, also past the last tier. One quiet notice when it is reached.
- `/sbu collection` names the closest tiers, `/sbu collection off` forgets the chosen one.
- Beside **Collections** and each category page, **Closest tiers** lists the unfinished ones, the fullest first.
  Pages you have not opened yet are missing there.

The menu is always right. Between two looks we add what you pick up and what sack messages report, and mark the
amount with `~`. Enchanted items count only as far as raw ones went into them, so a compactor counts once and an
enchanted drop not at all. Items from co-op members and minions, Gemstones and boss kills show up at the next look.
A finished co-op collection has only rounded amounts in its category page; its own page has the exact number.

| Setting | Default | Effect |
| --- | --- | --- |
| `which` | `chosen` | `unfinished` shows any unfinished collection that grows |
| `panel` | on | Closest tiers beside the menus |

Values under `collecting.`: `name`, `have`, `left`, `percent`, `per_hour`, `seconds`, only while the card has something
to show. Trigger `collecting.goal_reached` with `collection` and `amount`.

### Not verified yet

The menu text comes from our recording of 2026-12-14. Check live: the count against the menu after a sack message, with
a Personal Compactor, and whether Hypixel really leaves enchanted drops out (SkyHanni assumes the same).
The tab list can show a `Collection:` section (SkyHanni TabWidget.kt); record its rows, they would keep the number exact.

## SkyBlock XP left (`everyday.level_tasks`)

Beside **Ways to Level Up** and its category pages, one list of the tasks with the most SkyBlock XP left, and the sum.
These are Hypixel's own numbers. Tasks without a maximum have none. If that menu's
**Hide Progress Bars** button leaves the numbers out (not recorded), the list stays away. `rows` (8) sets its length.

On **Tasks ➜ Consumables**, the cheapest SkyBlock XP comes first. Each row gives the food, how many more to eat,
their total cost and coins per remaining XP. The header counts the whole category. **Next page not read** means
the ranking covers only the icons seen so far. Turn the page to compare both lists. Returning to Ways to Level Up,
closing the menu or warping forgets the visit.

The icon supplies the item ID, XP per use and progress. Divide the remaining XP by the gain and round up.
Bazaar totals walk the sell offers when they cover the order, otherwise they use instant buy times quantity.
Auctions use the usual BIN safeguard against an inflated listing. **Craft** marks a cheaper recipe estimate.
**No price** comes last. With no usable quotes, or on Ironman, Stranded or Bingo, the usual XP list stays.
Bazaar prices expire after one hour and auction prices after twelve. The first page is recorded (2026-12-14).
Check the second page title, menu transition and partly eaten progress live.

## Griffin pet check (#400)

`everyday.griffin_check` is on by default in the Hub. Legendary is the default target because
it unlocks the full creature pool, including the Sphinx and Minos Inquisitor. Mythic passes too.
The card shows your pet and minimum while a ritual spade is in your hotbar (ready) or in
your hand (digging). A burrow keeps you digging for 60 seconds and confirms the ritual for
10 minutes. An inactive spade reply clears that evidence.

The mayor perk covers Diana as mayor, minister and Jerry’s borrowed mayor. With the mayor
panel off, the election snapshot still covers mayor and minister. An unread Jerry turn or
missing election permits checks only while digging. The last pet comes from profile history,
then tab, Pets menu or pet chat updates it. An unknown pet or unknown Griffin rarity gives
only a menu hint. Explicit dismissal, another pet or insufficient rarity can trigger a local
line and ping, and a title if you turn it on. Nothing sends a message or command to the server.

SkyHanni accepts any Griffin and repeats chat while the spade is held. Skyblocker offers
burrow waypoints and SBO checks gear in a menu. Here the live rarity check waits for
Autopet, warns once per problem and repeats only after the cooldown if it persists.

This check excludes burrow guesses and waypoints, a Diana tracker, other loadout checks,
Autopet rule reading and other event pets such as Hoppity’s Rabbit or Year of the Pig pets.

### Settings

All settings use the `everyday.griffin_check.` prefix and apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `min_rarity` | `LEGENDARY` | Minimum rarity name. Invalid names fall back to Legendary. |
| `extra_spades` | empty | Comma-separated item ids in addition to Ancestral, Archaic and Deific spades. |
| `grace` | 3 | Seconds to wait for Autopet on a new problem, pet change or first dig (0–15). |
| `cooldown` | 60 | Seconds between reminders for the same problem (10–600). |
| `warn_on_ready` | off | Allow alerts with the spade in the hotbar alone. |
| `title`, `sound` | off, on | Independently enable the two-second Griffin title and ping. A small line always shows. |
| `hud`, `hud_always` | on, off | Show the card while checking. The second switch keeps it visible even when the Griffin passes. |

### Values and triggers

| Value | Meaning |
| --- | --- |
| `diana.ritual_active` | Boolean, absent when unknown. |
| `diana.spade_held` | Whether a ritual spade is selected. |
| `diana.griffin_ok` | Whether the pet meets the minimum, absent if unknown. |
| `diana.griffin_rarity` | Uppercase summoned Griffin rarity, absent if unavailable. |
| `diana.pet_verdict` | `idle`, `ok`, `no_pet`, `wrong_pet`, `low_rarity` or `unknown_pet`. |

Each alert fires `diana.wrong_pet` with `verdict`, `pet`, `rarity` and `stage` (`ready` or
`digging`). A correction while digging fires `diana.griffin_ok` with `pet` and `rarity`.
`diana.burrow_dug` fires for each dig or finish line with numeric `index` and `length` when shown.

### Not verified yet

Run `/sbu record` in the Hub during the ritual. Dig two burrows, one with another pet
and one with a Griffin, and capture a chain finish. Let Autopet swap if possible and
compare its delay with `grace`. Check both burrow messages, tab Pet rarity, spade names
and the proposed ids `ANCESTRAL_SPADE`, `ARCHAIC_SPADE` and `DEIFIC_SPADE`. Record a
right-click outside the ritual to confirm the inactive reply.

## Wrong pet still out (`everyday.pet_check`)

One line when a pet for gathering is still out from before:
`Elephant is still out · your usual dungeon pet: Ender Dragon`. On by default.

- **When:** 8 seconds into a dungeon or Kuudra, 8 seconds after the first Slayer quest of a stretch, and after a steady minute of XP
  in Farming, Mining, Foraging or Fishing (at least four gains, never more than 40 seconds apart). Autopet and your own swap come first.
- **Learned from you:** the pet that is out 90 seconds into a round is noted for that activity, the last ten rounds per profile. There
  is no line before the first noted round, and none for a pet you had out there in one of them. A pet you keep out after the line is
  noted too, so the line does not come again.
- **Quiet for** every pet that is not a gathering pet, for one of the skill you train, for one that gains from every skill, for one with
  Exp Share, for a pet we do not know, and while two skills are trained at once and the pet fits one of them. Also when your usual
  pet there is itself a gathering pet of another skill: you level them on purpose.
- **Once per round.** A run is one round, also after a rejoin. Slayer quests and gathering go on after a pause under ten minutes.

The skill of each pet is `api.item.PetSkills`. Nothing is switched for you.

**Not verified yet.** The pet is read from the lines, menu and tab widget the [pet card](#active-pet) uses. How long Autopet takes on entering a run was not
measured: 8 seconds is a guess on the safe side.

### Autopet rules (`everyday.pet_check.rules`)

Beside the Autopet page (Pets → Autopet) stands a small panel, only when something is certainly wrong or missing. We never change a rule or a pet.

| Row | When |
| --- | --- |
| `#1 Flying Fish` · Off | The page says `RULE IS DISABLED!`. Marked when it is your usual pet somewhere |
| `#1 Squid` · Not in your Pets | Every page of the Pets menu was read in the last 10 minutes, in one order and without a search, none has a pet of that name, and it was not out since |
| `#1, #3` · Same trigger | Two rules that are on, with the same trigger and different pets: both swap, one right after the other. Only without exceptions, because those can make them take turns |
| `#1 Squid` · Exceptions cancel it | "Not in" two islands on one rule (each must be true, says the wiki), or "in" and "not in" the same one. Not for the Glacite Tunnels, which lie inside the Dwarven Mines |
| `Fishing: Flying Fish` · No rule | Your usual pet in at least three of the last ten noted rounds, and no rule has it. Only when you use different pets, and there is room for a rule or one above to replace |
| `Ghoul, Squid` · Undone at once ×6 | Autopet swapped between these two within a second, five times or more in the last 30 minutes |

- **Unknown triggers are never judged.** A recording has four kinds: a fishing hook, an area entered, a slayer quest and a slayer boss. Two rules
  on the same skill's XP are not named until a recording shows that text: then add it to `AutopetPatterns` and `Rule.known()`.
- We say that rules clash, never which one wins. Which rule made a swap is not in the plain chat line, so the last row names pets.
- **The line above names the rule** when that is certain: `· Autopet rule #1 is off`, or for a fishing hook and a slayer quest `did not swap` or
  `has exceptions`. The rules are those of your last look at the page, per profile.

**Not verified yet.** The page with four rules is from a live recording. The words of an exception are not: if ours are wrong, that row never shows.

## SkyBlock XP (#415)

`everyday.skyblock_xp` is on by default on SkyBlock, rated SAFE. Hypixel already
announces gains and levels, so chat and the level title are off. With `chat` on `grouped`, a
collection rush leaves one line in local chat, for example `+14 SkyBlock XP · Collections ×3, Fairy Souls · 59/100`.
Hover for each individual gain, session XP and XP left to level. Repeated action bars count
once while the segment stays unchanged. After it disappears, even an identical gain counts
immediately. Nothing is sent to the server.

The card below the skill tracker wakes on session XP changes. It shows level progress,
session XP and the two largest sources. After a minute of tracker activity it can show
XP/hour and estimated time to level. Rates refresh on events. Open HUD details for folded rows.
Each level takes 100 XP. The next unlock shows XP left to the Community Shop (3), Garden
and Wardrobe (5), auto-pickup (6), Bazaar (7), level ranking (10), Wizard Portal (12),
Book of Progression (25), then prefix colours every 40 levels through 480.

### Settings

All keys start with `everyday.skyblock_xp.`.

| Setting | Default | Effect |
| --- | --- | --- |
| `chat` | `off` | `grouped` for one line per burst, `each` for each gain, `level_up` for level-ups alone or `off` for silence in chat. |
| `group_seconds` | 3 | Wait 1–30 seconds after the last gain. A burst lasts at most 20 seconds. |
| `min_xp` | 0 | Minimum single gain to start a line (0–1000). Smaller gains count and join a qualifying burst. |
| `hover` | on | Show the breakdown on hover. |
| `level_title` | off | Show a three-second level title even with chat off. |
| `sound` | off | Play the local level-up chime. |
| `hud` | on | Show the activity card. |
| `next_unlock` | on | Include the next unlock on the card. |

### Values and rules

Under `skyblock_xp.`, read `last`, `last_reason`, `session`, `per_hour`, `progress` (0–99),
`to_next`, `level_ups` this session and `next_unlock`. Unknown progress, distance and unlock
are cleared. The level itself is the existing `skyblock.level`. A profile change discards
pending chat and resets the session. The tracker keeps totals per profile and source.

- `skyblock_xp.gained` fires immediately for each gain with `gained`, `reason`, `session`
  and, when shown, `progress` and `needed`. Tab updates alone never fire it.
- `skyblock_xp.level_up` carries `session_levels` and, when known, `level`. A fraction
  wrapping and the tab reporting the same level count once.

This feature leaves the vanilla XP bar and scoreboard alone. It does not read SkyBlock
Leveling, Ways to Level Up or chat level-up messages. Finding the cheapest next XP is
separate work. There is no cross-session history beyond tracker totals.

### Not verified yet

Use `/sbu record` while handing five Fairy Souls to Tia, reaching a collection tier or
adding an Abiphone contact. Check the exact segment text and position, whether the reason
always appears, how long it stays and whether simultaneous gains appear separately or
as one sum. Capture the SB Level line under Profile and check for a server chat message
on level-up for a possible future reader.

## SkyBlock Level bar (#492)

**SkyBlock Level** shows your level, a fraction such as `45/100` and a slim meter six pixels
to the right of the vanilla XP bar. Each level takes 100 SkyBlock XP. Hold the details key
for XP remaining, the next known unlock and a hint when the reading is saved. The strip
wakes on level or progress changes and fades after inactivity. Move it, resize it or set
it to Always in the HUD editor.

**Inside the game's bar.** Turn on `in_xp_bar` and the vanilla experience bar shows your
SkyBlock level and its progress instead, drawn by the game with its own sprites, so resource
packs and our look keep working. It starts off because enchanting and anvils cost vanilla
experience. While either menu is open the bar shows vanilla experience again. It always does
in the Rift, where the number is your time. Without a known level and fraction, or where the
hook does not apply, the bar stays vanilla. The strip works either way. With no reading or no island, the strip disappears.

### Settings

`everyday.skyblock_level_bar` is SAFE and on by default. These switches apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `hud` | on | Show the strip. |
| `in_xp_bar` | off | Fill the game's experience bar with the SkyBlock level. |
| `saved` | on | Remember the last complete reading per profile. Switching off leaves stored data alone. |
| `menu` | on | Read SkyBlock Leveling in the SkyBlock Menu and the first item with both lore lines in the Leveling menu. |
| `next_unlock` | on | Show the next known unlock in details. |
| `hide_rift_dungeons` | on | Hide in the Rift, Dungeons and Kuudra (`rift`, `dungeon`, `kuudra`, `kuudras_hollow`). |

### Values and rules

Rules can read `skyblock_level_bar.level`, `.progress` (0–99), `.to_next`, `.fresh` and
`.source` even when the strip is hidden. Unknown values clear on a profile switch. Once
the profile ID arrives, a saved reading appears in a neutral tone with `source=saved`
and `fresh=false` until live data confirms or replaces it.

The strip reads `skyblock.level` and the SB Level fraction in tab (`tab`), both menus
(`menu`) and every action-bar gain carrying a valid fraction (`action_bar`). A wrap
advances the known level even with the tab widget hidden. With only a fraction the
heading reads **SkyBlock XP**. A level alone shows without a meter.

The strip works independently of `everyday.skyblock_xp`, which owns level-up triggers
and alerts. It sends nothing to the server and produces no chat, titles or sounds.

Prefix-colour tinting needs a theme tone
or token. Cross-session history and graphs, finding the cheapest XP in Ways to Level Up
and menu slot text are outside this feature. The items module owns slot labels.

### Not verified yet

Use `/sbu record` to capture both the SkyBlock Menu and SkyBlock Leveling menu. Check
the exact item names and lore for `menu.skyblock_level_bar.level` and
`menu.skyblock_level_bar.xp`. Record a gain with SB Level visible in tab and another
with it hidden, then relog to check the saved reading gives way to live data. Check
hotbar spacing at GUI scales 2, 3 and 4 with the offhand on each side.

## Confirmation prompts (#422)

`everyday.chat_confirm` is SAFE and on throughout SkyBlock by default. There is no card of its own (Marc, 2026-12-30:
"there should be the ability to more easily click the option you want but we dont ever need these big pop ups"): the
answers stand in the small [NPC dialogue box](design/overhaul/design-language.md), under what the NPC said, one row each
or side by side when they are short, up to six. Long ones are cut with "…"; the line in chat stays whole and clickable.

### Answer with a key

- **Number keys.** While you talk with an NPC, the number beside an answer gives it. The keys are those of the hotbar
  slots, so a changed binding shows as it is. You talk with an NPC when you clicked them or answered them, for a minute,
  also after a menu of theirs. A number without an answer still picks its hotbar slot, and so do all of them once the
  question is gone. `numbers` turns this off.
- **Yes and No keys.** **Answer Yes** and **Answer No** in Controls, both unbound at first, answer every question with a clear yes or
  no, also an Abiphone call (first 20 seconds) and a question you did not ask for. Those never take the number keys, and
  without a bound key they show nothing: only chat, and a ping for calls and play again offers.
- **Mouse.** With the chat open, click an answer in the box.
- **It is the server's own command.** The platform reads it from the bracket's click in the chat
  packet itself and runs it once. A line written by a player, this mod or another mod has no answer.
  Only `/chatprompt`, `/selectnpcoption` and `/cb` count, so party invites, trades and payments never do.
  A choice may also carry the game's own click packet (Skyblocker sends these since December 2026): the key sends exactly that one.
- **Nothing you have not seen.** The answers must have been in view for 0.4 s; an earlier number is a hotbar key. That
  starts over when the question, its commands or your key binds change. A held key counts once.
- **Twice when it can cost you.** If the question, its hover text or the last NPC lines mention coins, a
  trade, a price, a loss and the like, or no question was found, the first press marks the answer "Again:" for 5 s and the
  second gives it. No always takes one press, and so does a click.
- **Out of the way.** The box goes when an answer is given (also by a click in chat), a menu opens, you are hit, hit something or walk off,
  and with Enter or Escape. It then stays away; the chat still has the question. Nothing shows in a dungeon, Kuudra or slayer boss fight.
  A question that comes during a menu waits for its end.

The subject is the caller or question. When the question is missing, it uses the latest NPC name and text from
the last four non-prompt lines, shortened to 48 characters, or the offer type.
For a pickup prompt, a nearby Abiphone header supplies the caller's name. It can arrive after
the first ring. Without a name the subject says Call. Further rings from
the same caller keep the original deadline. Hoppity shares one ping with the call warning.
A newer prompt replaces the old one. An identical line within three
seconds of opening, after the same question, leaves the timer and count alone.
We infer offers from keyed text shapes and sender prefixes, rejecting player chat.
Hover text can help exclude invitations.

Rules, timers and features cannot answer. A feature only names the line, its labels and which mean
yes and no (`api.command.PromptKeys`, experimental). It never sees a command.

### Settings

All settings start with `everyday.chat_confirm.` and apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `hud`, `numbers`, `sound` | on | Show the answers in the box, let the number keys pick them, ping for calls and play again offers. |
| `window_seconds` | 30 (5–120) | Local estimate of how long the offer lasts, measured from opening. |
| `remind_seconds` | 0 (0–60) | One small line with this many seconds left. Zero turns the reminder off. |
| `yes_no`, `options`, `calls`, `requeue` | on | Watch confirmations, NPC choices, Abiphone calls and repeat runs independently. |
| `ignore` | empty | Skip offers containing any comma-separated word in the subject or line, ignoring case. |

### Values and triggers

Rules can read `chat_prompt.open` and `chat_prompt.session` (offers seen this
activation). While open, `chat_prompt.kind` is `yes_no`, `options`, `call` or
`requeue`. The other live values are `chat_prompt.subject`, `chat_prompt.choices`
(joined with ` / `) and `chat_prompt.seconds_left`. Closing clears these details.

- `chat_prompt.shown` carries `kind`, `subject`, `choices` and the boolean `replaced`.
- `chat_prompt.closed` carries `kind`, `subject`, `open_seconds` and `reason`.
  Reasons are `answered` (by key or click), `expired`, `replaced`, `world_change` (island, server
  or profile switch) and `disabled`. Replacement closes the old offer first.

### Not verified yet

Run `/sbu record` while taking a Trevor hunt, talking to an NPC with options,
receiving an Abiphone call and finishing a dungeon as party leader. Also check
Kuudra requeue. Capture each exact choices line, whether the question shares it,
bracket hover text, validity time and whether calm chat merges repeats. Answer
each kind once by key. If a choice shows no key, its click is
not one of the three commands. Requeue commands are unknown, so requeue has no key.

Marking the chat line itself is not done. Party invites have [their own card](#party-invites-everydayparty_invite); trade and duel invites stay separate. Calm chat already keeps them.

## Timers (#497)

Use a stopwatch to time a route or a countdown for a four-minute mining test.
Each of the three slots can do either job. Known events, ability cooldowns,
potion effects, Time Tower, barn fishing, boss timers and dungeon splits stay
in their own features.

Timers use real time, so lag and skipped ticks do not stretch a run. Repeats
start at the previous deadline and catch up at most ten zero events per update.
Runs continue across islands, servers, limbo and Hypixel lobbies. Leaving
Hypixel for more than a minute, disabling the feature or restarting the game ends them. Bests persist.

With **Flash the taskbar too** on, a countdown you start by command, click or setting flashes once
when it announces zero. Warnings, automatic repeats, chat or trigger starts, laps and stopwatch bests
stay quiet on the taskbar. Pausing and resuming an automatic timer does not make it a manual one.
Everything is local. Timers send nothing to the server and draw nothing in the world.

### Controls

Add **Timer A**, **Timer B** or **Timer C** in `/sbu hud` and move each card
where you want it. All three are hidden by default. Open chat to see idle
cards. Click to start, pause or resume. Double-click within 400 ms to reset.
Running and paused cards stay visible outside chat. A finished card stays
for ten seconds.

In `/sbu settings timers`, press `toggle` for the same single-click action,
`finish` to record a running or paused stopwatch or clear a countdown, and
`reset` to discard a run. These switches turn themselves off. A pause alone
does not save a best.

**Typed or on a key.** `/sbu timer` lists the three timers. `/sbu timer 4m` starts the first free
countdown, and `start`, `pause`, `lap`, `finish` and `reset` take a letter or the timer's own name:
`/sbu timer start b 90s`, `/sbu timer pause gem run`. Lengths read `90s`, `4m`, `1h30m`, `4:00` or
`1:02:03`. A length turns the slot into a countdown and stays its setting. `pause` also resumes.
Leave the slot out when only one timer runs. Two running timers ask which one you mean, and a
running countdown is never taken over unless you name it. Any of these can go on a command key,
for example `/sbu key set 1 sbu timer pause a`.

**Laps.** `/sbu timer lap` (or `split`) ends a lap of the running stopwatch, up to 99. One line gives its time
and the difference to the fastest lap before it, the card keeps the newest three with the fastest in
green, and after the run one chat line gives the fastest and the average. Hover it for every lap and its
split. Set `lap_on` to a trigger to take laps by themselves, such as
`dungeon.blood_spawned` for a split of the whole run. Laps survive a warp and clear with the next run.

To time the blood room, set C's `start_on` to `dungeon.blood_spawned` and
`stop_on` to `dungeon.blood_cleared`. To start B after another countdown,
set B's `start_on` to `timers.zero`. Trigger actions run on the next tick.
Each slot ignores its own events. For a chat countdown, set B's `seconds`
to 240 and paste part of the line into `start_chat`.

### Settings

`everyday.timers` is enabled by default on Hypixel. Its five switches default
to on. `tenths` shows fractions below one hour. `zero_alert` and `best_alert`
announce countdown ends and new records. Turn off `title` to use a local line
instead, or `sound` to silence cues. A warning and a stopwatch finish each
show a local line.

Under `everyday.timers.a.`, `.b.` or `.c.` choose the following.

| Setting | Effect |
| --- | --- |
| `name`, `mode` | Blank names use Timer A, B or C. A and C start as `stopwatch`, B as `countdown`. Changing mode resets the run. |
| `seconds`, `warn_seconds`, `repeat` | Length is 1–86400 seconds, initially 60, from the next fresh start. Warning is 0–3600 seconds before zero, initially 0 (off). Repeat starts off. |
| `best` | Choose `fastest` (default), `longest` or `off`. Stopwatch runs under one second never qualify. Bests are separate by profile, name and kind. Returning to an earlier name restores its best. |
| `lap_on` | Enter a trigger ID that ends a lap of a running stopwatch. |
| `start_on`, `stop_on` | Enter a trigger ID. Invalid names show a hint. A stop finishes a stopwatch or resets a countdown. |
| `start_chat`, `stop_chat` | Match part of a chat line, ignoring case. Text shorter than three characters and lines starting with `[SBU]` are ignored. |
| `restart` | Off by default. Turn on to let another matching start replace a running attempt. All four automatic inputs start blank. |

Best keys use lowercase letters and digits, replace runs of other characters
with an underscore and keep the first 40 characters. Matching keys share a
best. Unnamed slots use their letter. Until the profile is known, bests use
the `unknown` profile.

### Values and triggers

Replace `a` in `timers.a_state` with `b` or `c` for the other slots.
States are `idle`, `running`, `paused` and `done`. The same prefix gives
`timers.a_name`, `timers.a_seconds` (elapsed or remaining, absent when idle),
`timers.a_runs` (fresh starts this session), `timers.a_last_tenths` and
`timers.a_best_tenths`. Last and best appear when available. Turning bests
off clears the best value without deleting the record.

Every trigger carries `slot` and `name`. When present, `source` is `click`,
`setting`, `trigger`, `chat` or `command`.

| Trigger | Additional fields |
| --- | --- |
| `timers.started` | `mode`, `seconds` (length or 0), `resumed`, `source` |
| `timers.paused`, `timers.reset` | `tenths`, `source` |
| `timers.lap` | `lap` (its number), `tenths`, `total_tenths`, `best` (faster than every lap before it), `source` |
| `timers.finished` | Stopwatch `tenths`, `best`, `previous_best_tenths` (−1 if absent), `source` |
| `timers.warning` | `seconds_left` |
| `timers.zero` | `seconds`, `repeat` |

**Outside this release.** A chat-field hint via `TextInputs` would risk
sending the text to the server on a second Enter. Automatic starts match
trigger names only. Rules can filter fields such as dungeon floor but cannot
start timers. Extra slots, mining scores (blocks or powder),
resuming after a game restart and party sharing are out of scope. Sharing
would always require a player action.

### Not verified yet

- Check that open-chat clicks do not conflict with chat and that a 400 ms double-click feels comfortable.
- Confirm that `[SBU]` alert lines never reach `ChatReceived`.
- Confirm that a live server swap keeps the feature active.

## Inventory HUD

Turn on `everyday.inventory_hud` in settings or in the setup tour (`/sbu tour`, Inventory). The inventory then
stays on screen while you play, as a see-through copy of its slots. Move, resize or hide Inventory, Armor and
Equipment independently in `/sbu hud`. Each has a preview. The vanilla hotbar and bars stay in place.

| Setting | What |
| --- | --- |
| `.mode` | Always (default), only when nearly full (`.threshold` free slots), or while HUD details (Left Alt) is held |
| `.look` | See-through slots (default), a HUD card in the style of the others, or only the count and a bar |
| `.background`, `.items` | How solid the slots (0 to 100 %, 0 for the items alone) and the items (10 to 100 %) are. Numbers stay readable |
| `.shape`, `.hotbar` | Wide or tall (each row a column), with or without the hotbar's nine slots |
| `.rarity`, `.free_slots` | Slots in their item's rarity color; a line with the free slots. Both off |

- Slots and items are the player's own stacks (`Element.ItemIcon.SLOT`), so durability, cooldowns, dyes, a resource
  pack and `/sbu look` show as in the real inventory. Armor too; equipment comes from its menu.
- Armor and Equipment take the same look and opacity.
- The game cannot draw an item see-through by itself: `ClearItems` (platform) changes the colour its picture is copied
  to the screen in. If that hook is missing, items are solid. Any card may use it: `ItemIcon(id, size, opacity)`.
- `Ui.slots` (experimental) draws such slots for any card; `ColorRef.withOpacity` gives a theme colour its own strength.
- Changes settle in batches of five ticks.
- Armor runs from helmet to boots. Equipment runs from necklace through cloak and belt
  to gloves or bracelet. Each card defaults to showing a gap while a known slot is empty
  and showing swaps for five seconds. Choose Always separately for each. A fully empty
  card stays hidden. The first reading after a warp sets a baseline.
- Armor and Equipment start side by side under the chat, Inventory beside the hotbar at the right; on a
  screen too narrow for that it moves up, never over the bars.
- Open Stats & Equipment or the equipped set in Equipment
  Sets. These are the last menu readings, so reopen after a change. Unknown slots never
  count as missing. Readings follow the equipment island settings and clear on profile
  change. The HUD ignores equipment inferred from chat.

Only stacks identified by the SkyBlock item reader show and count. The hotbar, offhand and armor
never affect the 27-slot count. The separate [full inventory warning](#full-inventory-515)
counts 36 slots including the hotbar. This HUD adds no alerts or server actions.

## Full inventory (#515)

The [Now line](#now-line-everydaynow) says `Inventory  full` when no slot is free. The Inventory space card near the hotbar says the
same, for whoever adds it in `/sbu hud`. By default, three free slots or fewer gives a small line above the
action bar and a ping after half a second. At zero, "Inventory full" warns once, even during the
low warning's cooldown. If already full when the first warning is due, only the full warning plays.

The count covers SkyBlock stacks in your hotbar and main storage (slots 0..35). Armour and
offhand are excluded. Snapshots update only while no screen is open and resume after closing
a menu. The chip and values follow the latest reading immediately. Only the warning waits.
If a stack on its way to a sack takes you across the line and leaves before the window ends,
the warning is cancelled. The delayed `[Sacks]` summary and sack contents play no part.

This is a local, SAFE feature. It sends nothing to the server, never drops or sells items,
and never opens menus. It does not count backpack or Ender Chest space, predict what fits
in sacks or read raw vanilla slots.

### Settings

`everyday.full_inventory` is on by default. Its settings apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `threshold` | 3 | Warn at this many free slots or fewer (0–35). At 0 only a full inventory qualifies. |
| `rearm` | 2 | Require this many slots above the threshold before another low warning (1–35). Full re-arms at this many free slots. Choose a reachable sum for repeated low warnings. |
| `settle_ticks` | 10 | Wait 0–100 ticks for a sustained crossing. Zero warns immediately. After a low warning, reaching zero starts a fresh wait. |
| `cooldown` | 30 | Minimum seconds between warnings of the same kind (0–600). |
| `full_alert` | on | Use the separate full warning at zero, including with threshold 0. Off uses only the normal low warning if armed. |
| `title`, `sound`, `hud` | all on | Switch the three-second line, sound and card independently. The card is off until you add it and shows only when no slot is free. |
| `skip_islands` | empty | Comma-separated island ids such as `garden,dungeon`. Ignores case and surrounding spaces. |

### Values and rules

`inventory.empty_slots` and `inventory.used_slots` are whole counts. `inventory.low` means
at or below the threshold and `inventory.full` means zero free. All four are absent until
a snapshot arrives and clear on profile changes or when switched off.

- `inventory.low` supplies `empty` and `threshold`. `inventory.full` supplies `empty` (zero).
  Both work with title and sound off.
- `inventory.cleared` supplies `empty` once when enough space returns after either warning.
  With defaults, going from three free to four and back stays quiet. Five re-arms low.

Warps preserve the warning state. Skipped islands still update values and track crossings,
but hide the chip and suppress all three triggers and both warnings. Leaving while low
does not replay a missed warning.

### Not verified yet

Use `/sbu record` or the guided playtest to check the following.

- Farm or mine with a sack for the drop. Does a sack-bound stack ever touch a slot, and
  are ten ticks enough for it to leave?
- Fill to three free and then zero with non-sack drops. Drop and pick up one item at the
  threshold, warp while full and open and close a menu while low. Check for repeat warnings.
- Plain vanilla stacks without SkyBlock data count as empty. Check whether any appear in
  play. If they do, a follow-up platform event could report the raw empty-slot count.
- Check the chip beside the hotbar at GUI scales 2, 3 and 4.

## Rare drops (#576, `everyday.chat_alerts`)

Every drop also fills the collection log: [collection-log.md](collection-log.md).

A drop on any island updates your profile history, including drops below your alert level.
The observed `chat.everyday.rare_drop` key reads RARE, VERY RARE, CRAZY RARE, INSANE,
PRAY TO RNGESUS and PET DROP! lines. It separates counts such as `(2x Foul Flesh)`,
`Mutant Nether Wart x9` and `You dropped 48x …!` from the name. It also handles square
brackets, Diana digs, optional icons and Magic Find, and pest bonuses. A pest name in
parentheses stays part of the item. Lines containing a colon are ignored.

### Choose what interrupts you

All settings below start with `everyday.chat_alerts.`. Set `drops` to `off`, `rare`,
`very_rare` (default) or `crazy_rare`. Pets have their own `pets` switch (on).
`always` and `never` take comma-separated exact item names, ignoring case. Both start
empty. With the feature off, the Collection log and Diana still count every drop.
A name on both lists stays silent. With `very_rare`, a VERY RARE item that also
dropped in the last 15 minutes and is known to be worth under 500,000 coins stays silent: a slayer grind gave a notice
and a sound every minute. `rare`, `always`, pets, dyes and CRAZY RARE or higher are not held back. Nothing is held back with `line` on or your own `title_text`. These settings gate the title, sound and
local line together. Rules still receive every drop.

- `title_text` defaults to `{name}{doubled_text}`. The title lasts three seconds. Pets and CRAZY RARE
  or higher ring a bell. Other announced drops ping. If the collection log shows its banner for the same
  drop, the banner stands alone. Items on `always` and your own `title_text` still get the title.
- Turn on `line` (off by default) for a local message. Its `line_text` starts as
  `{name}{count_text}{doubled_text} · #{total}{ls_text}{value_text} · {gap_text}`.
  Hover for lifetime quantity, lootshared quantity, first date, shortest and average
  intervals, best and average personal Magic Find and known coins.
- Add **Rare drops** in the HUD editor. It starts hidden. `card_rows` shows 1–10 recent
  drops (default 5) with quantities, values when available, a Shared mark for loot share and ages.
  The title line totals this session's drops and known value.

- `animation` (off by default) shows the dropped item across the screen the way the game shows a totem, for every
  drop the settings above announce. Never in a dungeon or against Kuudra. While your slayer boss or another boss
  stands beside you it waits one second, since a drop is told as the boss dies, and stays away if the fight goes on.
  Another player's slayer boss does not count. It plays no sound of its own. An item whose picture is unknown shows
  as a nether star.

### Full names

A pet's rarity is only the colour of its name. The title, the lines and `{name}` say it
in words (`EPIC Slug`), and the price is the one for that rarity. A plain
`RARE DROP! Enchanted Book` waits up to a second for the book and becomes
`Enchanted Book (Smite VI)`, with its own history and price. Today's
`RARE DROP! Baby Yeti Pet` counts as a pet drop.

`full_names` (on) writes the same words into Hypixel's line, as it does for pets you
catch, claim or get from Oringo and for the ones others obtain. Two unnamed books at once
stay plain in chat, because which line is which would be a guess.

### High Class Archfiend Helmet

While you wear it, a drop waits a quarter of a second for the helmet's line. A doubled
drop counts twice. A deleted one is left out of the history, the value and every
`drop.rare` rule, and shows one small line (`Isopod Husk deleted · 1.2m`) where the drop
would have had a title. The Rare drops card gets a row with this session's doubled and
deleted drops and the coins won or lost. The slayer, ghost, Zealot, rune, Scatha, pest,
fishing area, Treasure Dye and Diana trackers follow the helmet too (`api.skyblock.HelmetDrops`). A warp
during the wait counts the drop as kept, for the place it fell in.

### Dyes

`WOW! … found a … Dye!` and `SUPER WOW! … lootshared a … Dye!` count when the player is
you. Other players' dyes are ignored. The Treasure Dye keeps its fishing notice.

### History and placeholders

The `everyday_drops` tracker keeps the last 20 lines and 512 most recently dropped
item names per profile across restarts. Each item keeps its first and last timestamps.
Gaps use elapsed wall time, including time offline. Evicting an item starts its history
over on the next sighting. `/sbu tracker reset everyday_drops` clears session counters
and keeps the book and lifetime totals.

A drop within three seconds after `fishing.lootshare_received` counts as lootshared.
It fires with `fishing.lootshare` off too, and even without a matched mob,
except in dungeons and Kuudra (`dungeon`, `kuudra`, `kuudras_hollow`). Shared drops
and missing readings leave both personal Magic Find statistics unchanged.

Each `drop.rare` trigger includes the current drop in its totals. Use these fields in
rules and in the three templates. Missing numbers are omitted.

| Fields | Meaning |
| --- | --- |
| `kind`, `rarity`, `line` | Full label including DROP!, lower snake case rarity, original plain line |
| `item`, `count`, `item_id` | Clean name, quantity (default 1), resolved ID when known |
| `name`, `pet_rarity` | Full name (`EPIC Slug`, `Smite VI`), a pet's rarity |
| `doubled`, `named_by_item` | The helmet doubled it (already in `count`), a book named by the item that arrived |
| `magic_find`, `bonus` | Magic Find and separate numeric bonus such as Farming Fortune |
| `price`, `value` | Known unit price and quantity times price at drop time |
| `total`, `ls_total`, `session` | Item quantities on this profile, lootshared subset, this session |
| `lootshare`, `first` | Shared drop and first sighting flags |
| `since_seconds`, `drops_since` | Time and other drop lines since this item, absent on first sighting |
| `best_magic_find`, `average_magic_find` | Personal readings for this item |
| `count_text`, `doubled_text`, `mf_text`, `ls_text`, `value_text`, `gap_text` | Templates only. Optional ×count, +% MF, LS and coins with spacing, then first sighting or elapsed time and intervening drops |

Try `{item} #{total} · {value:short}`. Formats are `short`, `comma`, `int`, `time`
(seconds), `percent`, `upper` and `lower`. In the three templates, absent fields
become empty, unknown names stay literal and blank settings use defaults. Output is
one plain line up to 256 characters.

Values for widgets and rules include `drop.session_count`, `drop.session_value`,
`drop.total_count`, `drop.last_item` and `drop.last_value`. Counts here measure drop
lines. An unpriced drop clears the last value. `drop.helmet_doubled`, `drop.helmet_deleted`
and `drop.helmet_net` cover this session. `drop.deleted` fires with `item`, `name`, `count`,
`kind` and `value`.

### Share by hand

With `share` on (default), type `!drop` alone in chat. The first Enter fills a local
`/pc` draft. Review it, then press Enter yourself to send. Only filling fires
`drop.share_filled` with `item`. Repeated text gets a warning. A stale drop or a draft
over 256 characters including the command gets no replacement. Sharing is SAFE under
[our rules](research/hypixel-rules.md) because drops, timers and rules never send chat.

Change `share_token` (default `!drop`), `share_minutes` (1–60, default 5) and
`share_text` (default `RARE DROP! {name}{count_text}{mf_text} #{total}`). Switching
profiles or restarting clears the share offer.

### Not verified yet

Use `/sbu record` for RARE, VERY RARE, CRAZY RARE, PET and, if available, INSANE
and PRAY TO RNGESUS. Include a kill with Magic Find and someone else's kill without it,
a counted drop (`(2x …)`), pest Farming Fortune, a Diana dig and a shared drop.
Check LOOT SHARE order and delay, whether 26.4 prefixes a private-use icon and
whether one drop can print twice. With the Archfiend Helmet on, check the order and delay of
its lines, and whether `x32` is the amount dropped or the amount after doubling. Run **Rare drop history** in the Hub playtest.

### Not in this run

There is no per-mob kill count or chance (slayer and Diana have separate trackers), dungeon RNG
Meter or chest tracking. Slayer meters use `chat.combat.slayer_rng`. UNCOMMON DROP!
and FLOOR DROP! shards, totem effects, a history browser, a `/sbu drops` command
(no feature command API) and automatic messages are excluded.

## Sounds (#551, `everyday.sounds`)

### Sound picker

Run `/sbu sound`, or press **Sounds** in `/sbu settings` under Everyday or after searching for sounds.
`/sbu sound find bell` opens it with a search.

- Choose an alert on the left (ping, level up, bell, rare drop, huge drop, mob, coins, warning). It shows
  what it plays now.
- Type to search every game sound, the built-in ones and your files, by id or by the game's subtitle
  (`experience gained`). Click one to hear it. The arrow keys walk the list and play each.
- Set volume and pitch, then **Use** (or Enter). **Default** gives the alert its own sound back.
- **My sounds** opens your sound folder. New files show up when you open the picker.

A new preview stops the last one, and closing the picker stops it too. Previews use the volume alerts have
and play even while alert sounds are off, with a note that says so. For one feature or
rule use `routes` below.

### Files and commands

Put short MP3, Ogg Vorbis or WAV clips in `.minecraft/config/skyblockultimate/sounds/`.
Run `/sbu sound list` to rescan and see files, skips and active routes. The library accepts up to
200 regular files of at most 4 MiB each. Links and subfolders are skipped. Use 1–64 characters
including the extension, with ASCII letters, digits, spaces, underscores, dots, parentheses or
hyphens. No leading dot, double dots, drive letters or path separators. Quote names with spaces.
A bare name gets `.ogg`. Keep decoded audio within 16 MiB.

Use `<cue>|game:<id>|file:<name>|none [volume] [pitch]` in settings, rule sound actions and
`/sbu sound play <spec>`. The five cues are `ping`, `level_up`, `bell`, `rare` and `warning`.
Game ids default to the `minecraft` namespace. Volume accepts 0–1 or a percentage, pitch accepts
0.5–2, and both default to 1. Values outside those ranges are clamped. Try these previews.

- `/sbu sound play bell`
- `/sbu sound play file:"rare drop.ogg" 70%`
- `/sbu sound play game:entity.experience_orb.pickup 0.6 1.5`

In `normal`, a feature or rule route wins, followed by the cue route and then the original
sound. A direct game or file choice has no cue route. Use `none` to silence a route.
`built_in` bypasses replacements and plays the original cue (ping for a direct file or game id).
`off` silences mod alerts and previews. Master volume multiplies the choice volume. Minecraft's
Master and UI sliders apply to both game sounds and local files, sampled at queue time for files.
A feature's own sound toggle still decides whether it asks for an alert.

A missing or unreadable file or unknown id falls back to the original cue, with one local warning
per name per session. A device failure disables file playback until restart. Scans run on setup
changes and on misses (at most once every 30 seconds for misses). The client decodes clips in the
background, caches up to 16 MiB and drops excess requests when busy. Nothing is sent to the server.

MP3 is read by our own small decoder, a Java version of the public-domain minimp3 (Layer III, every rate
from 8 to 48 kHz, mono and stereo). It drops the silence an encoder puts in front, so an alert starts at once.
It matches FFmpeg to within one step on 25 test clips.

### Values and rules

Use `sounds.mode`, `sounds.files`, `sounds.routes`, `sounds.route_errors` and `sounds.last`
(the last played spec, absent until playback). Disabling the feature clears them.
`sounds.missing` supplies `name` and `route`. `sounds.rescanned` supplies `files`.
A rule can use `sound file:"rare drop.ogg" 70%` directly.

### Settings

Search for sounds in `/sbu settings`. All keys start with `everyday.sounds.`.

- `enabled` defaults on. Disabling restores normal defaults with no overrides.
- `mode` defaults to `normal`. `volume` defaults to 100 (0–100).
- `ping`, `level_up`, `bell`, `rare`, `huge`, `mob`, `coins` and `warning` accept a spec. Leave blank for the original.
- `routes` accepts semicolon-separated assignments such as
  `dungeons.quiz=file:quiz.ogg 0.7; rule:drop=game:entity.player.levelup`.
  Invalid entries are skipped and named in chat.
- `warn_missing` defaults on. Turn it off to hide missing sound warnings.
- `flash` (off) flashes the taskbar icon while another window is in front, until you return. It covers
  your countdowns and reminders, party invites, full parties, upcoming Jacob's contests and private messages.
  Alert sounds listens for incoming private messages after chat filters, independently of chat styling and
  word alerts. Hidden lines and outgoing messages stay quiet. A burst flashes at most once every five seconds,
  even across warps.
  It is one switch for every feature that calls `Alerts.attention()`. That is for news the player waits for, never for a mob, a full
  inventory or anything else that tells someone away from the game when to act ([rules](research/hypixel-rules.md)).

### Not verified yet

On Marc's PC check MP3, Ogg and WAV loudness against both Minecraft sliders, pitch for all three formats,
and stutter during bursts. Click through the sound picker with game sounds and files, and check that each preview stops the last.
Confirm `entity.experience_orb.pickup` plays, an unknown id falls back
with one chat line, and no output device disables file playback without crashing. Check the
readability of `/sbu sound list` and `/sbu sound play`.

### Not in this run

Game sound muting
and replacement belong to fish-mute and performance. No repeats, positional sounds, pack sharing,
bundled audio or audio downloads.

## Legion and Bobbin' Time (#560, `everyday.distance_enchants`)

The Nearby card shows each worn enchant's count, cap and estimated bonus. Legion also
shows how many players you still need. A full set of Legion V gives +16.80% at 12 players
and +28.00% at 20. Bobbin' Time gives 0.2% Fishing Stats per level per bobber, up to five
bobbers. Five levels and four bobbers give +4.00%. The same amount applies as points
of Tracking and Magic Find on Sea Creatures. Silver Hunter Leggings with Bobbin' Time III
show +0.6 per hook in the 2026-12-17 recordings at 15-08-49 and 15-46-38.

By default each row watches entities only while you wear that enchant. Both use a 30-block
radius in three dimensions. Legion excludes you, invisible players and NPCs. It requires
a version 4 UUID and a player-list entry. Bobbin' Time counts live hooks including yours
by default. A body enters at 30 blocks or closer and stays counted through 31 blocks to
avoid flicker. Island and profile changes clear this memory. If capture fails, the card
says "Cannot count here" and clears the readings.
This applies to requested enchant rows only. Chumcap uses visible name tags independently.
Bobbers with a known player owner whose UUID version is neither 4 nor 1 are skipped as NPC
rods. Unknown owners still count.

### Settings

Under `everyday.distance_enchants`, `enabled`, `legion`, `bobbin`, `own_bobber` and
`meter` start on. Turn off a row to release its watch. Turn on `always` to keep enabled
counts without armor, with no percentage shown. Turn on `cap_alert` for a two-second
Legion line at 20 players. It re-arms at 17 or fewer. Both options start off.

Show **Nearby** in /sbu hud and turn on `chumcap` (grey, off by default). It shares
`meter` and ignores armor and `always`. Outside the Crimson Isle, holding a rod or
swapping away from one in the last 60 seconds enables the row. It disappears at zero.
Each distinct Chumcap title stand counts, including other fishers' buckets, with the
same 30/31-block range as the enchants. Plain Chum Buckets give no speed. Skysoft's
EMPTY_CHUMCAP_BUCKET item lists +4 Fishing Speed per bucket up to +16.

### Values and rules

- `legion.players` caps at 20 and `bobbin.bobbers` at 5. `legion.players_seen` and
  `bobbin.bobbers_seen` retain the totals. `legion.needed` gives players left to cap.
- Both prefixes provide `.levels` summed across worn pieces, `.bonus` in percent and
  `.bonus_max` at cap. Removing the enchant clears its values unless `always` keeps
  the counts with zero levels and bonus.
- `legion.cap_reached`, `legion.cap_lost` and `legion.changed` carry `players` and
  `bonus`. The last reports capped count changes at most once a second. Use it with
  `players < 10` for a low-crowd rule. `bobbin.cap_reached` carries `bobbers` and `bonus`.
- While buckets are near, `chumcap.buckets` caps at four, `chumcap.buckets_seen` keeps the
  total, `chumcap.speed` gives the bonus and `chumcap.own` flags your bucket.
  `chumcap.cap_reached` and `chumcap.cap_lost` carry `buckets` and `speed`. The first scan
  after starting, changing islands or resuming is silent. No built-in alert or sound.

### Not verified yet

Run the optional fishing step `legion` with `/sbu record` in the Hub village and at a busy
fishing spot wearing the armor. Check NPCs map to `npc` and players to `real`, including
Watchdog bots and special Rift or Dungeon players. Check whether the server counts
potion-invisible players, which the client skips. Compare hooks with rods in the water,
test your own hook and verify all four armor values after a wardrobe swap.

Legion's rate still needs item lore. Its version 4 filter may miss nicked players
with version 1 UUIDs, which Feesh accepts.

**Chumcap needs recording.** Run the optional fishing step `chumcap`. Check the full
placed title, one title stand per bucket and the speed radius (30 comes from Feesh).
Check whether NPCs and Phantom Fisher have player owners with distinguishable UUID
versions. No placed bucket or bobber appears in the available recordings.

### Not in this run

Swarm enemies, Mana Steal and similar effects, a stat-by-stat breakdown, party-only
counts, reading rates from lore and changes to the items module's `Equipment` are out of scope.

## Party roster (#565, `everyday.party`)

The card shows only while someone in your party needs help (Marc, 2026-12-28), not the whole time in a party. That is:

- **offline**: they lost the connection, until they are back or five minutes later, when Hypixel takes them out;
- **not here**: you are in a Kuudra run (or a dungeon, with **Also in dungeons**) and they are not on its server ten seconds
  after you;
- **too far**: during your slayer boss they were close enough for loot and went away.

They stand first, in color. Dead, low on health or a missing class in a dungeon is on the Teammates card of
`dungeons.teammates`, which also shows only then. To see the whole party all the time, set the card to **Always** in `/sbu hud`;
holding the details key shows it for a moment. `party.needs_help` counts them for your own rules.

After those who need help the card puts the leader first and labels moderators. The official Mod API answer supplies membership and roles, including after login. We also accept replies requested by other mods. Chat updates apply immediately between answers. We read `/party list` only when you type it and never send commands.

Activation without a snapshot, roster changes and a Party tab count mismatch lasting over three seconds can request an update. Requests share a five-second cooldown and a rolling limit of six per minute. Without the Mod API the roster is only as good as the lines seen this session. A name can remain `Member` until the player shares your lobby. Known names survive lobby changes. After a warp the first official answer is compared with the roster from before it, so rules hear only real joins, leaves and leader changes.

A distance alone means a visible member inside your radius, `edge` the last three blocks of it. They count as inside until they move more than one block beyond the radius. `too far` means outside. Distances are straight-line blocks rounded down. `here` means listed without a visible position and `away` means absent from the lobby list. The radius estimates proximity to you and cannot confirm a drop.

### Settings

Under `everyday.party`, `enabled` and `lootshare` start on. Turning off lootshare keeps names and roles and stops position reads. `radius` accepts 5–64 blocks and defaults to 30, the same default as `fishing.lootshare` with a separate setting. `show_self` and `in_dungeons` start off. Dungeon values still publish while `dungeons.teammates` covers the HUD. `max_rows` defaults to 8 (1–20), with a count for overflow. The standard HUD shows two compact rows or up to four while holding the details key. The editor shows the full card. `range_alert` defaults off and adds one local chat line per exit, at most once per member every 15 seconds.

### Values and rules

Under `party.`, read `in_party`, `size` including you, `leader` when known, `you_lead`, `role` (leader, moderator or member), `members` excluding you and `source` (mod_api or chat). `needs_help` counts who needs help now. Range values are `in_range`, `out_of_range`, `away` including unseen members, `farthest` in blocks and `all_in_range`.

Rules can listen for `party.joined` (player), `party.left` (player and reason), `party.ended` (reason), `party.leader_changed` (leader and previous), `party.member_out_of_range` (player and distance) and `party.all_in_range` (size, only on the transition to true).

### Not verified yet

Use `/sbu record` with three players across login, a join, a leave, a transfer, promotion and demotion, a server switch and a disband. Check `party_info` timing after login and each line, roles and self flags. Check lobby names and their retention after switching, visible distances and marks against a measured 30 blocks, the lines when somebody loses the connection and comes back, exact moderator wording (`chat.party.role_changed`), Kuudra Party Finder joins and manually requested `/party list` output. With other party mods installed, check for `RATE_LIMITED` replies.

### Not in this run

This excludes lootshare against a particular mob (fishing and Diana), inferring who lootshared from SBO party messages, member stats or profile lookups, party finder tools, kick or transfer clicks, party chat sharing and world outlines.

## Party is full (`everyday.party_full`)

`Party full · 5 of 5` and a soft sound, once, when your Party Finder group has everyone: five for the Catacombs, four for Kuudra. It
also works in a group you joined. **Flash the taskbar too** (`everyday.sounds.flash`, off) flashes
the taskbar icon while another window is in front.

- **The count is the official Mod API's roster,** never chat. Without it there is no line.
- **A group is open** from Hypixel's `queued in the ... finder!` line, or from the first `joined the group!` line, until it is
  de-listed, the party ends, a run starts or an hour passes without news. Parties made by invites alone say nothing.
- Someone leaving makes the next filling news again. Never in a run.

**Not verified yet.** The queued and de-listed lines come from SBO (the Catacombs one also from Odin). If they are different, a
group you list yourself counts from the first player who joins.

## Short party commands (`everyday.party_commands`)

| Type | Sends |
| --- | --- |
| `/pk <player>` | `/party kick <player>` |
| `/pp <player>` | `/party promote <player>` |
| `/pt <player>` | `/party transfer <player>` |
| `/rpt` | `/party transfer` to whoever gave you the party |
| `/pw` | `/party warp` |
| `/pko` | `/party kickoffline` |
| `/pd` | `/party disband` |

Tab completes the names of your party. `/pt` alone stays Hypixel's playtime. One typed command leaves as one
command: a reason after `/pk` would need a second message, so `/pk Steve too slow` is left as typed. Put `rpt` on a
[command key](customization.md#command-keys) to hand the party back with one press.

`/rpt` remembers who transferred the party last, also across warps, until that player leaves or the party ends.
With nobody to give it back to, a small line says so. Rules can read the name as `party.previous_leader`.

As with the [short warp commands](#short-warp-commands-everydaywarp_alias), a name the server or another mod has is
theirs. Every other alias is still refused when it would kick, transfer or disband. Only this feature may do that, only for these four
names, and only with exactly the player you typed (`PartyShort` in `core`). A shared key set or wheel with one of these is skipped on import.

## Party invites (`everyday.party_invite`)

A small card names who invited you and counts down. Several invites each keep their own time, the newest on top. It
says **Same party again** when that player disbanded a party less than a minute before. The card goes when the
invite expires or you join a party, and it survives a warp.

- **Accept with a key.** Bind **Accept the party invite** in Controls (it starts unbound). One press joins the player at the
  top of the card. The card must have shown that name for 0.4 s with no screen open, and a held key counts once.
- **`/p accept` without a name** takes the newest invite, unless Hypixel lists `/p` as its own command. Then use Tab: the newest inviter is the first name.
  An invite less than a second old is named in a small line instead, so nobody is joined by a line that came in while you typed.
- **After a boop** (`boop`, off by default): when a player sends you `/boop`, the card shows the name for 30 seconds and
  the same key sends `/party invite <name>` once. An invite that waits goes first, players of your party are left out, and
  a press counts only once the card has shown that name for 0.4 s. `party_invite.booped` carries `player` for rules.
- Nothing is ever accepted by itself. `sound` (off) plays a ping.

Values: `party_invite.from`, `party_invite.names` and `party_invite.seconds_left`. The trigger `party_invite.received`
carries `player` and `again`.

## Command too early (`everyday.command_retry`)

Right after a warp, Hypixel answers some commands with "You may only use this command after 4s on the server!" A
small card then shows the command and how long that still is, counted from when you arrived. Bind **Send a command again that
was too early** in Controls, and one press sends it once more as soon as it is allowed. A press before that does
nothing and is not kept for later. Without a key the card only shows the wait.

It never sends by itself. The key keeps the command for 10 s after it is allowed. A warp, or typing it yourself, ends it.
A bare `/p accept` or `/rpt` is not offered: who it is about could have changed.
Values: `command_retry.command` and `command_retry.seconds_left`.

### For add-on authors: CommandOffers

Both keys go through the experimental `api.command.CommandOffers`. A feature can offer only a player's name to accept,
or the command that was sent last. It cannot supply a command and cannot send. `CommandOfferRegistry` in `core`
decides, `CommandOfferKeys` in `platform` reads the keys and hands one command to `CommandSend`.

### Not verified yet

The texts come from SkyHanni and Skyblocker, not from our own recordings. Check an invite, one that expires, a reparty
and `/is` right after a warp. Check that Hypixel does not list `/pk`, `/pp`, `/pt`, `/pw`, `/pko`, `/pd` or `/rpt` as its own.

## Quick navigation (#577, `everyday.quicknav`)

Open a SkyBlock container or your inventory outside creative. Click an icon to open Storage, Pets,
Wardrobe, Sacks, Accessories, Skills, Collections, Auction House, Bazaar or Craft. Island, Hub, Garden
and Dungeon Hub hide at their destinations, but on another player's island or Garden the way back stays. Click a warp twice within three seconds. Another click
cancels confirmation. Equipment is optional. In the Rift the server decides which commands work.

The current menu updates on menu changes and its tab ignores clicks. Tabs wrap into two rows below
the slots. If they do not fit, they move to the right, then the left. Side panels move around the
rail and vanilla draws item tooltips last.

`/sbu nav edit`, or **Edit** at **My own buttons** in the settings, opens the buttons in the [editor](ui-toolkit.md#editor-for-the-players-own-lists):
name, command, icon with its picture (type a word such as `compass` in the icon field and click a result), second click, islands and order. Buttons past `max_buttons` stand dimmed there.
Commands with arguments work in the editor.

Search `/sbu settings nav`. Under `everyday.quicknav.` the defaults are `enabled`, `confirm_warps`,
`hide_current_island`, `mark_current` and `inventory` on, `max_buttons` 14 (4 to 16), `layout` top
(or side), and `buttons` empty for defaults. Turning off marking leaves the current
tab inert. The JSON array stores id, label, icon, command, confirm, currentTypes, currentKeys, island,
islands and hideIslands. A malformed entry is skipped. Imports reject invalid entries as a group.

Use `/sbu nav list` to see the order. Until the list is your own, commands start from the buttons you see. After `/sbu nav`, use `add <id> <icon> <command> [label...]`,
`remove <id>`, `move <id> <position>` (starting at 1), `label <id> <text>`, `icon <id> <item id>`,
`confirm <id> on|off`, `only <id> <islands...>`, `hide <id> <islands...>` or `reset`.
An empty island list clears that filter. Try `/sbu nav add equipment minecraft:iron_chestplate equipment Equipment`
and raise `max_buttons` to 15. Use a SkyBlock item ID or `minecraft:` ID. Commands take one word
or `warp <destination>` here. For other arguments use the editor.
`/sbu nav share` gives a clickable copy link. Use `/sbu nav import` or
`/sbu nav import <string>` to replace the list. Commands that give items away, write in chat or change a party, guild or
co-op are left out and named, as with command keys. Still review the commands
with `list` before clicking. The `sbu-nav1:` string contains Base64 of compact JSON.

SAFE under architecture §10.2. One deliberate left click can send one logged command on Hypixel,
sharing `keybinds.min_gap_ms` (300 ms by default) with Command keys. No slot actions, repeats, queue,
chains or automated sends from rules, timers or menu events.

Rules can read `everyday.quicknav_current` (tab id, absent when none) and `everyday.quicknav_count`
(number shown, zero when closed). `everyday.quicknav_used` carries `id` and `command` after a successful send.

**Not verified yet.** Run `/sbu record` for Storage, Rift Storage (1/2), an Ender Chest page, a
backpack, an `/ahs` search (`Auctions: "..."`), Bazaar, `/wardrobe` (Wardrobe (1/2)?), `/equipment`,
`/accessories` (Accessory Bag or Your Bags?) and `/sacks` (Sack of Sacks?). Check the largest GUI
scale and whether warping from an open menu closes it.

**Not done yet.** Drag and drop, icon search, Command keys' `when` conditions, per-profile sets,
custom heads and radial menus. Search and panels retain their existing functions.

## To-do list (#627, `everyday.todos`)

Keep up to 50 tasks on one card anywhere on Hypixel. It shows in the open chat, for a moment when a task is done or added,
and with the details key. The header counts completed tasks on
this island. Open tasks come first. Hover for the command to tick one off. Definitions are
shared across profiles. Progress follows the SkyBlock profile ID through renames. SAFE and
entirely local, with no server sends.

`/sbu todo edit`, or **Edit** at **Saved tasks** in the settings, opens the tasks in the
[editor](ui-toolkit.md#editor-for-the-players-own-lists): name, reset, times, chat text or event that ticks it (an event starts with `event:`), islands, picture and order.
Progress stays while you rename or move a task. Deleting it, or changing how it resets, starts over.

Try `/sbu todo template dungeons` to track five runs per day. For a manual reminder, run
`/sbu todo add minions Collect minions`, then `/sbu todo reset minions hours 12`.

After `/sbu todo`, use these commands.

- `list` (also the default) shows IDs, labels, schedules, counts, automatic matches and problems.
  Use `add <id> <label>`, `label <id> <text>`, `move <id> <position>` (from 1), `remove <id>`
  or `clear`. IDs take 1–24 lowercase letters, digits or underscores. Labels take 1–40 characters.
- `done <id>` adds one completion up to `count <id> <n>` (1–100, default 1). `undo <id>`
  removes one. A finished task ignores further completions until it reopens.
- `reset <id> minutes <n>` waits 1–1440 minutes, for short ones such as a 25 minute cooldown.
- `reset <id> once` keeps progress indefinitely. `reset <id> daily [hour]` starts a fresh
  day at local hour 0–23 (default midnight), including daylight saving changes.
  `reset <id> mon,fri [hour]` does that on some weekdays only, such as `reset boss sat 19`.
  `reset <id> 1,15 [hour]` does it on days of the month. `31` or `last` is the last day of every month, also in February.
  `reset <id> hours <n>` waits 1–168 hours from the final completion.
- `icon <id> <item>` puts a picture before the task: `cake`, `minecraft:cake` or a SkyBlock id. Without an item it goes.
- `only <id> [islands...]` limits display and totals to Mod API island IDs. Omit them to clear.
- `on <id> <trigger> [field=value]` listens for a typed event from an active feature.
  For example, `/sbu todo on runs dungeon.run_finished floor=F7` counts just that floor.
  `chat <id> <text>` looks for at least three characters anywhere in a line, ignoring
  `[SBU]` lines. `*` stands for anything in between and ` | ` separates texts of which one is enough. Both field values and chat ignore case. Each replaces the other. `off <id>`
  returns to manual completion.
  Start the text with `sidebar:`, `tab:` or `bar:` to read the sidebar, a tab list section (its first
  line too, such as `Event: Harvest Feast`) or the line over the
  hotbar instead: `/sbu todo chat boss sidebar: Boss slain`. Such text stays on screen, so it counts once, when it
  appears. What is already there in the first three seconds after a start or a warp is only noted, never counted.
- `template` lists packs. `template mining` adds Fetchur, `template dungeons` adds dungeon runs,
  `template routine` adds manual minion and Bazaar checks, and `npcs`, `crimson` and `rift` add the daily
  visits there with the chat lines that tick them. The daily duel is one task for both sides, Rollim (Mage) and Kaus (Barbarian);
  the line that ticks it, `En garde!`, is only known from Rollim, so with Kaus tick it by hand if it stays open. `share` gives a clickable copy
  link for definitions only. `import clipboard` or `import <string>` reads a validated
  `sbu-todo1:` share (up to 8000 characters). Packs and imports append, skipping existing IDs
  and overflow.
  It also reads the to-do shares of SkyHanni and NotEnoughUpdates (`SH:CUSTOMTODO/`, `NEU:CUSTOMTODO/`). Their patterns
  become plain words with `*`, and no pattern of theirs is ever run. Tasks that watch the tab list, the action
  bar or the sidebar come along with `tab:`, `bar:` or `sidebar:` in front. A task that resets on a schedule we
  do not have is refused with the reason.

Rules can read `todos.open`, `todos.done`, `todos.total`, the first open label `todos.next`
and the soonest finished task reset `todos.next_reset_seconds`. The last two are absent when
inapplicable. Each increment fires `todos.done` with `id`, `label`, `source` (manual, trigger,
chat, sidebar, tab or bar), `progress`, `count`, `finished` and `open`. Undo and expiry fire `todos.undone` and
`todos.reopened` with `id` and `label`. Finishing the last visible task fires `todos.all_done`
with `total`. The manual input `everyday.todo_mark` takes `id` and `done`.

### Settings

Under `everyday.todos.`, `enabled` defaults on and `tasks` starts empty (advanced JSON list).
`zone` defaults to `America/New_York`. Invalid zones show a hint and use that fallback.
`show_done` keeps completed rows with time left. `max_rows` defaults to 8 (1–20).
`alert` shows automatic progress, `all_done_alert` titles the last completion and `sound`
controls sounds. All four toggles default on.

### Not verified yet

Record Fetchur and dungeon runs to check one event per completion. Check Fetchur's reset
against midnight Eastern and try eight tasks alongside other widgets. This checkout has
no King event. Check its timing and reset when the mining reader is available.

## Now line (`everyday.now`)

One line under the activity card beside the scoreboard, the same on every island and usually empty. It shows the most urgent
thing, and in the same rank the one with the least time left. The details key adds up to three that wait.

| Rank | Line | Switch |
| --- | --- | --- |
| 1 | `Outbid · Hyperion  1.1M coins`, in the last 5 minutes `4m left`; `Inventory  full` | `losing` |
| 2 | `Check the Forge  now`; `Timer B  45s left` (last minute, or the last quarter of a short timer), then `done` | `yours` |
| 3 | `Sam  offline`, `not here` (Kuudra), `too far for loot` (slayer). Not in dungeons, the team card does it | `party` |
| 4 | `God Potion  4m left`, for effects with their warning on | `expiring` |
| 5 | `Dark Auction  in 3m`, for events with their reminder on; `Stonks · no bid yet  4m left` | `events` |

- In a run, a boss fight or a slayer fight only ranks 1 to 3 show.
- A line without a clock is there for 20 seconds, counted only while it is the one shown, and does not come back for the same
  thing, also after a warp. One with a clock leaves when it is over. A full inventory stands until there is room; in a fight, where
  nobody can empty it, it is said once.
- It reads what the other features publish. A feature that is off is not heard here, and a card you switched on yourself
  (Inventory space, Reminders, Bids, Party, a timer, Effects, the clock, Stonks) keeps its news to itself.
- Sounds, notices and chat lines of those features are unchanged.

A new source publishes a value, adds its note in `Now`, and picks a `NowQueue.Rank`. The key of a note names the thing: the same key
is the same news.

## Reminders (`everyday.reminders`)

`/sbu remind 1h30m Check the Forge` tells you once at that time, stands on the [Now line](#now-line-everydaynow) for 20 seconds and
waits in `/sbu remind list` until it is done. The Reminders card, off until you add it in `/sbu hud`, keeps it on screen. The time can
be a length (`90s`, `30m`, `2 hours`, `1d12h`) or a time of day on your PC (`20:00`, `8pm`, `tomorrow 8am`), up to 30 days
ahead. The answer names both, such as "in 1h 30m · 20:00". Unlike `/sbu timer`, `4:00` is a time of day here.

Reminders are saved for all profiles and work anywhere on Hypixel. One that came due while the game was closed is told
when you join, several of them in one notice. A warp repeats nothing. When the PC clock is set back while you play, a length
still lasts as long and a time of day keeps its hour. In a run or slayer fight a length still rings on time, a time of day
comes on the card right after it (the Now line and the Reminders card show it at once). Set ahead, a length ends early: that looks the same as a PC that slept.

**Flash the taskbar too** flashes once per reminder notice, including a group of reminders told together.
A time-of-day reminder held for a fight stays quiet on the taskbar, even when the shared summary appears.

**Repeating:** `/sbu remind every 1h Drink water` or `every 20:00 Dailies`. `done` waits for the next time, `remove` ends it.
Left undone, it tells you again at its next time. Several missed ones are told as one. `snooze` adds one extra reminder and
leaves the repeating one at its times. The shortest repeat is a minute.

- `list` (also without a word) numbers them, `remove <n>` deletes one, `edit` or **Edit** in the settings opens the
  [editor](ui-toolkit.md#editor-for-the-players-own-lists). At most 30.
- `done` ends the due ones, as a click on the card with the chat open does. `done <n>` ends one.
- `snooze` brings the due ones back after `everyday.reminders.snooze_minutes` (10), `snooze 1h` after that long. Put it on a
  command key with `/sbu key`.

`everyday.reminders.sound` (on) is the bell. The card takes the mayor card's place while something is due. Values:
`reminders.next`, `reminders.next_seconds`, `reminders.due` and `reminders.count`. `reminders.due` fires with `text` and
`late_seconds`. Everything is local.

## PC clock check (`everyday.clock_check`)

Event timers count from the PC clock. When it is wrong by `everyday.clock_check.seconds` (5) or more, one chat line says how far
and which way, once per start of the game. The mod compares the clock with the time in the answers to downloads it makes
anyway (prices and game data), so no other service is asked. It needs three answers from two hosts. A cached answer can carry
an old date, which makes the PC look fast: it is called fast only when every recent fresh answer says so, and slow only when two
hosts do. Slow downloads do not count, and a clock set in the meantime starts the comparison over. `pc.clock_off_seconds`
holds the difference, above zero when the PC is ahead.

## Level up moment (`everyday.level_moment`)

A new skill or SkyBlock level shows over the experience bar, turns from the old number to the new one and is gone after
about three seconds. **The closer the level is to the skill's highest, the more is made of it** (`core.hud.LevelGrowth`):
each one is a little larger and longer than the last, and its colour goes from green over cyan and purple to gold. There are
three designs (`platform/ui/LevelScene`): **Track** shows every level of the skill as a small block, and the new one drops
into its place; **Band** has the number between two lines that run out to both sides, with a mark for each ten; **Crest** is
a shield that gets a pair of wings with each ten and a light for each level since. A level that ends a ten does more in each
of them. The highest one has a finale of five seconds that counts the whole way up once more and ends in gold ("Farming
maxed"). The highest levels are a table in `LevelMoment`; SkyBlock levels and unknown skills have none, so they grow
slowly without end. It has no sound of its own: the game plays one. It reads the game's `SKILL LEVEL UP` and `SKYBLOCK LEVEL UP` lines (known from a reference mod, not seen live
yet) and leaves the chat alone; collections show nothing. Several levels at once come one after the other. It stands above the action
bar, or at the experience bar where the player moved it, and never over the crosshair. Behind a menu it waits up to six
seconds. `everyday.level_moment.look` is `lift` (Track) in Overhaul and Lite, `band` or `crest` by choice, `off` in Vanilla; still with Reduce motion. Features show such a moment through the
experimental `api.hud.HudMoments`.

## Muted narrator warning (`everyday.narrator_check`)

Minecraft's narrator can be on without anyone hearing it: with Master Volume or Narrator/Voice at 0 it still reads every
line. One chat line per start of the game says so, names the slider and the key that turns the narrator off. The same
sentence is in `/sbu diagnostics`. `pc.narrator_muted` holds it for rules and is looked at every ten seconds.

## Wizard Portal piece owner (`everyday.portal_owner`)

A Piece of Wizard Portal loses its "Earned by" line once it was traded. Hypixel still sends the name with the item, so the
line goes back below the description. Display only. Not checked live.

## Extra stats (#637, `everyday.extra_stats`)

The **Stats** card starts beside the hotbar. Move it with `/sbu hud`. It works with every look,
only on SkyBlock. The feature is safe and on by default. It reads the client every five ticks
and updates on game text and equipment changes. All warnings are local.

| Row | When it appears and what the meter means |
| --- | --- |
| Speed | Beside any other row, or all the time with `speed_always`. Shown while the client reports Speed excluding sprint, falling back to the tab Stats widget. The meter turns green at the cap. |
| Air | Underwater and while refilling. The meter shows remaining air, with a warning at 50% and danger below 20%. Divide air ticks by 20 for seconds rounded to a tenth. Respiration slows air loss, so this is a lower bound. |
| Vitality | While the action bar reports the stat, including during a possible Tarantula debuff. The meter warns below full and shows danger below half. Three consecutive bars without the segment clear it. |
| Absorption | Only for a positive estimate outside the Rift. The gold meter compares bonus health to maximum health. |

Automatic Speed starts at 400. A Racing Helmet, all four Young Dragon pieces, a Cactus Knife held
in the Garden or a Black Cat raises it to 500. Snail takes priority at 100. The estimate always
covers the observed Speed rounded up to a hundred, so 437 implies at least 500. A manual cap wins.

At full vanilla health or without a client reading, absorption is action-bar health above maximum.
When hurt, subtract the vanilla health fraction times SkyBlock maximum health, rounded to the nearest
point, from the action-bar total. Zero vanilla absorption suppresses rounding errors at or below
maximum. The result stays between zero and maximum health.

### Settings

Under `everyday.extra_stats.`, the four row switches `speed`, `oxygen`, `vitality` and `absorption`
default on. `speed_always` (default off) keeps the card up for speed alone, so the idle HUD stays
empty. Hiding a row leaves values and alerts available. Set `speed_cap` to 0 for automatic
or 1–1000 to override.

- [Low air](combat-fishing.md#low-air) is the one warning for air. `measured_air` defaults on and uses its estimate in the oxygen row
  when available. The percentage and tenths values still report vanilla supply.
- `vitality_alert_percent` defaults to 0 (off). Set 1–99 for a title at or below that percentage.
  It re-arms after recovery to ten percentage points above the threshold or withdrawal of the reading.

### Values and rules

All keys use `extra_stats.` and clear off SkyBlock. Use `speed` when available and `speed_cap` for
the limit. `air_percent` includes full air while `air_tenths` disappears at full air above water.
`vitality_percent` requires a reading. `absorption` is zero without a bonus and absent in the Rift.

While Low air is off, `low_air` (`tenths`) still fires once at 3 seconds left, for own rules. The warning fires `vitality_low` (`percent`, `vitality`, `max`).
`absorption_gained` (`amount`) fires on a transition from zero to a positive estimate.

### Not verified yet

Record Vitality glyph, spacing and debuffs, the Speed tab glyph and menu comparison while sprinting
and using potions, gear IDs and pet names, gold health at full and partial hearts, and air loss
with Respiration in Moonglade Marsh and Torrhus Canyon.

### Not in this run

Vanilla row placement, Respiration-aware air timing and Rift-specific Speed caps.

## Time away

Time away (`everyday.away`) runs across Hypixel by default. After at least 30 seconds away,
one quiet line appears for four seconds when you return to SkyBlock and your profile is known.
For example, “In Limbo 1m · 2 times this session”. A new personal best replaces the count
with “longest yet”. The first visit sets the baseline. Short visits still count. Visits
of the same kind add up before a return, but the record measures a single stay.

A kick means a SkyBlock kick to a lobby or a failed join. A message on SkyBlock waits
up to 15 seconds for departure. Reaching SkyBlock again within five seconds of a new connection
is a retry that worked, not a kick. Repeated messages leave the clock alone. If a kick overlaps
Limbo, both count and only the kick gets a line. At 30 minutes the kick ends silently.
Full disconnects do not start a timer. We cannot distinguish quitting from connection loss
or a transfer. Limbo resuming within ten seconds of a stop continues the same visit,
excluding the stopped interval. Otherwise the visit ended at the stop.

Counts, seconds and longest Limbo stay go to the profile you return to. Closing the game
before the profile ID arrives loses unsaved visits. Turning off the feature forgets
pending stays and session counts. Saved totals remain.

Under `everyday.away.`, `enabled` and `line` default on. Set `min_seconds` from 5 to 600.
Optional `retry_line` defaults off and shows “Try SkyBlock again” once after a minute
if you are still away. [Values and triggers](customization.md#time-away) support a live timer.

### Not verified yet

Needs recording. Existing recordings lack locations outside SkyBlock. The optional Hub
step `away` checks whether Limbo sends a location named `limbo` and opens a new connection.
Without that packet Limbo stays silent. A naturally occurring kick is needed to check
current chat wording and whether the line precedes or follows the move.

## Server queue

On Hypixel or Alpha, `everyday.queue` watches for “You are #12 in the queue!” in a title
or subtitle. After two changes and at least 20 seconds, the Queue card shows the estimated
wait beside the title. Hold the details key for places per minute and time already spent
waiting. The card stays hidden without net progress or when the estimate exceeds three hours.

Speed uses the last five minutes, up to 40 changes, keeping at least three when movement
is slow. After twice the usual gap without a change, the estimate includes the stall and
grows. A rise above the starting number in that window resets only the speed measurement.

Entering SkyBlock ends the wait immediately. A reconnect within 30 seconds followed by
five seconds without queue text counts as a lobby arrival. Queue text returning in under
60 seconds from disconnect can continue the wait if the number rose by at most ten.
Two minutes without queue text on the same connection ends tracking silently.
By default, waits of at least 30 seconds end with one line and a bell.
[Settings and rules](customization.md#server-queue) let you change the alerts.
The feature never sends anything or reconnects for you.

### Not verified yet

No recording contains a server queue. Use the optional Hub step `queue` to check the
title or subtitle packet, repeat interval, comma grouping, estimate accuracy, whether
arrival opens a new connection and any differences on Alpha. Without a Hypixel Mod API
hello or location while queued, the feature stays silent.

## Recent servers (`everyday.server_history`)

When you return to a public SkyBlock server, a four-second line can show how long ago you left
and which visit this is. If world ticks went backwards or jumped implausibly far ahead,
the line says “looks restarted” instead. Missing readings never suppress a return.
An island and a case-sensitive sidebar ID identify a slot. The world in that slot can change.

The feature waits for a matching sidebar and two seconds without an island or ID change.
It skips Private Island, Garden, dungeons, Kuudra and Glacite Mineshafts. It remembers up to
200 servers for 24 hours in the profile’s local tracker file (`servers` label). Profiles share
session history. Saving waits for a profile ID, then merges by latest departure and highest count.
A profile arriving within 15 seconds of settling can still produce one return notice.

Under `everyday.server_history`, choose `notice` (default `off`, also `line` or `chat`) and
optional `sound` (off). Returns within `within_minutes` (120, range 1–1440) qualify.
Gaps shorter than `min_away_seconds` (10, range 0–600) silently continue the visit.
Add **Recent servers** in the HUD editor for time here and `card_rows` earlier servers
(5, range 1–10). Expand for stay lengths. Turn off `show_id` to hide IDs on the card
and in notices. Streamer mode hides IDs here too, even when `show_id` is on.

During a settled visit, rules can read `server.state` (`new`, `back` or `restarted` over the
full 24 hours), `server.visits`, `server.here_minutes` and, when known, `server.away_seconds`
and `server.last_stay_seconds`. `server.joined` carries island, state, visits and away_seconds
(-1 if unknown). `server.returned` carries island, visits, away_seconds, last_stay_seconds
and a restarted flag, even with notices off. Neither includes a server ID.

### Not verified yet

Record the order and delay of location and sidebar updates on warps, islands that hide the
date line, ID reuse timing and profile arrival relative to the two-second wait. Check whether
world ticks belong to one lobby, keep running while away and drop after a restart.

### Not in this run

No warps, hopping, fresh-lobby search, ID sharing, command or clear button, lobby age or day,
stranger alerts, sidebar scrambling, per-server player lists or history on personal islands.

## Streamer mode (`everyday.streamer_mode`)

Off by default. On Hypixel the **Streamer** chip stays beside the sidebar without chat,
sound or title reminders. Check display hook health in `/sbu status` before going live.

- `lobby` defaults to `scramble`. A random salt picked on activation makes the same suffix
  appear on the sidebar, Tab, SkyBlock chat and local status output. Prefix, length,
  digits and capital letters keep their places. Dungeon room numbers stay visible.
  A fake differs from its input but can coincide with another lobby. Use `hide` for
  bullets after the prefix or `off` for real IDs. Connection and Recent servers omit
  IDs while streaming, including new return notices.
- `tab` defaults to `server` for the Server row only. Choose `hide` to suppress the list.
- `debug` defaults to `coords` for position, chunk, section and target entries.
  FPS stays visible. Choose `hide` for the debug overlay or `off` for normal F3.
- `chat_coords` defaults on. Public, party, guild, officer, co-op and private chat
  triples keep punctuation and signs. Server transfers and join requests also use
  the lobby setting. Colours, click actions and hover data stay intact. Toggling
  rebuilds the displayed scrollback. `boss_bar` defaults off and hides boss bars when on.

Readers, rules, server values, logs, stored history and recordings retain original data.
`privacy.streamer` is true while active. `privacy.masked` counts masked cache misses
since activation, published at most once per second. Repeated frames reuse decisions
(64 lines per surface, 16 for chat). Refresh or eviction can count a line again.
Disabled hooks skip text extraction. A missing hook or inconsistent style offsets
can leave original text visible.

### Not verified yet

Check private islands, Garden, dungeon rooms, Kuudra, Rift and restart lines for moved
IDs. Verify mega lobby prefixes on all surfaces, split-team colours in Hypixel and
vanilla looks, F3 entries and reduced debug on Hypixel, shares from SBO, SkyHanni and
Skytils, and what useful information disappears with the boss bar.

### Not in this run

Routes and waypoints remain visible through death, as do coordinate cards, player names,
name tags and hover text. Tab names can identify a lobby unless the list is hidden.
Diagnostics and chat outside SkyBlock remain original. No toggle command or key bind.

## Short commands (everyday.warp_alias)

Type `/crypt` and press Enter to send `/warp crypt` once. The client replaces the text
before sending. It never cancels, queues, retries or sends a second command. Names ignore
case. Extra arguments such as `/crypt now` leave the whole line alone. A command key or
menu button that sends the same short name goes through the same check.

Aliases work only on SkyBlock. At send time the server and other mods keep every name
declared in the client's command tree. The server can filter that tree by permission.
For example, the non-op test player sees `/help` but cannot see `/time`.
A reserved list also protects known commands
including `/hub`, `/is`, `/warp`, `/tp` and `/sbu`, even with an empty tree.
On the Private Island, `/jerry` stays untouched.

### A part to fill in

`/18` sends `/backpack 18`, `/b 3` sends `/backpack 3` and `/e 2` sends `/enderchest 2`. One typed command stays one command.
In your own ones, `{number}` or `{text}` stands once for what you type behind the short word:
`/sbu alias add v visit {text}`, then `/v Steve`. The name `{number}` is for a bare number:
`/sbu alias add {number} enderchest {number}` makes `/4` open Ender Chest page 4.
Without the part, or with letters where a number belongs, the line goes out as typed. What you type passes the same
checks as the command, so a part never sends a second command, a private message or a party kick.
`/sbu alias off {number}` leaves bare numbers alone.

### Bundled names by destination

Each name sends `warp` followed by that same name. The list and island exceptions ship
in `data/everyday/warp_aliases.csv`.

When the server refuses a warp you typed, our line takes the place of the server's and names the real source of the scroll:
the quest, the milestone, the NPC with the price they ask, the recipe or the drop, and an earlier Private Island portal where there is one.
**The Park needs its Travel Scroll: Charlie in Birch Park, 64 Birch Logs** · **Crimson Isle needs its Travel Scroll: 1.2M · recipe at Glowstone Dust 4 ·
Private Island portal at Glowstone Dust 2** · **Crystal Hollows needs no scroll: visit it once, through Gwendolyn in the Dwarven Mines**. The coin price
(lowest BIN) is there only for scrolls that players sell, and never on an Ironman profile. It works for `/crypt`, `/warp crypt` and `/travel crypt`,
not for a warp from a command key or menu. `locked` switches it off. The list is `data/everyday/warp_scrolls.csv`, kept by hand from
[the travel guide](game/guides/islands-and-travel-scrolls.md); `WarpCatalogTest` checks its words against the other three lists.
The server's own "You haven't unlocked this fast travel destination!" is not shown beside it (it still reaches rules
and the warp suggestions and area guide, which mark the warp as locked). Not checked live.

| Island | Names |
| --- | --- |
| Private Island | `home`, `island` |
| Hub | `village`, `museum`, `da`, `castle`, `crypt`, `crypts`, `elizabeth`, `taylor`, `wizard_tower`, `wizard`, `wiz`, `tower`, `carnival`, `stonks` |
| Dungeon Hub | `dungeon_hub`, `dungeons`, `dhub`, `dh` |
| Farming Islands | `barn`, `farming`, `desert`, `trapper`, `trap`, `glowing`, `moby` |
| The Park | `park`, `trees`, `foraging`, `jungle`, `howl`, `howling_cave`, `soul`, `soul_cave`, `spirit`, `spirit_cave` |
| Galatea | `galatea`, `moonglade` (the name in the Fast Travel menu), `murkwater`, `murk`, `loch`, `restless`, `restless_cave` |
| Torrhus Canyon | `torrhus`, `torrhus_canyon`, `canyon`, `spring`, `springs`, `safari` |
| Lotus Atoll | `atoll`, `lotus` |
| Gold Mine | `gold`, `golem`, `golemforge` |
| Deep Caverns | `deep` |
| Dwarven Mines | `dwarves`, `mines`, `dmines`, `deeper`, `forge`, `basecamp`, `base`, `camp`, `glacite`, `tunnel`, `tunnels`, `gt` |
| Crystal Hollows | `crystals`, `hollows`, `ch`, `nucleus`, `nuc`, `cn` |
| Spider's Den | `spider`, `spiders`, `top`, `nest`, `mound`, `arachne`, `sanctuary` |
| The End | `end`, `drag`, `dragon`, `dragons`, `void`, `sepulture` |
| Crimson Isle | `isle`, `crimson`, `ci`, `nether`, `smold`, `smoldering`, `smoldering_tomb`, `kuudra`, `skull`, `wasteland`, `scarleton`, `dragontail` |
| Garden | `garden` |
| Jerry's Workshop | `jerry`, `winter`, `workshop` |
| The Rift | `rift`, `the_rift` |
| Backwater Bayou | `bayou`, `backwater` |

On the Garden three names mean something nearer: `/home` sends `/warp garden`, `/barn` sends
`/tptoplot barn` and `/tp 5` or `/tp <plot name>` sends `/tptoplot` with that plot. `off home` or `off barn`
switches one off on every island, and an alias of your own by that name wins.

### Commands and settings

`/sbu alias edit`, or **Edit** at **My own commands** in the settings, opens your own commands and the
ready-made ones in the [editor](ui-toolkit.md#editor-for-the-players-own-lists). Add, rename or delete your own, and switch any of them off.
The heading switches all ready-made ones.

Use `/sbu alias` or `/sbu alias list` to see personal entries first, disabled names and
server conflicts. Try `/sbu alias add zz warp garden`, then `/zz`. Up to 64 personal
aliases can override bundled names. Start with a letter and use up to 24 letters, digits
or underscores. Targets are one plain command of up to 256 characters. The Command keys
risk check refuses flagged targets such as private messages, trades and party transfers.
A declared name can be saved but stays inactive while declared.

Use `/sbu alias off crypt` or `on crypt` to hide or restore one name and its suggestion.
Use `remove zz` to delete a personal entry and reveal any bundled entry. Use `reset`
to clear personal entries and the off list. With chat autocomplete active, Tab offers
up to eight matching names, shortest first, with the command each sends.

Under `everyday.warp_alias`, `enabled`, `built_in`, `hint` and `locked` default on. The first use
of each name per game session shows a three-second line like `/crypt runs /warp crypt`.
The editor stores personal entries in `custom` and space-separated disabled names in `off`.
Changes apply immediately.

Rules can read `everyday.warp_alias_count` (active names on this island before the live
command-tree check) and `everyday.warp_alias_last` (absent until first use).
`everyday.warp_alias_used` carries `alias` and `command` without leading slashes.

### Not verified yet

- Record whether Hypixel advertises its commands in the client tree. For undeclared
  Hypixel commands only the reserved list protects names.
- With the feature off, try every bundled name once, especially `/garden`, `/home`,
  `/island` and `/museum`. Reserve those that do not answer “Unknown command”.
- Verify every `/warp <name>` is still a destination.
- Check that Tab shows these names alongside Hypixel's suggestions.

### Not done yet

No special Garden handling for `/home`, `/barn` or `/tp <plot>`, locked-requirement hint,
or data-repository updates. Command keys cover
key shortcuts. Chat and game events cannot trigger a send.

## Century Raffle (`everyday.raffle`)

Open **Raffle of the Century** from the SkyBlock Menu on any island. In **Raffle Tasks**,
pink marks unfinished tasks. In **Previous Raffles**, it marks prizes you can reveal.
Finished items stay plain so the last few tasks stand out among 21 slots. The side panel
shows how many tasks remain out of the recognized total or how many prizes await reveal.
It disappears when none remain. There are no alerts.

| Setting under `everyday.raffle.` | Default | Effect |
| --- | --- | --- |
| `enabled` | On | Run the feature |
| `tasks` | On | Tint unfinished tasks |
| `prizes` | On | Tint unrevealed prizes |
| `done` | Off | Tint completed tasks and claimed prizes green |
| `panel` | On | Show the remaining count beside the menu |

The Long values `everyday.raffle_tasks_left`, `everyday.raffle_tasks_done` and
`everyday.raffle_prizes_waiting` retain each menu's latest count across travel this session.
Zero and unknown counts are absent. Switching profiles or disabling the feature clears them.

Rules can use `everyday.raffle_task_done` (`task`) and `everyday.raffle_prize_revealed`
(`raffle`). Each compares the same item name on consecutive reads of its menu, including
reopens. The first read after activation, travel or profile change sets a silent baseline.

**Cost.** Other menus stop at the title check. Each changed raffle menu is read once,
from the end of each slot's cleaned lore to the first matching whole line. Blank lines,
footers and icon changes are harmless. Settings reuse the parsed slots. Drawing uses a
cached slot lookup and a prebuilt card. There is no timer.

### Not verified yet

The event ran in Years 400 and 500, so a recording may have to wait another 100 SkyBlock
years. Check exact titles for page counters or suffixes, the position of `COMPLETE` and
`INCOMPLETE`, any progress or ticket lines, and lore for raffles lost or never entered.
Check whether revealing a prize refreshes the menu contents.

### Not done yet

No reference reads progress, ticket totals, ticket rewards or losing entries. Unrecognized
slots stay plain. The feature never clicks or claims and adds no HUD or sidebar countdown.
Century Cakes, Party Invitations and the Dwarven Mines raffle are separate.

## Cake Counter (`everyday.cake_counter`)

On your own island the mod reads the text above each Cake Counter and says one line with what came in since the
reading of your last visit: "Cake Counter: +3,000 cakes, +2 souls in 3d · 1k a day". The first reading is only remembered. A trip under an hour
adds to the next line, and a rate appears from two days on. Counters are compared by their place, and two that show the same
total count once. Guest islands are never read. Name tags are read until the first answer, three minutes at most.

"You found a Cake Soul!" also shows a notice, and the soul goes into `/sbu log`. Rules can use `cakes.counted` (`cakes`,
`souls`, `seconds`) and `cakes.soul_found`.

| Setting under `everyday.cake_counter.` | Default | Effect |
| --- | --- | --- |
| `visit` | on | The line after coming home |
| `soul` | on | The notice for a Cake Soul |

Not verified yet: the texts come from SkyHanni's `CakeCounterFeatures.kt`, no recording has them. Check whether the numbers
belong to one counter or to the whole island (optional playtest step `cake-counter`).

## New Year Cakes (`everyday.cakes`)

Open the Cake Bag to see known years, up to four missing ranges and how many unique
years you could move into the bag for Health. The panel hides when there is nothing
to collect or move. The newest year becomes collectible on Late Winter 29.

Each profile remembers the last read of the bag, each Ender Chest page, each backpack
slot and the player inventory. A new snapshot replaces the old one so sold cakes can
drop out. A year counts once across all places. After moving a cake, read both places
to bring the count up to date. Private island chests have no identity, so their years
only accumulate and may still count after a sale. A completely blank menu is ignored
while it loads. If emptying a container leaves no SkyBlock items, its previous snapshot
remains until a nonblank read.

The bag item's Current Bonus gives the unique count. If the bag hasn't been opened or
that count disagrees with the saved bag, cake auctions suggest opening it to update.
With at least one known year, green marks missing years and the page counts distinct
missing years. Auction View identifies the missing year. Tinted slots keep the year
in white. Untinted slots remain available to Slot Text.

Collectors (a known cake or an opened bag) get one line per profile per year during
the New Year Celebration and an optional last call. The calendar works on any island.
Claim chat, a Baker menu or a newly seen current-year cake during the window stops
reminders. A purchase or trade can therefore also silence them. No commands or clicks.

| Setting under `everyday.cakes.` | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Track cakes |
| `ah_missing` | on | Mark missing years green |
| `owned` | off | Mark owned years pink |
| `ah_panel` | on | Show auction counts and the bag check |
| `bag_panel` | on | Show collection beside the bag |
| `reminder` | off | Remind once to visit the Baker |
| `last_call` | off | Remind once in the final ten minutes if unclaimed |

Under `everyday.`, Long values are `cakes_owned` (absent at zero), `cakes_missing`,
`cakes_newest` and `cakes_in_bag` (last lore bonus). Boolean `cake_claimed` exists only
during the celebration. The first read of each place is silent for `cake_added`
(`year`, `place`). Later reads fire it for newly owned years. `cake_claimed` (`year`)
fires once when the claim is first detected.

**Cost.** Changed storage contents and inventory snapshots use item IDs and
`new_years_cake` data. Only bag items need a lore check. Auction names are read on
page changes and marks use a cached slot lookup. The timer sleeps until the last
minute before the event, then checks once a second until it ends.

### Not verified yet

Record Late Winter 29–31 (one real hour every 5.2 days). Capture the start lines,
claim chat, claimed item's year and the response after claiming. Check that the year
is the current one and that opening `Baker` means already claimed. Record AH names,
Auction View contents, a BIN purchase, Current Bonus after adding a cake and private
island `Chest` and `Large Chest` titles. The December 14 recording confirms +51 Health.

### Not done yet

Year-specific prices need `NEW_YEAR_CAKE+<year>` in the prices release. Reading all
years without opening the bag needs support for compressed `new_year_cake_bag_data`.

## Alpha Network (everyday.alpha_notice)

Alpha copies can share your main profile UUID. We keep trackers, records, collection log slots,
quiver and pet history, and learned commands under separate profile keys. Alpha starts empty.
Before the ID arrives, Alpha trackers use `alpha-unknown`. Returning to main restores your main totals.
Chat history uses a separate host for `alpha.hypixel.net`. Settings, layouts, widgets, rules,
waypoints, prices and the election stay shared.

The Hypixel hello identifies the network. Any environment other than production counts as Alpha.
An Alpha sidebar footer also switches the connection to Alpha, even if the hello is missing or
reports production. Check `/sbu status` for the network, footer override count and tracker key.

On Alpha entry, `everyday.alpha_entered` supplies `{environment}` from the hello, or `sidebar`
if none arrived. The first SkyBlock visit shows “Alpha Network: stats kept apart” for five seconds.
Turn off `everyday.alpha_notice.line` to hide the line. Separation always stays on.

### Not verified yet

- Confirm Alpha reports `BETA` and the hello arrives before the profile ID.
- Confirm Alpha sends `Profile ID:` with the same UUID as main.
- Check that the footer reads `alpha.hypixel.net`.

### Not done yet

- Viewing or clearing Alpha data from main, including an Alpha-only reset.
- Prefixing profile-name fallbacks in Invincibility, FishingBait, DianaRates and RiftDance.
- Older installs may already contain mixed totals. Those records cannot be untangled automatically.

## Camera zoom (`everyday.zoom`)

Bind **Zoom** in Controls under SkyblockUltimate. The feature is on across SkyBlock and the
key starts unbound. Its SAFE rating covers a local change to the world field of view and the
player's own mouse movement. The hand keeps its normal field of view. Zoom sends no packets,
adds no input and never sets rotation.

In `smart` mode, tap for less than 250 ms to stay zoomed and press again to leave. Hold longer
and release to zoom out. Chat preserves a latch. Other screens cancel it. Choose `hold` for
release only or `toggle` for press-to-switch. The silent `/sbu zoom` toggle works in all three
modes, including from a command key.

- `level` starts at 4× (2–16×). With `scroll` on, each wheel event multiplies or divides the
  target by `step` (1.25 by default, 1.05–2). Only the in-world wheel action is consumed.
- `transition_ms` defaults to 180 (0–1000). Zero snaps. Otherwise the camera eases from its
  current magnification in log space, even when the target changes mid-frame.
- `mouse` defaults to `scaled`, dividing movement by the animated magnification. `cinematic`
  adds vanilla smoothing while engaged and leaves F8 alone. `vanilla` keeps normal sensitivity.
- `hide_hand` (off) leaves your hand and its item out from the press until the release.
- `remember` defaults to `island`. The profile tracker saves up to 64 island levels to tenths,
  retaining full precision in memory. `session` shares one level until restart. `off` always
  starts from `level`.

Widgets and rules can read `everyday.zoomed`, `everyday.zoom_available` and, only during zoom,
`everyday.zoom_level` (target to 0.1×). Check both hooks in `/sbu diagnostics`. Per tick the
feature compares these values and publishes changes only. It saves at most once on release.
The camera advances once per frame and only uses logarithms and exponentials while moving.

### Not verified yet

- Run the Hub playtest on Hypixel. Check for reactions to FOV changes and vanilla cinematic
  smoothing, including anti-cheat feedback.
- Check Skysoft alongside ours. Both modify FOV and turn deltas, so simultaneous zooms may stack.
  Consider yielding when another zoom is active.
- With mouse lock (#901), verify a locked axis stays locked.
- Check spyglass stacking, death and water modifiers before division, and the 1° floor at
  16× with a high FOV setting and in third person.

### Not done yet

- An overlay or vignette, and special handling for a spyglass.

## Sprint key (`everyday.sprint`)

Press the sprint key once and W sprints until you press it again. A tiny figure beside the hotbar runs in the accent color
while sprint is on and stands still in gray while it is off. On by default (Marc, 2026-12-28).

**Not auto-sprint.** Marc asked for sprinting to be on from the start. Hypixel's [Allowed Modifications](https://support.hypixel.net/hc/en-us/articles/6472550754962)
name auto-sprint as strictly disallowed, so the mod only sets Minecraft's own Controls option **Sprint: Hold/Toggle**. It
never presses the key or changes movement, and never switches sprint back on by itself. Keep it that way.

| Setting | What |
| --- | --- |
| `key` | `toggle` (default) or `hold`. The same switch as in Minecraft's Controls: a change there changes this one. Switching the feature off puts the option back to what it was before the feature first set it, or to what you last chose in Controls |
| `icon` | `always` (default) or `on`, only while sprint is on |
| `color` | Color of the running figure, else the accent color |

Move, size or hide the icon in `/sbu hud`. It is not a card: no panel, 11 x 12 GUI pixels.

**When Minecraft forgets it** (26.4, read from its code; everything but the last three rows is in the game test, section `sprint`):

| What happens | Sprint stays on |
| --- | --- |
| A menu, chat or inventory opens and closes | Yes |
| Change of world, also after a death with its death screen | Yes |
| New connection on a warp, leaving and joining again | Yes: nothing in the game resets the key there. Not checked live |
| Death without a death screen (`doImmediateRespawn`) | No. SkyBlock deaths are teleports, so this should not come up |
| Minecraft restarts, or the sprint key is on a **mouse button** and any screen opens | **No, press it again** |

Values: `pc.sprint_key_on` and `pc.sprint_key_toggles` (experimental api `SprintKey`).

## Camera views (`everyday.camera_views`)

Off by default. Turn it on in SkyBlock to switch between first person and the view from
behind with the usual perspective key (F5 by default). The `skip` setting starts at `front`.
Choose `back` to switch between first person and the view facing you instead.

Only the next key press uses this choice. If you're already in the skipped view when you
enable the feature, change the setting or warp, you stay there until you press the key.
From the front you go to first person. From behind you go to the front.

The hook leaves other callers alone. It adds no input, sends nothing and changes neither
rotation nor camera distance. Shoulder offsets and distance controls are outside this feature.
Outside SkyBlock or if the hook fails, the normal cycle applies.

While active, `everyday.camera_views_available` reports hook health. Check **Camera views**
in `/sbu diagnostics` too. There is no key trigger, alert or HUD card.

### Not verified yet

Check how switching feels on Hypixel and test alongside another mod that changes the same key.

## Chat motion (`everyday.chat_motion`)

New lines slide up at the bottom of chat. Each visible row adds one line of travel to the
distance still to go, up to two lines. Four or more rows in a GUI tick settle immediately,
including wrapped messages. The input slides up four pixels inside its well when chat opens.
Both switches default on for SkyBlock. They share a 120 ms duration (60–250 ms).
Reduce motion stops both immediately.

The panel and tabs stay fixed. Styled and vanilla text, outlines and count chips move inside
the chat bounds. Hover, click and right-click copy use the drawn position. Scrolling, peeking,
switching tabs, rewrapping, merging repeats and restoring history cancel travel. A warp starts
with no pending motion. Only local display geometry changes.

## Chat peek (`everyday.chat_peek`)

Bind **Peek at chat (hold)** in Controls under Skyblock Ultimate. The feature starts on with
no key assigned. Hold the key to read faded lines at the open chat height while walking or
fighting. The compact chat returns on release. Set `everyday.chat_peek.mode` to `toggle` for
one tap to open and another to close. The default is `hold`.

With `everyday.chat_peek.scroll` on (default), the wheel moves seven lines at a time through
the available history, including restored lines. Hold Shift for one line. New messages leave
the line you are reading in place. Zoom gets the wheel first. Turn scrolling off to keep
selecting hotbar slots. Opening chat during a peek keeps your place. Otherwise closing a
peek returns to the newest line.

Peek uses the existing chat backing without input, tabs or mouse hovers. Hiding the HUD,
leaving SkyBlock, warping or opening any screen ends a peek. SkyHanni permits some menus.
We block all of them to protect search fields. A key held from a screen needs a release
and a fresh press. Only preferences persist.

Rules can read `everyday.chat_peek_open` and `everyday.chat_peek_available`. The latter tracks
hook health in `/sbu diagnostics`. Check readability under left-side HUD cards in a busy Hub
and in the vanilla theme during the live playtest.

## Help key

Some features offer one small errand: take an item out of your sacks, open a product at the Bazaar, warp to an auction that ends, or call Maddox. The chat line then ends in a button such as
**[Fetch 8]**, and one click does it. Or bind **Do what is offered** under Controls (unbound by default) and press it: the newest offer
goes out. One press or click sends at most one command, through the same limit as the command keys, and each offer is done once.
Nothing is ever sent by itself.

For developers: `api.command.HelpOffers`. A feature hands over one of a closed set of errands (`Fetch`, `Bazaar`, `Call`, `Warp` to a listed place), never a command.
An offer lasts at most ten minutes, a press within 0.4 s of a new offer does nothing, and a button does only its own offer.
`help.next` holds what the key would do and `help.sent` fires after it. Used by
[Pablo, Sirih and Avorius](combat-fishing.md#pablo-sirih-and-avorius-776-combatcrimson_npcs), Fetch quests of the
[factions](combat-fishing.md#faction-reputation-and-quests-combatcrimson_quests), the
[Stonks Auction](prices.md#stonks-auction-itemsstonks) reminder,
[Slayer rewards](combat-fishing.md#slayer-rewards-and-maddox-430-combatslayer_rewards) and
[Waiting for you](#waiting-for-you-everydaywaiting).

## Share key (`everyday.share`)

SkyHanni sends a prepared line with one key. So do we, and you see it first. Bind **Share** in
Controls under Skyblock Ultimate (it starts unbound). When a feature has something worth sharing, a
small card above the action bar shows the exact line, where it goes and the key. One press sends it.

| Feature | What waits on the key | How long |
| --- | --- | --- |
| [Vanquisher](combat-fishing.md#vanquisher-439-combatvanquisher) | Your Vanquisher, or one nearby your party does not know about | while seen in the last minute |
| [Diana sharing](combat-fishing.md#diana-sharing-542) | The rare mob you dug up | while it lives, seen in the last minute |
| [Diana fight timers](combat-fishing.md#diana-fight-timers-653) | Your measured kill time | 20 s |
| [Fishing shares](combat-fishing.md#sharing-catches-and-spots-630-fishingshare_key) | A rare catch | 60 s |
| [Sharing coordinates](combat-fishing.md#sharing-coordinates-556) | Your block, only after you press the key with nothing else waiting | 10 s |

- **One press, one message.** Holding the key, a rule, a timer or a feature can never send. Each mob
  or catch goes out once. The shared `keybinds.min_gap_ms` gap of the command keys applies, and every
  sent line is in the log.
- **The newest one wins.** Sending it brings back the one before, if it still holds.
- **What you see is what you send.** If the card is hidden, or changed less than 0.4 s ago, the first
  press sends nothing: the card shows the line, or the space above the action bar does when you hid the
  card. Press again within 10 s to send it.
- **Party, guild, co-op or all chat**, chosen per feature, party by default. Party lines stay hidden
  while Hypixel says you are not in a party. All chat gets a warning colour on the card.
- **Nothing waiting?** The press shows the line with your own block and area, the next one sends it.
  `world.coord_share.key_at_once` sends it with the first press.
- Changing server drops coordinates. No key bound, no card. To change a line before it goes out,
  type the feature's token (such as `!vq`) in chat instead.

`everyday.share.enabled` turns the key and the card off. `share.label` and `share.channel` say what is
waiting. `share.sent` fires after a press sent something, with `owner`, `label` and `channel`.

### For add-on authors: ShareOffers

```java
var share = context.own(context.service(ShareOffers.class).open(context.featureId(), sent -> { }));
share.set(new Offer("mob" + id, "Vanquisher", Channel.PARTY, "x: 1, y: 2, z: 3 | Vanquisher", 60_000, true));
```

Experimental. `set` again with the same key to update the line; `clear` when it is no longer true. There
is no way to send. A line with a break, a control character, a `§` or more than 252 characters is
refused. `whenIdle` is asked when the player presses the key while nothing waits. `Handle.key()` names the key when a press would send your line, for a hint such as "Press G".

### Not verified yet

Press it once in a real party for each feature, and check that SkyHanni and SBO turn the
coordinates into a waypoint.

## Warp screen (`everyday.warp_screen`)

`/sbu warps`, or the key **Warp screen** in Controls (unbound), opens the SkyBlock islands as one picture. Each
island is the button of its own warp, and its other warps stand beside it. One click sends one `/warp` and closes the
screen. It is a menu, not a map: no other players and no mobs. A dot on an island says that you
are there and which way you looked when it opened (not on somebody else's island).

- **Type** and what does not fit fades. The best match is ringed and Enter takes it. Every name a warp answers to
  counts (`golem`, `gold`), and so does its island. `/sbu warps crypts` opens it with that word typed.
- **Keyboard:** the arrows walk over the picture, Tab goes through everything, Enter or Space takes a warp. Typing
  always goes to the search. The narrator reads the name, the island and what is locked.
- **Locked** warps are gray, and the line at the bottom says what opens them: the Travel Scroll's source, MVP+, or an
  earlier portal. This is known only after you opened Fast Travel, once per profile and session. Until then nothing is
  gray and the line says so. A locked warp asks for a second press, since you may have unlocked it meanwhile. If the
  server refuses, [Short commands](#short-commands-everydaywarp_alias) names the scroll.
- **Favorites:** right-click a warp (or press + on it, - to undo) to keep it at the top. The last four you used on
  this screen follow, until you close the game.
- Warps only Bingo profiles have appear once Fast Travel lists them as open. The Carnival, Jerry's Workshop and the
  Garden say when they open.

`menu_button` (off) puts a **Warps** button beside the Fast Travel menu, which closes that menu first. `favorites`
holds the kept names, with spaces between them.

The trigger `everyday.warp_screen_used` carries `warp`. The islands, names and icons are in
`data/everyday/warp_screen.csv`, kept by hand; `WarpCatalogTest` checks that no warp is missing or on the wrong
island. The islands are drawn from plain rectangles in the colors of the [scoreboard](#scoreboard-lines-everydayscoreboard_lines)'s islands.

### Not verified yet

- Whether the server still takes every word. They are the words of the short commands.
- Whether Fast Travel writes the locked line for each island's own warp, not only for the extra ones.

## Shortcut wheel (`everyday.radial`)

Bind **Shortcut wheel** in Controls. On SkyBlock with no screen open, hold the key, flick toward
an icon and release. The world keeps running. The gesture starts wherever the pointer appeared.
Moving past the ring still works. Return within 16 GUI pixels of the starting point or press
Escape to cancel. Left click also selects. Arrows or WASD step around the wheel and Enter selects.
Losing focus or changing worlds cancels the hold.

SAFE. One deliberate selection closes the wheel before sending at most one logged command through
the Command keys gate (`keybinds.min_gap_ms`, default 300 ms). No queue, repeat or container click.
Current destinations and commands missing a value such as `{skyblock.island}` are dimmed and inert.

- `enabled` and `click_select` start on. The key starts unbound. Reduce motion skips the 120 ms fade.
- `slices` is a JSON array in settings. Each entry has `id`, `label`, `icon`, `command` and optional
  `islands` and `hide` arrays. Live modes and data ids work alike. Use `[]` for an empty wheel.
- Blank text restores Island (`/is`, hidden at home but not on another player's island), Hub (`/hub`), Garden (`/warp garden`),
  Storage (`/storage`), Pets (`/pets`), Wardrobe (`/wardrobe`), Sacks (`/sacks`) and Bazaar (`/bz`).

`/sbu radial edit`, or **Edit** at **My own shortcuts** in the settings, opens the wheel in the
[editor](ui-toolkit.md#editor-for-the-players-own-lists): name, command, icon with its picture, islands and order.

Use `/sbu radial list` to see ids and skipped entries. With eight slots full, free one first.

```
/sbu radial remove sacks
/sbu radial add zoom minecraft:spyglass "sbu zoom" Zoom
/sbu radial move zoom 1
/sbu radial label zoom Look closer
/sbu radial icon zoom minecraft:map
/sbu radial only zoom hub mining_3
/sbu radial hide zoom hub
```

Quote multiword commands. Omit the island list to clear a filter. `/sbu radial reset` restores
defaults. Click the reply to `/sbu radial share` to copy an `sbu-radial1:` code (Base64 JSON).
`/sbu radial import` or `/sbu radial import <code>` replaces the wheel after validation.
Invalid codes leave it alone. Invalid entries and commands flagged by Command keys are named and skipped.

`everyday.radial_count` counts slices offered here, even when closed. `everyday.radial_used` fires
with `id` and `command` after a successful send. Rules cannot open or select. The feature caches
the list until an island or settings change. The host drains one binding each tick and computes
chip positions once per opening or resize.

### Not verified yet

- Check all eight destinations on Hypixel, including unlocks or Booster Cookie requirements for
  Storage, Pets, Wardrobe, Sacks and Bazaar. Hypixel's warp cooldown can outlast our gate.
- Check a real mouse side button, CursorKeeper after reopening menus and the feel of an off-centre start.
- Check that the ring fits at the largest GUI scale, including an 854 × 480 window.

### Not done yet

- Reshaping open Hypixel menus, nested rings, more than eight shortcuts and drag and drop.

## Held HUD layer (`everyday.hud_layer`)

Enabled everywhere. Bind **HUD cards on a key (hold or press)** in Controls (initially unbound). In `/sbu hud`,
choose the scope with **E**, then press **G** to edit its held layout. Select a card and press
**H** to change visibility, or move and scale it. Press **G** again to compare, then Done.
An island inherits held cards from everywhere unless you edit them for that island.

- `key` defaults to `hold`. With `toggle`, press once to show and again to hide. Screens hide
  the layer except chat in toggle mode. Changing islands keeps the latch. Disconnecting clears it.
- `mode` defaults to `add`. Use `replace` for held cards alone. Alerts and cards with active
  warnings keep their usual layout. Empty cards stay out of the way.
- `/sbu hud held` latches or releases the layer in either mode. In hold mode, press and release
  the key to dismiss a latch. The details key still expands cards independently.

`everyday.hud_layer_available` reports key registration even before binding.
`everyday.hud_layer_shown` reports visibility. After the initial reading, changes fire
`everyday.hud_layer` with the boolean field `shown`. The layer itself stays silent.

### Not verified yet

- Check fades and glides at 60 fps and very high fps on full Garden and dungeon HUDs.
- Check sharing the details binding (both should apply) and binding Tab. The vanilla player
  list draws after our HUD and may cover cards.
- Check replace mode during live dungeon warnings.

### Not done yet

- A visible editor control for the layer and a dedicated player-list hold option.
- A synthetic `hud.held` value for card content and multiple held layers.

## Scoreboard lines (`everyday.scoreboard_lines`)

Choose what the scoreboard says. On by default, and nothing changes until you change something.
`/sbu scoreboard` (or **Edit** beside *My lines* in the settings) lists every line that is there now.
Switch one off, move it with **Up** and **Down**, or add one of your own.

- **Hide.** Each line goes by what it is, not by its numbers, so `Bits: 250` stays hidden at 300, on every island and
  after a restart. A heading such as *Objective* or *Slayer Quest* goes with everything under it. A new line from Hypixel
  always shows until you hide it.
- **Move.** Lines you moved keep their order wherever they appear. A line that is not there now keeps its place for
  later. Date, place, coins and the website stay where every look puts them. They can be hidden.
- **Add.** Up to ten lines of your own, under the coins until you move them. **New** offers sixteen ready-made ones: Bank,
  Accessory Power, Power stone, Pet, Cookie, Arrows, Party, Mayor, Mithril, Gemstone and Glacite Powder, Cold, North Stars,
  Dark Auction, My clock and Ping. `/sbu scoreboard add bank` adds one by name. Or write one with any value the mod knows,
  as in your own widgets: `/sbu scoreboard add Vault: {skyblock.bank:short}`, with `&a` for a color. `/sbu values` lists the
  names. A line stays away while its values are unknown or zero, and while the server shows a line with the same word
  before the colon.
- **Room.** The game shows 15 lines. Blank lines give way first, then your own, never the server's.

- **An island of its own.** `/sbu scoreboard here` gives the island you are on its own list, which starts as the one
  for everywhere and from then on is the only one that counts there; `everywhere` drops it. The editor's title names
  the island it edits. `reset` clears every list.

Other commands: `list`, `hide <line>`, `show <line>`, `remove <n>` and `reset`. It works in all three looks and on the
game's own scoreboard. Only the picture changes: values, trackers and recordings still read the server's lines.
Streamer mode and text replacements apply on top. A scoreboard that counts something (kills, points) and anything outside
SkyBlock stay as sent. `/sbu status` says whether the hook is in.

### Not verified yet

The line shapes come from our recordings of 2026-12-14. Dungeon and Kuudra scoreboards were not in them: a teammate's
line there counts as a heading of its own. Playtest step `scoreboard_lines`.

A card docked beside the scoreboard still measures the server's lines, so a long line of your own can reach under it. The
fix is one read in `platform/ui/VanillaHudRects`, which waits with `hud-vanilla-position` for Marc (docs/review-sheet.md).

## Tab widgets (`everyday.tab_widgets`)

Open `/sbu hud`, select a tab section and press **H** to pin it. Drag it into place.
Press **E** before editing for this island only. Use **G** to edit the held layer
and put Commissions and Powders there to see them only while holding your HUD layer key.
To have the same cards on other islands, select them and press **W** for every island, or **Ctrl+C**, warp, press
**E** and **Ctrl+V** for one more.
The feature is on by default and every card starts hidden. It reads your current tab
without opening it or changing your Hypixel settings.

Run `/sbu tab` to list the current keys and numbered lines in local chat.
The card shows the header value and the first two lines. Hold the details key for the rest.

- `/sbu tab lines commissions 1,3` shows those lines in that order.
- `/sbu tab lines powders Gemstone,Mithril` follows labels even if the rows move.
- `/sbu tab lines skills all` uses up to `max_lines` (6 by default, 1–15).
- `/sbu tab lines skills default` returns to the compact view.

Known sections have a small picture before their title; turn off `icons` to leave it out.
Turn off `meters` to hide progress bars. With `groups` enabled you also get Profile
(including level, bank, interest, Soulflow, Fairy Souls and Gems), Pest traps (including Full
Traps and No Bait), Pet (including training, sitter and Kat), Area (including Dungeon and
Server) and Dungeon party (players 1–5). Each member stays available separately.
Mining Event and Event keep their following timer. Duplicate names get suffixes like `_2`.

Missing sections, blank sections, advertisements, players columns and the footer stay off
the HUD. `hide_none` also skips cards containing only None or Not announced. The editor
shows where a section appeared this session, how to add it in `/tab` when missing and
whether another card covers it. You can show both. Streamer mode hides party and dungeon
player details. The saved list contains keys and titles only. It remembers 48 cards by
default (`max_sections`, 16–80), dropping the oldest absent cards first. A fingerprint of an
evicted key prevents repeat discovery events without keeping its title or rows.

Dedicated readers include `everyday.extra_stats`, `combat.stacks`, `foraging.sweep`,
`everyday.fire_sale`,
`everyday.pet`, `everyday.mayor`, `everyday.effects`, `combat.bestiary`, `items.essence`,
`items.minion_helper`, `garden.composter_cost`, `garden.best_crop`, `garden.contest_medals`,
`garden.pest_finder`, `mining.commissions`, `mining.powder` and `mining.events`.

### Not verified yet

Use the optional Hub playtest step `tab_widgets`. Record Hub, Dwarven Mines during a
Mining Event, Garden with empty traps, a dungeon with masked party members and the Rift.
Check indentation, timers, empty values, groups and quiet warps against the real tab.

## Fire Sale (`everyday.fire_sale`)

The reader is on by default. The card starts hidden and all alerts are opt-in.
Show it with **H** in `/sbu hud`. It shares the Mayor card's place. Hold the details
key to see the last reading outside the automatic window. This reads only the tab,
independently of the chat filter. It never sends anything or opens a shop.

The Hub and Private Island showed Fire Sales in recordings. The Garden, Crimson Isle,
End and Spider's Den omitted them. The last reading stays in memory across islands
and profiles until you turn the feature off or close the game. A fresh section wins.
An hour reading ages as an estimate like **in ~44h**. At zero the card disappears.
The estimate expires one displayed unit later. Only stock replacing a countdown
confirms a start. The recorded countdown has no item names, so no reader can identify
upcoming items from it.

Each item shows remaining stock and total. A missing amount shows the total alone, without a
meter. **+1 more** means the tab counted another item but omitted its line. Stock
shows its age after ten minutes and expires after six hours without confirmation.

Settings under `everyday.fire_sale` include the `enabled` switch and the following.

- `watch` starts empty. Enter comma-separated parts of item names, ignoring case.
  A match can give one quiet notice even on the first reading.
- `low_percent` gives a second notice at or below 10% by default (0–50, 0 off).
- `alert_start` defaults off. Enable it for a notice on any confirmed start.
- `soon_minutes` defaults to 10 (0–60, 0 off). Only minute or second readings
  open this window. The card also appears for two minutes after a confirmed start
  or a watched or low notice.

Values under `fire_sale` are `active`, `count`, estimated `starts_seconds`, and
`item`, `left`, `total` for the first watched match or first listed item. Unknown
values are absent. `unread` counts unrecognized lines only when positive.
The `started` trigger carries `count` even with start alerts off. `watched` and
`low` require a match and carry `item`, `total` and `left` when known. Each fires
once per sale or matching item across warps.

### Not verified yet

Use the optional `fire_sale` playtest. Record the last hour and times above two days,
hour rounding, sold-out lines, million totals, multiple items, any running end time
and which other islands show the section.

## Carnival (everyday.carnival)

This SAFE feature starts enabled. Foxy's Chivalrous Carnival perk and Hub mode are required.
The first area and sidebar after a warp are a quiet baseline. Walking into Carnival can show
one small reminder about the 25 free tickets at the Carnival Leader. The tracker remembers
both a reminder and a claim per profile and UTC day. There is no warp or repeat timer.

The Pirateman or Cowboy greeting starts a fresh game. A game name on the sidebar takes
precedence. Catch a Fish relies on that name. Centred results or a game-complete line end
the round, as do three seconds without the title. Leaving the area, losing the perk or
switching islands clears the run without scoring it. Only the running game holds world reads.

The card hides in menus. It shows score, whole tokens at one per 100 points, time when
available and the game's stats. Hold details for sidebar tokens, ticket status, personal
bests, remaining yearly goals and unseen fruit counts. The result includes finished goals
and a new personal best when applicable. Best scores survive year changes.

Open Carnival Goals to establish the yearly baseline. The first lore line identifies the goal.
Sand, cod and arrow distinguish the shared score sentence, with the next line as fallback.
The last COMPLETE line and completion chat are authoritative. Up to three measured open goals
for this game show progress. Green ticks indicate a measured target reached in the run.
Game totals count locally observed endings and only appear after the menu baseline.
A new chat completion in the current game gives one small line. The yearly set of 15 and
game counts reset at the SkyBlock year boundary.

- **Fruit Digging.** Sandstone counts a dig, stairs remove a cell. Reveal tags and nearby
  clues constrain a seeded shuffle of remaining fruit. The solver stops at 256 accepted
  samples, 4,000 attempts or 3 ms of sampling. Below 50 accepts it labels base rates
  low confidence. Points include Apple and Cherry stacks and the next-dig effect.
  The pick balances expected points, danger and hidden neighbors. Labels show the mode,
  bomb odds, revealed contents, clues and guesses over 60%. The card compares the sidebar
  fraction with observed unique fruit without changing the deck based on an unknown counter.
- **Catch a Fish.** The card tracks streak and counts distinct Yellow Fish heads seen.
  Only matching heads get outlines. Streak increases estimate catches. Sightings cannot
  confirm Yellow Fish catches, so that goal waits for a completion or menu reading.
- **Zombie Shootout.** Helmet then chestplate determines the color. Visible zombies get
  a timer from first sight, and the twelve known lamps get a red outline and six-second
  timer when lit. A single kill with a 120-point increase estimates diamond kills.
  Early lamp shutoffs estimate hits. A tilde marks estimates and they never complete goals.

All marks respect depth. No through-wall cues, target ranking, crosshair lines, input,
NPC answers, auto-digs or claims. The API has no dropped anchor items. Only explicit
no-fruit Anchor chat contributes. Fruit textures are absent.

Under `everyday.carnival`, `card`, `goals`, `goal_line`, `tickets`, `fruit_solver`,
`fruit_labels`, `fish` and `shootout` default on. `sound` defaults off. `result_seconds`
defaults to 8 (0–30). `solver_boards` defaults to 4,000 (500–20,000, hard sampling cap
4,000). [Values and triggers](customization.md#carnival) include the live card, scores,
tokens, best and remaining goals, start, end, goal and ticket events.

### Not verified yet

Use the optional Hub Carnival recording step. Check the Fisherman greeting, fish result
title, Fruits fraction, yearly reset, armor slots, lamp transitions, head height, estimated
counts, score conversion and Carnival result box. The two wiki-only messages and speculative
variants are listed in [game state](game-state.md#carnival).

## Carnival perk planner (`everyday.carnival_perks`)

On by default, and only visible beside the Carnival's own perk menus. There are six shops with 24 permanent perks,
19,800 tokens in all.

- **In a shop:** each unfinished perk with its level, the next tier and what is left ("150 of 600"), green when your
  tokens cover the next tier, and the tokens still missing for the whole shop.
- **In Carnival Perks:** all shops, the one whose event comes next first (a running mayor event counts as now), up to
  three tiers your tokens buy right now in that order, and what is missing for everything. A tier of 1,000 tokens or
  more is not named while a known shop still has a cheaper one: each tier gives the same 2 SkyBlock XP. A shop you have not opened
  says "open once", and sums then end in `+`.
- **Games left:** missing tokens divided by your own average over about the last ten finished games. Without a
  finished game it is left out.

Levels and tokens are kept per profile. The price in the game's lore wins over the bundled list
(`data/everyday/carnival_perks.csv`, NotEnoughUpdates-REPO, MIT), and a perk or tier the list does not know still
counts. A menu with a shop's title but none of its perks is ignored.

Not verified live: the cost lines, the slot layout and the token item. Use the optional Carnival perk planner step.

## Rabbit collection (`everyday.hoppity_collection`)

Open /cf to learn the collection total and production boosts from Hoppity's Collection.
Page through the collection to fill in individual duplicate counts. Each menu reading replaces
the corresponding counts silently. A live new rabbit adds one until the next summary reading.
The card shows the last reading plus that increase. A duplicate adds one to the known count,
which is a lower bound until that rabbit's page has been read. The default cap follows the lore
“+10% extra Chocolate per duplicate, up to +100%!” Beyond ten, chocolate payouts still count.

The rabbit line supplies its name and rarity in plain text. A meal or Hitman egg within the
preceding two seconds supplies the source. A Garden visitor also supplies context for two
seconds. A matching purchase before the result sets `bought`. Without context, a factory or
milestones menu open now or within three seconds gives `factory` (strays, milestones and Side
Dish together). Otherwise the source is `other`. A new, duplicate or matching barn crush
within three seconds resolves the find. Another rabbit or a timeout leaves the outcome
unknown. Warping drops an unfinished find. A crushed rabbit does not increase the collection.

The per-profile history separates each SkyBlock year's spring Hunt from finds outside it.
The Rabbits card is hidden until you show it in `/sbu hud`, and then appears only after a find
during the current Hunt. Hold HUD details for
rarities, sources, meal eggs, boosts, cap counts and previous totals. “Of seen” covers learned
rarities only. Hunt numbers use the year minus 345.

Settings under `everyday.hoppity_collection.` are `card` (on), `hide_islands` (dungeon,kuudra),
`new_line` (off), `cap` (10, range 1–50) and `history_hunts` (5, range 1–20).
[Widget values and triggers](customization.md#rabbit-collection) include collection progress,
boosts, Hunt totals, cap count, latest rabbit, each find, new rabbits and first live completion.
Menu reads never send notices or fire rules.

### Missing by island

Beside Hoppity's Collection a panel lists the islands your missing rabbits are tied to, the one with the most rabbits
first (six rows; between equals, the one with fewer eggs to go). Point at a row for its rabbits by name. A tie is
**Resident** (an egg found there can be it), **Current Hotspot** (this Hunt only: a reading from another year or
outside the Hunt does not count) or a requirement of unique egg locations, shown as found/needed. A rabbit with two ties to one island
counts once there. The panel knows only pages you have opened and says how many are left; pages are remembered per
profile, and a new rabbit leaves the list without opening the menu again. Other requirements are not listed.
Setting `island_panel` (on).

### Not verified yet

Record two collection pages, the summary, requirements and last lore line. The resident, hotspot and requirement lines
follow SkyHanni's examples; how the egg line wraps and whether every missing rabbit is a dye need that recording. Only the possible
`COMMON RABBIT` style line lacks a reference. Check chat order for strays, milestones, Side Dish,
Hitman, shop and Abiphone purchases and Garden visitors. Capture special perks, barn crushes
and any chocolate icons. Use the optional Rabbit collection playtest.

Compact chat can group egg finds and Hitman claims. The collection reads each original separately.

### Not done yet

No complete rarity table, menu overlay, coloured dyes by requirement,
duplicate chat numbering, leaderboard change or factory duration. The chat filter
can run before queued rabbit facts arrive, so a duplicate number there could name the wrong count.

### Smoldering Polarization

Each Re-heated Gummy Polar Bear adds one hour. `effects.smoldering_seconds_left` reports seconds remaining, zero after expiry, clearing or a complete /effects menu without it. The value is absent when unknown, in Dungeons and in the Rift. Missing tab and footer entries leave it unchanged.

## What you are doing (`everyday.activity`)

Marks, guide lines and beams that belong to something else than what the player does now rest ([#1660](https://github.com/Maltenn/SkyblockUltimate/issues/1660)).
On by default. Nothing is sent, clicked or moved.

**By itself.** The mod goes by what you do, never by the island alone. Standing in the Dwarven Mines is no sign of anything.

| Activity | Signs |
| --- | --- |
| Commissions | One of yours moves on or is done, the Commissions menu. Not when a finished one lies unclaimed for 20 minutes |
| Mining | Mining XP. It takes over from commissions after 6 minutes in which none moved on |
| Trees | Logs cut, Foraging XP |
| Honeyhives | A hive clicked or looted |
| Critters | One caught, Hunting XP |
| Farming | Farming XP, and Combat XP on the Garden (pests) |
| Fishing | A line in the water, a Hotspot Radar, Fishing XP, a little for a rod in hand |
| Combat | Combat XP, but only once the other activity rested for 2 minutes: a mob on the way ends nothing |
| Diana | A spade used in the Hub |
| Souls | The guide opened, or a second soul or relic found within half an hour. The first counts only while nothing else goes on |
| Quests | A Park quest that is refused or moves on |
| Dungeons | Being in a run |

Each sign adds to a score that halves every 45 seconds, so one log is no sign and four are. A clear one, such as a hive looted, takes
over at once. An activity ends 5 minutes after its last sign, honeyhives and souls after 30. Another island ends it too, except souls
and commissions. Cutting and breaking on your own island is building.

**By your pick.** Press **B** (Controls, "What are you doing?") or type `/sbu doing`, and click one. What belongs to the island you are on comes first.
A pick starts a guide by itself: Honeyhives leads to the nearest hive, Souls opens the hunt, Trees leads to the nearest tree on Galatea and Torrhus Canyon.
Is it done on another island, the Help key offers the warp. A pick wins over the signs and outlives warps and fights. It ends with **Auto**, after
2 minutes of clearly doing something else, or after 45 minutes without any sign of it. `/sbu doing trees` and `/sbu doing auto` do the same in words.

**What rests.** The table is `core/doing/ActivityTable`, with two kinds:

- **Needs its activity** (routes, which lead from place to place): commission route and target, honeyhives, the next tree, Park
  quests, fishing hotspots, trophy spots and wormholes. They show nothing until the first real action or your pick. Glacite gem veins wait
  too, but a **Gem to farm** you chose shows at once.
- **Rests while you do something else** (marks of places): critter spots, gem veins and locations on the Hollows, monoliths, Fairy and Enigma
  Souls, relics, Glowing Mushrooms, area minibosses and a few more.

Everything that is not in the table always shows: dangers, your own waypoints and lines, events, dungeons, rescue missions. Floor Drops too, since they only
mark what is in sight. Cards are not touched, they have their own rules.

**The profit card.** After a minute one small line shows the activity and its coins, after 10 minutes its coins per hour (one good drop in the first minute read 281M/h), from the same counters as [Earnings](#earnings), and with
the details key held the sum and the time. It stays away where nothing is counted
or costs are ahead. Commissions and the mining between them count as one stretch.

**Settings** under `everyday.activity.`, all on: `detect` (off: only your pick counts), `rest` (off: everything shows as before), `profit`.
Values for widgets and rules: `player.doing` (`trees`, `hives`, ...) and `player.doing_picked`.

**For developers.** The experimental `api.skyblock.Doing`: say `did(activity, proof)` for a sign only your feature hears, ask `begun(activity)` before a
round starts by itself, and listen with `onChange`. A new feature that leads from place to place gets a line in `ActivityTable`.

### Not verified yet

How fast the signs add up is tuned on paper and in tests, not in a long live session. Playtest step `activity`.

