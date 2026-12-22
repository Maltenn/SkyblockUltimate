# Fourth pass: Diana gear, room done, time away, Bazaar refresh, 2026-12-22

Scope: PR 1023, the listed classes read whole (of the core price service only the changed part), with most of their tests. Nothing was checked on the live server.
The automatic warp and damaged-save check ([docs/testing.md](../../testing.md)) found nothing in these features.
The faults below are of the kind it cannot see: lost state, wrong counts and wrong ages.

## Fixed

Each has a test that failed before the fix, except "Carried", which was found by reading.

| Where | What was wrong | Now |
| --- | --- | --- |
| `world.diana_gear` | Equipment names that arrived before the profile were thrown away when the profile loaded. Empty slots then stayed unknown until the menu was opened. | Read again once the profile is known. |
| `world.diana_gear` | Equipment read in the Rift overwrote the gear worn outside. Back in the Hub the slots were unknown. | Nothing seen in the Rift is stored. |
| `world.diana_gear` | A missing helmet or other armor piece could never be read. The panel kept asking for Stats & Equipment even after a visit, and Crown of Greed was not offered for an empty slot. | The menu confirms an empty armor slot when no piece is worn. |
| `world.diana_gear` | One old sighting of a stored item or a stat source made the panel "stale" for good, because the oldest entry of all counted. | Age counts worn pieces, Griffin, blade, the pet pages and attributes. |
| `world.diana_gear` | An item in the inventory was shown as "Carried 5h ago". | "Carried". |
| `world.diana_gear`, trigger `diana.gear_upgraded` | Opening Pets for the first time with a Legendary and a Mythic Griffin counted as an upgrade. | Quiet until every pet page was read once. |
| `world.diana_gear`, trigger `diana.gear_upgraded` | Putting on Golden Fleece was missed when its name was known before its item. | Compared with the piece worn before. |
| `everyday.away` | "You were kicked while joining that server!" followed by a retry that worked counted as a kick: right after a new connection the feature took "no location yet" for a lobby. It raised the saved kick count and fired both triggers. | A kick needs five seconds outside SkyBlock after a new connection. |

## Checked, nothing to fix

- **Diana gear numbers:** the gain formula, attribute steps with their shard count, sort orders with unpriced rows, the
  price limit, Ironman, and the save with its checksum.
- **Room done and the map:** the two-second grace, once per check and run, silent baselines after a rejoin or a lost map,
  multi-tile rooms, puzzle names, settings read live.
- **Time away:** one Limbo visit over several connections, late profile, the 30 minute cap, turning the feature off, damaged
  records. Both chat patterns match SkyHanni `SkyBlockKickDuration.kt`, and `limbo` matches `HypixelLocationApi.kt`.
- **Bazaar refresh:** rounding, "Now", retry after a failure, a cache file from the future, a rejected background job, and the
  order in which schedule and prices are published.
- **Shared code:** `AttributeLevels` is cleared on a profile switch and on "forget". `LIMBO` is withdrawn on every new
  connection. `FixedPrices` is unchanged for tests that do not set a time.

## Needs a live check or a decision

- **A worn cloak or helmet without a Magic Find or Tracking line** stays "worn bonus unknown", so Golden Fleece and Crown of
  Greed get no rank for it. Counting a fully read item without such a line as 0 would fix that, but set and ability
  bonuses would be missed. This is documented as intended, so it was left.
- **Before the first menu reading** Diana odds publishes 0 Magic Find and 0 Tracking, and the gains start from there. They
  look too high until Stats & Equipment was opened, which the panel asks for.
- **With `foraging.attributes` turned off** the hint "Open Attribute Menu" can never go away.
- **A kick longer than 30 minutes** ends silently, and also hides the line for a Limbo visit in the same absence.
- **"You were kicked while joining that server!" in another game's lobby** starts the SkyBlock kick clock, as in SkyHanni.
- **Limbo and kick order** still need a recording, as the docs say.
