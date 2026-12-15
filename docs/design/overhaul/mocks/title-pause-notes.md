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

## Round 2 (2026-12-15)

Rebuilt for Marc's round 1 feedback (smooth font, shading and texture, slight colour motion).
Screenshot at 1280 × 720, GUI scale 2, one frame of the loops.

- **Font:** Inter (Regular for labels, Medium for the primary label and the 8 gp caption), loaded
  from `fonts/` with its OFL licence (the same files as branch `claude/font-prototype`). `tnum`,
  `cv05`, `cv08` and +0.016 em stand in for the `tools/fonts/` bake. Text over the world has a
  1 px black 60 % shadow; text on buttons has none.
- **Surfaces (§4.5):** every button is lit from above (`_top` → flat at 40 % → flat at 70 % →
  `_bottom`) with the 1 gp top highlight inset by the radius (9 % raised, 11 % hover, 22 % accent)
  and seeded two-sided grain at one texel per screen pixel (4 % raised, 2 % accent). Buttons are
  not floating, so no glass edge and no drop shadow. Backdrop grain 6 % on both screens.
- **Motion (§7.1):** the title screen's one hero border on Multiplayer (1 gp signature-gradient
  ring, 8 s per turn, 55 %), two aurora glows (23 s and 31 s, 7 % and 6 %) and the hover glow
  (shown frozen on Singleplayer and Mod settings; real `:hover` works in a browser). The pause
  menu has no hero border and no aurora. `prefers-reduced-motion` freezes every loop.
- **Unchanged from round 1:** layout, scrims, footer fade, the logo stand-in and the scenes.

Observations for the spec:
- The hero border on an accent-filled button reads as a thin darker violet ring at 55 %; it is
  visible but quiet. If Marc wants it more noticeable, raise the light stop (`#DCD6FF` in the mock)
  rather than the alpha.
- The hover glow at 24 % with a 2 gp falloff is visible over the dark pause rail but almost lost
  over the bright title panorama; that is acceptable since the label and fill change too.

### Round 2b: art-director and Codex review (2026-12-15)

Harsh pass on the round 2 mock against Marc's words, with an independent critique from Codex (it
scored the round 2 mock 7.4/10: font 9, shading 6.5, motion 7, minimal 9). Visual references are
praised game UIs and premium apps only (Destiny 2, Valorant and the Riot client, Forza Horizon 5,
Linear), never other mods.

**Verdict on round 2 as it stood.**
- **Font:** solved. Inter reads clean and professional; keep it, stop exploring fonts.
- **Shading and texture:** effectively invisible. The ±3 % lighting, the 9 % highlight and the
  missing edge made the buttons flat dark slabs cut out of the panorama, so Marc would have seen
  "round 1 with a new font". At the same time the 6 % white-noise backdrop grain read as
  compression dirt over the blurred world (Codex).
- **Motion:** the aurora at 7 % (normal blend) could not be seen over the panorama. The 1 gp
  rotating hero ring at 55 % on a violet fill read as a thin dark outline, and a turning ring is
  the "RGB peripheral" look (Codex).
- **Hover:** only the label colour changed; the rim was lost over the panorama.
- **Pause:** the 85 % rail ended at 240 px, inside the 368 px column (the spec says 16 gp past
  it). The context line looked like a disabled option; More had no affordance.

**What changed in the mock (three iterations).**
- Lighting stops widened to about ±7 % lightness (raised `#262A4D` / `#1C1F3D` / `#15182F`, hover
  `#31365F` / `#272B51` / `#1F2345`, accent `#958FFF` / `#7C74FF` / `#7068F4`; the accent bottom
  stop keeps ink at 4.6 : 1). Top highlight 12 % raised, 14 % hover, 26 % accent.
- Buttons over the world get the glass edge (white 8 % → 2 %; accent fill white 18 % → 0) and a
  contact shadow (black 28 %, y +1 gp, 3 gp falloff).
- Hover: the fill steps up, the edge turns accent (45 % → 30 %) and a 3 gp accent glow at 22 %
  sits outside. Readable over the bright panorama and the dark rail alike.
- Hero: the rotating ring is replaced by a **halo**: the signature gradient, blurred 5 gp past the
  button at 55 %, under it, its midpoint drifting ±15 % on the shared 10 s sine clock. Blue on the
  left, violet on the right, breathing slowly. No contact shadow on the hero button.
- Aurora: additive (screen) blend at 12 % and 10 %.
- Grain: high-passed noise (white noise minus its 3 × 3 mean) as a blue-noise stand-in; backdrop
  4 % (was 6 %); surfaces unchanged.
- Pause: the 85 % rail runs to x = 400 px, then eases to 55 % by 470 px; context line is
  `Hypixel` muted · `Garden` in `text_secondary` Medium; More has a 6 gp chevron.

**Codex fixes not taken.**
- Taller title buttons (46 px) and moving the column: vanilla's 20 gp buttons and positions stay
  for compatibility with other mods' buttons (9.1).
- SemiBold primary and Medium secondary labels: §3.3 weights hold; Regular 9 reads fine at scale 2.
- Grain at 0.8 to 2.5 %: Marc asked for more texture. The high-pass fixed the dirt; the strengths
  stay inside §4.5.4's range.
- A keyboard focus ring: already in §6.2 (`focus_ring`), not shown in this mock.

**Proposed spec changes (design-language.md).**
1. **§4.5.1:** widen the lighting stops to about ±7 % lightness (values above). Round 2's ±3 % is
   invisible at GUI scale 2. Re-run §2.9 for `text_on_accent` on `accent_bottom` (4.6 : 1 with
   `#7068F4`; the blue and violet choices need the same check).
2. **§4.5.2:** highlights 12 % raised (was 9), 14 % hover (11), 26 % accent (22). Surface 7 %
   unchanged until the settings mock is re-checked.
3. **§4.4 / §4.5.3 / §4.5.5:** buttons drawn straight over the world or the backdrop (title, pause)
   count as floating for the glass edge (white 8 % → 2 %; accent fill white 18 % → 0) and get a
   contact shadow (`shadow` at 28 %, y +1 gp, 3 gp falloff, the same nine-slice). Buttons on a
   sheet (settings) keep no edge and no shadow.
4. **§7.1 hover glow:** besides the outer glow (22 %, 3 gp falloff), the edge turns accent
   (45 % → 30 %) and the fill steps to hover. The glow alone was lost over the panorama.
5. **§7.1 hero:** replace "a 1 gp gradient border whose colour stops turn around the shape, 8 s,
   linear" with a **hero halo**: the pre-blurred shadow nine-slice, 5 gp past the button, tinted
   with per-vertex `accent_start` / `accent` / `accent_end`, 40 to 60 % (55 in the mock), its
   midpoint on the shared 10 s sine clock (±15 %). It follows the one-clock, sine-only rule, which
   the linear 8 s turn broke.
6. **§7.1 aurora:** drawn additively at 12 % (A) and 10 % (B). At 7 % with normal blending it
   cannot be seen over a panorama.
7. **§4.5.4 grain:** the texture must be high-passed (blue noise), never plain white noise; backdrop
   4 % (was 6 %).
8. **§9.2 context line:** server in `text_muted`, island in `text_secondary` Medium. More carries a
   6 gp chevron that turns up when expanded (0 ms, like the expansion).
