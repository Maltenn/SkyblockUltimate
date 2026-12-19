# Make it yours: build your own SkyBlock style

**Status:** plan and clickable prototype, 2026-12-19. Nothing here is in the mod or the launcher yet.
Asked for by Marc (2026-12-19), for the mod and the launcher: a menu that walks the player through the
ways the UI, menus, text, inventory, scoreboard, tab list and the rest can look, "lets them click between options
and set their ideal preference". Then: "three presets and then a customize button and it guides the
user in a really easy to compare and see way".

Prototype: [mocks/style-builder.html](design/overhaul/mocks/style-builder.html). Builds on
[themes.md](themes.md) (the three looks) and [settings-presets.md](settings-presets.md) (how a
player's own changes sit on top of a preset). Part of
[#160](https://github.com/Maltenn/SkyblockUltimate/issues/160).

## 1. The flow

1. **Pick your style.** Overhaul, Lite and Classic side by side, each a small picture of the same
   scene. Two buttons: **Use this style** and **Customize**. "Have a code?" loads a friend's style.
2. **Customize.** One part of the screen at a time. The big picture shows the whole screen in your
   style; under it, every option for this part, drawn side by side. A click changes the big picture at
   once. Next, Back, or jump to any part from the row at the top. **Done** works at any step, so
   nobody has to go through all of it.
3. **Hold to compare** shows the preset you started from for as long as you hold it.
4. **Done.** Name it, use it, copy its code.

Rules: every option is shown as a picture, never only as a word. Labels are one to three words. Each
part opens on what the preset already has, so pressing Next never changes anything.

## 2. The parts and their options

"Built" means the mod can do it today through the named setting.

| Part | Options | Today |
| --- | --- | --- |
| Font | Space Grotesk, Chakra Petch, Oxanium, Tektur, Barlow, Zilla Slab, Minecraft | Built: Space Grotesk and Minecraft (`appearance.style.font`). The other five are round 8 candidates (all SIL OFL) |
| Colour | Indigo, Blue, Violet | Built (`appearance.style.accent`) |
| Menus and inventory | Textured, Pixel, Minecraft | Built, but tied to the theme (`menu_look`, `surface.containers`); needs its own choice |
| Item tooltips | Textured, Pixel, Minecraft | Built, tied to the theme (`game_ui.tooltips`); needs its own choice |
| Scoreboard | Glass, Fade, Compact, Minimal, Edge, Pixel, Card, Hypixel | Built (`scoreboard_style`, `game_ui.scoreboard`) |
| Health and mana | Bars, Hearts | Built (`chat.stat_bars`) |
| Boss bar | Clean, Minecraft | Built (`game_ui.boss_bar`) |
| HUD cards | Textured, Pixel, Minecraft, Text only | Text only built (`text_only`); the rest tied to the theme |
| Chat | Roomy with tabs, Minecraft | Built (`game_ui.chat`, `chat.smooth_font`, `chat.roomy`, `chat.tabs`) |
| Tab list | Textured, Pixel, Hypixel | On and off built (`game_ui.tab_list`); the skin is tied to the theme |
| SkyBlock level | The eight round 8 ideas | Not built: mocks only |
| Pause menu | Ours, Minecraft | Built together with title and options (`style.vanilla_menus`); needs splitting |
| Menu motion | Slide, Spring, Snap, Drop, Page, None | One motion set plus reduce motion built; the others are mocks |

So the round 8 review no longer has to end with one winner for font, level and motion: Marc and Lucas
pick the **default** for each, and the runners-up they like can stay as options. An option only ships
if it looks finished; we would rather offer four good ones than eight.

NPC dialogue, title screen, rarity tint and filler panes stay in the settings under Appearance.

## 3. What has to be built in the mod

1. **A skin per surface.** `appearance.skin.menus`, `.tooltips`, `.cards`, `.tab`: `look` (follow the
   theme, the default), `full`, `pixel`, `vanilla`. Each surface asks for its own theme instead of the
   global one. Saved settings keep working because `look` is what happens today.
2. **A style is data.** A versioned, sparse list of setting values over a preset, the same shape as
   `presets/appearance.json`, checked by `LookPreset` so it can only hold display settings: never a
   feature switch, never a key.
3. **One catalogue**, `presets/style-builder.json`: the parts, their options, labels and the settings
   each option sets. The screen, the launcher and the tests all read it. A test checks that every
   option decodes against the real settings.
4. **The screen.** `WelcomeScreen` grows into it. The look step keeps its three live columns and gets
   the Customize button; the builder draws its option tiles with the real painters, as the look step
   does now. In a world, the world itself is the big picture. Opened by the first launch, `/sbu style`
   and Settings, Appearance.
5. **Saved styles.** Several by name, switch between them, undo. Changing a setting by hand
   later marks the style as edited instead of losing it (settings-presets.md 4.1).
6. **Codes.** `SBU1-` plus the choices. The version in front keeps old codes working when options are
   added. A code is text a stranger can send, so it is only ever read through the catalogue: an
   unknown version, part or option is refused and nothing is applied.

## 4. The launcher

The launcher shows the same flow before the game has ever started, so a player's first launch is
already theirs. Proposal, agreed with the launcher work:

- The launcher's window is a web page, so the prototype's drawing code can be its start. It reads the
  same `style-builder.json`, shipped in the launcher build from the same commit. Pictures rendered by
  the game test can replace the drawn ones where they need to be exact.
- **The launcher never edits the mod's `settings.json`.** It writes one small file,
  `config/skyblockultimate/style-request.json` (format version, an id, the style), into the chosen
  instance. The mod checks it with the same rules as a code, applies it once at startup, remembers the
  id and removes the file. A broken file is logged and deleted.
- The mod writes the style in use to `config/skyblockultimate/style.json`, so the launcher can show
  it. If the game is running, the launcher says the style applies next time.
- A finished builder in the launcher counts as the first-launch step, so the mod does not ask again.

Checked with the launcher work (2026-12-19): the handoff works for the official launcher, Prism and own mode.

- The mod finds the folder with `FabricLoader.getConfigDir()` and reads the request at startup only.
- Both sides write a `.part` file and rename it, so a reader ignores `.part` files.
- A refused request is logged and then deleted too.
- `style.json` is display-only for the launcher.
- The launcher can only style our own profile or instance. Its page starts once `presets/style-builder.json` is on main.

## 5. Order

1. Catalogue, style data, codes and their tests (no screen yet).
2. Skin per surface.
3. The screen in the mod, with the options that are built today.
4. The launcher page and the two files.
5. The extra fonts, level displays and motions that Marc and Lucas keep.

Steps 1 to 4 do not depend on the round 8 answers. Step 5 does.

## 6. Tests

- Every option of every part applies, is read back as chosen, and changes only the settings it names.
- Every preset survives style, code and back unchanged; broken codes and request files change nothing.
- The set of running features is the same before and after any style.
- Game test: click through all parts, screenshot every option, and check that the text of each part
  stays readable on each skin (the contrast test covers the mixed cases).

## 7. Better than SkyHanni, Skyblocker and SBO

They restyle single pieces (SkyHanni's scoreboard, Skyblocker's tab list) and you find and change each
one in a settings list. Ours shows every choice as a picture on one screen, covers the whole game UI,
lets the player mix freely, and makes a style something to share.

## 8. Open for Marc and Lucas

1. Which fonts, level displays and motions stay as options, and which one is the default of each.
2. Whether a later version gets a free colour picker instead of three colours. Recommended: start with
   the three, because the contrast test covers them.
