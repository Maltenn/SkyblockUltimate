# Cosmetics, resource-pack visuals and visual polish

Research for Skyblock Ultimate (Java 25, Fabric, Minecraft 26.3). Written 2026-12-14.
Ideas and techniques only; no code or assets copied. Statements marked **[unverified]** come from
background knowledge that I could not re-check against a primary source in this session (the
session's web-fetch budget ran out, and GitHub API access to most repositories was blocked).

---

## Summary

- **Item textures are a solved, crowded space, and the winner is Catharsis.** The two biggest
  SkyBlock packs, FurfSky Reborn and Hypixel Plus, now both *require* the Catharsis mod (MIT,
  Fabric, MC 26.3 supported, updated in late November 2026). Firmament has its own older format
  (`firmskyblock` namespace). Skyblocker already ships Catharsis compatibility. Pack makers will not
  adopt a third format. **We should not invent one.** We should be a good neighbour to Catharsis
  (its inter-mod entrypoints) and keep our own needs (per-user overrides, slot decorations) separate.
- **Cosmetics are expensive, risky and not core.** Every working cosmetic system (Essential,
  Lunar, LabyMod, Cosmetica, MinecraftCapes, Wynntils, SBO's Customizer) needs a server, an
  account link, upload moderation and a per-player lookup that leaks "who is near whom" to that
  server. For a free open-source SkyBlock mod the minimal safe design is: **no uploads, no
  per-player lookups, a small curated manifest in the data repository** (contributor badges or
  capes keyed by UUID, reviewed by pull request), downloaded whole and matched locally.
- **Visual polish must go through the renderer APIs of 26.x**, register its pipelines with Iris,
  and leave chunk rendering to Sodium. Fullbright is explicitly allowed by Hypixel. Seeing through
  blocks, minimaps with entity data, and resource content that changes block properties are not.
- **Foundation work now**: one SkyBlock item identity service, one item-appearance pipeline with
  ordered providers, a content-addressed asset cache, a shared Bedrock-geometry model loader, a
  player-attachment render hook, a render-pipeline registry that knows about Iris, and an outline
  API that is "visible only" unless a feature is rated `grey`.

---

## Cosmetics systems

### How the known systems work

| System | Model / asset format | Who-has-what lookup | Notes |
| --- | --- | --- | --- |
| **OptiFine capes** | One PNG per player | Fetched by **player name** from OptiFine's cape server **[unverified: exact URL pattern]** | Simplest possible design. Name-keyed, so it breaks on renames. Other mods (Cosmetica, "Capes" mods) read the same server. |
| **MinecraftCapes** (LGPL-2.1-only, updated Dec 2026, supports 26.3/26.4) | Cape PNG (also animated), ears | Per-player HTTP lookup: `api.minecraftcapes.net/profile/{uuid}` (README) | Account ownership proven through Microsoft OAuth, never a password. No server plugin needed; only mod users see capes. |
| **Cosmetica** (Apache-2.0, updated Nov 2026, 26.3) | Capes up to 2048x1024, animated capes, hats, shoulder buddies, back blings, shoes, a second name-tag line ("lore") | Per-player lookup against Cosmetica's API; it also aggregates OptiFine, LabyMod, MinecraftCapes, SkinMC and others with a user-set priority list | Users upload their own cosmetics, so the service needs moderation. Login without a password (Minecraft session token). The Java API library was archived in June 2024 but the mod is still maintained. |
| **Wynntils** (LGPL-3.0, Wynncraft) | Capes and elytra textures, animated by cycling frames | Per-player lookup against their own "Athena" backend, fired when a player appears | Good hygiene worth learning from: in-flight set so a player is fetched once, negative cache for users without an account, per-user failure count, global error back-off for 5 minutes, and **only real players are looked up** (server NPCs use a non-version-4 UUID). |
| **SBO Customizer** (SkyBlock) | Name colour/gradient, logo glyph, team tags, player model size | List from SBO's backend `/badges`, for supporters and staff | Already in our [docs/mods/SBO.md](../docs/mods/SBO.md). Shows that SkyBlock players value badges in chat, tab list and above heads more than 3D models. Has a `sbo.lite` switch that drops all cosmetic mixins. |
| **SkyHanni** | Contributor tags; "cosmetics" that are just a following line and arrow trail | Contributor list from its data repo | Cheapest form: data, not assets. |
| **Essential** (source-available, not open source; licence forbids derivative works) | Bedrock-style geometry and animations authored in Blockbench, plus emotes **[unverified: internal format details]** | Over Essential's own persistent connection; only Essential users see each other's cosmetics **[unverified]** | Commercial (paid cosmetics). Publishes reproducible builds and checksums, a good trust practice. |
| **Lunar, Feather, LabyMod** | Proprietary; Blockbench/Bedrock-style models, capes, emotes, pets **[unverified]** | Over each client's own session connection; visible only to users of the same client **[unverified]** | Closed source, paid cosmetics. Not a source of reusable ideas beyond "cosmetics are client-to-client and invisible to vanilla players". |

### Common building blocks

- **Model format.** The de facto standard is **Bedrock entity geometry (`.geo.json`) made in
  Blockbench**: bones, cubes, pivots, box UVs. Catharsis already loads it for 3D armor and entity
  overrides, with documented limits (animations, Molang, locators, per-face UVs, `poly_mesh` and
  texture meshes are ignored or unsupported; bones must use vanilla body-part names to attach).
  **GeckoLib** (MIT, supports 26.3/26.4, updated Dec 2026) is the common keyframe-animation
  library; it is a heavy dependency for a feature we do not need yet.
- **Storage and delivery.** Assets live on a CDN; a manifest maps cosmetic ids to asset URLs and
  hashes; the client caches by hash and only downloads a cosmetic when a player wearing it is
  actually rendered (lazy). Animated capes are a vertical strip of frames, cycled on a timer.
- **Lookup.** Three patterns, from worst to best privacy:
  1. *Per-player lookup by UUID or name* (OptiFine, MinecraftCapes, Cosmetica, Wynntils). Every
     player you see is reported to the cosmetics server, together with your IP. That is a location
     log of who meets whom.
  2. *Batched lookup* of all visible UUIDs every few seconds. Fewer requests, same leak.
  3. *Whole manifest downloaded and matched locally*. No leak at all. Works while the list is
     small (thousands of entries fit in a few hundred KB; a Bloom filter or a hash-prefix bucket
     scheme scales it further). This is the pattern that fits our architecture (§7.2 data repo,
     §10.8 privacy).
- **Rendering on other players.** Done as an extra render layer on the player model: extract the
  state once per frame (26.x uses an extraction then submit model), reuse baked meshes, put cosmetic
  textures in one atlas or a few dynamic textures, skip players beyond a distance, and respect the
  player's own visibility: **never draw a cosmetic on an invisible player**, because that would
  reveal an invisible entity (Hypixel rule, see below). Also skip spectators and Hypixel NPCs.
- **Abuse and moderation.** Any upload path needs image moderation (slurs, sexual content, impersonation
  of staff or of Hypixel ranks), takedown tooling, reports and a legal contact. Name-tag text
  (Cosmetica "lore", SBO tags) is the worst case: free text shown to strangers. Rank-like badges
  can be used to impersonate Hypixel staff or YouTubers in scams. A free mod run by two people
  cannot staff this.

### Should we do cosmetics at all?

Not as a product. Recommended minimal design, if any:

1. **Phase 0 (foundation):** only the *render hooks* (player attachment layer, name-tag/tab/chat
   decoration slots) so features can use them, e.g. "highlight party members" or "mark player".
2. **Phase 1 (optional):** a **contributor badge list** in the data repository: UUID → badge id,
   badge ids → a small icon from a reviewed, bundled set. Changes go through pull request review,
   which *is* the moderation. Downloaded whole with the rest of the data, matched locally, off for
   anyone who disables it. No free text, no uploads, no capes.
3. **Phase 2 (only if wanted):** capes or simple Bedrock-geometry attachments from the same
   reviewed repo, assets stored by SHA-256 and downloaded lazily when a wearer is in view.
4. **Third-party cape providers** (MinecraftCapes, OptiFine): leave to dedicated mods. If ever
   added, off by default and listed in the privacy screen, because they leak every nearby UUID.

---

## SkyBlock textures and packs

### Formats in use (December 2026)

- **Catharsis** (meowdding, MIT, Fabric, Kotlin; supports 26.3, 26.2, 26.1.x and 1.21.6-1.21.11).
  Required by **FurfSky Reborn** and **Hypixel Plus**. How it targets items:
  - Client item definitions in a `skyblock` namespace, one file per SkyBlock ID
    (`skyblock:items/<id>.json`, `:` in ids replaced by `.`), using the normal vanilla
    item-definition format (`minecraft:model` and friends) so pack makers reuse vanilla knowledge.
  - **Sub-ids** for items whose meaning is in their data: `attributes/`, `enchantments/`,
    `pets/` (pet type), `potions/`, `runes/`.
  - **Derived ids** for menu items without a SkyBlock ID that represent a real item (packs can opt
    out in `pack.mcmeta`).
  - Extra item-model properties registered into vanilla's system: `catharsis:data_type` (values
    from item data), `catharsis:item_model`, `catharsis:skyblock_island`, `catharsis:skyblock_area`;
    plus select, range and conditional properties.
  - 3D armor from Bedrock geometry, hiding body or armor parts, block replacement per island and
    per area, entity overrides, GUI definitions and slot modifiers, text replacements, tooltip
    backgrounds, a pack config screen so users pick which textures to enable, and layering between
    several Catharsis packs.
  - **Inter-mod communication** through three Fabric entrypoints: give a stack a Catharsis id,
    disable Catharsis for a stack, and ask whether a named GUI element is hidden by the active pack.
- **Firmament** (GPL-3.0-or-later, Kotlin). The older and very complete format: models at
  `firmskyblock:<skyblock id>` (id lower-cased, illegal characters escaped), automatic conversion
  from pre-1.21.4 `overrides` to client item definitions, its own predicates (display name, lore,
  item type, skull texture, extra attributes, components, pet data, logic operators, string and
  number matchers, an NBT "prism"), placed-skull retextures by texture hash, armor retexture by
  SkyBlock id with tint layers, screen layout replacement, text replacement, global overrides
  filtered per screen for performance, and block model replacement that works with vanilla,
  Indigo and Sodium with "gentle" chunk reloads.
- **Skyblocker** (LGPL-3.0): per-user customisation rather than pack format: custom names, armor
  dye colours and animated dyes, trims, helmet head textures, custom item models, glint toggles,
  rarity backgrounds; a bundled recoloured dungeon-items resource pack; Catharsis compatibility
  (from our [Skyblocker.md](../docs/mods/Skyblocker.md)).
- **CIT Resewn** (OptiFine CIT format): last release about two years ago, newest MC 1.21.1. Dead
  for 26.x. NBT-matching `.properties` files are the legacy way; modern packs moved to item
  definitions plus a SkyBlock-aware mod.
- **Polytone** (GPL-3.0+, supports 26.3): colormaps, lightmaps, particles, sounds, GUI slot moves.
  Generic, not SkyBlock-aware.
- **Entity Model Features / Entity Texture Features** (EMF is LGPL-3.0-only, 26.3/26.4): OptiFine
  CEM and random/conditional entity textures. Useful for mob retextures; not SkyBlock-aware.

### Other texture topics

- **Animated textures:** vanilla `.png.mcmeta` animation works for item and armor textures; mods
  add time-based tint (Skyblocker's animated dyes) and animated head textures.
- **Glint:** vanilla has the `enchantment_glint_override` component and a global glint texture;
  per-item or per-rarity glint colour needs a custom render type. Must work under Iris.
- **Rarity backgrounds and slot decorations:** drawn behind or over slots in menus; our §8.4 already
  makes these "slot decorations" described by features and drawn by `platform`.
- **Skull/head textures:** SkyBlock uses player heads with texture hashes for many items; both
  Firmament (placed skulls by hash) and Catharsis handle them. Our item identity service must expose
  the head texture hash.

### How to get pack makers to adopt our support

They already adopted Catharsis. The way to be useful is:

1. **Do not break Catharsis.** Our own fake or decorated stacks (recipe viewer items, custom menus,
   storage overlays) must call Catharsis's "set id" entrypoint so packs texture them correctly,
   and the "disable" entrypoint for items that are not real (buttons, placeholders). Respect "GUI
   element hidden" for anything we draw over menus. All three are optional Fabric entrypoints; we
   do not need Kotlin on our classpath to provide them.
2. **Use the same id scheme.** Our SkyBlock ID and sub-id rules (pets, enchant books, runes,
   potions, attributes) should produce the same strings Catharsis uses, so a pack author's
   "hand id" debug command and ours agree.
3. **Expose values, not formats.** Where packs want game state (island, area, slayer phase), the
   right contribution is our §8.1 Values, offered to Catharsis or to vanilla's item-model property
   registry, not a new file format.
4. **Per-user overrides** (rename, recolour, swap a model for one item) are a different feature
   from packs. Keep them in our settings and apply them *after* pack resolution.

---

## Visual polish

- **26.x renderer.** Rendering is split into extraction (collect state) and submit phases;
  Skyblocker draws through `LevelExtractionEvents` with instanced boxes, SBO through
  `LevelRenderEvents.COLLECT_SUBMITS` with its own pipelines and an order-independent-transparency
  variant for 26.3's improved transparency (our mod docs). Anything we draw must use these hooks,
  not legacy immediate-mode helpers.
- **Iris (26.3/26.4 supported).** Shader packs replace the pipeline; custom render pipelines must be
  registered with Iris's API when it is present (both SBO and SkyHanni ship Iris compat), otherwise
  lines and boxes vanish or render black under shaders.
- **Sodium** (Polyform Shield licence, 26.3/26.4). Do not mixin into chunk meshing. Block
  retextures must go through the model layer (Firmament explicitly supports vanilla, Indigo and
  Sodium); prefer Fabric's model APIs.
- **Blur and post effects.** Vanilla has menu background blur and post-effect chains; Skyblocker
  ships a box-blur shader for its map. One shared post-effect registry beats each feature loading
  its own.
- **Outlines.** The vanilla glowing outline draws through walls; using it on hidden mobs is "seeing
  through what the game hides". Provide a visible-only outline (depth-tested) as the default.
- **Dynamic lights.** LambDynamicLights (26.3/26.4) is data-driven: resource packs place item light
  files at `assets/<ns>/dynamiclights/item/` with a vanilla **item predicate** in `match` and a
  luminance 0-15. Since vanilla item predicates can test components, SkyBlock items could in
  principle be matched by their custom data **[unverified: whether a custom-data predicate is
  practical there]**. We should not reimplement dynamic lights; we could ship an optional light
  file set for SkyBlock items (torches, lanterns, glowing weapons).
- **Zoom, fullbright, particle tweaks, item pickup animation, smooth HUD animations.** Zoom has
  good dedicated mods; fullbright is explicitly allowed; particle hiding and HUD animation are pure
  aesthetics. Our place is: per-island particle filters as Rules/Actions, and animation easing in
  the HUD system (one animation clock, interpolated per frame, logic per tick).

---

## Hypixel notes

Source: Hypixel support article "Allowed Modifications" (last updated 3 February 2023, checked
2026-12-13), plus the 2021 disallowed-modifications post already summarised in our architecture §10.

- **Aesthetic** mods are allowed: "change only the look and feel", including "standard shader
  modifications or even resource packs", but these "must not change the properties of blocks" or
  "change the player's perspective". Consequences: X-ray packs (transparent stone, ore outlines)
  are out; **our or Catharsis-style block replacement must not let a pack make opaque blocks
  see-through** (worth a guard). Zoom arguably "changes the player's perspective": treat as `grey`
  (my reading, not a Hypixel statement).
- **Cosmetic HUD** is allowed only "without adding extra information which would normally be
  unavailable"; minimaps are excluded, and "player health/armor indicators, player distance/range"
  are named as not allowed.
- **Brightness and gamma** changes are explicitly allowed ("see in darker areas"): fullbright is `safe`.
- Anything not clearly in an allowed category "should be assumed to be disallowed". ESP through
  walls, tracers to hidden mobs and showing invisible entities are not named but fall under
  "significant advantage" and the 2021 post's "seeing through or around" rule. Cosmetics on
  invisible players would reveal them, so must be suppressed.
- Capes and cosmetics are not named; client-side-only cosmetics are widely used on Hypixel
  **[unverified: no Hypixel statement found]**.

---

## Recommendations for our foundation

1. **One SkyBlock item identity service** in `domain` (`ItemView.skyblockId`, plus sub-id for
   pets, enchanted books, runes, potions, attributes, plus head texture hash), memoised per stack.
   Match Catharsis's id strings and expose a debug command that prints them.
2. **Catharsis interop module** in `platform` (optional, soft dependency): provide its three
   IMC entrypoints; every fake or decorative stack we create is tagged with an id or marked
   "disabled". Same pattern for Firmament's namespace if cheap. Never ship a competing pack format.
3. **Item appearance pipeline** with ordered providers: vanilla/Hypixel → resource packs (via
   Catharsis or vanilla) → user overrides (rename, dye, model swap, glint) → slot decorations
   (rarity background, overlays). One hook in `platform`, results cached per stack identity and
   invalidated on resource reload. Features never touch item rendering directly.
4. **Register our Values as item-model properties** (island, area, held-item state) only if a pack
   author asks; keep the registry ready so it is a small addition.
5. **Content-addressed asset cache** in `core`, separate from settings and persistent data:
   ```
   <gameDir>/skyblockultimate/cache/
     data/<schema>/<commit>/...          data repository snapshot (§7.2)
     assets/sha256/<2 hex>/<hash>.<ext>  images, models; verified on read
     assets/index.json                   url -> hash, etag, size, last used
   ```
   Rules: every asset is referenced by hash from a manifest; verify hash before use; cap image
   dimensions and file size; LRU eviction with a total size cap; downloads only from hosts listed in
   the privacy screen; offline fallback to bundled assets.
6. **Dynamic texture registry** in `platform`: load PNGs from the cache into GPU textures with
   reference counting and unload when unused (needed by heads, capes, map, custom icons).
7. **One Bedrock-geometry model loader** (`.geo.json`, box UVs, named bones, no animation at first)
   in `platform`, shared by player attachments, custom armor and world models. Add animation only
   when a feature needs it; prefer our own small keyframe player over GeckoLib.
8. **Player attachment render hook**: `api` lets a feature say "attach model/texture X to bone Y
   of player Z" or "add badge to name tag / tab / chat line"; `platform` renders it in the player
   render layer, batched, distance-culled, and **suppressed for invisible players, spectators and
   NPCs** (non-version-4 UUIDs).
9. **Cosmetic manifest schema** (reserved now, used later) in the data repo: UUID → badge or
   cosmetic ids; cosmetic id → asset hashes and type. Downloaded whole, matched locally, no
   per-player network request, covered by the kill switch and a privacy switch.
10. **Render pipeline registry** in `platform`: every custom pipeline (lines, boxes, chroma, blur,
    glint) is declared once and registered with Iris when present; shared post-effect registry;
    an OIT-aware translucent path for 26.3.
11. **Outline and highlight API** with `visibleOnly = true` by default; through-wall drawing is a
    separate capability that only `grey`-rated features may request (architecture §10.4).
12. **Pack safety guard**: when we apply block or entity replacements, refuse ones that turn an
    opaque full block into a transparent or air model (anti X-ray), and log it.
13. **Rules hooks for polish**: particle filters, sound mutes and HUD animation are Actions and
    Values in the §8.1 spine, not one-off features.

---

## Sources

- Catharsis: Modrinth <https://modrinth.com/mod/catharsis>, README
  <https://raw.githubusercontent.com/meowdding/catharsis/main/README.md>, site
  <https://catharsis-mc.pages.dev/>, wiki <https://catharsis.meowdd.ing/>, SkyBlock textures
  <https://catharsis.meowdd.ing/getting_started/skyblock_textures.html>, IMC
  <https://catharsis.meowdd.ing/mod_compatibility/imc.html>, Bedrock geometry
  <https://catharsis.meowdd.ing/models_visuals/bedrock_geometry.html>
- FurfSky Reborn: <https://modrinth.com/resourcepack/furfsky-reborn>, <https://github.com/furfsky/reborn>
- Hypixel Plus: <https://modrinth.com/resourcepack/hypixel-plus>
- Firmament texture pack format:
  <https://raw.githubusercontent.com/FirmamentMC/Firmament/master/web/developers/texture-packs.md>,
  <https://raw.githubusercontent.com/FirmamentMC/Firmament/master/web/developers/texture-packs/items.md>,
  <https://firmament.nea.moe/docs/texture-pack-format>
- Our own notes: `docs/mods/Skyblocker.md`, `docs/mods/SBO.md`, `docs/mods/SkyHanni.md`
- CIT Resewn: <https://modrinth.com/mod/cit-resewn>
- Polytone: <https://modrinth.com/mod/polytone>
- Entity Model Features: <https://modrinth.com/mod/entity-model-features>
- MinecraftCapes: <https://modrinth.com/mod/minecraftcapes>,
  <https://raw.githubusercontent.com/MinecraftCapes/minecraftcapes-mod/master/README.md>
- Cosmetica: <https://modrinth.com/mod/cosmetica>, Java API (archived)
  <https://gh.r-mj.com/Cosmetica-cc/CosmeticaDotJava>
- Wynntils cosmetics (studied for technique only):
  <https://github.com/Wynntils/Wynntils> (`services/cosmetics/CosmeticsService.java`,
  `models/players/PlayerModel.java`)
- Essential: <https://github.com/EssentialGG/Essential> (README and source-available licence)
- OptiFine capes: <https://optifine.readthedocs.io/capes.html> (not fetched; budget exhausted)
- GeckoLib: <https://modrinth.com/mod/geckolib>
- LambDynamicLights: <https://modrinth.com/mod/lambdynamiclights>,
  <https://lambdaurora.dev/projects/lambdynamiclights/docs/v4>,
  <https://lambdaurora.dev/projects/lambdynamiclights/docs/v4/item.html>
- Iris: <https://modrinth.com/mod/iris>; Sodium: <https://modrinth.com/mod/sodium>
- Hypixel "Allowed Modifications": <https://support.hypixel.net/hc/en-us/articles/6472550754962/>
- Blockbench formats: <https://www.blockbench.net/wiki/blockbench/formats>
