# Themes: Overhaul, Lite, Classic

**Status:** approved by Marc on 2026-12-16 (round 5: "ask on first launch; Lite keeps vanilla
hearts and hunger"); built in issue [#191](https://github.com/Maltenn/SkyblockUltimate/issues/191),
see section 9 for what was built and how it differs from this plan. Part of the visual overhaul
[#160](https://github.com/Maltenn/SkyblockUltimate/issues/160). Brief (Marc, round 4): "turn this
MMO in Minecraft into looking more like an actual MMO, just with the option to change the visuals
back if the user wants. We can do this with themes ... a toned down version of the full out UI
redesign. So people don't feel forced into the visual overhaul if they still just want skyblock
look plus the all in one QOL mod." Related: [design-language.md](design/overhaul/design-language.md)
(what Overhaul looks like), [settings-presets.md](settings-presets.md) (how presets and the
player's changes layer), [design-system.md](design-system.md) (what is built), and the bars study
[round4-mmo-bars.md](research/ui-overhaul/round4-mmo-bars.md).

**Now (2026-12-21):** the looks are Overhaul, Lite and **Vanilla** (the id stays `classic`). Chat, item
cards and the scoreboard are ours in all three, drawn in each look's own style, and each surface has its
own setting. The preset values, the first-launch setup and how to add an option are in
[style-builder.md, section 0](style-builder.md); where the table in section 3 differs, that page wins.

## 1. In five lines

1. A **look** is one choice with three values: **Overhaul**, **Lite**, **Classic**. It decides
   how every surface is drawn, never which features run.
2. Features are the same in all three: prices, trackers, alerts, chat tabs and folds, the HUD
   editor, menu search. Only their skin changes.
3. A look is an **Appearance preset**: a sparse set of the existing `appearance.*` settings plus a
   few new per-surface ones. It plugs into the preset layers of settings-presets.md unchanged.
4. **Advanced mode** lets a player override any surface (for example Overhaul everywhere but the
   vanilla title screen). Overrides sit on top of the look and survive switching looks.
5. It is picked on **first launch** (the Presets page asks "Look", then "How much") and anytime
   under Settings › Appearance; switching is live, no restart.

## 2. The three looks

| | **Overhaul** | **Lite** | **Classic** |
| --- | --- | --- | --- |
| Who it is for | Players who want SkyBlock to feel like a modern MMO | Players who like our cards and tooltips but want Minecraft to still look like Minecraft (round 6: the pixel version) | Players who want SkyBlock as it looks today plus our QoL |
| Theme (`core` `Themes`) | `MODERN` | `LITE` (new, derived from `MODERN`) | `VANILLA` |
| Our UI font | Oxanium (smooth; round 9) | Game font (round 6) | Game font |
| Vanilla screens restyled | All | None | None |
| Motion | Full (7.1 ambient, transitions) | Transitions only, no ambient colour | None beyond fades the game itself does |
| One line | Everything restyled: the full purple-blue MMO look, smooth and lit | Our own UI, pixel-crisp in indigo like the game's own GUI; vanilla Minecraft kept | The SkyBlock look plus every QoL feature; our widgets dressed like vanilla |

`LITE` is `MODERN` with `Theme.derive` changes, not a new palette: grain peaks 0, the signature
gradient drawn flat (`accent`), no key light, shadows at half strength, `hud_background` at 73 % (round 17),
and the round 1 flat surfaces wherever round 2 lights them. It passes the same contrast test
(design-language.md 2.9). `VANILLA` already exists: square corners, the game's text shadow, the
game's aqua accent, no shadows; it gains the few new tokens below.

## 3. Every surface, per look

Setting names are the real ones where they exist; *new* marks a setting this plan adds.

| Surface | Overhaul | Lite | Classic | Settings it drives |
| --- | --- | --- | --- | --- |
| **Title screen** | Our layout and pixel-art world (9.1, r4-title) | The same, stepped shades and the game font (round 17) | Vanilla | `appearance.style.vanilla_menus` (split *new*: `appearance.surface.title`) |
| **Pause menu** | Our stack with the player's head, name plate and SkyBlock level at its right (round 10; `appearance.style.level_display`) | The same, flat and in the game font | Vanilla | `appearance.surface.pause` |
| **Options and other vanilla screens** | Restyled through the built-in pack and text hook (9.3) | The same with hard edges and the game font (round 17) | Vanilla | `appearance.style.vanilla_menus` |
| **Inventory and vanilla containers** | Lit panel, wells, hover well (9.4) | Flat panel, square 18 px wells (round 17) | Vanilla textures | `appearance.style.menu_look` (split *new*: `appearance.surface.containers`) |
| **SkyBlock chest menus** | Full menu look: key light, wells, title row, rarity tint, filler hidden (9.5) | Pixel: flat `surface` panel with the game's bevel and a fixed pixel grain (round 7), every button in a sunken slot well, our title row, rarity tint, filler hidden; rows that hold only hidden filler at the top and foot are cut off so the panel hugs its buttons with the title right above them | Vanilla textures (or the player's pack); filler shown; menu search still works with a vanilla-style outline | `menu_look`, `filler_panes`, `rarity_tint`, *new* `appearance.surface.chest_menus` (`full`, `light`, `off`) |
| **Tooltips** | Full: lit box, rarity edge, foil on Mythic, sectioned lore, our footer tray (9.6, r4-tooltip) | Pixel (round 7, after Hypixel's own pack): a near-opaque navy box with the game's cut corners, one 1 px frame in the rarity colour (indigo without one) with small corner brackets, no bar or band; the game font with its shadow on every line, the game's own colours, never italic; our footer tray under a 1 px rule | Vanilla tooltip box; our additions (prices, upgrades) appended as plain lines in vanilla colours | `appearance.game_ui.tooltips` (becomes a choice *new*: `full`, `light`, `off`) |
| **Server colours** (`§` table) | Tuned | Tuned | Original | `appearance.game_ui.original_colors` |
| **Chat** | Smooth font, roomy lines, tabs, folds (9.7); our panel behind it (`appearance.chat.background`, round 10) | Game font, vanilla backing; tabs and folds kept, tabs drawn as a flat strip | Game font, vanilla backing; tabs drawn as vanilla buttons; folds kept | `appearance.chat.smooth_font`, `appearance.chat.roomy`, `appearance.game_ui.chat`; `tabs`, `merge_repeats`, `fold_*` are features and stay on in every look; every look starts on a narrower chat (the game's Chat Width at 60 %, set once while it is still the default; round 6) |
| **Action bar** | Pill backing, Oxanium, stat segments taken into the bars | Vanilla text (tuned colours) | Vanilla text, original colours | `appearance.chat.action_bar` |
| **Health and mana** | Pixel bars with a heart and a mana crystal in the hearts and hunger rows, the number across the bar's top edge, after Marc's example of 2026-12-19; damage trail, low-health pulse and heal light; no defence, armour row hidden (built, 9.10) | Vanilla hearts, hunger and armour rows | Vanilla rows | `appearance.chat.stat_bars` |
| **Hotbar and XP bar** | HUD-card hotbar, accent XP meter (9.10) | Vanilla | Vanilla | *new* `appearance.surface.hotbar` |
| **Boss bar** | Our palette, Oxanium name (9.10) | Vanilla | Vanilla | `appearance.game_ui.boss_bar` |
| **HUD cards** | `MODERN` cards: lit, grain, drifting meters; round 7: blocky (square, 1 px bevel inside, dark outline, `hud_blocky`) | `LITE` cards: flat, no grain, flat accent meters | `VANILLA` cards: square, game font, game text shadow, translucent black like the vanilla chat backing | `appearance.style.theme`, `card_look` (icon block, plain, big number; round 10), `hud_rhythm` (docked or separate, docked in all three; round 17), `card_size`, `card_opacity`, `text_only` |
| **Tab list** | Parsed and restyled (9.8) | Parsed and restyled with `LITE` (it is our widget there) | Vanilla | `appearance.game_ui.tab_list`, `tab_header` |
| **Scoreboard** | **Frame** (Marc and Lucas's pick; round 10): a thin double frame and almost no fill, the location with the time and date under it, narrow and tall, numbers rise when they change. Before it **Glass** (round 8, still a choice): the world blurred behind a neutral, square pane with a lit rim and a stepped reflection; the location with the time stacked over the date at its right; outlined, top-lit text; then words and values (Purse, Bits, Objective over the goal, and Hypixel's other lines with their own words), no symbols; server line, date and lobby id, website and blank lines dropped ([round 6 study](design/overhaul/r6-scoreboard.md)) | Round 7: **vanilla**, Hypixel's own scoreboard (Marc: "should probably just be the Minecraft Hypixel one"); a player can still pick any style | Vanilla | `appearance.game_ui.scoreboard`, `scoreboard_style` (Look's own, Frame, Glass, Fade, Compact, Minimal, Edge strip, Pixel, Card), `scoreboard_title`, `scoreboard_server` |
| **Potion effects** | Hidden (round 5: "never displayed"): no icons at the top right, no boxes beside the inventory | Hidden | Hidden | `appearance.game_ui.potion_effects` (off; on brings the game's icons and boxes back in every look) |
| **Our settings screen** | Full sheet, sounds, transitions (9.12, settings-feel.md); round 7: three levels in one list, rows grow open; round 8: blocky | Same layout in `LITE`, flat, moves in whole pixels, quieter sounds | Same layout, blocky in greys (`Themes.blocky`), game font, vanilla button sounds | follows `theme` and `font` |
| **HUD editor** | Full (9.13), drawn blocky (`Themes.blocky`, round 7) | `LITE` (blocky already) | `VANILLA` | follows `theme` |
| **NPC dialogue box** | Full (r5-npc-dialogue, at the bottom over the hotbar) | `LITE` box | Off (vanilla chat lines); the Enter / Escape keys still work | *new* `appearance.surface.npc_dialogue` |
| **Fonts** | Oxanium for everything we draw, plus smooth chat | Game font everywhere (round 6; was Space Grotesk on our own surfaces) | Game font everywhere | `appearance.style.font`, `appearance.chat.smooth_font` |
| **Movement** | Slide | Slide | Slide | `appearance.style.motion` |
| **Ambient motion** | On | Off | Off | `appearance.style.ambient_motion` |

Rules behind the table:
- **Lite never restyles a vanilla screen or vanilla HUD element.** It restyles only what is ours
  (cards, editor, settings, NPC box), plus a light pass on what SkyBlock shows through a vanilla
  frame that we already parse (tooltips, chest menus, tab list, scoreboard).
- **Classic changes no vanilla surface at all**, so it is also the look that respects a player's
  resource pack fully. Our own widgets still have to be drawn; they take the `VANILLA` theme so
  they look like they belong to the game.
- **No feature turns off with a look.** Where a feature needs a surface a look leaves vanilla
  (chat tabs in Classic, menu search in Classic), the feature draws a vanilla-styled version.

## 4. How it plugs in

### 4.1 Settings

- **New setting `appearance.look`**: choice `overhaul`, `lite`, `classic`. It is not stored as a
  value the code reads everywhere: choosing it applies the matching Appearance preset (4.2). Code
  keeps reading the per-surface settings, as today.
- **Existing settings** (`Appearance.java`, `VanillaStyle.java`, `ChatStyle.java`) are kept with
  their ids, so nothing saved breaks.
- **New per-surface settings**, under `appearance.surface.*`, where today's switch covers several
  surfaces at once (`vanilla_menus` covers title, pause and options; `menu_look` covers the
  inventory and chest menus) or where a surface needs a middle level (`full`, `light`, `off` for
  tooltips and chest menus). `vanilla_menus` and `menu_look` stay as the master switches; the new
  ones refine them.

### 4.2 Presets (settings-presets.md)

- The **Appearance area** in the presets plan gets its own level names, as Performance does with
  `Off`, `Light`, `Strong`: here `Classic`, `Lite`, `Overhaul` (section 3 of that plan allows an
  area file to rename its levels).
- Its file is `assets/skyblockultimate/presets/appearance.json` with three sparse levels.
  **Overhaul has no entries**, because the schema defaults are Overhaul (the same rule as
  Balanced: one source for the default). Lite and Classic are diffs from it. Example:

```json
{
  "area": "appearance",
  "levels": {
    "lite": { "settings": {
      "appearance.style.theme": "lite",
      "appearance.style.ambient_motion": false,
      "appearance.surface.hotbar": false,
      "appearance.chat.smooth_font": false,
      "appearance.chat.roomy": false,
      "appearance.chat.action_bar": false,
      "appearance.chat.stat_bars": false,
      "appearance.game_ui.boss_bar": false,
      "appearance.surface.chest_menus": "light",
      "appearance.game_ui.tooltips": "light"
    } },
    "classic": { "settings": {
      "appearance.style.theme": "vanilla",
      "appearance.style.font": "game",
      "appearance.style.ambient_motion": false,
      "appearance.style.vanilla_menus": false,
      "appearance.style.menu_look": false,
      "appearance.style.filler_panes": true,
      "appearance.game_ui.tooltips": "off",
      "appearance.game_ui.chat": false,
      "appearance.game_ui.tab_list": false,
      "appearance.game_ui.scoreboard": false,
      "appearance.game_ui.boss_bar": false,
      "appearance.game_ui.original_colors": true,
      "appearance.chat.smooth_font": false,
      "appearance.chat.roomy": false,
      "appearance.chat.action_bar": false,
      "appearance.chat.stat_bars": false,
      "appearance.surface.hotbar": false,
      "appearance.surface.npc_dialogue": false
    } }
  }
}
```

- The **global preset** (Minimal, Balanced, Everything) **does not touch the look.** "How much"
  and "how it looks" are two separate questions. This replaces the row "Game UI restyle
  (Appearance): on" in settings-presets.md section 3 with "follows the Look".
- The safety rules of settings-presets.md 2.1 hold: a look only sets client-side display
  settings, never a feature switch, never a keybind.

### 4.3 The player's changes and Advanced mode

- Everything in settings-presets.md 4.1 applies: a surface the player set by hand is a
  **player change**, marked with a dot, kept when the look changes, and undone with `↺` or Reset.
- **Advanced mode, Appearance area:** one row per surface from the table in section 3, each with
  a 3-segment choice `Overhaul · Lite · Classic` (two segments where a surface has only two
  states, for example the title screen: `Ours · Vanilla`). A surface that follows the look shows
  it plainly; one that does not shows `↺`. Below, the fine settings (accent, card opacity, text
  only, font, rarity tint, filler panes) as today.
- **Simple mode, Appearance area:** only the Look tiles, Accent and Card opacity.

### 4.4 First launch and the Presets page

- New players land on the Presets page (feedback-round4.md). It asks two things, in order:
  1. **Look:** three tiles, each a small screenshot of the same scene (hotbar, bars, one card, a
     tooltip) in that look. Overhaul is preselected. One click to continue.
  2. **How much:** Minimal, Balanced, Everything (settings-presets.md 5.2).
- Afterwards both stay at the top of the Presets page, Look first.
- **Players updating from an older version** keep what they see today: `theme = vanilla` maps to
  Classic, `vanilla_menus = false` with `modern` to Lite, anything else to Overhaul (with their
  own changes kept as player changes, settings-presets.md 7).

### 4.5 Code

- `core.ui.Themes`: add `LITE` (derived from `MODERN`); give `VANILLA` the few tokens Lite and
  Classic need that it lacks; extend `ThemeContrastTest` to `LITE` with every accent.
- `platform/ui/Appearance`: `THEME` accepts `lite`; add `LOOK` and the `appearance.surface.*`
  settings; `theme(...)` resolves `lite`.
- Each surface's hook already checks its own setting and draws vanilla when off (the "broken hooks
  do not crash the game" rule); the new settings only add checks at those same places. The
  `full` / `light` levels for tooltips and chest menus are a second recipe in `ContainerLook`
  and the tooltip painter, built from `LITE` tokens.
- Applying a look is one `Settings` transaction, so the HUD re-themes once, not per setting.

## 5. Tests

1. **Overhaul is the defaults:** the `overhaul` level has no entries, and loading it changes
   nothing (same rule as Balanced).
2. **Classic touches no vanilla surface:** with Classic applied, a game test opens the title,
   pause, options, inventory, a chest, a tooltip, chat, the tab list and the scoreboard and
   checks every restyle hook reported "idle" (each hook already exposes its state to `/sbu status`).
3. **Lite restyles only ours:** the same test with Lite: vanilla screens idle; cards, tooltips
   (`light`) and chest menus (`light`) active.
4. **Contrast:** `ThemeContrastTest` passes for `LITE` with each accent.
5. **Features unchanged:** the set of enabled features is identical before and after switching
   between all three looks.
6. **Screenshots:** the client game test takes the benchmark scene (design-language.md 13.10) in
   each look for Marc.

## 6. Build order

1. `Themes.LITE` and its contrast test; `appearance.look` and the preset file with Overhaul and
   Classic (Classic needs almost nothing new: today's switches already do it).
2. The split surface settings (`title`, `pause`, `containers`, `hotbar`, `npc_dialogue`).
3. Light recipes for tooltips and chest menus.
4. The Look step on the Presets page and the Advanced surface rows (with #175).
5. Game test screenshots of all three looks for Marc.

## 7. Better than SkyHanni, Skyblocker and SBO

None of them restyles the game's own screens, so none needs this switch; their look is fixed per
widget. We offer the full MMO look and a true "just the QoL" mode with one click, and the player
can mix per surface. That is the answer to "people shouldn't feel forced into the overhaul".

## 8. Open for Marc

1. **Names:** Overhaul, Lite, Classic? (Alternatives: Ultimate / Light / Vanilla.)
2. **Default for new players:** Overhaul preselected on the first-launch picker (recommended), or
   no preselection?
3. **Lite and the stat bars:** Lite keeps vanilla hearts and hunger (Marc confirmed, round 5).
   Option: a vanilla-pixel-art mana bar in the hunger row for Lite and Classic, so mana is visible
   without the overhaul. A follow-up if wanted.
4. **Lite chat:** keep the game font (recommended, per the brief), or Space Grotesk in chat too?

## 9. What is built (issue #191, round 5)

- **`Themes.LITE`** in `core`, derived from `MODERN` as section 2 says, plus one quiet hairline
  (`hud_edge_top`, `edge_top`) so flat cards still read as objects over a busy world, and the
  rarity floor kept in chest menus. `ThemeContrastTest` covers it with every accent drawn flat
  (`Themes.flatAccentColors`).
- **`appearance.look`** (Settings › Appearance › Look) and the preset file
  `assets/skyblockultimate/presets/appearance.json`, read by `core.setting.LookPreset` (tested:
  applying a level sets its values and resets every other value any level names; the look is read
  back from the values; bad entries, feature switches and keys are refused). `platform/ui/Looks`
  applies it as one batch.
- **Per-surface settings built:** `appearance.surface.containers` (on in Overhaul and, since round 17,
  Lite) and `appearance.surface.npc_dialogue` (Classic: the
  NPC's lines stay in chat). The others in section 4.1 are not split yet: title, pause and options
  still follow `vanilla_menus` together (Classic turns it off; Lite did until round 17), there is no restyled hotbar
  yet to switch, and the tooltip and chest menu "light" levels follow the theme instead of a third
  setting value (the `lite` theme *is* the light recipe). The tooltip keeps one font in Lite: the
  game-font lore under a smooth name (the table above) looked mixed in the game test, so the whole
  box is Space Grotesk on the flat Lite box (round 5 replaced Inter with Space Grotesk everywhere;
  one font family in Overhaul and Lite, the game font in Classic). Changing a setting's type would have dropped saved values.
- **First-launch tour** (`platform/ui/WelcomeScreen`, Marc's round 5 ask): welcome; the look, with
  tabs and arrow keys, a live HUD card, a chest menu and the item tooltip drawn by the real
  painters, while the world's HUD, chat, scoreboard and hotbar behind a light veil change with each
  click; how much to show (a placeholder until the presets of #175: Balanced chosen, the other two
  marked Soon); done, with `/sbu settings`, `/sbu hud` and `/sbu tour`. It opens by itself once, a
  moment after the player first stands in a world (the live preview needs one, so not on the title
  screen), and again from Settings › Appearance › **Tour** or `/sbu tour`. The screen is drawn in
  the look being shown.
- **Not built yet:** the player-change layer of settings-presets.md 4.1 (today switching looks
  resets the surfaces a look controls, including ones the player set by hand), Advanced mode's
  per-surface rows, and mapping updating players to a look (the tour shows a player with the
  vanilla theme as Classic).
- **Round 6 (Marc: Lite "too close to Overhaul"; "lean into that Minecraft pixelated look for
  the light version, much smoother for Overhaul"):** `LITE` became the pixel version. It keeps
  the indigo palette but draws like the game's GUI textures: the game font with its shadow (the
  Lite preset sets `appearance.style.font` to `game`), square corners, flat fills, a 1 px bevel
  inside every raised surface and a pressed-in one on wells and switch tracks, a 1 px dark outline
  outside panels, cards and tooltips, no soft shadows, square bevelled switch knobs and slider
  handles that move in whole pixels. One recipe in `core.ui.Surfaces` (`pixel`, `bevel`,
  `pixelOutline`, switched by the theme number `pixel`) reaches every surface Lite styles: HUD
  cards, tooltips, chest menus, tab list, scoreboard, settings, the HUD editor, the NPC box and the
  tour. Overhaul's slider became smooth (pill track, round knob). This replaces the earlier rule
  of one smooth font in Lite. The tour's look step now shows the three looks side by side, each
  column the same small scene (a menu with a hovered slot, a HUD card, the item's tooltip) drawn
  in that look's own theme and font; a click on a column picks it, and the world behind changes.
  No step title; one short line per look.
- **Game test:** the tour opens by itself once, a real click on its Lite tab and the arrow keys
  apply Lite and Classic, and for each look the HUD, tooltip, chest menu, open chat and the tour
  are screenshot (`sbu-looks-*.png`) with checks that Classic restyles no vanilla surface, Lite
  restyles only ours, and the running features never change.
