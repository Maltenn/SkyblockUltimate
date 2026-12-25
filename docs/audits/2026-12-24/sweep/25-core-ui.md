# Sweep 25: core ui, hud, studio, custom, render, setting, dialogue, note

Every fault below was seen in a failing test before the fix.

| Fault | Fix | Test |
| --- | --- | --- |
| **High.** A card that starts under another card went to the bottom left, over the chat, when that other card was not there: its feature off, asleep on this island, or taking turns at another place. Examples: Goldor tasks under Terminal times, Dragon profit under End Stone Protector, Kuudra overview under Kuudra health. | The absent card stands in as a hidden card (`StandIns`), on the HUD and in the editor. | `HudRuntimeTest.aCardUnderOneThatIsAwayStaysInItsColumn`, `aCardUnderOneThatTakesTurnsHangsUnderTheSharedPlace`, `HudEditorTest.theCanvasPutsACardWhoseUpperNeighbourIsAwayWhereTheHudDoes` |
| **Medium.** A card dropped under one that had made room jumped away, or was tied to the screen instead of the card above it. | Attached cards follow (`CardFlow.follows`); on a tie the snap takes the card the drop lands under (`Snapper`). | `HudEditorTest.aCardDroppedUnderOneThatMadeRoomStaysThere` |
| **Medium.** For cards that take turns, the show switch on the card page changed the whole place, and Reset did not bring all of them back. | `HudEditor.toggleShow(id)`; Reset covers every card of the place. | `HudEditorTest.aCardThatTakesTurnsHasItsOwnShowAndAResetBringsAllBack` |
| **Low.** At the right of the screen a card jumped to the left edge of its column while the card above it was hidden. | The side comes from the nearest card that is there. | `CardFlowTest.aHiddenCardInBetweenDoesNotChangeTheSide` |
| **Low.** A HUD size of `NaN` in an edited or shared layout was accepted. | It counts as size 1. | `LayoutCodecTest.aSizeThatIsNoNumberIsTheUsualOne` |

The button in `HudEditorScreen` that calls `toggleShow` has no test of its own; only the model is tested.

## Found, not fixed

Found by reading, not proven with a test:

- Undo on the settings page, for a feature the kill switch holds off, can save "off" as the player's own choice.
- Hiding and showing a card stores its default place. If we later move that default, the card stays at the old one.
- If another program holds the settings file at start and there is no backup, a later save can replace it.
- A style file from a newer version can be overwritten by an older one.
- Under a hidden first card at the right edge, a card sits at the edge instead of 8 px in (looks only).

## Read without a fault

custom, note, setting (`LookPreset` in part), hud and its editor except the files below, dialogue (`PortraitIdle` in part),
studio except the files below, `ListPage`, `ElementLayout`, `LayoutMemo`, `LegacyText`, `ElementText`, `ServerColors`, `DrawList`, `anim` except clocks
and `Easing`, the text field, slider, swatch, dropdown, scroll list and `UiRoot`; in render the limits, plans, links, glides,
zoom, screenshots, far terrain, swaps, cooldown shades, screen effects and steady blocks.

## Not read

- hud: `HudEditorView`, `CanvasMotion`, `Glyphs`, `CardLook`, `CardIcons`, `StyleCatalog`, `StyleRequest`.
- studio: `Names`, `NameWords`, `Form`, `Examples`, `PickButton`, `CrossButton`, `PlainField`.
- ui: `Surfaces`, `Themes`, `Theme`, `ThemeCodec`, `ContainerLook`, `TextCanvas`, `RoundedRect`, `AlphaPainter`, `CardEffect`, `board`,
  and the widgets `Toggle`, `Choice`, `Segmented`, `Button`, `Panel`, `Component`, `Feel`, `Marks`, `Label`, `FillColumn`.
- render: the registries for block looks and outlines, camera glides and views, drop outlines and sizes, head sizes, held items,
  HUD fixes, screenshots, shulker looks and social players.

## Only live Hypixel can settle

- F7 phase 3 with Terminal times and Goldor tasks on: Goldor tasks hangs under the score column, not over the chat.
- The End, during a dragon fight: Dragon profit stands in the column at the place of End Stone Protector.
