# Engine audit, 2026-12-22

Scope: the shared engine (`api`, `core`, `domain`, `testkit`, `platform`), not the features. Core and domain fixes have a
regression test. **Fixes in `platform` are only compiled**: they need a run of the game (last section).

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `HudEditor` | Scrolling, nudging or deleting while a card was being dragged lost the drag; releasing the mouse then crashed the game. | Such an edit ends the drag first. |
| `HudEditor` | A selected card whose feature was switched off (kill switch, repeated errors) stayed selected and broke drawing. | It is dropped from the selection. |
| `TrackerStore` | Counts were saved only after 10 quiet seconds. During farming or fishing there are none, so a crash lost the whole session. | Saved after a minute of changes at the latest. |
| `SaveSlot` (new): settings, trackers, waypoints, custom widgets, HUD layout | A failed write was never retried, and an older save could overwrite a newer one. | Writes stay in order; a failed one is retried. |
| `HudHost` | Quitting with the HUD editor open lost the layout changes. | Saved on exit. |
| `SkyblockUltimateClient` | Downloads shared the save queue, so a slow server held up saves. On exit one failing step skipped the rest. | Downloads have their own thread. Every exit step runs, and exit waits up to 5 s for writes. |
| `SkyblockUltimateClient` | An exception in one part of the tick or in handling a game fact could crash the game. | Each part is guarded and logged. |
| `ValueRegistry`, `SettingsStore`, `FeatureManager` | An error in one feature's value or setting listener stopped the other listeners and never counted against the feature. | It counts against that feature only. Listeners a feature adds later from an event or a scheduled task are not covered yet. |
| `HudRuntime`, `HudHost` | A linkage or assertion error, or a layout error, in one card took down the whole HUD. | That card alone fails. |
| `CardFlow` (#959) | Cards too large for the free space were stacked on top of each other. | Placed one by one in the nearest free spot. |
| `PriceFeed`, `ItemCatalogService`, `DataRepoClient` | Downloaded prices, items and live data were thrown away when the cache file could not be written (disk full). A cache dated in the future was never refreshed. | They apply anyway; a future date refreshes at once. |
| `HttpDataFetcher` | A download that stalled halfway never ended, so nothing was fetched again until a restart. | It fails after 90 seconds. |
| `SettingsStore`, `AtomicFiles`, guide, notices, playtest | One mistyped value or a damaged file could reset everything stored there. | The bad value is skipped, or the `.bak` file is read. |
| `ItemGuardRegistry` | If a guard failed while writing its note, the item was not protected. | It stays protected. |
| `NameTagTextRegistry` | A rewriter that failed and was switched off could end all name tag rewriting. | The others continue. |
| `PlaytestHost` | Ending a run could switch a kill-switched feature back on; the last log lines could be lost. | Fixed. |
| `SelfTest` (#159) | The guide check failed when there was nothing left to capture. | 0 is fine when no pattern is unverified. It also checks that no tick part failed. |

## Lesson: features must share one `Values` object

`AcrossWarps` and about a dozen features key what survives a warp by the `Values` instance. The first version of the
listener guard wrapped it per activation, which would have wiped that memory on every warp. Feature tests caught it.
`FeatureManagerHealthTest.everyActivationGetsTheSameServices` now does too.

## Checked, nothing to fix

- Trackers on a profile switch, and when the name arrives before the id.
- Event bus, scheduler, chat dispatcher, election, Bazaar history, profile valuation.
- Packet hook fallbacks, bounded caches, share-string and key import limits, text input state, recording format.
- Style codes, conditions and templates, Discord link, update notices.

## Found by the game test

- **#959, second half:** the game test still found overlapping combat cards after the `CardFlow` fix, because one page held
  more cards than fit. Kuudra is now its own activity, and the Rift's cards moved to the Rift. Checked in game with
  `:platform:runClientGameTest -PsbuEditor` (about 90 seconds). The full test passed otherwise on the state before this
  change, except the NPC portrait skins, which need a skin server the cloud cannot reach.

## Needs a live check or a decision

- **Exit and tick guards, #159:** run `:platform:runClient -PsbuSelfTest`, then quit once with the HUD editor open and once
  while recording, and check that both files are complete.
- `HudEditorScreen` builds its picture outside its try/catch, so an error there can still crash the game. No such error is
  known.

## Not read

- core: `SettingsPage`, `EditorChrome`, `HudEditorView`, `CanvasMotion`, most UI widgets, `ElementLayout`, themes, board,
  NPC dialogue, `RecipeRegistry`, `ItemCatalog`, `GameDataParser`, waypoint reader and writer, diagnostics, log and note pages.
- domain: `TabSheet`, `LoreLayout`, `CompletionEngine`, `SkyblockCompletions`, playtest script and log, `MenuTypes`,
  `GuardMenus`, `ChatClassifier`.
- platform: `SbuCommands`, `NpcDialogueHost`, settings, styles, welcome and tour screens, `ItemCard`, vanilla menu skins, REI
  and JEI. Render hooks were only checked for having a try/catch.
- `api` and `testkit` were not reviewed on their own.
