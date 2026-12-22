# Audit of the new items and profile features, 2026-12-22

Scope: what PRs 983, 998 and 1003 added to `features/items` and `features/everyday`: Museum, the auction
browser, the recipe book (with its changes to craft cost and the shopping list) and the profile viewer
(`/sbu pv`). Every class was read, with warps in mind. Nothing here was checked on the live server.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `MuseumMenuRead` | Opening another player's profile saved their Museum counts (12/647 in the recording) as ours. The slot 34 the reader was built on is another player's icon, "Click to visit!" (`2026-12-14-menus`). | Profile menus are never read. |
| `MuseumChains`, `MuseumMenuRead` | Missing armor sets were only found when the menu name equals the set id. The menu says "Necron's Armor", the id is `POWER_WITHER`, so most sets never appeared in the Missing panel. A `✖` or `✔` before a name also blocked the match. | The mark is dropped and a set is found by the words its piece names share, then by its id. A name that fits two sets is left out. Source: SkyOcean `MuseumRepoData.kt`, Skyblocker `MuseumUtils.java`. |
| `Museum` | Pages read in the last minute before a warp were lost: the profile id goes empty first, and the unsaved book was kept in a field. | Saved as soon as the id goes empty. |
| `ProfileViewer` | Gems, level, bank and worn armor that arrived before the profile name were ignored until they changed. After a join, bank or level could stay missing. | The game's own values are read when the name arrives. |
| `ProfileViewer` | A sheet saved under the bare profile name (when the id line came late) was loaded at a later warp and overwrote newer skills and purse. | Name-only sheets are not saved to or loaded from the tracker. |
| `ProfileBook` | With `profiles_kept` full, a warp dropped the oldest saved profile, because the name shows up as an extra profile before the id. | The passing sheet does not count. |
| `SkillReaders` | At a level cap the bar runs past 100% (Taming 6,428.9% in the recording), which added up to 64 levels to that skill in the average when it came from the action bar. | Capped at 100%, as in the menu and tab readers. |

Each has a regression test. The profile and Museum warp tests were run against the old code and failed there.
The two Museum menu tests were not run against the old code.

## Checked, nothing to fix

- **Auction browser:** page memory, ranking, filters, countdowns, dimming, stale prices, and the baseline after a
  warp. It forgets everything on a world change, as documented.
- **Recipe book:** search, filters, paging, history, cost, profit, fees, stock check, buy list and its escaped ids.
- **Craft cost and shopping list:** the parts changed by PR 1003.
- **Museum:** tooltip, ranking, prices, upgrade chains, triggers after a warp, damaged saves.
- **Profile viewer:** pages, clicks, slots, worth without double counting, damaged saves, profile switch.

## Needs a live check or a decision

- **Museum pages** have no recording at all. Record one category page, the armor sets, and Confirm Donation.
- **Another player's Museum:** if their category pages have the same title as ours ("Museum ➜ Weapons"), their
  donations are still saved as ours. Record a visit.
- **Museum counts** (`items.museum_donated`, `_total`, `_special`) now stay empty unless "Your Museum" shows them.
  A wrong count saved earlier from another player's profile stays until then.
- **Sets whose pieces are named differently** ("Vanquisher Set", "Perfect Armor - Tier XII") are still not found.
- **Skill level-ups:** the action bar gives no level, so the sheet shows the old level with the new percentage until
  the tab list or Your Skills is read.
- **Capped skills:** decided: a full bar at a level cap adds nothing to our average (it counted as almost one level). Progress
  below the cap still counts, so the average moves while levelling; Hypixel's own average uses whole levels only.
- **Profile values from other features** (sacks, wardrobe, accessories) published before the name are not read at
  that moment, because they can still be the previous profile's.
