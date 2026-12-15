# UI of the big PvP clients: Lunar, Feather (now Dawn), Badlion, LabyMod

Research for the visual overhaul (December 2026). We look at what makes their menus, mod
settings, HUD editors and in-game overlays feel premium, and what looks dated. These are ideas
only: no client code was read.

**How sure each part is.** Feature facts come from the clients' own patch notes and help pages
(linked). None of the four publish design specs, so the sizes and colours below are **estimates
from public screenshots and videos**, given in GUI pixels at GUI scale 2. Treat them as starting
values for us to test, not as measurements. Badlion's forum and LabyMod's blog returned 403 to our
fetcher, so those parts rely on search-result summaries.

## Lunar Client

What it is now: the market leader, and a direct competitor. Since 2025 it ships SkyBlock features
itself: a Dungeon Map ("BetterMap"), a Blaze Slayer HUD, Kuudra and terminal waypoints, Sea
Creature alerts, and AH/Bazaar prices in tooltips ([2025 year in
review](https://www.lunarclient.com/news/lunar-client-2025-year-in-review)).

- **Main menu:** a full-screen panorama, a few large buttons in the centre, and small icon buttons
  in the corners: a paintbrush (themes), the logo (mods and settings), and launcher notices in the
  bottom right ([patch notes 7](https://www.lunarclient.com/news/patch-notes-7), [vanilla
  overlay](https://support.lunarclient.com/solutions/enabling-vanilla-overlay)). It has a "Vanilla
  (Overlay)" style that keeps the vanilla layout so other mods' buttons still show. Lesson: a
  custom title screen must not hide other mods' buttons.
- **Mod menu (Right Shift):** a grid of mod tiles. Each tile has an icon, a name and an on/off
  state; a cog opens its settings. Every mod has a description, every setting a tooltip, new ones
  get a "NEW" label, and key conflicts show in red. A nine-dot button switches to a compact list
  ([patch notes 7](https://www.lunarclient.com/news/patch-notes-7)).
  - Estimated look: a dark translucent panel about 70 to 80% of the screen, radius about 4 to 6 px,
    tiles about 60 to 70 px square with 4 to 6 px gaps, one accent colour for "on" and grey for
    "off".
- **HUD editor:** snapping while you drag, multi-select with Ctrl+click, a scale box on each
  element, undo and redo, arrow-key nudge, right-click to reset, and a "Movement Helper" in the
  bottom left that lists the shortcuts ([patch notes
  4](https://www.lunarclient.com/news/patch-notes-4)). Showing the shortcuts on screen is cheap and
  makes the editor easy to learn.
- **Small things that feel premium:** a HEX field in the colour picker, a startup progress screen,
  and toast notifications for sign-in ([patch notes
  15](https://www.lunarclient.com/news/patch-notes-15)). In 2025 it redesigned the cosmetics
  locker and its store; its launcher got a new layout in 2026 ([April 2026
  recap](https://www.lunarclient.com/news/lunar-client-monthly-recap-april-2026)).
- **What looks dated:** in-game HUD mods still default to the 2016 PvP look: square boxes with a
  black background at about 50% opacity and the text in default colours. Its settings pages are
  long, flat lists of toggles.

## Feather Client (now Dawn)

- feathermc.com now points to **Dawn** ([dawn.gg](https://dawn.gg)); the footer still links the
  Feather Discord, and a guide says Dawn is where the old domain should lead
  ([CraftMC](https://www.craftmc.net/minecraft-clients/feather-client)). Dawn claims 100+ modules,
  a custom HUD, waypoints, zoom and voice chat. Its launcher has profile folders you can drag,
  plus icons and banners for each profile.
- **Look (from older screenshots and videos):** the darkest of the four (near-black, slightly
  blue panels), one strong accent colour, and rounded cards with a soft glow on hover. Its mod
  menu uses a left sidebar for categories, a search bar at the top, and tiles with a toggle in a
  pill shape.
- "Feather Remake" on Modrinth is a separate unofficial mod: Right Shift for toggles, Right Alt for
  the HUD editor ([Modrinth](https://modrinth.com/mod/feather-remake)). Several clients use these
  two keys, so players already expect them.
- **What looks dated:** pages packed with tiles and badges. Glow on everything stops meaning
  anything.

## Badlion Client

- **4.0** merged Lite and Regular and redesigned the mod menu: you can resize the mod icons,
  there is a new filter location and "Enhanced Mod Sorting" ([forum: BLC
  4.0](https://www.badlion.net/forum/thread/352866)). BLC Lite moved setting sections to the left
  and mod removal to a trash icon ([BLC vs Lite](https://www.badlion.net/minecraft-blog/blc-vs-blc-lite)).
  BLC 3.0 built one shared UI system so every new menu has the same style
  ([forum](https://www.badlion.net/forum/thread/320272)). Lesson: a shared component system is
  what keeps the look consistent, and we already have one (`api.ui.Ui`).
- Like Lunar, it has a "Vanilla (Overlay)" main menu style
  ([support](https://support.badlion.net/support/solutions/articles/60001645658-enabling-vanilla-overlay)).
- **What looks dated:** a busy, gamer-style look (red and orange, heavy borders, many icons on
  screen at once). You can launch Badlion from Lunar's launcher since July 2025, so it is falling
  behind.

## LabyMod 4

- **Themes:** "Fancy" (LabyMod's own look) inherits from "Vanilla"; anything Fancy leaves out
  falls back to Vanilla, textures included ([dev docs:
  themes](https://dev.labymod.net/pages/addon/activities/themes)). This is a good model for us: a
  base theme plus overrides, so other mods' screens never break.
- **Widget editor:** rebuilt "far more intuitive", with drag and drop from a list of widgets and
  smooth animations. After players complained, a floating "add widget" window went back to a
  fixed sidebar, and a row of quick colour settings was added
  ([dev update 4](https://labymod.net/blog/4.labymod-4-development-update-4), [dev update
  6](https://labymod.net/blog/6.labymod-4-development-update-6)). Lesson: a docked sidebar beats
  floating windows.
- **Look (estimated from screenshots):** layouts built from a stylesheet, a dark translucent
  backdrop with a blurred world behind it, a top tab bar, settings rows about 20 to 24 px high,
  and small rounded corners (about 2 to 4 px). It is the closest of the four to a desktop app.
- **What looks dated:** many nested tabs, and the text is small and grey on grey in places.

## What the premium ones do well

1. **One accent colour, used sparingly.** It marks only what is on, selected or interactive.
   Everything else is neutral. The tacky clients colour everything.
2. **Translucent, blurred backdrop over the world** rather than an opaque panel or the dirt
   background. It feels light and modern and keeps you in the game.
3. **Few elements per screen.** A search box, a category sidebar, then a grid or list. Detail
   (settings, descriptions) opens on demand.
4. **Motion:** a fade and slight scale when a screen opens, a toggle that slides, a hover
   highlight that fades in about 100 to 150 ms. Nothing jumps.
5. **A HUD editor with good tools:** snapping with guide lines, multi-select, scaling, undo, nudge
   with the arrow keys, a list of shortcuts on screen, and a docked sidebar.
6. **Help where you need it:** a description for each mod, a tooltip for each setting, a "NEW"
   badge, key conflicts in red, and a HEX field in the colour picker.

## What looks dated or tacky

- Opaque black boxes at 50% opacity behind HUD text, with hard square corners.
- Several bright colours at once (red, orange and green status colours as fills, not as small
  marks).
- Text shadows plus outlines plus borders at the same time.
- Long flat lists of toggles with no grouping.
- Floating windows the user has to manage, and a lot of tabs.
- Default Minecraft buttons (grey stone texture) mixed with custom panels on the same screen.

## Recommendations for Skyblock Ultimate

1. **Purple-blue accent, used sparingly.** Surfaces are near-black navy (about `#0E1020` to
   `#161A2E`, 80 to 88% opacity). Use one accent gradient from violet `#8B7CFF` to blue `#5AA9FF`,
   only on the selected tab, "on" toggles, focus rings and titles. Show status colours as small
   dots or bars, never as fills.
2. **Blurred backdrop for every menu** (our own and the vanilla screens we restyle), with a fade
   and a 0.97-to-1.0 scale on open over about 150 ms. Respect "reduce motion".
3. **One layout for every menu:** a slim left sidebar with categories (icon and short label), a
   search field at the top, and the content on the right. Settings open in place, not in a new
   window. Show no more than about 8 rows or 12 tiles before the user scrolls.
4. **Settle spacing and type sizes on our bitmap font.** Use a 4 px spacing grid: rows 20 px,
   cards padded 6 to 8 px, a 4 px gap between cards, card radius 4 px, panel radius 6 px. Use two
   text sizes only, 1x for body text and 2x for screen titles, never in between. Lead with the
   accent colour for titles and use muted grey for secondary text.
5. **HUD cards with no box by default:** a light frosted card (or none) with a 1 px thin accent
   line on the left, rounded corners, and numbers in white and labels muted. This makes us the
   opposite of the 50% black PvP box.
6. **A HUD editor that beats Lunar's:** snapping with visible guide lines and to screen centre and
   edges, multi-select, scaling with handles, undo and redo, nudge with the arrow keys, a list of
   shortcuts at the bottom (the way Lunar does it), and a docked widget sidebar (the lesson LabyMod
   learned). Use Right Shift for the menu and Right Alt for the editor, because players already
   expect those keys.
7. **Themes inherit like LabyMod's:** our styled look falls back to vanilla for any screen we do
   not cover. Keep a "vanilla layout" option for the title screen so other mods' buttons are never
   hidden (Lunar and Badlion both had to add one).
8. **One component set for everything**, as Badlion did with its 3.0 UI system: no stone-texture
   buttons, which also means restyling vanilla `Button`, `Slider` and `EditBox` drawing in the
   platform layer, so mixed screens stay consistent.
9. **Help in small doses:** a one-line description for each feature, a tooltip on hover for each
   setting, a "NEW" chip, key conflicts in red, and a HEX field in the colour picker.
10. **Watch Lunar's SkyBlock HUDs.** Lunar now ships SkyBlock features (dungeon map, slayer HUD,
    prices in tooltips), so it is the look to beat. Add each of its matching features to
    [better-than.md](../../better-than.md).
