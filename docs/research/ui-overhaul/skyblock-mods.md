# How SkyBlock mods restyle chest menus and inventories

Research for the UI overhaul (December 2026). Question: how do SkyBlock mods change the look of
Hypixel's chest-GUI menus, which approach works, and what Hypixel allows. Ideas only; no code was
read or copied. Our deeper notes on three of these mods are in [docs/mods/](../../mods/).

## The three approaches in use

| Approach | Who | How it looks | Cost and risk |
| --- | --- | --- | --- |
| **1. Retexture** (resource pack, matched by menu title) | Firmament screen layouts, Catharsis packs (Eureka, Hypixel+), Skyblock Dark UI, Dark Mode SkyBlock | New background texture, filler glass panes made "seamless", slots can be moved | Cheap at runtime; static art; one file per menu; breaks when Hypixel renames a menu |
| **2. Overlay** on the vanilla container screen | Skyblocker (rarity backgrounds, slot text, Ctrl+F search), SkyHanni (grey-out of items that do not belong, slot highlights) | Vanilla layout kept; colour and text drawn under or over slots | Safest and most compatible; limited by vanilla's 18 px grid and textures |
| **3. Replace** the screen with an own one, backed by the real slots | Skyblocker (auction browser, storage overlay, party finder), NEU storage GUI and profile viewer, SkyHUD (storage, loadouts, wardrobe), SkyCubed (wardrobe on a player model) | Fully custom layout, search, grids | Expensive per menu; must map every click to the real slot; needs an "open original" escape |

### 1. Retexture

