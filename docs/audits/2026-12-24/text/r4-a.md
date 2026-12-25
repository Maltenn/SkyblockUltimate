# Game text audit 2026-12-24, round 4 a: garden alerts, contest calendar, Carnival perks, beach ball

Scope: the commits 507de7c88 (#1390), fe2571092 (#1391), e6dedcd79 (#1378) and a70419ca1 (#1377). 23 new patterns checked: 20 confirmed in
a recording or a reference mod, 1 fixed, 2 relabelled UNVERIFIED (the price lines `150 Carnival Tokens` and `25 Kernels` are built from SkyHanni's
general price reader, nobody has a whole line). 1 pattern added for a hidden case. Ten things are still open (table of round 4, `a`).

## Fixes

| Key or file | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `menu.calendar.zoo_day` | Only `(40h)` was read. Near days count down as `(04h 36m 05s)` or `(16m 15s)`, so the Legendary pet was missing from the month page shortly before a zoo. | Recording 2026-12-14: `All day: Bonus Fishing Festival (04h 36m 05s)`. The zoo's own line was not recorded near. | Any countdown of hours, minutes and seconds; test through the calendar page |
| `tab.garden.visitors_locked` (new) | A new Garden showed "Next visitor in Not Unlocked!". | SkyHanni GardenVisitorTimer.kt compares with `Not Unlocked!` | No time is offered then; test through the panel |

## Proven

- **Recording 2026-12-14 and -17, replayed:** contest calendar on three month pages (15 of 15 contests read, the countdown agrees with the
  page to the minute, boosted crops and `Melon Slice` right), Atmospheric Filter in the Accessory Bag (`+5% Brass from Visitors` in Winter),
  Sowdust, `Queue Full!`, `MAX PESTS`, the zoo's two calendar icons. No errors.
- **Carnival perks:** the recorded task list names all six shops with their 24 perks and the same number of tiers as our list. It has no costs.
- **Tables:** Anita's 15 tiers equal SkyHanni-REPO `AnitaUpgradeCosts.json`; both ball skins equal its `Skulls.json`; Oringo's order equals
  SkyHanni's formula; all item ids exist in recordings or references.
- **Gift marks:** the Ironman sign stands last on the name plate, also behind an emblem (recorded, `ᛝ♲`). The gold gift emblem was recorded, the green and
  red signs were not.
- **Scopes:** no island check stands in the way of a text. SkyHanni reads the beach ball only in the Hub, we read it everywhere.
- **Sounds:** the four commits play only our own alert sounds and read none of the game's.

## Still open

`READY` and a running pest cooldown, shortened Sowdust, contest cape and charmed visitors rest on SkyHanni alone: our recordings have none of them.
