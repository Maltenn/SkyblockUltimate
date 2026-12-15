# Title and pause mock: review notes

Art-director pass on `title-pause.html` (2026-12-15), three iterations, screenshot at 1280 × 720
(GUI scale 2).

## What changed in the mock

- **Font:** Tiny5 pixel font, no smoothing, the same as the other mocks. Consolas made the mock
  look like a web page rather than the game.
- **Logo stand-in:** it no longer has speckle noise or broken letters (the A and R read wrong), and
  it is flat and quiet. In the game, the real vanilla logo is drawn.
- **Footer:** two items instead of three crammed ones. Left: `Minecraft 26.4 · Skyblock Ultimate`.
  Right: the legal line. A 24 gp fade sits under them.
- **Utility buttons:** language is left of Options and accessibility is right of Quit, so the
  column stays centred.
- **Pause scrim:** 85 % behind the column, easing to 55 % across the rest of the world. Blur is
  slightly stronger.
- **Pause labels:** left-aligned, 6 gp in, on the same edge as the context line and More.

## Proposed changes to design-language.md

1. **§9.2 / §2.1, pause backdrop.** The flat 55 % `scrim` cannot carry free text. The context line
   and More sit straight on the scrim, and `text_muted` over a 55 % scrim measures:
   - about 2.7 : 1 over the Garden crops;
   - under 2 : 1 over snow.

   Even `text` fails over snow (about 3.7 : 1). Proposal: a new `scrim_rail` (`0xD90A0B1E`, 85 %)
   behind the left 120 gp, easing to `scrim` across the rest of the screen. This is a backdrop
   gradient, not an accent use, so §1.2's gradient rule should say "accent gradient". Add it to the
   §2.9 contrast test: `text_muted` must reach 4.5 : 1 over white at `scrim_rail`.
2. **§9.2, label alignment follows column alignment.** A left-anchored column uses left-aligned
   labels, padding 6. A centred column (title) keeps centred labels. Mixing a left context line
   with centred labels gave two alignment axes.
3. **§9.1, utility icons.** Put language left of Options and accessibility right of Quit, as
   vanilla does, instead of both on the left. Both on the left pushed the composition off-centre.
4. **§9.1, mod name.** Put it on the version line (`Minecraft 26.4 · Skyblock Ultimate`, bottom
   left), not bottom right, where it collides with the legal line, which vanilla also puts at the
   right.
5. **§9.1, footer legibility.** Add a 24 gp `scrim` fade (0 → 70 %) under the bottom line. A
   35 % panorama scrim does not keep 1× `text_muted` readable over a bright panorama.
