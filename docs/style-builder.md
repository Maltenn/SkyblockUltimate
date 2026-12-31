# Make it yours: build your own SkyBlock style

**Status:** built (2026-12-21): the mod's setup tour (section 0), and share codes, saved styles and the
launcher's Look page (section 9). Still a plan: a skin per surface (3.1) and the extra fonts (5.5). Where
sections 0 and 9 differ from the plan in 1 to 5, they are what the code does.
Asked for by Marc (2026-12-19), for the mod and the launcher: a menu that walks the player through the
ways the UI, menus, text, inventory, scoreboard, tab list and the rest can look, "lets them click between options
and set their ideal preference". Then: "three presets and then a customize button and it guides the
user in a really easy to compare and see way".

Prototype: [mocks/style-builder.html](design/overhaul/mocks/style-builder.html). Builds on
[themes.md](themes.md) (the three looks) and [settings-presets.md](settings-presets.md) (how a
player's own changes sit on top of a preset). Part of
[#160](https://github.com/Maltenn/SkyblockUltimate/issues/160).

## 0. What is built: the setup tour (2026-12-21)

Opens by itself once, in the first world; `/sbu tour` opens it again. Code: `WelcomeScreen` (the
pages), `TourPanel` (the controls), `TourStage` (the sample screen), `Looks` (the presets),
`core.setting.StyleCatalog` (the file format).

1. **Looks.** Overhaul, Lite and Vanilla side by side, the same small scene in each. **Use** takes the
   look and is done. **Customize** beside it has one small window in which a card changes design every
   few seconds; no glow, no badge. A player with their own mix is offered **Keep mine** first.
2. **The tour.** Sixteen parts: Text (font, edge, six colors), Chat, Scoreboard, Tab list, HUD cards (with the holiday
   edges), Inventory (on screen while playing, off until picked), Bars and hotbar (with the XP bar), Boss bars and notices
   (with the new level and the best hit), Item tooltips, Menus, Pause menu, Showing the way (guide line, and the next step
   in a dungeon), Title and settings, Motion, Sounds (keys to press and hear them), Color-blind colors. The game screen fills the left with a sample SkyBlock moment, drawn by the real
   painters from the real settings; the part's own pieces stay lit and the rest is dimmed. The controls
   are in a panel at the right.
   - Pointing at an option tries it on the sample at once; only a click keeps it. Nothing tried on is
     ever stored (`SettingsStore.own` is the player's value, `override` what is shown).
   - **Motion** (round 18): six tiles that move, Slide, Snap, Spring, Drop, Page and None, and a switch for the slow color
     drift. The stage (`MotionShow`) goes round by itself through six things at their real speed, about 2.6 s each: a chest
     menu, the settings, HUD cards, a notice, tabs and their pages, switches and a button. Its name stands small below. With
     None they still take turns, each standing still. A new style is a value of `MotionStyle` plus one option in the file.
   - **Hold to compare** shows what the part had at the start; **Reset** puts it back.
   - Every part starts on what the look has, so Next never changes anything. The squares at the top
     jump to any part and **Finish** works everywhere.
   - A design also switches on the area it needs (our tab list, boss bars, title screen, the notices); **Vanilla** switches
     that area off. So no option is ever greyed out for a reason the player cannot see.
   - A slider moves in its steps and also stops at the value the look came with (Overhaul's cards are 71 % solid, Lite's 73 %).
   - **Sizes** (Marc, 2026-12-30: "almost everything should have a scale bar"): text parts aside, every part has a Size slider, 50 to 200 %:
     scoreboard, tab list, cards, inventory, the numbers on the bars, health and mana, XP bar, hotbar, boss bars, notices, new level,
     new drop, best hit, tooltips, menus, NPC box, guide line. While its size is dragged a notice or moment stays in sight. They belong to the
     player and are in no look and no code. What the HUD editor can size too has one size, kept in the HUD layout: `Sizes` in platform/ui
     mirrors it (`PartSizes` in `core/hud` reads and writes it). A part of the game with a size and no place of its own stays where the game
     has it, and what stands over a larger one moves up (`VanillaMoves.settled`).
   - The options of the tab list, boss bars and notices are small drawings, as the real thing would be unreadable at that
     size. The stage shows the real painters, also while an option is only pointed at.
   - Boss bars and notices play in a loop: the new level, then the best hit. What was just picked plays at once.
   - Keyboard: up and down pick a control, left and right change it, C compares, Enter and Tab go on,
     Backspace goes back, Escape leaves. The narrator reads the control in use.
3. **How much to show**, for a new player only: Minimal, Balanced or Everything ([settings-presets.md](settings-presets.md)).
   Everything is on already, and Next writes nothing. New means the setup was never seen here and the preset is Everything;
   whoever opens the tour again to change their style is not asked. It is no part of a look or a code.
4. **All set.** The whole sample lit, a button to the HUD editor, **Outlines and names** (`/sbu marks`), **Save or share it** (section 9), and
   the three commands.

**The three presets** (`presets/appearance.json`), paired from Marc's review rounds 8 to 14:

| | Overhaul | Lite | Vanilla (id `classic`) |
| --- | --- | --- | --- |
| Text | Oxanium, outline and shadow | Minecraft font, outline | Minecraft font, shadow |
| Chat | 236 wide, 6 lines, 115 %, roomy, panel 52 % | 275 wide, 5 lines, panel 95 % | 320 wide, 10 lines, panel 50 % |
| Scoreboard | Receipt | Receipt | Receipt |
| HUD cards | Badge, 71 % solid | Badge, 73 % | Badge, 55 % |
| Health and mana | Bars with numbers | Hearts | Hearts |
| Item tooltips | Overhaul box, embers, best enchantments | Lite box, no effect, best enchantments | the game's box, no effect, all enchantments |
| Menus | Overhaul blocks, inventory too, NPC box | Lite blocks, inventory too, NPC box | the game's |
| Pause menu | Ours, ten blocks | Ours, ten blocks | the game's |
| XP bar, hotbar | matching, slab | the game's, slab | the game's |
| Tab list, boss bars | two halves, name above | two halves, the game's | the game's |
| New level, best hit | track, heavy | track, heavy | off |
| New drop | door | door | plain card |
| Title screen, settings rows | left column, branch | left column, branch | the game's, branch |
| Small notices | off | off | off |
| Holiday edges, drop shadow of No panel | on, 60 % | on, 60 % | on, 60 % |
| Guide line | dots | dots | dots |
| Sounds | Ours; typing off | the same | the same (Marc: only typing is off) |

**Adding an option:** give it a real setting, add the setting to `Looks.known()` (when a look sets it)
or `tourKnown()`, add the control to `presets/style-builder.json`, and draw it in `TourStage`. A
control is a `picture` choice, a plain choice, a slider or a switch, and may be `only` live while
another setting has a value. `LooksTest` fails on an unknown setting or value, on a look that starts
with no option of a choice picked, and on a look that changes something the tour does not offer.
Then add it to the share codes and to the launcher (section 9, "Adding a setting").
`./gradlew :platform:runClientGameTest -PsbuSetup` clicks through all of it with the real mouse and
keys and takes a picture of every page in every look, and at GUI scale 2, 3 and 6.

**What belongs to the player, not to the style:** the color-blind colors (`appearance.style.safe_colors`), reduced motion,
the sounds, the inventory on screen and the dungeon step (`dungeons.copilot.style`, a feature's own setting). The tour offers
them, but no look and no code holds them, and the launcher leaves them to the game.

**Not in the tour:** the screen between islands (`appearance.style.warp_screen`) and the collection log's banner
(`everyday.collection_log.banner_look`). Both follow the look unless picked in the settings.

**A look that grows.** Picking a look writes its values. A player who picked Lite or Vanilla before a setting existed has
nothing stored for it and would get Overhaul's default. So the settings store has a layer under the player's own values
(`SettingsStore.looks`, filled by `Looks.underlay` before the settings load): what the chosen look says counts wherever nothing
is stored. It writes nothing, and every value of the player's own wins. A new look value needs no migration of its own.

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
| Font | Space Grotesk, Chakra Petch, Oxanium, Tektur, Barlow, Zilla Slab, Minecraft | Built: Oxanium and Minecraft (`appearance.style.font`). The other five are round 8 candidates (all SIL OFL) |
| Colour | Indigo, Blue, Violet, Tide, Moss, Graphite | Built (`appearance.style.accent`) |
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
| Menu motion | Slide, Spring, Snap, Drop, Page, None | Built (`style.motion`, `style.reduce_motion`; [the styles](design-system.md#motion)) |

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

## 9. What is built: styles, codes and the launcher page (2026-12-21)

A **style** is the value of every display setting in the code table, with the look it started from.
It never holds a feature switch, a key, a sound, the reduce-motion choice or the
color-blind safe colors, nor the inventory on screen (Tour part Inventory): those belong to the person, not to the style ([accessibility.md](accessibility.md)).

### In the game

- `/sbu style` opens the styles screen (`StylesScreen`); so do **Styles and codes** on the look page
  and **Save or share it** at the end of the tour. A row holds the style worn now (if not saved yet)
  and the saved ones, each a live picture. Pointing at one tries it on, a click wears it.
- Save, rename, update, delete (with undo) and copy the code. 24 styles, names up to 20 letters.
- Wearing another style while an unsaved mix is on keeps that mix as **Last mix**, so a click never
  loses work. A saved style changed by hand is shown as "name, edited".
- `/sbu style <code>` or **Paste** shows the code's style first; nothing changes until it is used.

### Codes

`SBU1-` and 20 or more letters, digits, `-` and `_`, for example `SBU1-UgAD4QRw4QC44N3N2Gacya0`.

- Contents, base64url of a bit string: how many settings the writer knew (7 bits), the look (3 bits),
  each setting in table order (`bits` wide: a switch, a place in `values`, or a whole number), zero
  padding to a byte, and a CRC-16/CCITT-FALSE of all of it.
- A code comes from a stranger. It is read completely before anything is applied, only through the
  table; an unknown version, wrong length, wrong checksum, unknown option or number out of range is
  refused with a sentence that says which.
- A code from an older version lacks the newest settings; those take the look's value. A code from a
  newer version is refused with "made with a newer version".

**Adding a setting** (the table is `code` in `presets/style-builder.json`): append it at the **end**.
Never reorder, remove or narrow an entry, and only append to `values`, or old codes change meaning.
Leave spare bits for a choice that can grow. Then copy the file to `launcher/ui/style/style-builder.json`, and
update `launcher/ui/style/looks.json` with the codes of the three looks (`LooksTest` prints the
expected ones), and add a code of the whole new table to `style-codes.json`. A value the table does not know is
written as the table's first, so a style can always be written; a new accent still needs its place in `values`. `LooksTest` fails when the tour offers a setting the table lacks, and holds fixed
codes that must keep reading the same (`platform/src/test/resources/style-codes.json`).

### Launcher

The hub has a **Look** button: the three looks side by side, the saved styles, a box for a code, then
the same tour (without Sounds, which need the game, and without what belongs to the player, see section 0). `launcher/ui/style/`: `style.js` (the codec and
the tour's rules, a second implementation tested against the same fixed codes), `scene.js` (the
sample screen, drawn in HTML), `look.js` (the page). The pictures are close drawings, not the mod's
painters, so a design changed in the mod is changed in `scene.js` too.

Files, all in the instance's `config/skyblockultimate/`:

| File | Written by | Read by |
| --- | --- | --- |
| `style-request.json` (`version`, `id`, `code`) | launcher, on Done | mod, at the next start: applied once and deleted, also when refused. Counts as the first-launch setup |
| `style.json` (`version`, `look`, `code`, and a name when it has one) | mod, on every change | launcher, for the button's name and the page's start |
| `styles.json` | mod | mod, and the launcher's Saved row |

The launcher never writes `settings.json`. A look picked while the game runs is used from the next start.

Tests: `StyleCodeTest`, `SavedStylesTest`, `LooksTest`, the "styles:" steps of `-PsbuSetup`,
`tools/launcher/test/style.test.mjs` and the `style` tests in `launcher/core`.

**Better than theirs:** SkyHanni, Skyblocker and SBO share a config as a file or a long blob, if at
all. Ours is one short line for chat, shows the result before it is used, cannot switch features, and works before the game has ever started.
