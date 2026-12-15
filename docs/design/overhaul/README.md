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
- **Round 2 font tests:** [round2/](round2/) has the screenshots from the in-game font prototype
  (branch `claude/font-prototype`): candidate fonts side by side, and Inter in the game at GUI
  scale 2 and 3, rasterised at the exact size (`oversample`) against a scaled pose. They are why
  the language uses Inter at oversample = GUI scale (section 3.2). The research behind round 2 is
  in [docs/research/ui-overhaul/](../../research/ui-overhaul/) (`round2-*.md`).

## Mock conventions

- **Our text is Inter**, from [mocks/fonts/](mocks/fonts/) (Regular, Medium, SemiBold, with
  `OFL.txt`), with `tnum`, `cv05`, `cv08`, +0.016 em and kerning off, which is what the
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
- Re-shoot at 1280 × 720 (Playwright or headless Chrome) after the fonts have loaded, and read the
  PNG before calling a pass done.
