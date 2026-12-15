# Round 2: the most praised clean game UIs, and what to borrow

Research for the visual overhaul, round 2 (2026-12-15). Marc's brief after round 1: drop the pixel
Minecraft font for something clean and professional, add shading, texture and a slight gradient
animation, keep the indigo-violet palette, "less is more", the best-looking UI of any Minecraft mod.
His follow-up rule: **visual references come only from the most praised clean game UIs (and
premium apps), never from other Minecraft mods or clients.** This doc follows that rule; no mod is
used as a visual reference here.

Screenshots are linked, not downloaded. The main gallery used is Interface In Game
(interfaceingame.com), which sorts each game's screens by type (menu, inventory, map, settings).
Game UI Database (gameuidatabase.com) has the same games with a per-screen search.

## How the six were picked

Candidates from the brief were checked against three things: is the UI praised by name in reviews,
lists or developer talks; is it clean and minimal (not just stylish); does it fit "futuristic". The
six that pass:

| Game | Why it is in | Fit |
| --- | --- | --- |
| Destiny 2 (Bungie) | Its menus are the standard others are measured against; WhatCulture: "extremely clean and easily understood" | Futuristic, inventory-heavy, PC cursor: closest to our use |
| NieR: Automata (PlatinumGames) | On TheGamer's best-UI list for its restrained, almost colourless look; designer wrote a detailed blog post | Flat, sterile, beautiful; texture done right |
| Returnal (Housemarque) | Its UX director wrote up the whole system; "gameplay first", strict palette | Sci-fi, monochrome-plus-accent, HUD discipline |
| Death Stranding (Kojima Productions) | On TheGamer's list; Fonts In Use documents its type system | Soft blue futuristic, light type, wide tracking |
| Ghost of Tsushima (Sucker Punch) | Its near-empty HUD is the most cited example of "less is more" in open worlds | Shows how to remove UI and keep information |
| The Last of Us Part II (Naughty Dog) | Praised for its sparse, translucent UI and 60+ accessibility options | Translucent dark panels, clean grotesk type, accessibility |

Left out, and why:
- **Persona 5**: the most praised *stylish* UI, but loud, jagged and dense; it is the counter-example to
  "clean". It shows that motion and confidence matter, not its look.
- **Forza Horizon 5**: reviews are split; Pocket-lint found it less cluttered, MobileSyrup called it
  overbearing, and players opened forum threads asking for the FH4 layout back.
- **Hades**: great themed menus and readable type in the first game, but its sequel is criticised
  for a legibility problem, and its painterly look is not "futuristic minimal".
- Halo Infinite, Valorant, Mirror's Edge Catalyst, Spider-Man: some good parts, but no strong body
  of praise for the UI itself, or no sourced detail on how it works.

---

## 1. Destiny 2

Screens: [Interface In Game: Destiny 2](https://interfaceingame.com/games/destiny-2/) (character,
inventory, map, settings, overlays).

