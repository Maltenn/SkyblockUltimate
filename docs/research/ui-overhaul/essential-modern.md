# Essential and modern Minecraft UI mods: what makes their settings screens clean

Research for the UI overhaul (December 2026). Scope: the **public look** of Essential (website,
changelog, screenshots; never its source repository, per the team rule), and the settings UIs of
YACL, owo-lib, Cloth Config, Mod Menu, Sodium's options screen, Controlify and Catharsis. The
library and architecture side of the same mods is already in [../ui-frameworks.md](../ui-frameworks.md);
this file is only about what they *look and feel* like and which patterns to take.

Where a point comes from general familiarity with the mod rather than a page read for this doc,
it says "(observed in game)"; check it against a current build before quoting it as fact.

## Essential (public look only)

Sources: [essential.gg](https://essential.gg/), [changelog](https://essential.gg/changelog),
[Modrinth changelog](https://modrinth.com/mod/essential/changelog?page=83).

- **One visual language over everything it touches.** Title screen, pause menu, wardrobe, social
  menu, settings, toasts and modals are all redesigned in the same flat dark style; the changelog
  shows years of passes on each ("all toasts redesigned" 1.3.2, "various modals redesigned" 1.3.9,
  "settings layout updated throughout" 1.2.3). Consistency, not any single screen, is what reads as
  premium.
- **Fewer entry points.** 1.3.9 folded the separate "Essential Menu" into the settings menu and
  removed the condensed title layout; 1.3.10 stopped injecting its pause menu into vanilla's. They
  cut surfaces rather than add them.
- **Hide chrome that is not needed.** 1.5.0.1 hides scrollbars where content fits and removes
  gradients from inputs that are not scrollable. Decoration appears only when it carries meaning.
- **Motion on small controls.** Toggle switches redesigned "with new animation" (1.3.5.12);
  highlighted wardrobe items get animated gradient backgrounds (1.3.3). Motion is reserved for state
  changes and for the one thing to look at.
- **Sidebar + content layout** for big screens (wardrobe sidebar with icons, settings with tabs such
  as Friends in 1.4.1), with search placed next to the primary action, not in its own row (1.3.0.4).
- **Modals for decisions, toasts for news.** Account switching, rules, reports and errors are modals
  with clear wording (1.3.10.7 "clearer, more detailed" network errors); notifications share one
  toast style (1.3.3 restyled the gift toast "to match other notifications").
- Look (observed in game): near-black, slightly blue-grey panels, no textures, thin 1 px outlines,
  one saturated accent, white text with a dimmer grey for secondary text, square-ish corners, lots of
  empty space. Built on its open libraries Elementa/UniversalCraft (LGPL-3.0, fine to read).

## YACL (Yet Another Config Lib)

Sources: [GitHub README](https://github.com/isXander/YetAnotherConfigLib),
[Modrinth](https://modrinth.com/mod/yacl), [3.0 notes](https://modrinth.com/mod/yacl/version/3.0.0-beta.4+1.20-fabric).

- **Tabs on top for categories, collapsible groups inside**, shown as a separator line with the group
  name; groups can start collapsed. Two levels only.
- **Option list left, description panel right.** The panel shows the hovered/focused option's name,
  a wrapped description (with clickable/hoverable text) and optionally an **image or animated WebP**
  preview of what the option does. Descriptions can change with the value. This replaced tooltips
  in 3.0 ("`.tooltip()` removed, use `.description()`").
- Controllers: tickbox or ON/OFF text, slider or number field, dropdown/cycler/text field, full
  colour picker, lists, custom controllers.
- Reset-to-default per option and an undo of pending changes (observed in game); changes are applied
  on Save, not live.
- Fully keyboard and controller navigable (built together with Controlify). Deliberately vanilla
  look, so it never feels foreign but also never looks special.

## owo-lib (owo-ui, owo-config)

Sources: [owo-ui docs](https://docs.wispforest.io/owo/ui), [layout basics](https://docs.wispforest.io/owo/ui/layout-basics),
[flow layout](https://docs.wispforest.io/owo/ui/components/flow-layout), [owo-config](https://docs.wispforest.io/owo/config).

- Flow and grid layouts with **gap, padding, surface and alignment** as first-class parameters: spacing
  is a token, not hand-placed pixels. This is why owo screens look evenly spaced.
- **Surfaces** (flat panel, dark panel, blur, outline) instead of textures; components are composed
  from a small set (button, checkbox, collapsible, dropdown, slider, scroll container, label).
- Config screens are **data-driven XML** that resource packs can restyle without code.
- Generated config screen (observed in game): a section index on the side that jumps the list,
  a search field that highlights matches, a reset arrow per option, a "requires restart" marker.

## Cloth Config

Sources: [Modrinth](https://modrinth.com/mod/cloth-config), [docs](https://shedaniel.gitbook.io/cloth-config/).

- (Observed in game) Category tabs as a scrolling row of vanilla buttons at the top, a long list of
  entries with the label left and the control right, a small reset button on every row, hover
  tooltips, nested collapsible subcategories, an error line under invalid values, Cancel / Save &
  Quit at the bottom. Optional transparent background in game.
- The look is the main lesson in what **not** to do: vanilla stone buttons, labels and controls far
  apart on wide screens, tooltips as the only explanation, everything at the same visual weight.
  Development is frozen (per YACL's README).

## Mod Menu

Source: [Modrinth](https://modrinth.com/mod/modmenu).

- **Master/detail**: searchable list with icons on the left, a details panel on the right (name,
  authors, description, links) with the config button there.
- **Badges** (Client, Library, Deprecated) as small coloured chips; filters to hide libraries;
  child modules nested under their parent. Good model for a feature browser: one row per feature,
  icon + name + chip, detail on the side.

## Sodium options screen and Config API

Sources: [Modrinth](https://modrinth.com/mod/sodium), [0.6.0 release](https://modrinth.com/mod/sodium/version/mc1.21.3-0.6.0-fabric),
[config system overview](https://deepwiki.com/CaffeineMC/sodium/5-configuration-system),
alternative screens [Reese's Sodium Options](https://modrinth.com/mod/reeses-sodium-options),
[Enchanted's Sodium Options](https://modrinth.com/project/enchanteds-sodium-options).

- Sodium's own screen: dark translucent panels instead of stone buttons, options in **grouped boxes**,
  a description box for the hovered option that also states its **performance impact** (Low / Medium /
  High) and whether a restart is needed (observed in game).
- Newer Sodium has a **Config API**: other mods add a *page* with name, version, **theme colour and a
  monochrome icon that is tinted automatically** with that colour; the screen lists mods in a sidebar.
  Pages → groups → options, display only.
- The popular add-on screens show what users ask for: a **search bar**, a vertical tab list, reset-to-
  default and undo overlays (Reese's), and a toggle to tone colours down (Enchanted's).

## Controlify

Sources: [Modrinth gallery](https://www.modrinth.com/mod/controlify/gallery),
[2.5.0](https://modrinth.com/mod/controlify/version/2.5.0), [1.3.0](https://modrinth.com/mod/controlify/version/1.3.0+1.20).

- Built on YACL; the lesson is **focus navigation**: every control reachable without a mouse, a
  visible focus ring, quick jumps between groups (right stick, 2.5.0). The 3.0 beta *removed* the
  per-controller carousel to make the screen simpler: another case of cutting rather than adding.
- Controller-optimised containers draw button glyph hints next to actions.

## Catharsis

Sources: [Modrinth](https://modrinth.com/mod/catharsis), [wiki](https://catharsis.meowdd.ing/).

- Not a settings UI: it lets **resource packs retexture SkyBlock items, ore veins and blocks** by
  SkyBlock id, island and area, and hide or replace armour parts. Packs such as AetherPack and
  SkyBlock Legacy depend on it. Relevance: SkyBlock players already accept a "reskinned SkyBlock";
  our item icons and chest-GUI restyle must not fight Catharsis packs (respect pack textures; ours
  draws the frame, theirs draws the item).

## Patterns that recur in the clean ones

1. **Flat surfaces, no textures.** Dark translucent panels, 1 px borders, one accent colour.
2. **Sidebar (or tabs) + list + detail.** Navigation left, options centre, description/preview right.
3. **Description panel with a preview**, not tooltips. Shows what the setting does.
4. **Search everywhere**, highlighting matches.
5. **Reset per option, undo for the session**, live preview where cheap.
6. **Spacing tokens** (gap, padding) rather than hand-placed widgets.
7. **Motion only on state change**: toggles slide, panels fade, nothing loops.
8. **Cut surfaces**: merge menus, hide scrollbars and chrome when not needed.
9. **Keyboard/controller focus** as a first-class state with a visible ring.

## Recommendations for Skyblock Ultimate

- **Layout for `/sbu settings`: sidebar + list + detail.** Left: areas (Everyday, Items, Combat,
  Garden, Dungeons, Mining, Appearance) as icon + short label, tinted with the accent when selected
  (Sodium Config API style). Centre: groups with a master toggle in the header (YACL groups). Right:
  a description panel with name, one-line explanation and a live HUD-card preview. No tooltips.
- **Flat, textureless surfaces in the purple-blue theme**: near-black blue-violet base, panels one
  step lighter at ~85-90 % opacity, 1 px border at low alpha, a single accent (purple-blue) for
  selection, focus and active toggles. No stone buttons anywhere, no gradients except one subtle
  accent glow on the focused item (Essential).
- **Hide what is not needed** (Essential 1.5.0.1): scrollbars only while scrolling or hovered, no
  Save/Cancel buttons (apply live, with an undo chip "3 changes · Undo" that fades after a few
  seconds), no labels repeating the section name.
- **One search field at the top of the sidebar**, always focused on open; typing filters across all
  areas and highlights the matched words (owo, Reese's). `/sbu settings <query>` opens pre-filtered.
- **Per-row reset appears only on rows that differ from default** (a small dot/arrow), plus "Reset
  group" in the group header. Mark "needs re-join" inline, the way Sodium marks restart/impact.
- **Spacing and type tokens in `Themes`** (gap 4/8/12, padding 6/10, one row height, two text
  tones) and build every screen from flow layouts using them, never hand coordinates. Use only
  integer-scale font sizes; title in accent, body white, secondary ~60 % grey.
- **Motion on state change only**: toggle knob slides (~120 ms), panel cross-fade on area switch,
  hover brightens by one step; respect the existing "reduce motion" setting. Nothing pulses.
- **First-class focus and keyboard**: Tab/arrow navigation, visible accent focus ring, Esc closes,
  Enter toggles; fixes the current "clicking around doesn't work" report by routing mouse and keys
  through the same focus model (Controlify/YACL lesson).
- **Feature browser in Mod Menu style** for discoverability: one row per feature with icon, name and
  a small chip (New, Beta, Island), details on the right, so the settings screen never shows more
  than one area at a time (less is more).
- **Coexist with SkyBlock texture packs**: when restyling chest GUIs, draw our frame and slot
  backgrounds but leave item textures to Catharsis/Firmament-style packs; offer "use pack GUI" to
  fall back.
