# Bug hunt: platform, the files not read before (2026-12-22)

The platform files that [engine.md](engine.md) lists as not read. Nothing here was run in the game. The fixes have no unit
test, because they need Minecraft; the style name fix has a new check in `SetupGameTest`, which compiles but was not run.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `HudEditorScreen` | The picture was built outside the try/catch, so an error in one card's preview crashed the game | Building and drawing are both guarded; the next frame builds it again, and the error is logged at most three times |
| `HudEditorScreen` | Ctrl+V while a card was held: the drag went on and wrote the card's old place over the pasted layout | Pasting ends the drag first |
| `StylesScreen` | A name being typed was lost when Back was clicked or another screen opened | The name is saved when the screen goes away |
| `StylesScreen` | Two Undo clicks before the next frame restored a style that was already back, with an error | The second click does nothing |
| `TooltipStyle` | If the optional container hook did not apply (a new game version, another mod), every wide tooltip could crash the game | Without the hook the tooltip is treated as not over a slot |
| `CollectionLogScreen` | An error while the open page refreshed crashed the game | Guarded and logged, like the drawing |
| `SbuJeiPlugin` | Calls into JEI on the client tick were not guarded. No JEI error is known; this is a precaution | An error is logged once and hiding JEI's categories stops for the session |

## Checked, nothing to fix

- `SbuCommands`, `NpcDialogueHost`, settings, welcome and tour screens, note and sheet screens, `Styles`, `Looks`.
- `ClientMenuHost` and `ClientMenuScreen`: our own menu is not captured as a Hypixel menu.
- All mixins (optional, null player or level, thread), render limit, name tag and zoom hooks, `WorldShapeRenderer`.
- `ItemCard`, item hooks, menu buttons, sign prices, vanilla skins and styles, chat helpers, map and block readers.
- REI plugin, recipe stacks, recorder, playtest, notes, microphone and own sounds, capture classes.

## Needs a live check or a decision

- **Render limits in dungeons** (`RenderLimitHook.skipDungeon`): the first verdict per entity is kept. If the server sends a
  prop's name or equipment after the first drawn frame, that prop is never hidden. Not proven.
- **Chat tab on a warp** (`ChatStyle.sessionEnded`): a disconnect sets the tab back to All. If that event fires on a warp,
  the tab is lost while Hypixel's own channel stays. Check with one warp.
- **Failed style save** (`Styles`): the style counted as published before the file was written. Fixed: a failed write is
  tried again when a screen closes and at exit.
- **Own sounds** (`FilePlayer`): one file in an odd format (a WAV with a sample rate of 0) turned off all own sounds for the
  session. Fixed: only that file fails. A missing sound device still turns them off.
- **Only the game can confirm:** the HUD editor looks the same (`-PsbuEditor`), Ctrl+V while dragging, style names
  (`-PsbuSetup`), tooltips (`-PsbuTooltips`), the collection log, and a start with JEI and with REI.
- **Build:** `:platform:check` does not compile the game tests. `build` does, or run `:platform:compileGametestJava`.

## Not read

`SelfTest`; `SkyblockUltimateClient`, `GameTexts` and the tour's sample screen (`TourStage`) only in part.
