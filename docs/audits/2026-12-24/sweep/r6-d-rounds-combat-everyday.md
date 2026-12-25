# Round 6 D: rounds 12 and 13 (PR 1443), combat to social

The diff of `combat`, `everyday`, `fishing`, `foraging`, `dungeons`, `performance` and `social` against `2f0cd9b10`, read for bugs. Tests with Gradle: `:features:fishing:test` only.

| Fault | Fix | Test (failed before) |
| --- | --- | --- |
| Thunder Sparks now also runs on a Stranded island, but its totals still counted only the Crimson Isle as home. Each new connection to the island set them to 0, and so did the moment before the sidebar names the mode. | The totals end on arrival at another island, whichever one they began on. | `ThunderSparksTest.aStrandedSessionOutlivesAWarpToTheSameIsland` |

## Open, not proven

- `everyday.chat_filter.cheap_drops` (off by default): a drop line that says only "Enchanted Book" is looked up by that name. If a price source ever has a price for plain `ENCHANTED_BOOK`, a valuable book's line would be hidden. No such price was found in the repository; the live lists were not checked.
- `CollectionBook.load`: one malformed `pins` value makes the whole collection log count as damaged. A copy is kept.
- `WarpAlias`: the hint is lost when more than 5 seconds pass between typing `/warp x` and Enter.
- `EnderNodes`: Mite Gel that was sold or dropped still counts as put away, so the same number of new gel is left out until the next nest.

## Not read

- combat: `KuudraProfitCard`, `KuudraProfitPatterns`, `KuudraFavorites`, `HeadSkins`, most of `FactionQuestBook`, the first part of the `EnderNodes` and `SlayerRewards` diffs.
- everyday: `ProfileCapture`, `ProfileIcons`, `ProfilePages`, `ProfileViewer`, the ends of `NetWorthBook`, `MagicalPower` and `Timers`, the middle of `ProfitBook`.
- performance: all but `HeldItem`, `PlayerArmor`, `SkyView` and part of `SmoothTeleport`. social: the setting and value declarations at the top of `DiscordPresence`, and `AwayClock`.
- Tests, words files and bundled data of all seven modules.
