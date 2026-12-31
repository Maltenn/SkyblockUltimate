# Menu panels on a laptop screen (round 10 of #1703, 2026-12-31)

All 134 menu and tooltip pictures at 1366 x 768, GUI scale 3, and the activities at 3440 x 1440 were looked at.

- **Never break a line by hand in a menu panel.** The panel does it with the real room beside the menu: a `Ui.row` whose
  value does not fit puts it on its own line, `Ui.line` and `Ui.hint` wrap. City Project and Witches Stew guessed the width
  from the number of letters and used up to twice the rows. A test of such a panel gives `update(...)` a width (120) and
  checks the size that comes back, not `naturalWidth()`.
- A row without text leaves a gap: the reforge panel now says what a stone without own stats does (Withered).
- An accessory made of what the player has says "free", not "0/AP".
- The closed chat ends before the crosshair, so at a large GUI scale it is narrower than its setting; the game test says so.

Round 11, the mod's own screens (settings, HUD editor, setup tour, all command pages) at the same size in all three looks:

- A setting may not be called "Show card" unless it is the card's own switch: the settings screen gives every card a row of
  that name (`CardSwitches`). A choice of when it shows is "When to show the card". `SettingsWordsTest` checks both.
- Text that is broken into rows and kept must be broken again when the font changes (the NPC box forgot that).
- With many extra cards switched on, a laptop screen at GUI scale 3 is simply full: cards then lie on the chat and the bars.
  The defaults stay clear of them. "Size of all" at 80 % in the HUD editor makes room again.
