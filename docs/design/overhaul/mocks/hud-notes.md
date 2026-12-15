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
