# Settings presets and Advanced mode

**Status:** the presets are built (2026-12-28, build steps 1 to 3): the format, the files, the layer under the player's settings
and HUD, and the choice in the settings. [What is built](#0-what-is-built) wins over the plan below it. Open: Simple and
Advanced mode, the Presets page with its pictures, delivery through the data repository and own presets.
Issue [#175](https://github.com/Maltenn/SkyblockUltimate/issues/175),
part of the visual overhaul [#160](https://github.com/Maltenn/SkyblockUltimate/issues/160).
Brief: Marc's walkthrough ([feedback-round3.md](design/overhaul/feedback-round3.md)): "Presets for
everything: a default preset that is not overcrowded, and an advanced mode to tab into features and
customize them much more." The look follows
[design-language.md](design/overhaul/design-language.md) 9.12 and its **Density first** rule.
Mock: [mocks/settings-presets.html](design/overhaul/mocks/settings-presets.html)
([screenshot](design/overhaul/mocks/settings-presets.png)).

## 0. What is built

Marc's answer of 2026-12-28: a new player starts on **Everything**. Balanced stays what the code's own defaults say, and
everybody who played before keeps exactly that.

**For the player.** `/sbu settings` begins with **Preset**: Minimal, Balanced, Everything. Each open area has the same row with Off
beside them; an area that is not picked goes with the one for everything. What the player changed stays on top of every preset, has
the usual mark, is counted on the row and goes back to the preset with **Reset** (for everything it asks once). Undo takes back a
preset like any other change. Searching for "preset", "minimal" or "everything" finds the row.

**Files.** `core/src/main/resources/skyblockultimate/presets/<area>.json`, one for each of the nine areas:

```json
{ "minimal":    { "settings": { "garden.chips.enabled": false }, "cards": { "garden.visitor_stock": false } },
  "everything": { "settings": { "garden.mantid.enabled": true }, "cards": { "garden.best_crop": true } } }
```

- `settings` are by setting id, `cards` by widget id: whether the card is on the HUD. Where a card stands, its rows and when it
  shows are not part of a preset: its feature decides that, and cards nobody moved make room for each other.
- `PresetFilesTest` (project `bench`) reads the files against every feature, setting and card of the mod. It fails for an id that
  does not exist, a value that is the default anyway, a feature that is unclear in the rules, and whatever a pack may not carry
  either (`PackPolicy`). **Who renames a setting or changes a default runs into it: fix the line in the preset file.**
- In the game a bad entry is left out with a line in the log.

**Layers.** Code default, then the preset (of the area, else the one for everything), then the player's value, then the kill switch.
`Settings.presetValue(setting)` and `Settings.isChanged(setting)` are the new api. A value set to what the preset says is no
choice of the player's and is not stored. `Presets` (core, `kernel.presets()`) holds the choice: `preset.global` and `preset.area.<area>`.

**Players from before.** A settings file or a HUD layout without `preset.global` gets `balanced` written into it once; nothing
else in it is touched. Only when neither file exists is it `everything`. The file's version stays 1, so an older version of the mod
still reads it (this replaces the version 2 of section 7). `PresetsTest` starts with old, customized and damaged files.

**Packs and share codes** hold what the player really has, so whoever adds one sees the same on another preset. The choice of
the preset itself does not travel. A diagnostics report names the preset and then only what differs from it.

**Off** in an area switches its features off, but not one that guards items (`PackPolicy.mayTurnOff`).

Differences from the plan: no Performance presets (`performance.preset` does that, and Everything must never hide things from a
player unasked), no `show`, `rows` or `placement` in the files, rows in the list instead of a page with pictures.

### What Everything leaves out

**Since #1597 Everything adds no cards at all** ([quiet-screen.md](quiet-screen.md)): helpers, marks and lines on the ground only.

The rule stays: quiet until there is something to act on now, and in 16 minutes of recorded
play a new player still meets three cards at most (`FirstHoursTest`). `PresetFilesTest` has a list of the busiest moments of each
place for somebody who added all the cards that help there (5 to 7), and allows no overlap at 640 x 360 and 427 x 240.
A new card that is worth adding goes into its moment there.

**Off for a new player by Marc's word:** the slayer level line, the sound for other players' rare catches and the Diana lobby sound
are written into Everything, whatever the code's default is. Event reminders and the Skill XP card are off in the code itself
(#1577), and no preset may bring them.

**Cards that stay hidden:**

| Why | Cards |
| --- | --- |
| The same is on another card | Forge (Mining card), Mayor, Collection log drops and Earnings (`/sbu log`), rooms (dungeon map), slayer bests (`/sbu bosses`), slayer rewards (said in a line), fishing areas, species and records (Fishing tracker), visitor log and composter upgrades (Garden panel), sack changes (Pickups), Chocolate Shop and Hoppity rabbits (Chocolate Factory), Loadouts (its menu) |
| Shows without something to do | Session coins ("+0" after every start), Crimson minibosses ("Not seen" five times), composter away from the Garden, SkyBlock level bar, local time, connection, server history, Magical Power, stats, distance enchantments, chat channel, compactor, cookie Bits, power stones, tuning, sack contents, gifts, Hoppity collection, mining, farming and other weights, Farming Fortune |
| For a few players or one moment | Dice and Helmet ledgers, Jerry, Enchanted Clock, bite reaction, your own timers, tab sections, Bits, blocks per second and look angles, farm guide and start, contest calendar, shops, breakpoints, spread map, precision target, area walls, frozen treasure, cocoons, special mobs, damage, Ender Nodes, mob types, Kuudra records, starred mobs, plants, Heart of the Forest, Hunting Box, Safari runs, McGrubber, Diana lobby, times and Magic Find, Exp Sharing, shop upgrades, Supercraft presets |
| How the game runs | all Performance cards |

**Settings and features that stay off in Everything:**

| Why | Which |
| --- | --- |
| Hides or mutes something of the game | quiet sounds (`fishing.mute`, `mining.quiet`, `garden.quiet`, `foraging.*_quiet`, `combat.enderman_sounds`), `fishing.clutter`, `fishing.quiet_common`, `items.inventory_tidy`, slayer and quest cleanup, `combat.kuudra_perks`, all of Performance |
| Taste or look | sizes, colors, outlines, animations, chat format and Markdown, terminal sounds, `everyday.inventory_hud`, `world.block_outline`, everything in Appearance |
| Adds sounds, chat lines or big messages | every such option that is off |
| Unclear in the rules | `foraging.invisibug`, `garden.mouse_lock`, the Inferno minion guard |
| Acts, sends, or is private | chest close, sack guard, Discord, online, streamer mode, player tags, screenshots, keys, command words |
| Needs the player's own words | chat words, highlight lists |

### What the setup tour would need

No step was added. One would call `kernel.presets().pick(level)`. The choice belongs neither in a style code nor in `Looks`: it
says how much there is, not how it looks. The launcher can write `preset.global` into `settings.json` before the first start.

## 1. In five lines

The plan of 2026-12-15 begins here.

1. A **preset** is a named, sparse set of values for feature switches, settings and HUD cards.
   It is data, not code, and never a snapshot of the whole config.
2. One **global preset** (Minimal, Balanced, Everything) sets every area at once; each area can
   pick its own **area preset** (Off, Minimal, Balanced, Everything) on top.
3. **Balanced is the code's own default** (a new player starts on Everything since 2026-12-28) and it obeys Density first: at most 3 HUD cards, 1 or 2
   rows each, "When active", only the alerts that matter.
   **Changed by Marc on 2026-12-28: Everything is the shipped default** (#175). Not built yet; the text below still describes Balanced.
4. The **player's own changes sit on top** of the preset, survive preset switches, and are marked;
   "Reset" puts a row, a feature, an area or everything back to the preset.
5. `/sbu settings` has **Simple** (default: a preset picker and on/off rows) and **Advanced**
   (every option, a feature opens with tabs: General, HUD card, Alerts, Islands).

## 2. What a preset is

```json
{
  "id": "garden.everything",
  "area": "garden",
  "level": "everything",
  "settings": {
    "garden.composter.enabled": true,
    "garden.pests.alert_at": 3
  },
  "hud": {
    "garden.panel": { "hidden": false, "show": "WHEN_ACTIVE", "rows": 2,
                      "placement": { "anchor": "TOP_LEFT", "x": 4, "y": 40 } },
    "garden.contest": { "hidden": false }
  }
}
```

- **Settings** are keyed by setting id, so a feature switch is just `<feature id>.enabled` (as
  today). Every value is checked against the setting's schema (type, range, choices) when the
  preset loads; a bad entry is dropped with a log line, never a crash.
- **HUD** entries are per widget id and only name the fields they change: `hidden`, `show`,
  `rows` (1, 2 or 4) and `placement`. Anything not named falls back to the widget's own default
  (`HudWidget` builder: placement, `show`, `rows`, `hiddenByDefault`).
- **Balanced has no entries.** The schema defaults (the `Setting` defaults, `enabledByDefault`,
  the `HudWidget` defaults) *are* Balanced, so a feature works with no preset at all and there is
  only one source for the default. A test enforces it (section 8).
- Minimal and Everything are **diffs from Balanced**. Off is generated: every feature of the
  area off, every card hidden; it needs no file.
- **Where they live:** built-in presets in the jar under `assets/skyblockultimate/presets/<area>.json`
  (one file per area, holding its three levels, plus `global.json`). The data repository may ship
  a signed replacement (same files, [data-repo.md](data-repo.md)), so a crowded preset can be
  tuned without a mod release. Add-on modules ship their own area file.

### 2.1 Safety rules (checked on load, and by the build for built-in presets)

- A preset can only set ids that a loaded module declares. Unknown ids are ignored (kept for a
  later version, like unknown settings today).
- A preset can never turn on a feature rated GREY or switched off by the kill switch. The kill
  switch stays the top layer (architecture §8.2).
- A preset only touches client-side settings. No preset value sends anything to the server, and
  no preset can add a keybind command (`keybinds.*` are excluded). Hypixel rules
  ([hypixel-rules.md](research/hypixel-rules.md)) are therefore unchanged: presets are a faster
  way to set the same visual and client-side switches a player can already set by hand.

## 3. The three levels

Density first decides Balanced; Minimal is quieter still; Everything is for players who want it
all and is the only level that may pass 3 cards.

| | Minimal | **Balanced (default)** | Everything |
| --- | --- | --- | --- |
| HUD cards on screen by default | 1 (clock) | at most 3 | all of the area's, up to 8 |
| Rows per card | 1 | 1 or 2 | up to 4 |
| Card show mode | When active | When active (clock: Always) | Always for trackers, When active for the rest |
| Chat alerts | rare drops, boss spawns | plus area alerts that need action | every alert |
| Item overlays | rarity tint | plus slot text, price in tooltip footer | plus menu value, upgrade audit |
| Game UI restyle (Appearance) | follows the Look | follows the Look | follows the Look |
| Ambient motion | off | on | on |
| Screen covered by the default HUD | under 3 % | under 8 % (Density first) | no cap, warned in the editor |

How the game looks is a separate choice, the **Look** (Overhaul, Lite, Classic), proposed in
[themes.md](themes.md); the global preset never changes it.

Per area, as a first cut (tuned with Marc on screenshots before it ships):

| Area | Minimal | Balanced | Everything adds |
| --- | --- | --- | --- |
| Everyday | clock card | clock, event timers (When active), chat alerts | coin and skill trackers as cards, chat filter on |
| Items | price in tooltip footer | plus slot text, protection | menu value, upgrade audit, bazaar orders, cookie and bits |
| Combat | boss highlight | plus slayer card (2 rows) | mob highlight, slayer profit, minibosses |
| Fishing | sea creature alert | plus tracker (When active) | tracker 4 rows, Always |
| Garden | pests alert | Garden panel (2 rows), contest alert | visitors, composter, farming stats cards |
| Dungeons | score card (1 row) | plus S-score alert | run stats card |
| Mining | Forge alert | Forge card (When active) | mining panel 4 rows |
| World | waypoints you add | same | same plus shared waypoints shown |
| Performance | maps to `performance.preset` `off` | `light` (once measured, decisions.md 1.2) | `strong` |
| Appearance | as the table above | | |

The existing `performance.preset` setting (off, light, strong) becomes the Performance area's
preset choice. "Everything" would read as "most effects" there, the opposite of what `strong`
does, so that area shows its own labels `Off`, `Light`, `Strong` (an area file may rename its
levels).

An area's HUD cards in different levels never pile up: the global preset's card budget is checked
across areas (section 8, test 4). Island-only cards (Garden, Dungeons) count only on their island.

## 4. Layers: how a value is resolved

```
schema default (= Balanced)
  < global preset            (preset.global = minimal | balanced | everything)
  < area preset              (preset.area.<area>, only if the player picked one for that area)
  < player's own value       (settings.json user layer, as today)
  < context override         (per island, per SkyBlock profile, later per condition)
  < kill switch              (in memory, never saved)
```

- This is the layer list of architecture §8.2 with the preset layers inserted between the default
  and the user. `SettingsStore` today has a user layer and an override layer; it gains a **preset
  layer** (a read-only `Map<Id, Object>` rebuilt when a preset choice changes). `get()` reads
  override, then user, then preset, then default. `Settings` (the api interface) does not change:
  features keep reading one effective value.
- New api: `Settings.presetValue(setting)` (what the preset says, for the "preset: on" line and
  the reset glyph) and `Settings.isChanged(setting)` (a user value exists). Both `@Experimental`.
- The preset choices themselves are ordinary settings (`preset.global`, `preset.area.garden`, ...)
  stored in the same file, so undo, export and packs carry them for free.
- **HUD layout** gets the same treatment in `HudLayout`: base layout entries from the active
  presets sit under the player's entries. `HudLayout.effective(widget, context)` reads player
  context override, then player base, then preset, then the widget default. The editor writes only
  player entries, exactly as today, so per-context overrides keep working.

### 4.1 The player's changes on top

- **A change is stored only while it differs from the preset.** Setting a value back to what the
  preset says removes the user entry (so "changed" always means "differs from the preset").
- **Switching a preset keeps the player's changes.** If Garden was switched to Everything and the
  player turned Composter off, Composter stays off after a switch to Balanced. Nothing the player
  chose is ever silently overwritten.
- **Changed values are marked:** a small accent dot before the row name and the `↺` glyph after
  the control (design-language.md 9.12 already shows `↺` for "changed"; it now means "differs from
  the preset" instead of "differs from the default"). The area's preset row says `2 changed`.
- **Reset to preset** at four levels, each one undo step:
  - a row: the `↺` glyph;
  - a feature: `Reset` in the feature's path line (Advanced);
  - an area: `Reset` next to `2 changed` on the area's preset row;
  - everything: `Reset all` on the Presets page, which asks once ("Reset 14 changes?") because it
    is the only reset that can touch many areas at once.
  Reset removes user entries (settings and the player's HUD entries for that area's cards). It
  never changes which preset is picked.
- **Undo** (the session-long `Undo` of 9.12) covers preset switches and resets too.
- **Packs and share strings** export the preset choices plus the user layer. Importing a pack
  never deletes user values for ids the pack does not mention.

### 4.2 Own presets (later, not in the first build)

"Save as preset" stores the current preset choices plus the user layer as a named preset in
`config/skyblockultimate/presets/<name>.json`. That is architecture §8.2's "user profiles". It
shows as a fourth tile on the Presets page. Listed here so the format above leaves room for it.

## 5. The settings screen: Simple and Advanced

Mock: [settings-presets.png](design/overhaul/mocks/settings-presets.png), three screens stacked.
Everything else follows 9.12 (sheet, sidebar, path line, description line, no title, no footer).

### 5.1 Mode switch

- A 2-segment `Simple | Advanced` control at the bottom of the sidebar, row-tall, 8 gp from the
  sheet's bottom edge. It is a setting (`settings.mode`, default `simple`), remembered.
- Keyboard: **Alt+A** toggles it (Ctrl+A stays select-all in the search field). Tab order:
  search, areas, list, mode switch.
- Search finds every option in both modes. In Simple, a result that is an Advanced option opens
  in Advanced for that visit (the switch shows Advanced until the screen closes), so search never
  says "No matches" for something that exists.

### 5.2 Presets page (first area in the sidebar)

- **Three tiles** across the content width: Minimal, Balanced, Everything. Each tile is a small
  schematic of a screen with its HUD cards drawn as rounded shapes, the name, and one figure
  (`1 card`, `3 cards`, `6 cards`). The picture says what the preset does, so no description.
  The selected tile has the `accent_text` edge and a slow light sweep (7.1 budget).
- Below: one row per area with a 4-segment choice `Off Min Bal All` (Performance: `Off Light
  Strong`). An area that follows the global preset shows it plainly; an area the player picked
  differently shows `↺` (back to the global preset). `2 changed` before the control when the area
  has player changes.
- `Reset all` as a quiet text button at the right of the description line, only when anything is
  changed.

### 5.3 Simple mode (default)

- An area page starts with one row: `Preset` and the area's 4-segment choice, plus `2 changed`
  and `Reset` when there are changes.
- Then **one row per feature**: name and toggle. No descriptions, no options. A `›` chevron only
  when the feature has **simple options** (at most 3, marked in the schema, see 5.5), e.g. Pest
  tracker: `Alert at`.
- Preview column (at 640 gp and wider) shows the area's cards as the preset and the player's
  changes put them, so picking `All` visibly fills the preview.

### 5.4 Advanced mode: tab into a feature

- The same rows, plus every option of the feature listed under it (as the current screen does).
- **Opening a feature** (name or `›`) goes one level deeper as today, and adds a **tab strip**
  under the path line: `General`, `HUD card`, `Alerts`, `Islands`. Only tabs with content show
  (a feature without a card has no `HUD card` tab). The active tab gets the 2 gp signature
  underline (an allowed "you are here" mark, design-language section 1, point 2).
  - **General:** the feature's own settings.
  - **HUD card:** Show (Always, When active), Rows (1, 2, 4), Icon, Title row, Scale, and the
    style options (opacity, accent, text only) for this card only; `Edit position` opens the HUD
    editor with this card selected.
  - **Alerts:** each alert the feature can raise: on/off, sound, title or chat line.
  - **Islands:** per-island overrides (the context layer of section 4) as a list of islands with
    `Same as everywhere` or the overridden values.
- The description line explains a changed row with values, not sentences:
  `Preset 92 % · yours 84 %`.

### 5.5 What a feature author declares

- `Setting` gains a tier: `Setting.toggle(...).simple()` marks one of at most 3 simple options per
  feature; everything else is Advanced. The annotation processor fails the build when a feature
  marks more than 3.
- Optional `.tab("alerts")` / `.tab("hud")` puts a setting on a tab; default `general`.
- HUD card options (show, rows, icon, title, scale, style) come from the widget, not from each
  feature, so every card gets the same `HUD card` tab for free.

## 6. Motion and look

Within the 7.1 budget and Marc's "more ambient motion, tasteful": the selected preset tile's light
sweep (8 s), a slow breathing of the changed-row dot (4 s, opacity 70 to 100 %), the area bar and
tab underline gradient drift on the shared 10 s clock, the aurora in the margin. Switching a preset
cross-fades the preview cards (150 ms) and the changed rows fade their dot in; rows themselves
never move. Reduce motion stops all of it.

## 7. Migration of saved settings

- `settings.json` goes from `_version` 1 to 2. The migration (one step in `SettingsStore`, with a
  test) does:
  1. Writes `preset.global = balanced` and no area presets. Because Balanced equals the old
     defaults, **nothing an existing player sees changes**.
  2. Moves `performance.preset` to `preset.area.performance` (`off`, `light`, `strong`).
  3. Keeps every user value as it is (they all become "changed" where they differ from Balanced,
     which they already did from the default). User values equal to Balanced are dropped, which
     is the "only while it differs" rule of 4.1 and changes no effective value.
  4. Keeps unknown ids untouched (as today).
- A version-1 file is backed up as `settings.v1.json` before the first version-2 save.
- `hud_layout.json` (LayoutCodec `FORMAT` 1) needs no format change: its entries are the player's
  layer. Entries equal to the preset's values are left alone (a moved card stays where the player
  put it).
- **New players** start on Everything (Marc, 2026-12-28; the plan said Balanced) with no prompt. The
  Presets page is the first sidebar item, so the choice is one click away.
- Downgrading: a version-1 mod refuses a version-2 file ("newer format version") and runs on
  defaults. Writing the preset values into the file for the old mod is rejected: it would turn
  them into user choices. We accept the limit, keep the `settings.v1.json` backup (rename it to go
  back) and say so in the release notes.

## 8. Tests

All in `core` and `testkit` unless noted; no Minecraft needed.

1. **Balanced is the defaults:** loading the built-in Balanced files yields no entries, and every
   feature, setting and widget default equals its Balanced value.
2. **Every preset validates:** each built-in preset value passes its setting's `validate`, every
   id exists, no GREY feature and no `keybinds.*` id is set.
3. **Layering:** for a setting with default A, preset B, user C, override D, `get` returns D, C,
   B, A as layers are removed; `presetValue` and `isChanged` agree.
4. **Density budget:** with the global preset Balanced and every area on its default, the HUD
   shows at most 3 cards per context (hub, Garden, Dungeon, Crimson Isle...), each 1 or 2 rows, and
   covers under 8 % of a 480 × 270 screen; Minimal under 3 %. Measured with `HudRuntime` and
   `PlacementResolver`, not by counting entries.
5. **Switch keeps changes:** set a value, switch area and global presets in every order, the user
   value survives; setting it back to the preset value removes it.
6. **Reset levels:** row, feature, area and all remove exactly the expected user entries (settings
   and HUD), never the preset choice; each is one undo step.
7. **Migration:** golden v1 files (fresh, customized, with `performance.preset strong`, with
   unknown ids, damaged) migrate to the expected v2 files, and the effective value of every
   setting is the same before and after.
8. **Data-repo presets:** a signed preset file that sets an unknown id, a bad value or a
   kill-switched feature loads with that entry dropped and a problem line.
9. **Settings page model** (`SettingsPage`): Simple hides non-simple options, search in Simple
   finds an Advanced option and opens Advanced, the tab strip shows only tabs with content, the
   processor rejects a 4th simple option.
10. **Game test** (`:platform:runClientGameTest`): screenshots of the Presets page, a Simple area
    and an Advanced feature tab; the click test of design-language 6.1 on tiles, segments, tabs
    and the mode switch.

## 9. Build order

1. **Done.** Preset format, loader and validation, preset layer in `SettingsStore` and `HudLayout`
   (tests 1 to 7). Balanced = today.
2. **Done.** The Minimal and Everything files per area.
3. **Done** as rows in the list: the choice for everything and per area, changed marks and resets. The page with
   pictures is open.
4. Open: Simple and Advanced mode, `.simple()` in the api and processor, tabs.
5. Open: data-repo delivery of preset files; later, own presets (4.2).

## 10. Better than SkyHanni / Skyblocker / SBO

- SBO has named configs: whole snapshots saved and loaded. A snapshot goes stale (a feature added
  later is missing from it) and loading one overwrites the player's choices. Ours are layered
  diffs, so new features land in the right level and the player's changes survive a switch.
- SkyHanni and Skyblocker open on the full option tree; neither has a density preset nor a mode
  that hides advanced options. Ours open on three pictures and a switch per area.
- None of them ties presets to the HUD layout. Ours set which cards show, their rows and show mode
  in the same click, under a measured screen budget.
- Still behind: SBO's diff view before loading a config. Planned as the `Reset all` confirmation
  and the description line values; listed in [better-than.md](better-than.md) when built.

## 11. Open for Marc

- The three names (Minimal, Balanced, Everything) and whether Off belongs on every area.
- The per-area table in section 3: which cards Balanced shows on each island.
- Whether the Presets page should be the page `/sbu settings` opens on for a new player (it is
  first in the sidebar either way).