- **Firmament** reads JSON "screen layouts" from a resource pack: matched on the menu title (string
  matcher) and optionally the screen type; it can swap the background texture (also larger than
  vanilla), move any slot by index (or push it off screen), move or rename the title texts and move
  widgets like the anvil name field. A second override set retextures items inside a menu, filtered
  per screen by title. ([texture pack format](https://git.nea.moe/github/Firmament.git/plain/web/src/pages/docs/_texture-pack-format.md?h=master))
- **Catharsis** is the 26.x successor for SkyBlock item retextures; packs built on it (e.g.
  [Eureka](https://modrinth.com/mod/eureka-pack)) offer GUI themes, a "seamless filler" that turns
  the black glass panes of menus into one flat surface, and a high-contrast GUI.
  [Catharsis](https://modrinth.com/mod/catharsis), [Hypixel+](https://modrinth.com/resourcepack/hypixel-plus)
  (needs Catharsis on new versions).
- **Dark packs** ([Skyblock Dark UI](https://modrinth.com/resourcepack/skyblock-dark-ui),
  [Dark Mode SkyBlock](https://modrinth.com/resourcepack/dark-mode-skyblock)) recolour every GUI
  texture dark, including other mods' GUIs. Popular, which shows demand for a dark, calm menu look.
- Lesson: the **filler glass panes are the single biggest source of visual noise** in SkyBlock
  menus; the best-liked packs remove them visually first.

### 2. Overlay

- **Skyblocker**: rarity background per item (circle or square), about 28 slot-text adders (pet
  level, minion tier, enchant level...), drill fuel in the durability bar, Ctrl+F inventory search,
  shift-hover backpack preview, equipment beside the inventory, quick-nav tabs on top of the menu.
  ([Modrinth](https://modrinth.com/mod/skyblocker-liap); our notes: [Skyblocker.md](../../mods/Skyblocker.md) 4.11)
- **SkyHanni**: greys out items that should not be moved in the current menu (sell NPC, bazaar,
  salvage...) with a configurable opacity and outlines the ones that qualify; slot highlight
  colours; replaced item icons in custom menus. ([SkyHanni.md](../../mods/SkyHanni.md) 4.10,
  [feature list](https://git.nea.moe/github/SkyHanni.git/tree/FEATURES.md))
- Weak point seen in screenshots of both: full-saturation rarity squares on every slot plus slot
  text plus highlights make the grid loud. Every layer is a separate option with its own colour.

### 3. Replace

- **Skyblocker** builds custom screens for the auction house and storage; the storage overlay shows
  all ender chest pages and backpacks in one scrollable view, cached between visits.
- **NEU** (1.8.9, repo archived Feb 2026) pioneered the custom storage GUI and the profile viewer
  (`/pv`). ([NEU](https://github.com/NotEnoughUpdates/NotEnoughUpdates))
- **SkyHUD** replaces storage, loadouts and wardrobe with searchable, compact five-column grids;
  it keeps "normal clicks, tooltips, carried stacks, and shift-click behavior", opens unseen pages
  only through Hypixel's own commands, and has an Edit button to open the original menu.
  ([SkyHUD](https://modrinth.com/mod/skyblockhud))
- **SkyCubed** is the closest to a full visual overhaul: RPG-style HUD, compact tab list, wardrobe
  on a player model, equipment beside the player, toast notifications; aims for SkyBlock to look
  "like its own game". ([SkyCubed](https://modrinth.com/mod/skycubed))
- Firmament lists a storage overview but not yet a fully interactive one
  ([Firmament](https://modrinth.com/mod/firmament)).
- Odin's "custom terminal GUI" (dungeon terminals) replaces one specific menu with a clean grid;
  it is solver territory, so we stay away from it ([Odin](https://modrinth.com/mod/odin)).

## What Hypixel allows (summary of [hypixel-rules.md](../hypixel-rules.md))

- Aesthetics and client performance are allowed categories; retexturing and restyling menus is
  aesthetic. Resource packs that only change looks are fine; x-ray style packs are not.
- Not allowed: **automatically interacting with inventories or menus**, cancelling vanilla
  interactions, showing information the player would not normally have.
- For a replaced screen this means: **one player click = one real slot click**, no queued or batched
  clicks, no auto-paging through storage (SkyHUD opens pages only on a click, via Hypixel's own
  commands). Greying out or dimming is fine; hiding a confirm or cancel button is risky.
- Blocking drops or salvage of chosen items is explicitly still fine (2021 admin edit).

## Recommendations for Skyblock Ultimate

1. **Overlay first, replace rarely.** Restyle every container screen in code (approach 2, drawn by
   us instead of vanilla's texture): same slot positions, so muscle memory, other mods and Sodium
   keep working. Build full replacement screens only where layout is truly the problem: storage,
   wardrobe/loadouts, auction and bazaar search. Each has an "original menu" toggle.
2. **Kill the filler.** Detect filler panes (stained glass with a blank name) and draw nothing for
   them: the menu becomes one flat card with only the real buttons on it. This is the biggest
   single cleanliness win and no SkyBlock mod does it in code today (only packs).
3. **One container look for every menu:** a rounded surface card in the purple-blue theme, subtle
   slot wells (1 px darker inset, no bevel), title in the accent colour, the player inventory as a
   second, quieter card. No per-menu art and no title-matched texture files to maintain.
4. **Rarity, quietly.** Not full squares: a thin 2 px bar along the slot bottom or a soft
   low-alpha glow, in Hypixel's rarity hues slightly desaturated to sit with the theme. One style,
   on by default; Skyblocker's loud squares are the thing to beat.
5. **Budget the layers per slot:** at most one colour mark (rarity or state), one short slot text,
   one hover highlight. Search (Ctrl+F) and "does not belong here" both **dim** non-matching slots
   to ~35 % instead of adding outlines or colours.
6. **Replaced screens follow the click rule strictly:** every click maps 1:1 to the real slot,
   carried stack, shift-click and tooltips behave as vanilla, unseen pages load only when the
   player clicks; nothing auto-pages or auto-clicks.
7. **Per-menu layout data in the data repo**, keyed by our pattern catalogue's menu types (idea
   from Firmament's screen layouts, our own format): which slots are filler, which are navigation
   (back, close, next page) to render as small icon buttons, which to group. Fixable without a
   release when Hypixel renames a menu.
8. **Tooltips** get the same card style (surface, accent title, rarity as a small chip, lore lines
   kept but with spacing); keep the lore text itself unchanged so nothing is hidden.
9. **Respect resource packs:** a setting "use pack textures for menus" so players with Dark UI or
   Eureka are not fought; our restyle off means vanilla rendering plus our overlays.
10. **Performance:** compute slot decorations once per menu update (on "fully opened" and each
    slot change), cache the draw list, no per-frame lore parsing. List in
    [better-than.md](../../better-than.md) what is still behind Skyblocker (slot-text count) and
    SkyHUD/NEU (storage views) until those ship.
