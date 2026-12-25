# Visual overhaul

Marc's brief (2026-12-15): redesign the game's UI with the mod. Minecraft screens, SkyBlock menus
and our own UI share one purple-blue theme that is clean, minimal and futuristic ("less is more").
Nothing here is built yet, and the language still needs Marc's approval.

## What is here

- **Research:** [docs/research/ui-overhaul/](../../research/ui-overhaul/) has eight notes: palette,
  typography and density, motion and effects, vanilla screens, game UI, clients, SkyBlock mods and
  Essential's look.
- **Drafts:** [drafts/](drafts/) has four competing design languages. They are Solid ("Solid and
  quiet"), HUD-first, Glass ("Glass and light") and Codex's Meridian.
- **Judges' verdict:** five judges reviewed the drafts. Four chose Solid as the base and one chose
  HUD-first; Codex ranked its own draft first. The final language starts from Solid and adds the
  best ideas from the other drafts:
  - from HUD-first: the card anatomy, the contrast test and the accent budget;
  - from Meridian: the input contract, the focus ring and the settings geometry;
  - from Glass: the pause menu, the tooltip rarity edge and High contrast.

  Every problem the judges raised and how it was fixed is in section 15 of the language.
- **The language:** [design-language.md](design-language.md). It covers the tokens (with
  drop-in Java), type, spacing, components, motion and every area of the game, plus the
  reviewer checklist and the build order. Section 17 lists what each round changed: round 1, the
  mock reviews, round 2 (Marc: a smooth font, more shading and texture, slight colour motion) and
  the round 2 art pass.
- **Mocks:** [mocks/](mocks/) has one HTML mock per area. Each has a 1280 × 720 screenshot (GUI
  scale 2, 640 × 360 gp) and a `-notes.md` file with the critique and the proposed changes:
  - `settings`: `/sbu settings`
  - `settings-presets` (round 3, #175): the Presets page, an area in Simple mode and a feature
    tab in Advanced mode, three 1280 × 720 screens stacked; plan in
    [settings-presets.md](../../settings-presets.md)
  - `hud`: HUD cards, scoreboard, hotbar and status bars
  - `hud-editor`: the HUD editor mid-drag
  - `title-pause`: the title screen and pause menu
  - `chest-menu`: a SkyBlock chest menu with an item tooltip
  - `tooltip-chat`: tooltip, chat and tab list (a component sheet)

  Each notes file has a "Round 2" section: what the round 2 rebuild changed, then the art pass
  (a harsh review, Codex's critique, the fixes and the proposed spec changes, most of them now in
  the language).
- **Round 3 mocks** (for Marc's approval before building, from
  [feedback-round3.md](feedback-round3.md)): `mocks/r3-title`, `r3-pause`, `r3-menu`,
  `r3-tooltip` and `r3-settings`, each an HTML with its 1280 × 720 PNG. The comment at the top of
  each file says what changed against round 2.
- **Round 4 SkyBlock menu ideas** (for Marc to pick from, per
  [feedback-round4.md](feedback-round4.md)): [mocks/r4-menu-ideas/](mocks/r4-menu-ideas/README.md),
  ten ideas from safe to bold, each with a mock and PNG, plus a recommended mix.
- **Round 4 mocks** (from [feedback-round4.md](feedback-round4.md)): `mocks/r4-title` (a pixel-art
  sky archipelago 3.5 screens wide with a slow parallax camera; PNGs `-1` to `-3` at three camera
  positions, `?speed=6` for a fast pass), `r4-pause` (four layouts by URL hash `#a` to `#d`, PNG
  each; pick `#a`, the centred stack), `r4-tooltip` (an endgame weapon, an armour piece and a
  simple item, with enchants, stars, reforge, gems, recomb and potato books worked out) and
  `r4-settings` (two pages with animated transitions; PNGs `-garden`, `-mining`, `-transition`,
  `?demo` for the loop). Motion and sound for settings: [settings-feel.md](settings-feel.md).
- **Round 4 stat bars** (Marc: "look more like an actual MMO"): `mocks/r4-bars` compares four
  directions for health, mana and defence above the hotbar (Sleek, Orbs, Frame, Segmented) in
  full, hit and low states, plus absorption, overflow mana, spend preview and Rift time; pick
  Sleek. Research: [round4-mmo-bars.md](../../research/ui-overhaul/round4-mmo-bars.md). The
  switch between the full look and a toned-down one: [themes.md](../../themes.md).
- **Round 5 mocks** (from [feedback-round5.md](feedback-round5.md); Space Grotesk Medium with a soft
  shadow, Marc's font pick; PNGs at 1920 × 1080): `mocks/r5-menu` (three grid systems with the
  living pixel-art island, the profile hero band and idea 01's high-contrast inventory, no title
  row: `?v=a` Board, `?v=b` Bento, the pick, `?v=c` Lattice, the faithful 9 × 6 slot grid; PNGs
  `-a` to `-c`), `r5-pause` (layout D, coins per hour removed, new coin, bank and SkyBlock level
  symbols; `?symbols` for the symbol sheet, PNG `-symbols`), `r5-tooltips` (the r4 tooltip tightened,
  stat glyphs as one drawn set, on twelve items across `?page=1` to `3`, and `?page=4` the same item
  in Overhaul, Lite and Classic) and `r5-title` (denser town, harbour and lighthouse, mines, at 3
  screen px per art px; PNGs `-1` to `-3`; `?demo` runs the live pass, recorded as a WebM for Marc but not committed). The
  symbols are our own vector art in `mocks/r5-symbols.js`, shared by the three screens.
- **Round 6 mocks** (from [feedback-round6.md](feedback-round6.md); polish only, PNGs at 1920 × 1080):
  `mocks/r6-pause` (the numbers box is gone; four coin studies, Minted, Edge, Mon and Sigil, and
  four level emblem studies, Ring, Hex, Gem and Crest, on `?symbols` (PNG `-symbols`); the picks
  are coin A Minted, the SkyBlock island cube struck into a rimmed coin, and level A Ring, XP as a
  ring in the tier colour; `?coin=` and `?level=` swap them), `r6-tooltips` (the same twelve items
  with no stat icons, a typographic enchant list where maxed enchants glint in gold and the
  ultimate is foil text, a reworked Divan's Drill with sockets and one fuel gauge, pets drawn from
  their real head skins, and `?page=5` Shift held: the other prices slide up above the footer,
  including a Golden Dragon wearing a pet skin) and `r6-title-buttons` (the r5 title with a new
  duotone symbol set: island, one and two players, cog, globe, accessibility, power; `?icons`
  compares r5 and r6 at three sizes). Symbols: `mocks/r6-symbols.js`; head renderer:
  `mocks/r6-heads.js`. Pet head skins are read at view time from the git-ignored
  `sources/hypixel-items/heads/` (texture URLs from Hypixel's public auction data, cached there,
  never committed).
- **Round 7 mocks** (from [feedback-round7.md](feedback-round7.md); polish only, PNGs at 1920 × 1080):
  `mocks/r7-pause` (level emblem B Hex, Marc's pick; the coin is now **Hypixel's own SkyBlock coin**;
  `?symbols` (PNG `-symbols`) shows all nine official coin tiers and the gold coin in both looks
  at every size, `?look=lite` (PNG `-lite`) the card in the Lite look with the game font),
  `r7-tooltips` (stat value and name sizes closer, 16 / 14; no hatch lines across the header band;
  max-level enchants scroll a smooth chroma rainbow, the ultimate keeps its foil; auction items
  show **Est. value**, and Shift swaps the lore for the breakdown; `?page=6` puts a clean Hyperion
  next to a hyper-maxed one; plan: [estimated-value.md](estimated-value.md)) and `r7-logo` (a
  better placeholder mark built from the quick-join island symbol's geometry; `?concepts` (PNG
  `-concepts`) has four rough directions; the artist brief: [logo-brief.md](logo-brief.md)).
  **Coin source:** Hypixel's SkyBlock server resource pack (`sources/hypixel-pack/`, pack
  description "Hypixel SkyBlock", `pack_format` 88) carries nine tiered coin textures,
  `assets/hypixel_skyblock/textures/item/uncategorized/<1 to 100000000>_coin.png`, each 16 × 16
  with a 9 × 10 coin in six colours. The gold one (`100_coin.png`) is the coin. A web search
  (Hypixel forum patch notes, the community wikis) found no separate announcement of the new
  texture, so the pack Hypixel sends today is the source of truth. Lite draws that texture,
  whole-number scaled with nearest neighbour; Overhaul draws `hyCoin` in `mocks/r7-symbols.js`,
  a clean high-resolution rendition of the same coin: its structure (a rim lit pale at the top
  left, a sunken groove, a raised inner ring, a sunken centre) and its six colours, each band
  shaded across itself from the lit top left to the bottom right as the pixels are, a hairline
  edge instead of the first trace's dark keyline (that one read as a sticker at 40 px). The bank
  is a short pile of the same coin, lower coins a step darker, in both looks. In the game both
  read the texture from the pack Hypixel already sends; we never ship a copy.
  **Polish pass (same day):** in `?look=lite` every vector symbol (menu icons, the Hex emblem,
  the clock) is redrawn on the GUI pixel grid, hard edged, with the level in the game font; the
  Shift breakdown has even 40 px rows and two quiet rows for raw cost and similar listings;
  `r7-logo?concepts` now shows each direction as hand-placed 16 × 16 pixels (colour and one
  colour, the lit face as an outline) instead of a blurred shrink.
