# Game text audit 2026-12-24: shared patterns, part 1 (`api1`)

Rule 14 check of the shared patterns in `api/`: 99 keys on the list, plus 6 keys in new files that the
list did not hold (`AbilityLore`, `StatPatterns`, `PetPatterns`).

## Counts

| | |
| --- | --- |
| Checked | 105 patterns |
| Confirmed in a recording or in a named reference | 90 |
| Fixed (what they match) | 6, and 1 more in `domain` |
| Label added | 59 |
| Named source no longer in the current SkyHanni | 11 |
| Labelled unverified | 4 patterns; single unproven forms of confirmed ones are in `api1.tsv` (12 lines) |
| Hidden reads of game text | 0 |

## Fixes

| Key | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `cooldowns.lore_mana` | Live lore ends the cost with a glyph (`Mana Cost: 20` + U+E003). The pattern had to match the whole line, so every mana cost read as zero. Ability cooldowns treated mana abilities as free ones and started a timer on a click that did not fire; the Etherwarp mark never said "Mana" | recordings of 2026-12-14 and 2026-12-17 (16 of 18 different cost lines carry the glyph) | glyph optional; the feature tests now use the live line |
| `pet.label` | A favourite pet is named `⭐ [Lvl 95] Black Cat` in the Pets menu and did not match. The active pet, its XP and held item were not read from the menu, and a favourite Mythic Rabbit counted as not owned | recordings of 2026-12-14 and 2026-12-17 | star optional |
| `item.pet_level` (domain) | Same star: a favourite pet had no level as an item | same | star optional |
| `cooldowns.lore_ability` | `DOUBLE TAP JUMP`, `ON SHOOT` and `DIG` became part of the ability's name | recordings | three activations added |
| `chat.filter.spade` | `Follow the arrows to find the treasure!` stayed in chat | SkyHanni `DianaProfitTracker.kt` | added |
| `chat.combat.dojo_test`, `chat.combat.dojo_end` | Only spaces were allowed around the text | Skyblocker `DojoManager.java` accepts any white space | same here (precaution) |

`item.mining.ability_header` only gained a recorded example.

## Labels

- 59 patterns had no label; each now has one with its source.
- `menu.calendar_month` is VERIFIED. Other texts seen in Marc's recordings keep OBSERVED with the recording named:
  the catalogue accepts VERIFIED only with a scrubbed recording in `testkit`, and none was added here.
- `sidebar.combat.magma_*`, `sidebar.combat.dojo_*` (four) and `sidebar.foraging.contest` name SkyHanni's
  `ScoreboardPattern.kt`. SkyHanni 10.0.0 removed that file, so the text could **not** be checked again. The comments now
  say 9.8.0. They stay OBSERVED on the word of the earlier study and are on the unproven list. Other modules name the same file.

## For others

- `menu.exp_share.pet` (items) has the same star fault: a favourite Kuudra in the Pets menu is not recognised.
- `chat.pet.autopet` and `chat.pet.summon`: no recording shows whether a favourite's star is in these messages.
