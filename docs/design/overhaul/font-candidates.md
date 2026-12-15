# Font candidates (round 3, branch claude/font-candidates)

Marc's round 3 answer: "Font: try another" than Inter. Five OFL-1.1 candidates, each rendered in
game exactly as Inter is (TrueType provider, oversample = GUI scale, same sizes and weights) at GUI
scale 2, on the same sample: the Garden HUD cards (with the details key held), the settings rows
(search "style") and an item tooltip with numbers.

- Source: the variable fonts in the official Google Fonts repository (`google/fonts`, `ofl/<name>`),
  with their `OFL.txt`; static Regular 400, Medium 500 and SemiBold 600 cut with fontTools'
  instancer (`tools/fonts/instance.py`). Licence copies sit next to each font.
- Render: `gradlew :platform:runClientGameTest -PsbuFontCompare` (only the comparison runs);
  `UiFonts.setFamily(...)` switches the family, test only. Sheets: `tools/fonts/compose.py
  <screenshots> <out>` (written by Codex, checked).

## Ranking

1. **Sora**: the most futuristic of the five and still the most legible at 9 GUI px (tall x-height,
   open shapes, clear digits). Costs about 5 % more width, so cards grow a little.
2. **Geist**: the cleanest, most "premium app" look; crisp digits. Slightly tight at 9 px
   ("1.2M/h" crowds); would want +0.5 px letter spacing.
3. **Space Grotesk**: the most character (flagged 1, distinctive 4 and g), techy; less neutral in
   long tooltip lore.
4. **Manrope**: elegant, but smaller and lighter than Inter at the same size, thin colons; would
   need one size up.
5. **Exo 2**: the strongest "techno" flavour, but the smallest and lightest at 9 px; reads gamey.

Inter stays the most even baseline. Not merged: the decision is Marc's.
