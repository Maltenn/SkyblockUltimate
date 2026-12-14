# What the big clients do well: Lunar, Badlion, Feather/Dawn, LabyMod 4, Essential, OptiFine

Research for Skyblock Ultimate (Java 25, Fabric, MC 26.3). Written 2026-12-14. This is about ideas only.
No code or assets were looked at or copied. One hard rule came out of this research: **Essential's
license forbids even using its source as a reference for other projects**, so nobody on the team
should open the Essential repository (see the Essential section).

Labels used below: **[verified]** means an official page or changelog says it, **[secondary]** means a
review, wiki or press article says it, **[unverified]** means I could not confirm it for 2026.

---

## Summary

- The market has consolidated. **Lunar bought Badlion** (March 2025) and **InPvP bought Feather and
  renamed it Dawn** (announced May 2026). Lunar is the de facto leader and is now shipping SkyBlock
  features of its own, plus an official "Hypixel Skyblock for Lunar Client" Fabric modpack that
  bundles **Skyblocker and SkyHanni**. Our mod will be judged next to that pack, and it must load
  cleanly in Lunar's Fabric mode.
- On modern versions, nobody wrote their own renderer. Lunar runs **Fabric Loader with a patched
  Sodium and Iris** as its performance module. Feather/Dawn runs on Fabric from 1.17 on. LabyMod moved
  its own optimizations into a separate addon ("Flux") so they would not cause compatibility
  problems. OptiFine's feature set is now covered by separate Fabric mods. **Lesson: do not ship
  render optimizations. Be a good citizen next to Sodium/Iris and make our own work cheap.**
- The techniques that matter for us are small and specific: **HUD caching** (Lunar redraws HUD at a
  capped 20 FPS), **simplified cosmetic models** for low-end PCs, and server-driven **"locked"**
  states for features a server disables.
- UX players value: one hotkey opens everything (Right Shift), a **search bar** across all mods,
  **profiles** you can rename and give icons, **share codes** for small configs (Lunar crosshair
  codes), per-mod colour themes, a drag-and-drop **widget editor** with an editor-only preview
  state, and "new" badges for new settings (LabyMod).
- The complaints are about clutter ("endless menus"), ads, upsells for cosmetics, slow launchers
  and login problems. A free, open-source, SkyBlock-only mod wins by having none of these.
- Hypixel's rules for UI are unchanged since February 2023: cosmetic HUDs are fine, but no
  minimaps of other players, no perspective changes (that is why freelook-style mods get locked),
  no information you could not already see. Mods must be strictly client-side.

---

## Per-client findings

### Lunar Client (Moonsworth)