**What people praise.** Critics single out the menus as the best part of the game's feel; GamesRadar
headlined that menus, maps and inventory management are its "secret sauce"
([GamesRadar](https://www.gamesradar.com/destiny-2-menu)). WhatCulture calls the UI extremely clean
and easy to understand in a field of over-designed menus
([WhatCulture](https://whatculture.com/gaming/10-best-video-game-user-interfaces)). A UI write-up
praises it for keeping the screen clean and showing detail only when asked for
([Medium, character screen](https://medium.com/@saoliveri95/ui-of-destiny-2-the-character-screen-3463f8fc0e3a)).
Players on r/DestinyTheGame call the look clean and consistent, while asking for better functional
consistency and a buff/debuff display that has grown cluttered
([PCGamesN](https://www.pcgamesn.com/destiny-2/ui-buffs-debuffs)). The original Destiny menus were
rebuilt over "weeks and weeks" before launch to reach this
([GamingBolt](https://gamingbolt.com/?p=261687)); the lead UI designer's GDC talk is
[Tenacious Design and the Interface of Destiny](https://gdcvault.com/play/1023107/Tenacious-Design-and-The-Interface).

**Rules to extract** (mostly from Game Developer's
[What to steal from Destiny's UI](https://gamedeveloper.com/design/what-to-steal-from-destiny-s-ui)):
- **Type.** A clean sans-serif, set mostly in uppercase with generous tracking for labels and titles,
  sentence case for descriptions. Hierarchy by size first, colour second: bigger means more
  important, a colour shift means "more detail behind this". (Bungie has not published the font
  names; do not copy a guessed face.)
- **Colour.** Near-neutral dark-to-mid surfaces; colour is reserved for meaning: rarity bands on item
  tiles, damage types, one consistent colour per state. Large colour blocks flash in the periphery
  for events instead of noisy alerts.
- **Shading and texture.** Menus sit over a blurred, depth-of-field version of the world with subtle
  parallax layers that move with the cursor. Menus are cheap to render, so they use the
  highest-quality assets in the game.
- **Motion.** Short. Hover states respond at once; big actions may take longer, glanceable checks
  must not. No fanfare that gets tiring on the hundredth open.
- **Inventory and tooltips.** Square item tiles in rows around the character; rarity is a colour band
  on the tile and in the tooltip header. **Hover reveals a compact tooltip** with the name on a
  rarity-coloured header, type line, the key stats and perks, so most comparisons never need a click;
  "inspect" opens the full screen only on request. Hover removes nested menus.
- **Cursor.** A free cursor that slows over interactive items and cannot rest on non-interactive
  areas such as headers, so "can I click this?" is always obvious.
- **Density.** Few items per screen, lots of air around them; detail lives one hover away.

## 2. NieR: Automata

Screens: search "NieR" on [Game UI Database](https://www.gameuidatabase.com/). The designer's own
account is the best source: [PlatinumGames blog, Hisayoshi Kijima](https://www.platinumgames.com/official-blog/article/9624)
(summary: [GodIsAGeek](https://godisageek.com/2017/08/hisayoshi-kijima-platinumgames-discusses-ui-nier-automata/)).
Breakdown: [Space Ape, UI breakdown](https://medium.com/the-space-ape-games-experience/ui-breakdown-nier-automata-73f337fa94ae).

**What people praise.** TheGamer lists it among the most stylish UIs for being restrained and nearly
colourless, sliding smoothly and using size to carry information
([TheGamer](https://www.thegamer.com/games-with-stylish-great-user-interfaces-ui-hud-menus/)).
The designer's aim was "systematic and sterile, but also beautiful".

**Rules to extract.**
- **Type.** One family. Hierarchy from thin vs bold and all-caps vs mixed case, not from many sizes.
  Stat changes are shown by changing text weight and darkness.
- **Colour.** Started at black and white and was softened to a warm beige while keeping contrast. One
  emphasis colour (a muted red-orange) used rarely; everything else is tonal.
- **Shading and texture.** This is the clearest model for "texture without clutter": a **faint grid
  texture, slight edge distortion and darkening toward the edges** to suggest a curved monitor. The
  designer calls it a small skeuomorphic touch that makes flat design feel physical. It is applied to
  the whole surface at very low strength, never per widget.
- **Motion.** Tuned to feel "moist", not dry: eased, fluid slides instead of linear moves. Any button
  press skips the close animation, so motion never blocks a fast player.
- **Layout.** Thin rule lines and small symbols (colons, staff-like lines) as decoration instead of
  boxes. Menus fully usable with a few inputs; shortcuts exist but are not advertised.
- **HUD.** Low opacity, small footprint; the action is the star.

## 3. Returnal

Screens: [Interface In Game: Returnal](https://interfaceingame.com/games/returnal/). Source: the UI/UX
director's [PlayStation Blog post](https://blog.playstation.com/?p=348960).

**What people praise.** The game is cited for a HUD that stays out of the way of a dense bullet-hell
screen; its UX director wrote that the rule was "gameplay first".

**Rules to extract.**
- **Colour.** A strict palette: one muted ghostly teal, taken from monochrome CRT monitors and night
  vision, plus colour-coded health. Colour-blind palettes with an intensity slider.
- **Shading and texture.** Only effects that belong to the fiction (a CRT look). **No gradients and no
  decorative transitions** in menus. Damage states earn the dramatic effects (cracked visor,
  glitches, vignette), so drama means something.
- **Motion.** Almost no directional motion: elements flicker on and off. Timings were iterated for
  readability, not flair.
- **HUD placement.** Critical numbers at the player's focal point (the reticle), non-essential ones in
  the periphery.
- **Menus.** No pop-ups layered over screens. Settings show a live preview, so the player never has to
  leave the menu to judge a change. Accessibility options sit inside each category, not in a ghetto.
- **Lesson for us.** Returnal is the "less is more" extreme: it argues against animated gradients
  everywhere. Use motion and gradient where they mean something (progress, live state), keep surfaces
  calm.

## 4. Death Stranding

Screens: [Interface In Game: Death Stranding](https://interfaceingame.com/games/death-stranding/)
(60 menu screens, 34 overlays). Type: [Fonts In Use](https://www.fontsinuse.com/uses/67648/death-stranding-video-game).

**What people praise.** TheGamer praises its consistent mechanical-digital style across map, talk and
stats ([TheGamer](https://www.thegamer.com/games-with-stylish-great-user-interfaces-ui-hud-menus/));
Fonts In Use calls it a functional take on the futuristic game UI.

**Rules to extract.**
- **Type system** (the most concrete one we found):
  - a humanist sans (Sony's SST) for all reading text, chosen for legibility in text-heavy screens;
  - a wide, light, all-caps display face (Sackers Gothic) only for titles and name cards;
  - a mono face (light and medium) for numbers: weights, counts, timers;
  - **loose letter-spacing** throughout titles and labels.
  Three roles, each with one job: read, title, number.
- **Colour.** A soft blue on near-black, low saturation, white for the most important text.
- **Shading.** Thin outlines, translucent panels over the world, glow kept for the few live elements.
- **Density.** Many screens, but each groups data in tidy columns with lots of empty space; numbers
  aligned in mono so columns read at a glance.

## 5. Ghost of Tsushima

Screens: [Interface In Game: Ghost of Tsushima](https://interfaceingame.com/games/ghost-of-tsushima/).

**What people praise.** The near-empty HUD is the most cited example of minimal open-world UI: no
waypoints, the "guiding wind" points the way, and the team wanted players tied to the beauty of the
island instead of "playing it like a video game"
([Android Central interview](https://www.androidcentral.com/ghost-tsushima-creative-director-interview),
[USgamer](https://www.usgamer.net/articles/ghost-of-tsushima-interview-guiding-wind-sie-japan-studio)).
Twinfinite calls the minimal HUD a breath of fresh air
([Twinfinite](https://twinfinite.net/features/things-know-before-starting-ghost-of-tsushima/4));
Domus says the game is celebrated for exactly this
([Domus](https://www.domusweb.it/en/news/2025/09/30/ghost-of-yotei-videogame.html)). A designer's
line from the TechRadar interview: every piece of HUD serves a purpose, and removing HUD makes the
design harder, not easier.

**Rules to extract.**
- **Contextual HUD.** Elements appear when they become relevant (health in combat, resources when
  they change) and fade out after; at rest the screen is almost empty. A "minimal" option removes
  even more.
- **Type.** A clean sans for reading, a brush-style display face only for titles; strong contrast
  between the two and no third style.
- **Texture.** Paper and ink texture in menus, matched to the setting. The texture is the theme's
  material, not decoration added on top. (For us: our material is glass and light, not paper.)
- **Motion.** Slow, calm fades; nothing snaps or bounces.
- **Information without UI.** Use the world (wind, birds, light) to carry guidance. For a mod this
  maps to: highlight the thing in the world rather than adding a panel about it.

## 6. The Last of Us Part II

Screens: [Interface In Game: The Last of Us Part II](https://interfaceingame.com/games/the-last-of-us-part-ii/).

**What people praise.** A UX designer's review describes the interface as minimal and slightly
transparent, hiding itself for immersion
([UX Collective](https://uxdesign.cc/uxd-playing-games-the-last-of-us-ii-7e93aecd2b3d)). The game
shipped with more than 60 accessibility settings and is widely praised for it
([PlayStation Blog](https://blog.playstation.com/?p=331610),
[GameSpot](https://gamespot.com/articles/the-many-ways-the-last-of-us-2-is-designed-to-be-a/1100-6477955/)).

**Rules to extract.**
- **Type.** A plain, bold neo-grotesk (Neue Helvetica Bold for big titles across the series, per
  [Fonts In Use](https://www.fontsinuse.com/uses/60976/the-last-of-us-video-game-series)) with
  regular weight for body. No ornament. Font size is a player setting.
- **Shading.** Dark translucent panels with a soft fade at the edges rather than hard boxes; the world
  stays visible behind.
- **Inventory.** The backpack opens in the world (the character kneels), items as simple icons in a
  grid, crafting shows cost and result in one line. Information is shown where the action is.
- **Accessibility as polish.** High-contrast mode, text scaling, screen-reader narration, audio cues.
  These are part of why it reads as premium.

---

## Premium apps (secondary reference)

Allowed by the brief as visual reference, and close to what Marc asked for ("shading and texture"):
- **Apple's materials** ([Human Interface Guidelines: Materials](https://developer.apple.com/design/human-interface-guidelines/materials)):
  translucent layers that blur what is behind them, with thicker material for content and thinner for
  controls; text over them uses "vibrant" tints instead of pure colours. This is the clean way to get
  depth without heavy shadows.
- **Linear and Raycast** (desktop apps praised for polish): a dark neutral base, one accent, a
  neutral grotesk type (Inter-like) with tight vertical rhythm, 1 px inner highlights on the top edge
  of panels, very soft large shadows, and quick (100 to 200 ms) eased transitions.

## Synthesis: ten rules the overhaul should borrow

1. **A real typeface, three roles.** Reading text in a clean grotesk or humanist sans, titles in the
   same family with wide tracking and caps (Destiny, Death Stranding), numbers in tabular or mono
   figures (Death Stranding). No pixel font for our own UI. Hierarchy by size and weight, then colour.
2. **Calm surfaces, colour only for meaning.** Neutral indigo surfaces; the accent and rarity colours
   mark state and item quality only (Destiny, NieR, Returnal).
3. **Depth from translucency and blur, not borders.** Panels as dark glass over a blurred world, with a
   faint top-edge highlight and a soft, wide shadow (Destiny, TLOU2, Apple materials).
4. **One global, very faint texture.** A low-strength grain or grid plus slight edge darkening over the
   whole panel layer, never per widget (NieR).
5. **Animated gradient only where it means "alive".** Progress, the current selection, a live timer
   (Returnal shows the cost of gradients everywhere). Slow drift, low amplitude, off under "reduce
   motion".
6. **Hover tells, click commits.** Compact tooltips with a rarity-coloured header and the key stats;
   full detail on request (Destiny).
7. **Contextual HUD.** Widgets fade in when relevant and out when idle; at rest the screen is nearly
   empty (Ghost of Tsushima, Returnal).
8. **Fluid, skippable, short motion.** Eased slides and fades of about 120 to 250 ms; any input skips
   a closing animation; no bounces or fanfare (NieR, Destiny).
9. **Air and few items.** Wide margins, consistent spacing grid, detail one hover away (Destiny, Death
   Stranding).
10. **Accessibility is part of the polish.** Text size, high contrast, reduce motion, colour-blind
    options, live preview in settings (TLOU2, Returnal).

## Recommendations

- **Replace the bitmap font in our own UI with a licensed-free clean sans** such as Inter (SIL Open
  Font License, so it can ship in an LGPL mod with its licence file), with tabular figures for
  numbers and its wide-tracked caps for titles. This is the single biggest change toward
  "professional". Technical how-to (rendering crisp TTF or signed-distance-field text at small sizes in
  26.4 without hurting Sodium) is a separate task; game item names may keep Minecraft's colours but
  should render in the same face.
- **Make depth with glass, not lines:** a translucent indigo panel over a blurred background, a 1 px
  lighter top edge, a soft wide shadow, and the round-1 rule that surfaces separate by lightness.
- **Add one global texture layer at very low strength** (grain or a fine grid, about 2 to 4 percent,
  plus slight vignette at panel edges), modelled on NieR's monitor texture.
- **Animate the signature gradient only on live elements:** progress meters, the selected row, the
  active tab indicator; a slow drift (several seconds per cycle), honouring "reduce motion".
- **Adopt Destiny's hover model for item tooltips:** rarity-coloured header band, type line, 3 to 5
  key stats in tabular figures, extra detail behind a key or click.
- **Make HUD widgets contextual by default:** fade in on change or relevance, fade to low opacity or
  out when idle, with a per-widget "always show" switch.
- **Motion budget:** 120 to 250 ms eased fades and slides, no bounce, any input skips a closing
  animation.
- **Keep the visual reference rule in the design doc:** visual inspiration from praised game UIs
  (Destiny 2, NieR: Automata, Returnal, Death Stranding, Ghost of Tsushima, The Last of Us Part II)
  and premium apps only; other mods only for technical how-to.
- **Ship the accessibility set with the overhaul,** not after it: text scale, high contrast, reduce
  motion, colour-blind safe rarity cues, live preview in the settings screen.
