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
  reviewer checklist and the build order. Section 17 lists what the mock reviews changed.
- **Mocks:** [mocks/](mocks/) has one HTML mock per area. Each has a 1280 × 720 screenshot (GUI
  scale 2, 640 × 360 gp) and a `-notes.md` file with the critique and the proposed changes:
  - `settings`: `/sbu settings`
  - `hud`: HUD cards, scoreboard, hotbar and status bars
  - `hud-editor`: the HUD editor mid-drag
  - `title-pause`: the title screen and pause menu
  - `chest-menu`: a SkyBlock chest menu with an item tooltip
  - `tooltip-chat`: tooltip, chat and tab list (a component sheet)

## Mock conventions

- The mocks stand in for the game's bitmap font. Use **VT323 at 20 px with a 22 px line and
  ligatures off** in every mock, so screenshots compare fairly. Not yet switched: `settings` and
  `title-pause` (Tiny5), `hud` (Jersey 10), `hud-editor` (its own drawn bitmap font). The game
  always draws Minecraft's font. Re-shoot at 1280 × 720 (Playwright or headless Chrome).
