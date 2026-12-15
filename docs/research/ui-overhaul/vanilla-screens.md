# Restyling Minecraft's own screens

Research for the visual overhaul (December 2026): how a Fabric mod can restyle the title screen,
pause menu, options, inventories and containers, buttons, sliders, tooltips, chat, scoreboard, tab
list and boss bar, who does it best today, and what breaks. Read with
[../ui-frameworks.md](../ui-frameworks.md) (vanilla GUI internals) and
[../hud-and-overlays.md](../hud-and-overlays.md).

API facts marked **(checked)** were read from the Fabric API jars in the local Gradle cache
(fabric-rendering-v1 30.0.3, fabric-screen-api-v1, fabric-resource-loader-v1 3.1.8); the rest come
from the linked pages.

## 1. Three ways to restyle vanilla UI

| Way | What it changes | Cost and risk |
| --- | --- | --- |
| **Sprite replacement (resource pack)** | Any GUI sprite: buttons, sliders, text fields, tabs, scroll bars, menu backgrounds, tooltip background and frame, HUD bars, boss bars | Cheapest and the most compatible: no code, works with every renderer. Limited to pixel art at GUI scale; no gradients that scale cleanly, no animation, no layout change. Users' own packs above ours win. |
| **Render hooks (Fabric events + small mixins)** | Draw over or under a screen, add or hide widgets, replace a HUD element | Medium. Fabric's events are stable across mods; mixins into render methods conflict with other UI mods and break on every Minecraft update. |
| **Screen replacement** | Swap `TitleScreen`, `PauseScreen` etc. for our own screen built on `api.ui` | Full control of layout and motion. Highest upkeep: every vanilla button and its action must be re-wired, and other mods that add buttons to those screens (Mod Menu, Essential, Fabric screen events) lose their place. |

### 1.1 Sprites and nine-slice

