# Review of PR 1260 (stress test fixes)

2026-12-23, after it merged (#1263). Read: every changed line of the mod itself (`git diff cd463f66c 9babf7b95`), and
the code around it. The new bench, test options and docs were only read through.

## Fixed

- **`/sbu guide` could forget ticks.** The guide now takes in patterns that join after it was made. A tick saved for
  such a pattern was dropped from the file when something else was ticked off before the pattern joined, and it came
  back as done after `/sbu guide reset`. Low severity: only the recording checklist. Test:
  `ticksOfPatternsThatComeLaterAreSavedAndReset`.

## Checked and right

- JEI and REI: the areas come from the last drawn frame of the same screen, are empty off SkyBlock and leave out the
  hover card, so their list does not jump. The two plugins round outwards.
- Search box: above the menu, beside it, or at the end of the title's row; `searchBox()` and the panels use the same place.
- Title screen: the wider Quit button is taken from the Options button's width, never from the screen.
- Tabs: the text is cut to the tab's own width; the band above a tab is only drawn for tabs at the top of the screen.
- Number formats: same text as before in English; `checkFormats` runs with `check` in every module.

Not checked: the game with JEI or REI (the PR did), other languages on screen, live Hypixel.
