# The setup tour shows real sizes

- Marc (2027-01-01): what he picked in the walk-through had another size in the game. The sample screen made the hotbar up to 2.5 times
  and cards up to 1.5 times as large to fill the stage, and shrank parts that did not fit.
- `TourStage` now draws one to one in GUI pixels, with the part's own size and the HUD layout's scale (`HudSpace`). **Never zoom or shrink
  a sample there.** A part too large for the stage runs over its edge. Only the tab list, and everything on a very small window, may be
  smaller; the stage then says "Smaller here than in play".
- `SetupGameTest.realSizes` compares hotbar and inventory with the real HUD at GUI scales 2, 3 and 4 and three sizes. A new part with a
  size says where it stands with `TourStage.note` and joins that test.
- The launcher's setup offers no size but the chat's, because it cannot know the GUI scale.