- **Round 8 mocks** (from [feedback-round8.md](feedback-round8.md); interactive, PNGs at 1920 × 1080;
  all numbers in [mocks/r8-notes.md](mocks/r8-notes.md)): everything blocky in both looks.
  `mocks/r8-pause` (`?look=lite`), `r8-level` (eight ways to show the SkyBlock level), `r8-fonts`
  (six fonts in the same screens, `?compare`), `r8-motion` (six motion personalities) and `r8-logo`
  (the placeholder refined to the chosen Island Block). **This replaces round 7's coin rule:** both
  looks draw Hypixel's real coin texture, no vector redraw, and the bank row uses the bank head from
  the SkyBlock menu. The committed PNGs show our own stand-ins for both.
- Logo, second placeholder (`mocks/r9-logo`, `logo/build.mjs`): a floating island with grass, uneven rock
  and a tree, after Marc said the stacked slabs looked like a hopper. Five variations to pick from.
- Make it yours (`mocks/style-builder`): three presets, then Customize through 13 parts of the screen.
  Plan: [style-builder.md](../../style-builder.md).
- **Round 2 font tests:** [round2/](round2/) has the screenshots from the in-game font prototype
  (branch `claude/font-prototype`): candidate fonts side by side, and Inter in the game at GUI
  scale 2 and 3, rasterised at the exact size (`oversample`) against a scaled pose. They are why
  the language uses Inter at oversample = GUI scale (section 3.2). The research behind round 2 is
  in [docs/research/ui-overhaul/](../../research/ui-overhaul/) (`round2-*.md`).