Since 1.20.2 GUI textures are single sprites under `textures/gui/sprites/` (split by Mojang's
[slicer](https://www.github.com/Mojang/slicer/releases)). A sprite's `.mcmeta` sets its scaling:
`stretch` (default), `tile`, or `nine_slice` with width, height and border, plus `stretch_inner`
([NeoForged texture docs](https://docs.neoforged.net/docs/resources/client/textures)). That is how a
pack gives every button a flat rounded panel that resizes cleanly. Known scaling quirks are in
Mojang bugs [MC-276337](https://bugs-legacy.mojang.com/browse/MC-276337) and
[MC-277499](https://bugs.mojang.com/browse/MC-277499).

- **Tooltips** (1.21.2+): the default tooltip is two sprites, `tooltip/background` and
  `tooltip/frame`; the `tooltip_style` item component points an item at
  `<ns>:tooltip/<path>_background` and `_frame`
  ([1.21.2 notes](https://www.minecraft.net/ja-jp/article/minecraft-java-edition-1-21-2),
  [feedback post](https://feedback.minecraft.net/hc/en-us/community/posts/30703958027917-Tweak-to-how-specifying-custom-tooltip-textures-works)).
  A pack alone can make every tooltip a dark glass card with a thin violet rim.
- **Menu backgrounds** (1.20.5+): screens draw a menu background texture, list backgrounds and
  header/footer separators, plus vanilla's full-screen blur (Accessibility setting "Menu Background
  Blurriness"; one blur per frame, see ui-frameworks.md). Not re-checked against 26.4.
- **Containers**: chest, inventory and furnace backgrounds are still whole textures under
  `textures/gui/container/` (not sprites; not re-checked against 26.4). Every SkyBlock menu is a
  `generic_54` chest, so a pack can restyle all of them at once, but only per container type, not
  per menu title (title-based retexturing needs OptiFine-style "custom GUI" support from another
  mod; unverified on 26.4).
- **Our mod can ship its own pack:** Fabric's `ResourceLoader.registerBuiltinPack(id, mod,
  name, PackActivationType)` **(checked)** registers a pack inside the mod jar that the user can
  toggle in the resource pack screen. Players' SkyBlock packs (Furfsky, Hypixel+) placed above it
  still win, which is the polite default.

### 1.2 Render hooks the Fabric API gives us (26.x names)

- **Screens** (`fabric-screen-api-v1`, **checked**): `ScreenEvents.BEFORE_INIT/AFTER_INIT`, and per
  screen `beforeExtract`, `afterExtract`, `afterBackground`, `afterForeground`, `beforeTick`,
  `afterTick`, `remove`; `Screens.getButtons(screen)` to add, move or hide widgets;
  `ScreenMouseEvents`/`ScreenKeyboardEvents` with `allow*` hooks to swallow input. 26.x renamed
  `render` to `extractRenderState` with a `GuiGraphicsExtractor`
  ([Fabric custom screens](https://docs.fabricmc.net/develop/rendering/gui/custom-screens)).
  `afterBackground` is exactly the hook for drawing our own panel behind a container's slots.
  Caveat from the [ScreenEvents javadoc](https://docproject.github.io/fabricmc_fabric/net/fabricmc/fabric/api/client/screen/v1/ScreenEvents.html):
  render may fire before init; non-button elements added this way are not ticked or drawn for you.
- **HUD** (`fabric-rendering-v1`, **checked**): `HudElementRegistry.replaceElement(id, old -> new)`,
  `removeElement`, `attachElementBefore/After`, with `VanillaHudElements` ids for `CHAT`,
  `PLAYER_LIST`, `SCOREBOARD`, `BOSS_BAR`, `HOTBAR`, `HEALTH_BAR`, `FOOD_BAR`, `EXPERIENCE_LEVEL`,
  `MOB_EFFECTS`, `TITLE_AND_SUBTITLE`, `OVERLAY_MESSAGE` (action bar), `HELD_ITEM_TOOLTIP`,
  `SUBTITLES` and more. This is the clean way to restyle chat, tab list, scoreboard and boss bar
  without mixins into `Gui`: wrap the vanilla element (keep its data, draw our card) or replace it.
  We already use `addLast` in `platform/ui/HudHost.java`.
- **Tooltips**: `ClientTooltipComponentCallback` **(checked)** adds custom tooltip components
  (icons, bars). Restyling the tooltip box itself is sprites (above) or a mixin.
- **Picture-in-picture**: `PictureInPictureRendererRegistry` **(checked)** for 3D things inside
  GUIs (player model, item previews), part of the two-phase "prepare then render" GUI pipeline
  since 1.21.6 ([NeoForge 1.21.6 primer](https://docs.neoforged.net/primer/docs/1.21.6),
  [Fabric 1.21.6 notes](https://fabricmc.net/2025/06/15/1216.html)). New render pipelines must be
  registered, not drawn ad hoc; text colours are ARGB since 1.21.6.

## 2. Who does it best, and how

| Project | Scope | How (from its page) | What to learn |
| --- | --- | --- | --- |
| [Better Menu UI](https://www.curseforge.com/minecraft/mc-mods/better-menu-ui) (Fabric, 1.21.8 to 26.3) | Title screen, themed buttons, backgrounds, loading screen | Mod-drawn; sliders, checkboxes and lists left vanilla "for now" | The common gap: buttons are easy, lists and sliders are where themes look half-done. |
| [Tweakbox](https://modrinth.com/mod/tweakbox) | Whole GUI with presets (Dark, Neon, Minimal, Ocean...) | Mod-drawn themes | Presets sell; ship one great theme first. |
| [BlxckoutFX](https://modrinth.com/mod/blxckoutfx) | Dark buttons and panels | Shaders | Shader route works but adds Iris/driver risk. |
| [Nebula UI](https://www.curseforge.com/minecraft/mc-mods/nebula-ui), [Dark Mode](https://www.curseforge.com/minecraft/mc-mods/dark-mode) | Re-theme every GUI, modded included | Recolouring at draw time | Recolouring catches modded screens a sprite pack misses, but cannot fix layout. |
| [Flat Dark GUI](https://www.curseforge.com/minecraft/texture-packs/flat-dark-gui), [Dark GUI Experience+](https://www.curseforge.com/minecraft/texture-packs/dark-gui-exp) | Packs: containers, buttons, widgets | Sprite replacement | Most of "clean and dark" is achievable with sprites alone. |
| [FancyMenu](https://www.curseforge.com/minecraft/mc-mods/fancymenu) | Any screen: layouts, backgrounds, animations, buttons | Layout editor per screen, can hide/move vanilla widgets and draw custom elements behind them ([Essential wiki on FancyMenu](https://essential.gg/wiki/fancymenu)) | Keep vanilla widgets (compatibility) and re-skin and re-position them, rather than rebuilding screens. |
| [Better Menu Buttons](https://www.curseforge.com/minecraft/mc-mods/better-menu-buttons) (26.2), [UI Control](https://modrinth.com/mod/ui-control), [Title Menu Fix](https://modrinth.com/mod/titlemenufix), old [Minimal Menu](https://modrinth.com/mod/minimalmenu) | Hide or move title/pause buttons (Realms, feedback, report, LAN, splash) | Widget visibility via screen hooks | "Less is more" is mostly removing buttons a SkyBlock player never uses. |
| [Blur+](https://www.curseforge.com/minecraft/mc-mods/blur-fabric) | Animated, coloured menu blur, also death screen | Extends vanilla's blur pass | A tinted blur behind every screen does most of the "futuristic glass" look. |
| [Legendary Tooltips](https://www.curseforge.com/minecraft/mc-mods/legendary-tooltips-fabric), [Obscure Tooltips](https://modrinth.com/mod/obscure-tooltips) | Framed, animated, glowing tooltips | Mod-drawn borders configurable by rarity/tag, packs can define borders in JSON; Obscure adds animation and glow | Rarity-tinted frames are a SkyBlock fit (rarity is the item's colour). Keep motion subtle. |
| [Chat Animation (Smooth Chat)](https://modrinth.com/project/DnNYdJsx), [Chat Impressive Animation](https://www.curseforge.com/minecraft/mc-mods/chat-impressive-animation), [Savaru's Chat](https://www.curseforge.com/minecraft/mc-mods/savarus-chat) | Chat open/close and message fade-in, heads, bubbles | Mixins into the chat component | Slide and fade on new lines is the single change players notice most in chat. |

(Studied from public pages and screenshots only; no code read.)

## 3. Risks

- **Sodium** replaces world/terrain rendering, not GUI drawing; GUI restyling via sprites and Fabric
  GUI hooks does not touch it. Its own options screen is its own UI (we leave it alone).
- **ImmediatelyFast** batches HUD and some screen draws; it has had bugs where mods that change
  scissor or draw on their own lost output (its `hud_batching` option, e.g.
  [issue #512](https://github.com/RaphiMC/ImmediatelyFast/issues/512) with Iris screens)
  ([project](https://github.com/RaphiMC/ImmediatelyFast)). Test with it on. Iris shader packs may
  also affect custom pipelines.
- **Other UI mods**: Mod Menu, FancyMenu, Better Menu UI, Essential and Fabric's own screen events
  all add or move title/pause buttons. Mixins that rebuild those screens collide; hooks that re-skin
  existing widgets coexist.
- **Resource packs**: SkyBlock players run Furfsky/Hypixel+ that retexture containers and GUIs.
  Our built-in pack must be optional and sit below them, and mod-drawn parts must not assume our
  sprites are the ones loaded.
- **Version churn**: 26.x renamed render to extract, GUI rendering became two-phase in 1.21.6, and
  sprite names move between versions. Every mixin into a vanilla screen is upkeep.
- **Readability**: Minecraft's bitmap font has fixed sizes; heavy blur or low-contrast purple on
  navy hurts legibility, especially at GUI scale 2. Respect vanilla's "reduce motion"-style
  accessibility and our own Appearance settings.
- **Hypixel**: purely visual changes are allowed (docs/research/hypixel-rules.md). Hiding or
  re-skinning items in a chest GUI is visual; clicking for the player is not, so no auto-click on
  re-skinned menus.

## Recommendations for Skyblock Ultimate

1. **Layer the overhaul**: (a) a built-in, toggleable resource pack (`registerBuiltinPack`) with
   purple-blue nine-slice sprites for buttons, sliders, text fields, tabs, scroll bars, tooltip
   background/frame, menu backgrounds and the `generic_54`/inventory backgrounds; (b) Fabric hooks
   for what sprites cannot do; (c) our own screens only where we own the content.
2. **Re-skin, do not rebuild, vanilla screens.** Keep vanilla widgets (so Mod Menu and other mods
   still work) and change their look through sprites and their position/visibility through
   `ScreenEvents.AFTER_INIT` + `Screens.getButtons`. No screen-replacement mixins for title, pause
   or options.
3. **Less is more on title and pause**: hide Realms, feedback, bug report, player reporting, LAN
   and the splash text by default (each a setting); one centred column of short buttons, logo above,
   a tinted blur or slow gradient behind.
4. **One tinted blur everywhere** instead of dirt/dark-overlay backgrounds: vanilla's menu blur plus
   a translucent navy-violet wash in `afterBackground`, with a "reduce motion"/"no blur" switch.
5. **HUD restyle through `HudElementRegistry.replaceElement`** for chat, tab list, scoreboard, boss
   bar and action bar: keep vanilla's data, draw it inside `api.ui` cards (same tokens as our
   widgets), fade-in for new chat lines. Remove our mixin need where this covers it.
6. **Tooltips**: ship `tooltip/background` + `tooltip/frame` sprites (dark glass, 1 px violet rim)
   in the pack, and tint the rim by SkyBlock rarity in a small optional hook; no particles, at most a
   short fade.
7. **SkyBlock chest menus**: draw our own panel in `afterBackground` over the `generic_54`
   background, dim or hide filler glass panes, keep slot positions and clicks untouched (visual only,
   Hypixel-safe).
8. **Compatibility matrix in CI/manual test**: Sodium, ImmediatelyFast (batching on), Iris, Mod Menu,
   FancyMenu, plus Furfsky Reborn and Hypixel+ packs above ours; screenshot each restyled screen at
   GUI scale 2, 3 and 4 (the client game test already screenshots).
9. **Every hook optional with a fallback** (house rule): if a hook fails, the screen stays vanilla,
   never broken; `/sbu status` lists which restyles are active.
10. **Bitmap-font-first design**: sizes on whole GUI pixels, high contrast text (no purple text on
    purple), accent used for titles and focus only, so the theme reads well at scale 2.
