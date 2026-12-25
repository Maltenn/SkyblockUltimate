# Round 9, part B: PR 1469 in items, everyday, foraging, mining and world

New and changed classes read whole at the pull request's head. Three faults fixed, each with a test that failed before.

| Where | What was wrong | Now |
| --- | --- | --- |
| `PriceAlerts` | a price that stayed reached for more than six hours was announced again after the next warp | the news stays fresh while the price stays |
| `PriceAlerts` | `/sbu alert clear hyperion` removed every alert | it removes nothing and names `/sbu alert remove hyperion` |
| `AlertList` (same commit) | "Below" with a capital letter was refused; the highest price allowed (10,000b) was confirmed but dropped from the list | both work |
| `BazaarPins` | "Since yesterday" also stood over 30 minutes of samples, as we only have some from while the player was on | "In the last 40m", "In the last 5h"; "Since yesterday" from 18 hours on |

## Checked, nothing to fix

| Where | Why it holds |
| --- | --- |
| `OrderGuard`, `OrderCheck` | price for one times amount against the depth of the book; what lies beyond the depth never adds a loss; a short form (1.2M) or a line we cannot read asks nothing; both sides are before tax; prices older than 5 minutes ask nothing |
| `ListingGuard`, `AuctionUndercut` | the asked price is for the stack, and so are the lowest BIN, usual and NPC price; no lowest BIN means no question; the item is forgotten when the menu closes |
| Second click | the registry lets the same click through within 3 seconds, whatever the prices did meanwhile |
| `AliasBook`, `AliasCommand`, `AliasList`, `WarpAlias` | a command the server declares always wins; a replaced command is not replaced again; the finished text is checked for risk and length; one damaged line is dropped alone |
| `BitsPool`, `BitsStatus` | what was told is saved per profile and starts over only with a new Cookie; waits for the profile id and the end of a fight |
| `LeaveConfirm`, `InFight` | a finished run counts for its server only |
| `SafariRuns`, `SafariVisit`, `SafariLog` | waits for the profile id; an open visit is saved with each catch and finished later without a line; damaged entries are left out alone |
| `HollowsEdge`, `Scatha`, `BurrowChains`, `StorageStore`, `StorageTags`, `SwitchMarks`, `WandPreview` | reset with the server; services are let go only by the last user; an empty cluster cannot occur |

## Open

- The guard registry (core) remembers a stopped click by the icon's name and count, not by its price. Whoever goes back and
  confirms another wrong price within 3 seconds is not asked again. It takes a sign in between, so it is unlikely.
- An "Item price" in a form we cannot read passes without a word, by design. The two icon texts in the Create BIN Auction
  menu come from other mods and need a live check.
- `LeaveConfirm` learns that a run is over from the dungeon features. With those switched off, it still asks after the end.

## Not covered

The game itself, `StorageSearch` and `StoragePlaces` behind the tags, the settings words, and the code in `api`, `core` and
`platform` beyond what these classes call.
