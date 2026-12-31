# Before the profile id

A warp or a login is a new connection, and the profile id is one of the last things to come. What a feature hears before it can be
lost, or kept for the wrong profile. This page says how long that time is, what went wrong in it, and which check watches it now
(2026-12-31, branch `round7/early`).

## What comes when

Measured in the live recordings (`testkit/src/test/resources/recordings/live`), in ticks after the new connection. The `Profile ID:` line
was recorded on four arrivals: three in `2026-12-14-menus`, one in `2026-12-29-f5-solo-mage`.

| What | Tick | Remark |
| --- | --- | --- |
| Connection, island, first nearly empty tab list | 0 to 1 | |
| Sidebar, action bar | 3 to 12, once 21 | |
| Tab list with `Profile: <name>` and the other sections | 14 to 19 | says the name, never the id |
| Worn armor, held item, inventory | as soon as the inventory is loaded | the client sends them again when the name and when the id comes, and after a menu |
| First menu a player opened | 31 | closed 43, the next one opened at once |
| `You are playing on profile:` and `Profile ID:` | **68 or 69** | 3.4 seconds, both in the same tick |

So these orders are real: tab list, sidebar and items before the id on every arrival, and **menus opened and closed again before it**. A
chat line about loot, a catch or a kill in the first 14 ticks, before the tab list has named a new profile, cannot happen: nobody can kill
or catch anything 0.7 seconds after arriving. We ignore that order.

## What went wrong

**Dropped (a).** Every menu that a player opened and closed in the first 3.4 seconds of **any** warp was forgotten by about 30 features:
attributes, Hunting Box, sacks, storage, bank, Bazaar orders, Museum and chapters, collections, tuning, fame, net worth and more. The check
finds 554 values, texts and saved things without the fix below.

**Saved for the last profile (b).** Nothing found, with menus, items, tab lists and sidebars. Trackers stop writing to the old profile as
soon as the name changes.

**Good data overwritten (c).** One: a pet read from the tab list, which does not name the held item, replaced the saved pet with its item
when the id came and nothing was kept under the profile's name.

## What was changed

- **The name tells the id** (`ProfileState`, kept by `StandardServices` per Minecraft account, over restarts). On leaving SkyBlock the id of
  the profile's name is remembered. The tab list says the name after 14 ticks, before anybody can open a menu, and the id is known then. The
  chat line still comes and wins. A name that was never seen with an id waits for the line, as before. Names on the Alpha network are kept
  apart. This one change cures all the menus.
- Single features, for what comes even before the name, or for a profile the mod never saw: `SlayerProfit` (the new profile's quest was taken
  for ended), `SkillReading`, `NewMobTypes` and `Visitors` (the tab list came before the id and does not repeat itself), `PetReadings` (the
  held item above).

## The check

`ProfileOrderTest` in `bench`, about 90 seconds. It plays the same arrival twice through every feature, once with the id first and once
with it at tick 69, and compares every published value, every text on a card, everything said, every saved file, and what is still there on
the next island. It plays all 456 recorded menus, the example lines of the tab list and sidebar on nine islands, and the 23 recorded warps,
on the same profile, after a switch, and on a profile the mod never saw. It was tried without the fixes: it fails without the remembered id,
and names `SlayerProfit`, `SkillReading`, `NewMobTypes` and `Visitors` without theirs. `PetReadings` is covered by the check after
`BankInterestTest`.

`LateProfile` (after every feature test) and `forgetProfiles(true)` on `ReplayHarness` play without the remembered id, which is the strictest
case: nothing there became easier.

**When it fails:** a feature reads something only when it changes, or keeps it only while `PROFILE_ID` is there. Read it again when the id
comes (`state.tabList().widget(...)`, `state.menu()`), or keep it with `Kept`. What costs nobody anything goes on `EXPLAINED` with its reason.

## Differences that stay

All are on `EXPLAINED` in the test:

- ages, moments, checksums over moments, and thousandths of a timer;
- up to 3.4 seconds of play that no counter has on a profile the mod never saw;
- what is kept under the profile's name or in `trackers/unknown.json` until the id is there; no profile takes the latter over;
- `golden_*` says nothing until the first cast after a switch, the Spring Boots say nothing instead of "no charge", the place on the
  chocolate board is known again with the next look.

## Still open

- **A profile the mod never saw:** menus closed before the id need one more look. That is once per profile. Announcing an open menu again
  when the id comes was tried and taken back: it can hold what a chat line has already outdated (a bid on the Stonks Auction).
- **A tab list without `Profile:`** was never recorded. Whether a player can switch that line off is unproven. Then every warp is as slow as
  before.
- **A profile deleted and made again with the same name** has the old id until the line comes: 3.4 seconds, once, go to the deleted one.
- Chat in the first 0.7 seconds after a switch counts for the last profile. Nothing worth counting was seen that early.
