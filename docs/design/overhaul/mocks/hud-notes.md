# HUD mock: review notes

## Critique of the first version (art-director pass, 2026-12-15)

- **Too much on screen.** 5 cards and 17 rows at once, including a Revenant slayer card in a
  Garden scene. That breaks the language's own rule that island cards show only on their island.
- **Rows that say nothing.** The "Events" title row had no value. "Garden 3m 05s" did not say what
  the timer was. "Next 1.84M" repeated the meter. The Garden meter had no known total (46 % of
  what?).
- **Inconsistent value colour.** On the scoreboard, Location and Bits values were `text_secondary`
  and Purse was `text`, so the value column looked half-dimmed. The "SKYBLOCK" title was in caps.
- **Hotbar rainbow.** A coloured rarity strip sat under five slots, beside the accent ring. That is
  noise next to the items' own colours.
- **Clutter above the hotbar.** Action bar, hearts, hunger, level and a 5 gp gradient XP bar made
  four strata. Hunger means nothing on SkyBlock. The action bar used Hypixel's saturated
  `§c`/`§a`/`§b`, which clashed with the palette.
- Cards sat 4 gp from the screen edge, which felt jammed against the frame.

## What changed in the mock

- There are 4 cards and 11 rows, all from one Garden session. The cards sit 8 gp from the edges,
  with 4 gp between them.
- **Events:** the title is gone, because the rows name themselves.
- **Skill card:** "Farming 42 · 61%", an XP/h row and a meter. The "Next" row is gone.
- **Garden context card:** no title (the sidebar shows the island) and no meter. "Next visitor"
  replaces the bare timer.
- **Scoreboard card:** the title is hidden, and every value is `text`.
- **Hotbar:** the rarity strips are gone. The hunger row is gone too.
- **XP bar:** now a 2 gp meter, the same as the HUD meters, 3 gp above the hotbar.
- **Action bar:** its colours are mapped to `danger`/`success`/`info`.

## Proposed changes to design-language.md

1. **9.9 Scoreboard:** hide Hypixel's "SKYBLOCK" title by default (setting to show it). Draw every
   parsed value in `text`. The current rule (only Purse in `text`, the rest in `text_secondary`)
   makes the value column look broken.
2. **9.10 Action bar:** by default, map Hypixel's health, defence and mana colours to `danger`,
   `success` and `info`, keeping the game shadow (setting **Hypixel colours** to revert). Vanilla
   `§c`/`§a`/`§b` are the loudest thing on the default HUD.
3. **New, vanilla status bars on SkyBlock:**
   - Hide the hunger row by default, because hunger never changes there.
   - The XP bar becomes a 2 gp meter with the signature gradient, 3 gp above the hotbar. Add the
     XP bar to the gradient's allowed list in 2.3 and 10.3.
4. **9.4 / 2.6:** no rarity marks on hotbar slots. The rarity edge belongs to inventory slots and
   tooltips, where the player is reading items, not to the always-on HUD.
5. **9.11:** a card has a meter only when its main value is a progress toward a known total. A
   card that has a meter drops any row that only restates the remaining amount.
6. **9.11 Layout:** cards sit 8 gp from the screen edge (`gap_m`), with 4 gp between stacked cards.
   The doc does not state either distance today.

## Round 2 (2026-12-15, after Marc's review)

What changed in `hud.html` / `hud.png`:

- **Font:** Inter (Regular for labels, Medium for values, tabular digits, `cv05`/`cv08`, +0.016 em)
  from `fonts/` (OFL, `fonts/OFL.txt`), at 9 gp = 18 CSS px. The game font (Jersey 10 stand-in)
  stays only where the spec keeps it: action bar, item counts, XP level.
- **Surfaces (4.5):** cards and the hotbar use the top-lit `surface` gradient at 92 %, the 7 %
  top highlight, and the glass edge (white 10 % to 3 %) over `hud_border`; cards get 3 % grain.
  Hotbar wells are sunken: inverted gradient, 2 gp inner shadow, 4 % bottom lip, 5 % grain. The
  selected slot is `surface_selected` with the 1 gp accent inset. No drop shadow on the HUD.
- **Motion (7.1):** the skill meter and XP bar share one 10 s midpoint drift (±15 %); the skill
  meter sweeps once (600 ms) on a simulated XP gain every 12 s. `prefers-reduced-motion` freezes it.
