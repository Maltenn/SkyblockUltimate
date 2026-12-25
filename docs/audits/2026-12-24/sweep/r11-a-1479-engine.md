# Round 11, part A: PR 1479 (looks) and 1478 (text) in api, core, domain and platform

Read from the code, not played. The features were other reviewers' parts.

| Where | What was wrong | Now |
| --- | --- | --- |
| `WorldShapeRenderer` (marks in the world) | Lines got a dark rim. With "through walls" set to always, the rim of a line to something alive (a pest) was drawn through walls, though the line itself was not. | Rim and line use the same rule: walls hide what is alive. `WorldShapeRendererTest` |
| `CardFlow` (cards make room) | Cards that belong to the bars at the bottom counted as fixed. The level bar and Extra stats, which start at the same spot, lay on each other, and neither made room for a card the player placed there. Both are off until the player adds them. | They first make room for each other and for placed cards, then everything else flows around them. `CardFlowTest` |

Both tests were seen failing first.

## Checked, nothing to fix

- **Packing:** every loop has a limit; the last reserved place is given up before cards overlap; saved positions are not touched.
- **Motion:** draw lists are replayed, not recorded again; a changed value shows its true number from the first frame.
- **Mark fades:** what is alive stays marked as alive while it fades; a new world starts without a fade.
- **Folded menu panels:** a card with only a title and a chart is never cut; rows keep their click after folding.
- **Real minus sign in short numbers:** nothing found that reads it back or tests for `-`.
- **Settings, list and studio pages:** the cross closes as Esc does; a list with refused text says so once first.
- **Bazaar pages:** an arrow title outside the Bazaar's own sections counts only once its items prove it.

## Open

- `ShareOfferKey`: with the Share card hidden, the line to be sent now comes up a quarter of a second after the first press. A quick double press sends it before it can be read.
- `CompletionLearner`: "Left-click to call!" is marked as seen in a recording of 2026-12-17 that is not in the repository, so it could not be checked here. The warp and Bazaar texts are in the recordings of 2026-12-14.

## Not read

Game tests and critique sheets (not run), the pictures, the language files, `NotePage`, `SoundPickerPage` and `KeysPage` beyond their changes, and the end of the `SettingsPage` and `CollectionLogPage` changes.
