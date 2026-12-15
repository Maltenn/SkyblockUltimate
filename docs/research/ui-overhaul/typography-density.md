# Typography and density for the visual overhaul

Research for the UI overhaul (Marc, 2026-12-15: "really clean, minimalistic menus", "less is more").
Covers Minecraft's bitmap font, the option of a smooth font, sizes per GUI scale, hit targets and
how much text to show. Ends with rules a reviewer can check and recommendations.

## 1. What the game font actually is (measured on the 26.4 client jar)

- The default font (`minecraft:default`) is a chain of providers: `space`, then the bitmap sheets
  `nonlatin_european.png`, `accented.png` (height 12, ascent 10) and `ascii.png` (8 px cells,
  ascent 7), then `unifont` as fallback. A `filter` on the bitmap part switches it off when the
  player turns on "Force Uniform" ([Font definition](https://minecraft.wiki/w/Font_definition)).
- Cap height 7 px, one descender row, line height 9 GUI px. Each glyph's advance is its trimmed
  width + 1 px ([PaperMC glyph widths](https://forums.papermc.io/threads/minecraft-default-bitmap-font-glyph-widths.624)).
- Measured advances from `ascii.png`: **all ten digits are 6 px** (the font is tabular by
  accident), `A`–`Z` are 6 except `I` (4); lower case varies (`i` 2, `l` 3, `t` 4, `f`/`k` 5);
  `,` `.` `:` are 2 px, `/ % + -` are 6.
  Consequence: numbers line up when **right-aligned**; left-aligned numbers jitter as soon as a `1`
  vs `11` or a `,` appears. A thin separator (`,` = 2 px) is narrower than a digit, so `12,480`
  and `9,999` right-align correctly only because separators fall on the same columns.
- **Small capitals exist in the bitmap font.** All 25 Unicode small-cap letters (`ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡʏᴢ`)
  are in `nonlatin_european.png`, drawn in the same pixel style (there is no small-cap `x`; use
  `x`). So a real small-caps header is possible without a new font, as a *display transform* only:
  keep the source string normal so search, narrator and copy still work.
- The font is pixel art: it is only crisp when one font texel lands on a whole number of screen
  pixels. **texel = GUI scale x text scale must be an integer.** Text scale 2 is always crisp;
  0.5 is crisp only at GUI scale 2 or 4 (at 3 it becomes 1.5 px and smears unevenly); any other
  fraction is never crisp.

## 2. GUI scales and how big the screen really is

Vanilla auto scale is the largest integer with `width/scale >= 320` and `height/scale >= 240`
([formula, MineColonies #9821](https://github.com/ldtteam/minecolonies/issues/9821); the
[UI Scale mod](https://modrinth.com/mod/ui-scale) keeps the same 320 x 240 floor). So:

| Window | Auto scale | Screen in GUI px | One 9 px text line is |
| --- | --- | --- | --- |
| 1920 x 1080 | 4 | 480 x 270 | 3.3 % of the height |
| 1920 x 1080 at scale 3 | 3 | 640 x 360 | 2.5 % |
| 1920 x 1080 at scale 2 | 2 | 960 x 540 | 1.7 % |
| 2560 x 1440 | 6 | 427 x 240 | 3.75 % |

Most players on auto see **about 480 x 270 GUI px**. Design and screenshot-test at that size
first: everything that fits there fits everywhere. Our current card (5 x 4 padding, header 9 + 5
gap, rows 9 + 2) with a header and four rows is about 4 + 9 + 5 + 4·9 + 3·2 + 4 = **64 px tall,
24 % of a 1080p screen at scale 4.** Two of those stacked fill half the screen height; that is the
"tacky" weight Marc sees.

## 3. A smooth font? (TTF provider vs MSDF)

- Vanilla `ttf` provider: fields `file`, `size`, `oversample`, `shift`, `skip`. Glyphs are
  rasterised once into an atlas at `size x oversample`; kerning and ligatures are stripped, and
  anything not matching the oversample is anti-aliased (soft) ([Font definition](https://minecraft.wiki/w/Font_definition),
  [mcfonts TTF provider](https://mcfonts.readthedocs.io/latest/providers/ttf.html)). Good at one
  scale, blurry at the others; no kerning means a modern sans looks loosely spaced.
- [Caxton](https://modrinth.com/mod/caxton) (MIT, Fabric, supports 26.4) renders TTF/OTF as MSDF:
  crisp at any size, real bold/italic, with caching. Limits: MSDF generation is slow first time,
  native binaries only for x86_64 Windows/Linux, and many vanilla UIs assume the old text widths.
- Practical issue for us: a smooth font next to 16 px pixel-art item icons and Hypixel's
  chest menus looks pasted on unless the whole surface is redesigned around it. Font licence
  must allow redistribution (OFL fonts such as Inter or JetBrains Mono do).
- Never change `minecraft:default` itself: that would restyle chat, signs and other mods. Use our
  own font id (e.g. `skyblockultimate:display`) through the text `Style`, so it is opt-in per
  element and falls back to the bitmap font.

## 4. Labels, case, spacing, numerals (general UI typography)

- Uppercase reads worse in long runs; keep it to a few words
  ([USWDS typography](https://designsystem.digital.gov/components/typography/); Smashing's
  [fintech type guide](https://smashingmagazine.com/2023/10/choose-typefaces-fintech-products-best-practices-guide-part2)
  says 3–5 words max). Uppercase and small caps need looser letter spacing (USWDS;
  [Material](https://material.io/design/typography/understanding-typography.html)). With a pixel
  font the only possible step is +1 px per glyph (we draw glyph by glyph for that).
- Tabular figures for any number that changes or sits in a column
  ([Microsoft: figures](https://learn.microsoft.com/en-ca/typography/develop/character-design-standards/figures),
  [Vercel Geist](https://vercel.com/geist/text)). Our bitmap digits already are; a smooth font
  must be chosen with `tnum` digits, or live numbers will wobble every tick.
- Vaadin warns against text below ~12 px
  ([Vaadin typography](https://vaadin.com/docs/v25/designing-apps/typography)). The game font at
  scale 2 has a 14 px cap height on screen, so 1x is fine; half-scale text at GUI scale 2 is
  8 px tall on screen: too small for anything but a decorative tag.
- Contrast: small text needs 4.5:1 against its background (WCAG 1.4.3). Pixel fonts have no
  anti-aliasing to help, so a muted label colour must still clear 4.5:1 on the card.

## 5. Hit targets

- WCAG 2.5.8 (AA): targets at least 24 x 24 CSS px, or spaced so a 24 px circle on each does not
  touch a neighbour; 2.5.5 (AAA) asks 44 x 44 for important controls
  ([W3C](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html)). Apple 44 pt and
  Material 48 dp are the touch equivalents.
- In GUI px (screen px = GUI px x scale): vanilla buttons are 20 GUI px tall (40–80 screen px).
  A list row of 14 GUI px is 28 screen px at scale 2: just above WCAG AA. Anything under 12 GUI px
  fails at scale 2.
- The drawn shape may be small; the **hit rectangle** must not be. Pad the hit area invisibly
  (the WCAG 16 px + 4 px padding trick), and make the whole row clickable, not just the toggle.
- "Clicking around doesn't work" is usually a hit rectangle that differs from the drawn one
  (offsets after layout, scroll offset not applied, a parent eating the event). A test that
  clicks the centre of every interactive element's drawn bounds and expects it to fire catches it.

## 6. "Less is more" rules a reviewer can check

Each is pass/fail on a screenshot at 1920 x 1080, GUI scale 4 (480 x 270 GUI px), plus scale 2.

1. **Two text sizes only:** 1x everywhere; 2x for at most one hero number per screen/card
   (timer, score). No other scale. Half-scale text only if GUI scale is even, and never for
   information the player needs.
2. **Crispness:** no text or icon drawn at a scale where GUI scale x element scale is fractional.
3. **HUD card budget:** default card at most **4 value rows** (more go behind "+N more" or the
   editor), at most **~110 x 56 GUI px**. All default-on HUD cards together under **15 % of the
   screen area** (about 19,000 GUI px² at 480 x 270) and none in the centre third.
4. **Labels:** at most 2 words / 12 characters, no trailing colon, sentence case. Units muted,
   never repeated in the label and the value.
5. **Values:** at most 3 significant digits plus a suffix (`12.4k`, `1.2M`, `3m 05s`);
   right-aligned in a column; full value in a tooltip.
6. **One accent per card:** the title or one highlighted value, not both; status colours only
   when the state is unusual (not "green because normal").
7. **Uppercase / small caps** only for section headers of 1–3 words, with +1 px tracking and the
   muted colour; never for values, buttons or sentences.
8. **Screens:** one line of description per setting at most (≤ 40 characters, ~240 GUI px);
   longer help goes in a hover tooltip. A screen shows one panel width ≤ 320 GUI px for lists.
9. **Hit targets:** every clickable thing has a hit rectangle ≥ 14 GUI px tall (≥ 20 for primary
   buttons) and ≥ 4 GUI px from the next one; whole rows are clickable.
10. **Text shadow:** off on panels (flat, modern), on only for bare text over the world.
11. **Contrast:** primary text ≥ 7:1, muted text ≥ 4.5:1 against the card background as drawn
    (with its opacity over a bright sky screenshot, not over black).

## Recommendations for Skyblock Ultimate

- **Keep the bitmap font as the base** for all body text and numbers: it is crisp, tabular,
  matches item icons and Hypixel's menus, and has zero compatibility risk. Add an optional
  smooth display font later only under our own font id, for 2x headings, after a mock-up proves
  it looks better next to item icons (Caxton-style MSDF is the only way it stays crisp at every
  scale; study it, do not depend on it by default).
- **Introduce a text-scale rule in `core.ui`:** allowed scales are 1 and 2 (0.5 only when GUI
  scale is even); the painter snaps every text and icon origin to whole screen pixels. Add a test.
- **Small-caps section headers** as a display transform to the bitmap font's own small-cap
  glyphs (`ᴄᴏᴍʙᴀᴛ`), muted colour, +1 px tracking; source strings stay normal for search and
  narrator. Use them for settings group headers and editor panels, not HUD values.
- **Shrink the HUD card:** padding 4 x 3, row gap 1, header gap 3, no header icon unless it carries
  meaning; default 3–4 rows. Target ~45 GUI px tall for a header + 3 rows (from 64 today).
- **Numbers:** a shared formatter (3 significant digits + k/M/B, durations `3m 05s`), always
  right-aligned columns, units as muted spans. Never left-align a live number.
- **Hit targets:** rows ≥ 14 GUI px, buttons ≥ 20, hit rect = whole row + invisible padding; add
  a game test that clicks the centre of every interactive element on the settings screen and
  asserts it reacts (this would have caught "clicking doesn't work").
- **Design at 480 x 270 first** (1080p auto scale 4) and screenshot-test scales 2, 3, 4 in the
  client game test; the reviewer checklist in section 6 goes into the PR template for UI PRs.
- **One accent, few colours:** purple-blue accent for titles and the focused element only; muted
  grey-lavender for labels; status colours only for exceptions. Check contrast over a bright sky.
- **Text budget:** labels ≤ 2 words, descriptions ≤ 1 line, everything else in tooltips; write a
  copy pass over every setting name before the visual pass.

Sources not linked above: measurements of `ascii.png` and `font/include/default.json` were taken
from the local Minecraft 26.4 client jar (not committed).