- **Round 9 mocks** (from [feedback-round9.md](feedback-round9.md)): `mocks/r9.html`, one page with six
  comparisons picked by the address (`#settings`, `#chest`, `#chat`, `#scoreboard`, `#cards`, `#tooltips`),
  in Oxanium, with our own drawings only.
- **Round 12 mocks** (from [feedback-round12.md](feedback-round12.md)): `mocks/r12.html` (`#scoreboard`,
  `#tooltips`, `#cards`, `#sounds`); the sounds are found, CC0, with their sources in `mocks/snd12/SOURCES.md`.
- **Round 17 options** ([round17-options.md](round17-options.md)): `mocks/r17.html`, new choices only, nothing decided
  (`#lite2`, `#frame`, `#depth`, `#rhythm`, `#numbers`, `#xp`, `#lite`, `#tour`, `#accent`, `#season`, `#lines`, `#next`,
  `#log`, `#moments`, `#hotbar`, `#warp`, `#picks`).
- **Round 16 mocks** (from [feedback-round16.md](feedback-round16.md)): `mocks/r16.html` (`#sounds`, `#pause`).
- **Round 15 mocks** (from [feedback-round15.md](feedback-round15.md)): `mocks/r15.html` (`#tab`, `#sounds`,
  `#settings`, `#title`, `#pause`, `#dungeon`, `#together`).