**Performance.** On 1.16 and newer, Lunar offers Sodium and Iris "bundled under the Sodium module as
well as the Fabric Mod Loader", with extra mixins "for full compatibility with Lunar Client"
[verified, Lunar news "Sodium and Iris"]. Fabric Loader was bumped to 0.19.2 in April 2026 [verified,
April 2026 recap]. Lunar-specific claims: "Turbo Entities" (1.17+, "in some cases double FPS" on busy
servers), tile-entity render distance, and **HUD Caching**, which "limits HUD FPS to 20" [verified,
patch notes 23 and performance article]. In October 2025 it merged Badlion's performance work, with
testers reporting roughly +50% FPS on later versions [verified, 2025 year in review, Lunar's own claim].
Trustpilot reviews from 2026 still report slow launches, login loops and crashes with some Fabric
mods [secondary].

**Third-party mods.** Lunar loads Fabric mods through launcher "profiles"/modpacks. The Profile
Wizard asks for a name, version, loader (Fabric, Forge, Vanilla), JVM arguments and which Lunar
features to switch on, and it can import Modrinth and CurseForge packs [verified]. The "Hypixel
Skyblock for Lunar Client" pack on Modrinth contains Skyblocker, SkyHanni, Aaron's Mod, REI, Mod Menu,
More Culling, YACL and Cloth Config, for 1.21.5 to 26.2, with about 430k downloads [verified, Modrinth].

**UX.** Right Shift opens the mod menu, with a search bar at the top right. Profiles are listed on the
left and can be renamed and given an icon. Each mod's text colour can be customised, with secondary
text in a darker shade of the primary [verified]. Crosshairs can be exported and imported as text
codes [verified]. Mods a server disables appear as **"Locked"** (greyed outline in the grid, grey text
in the list) instead of silently missing [verified, patch notes 23 and freelook article]. The cosmetic
Locker has a global search, filters (colour, tag, type), sorting and a drag-to-rotate preview
[verified]. A "Mission Control" menu embeds the SkyBlock wiki [verified, 2025 review]. Lunar's own
SkyBlock mod has a waypoint manager with per-island import and export [verified].

**SkyBlock features of its own.** Dungeon map, secret waypoints, puzzle and terminal solvers, farming
HUDs, garden visitor helpers, slayer timers, Kuudra, Hoppity, etherwarp preview, rarity backgrounds,
SkyCrypt-powered `/pv`, and Badlion-ported BetterMap and Water Solver [verified]. It is a direct
competitor to the free mods, but players still install Skyblocker/SkyHanni through Lunar's pack.

**Monetisation.** Cosmetics store, Lunar+ subscription, "Coins" (November 2025), earned non-paid
badges, emotes with music ("Jams"), companions (pets), sprays [verified]. Users complain about price
and in-client promotion [secondary, Trustpilot 2026].

### Badlion Client

Bought by Lunar (Moonsworth) from ESL FACEIT Group on 11 March 2025. Lunar said Badlion "will remain
operational for the foreseeable future" and has been porting Badlion features for parity: motion blur,
BetterFPS-style performance work, SkyBlock features such as BetterMap and water solver, and in
February 2026 wardrobe hotkeys, warp autocomplete and garden visitor profit [verified]. The Lunar
launcher can start either client [verified]. Whether Badlion is still updated in December 2026, or has
been sunset, is **[unverified]**.

UX worth noting from "BLC Lite": one menu button instead of many, settings sections on the left, the
**most popular mods shown by default**, add a mod from the built-in library **without a restart**, and
settings and remove buttons directly on each widget in the GUI editor, so no separate mode is needed
[verified, Badlion blog, older page].

### Feather Client, now Dawn

Feather is Fabric-based from 1.17 on and Forge-based on 1.8.9 and 1.12.2 [secondary, namu wiki,
updated October 2026]. It claims more than 100 toggleable modules, a custom HUD layout, built-in
server hosting, voice chat and profile import/export [secondary]. InPvP bought Feather's in-game
technology and is rebranding it as **Dawn**. GamesBeat reported this on 21 May 2026, and namu wiki gives
15 June 2026 as the closing date, so the exact date is **[secondary, conflicting]**. The new owner plans to
"reduce reliance on ad revenue" in favour of cosmetic sales [secondary, GamesBeat].
Documented controversies: obfuscated closed-source code, license concerns about reused code, and
accusations of background ads, which the company denied [secondary]. Lesson: **license hygiene and
transparency are part of the product.** Our open-source, properly licensed approach is a selling point.

### LabyMod 4

The Laby Launcher creates Vanilla, Fabric, Forge and Quilt instances and claims "300+ mods",
proximity voice chat and cosmetics [verified, Flathub listing]. Its optimizations were moved out into
a separate addon ("Flux") "to avoid incompatibilities" and to keep up with new versions quickly
[verified, development update 3].

LabyMod's **addon developer docs** are the most useful public description of how a big client does
its settings and HUD. Concepts only:
- **Declarative settings.** A setting is a typed property plus an annotation that picks its widget
  (switch, slider with min/max/steps, text, keybind, multi-keybind, colour with alpha and chroma,
  dropdown for enums, button, item picker, file chooser). Section headers group the settings that
  follow them. Nested config objects open as a sub-page, and one chosen child can be shown on the
  parent's button. Each config has a version number and a migration hook [verified, dev.labymod.net].
- **"New" badge.** A setting can be marked with the revision that introduced it, and it shows a "new"
  badge for 12 days [verified].
- **Server control.** Every addon config has an `enabled` property that servers can turn off [verified].
- **HUD widgets.** Built-in widget types (multi-line text, icon plus text, custom). Widgets are grouped
  in categories in the editor. Each widget has **three states: DISABLED, HIDDEN (not drawn in game
  but shown in the editor) and VISIBLE**, and it is told whether it is running in the editor, so it
  can show sample data [verified].
- **Themes.** Screens are styled with stylesheets ("LSS"). A theme can extend another, for example
  "fancy" extends "vanilla", and inherits whatever it does not override. Third-party themes were not
  supported yet [verified].

### Essential (Spark Universe)

Essential is current and well maintained: 1.5.3 (8 December 2026) adds MC 26.4 on Fabric, and 1.5.0
(September 2026) added 26.3 on Fabric and retired the least-used versions [verified, changelog]. It
offers cosmetics, a Wardrobe, outfits (up to 128 saved), an emote wheel (default key R), gifting and
coins, friends, world hosting and screenshots [verified]. Its changelog contains performance fixes
specific to cosmetics: particle-heavy cosmetics, a slow "cosmetics loading" modal, hiding cosmetic
particles in first person, and a keybind to toggle all cosmetics [verified]. Since 1.5.1, analytics
are off by default [verified]. Auto-updates are opt-in only [verified].

**License warning.** The Essential source is "source-available", and its license forbids "using it as
a reference for new" projects [verified, essential.gg wiki]. **Do not read it.** Its UI libraries
(Elementa, UniversalCraft, Vigilance) are published separately as open source [verified]. They are
Kotlin, which the architecture document already rules out.

### OptiFine's feature set in 2026

OptiFine is closed source, does not support Fabric officially, and "tends to cause incompatibilities"
[verified, Fabric wiki]. An OptiFine build for 26.1.x appears to exist according to secondary press,
but its status for 26.3 is **[unverified]**. The Fabric community covers every OptiFine feature with
separate mods [verified, Fabric wiki "OptiFine alternatives"]:

| OptiFine feature | Fabric replacement |
| --- | --- |
| Fast render, chunk performance | Sodium, plus Lithium, FerriteCore, ImmediatelyFast, ModernFix, More Culling |
| Shaders | Iris (loads OptiFine shader packs) |
| Zoom | Zoomify, Logical Zoom, Zume |
| Connected textures, emissive | Continuity |
| CIT (custom item textures) | CIT Resewn |
| CEM, random and emissive entity textures | Entity Model Features, Entity Texture Features |
| Dynamic lights | LambDynamicLights (has 26.x builds) |
| Custom sky, colours, GUIs | Nuit/Skyboxify, Polytone/Colormatic, OptiGUI |

What this means for us: SkyBlock players run resource packs (Furfsky, Hypixel+) that depend on CIT
and CTM. **Our item rendering, highlights and slot overlays must work with CIT Resewn, Continuity,
Iris and Sodium installed.** These belong in our compatibility test matrix. We should not
re-implement any of them. Zoom is the one feature players expect from a "client". A simple zoom is
allowed on Hypixel (it is not a perspective change), but it is better left to Zoomify.

---

## UX patterns worth adopting

1. **One hotkey, one home.** Every client puts everything behind a single key (Right Shift) and a
   single screen. Settings, HUD editor, profiles, waypoints, "what's new" and the profiler should all
   be tabs of one screen, opened by one key and one command.
2. **Search first.** A search box that is already focused when the screen opens, matching setting
   names, descriptions, tags and synonyms, and jumping straight to the setting with it highlighted.
   With hundreds of features this replaces browsing. (Our generated settings schema makes this free.)
3. **Show popular and recent items first.** BLC Lite opens on "popular". We can show "Recently changed",
   "New in this version" (LabyMod's 12-day badge) and a short starter set for the current island.
4. **Grid of feature cards with a single toggle each**, a gear for details, and a clear **Locked**
   state with a reason ("disabled on this server", "requires X") instead of hiding the feature.
5. **Profiles as first-class objects**: named, with an icon, switchable in game, exportable. Small
   things (a crosshair, one HUD layout, one waypoint set) can be shared as **text share codes**.
   This fits our "Packs" idea; share codes are just tiny packs.
6. **Widget editor**: drag, scale per widget, an editor-only preview with sample data, settings and
   remove controls on the widget itself (no separate mode), widgets grouped by category. Lunar and
   LabyMod sources say nothing about snapping or anchors. Since players ask for them, we should add
   snapping to edges, centre lines and other widgets, plus an anchor model, as already planned in §8.4.
7. **Theming through inheritance**: a base theme plus overriding themes, and per-feature accent
   colours with derived secondary shades (Lunar). Keep it data, not code.
8. **No restarts.** Adding or enabling a feature takes effect at once (BLC Lite). This matches our
   lifecycle design.
9. **Typed setting widgets** in a fixed set (switch, slider with steps, colour with alpha and chroma,
   enum dropdown, multi-key keybind, item picker, sub-page). LabyMod's list is a good checklist.

## Patterns to avoid

- Ads, store banners, upsells and promotions inside menus. These are the most common complaints.
- Endless nested menus. Cap the depth at two levels, and let search do the rest.
- A separate launcher or account system. We are a Fabric mod, and login problems are the top
  Lunar complaint.
- Shipping render optimizations or patched copies of other mods (Lunar's patched Sodium). That
  causes conflicts. Declare compatibility and test against the real mods instead.
- Closed or obfuscated code, unclear licenses, telemetry turned on by default. Opt-in only, like
  Essential since 1.5.1.

---

## Cosmetics delivery (for reference, not a feature we plan to build)

Public facts are few, and most details come from reverse-engineering projects, which I did not study
in depth.
- **Transport:** both Essential and Lunar keep a persistent **WebSocket** connection to their own
  backend for social features and cosmetics. Essential's server sends a catalogue of all cosmetics,
  with assets and metadata, after login [secondary, community reverse-engineering notes]. Lunar's
  socket is what third-party "LunarSocket" proxies intercept to inject cosmetics [secondary].
- **Other players:** the client tells its backend which players it can see, and gets back which of
  them use the same client and what they have equipped. This is how a client knows another player
  "is on Lunar" [secondary, common knowledge, not documented by vendors].
- **Runtime cost controls seen in changelogs:** simplified emote models and optimised cosmetic models
  for low-end machines (Lunar); a toggle to hide all cosmetics; no cosmetic particles in first
  person; fixes for particle-heavy cosmetics (Essential) [verified].
- **Monetisation:** direct sales, bundles and seasonal collections, subscriptions (Lunar+), coins,
  gifting, and free badges you earn as engagement hooks. None of this is needed or appropriate for a
  free open-source mod.

Takeaway for us: if we ever show anything per player (for example a "uses Skyblock Ultimate" badge),
it must be opt-in and cached, batched per lobby rather than per player, with a hard off switch. It is
not part of the foundation.

---

## Hypixel constraints touching UI

- Hypixel's "Allowed Modifications" page was **last updated 3 February 2023** and still applies.
  Allowed: performance mods, aesthetic changes that do not alter the player's perspective, cosmetic
  HUDs that show only what you could already see (armour, effects), and brightness. Not allowed:
  minimaps, other players' health or armour, distance or range to players, changes to perspective,
  automation, and anything that changes client-server communication. Anything not listed is
  disallowed by default [verified].
- Clients are judged feature by feature: a client is allowed only if every disallowed feature "can be
  fully disabled", and Hypixel "may disable some disallowed features" itself [verified]. Lunar does
  this through Apollo's "Mod Settings" module: on join, the server overrides mod settings or disables
  mods, and they show as **Locked** [verified, Apollo]. That Lunar's freelook is disabled on Hypixel
  is widely reported but not stated on any official page I could reach **[unverified]**. It follows
  from the "no perspective change" rule.
- Since 2021, SkyBlock-specific rules also ban mods that show invisible entities, change player
  movement, cancel vanilla actions, or interact with menus automatically [secondary, 2021 petition].
  This affects UI features such as "click-to-act" menus and hiding vanilla actions.
- The **Hypixel Mod API** is the official client-to-server plugin-message channel (location and
  similar events). Hypixel strongly recommends using the official implementation, because multiple
  implementations conflict and Hypixel warns players in chat when they do [verified, FAQ, July 2024].
  This is a UI matter only in that our location-based visibility should be driven by it.

UI implication: every feature needs a policy classification and a server-lockable state that is shown
to the user. Our design must never show data that counts as "information you could not otherwise see"
about other players.

---

## Recommendations for our foundation

1. **Do not compete on FPS.** Ship no render optimizations. Declare compatibility with Sodium, Iris,
   ImmediatelyFast, More Culling, CIT Resewn, Continuity, Entity Texture/Model Features and
   LambDynamicLights, and run them in CI/manual test matrices with a SkyBlock resource pack.
2. **Test inside Lunar's Fabric mode** (and Feather/Dawn if feasible) as a supported environment.
   Lunar's official SkyBlock pack already ships Skyblocker and SkyHanni, so being loadable there is
   how we reach players.
3. **Add HUD caching to the platform renderer**: draw retained HUD widgets into an offscreen buffer
   and redraw at a capped, configurable rate (Lunar uses 20 FPS), with widgets that need it
   (timers, bars) on a fast path. This fits the "retained rendering" rule in §12.
4. **One screen, one key**: settings, HUD editor, profiles/packs, waypoints, what's-new and the profiler
   as tabs of a single screen.
5. **Search-first settings** generated from the schema, with tags, synonyms and deep links, and a
   **"new" badge** driven by the `since` field the schema already has.
6. **Feature grid with explicit states**: on, off, and **Locked (with reason)**. The reason covers
   Hypixel policy class, server disable, missing dependency or kill switch. Never silently hide.
7. **Widget states DISABLED / HIDDEN / VISIBLE plus editor preview data**, so every widget can be placed
   while its condition is false (for example a dungeon widget while on the hub).
8. **Profiles and share codes**: named profiles with icons, switchable in game. Any single object
   (widget, layout, rule, waypoint set) can be exported as a short text code, which is a "mini pack".
   Cloud sync is not needed: codes plus files are enough and avoid running servers.
9. **Editor with snapping and anchors** (edges, centre lines, other widgets), per-widget scale, and
   settings on the widget itself. No separate "move mode".
10. **Theme system by inheritance** (base theme plus overrides, as data) and per-feature accent colours
    with derived shades. A built-in vanilla-looking theme as the default keeps us visually close to
    the game.
11. **A fixed set of typed setting widgets**, using LabyMod's list as the checklist: switch, stepped
    slider, colour with alpha and chroma, enum dropdown, multi-key keybind with conflict display, item
    picker, sub-page, and one child shown on the parent.
12. **Privacy and trust as features**: no telemetry by default, no ads, no auto-update without
    consent, open licence and reproducible builds. These answer the main complaints about the
    commercial clients.
13. **No cosmetics, no backend in the foundation.** If per-player features ever come, they should be
    opt-in, batched and cached, with a global hide switch.
14. **Team rule: never open the Essential source** (its license forbids use as a reference). Treat
    the Lunar, Feather and Badlion jars the same way: study only public pages.

---

## Sources

- Lunar acquires Badlion: https://www.lunarclient.com/news/lunar-client-acquires-badlion-client
- Badlion acquisition next steps: https://www.lunarclient.com/news/badlion-acquisition-next-steps
- Lunar 2025 year in review: https://www.lunarclient.com/news/lunar-client-2025-year-in-review
- Lunar monthly recap April 2026: https://www.lunarclient.com/news/lunar-client-monthly-recap-april-2026
- Lunar monthly recap February 2026: https://www.lunarclient.com/news/lunar-client-monthly-recap-february-2026
- Lunar Sodium and Iris: https://lunarclient.com/news/sodium-and-iris
- Lunar mod loading: https://www.lunarclient.com/news/mod-loading-on-lunar-client
- Lunar performance and profiles: https://lunarclient.com/news/overhauling-minecraft-performance-boosts-and-custom-features
- Lunar patch notes 23 (HUD caching, Locked mods): https://www.lunarclient.com/news/patch-notes-23
- Lunar HUD setup: https://www.lunarclient.com/news/the-best-hud-setup-for-lunar-client
- Lunar SkyBlock mod: https://lunarclient.com/news/the-hypixel-skyblock-mod-on-lunar-client
- Lunar Locker: https://www.lunarclient.com/news/lunar-clients-new-cosmetic-locker-everything-you-need-to-know
- Lunar freelook vs snaplook: https://www.lunarclient.com/news/free-look-mod-vs-snap-look-mod
- Lunar on Hypixel approval: https://www.lunarclient.com/news/is-lunar-client-an-approved-mod-on-hypixel-network
- Lunar profiles (support): https://support.lunarclient.com/solutions/how-to-create-a-lunar-client-profile
- Apollo server API: https://modrinth.com/plugin/lunar-client-apollo
- Hypixel Skyblock for Lunar Client modpack: https://modrinth.com/project/6jLwq7KU
- Lunar Trustpilot reviews: https://www.trustpilot.com/review/lunarclient.com?page=2
- Badlion BLC vs BLC Lite: https://www.badlion.net/minecraft-blog/blc-vs-blc-lite
- InPvP acquires Feather, rebrands as Dawn (GamesBeat): https://gamesbeat.com/inpvp-acquires-feather-client-rebrands-as-dawn-exclusive/
- Dawn Client (namu wiki): https://namu.moe/w/Dawn%20Client
- Feather client overview (CraftMC): https://www.craftmc.net/minecraft-clients/feather-client
- Feather guide (Sportskeeda): https://sportskeeda.com/minecraft/feather-client-minecraft-features-download-guide
- LabyMod HUD widgets docs: https://dev.labymod.net/pages/addon/features/hud-widgets
- LabyMod config docs: https://dev.labymod.net/pages/addon/features/config
- LabyMod themes docs: https://dev.labymod.net/pages/addon/activities/themes
- LabyMod 4 development update 3: https://labymod.net/blog/3.labymod-4-development-update-3
- Laby Launcher (Flathub): https://flathub.org/bg/apps/net.labymod.LabyMod
- Essential changelog: https://essential.gg/changelog
- Essential source license: https://essential.gg/wiki/essential-mod-source
- Essential safety and transparency: https://essential.gg/wiki/safety-and-transparency
- Essential protocol notes (community, secondary): https://git.oat.zone/oat/essential-re/src/tag/1.2/packets.md
- LunarSocket (community, secondary): https://github.com/GhqstMC/LunarSocket
- Fabric wiki, OptiFine alternatives: https://wiki.fabricmc.net/community:optifine_alternatives
- Hypixel Allowed Modifications: https://support.hypixel.net/hc/en-us/articles/6472550754962/
- Hypixel Mod API FAQ: https://github.com/HypixelDev/ModAPI/wiki/FAQ
- 2021 SkyBlock mod-rule petition (secondary): https://www.change.org/p/hypixel-network-revert-disallowed-modification-change-for-hypixel-skyblock

Note: the web-fetch budget ran out near the end of the session, so the Feather/Dawn technical details
and the OptiFine 26.x status could not be confirmed from primary sources.
