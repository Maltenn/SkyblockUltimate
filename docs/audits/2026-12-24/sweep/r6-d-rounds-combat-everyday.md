# Round 6 D: rounds 12 and 13 (PR 1443), combat to social

The diff of `combat`, `everyday`, `fishing`, `foraging`, `dungeons`, `performance` and `social` against `2f0cd9b10`, read for bugs. Tests with Gradle: `:features:fishing:test` only.

| Fault | Fix | Test (failed before) |
| --- | --- | --- |
| Thunder Sparks now also runs on a Stranded island, but its totals still counted only the Crimson Isle as home. Each new connection to the island set them to 0, and so did the moment before the sidebar names the mode. | The totals end on arrival at another island, whichever one they began on. | `ThunderSparksTest.aStrandedSessionOutlivesAWarpToTheSameIsland` |

## Open, not proven

- `everyday.chat_filter.cheap_drops` (off by default): a drop line that says only "Enchanted Book" is looked up by that name. If a price source ever has a price for plain `ENCHANTED_BOOK`, a valuable book's line would be hidden. No such price was found in the repository; the live lists were not checked.
- `WarpAlias`: the hint is lost when more than 5 seconds pass between typing `/warp x` and Enter.

## Second reviewer: what was left

Read: the changed files the first review had left out (list below). Full `check` of `everyday`, `combat`, `performance` and `social`.

| Fault | Fix | Test (failed before) |
| --- | --- | --- |
| `EnderNodes`: Mite Gel that was sold or dropped counted as put away for the rest of the nest, so as much new gel was left out. | What left the bag is only looked for during 35 seconds. A sack tells its changes within 30. | `EnderNodesTest.soldOrDroppedMiteGelDoesNotHideNewGel` |
| `CollectionBook.load`: one malformed `pins` value made the whole collection log count as damaged. | Only the bad pin is left out. | `CollectionLogTest.aDamagedPinDoesNotCostTheLog` |
| Net worth now counts the Hunting Box, whose sum follows prices. A new price fired "net worth crossed" (only with a step set), and the row named the wrong price source. | The sum moves without a trigger, like storage and museum. The row says "Priced as in the Hunting Box". | `ProfileViewerTest.aNewShardPriceCrossesNothing` |

Small, left as it is:

- `EnderNodes`: gel sold less than 35 seconds before new gel arrives is still taken for put away. Gel that is dropped and picked up again after more than 35 seconds, within the same nest, counts twice.
- `Timers`: a slot whose start and lap are the same event, switched to a countdown, no longer restarts from that event while it runs.

Read, nothing to fix: `ProfileCapture`, both `ProfileIcons`, `ProfileViewer`, `NetWorthBook`, `MagicalPower`, `ProfitBook` (everyday), `KuudraProfitCard`, `KuudraProfitPatterns`, `KuudraFavorites`, `HeadSkins`, `FactionQuestBook`, `SlayerRewards`, `AwayClock`, `DiscordPresence`, and every main class of `performance`.

## Not read

- Tests, words files and bundled data of all seven modules, except the tests changed here.
- The drawing code in `platform` behind the new `performance` settings. The hashes in `HeadSkins` were not compared with their source again.