- **Round 14 mocks** (from [feedback-round14.md](feedback-round14.md)): `mocks/r14.html` (`#dungeon`,
  `#title`, `#settings`, `#pause`, `#tab`, `#boss`, `#alerts`, `#sounds`, `#offered`, `#together`).
- **Round 13 mocks** (from [feedback-round13.md](feedback-round13.md)): `mocks/r13.html` (`#dungeon`,
  `#icons`, `#sounds`, `#offered`, `#together`); real item art is read from the git-ignored `sources/`.
- **Round 11 mocks** (from [feedback-round11.md](feedback-round11.md)): `mocks/r11.html` (`#tooltips`,
  `#scoreboard`, `#setup`).
- **Round 10 mocks** (from [feedback-round10.md](feedback-round10.md)): `mocks/r10.html` (`#tooltips`,
  `#scoreboard`, `#setup`, `#editor`): a tooltip designer, the stretching scoreboard, the first
  launch setup and the HUD editor by activity.

## Mock conventions

- **Our text is Space Grotesk from round 5** (Marc's pick: Medium with a soft shadow;
  `mocks/fonts/space-grotesk-var.ttf` with `OFL-space-grotesk.txt`). Up to round 4 it was **Inter**,
  from [mocks/fonts/](mocks/fonts/) (Regular, Medium, SemiBold, with `OFL.txt`), with `tnum`, `cv05`, `cv08`, +0.016 em and kerning off, which is what the
  `tools/fonts/` bake will do in the game. 1 gp = 2 CSS px.
- **Game-font text** (chat, the action bar, item counts, the XP level) uses a bitmap stand-in:
  VT323 at 20 px with a 22 px line and ligatures off, or the game's own `font/ascii.png` where a
  mock reads vanilla textures. The game always draws Minecraft's font there.
- **Item and world art is not in the repo.** The mocks read it at view time from the git-ignored
  `sources/` folder, by relative path (`../../../../sources/...`), and never copy it:
  - `sources/hypixel-pack/`: Hypixel's SkyBlock server resource pack. Everyone extracts it
    locally: join Hypixel once with server resource packs allowed, then unzip the newest pack from
    the `downloads` folder of your `.minecraft` (the game caches server packs there) into
    `sources/hypixel-pack/`, so that `sources/hypixel-pack/assets/hypixel_skyblock/` exists.
  - `sources/vanilla-26.4/`: the `assets/` folder unzipped from your local 26.4 client jar
    (`.minecraft/versions/26.4/26.4.jar`), used by the chest menu mock for vanilla items and
    `font/ascii.png`.

  Without these folders the slots and backdrops are empty; the layout still renders. Never commit
  them (Hypixel's and Mojang's art; see the repo's rule on other people's assets).
- Grain in the mocks is generated in the page as seeded two-sided noise at one texel per screen
  pixel, with each value as its peak alpha (section 4.5.4). High-pass it (noise minus its 3 × 3
  mean, as `title-pause` does); plain noise reads as dirt.
- Re-shoot at 1280 × 720 CSS (Playwright or headless Chrome; from round 5 at device scale 1.5, so
  the PNG is 1920 × 1080 and 1 gp is 3 screen px) after the fonts have loaded, and read the
  PNG before calling a pass done.