- **Backdrop:** the left half is Hypixel's own title panorama, the right half the drawn cave.
  Hotbar items are real textures from Hypixel's pack. Both are referenced from the git-ignored
  `sources/hypixel-pack/` and never copied; without that folder they do not show. The SkyBlock
  menu star is hand-drawn (the vanilla nether star is not in Hypixel's pack).

Proposed change to design-language.md:

1. **9.11 card width:** Inter 9 is wider than the pixel font. "Jacob's contest  38m 05s" needs
   about 104 gp of text plus padding, so 112 gp no longer fits; the mock uses **120 gp**. Make the
   target width 120 gp, or let cards size to their widest row with an 8 gp minimum gap between
   label and value.

### Round 2 review (art direction, 2026-12-15)

Harsh pass on the first round 2 mock, by Claude and by Codex (as a senior UI designer), against
Marc's words ("very clean and professional", "more shading and texture", "slight gradient
animation", less is more). Visual references only the praised game UIs and apps named at the top
of design-language.md; no mod was looked at.

**Verdict on the first round 2 mock.** Codex 7.5 / 10. The font problem is solved: Inter reads
clean and professional. But the cards still looked like compact web utility windows:
- **Cramped.** 4 × 3 gp padding with Inter (wider and taller-looking than the pixel font) put the
  text almost on the frame; 2 gp row gaps made three rows read as one block.
- **No hierarchy.** Labels (`text_secondary` `#C3C7EE`) and values (`#EDEEFF`) were too close; every
  row had equal weight.
- **Shading invisible.** The 4 % lighting step, 7 % highlight and 3 % grain could not be seen at
  arm's length, so Marc would see no "more shading". The outline (`hud_border` `#343A68`) was the
  loudest part of the card: a box, not a material.
- **Meter too thin to carry the signature.** At 2 gp and with the gradient spread over the whole
  track, a 61 % bar showed only blue; the violet end of the signature never appeared.
- **Ragged stacks.** Each card had its own fixed position and width.
- Motion was right in kind (one clock, colour only) but ±15 % read as slightly busy on the XP bar.

**What changed in `hud.html` / `hud.png`** (three rounds, screenshots read each time):
1. Padding 6 × 4 gp (was 4 × 3), row gap 3 gp (was 2), 8 gp minimum label-to-value gap.
2. Radius 4 gp on cards and the hotbar (was 3); the top highlight is inset by the radius.
3. Labels in a quieter `hud_label` `#B8BDE6`; values stay `text` Medium. Hierarchy without a
   second weight or size.
4. Stronger top light: `#191C3A` → `#13162E` (45 %) → `#0E1023`, alpha unchanged (92 %); top
   highlight 10 % (was 7 %); grain 4 % (was 3 %).
5. Softer frame: `hud_border` `#2C3260` (was `#343A68`), glass tint 12 % → 2 % (was 10 → 3).
6. Skill meter 3 gp tall (was 2) with a 1 device-pixel shade at the top of the track (it is a
   well); the gradient runs across the **fill**, so every fill shows blue to violet; both ends
   rounded. The XP bar keeps 2 gp.
7. Drift ±10 % (was ±15 %). The 600 ms sweep is unchanged; checked mid-sweep (3.2 s) and at the
   drift extreme (5.6 s): visible when you look for it, invisible otherwise.
8. Cards are laid out in two stacks (top left; right edge, vertically centred), 4 gp apart, each
   stack as wide as its widest card.

**Measured** (WCAG, card at the 80 % floor, worst point = the new top stop `#191C3A`):
- `hud_label` `#B8BDE6`: 4.76 over white, 6.22 over sky `#78A7FF`, 6.50 over lava. A first try at
  `#A9AFD8` measured 3.87 over white and was dropped.
- `text`: 7.6 over white.
- Edge against a cave `#101010`: 2.26 at the top, 1.66 at the bottom (round 1's flat edge: 1.77).
  The bottom is slightly under round 1; the "Card outline" contact ring covers anyone who needs more.

**Not adopted from Codex:** a gradient frame on the selected hotbar slot (the signature gradient
is not allowed on slots, 2.3; the flat accent inset stays), and SemiBold on the skill percentage
(one more weight on the HUD for no gain).

**Still not the best Minecraft HUD, honestly:** the hotbar wells still read as vanilla's grid in
new colours, and the game-font action bar and level number sit next to Inter cards. Both are what
the spec keeps on purpose (3.2); a later pass could give the action bar Inter with drawn icons.

**Proposed spec changes (design-language.md):**
1. **9.11 Box:** padding 6 × 4 gp (`hud_padding` 6, `hud_padding_v` 4), row gap 3 gp, 8 gp
   minimum between label and value; cards size to their widest row (min 96 gp) and a stack takes
   its widest card's width. Replaces the 112 / 120 gp target width. A 3-row card is 42 gp tall, the skill card with its meter 37.
2. **4.3:** HUD cards and the hotbar use radius 4 (new `radius_hud` 4); others unchanged.
3. **2.5, new token `hud_label` `0xFFB8BDE6`** for HUD labels and titles (9.11 "Colour"); add a
   2.9 row: `hud_label` ≥ 4.5 : 1 on `hud_top` blended at the floor over white, sky and lava.
4. **4.5.1, HUD-only stops:** `hud_top` `#191C3A`, `hud_mid` `#13162E` at 45 %, `hud_bottom`
   `#0E1023`. The HUD needs a stronger step than screens to read over a bright world.
5. **4.5.2 / 4.5.3 / 4.5.4 for HUD cards:** highlight 10 %, edge tint 12 % → 2 %, `hud_border`
   `#2C3260`, grain 4 %.
6. **9.11 meter:** 3 gp tall (XP bar stays 2), 4 gp above it, the track gets a 1 device-pixel
   inner shade, and the signature gradient spans the fill, not the track (amend 2.3 "along the
   length of the shape" to "along the fill").
7. **7.1:** `drift_amplitude` 10 (was 15).
