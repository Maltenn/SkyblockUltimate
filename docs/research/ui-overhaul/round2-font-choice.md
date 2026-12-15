# Round 2: choosing the typeface

Marc on round 1 (2026-12-15): no "pixely Minecraft-looking font"; he wants "very clean and
professional". This note picks the smooth typeface that replaces the bitmap font in our own UI
(HUD cards, settings, editor, menus). Visual references are premium apps and praised game UIs only;
Minecraft mods were looked at for how text rendering works, never for their look.

Comparison image: [docs/design/overhaul/round2/font-compare.png](../../design/overhaul/round2/font-compare.png).
Each row is one family on `#111328` with text `#EDEEFF` and muted `#9AA0C8`: 8, 9 and 10 px regular,
a 12 px title plus numbers, and on the right the 9 px regular and 9 px bold lines enlarged 4x with
nearest-neighbour so every pixel is visible. Rendered by headless Edge (grayscale anti-aliasing, the
same kind of coverage a glyph atlas produces), fonts from Google Fonts and Fontshare, metrics measured
in the page.

## 1. What the game does with a TTF font (this decides a lot)

- Vanilla's `ttf` provider has only `file`, `size`, `oversample`, `shift` and `skip`. Glyphs are
  rasterised once into an atlas and the font is "stripped from any font properties other than the
  glyphs themselves (like kerning or ligatures)" ([Font definition](https://minecraft.wiki/w/Font_definition)).
  Current versions rasterise through FreeType ([Caxton issue 77 stack trace](https://gitlab.com/Kyarei/caxton/-/issues/77),
  [AnyFreeType](https://modrinth.com/mod/anyfreetype)).
- Consequences:
  1. **No OpenType features.** `font-variant-numeric: tabular-nums`, `ss02`, `cv05` and friends do
     nothing in the game. Whatever we want (tabular digits, a tailed `l`, a serifed `I`) has to be
     **frozen into the default glyphs** of the file we ship, at build time.
  2. **No kerning.** A typeface whose look depends on tight spacing plus kerning (Satoshi, Manrope,
     Outfit) loses most in the game. A typeface with open, even spacing (Inter, IBM Plex) loses least.
  3. **One raster size per atlas.** Text is crisp only when the atlas is drawn at the size it was
     rasterised at. Rasterise at the real screen size (font size x GUI scale), not at GUI pixels.
- Our own UI already draws through `platform/ui` (the painter), so we can own a font id such as
  `skyblockultimate:ui` with per-scale atlases, and never touch `minecraft:default` (chat, signs and
  other mods keep the vanilla font; see [typography-density.md](typography-density.md) §3).

## 2. Candidates, measured

`cap` = cap height in em (bigger = larger-looking at the same px size). `x/cap` = x-height over cap
height (bigger = more legible small). Digits: are the default digits already the same width?

| Family | Licence | cap (em) | x/cap | Default digits | `tnum` feature | What the render shows |
| --- | --- | --- | --- | --- | --- | --- |
| **Inter** | OFL 1.1, no Reserved Font Name ([licence](https://github.com/rsms/inter/blob/master/LICENSE.txt)) | 0.730 | 0.75 | proportional | yes | Clearest at 8 px of all eleven; open spacing survives the lost kerning; neutral and premium. `Ilil1` ambiguous unless `cv05`/`cv08`/`ss02` are frozen in |
| **Geist** | OFL 1.1, no RFN ([licence](https://github.com/vercel/geist-font/blob/main/OFL.txt)) | 0.710 | 0.75 | proportional | yes | The most "futuristic Vercel" look; tighter than Inter, so 8 px clumps a little (`coins`, `Essence`); `Ilil1` hard to tell apart |
| Geist Mono | OFL 1.1 | 0.710 | 0.75 | tabular | yes | Good digits, but mono text in a sentence (`Pest  3:41  -  12,480`) is far too wide for a HUD row |
| Manrope | OFL 1.1 | 0.720 | 0.75 | proportional | yes | Very tight; at 8 to 9 px words run together; its tabular `1` leaves visible holes (`1, 1 1 1,110`) |
| Outfit | OFL 1.1 | 0.700 | 0.69 | proportional | yes | Geometric, round; smallest x-height of the OFL set, muddy at 8 px |
| Space Grotesk | OFL 1.1 | 0.700 | 0.70 | proportional | yes | Character (odd `1`, `0`, `3`) that reads "quirky tech", not clean; slightly rough at 9 px |
| Satoshi | **ITF Free Font License, not OFL** ([Fontshare](https://www.fontshare.com/)) | 0.720 | 0.68 | proportional | yes | Handsome at 12 px, cramped at 8 px; licence forbids re-hosting the files without ITF's written consent ([summary in a project's licence notes](https://wiki.adom.inc/api/pages/adom/adom-theme/files/fonts/LICENSES.md)), unclear for a public LGPL repo. Out |
| Sora | OFL 1.1 | 0.730 | 0.74 | proportional | yes | Wide and friendly; a few per cent wider than Inter and its round, wide shapes read softer than "professional" |
| Plus Jakarta Sans | OFL 1.1 | 0.750 | 0.72 | proportional | yes | Largest caps, but tight and with a short x-height relative to them; 8 px is busy |
| IBM Plex Sans | OFL 1.1, **Reserved Font Name "Plex"** | 0.700 | 0.74 | **tabular** | yes | Most legible `Il1` (serifed `I`), digits tabular by default; looks corporate and humanist, not futuristic; RFN means a modified (feature-frozen) copy must be renamed |
| JetBrains Mono | OFL 1.1 | 0.730 | 0.75 | tabular | yes | Same problem as Geist Mono: fine for a code view, too wide for live HUD numbers |

All eleven loaded and rendered; tabular widths were checked by measuring `1111111111` against
`0000000000` with and without `tabular-nums`.

## 3. What the praised game and app UIs do

- The interfaces most often called clean are set in one neutral grotesque, with numbers in the same
  family: Apple's SF Pro (tabular numbers, size-specific tracking; [Apple HIG Typography](https://developer.apple.com/design/human-interface-guidelines/typography)),
  Vercel's Geist ([Geist text](https://vercel.com/geist/text)) and Linear, which runs on Inter.
  Inter was designed for screens at small sizes ([rsms.me/inter](https://rsms.me/inter/)).
- Game HUDs praised for clarity (Destiny 2, Apex, Valorant, Overwatch 2) use a single sans for body
  and numbers and keep display faces to a few big titles; numbers sit in tabular figures so they do
  not jitter while they tick. One family, two or three weights, is the common pattern. A mono face is
  used for code, not for stats.

## 4. Sizes and tracking

- Inter publishes size-dependent tracking ("dynamic metrics"): tracking = -0.0223 + 0.185 x
  e^(-0.1745 x size) em ([Inter dynamic metrics](https://rsms.me/inter/dynmetrics/)). That gives
  **8 px: +0.024 em, 9 px: +0.016 em, 10 px: +0.010 em, 12 px: 0, 14 px+: slightly negative.**
  Since the game drops kerning, apply this as extra advance per glyph in our painter.
- Map to the GUI pixel scale of our UI (cap height of Inter = 0.73 em):

  | Role | Size (GUI px) | Cap height | Weight | Tracking |
  | --- | --- | --- | --- | --- |
  | Caption, muted labels | 8 | 5.8 | Regular 400 | +0.024 em |
  | Body, HUD rows | 9 | 6.6 (close to vanilla's 7) | Regular 400 | +0.016 em |
  | Numbers in rows | 9 | 6.6 | Medium 500, tabular | +0.016 em |
  | Card titles, section heads | 10 | 7.3 | Semibold 600 | +0.010 em |
  | Screen titles | 12 to 14 | 8.8 to 10.2 | Semibold 600 | 0 |

  At the usual GUI scale 3 to 4, a 9 gp line is 27 to 36 screen pixels tall, so Inter is rendered at
  a size where it is crisp. The 8 px column in the image is the worst case (GUI scale 1).
- Uppercase labels (`SKYBLOCK`) only at 9 px Semibold with +0.06 em extra tracking, and at most two
  words; prefer sentence case.

## 5. Shipping it

- Ship static Inter Regular, Medium and SemiBold (three files) from the official release, subset to
  Latin, Latin-1 and the symbols we draw (`·`, `•`, `✓`, `↺`, `×`, arrows), keeping `OFL.txt`.
  Freeze `tnum`, `cv05` (tailed `l`), `cv08` (serifed `I`) into the default glyphs with fontTools
  ([opentype-feature-freezer](https://github.com/twardoch/fonttools-opentype-feature-freezer)) in a
  build step. Inter has no Reserved Font Name, so the modified files may keep the name; record the
  change in the notice.
- Fallback for any glyph Inter lacks: the vanilla font, through the provider chain.
- Licence fits the repo: OFL fonts may be bundled with software of any licence as long as they are
  not sold on their own and the licence travels with them ([OFL FAQ](https://openfontlicense.org/ofl-faq/)).

## Recommendations

- **Family: Inter** (OFL, no Reserved Font Name) for every piece of our UI text, numbers included.
  It is the most legible candidate at 8 to 10 px on the indigo surfaces, and its open spacing suffers
  least from Minecraft dropping kerning. Geist is the runner-up if Marc wants a sharper "tech" look
  in titles only.
- **Weights: three at most**: Regular 400 (body, labels), Medium 500 (numbers, values),
  SemiBold 600 (titles, accent headers). No bold, no light.
- **Sizes (GUI px): 8 caption, 9 body and HUD rows, 10 card titles, 12 to 14 screen titles.**
  9 px Inter has a cap height of 6.6 gp, close to the vanilla font's 7, so layouts keep their rhythm.
- **Tracking from Inter's dynamic metrics:** +0.024 em at 8, +0.016 at 9, +0.010 at 10, 0 at 12;
  +0.06 em more for the rare uppercase label.
- **Numbers: tabular, same family, not a mono face.** Freeze `tnum` into Inter's default digits at
  build time, because Minecraft's TTF path ignores OpenType features. Geist Mono and JetBrains Mono
  made a full HUD row about 15 to 20 % wider than Geist in the test (12 px line: 246 px against 211 px).
- **Disambiguate `Il1`:** freeze `cv05` and `cv08` too, so item names and codes such as `Il1`
  cannot be misread at 9 px.
- **Render path:** our own font id (`skyblockultimate:ui`) in `platform/ui`, rasterised at screen
  size (font size x GUI scale) per scale, grayscale anti-aliasing; never replace `minecraft:default`.
- **Ruled out:** Satoshi (ITF licence restricts redistribution), IBM Plex Sans (RFN "Plex" forces a
  rename after freezing, and its look is corporate rather than futuristic), Manrope, Outfit, Plus
  Jakarta Sans (too tight or too small an x-height at 8 to 9 px without kerning), Space Grotesk
  (quirky), Sora (wider and softer).
- **Next check:** put Inter into the round 2 mocks at 480 x 270 GUI px and capture one in the dev
  client at GUI scales 2, 3 and 4 before the decision goes into design-language.md.
