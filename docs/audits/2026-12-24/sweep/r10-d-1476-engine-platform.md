# PR 1476: engine and platform

Scope: `api`, `core`, `domain` and `platform` in merge 0fd2f1279. All tests of core (1501), domain (807) and platform (370) pass.

| Severity | Fault | Fix | Test |
| --- | --- | --- | --- |
| Medium | The slot labels key and the "name only" key also worked while the player typed in the recipe book's search, JEI or REI: a letter hid the labels or cut the tooltip | `ItemViewKeys` asks the same question as our other menu keys (`ItemKeys.typing`) | None: it needs a real screen. Checked by reading and compiling |
| Medium | "Press to switch" counted a held key again when the next menu opened, or when a text field lost the keyboard. Presses made in a "hold" mode also left the labels switched off for a later change to "press to switch" | The registry follows the key itself and counts a press only in that mode, in a menu | `SlotLabelKeyTest`, 3 tests |
| Medium | The icon search blocked the client thread for 130 to 200 ms per typed letter with 7,000 items (measured) | Words are prepared once, each hit is ranked once | `aLetterThatFitsEverythingDoesNotFreezeTheGame` (a time limit with a wide margin) |
| Low | On a 320 wide window the icon results ran over the edge of the sheet | Only as many as fit are shown | `onASmallWindowTheResultsStayOnTheSheet` |

The five named tests fail on the old behaviour and pass now.

## Read without a fault

Pausing trackers (`TrackerStore`, `PeriodTotals`: time up to the pause counts, nothing is lost, a warp keeps the pause, the file format is the same),
`ShownItemHook` and its optional mixin, `LoreSplice`, `TooltipRegistry`, waypoint import and export (old codes, hidden places, opacity, marks),
`TeleportRay`, `RecipeCommand`, `Contacts` with its licence file, `RenderPlan`, `FeatureKeys`, `ActionBarReceived`, `ItemReader.shown`.

## Open

- With the "name only" key held, a name changed in `/sbu look` or by a text replacement shows as the game's own name.
- `/viewrecipe NAME 2` prefers an item called `NAME_2` to page 2 of `NAME`. No pair of such items was looked for in the full item list.
- `TeleportRay` against the live server: aim at walls, corners and stairs and compare where the player lands.
- `/show` in chat: record one hover, to check that its first line is the item's name.
