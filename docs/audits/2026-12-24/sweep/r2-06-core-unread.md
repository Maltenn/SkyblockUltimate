# Round 2, 06: core classes nobody had read

Checked by reading and by tests in `core` and `platform`. The game was not started.

| Fault | Fix | Test |
| --- | --- | --- |
| High. A save file that could not be used at the start (held by another program, or from a newer version) was replaced by the first save. Settings, styles, HUD layout, waypoints, trackers and item looks | It is renamed to `<name>.broken` before the first save | `SaveSlotTest.aFileThatWasNotReadIsKeptWhenItsPlaceIsNeeded`, `SettingsPersistenceTest.aFileAnotherProgramHeldAtTheStartIsNeverReplaced` and `aFileFromANewerVersionIsKeptBesideTheBackup`, `SavedStylesTest.stylesFromANewerVersionAreKept` |
| Medium. Undo in settings saved a remote switch-off as the player's own "off" | Undo puts back the stored choice, or none | `SettingsPageTest.undoPutsBackThePlayersOwnChoiceUnderARemoteSwitchOff` |
| Medium. Hiding and showing a card pinned its old default place, so a later version could not move it | The layout remembers that the card was never moved (`"default": true`). Cards pinned by older versions stay where they are | `HudEditorTest.hidingAndShowingACardDoesNotPinItsPlace`, `HudRuntimeTest.aSwitchedCardFollowsItsDefaultPlace`, `LayoutCodecTest.aCardThePlayerNeverMovedStaysThatAfterSaving` |
| Medium. The HUD editor did not pass on which cards are away, so a card under one was drawn at another place than in the HUD. The held layer editor ignored "replace". Found by reading | The editor passes both on | `EditorCatalogTest` fails when any catalogue method is not passed on |
| Low. A card under a hidden first card at the right edge sat 8 px too far out | It lines up with the edge of the hidden card | `HudRuntimeTest.aCardUnderAHiddenFirstOneKeepsTheRightMargin` |
| Low. Pet and quiver history were not saved again after a failed write | They retry with the next save and at the end | `HistoryStoresTest` |

Each test above was seen failing with the old behaviour put back. Waypoints, trackers, item looks and the
layout file share the first fix but have no test of their own for it. `SavedStylesTest.aFailedSaveIsWrittenWithTheNext`
is an extra check that also passes on the old behaviour.

## Read without a fault

`HudEditorView`, `CanvasMotion`, `Glyphs`, `CardLook`, `StyleCatalog`, `StyleRequest`, `StyleCode`, studio `Names`,
`NameWords`, `Form` and `Examples`, `PickButton`, `CrossButton`, `PlainField`, `Surfaces`, `Themes`, `Theme`, `ThemeCodec`,
`ContainerLook`, `TextCanvas`, `RoundedRect`, `AlphaPainter`, `CardEffect`, `ui.board`, the widgets, `Easing`, the clocks,
the render registries, `RenderLimits`, `Ui`. `ThemeTokens`: names only.

Not read: the `CardIcons` table, most of `LookPreset`.

## Found, not fixed

- A feature held off by the kill switch shows ON on its switch right after a click, until the row is built again. Low, by reading only.
- `WalkedPathBook`: a locked main file with a readable backup may still be replaced. Low, not proven.
- `Marks.fit` can cut an emoji in half. Cosmetic.

## Only the game can settle

- Hide the first card of the right column: the card below keeps its distance to the screen edge.
- Switch a card off, open `/sbu hud`: the card below it stands where the HUD shows it.
