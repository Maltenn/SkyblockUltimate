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

## Round 4: making the three finalists sharper (branch claude/font-variants)

Marc's round 4 answer: likes Sora, Space Grotesk and Exo 2; try outlines, thickness, spacing and
brightness before the final pick ("text a little thicker, it is very thin"). Each knob was rendered
one at a time on the same game-test sample (HUD card with the details key, chat lines, item
tooltip, settings rows) at 1920 x 1080, GUI scale 2 and 3, then the best combinations.

- Knobs (test only, `platform/ui/FontTuning.java`): body weight shift (Regular to Medium or
  SemiBold), a dark indigo edge one device pixel wide (soft shadow down-right, or a faint 4-way
  outline) on our own text and tooltips, text colours lifted towards white, letter-spaced font
  copies (+0.25 and +0.5 gp at the 9 gp body size, `tools/fonts/spacing.py`) and a 2x supersampled
  raster. The TrueType provider has no hinting option (only size, oversample, shift, skip), so the
  raster knob is the oversample. Chat is drawn by the game: its shadow is one GUI pixel, so the
  edge is left off there.
- Render: `gradlew :platform:runClientGameTest -PsbuFontVariants=<file> -PsbuFontScales=2,3`,
  one variant per line (`<label> <family> w<shift> <none|soft|outline> b<lift %>`, family
  `<font>[_ls25|_ls50][_ss]`). Sheets: `tools/fonts/variants.py` (one row per variant) and
  `tools/fonts/final.py` (one column per variant).

What each knob did:

- **Medium body is the biggest win** for all three: stems fill whole device pixels, chat stops
  looking thin. SemiBold is too heavy for Sora and Space Grotesk, right for Exo 2 (the lightest).
- **Soft shadow** gives depth on cards and tooltips without blur; the outline is barely visible
  on our dark surfaces (it would matter over the world only).
- **+0.25 spacing** helps Exo 2 and Space Grotesk at 9 px; +0.5 looks gappy and widens cards.
- **Brighter text** (15 to 25 % lift) is a small gain; muted labels read better.
- **2x raster** is crisper per glyph but shimmers (downsampled without filtering) and narrows
  advances unevenly; not worth it.

Best two per font (final sheet):

| Font | A | B | Recommended |
| --- | --- | --- | --- |
| Sora | Medium body, soft shadow | Medium, +0.25 spacing, 15 % brighter | A |
| Space Grotesk | Medium body, soft shadow | Medium, +0.25 spacing, 15 % brighter | B |
| Exo 2 | Medium, +0.25 spacing, soft shadow | SemiBold body, +0.25 spacing | B |

Not merged: the pick is Marc's. The knobs become real settings only for the chosen variant.

## Round 5: the pick (Marc, 2026-12-16)

Marc's answer (feedback-round5.md): **Space Grotesk, option A** (Medium body, soft shadow). Built
on main as the shipped default of every look that draws our smooth font (Overhaul and Lite; Classic
keeps the game font); Inter is removed. What shipped:

- **Files:** `assets/skyblockultimate/font/spacegrotesk/` holds Medium and SemiBold with `ofl.txt`
  (OFL 1.1, no Reserved Font Name). Cut from the Google Fonts variable font at wght 500 and 600,
  then `tools/fonts/bake.py spacegrotesk` freezes tabular figures (`tnum`; Space Grotesk's default
  digits are proportional, so a ticking `1,234/h` would jitter) and subsets to Latin plus our
  symbols (26 KB each instead of 88 KB). No added tracking (that was option B).
- **Weights, one step up:** the generated definitions are family-neutral now,
  `skyblockultimate:ui_<r|m|sb><size>_x<scale>`; Regular text uses the Medium cut, Medium and
  SemiBold text the SemiBold cut (`platform/build.gradle`). The `TextStyle` weights in code are
  unchanged, so no layout code changed.
- **Soft edge:** every smooth text we draw on our own surfaces (HUD cards, screens, tooltips,
  scoreboard rows) gets the option A edge: `#07061A` one device pixel down-right at 55 % and one
  straight down at 30 % (`UiFonts.edge`). Text over the world keeps its 60 % black shadow (3.3).
  Chat keeps the game's own shadow.
- The comparison harness (`FontTuning`, `-PsbuFontVariants`, the other families) stays on branch
  `claude/font-variants`; it is not on main.
