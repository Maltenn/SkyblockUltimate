# Nineteenth pass: PR 1256, combat

Read: every changed class in `features/combat` in full or, for the untouched parts of `SpecialMobs`, around the change;
old and new compared method by method. No fault found, so no code changed.

## Checked, nothing to fix

| Where | Question | Answer |
| --- | --- | --- |
| Bestiary, saving | What is lost when a changed look time is saved once an hour? | Only the time itself, by less than an hour, after a restart or warp. Kills, tier, targets, cap, Magic Find, complete, locked, exact, name and area are all compared, and any change is saved at once. The time is used to refuse older readings and to put "~" on a count older than 7 days. A profile change reloads the saved list too, a clock set back saves at once, the file format is the same. |
| Bestiary, pages | Kept item readings | Matched on name, whole lore, category and kind of page; dropped when a pattern is corrected. The time is set to the new look. A malformed item is skipped as before. |
| Bestiary, ranking | First rows, closest mob | Same order, ties included. |
| Kuudra keys | Skipped purse changes and equal readings | The chosen tier, the run's tier and the open shop compare the exact shortage. A late Ironman reading or new prices arrive as `PricesUpdated` and refresh. Starting again after a warp clears the memory. |
| Faction quests | Kept rows, reused matcher, save text | Rows are keyed by the whole quest; the groups are taken before the next line; the text is the same, so old saves load. |
| Kuudra supplies and pearl spots | Kept snapshot, shapes, tag readings | Every write to the arena drops the kept list. The book is marked changed for everything its text holds. Nothing else clears world shapes, so skipping equal ones is safe. Tag readings follow from the text alone, never from an entity id. |
| Pearl arc | Height and ticks split | Same arithmetic. |
| Special mobs | Plain mobs settled with one look | Same answer as the full read, with and without tag colours; usual health is still learned from the whole update before anything is judged. |
| Number text | Grouping, k and M | Same for 0, 999, 1,000, 999,999 and 1,000,000. |

## Needs a live check or a decision

Nothing new.

`:features:combat:check`: green, 1,159 tests.
