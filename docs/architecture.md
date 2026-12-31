# Architecture: the foundation of Skyblock Ultimate

Written 2026-12-14. Status: **proposed foundation design, no code yet.** This is the reviewed and
hardened version of the first design sketch ("tiny core, everything a module"). It is the rulebook
every later task follows. Change it only together with an entry in [decisions.md](decisions.md).

Background reading: [comparison.md](comparison.md) and the three studies in [mods/](mods/).

Goal (Marc): a mod far larger than SkyHanni, Skyblocker and SBO together, with near-endless
customization, where the foundation is built first and never needs reworking.

---

## 1. Review of the first sketch: what holds and what had to change

The sketch had seven ideas. All seven point the right way. Each had a weak spot that would have
forced a rework later, and five topics were missing entirely.

| Sketch idea | Verdict | Weak spot | Fix in this document |
| --- | --- | --- | --- |
| Tiny core, everything a module | Keep | "Loading, events, settings, data and rendering" is not tiny, and "module" was used for two different things | Four layers with a one-way dependency rule (§2). **Feature** = what the user toggles, **module** = a build unit holding many features (§3) |
| Modules never talk to each other | Change | Not realistic: a profit tracker needs prices, a slayer HUD needs mob detection. A flat ban ends in copy-paste or back doors | Modules may depend on another module's **exported API** (services, events, values), declared and acyclic, checked by the build. Never on its internals (§3.3) |
| Stable, versioned internal API | Change the timing | An API frozen before any feature has used it will be wrong, and then stability becomes the thing that blocks us | Maturity levels. Everything starts `@Experimental`, is proven by probe features, then promoted to `@Stable` with semantic versioning (§4) |
| Data-driven, even simple features in JSON | Keep, with a hard boundary | Pushing logic into JSON grows a bad programming language inside the data files. Remote data is also an attack and breakage surface | Three tiers: data, declarative content with fixed schemas, and logic in Java. Strict limits on what remote data may do (§7) |
| Shared game-state layer | Keep, split in two | One layer that parses everything becomes the next 1,000-line god class and runs parsers nobody needs | Raw **capture** (platform) and typed **domain state** (split per domain, demand-driven, recordable and replayable) (§5) |
| Customization as a first-class system; scripting later | Strengthen | Settings, HUD editor, rule builder and scripting were listed as four separate systems. Built separately they never fit together | One **customization spine**: Values, Triggers, Actions. HUD widgets, rules, packs and any later scripting are front-ends over the same three registries (§8) |
| Add-on jars from day one | Change the timing | A public add-on promise on day one freezes an unproven API and makes us answerable for strangers' code, including macros and malware | Be add-on **shaped** from day one (our own features use only the public API). Open it to outside jars only after the API is `@Stable` (§9) |
| Guardrails | Keep, make them mechanical | "Budgets" and "strict layout" are wishes unless a tool enforces them | Build-enforced boundaries, built-in profiler, circuit breaker, CI checks (§12, §13) |

Missing from the sketch and added here:

1. **Minecraft version churn.** Hypixel SkyBlock is reported to accept only the two most recent
   major Minecraft versions (announced January 2026, enforced since February 2026; verify before
   relying on it). With several Minecraft drops a year, a forced port is routine, not rare. This is
   the single biggest long-term cost and it shapes the layering (§2, §11).
2. **Threading model** (§6).
3. **Hypixel rules as an architectural constraint**, not a per-feature afterthought (§10).
4. **Feature lifecycle and resource ownership**, the thing all three reference mods lack (§3.2).
5. **A way to prove the foundation before calling it finished** (§14).

One point of honest push-back on "foundation before features": a foundation that no feature has
ever used cannot be known to be right. The answer is not to start features early. It is to make
four small **probe features** part of the foundation's acceptance test (§14). They exist to break
the API while breaking it is still free.

---

## 2. Layers and the dependency rule

```
features/*     garden, dungeons, slayer, mining, ...      (hundreds of features)
    |  uses only
    v
api            public interfaces, events, value types     (pure Java, no Minecraft)
    ^  implemented by
    |
domain/*       Skyblock state: location, profile, items, mobs, prices, menus
core           kernel: registry, lifecycle, event bus, config, storage, scheduler, data repo
platform       the ONLY code that touches Minecraft, Fabric, mixins, packets, rendering backend
```

Rules, all enforced by the build (separate Gradle projects with separate compile classpaths, plus
architecture tests):

1. **Dependencies point one way.** Features depend on `api`. Nothing depends on a feature.
   `domain` and `core` depend on `api`. `platform` implements the `api` ports that need Minecraft.
2. **Only `platform` may import `net.minecraft.*`, Fabric API or Mixin.** Feature, domain and core
   projects do not even have Minecraft on their compile classpath, so the rule cannot be broken by
   accident. A feature that needs something new from the game gets a new, small `api` interface
   with its implementation in `platform`.
3. **`api` owns its own types** for the things features touch all day: text with styles, item view,
   mob/entity view, positions and boxes, menu and slot view, draw commands, key input.
4. **No global singletons, no static state.** Every service is an interface handed to the feature
   through its context (constructor injection, wired by generated code, no DI framework).

Why pay for rule 2: it makes a Minecraft port a job inside one project instead of a hunt through
thousands of files, it allows two Minecraft versions side by side as two `platform` builds, and it
lets every feature and parser run in plain unit tests without starting the game. Cost: the first
months are slower, and the `api` types must be designed with care. This is the decision that most
protects the "never rework" goal, so it is worth the cost at our planned scale. The full
comparison of the options is in [research/minecraft-isolation.md](research/minecraft-isolation.md).

Three cost controls keep the wall cheap:

- **Views, not copies.** API types such as `ItemView` and `EntityView` are interfaces that
  `platform` makes Minecraft's own classes implement (mixin interface injection). Handing an item
  to a feature allocates nothing.
- **Describe, do not wrap.** The API does not mirror Minecraft. Features state intent (a box here,
  a widget with these lines); `platform` decides how to draw it.
- **Adapter companions.** A feature area that truly needs raw game access (dungeon map decoding,
  for example) gets a small companion inside `platform` exposing a narrow interface. Nothing is
  ever blocked, and the game-facing code stays where ports look.

Planned repository layout (Gradle multi-project, one shipped jar):

```
api/            public API                         no Minecraft
core/           kernel implementation               no Minecraft
domain/         Skyblock state, split per domain    no Minecraft
platform/       Minecraft + Fabric + mixins         one per supported MC version if ever needed
features/<area>/  one project per area (garden, dungeons, ...)
processor/      annotation processor (compile-time registration and checks)
testkit/        replay harness, fakes, fixtures support
app/            assembles the final mod jar
docs/
```

Game data lives in a separate data repository (§7).

---

## 3. Features, modules and lifecycle

### 3.1 Vocabulary

- **Feature**: the smallest thing a user can turn on or off (for example "Visitor timer"). Has an
  id, settings, a scope and a lifecycle.
- **Module**: a build and packaging unit that contains related features and may export API
  (for example `features/garden`). Our own modules and add-on jars are the same thing to the kernel.
- **Service**: an interface in `api` that provides a capability (prices, HUD, waypoints).
- **Kernel**: `core`. Knows nothing about Skyblock gameplay.

### 3.2 Feature lifecycle (owned by the framework)

States: `REGISTERED -> ENABLED -> ACTIVE -> ENABLED -> DISABLED`, plus `FAILED`.

- **Enabled** means the user, kill switch and `PauseGate` allow it. **Active** means its scope currently
  applies (for example "on SkyBlock, in the Garden"). Scope is declared, not coded:
  `scope = island(GARDEN)`, optionally combined with conditions from the value registry (§8).
- When a feature becomes active it receives a **`FeatureContext`**. Every resource it acquires goes
  through that context: event subscriptions, HUD widgets, commands, keybinds, scheduled tasks,
  background jobs, waypoints, overlays. When the feature deactivates, the context closes and the
  framework releases all of them. A feature cannot leak a listener, and an inactive feature costs
  nothing. There is no `if (!config.enabled) return` anywhere.
- Per-feature state lives in the feature instance and is dropped on deactivation unless it is
  declared as persistent storage (§8.3).
- An exception inside a feature is caught at the boundary, reported once with a copyable report,
  and counted. After repeated failures the feature moves to `FAILED` and is switched off for the
  session with a notice (circuit breaker). One broken feature never takes the game or other
  features down. `FeatureManager.health()` and `onFailure` feed the shareable
  [`/sbu diagnostics` report](guides/diagnostics.md) and the one-time failure notice.
- Registration is **compile-time**: an annotation processor finds `@Feature` classes, validates
  handler signatures, scopes and setting ids, and generates the module index and direct-dispatch
  code. No classpath scanning and no reflection at runtime. A mistake fails the build.

### 3.3 Dependencies between modules

- A module declares which other modules' APIs it uses. The graph must be acyclic. The build
  checks it.
- A module exports only its `...api` package. Everything else is internal.
- Knowledge that two areas both need (mob detection, item prices, menu identification) does not
  live in a feature module. It moves down into `domain` and is exposed as a service.
- A dependency may be optional: the dependent feature is simply unavailable when the provider is
  missing or disabled, and says so in the settings screen.

---

## 4. API stability and versioning

1. Every public type carries one of `@Stable`, `@Experimental` or `@Internal`.
2. **Phase 0 (now until the foundation passes §14):** everything is `@Experimental`. All code is in
   one repository, so we refactor freely across all features in one commit.
3. **Phase 1:** after the probe features and the first three real feature areas, the parts that did
   not need changing are promoted to `@Stable`. From then on the API has its own semantic version,
   independent of the mod version and of the Minecraft version.
4. Compatibility rules that keep `@Stable` cheap to hold:
   - Interfaces that only we implement are marked non-extendable, so adding a method never breaks
     a consumer.
   - Events and state snapshots are immutable records created only by their owner. Consumers only
     read them, so adding a field is compatible.
   - Ids (features, settings, values, patterns, widgets) are explicit strings, never derived from
     Java class or field names. Renaming code never breaks saved configs, packs or data files.
   - Removal goes through `@Deprecated` for one major version, with a migration note.
5. Once anything is `@Stable`, CI runs a binary-compatibility check against the last release.
6. A Minecraft port must not change the API version. If it does, the abstraction leaked and the
   leak is fixed in `api`, not worked around in features.

---

## 5. Game-state layer

Two levels, so that no feature ever parses raw game text.

### 5.1 Capture (in `platform`)

Experimental `api.world` signals include read-only `ItemUsed`, client-predicted `BlockBroken` and watched `ParticleSeen` before render limits, with `Particles.available()` for fallback.
Experimental `api.world.BlockMined(block, position, atMillis)` tells each block the player mined once, whether the client predicts the break or only the server takes away the block being dug (`MinedBlocks` in `domain`; [mining.md](mining.md#mined-blocks)). Use it, not `BlockBroken`, on islands with custom mining.
Experimental `api.world.EntityAttacked(id, position, atMillis)` observes a local left-click attack at the target's feet. Fabric's attack callback always passes through. Server acceptance is unknown. Failure disables observations and recordings omit attacks.

Experimental `api.world.EntityUsed(id, position, beside, atMillis)` observes a local right click on an entity the same way, with the ids of the four blocks beside its feet (north, east, south, west). One click may arrive twice.
Experimental `ServerHeartbeat` delivers every server tick once, with a running count and network arrival, in packet order with chat. It is captured only while something listens and never arrives when the hook is missing, so keep a `ConnectionSample` fallback.
Experimental `Particles.watchSent` delivers one `ParticleSent` per watched server packet at its base position before spread and client limits, including packet max speed (`speed`, NaN if unknown), excluding client-made particles, with `sentAvailable()` for hook health.
Experimental `Sounds.watch` delivers client-thread `SoundHeard` events with raw pitch and volume before filtering standard sound instances. Check `Sounds.available()` for hook failure.
Experimental `Sounds.quiet` stops or thins positional sounds by exact id even near the player. Zero mutes and the strictest rule wins. Use `quieted(ids)` for counts and `quietAvailable()` for fallback.
Experimental `PlayerPosition` provides optional client-thread feet coordinates via `feet()`, with `available()` false if the platform hook is missing or fails.
Its optional `look()` and `walkSpeed()` return client yaw and pitch and the estimated Speed stat excluding sprint.
`vitals()` returns optional vanilla health, maximum health, absorption, air ticks, maximum air and whether the player’s eyes are underwater on the client thread.
Its independent experimental `target()` reads only the vanilla crosshair block id and corner, with `targetAvailable()` false if the read fails or has no source.
`aim(reach)` returns the first block surface along the camera ray, ignoring fluids and clamping finite reach to 1–48 blocks. Misses, non-finite reach and missing players give an empty result. `aimAvailable()` reports hook health independently of movement and crosshair reads.
Experimental `DungeonMaps.watch()` enables client-thread slot-nine snapshots via `latest()` with immutable `MapPicture` pixels and `MapMarker` decorations.

Experimental `VisibleBlocks.near(ids, radius)` returns up to 200 visible blocks nearest first within 1–8 blocks of the eyes, spending at most 400 rays and exposing unseen neighbours only as six-face and 26-neighbour totals.
Experimental `VisibleBlocks.facePlane(max)` walks the vanilla crosshair face's plane through visible faces of the same block state with air in front. It returns air cell corners and sets `partial` at the cell limit (1–256) or 600 rays. `covered` says something in front hid a further face, never what is behind it, and `shape` holds the aimed block's outline boxes (at most 6, empty for a full cube).
Experimental `VisibleBlocks.survey(ids, range)` searches the loaded chunks up to 160 blocks out for a few block ids, two chunks and eight rays per tick, and returns only blocks the player has had a clear line to, with their last seen state (id, block above, pickle count or honey level) and `age` in ticks. Close it to stop. `VisibleBlocks.pathHit(points)` returns the first block collision along a path. `Mobs.watchShown(ids)` reads item displays by vanilla or SkyBlock item id within 48 blocks. `PlayerPosition.biome()` is the game's biome id at the player's feet. `Shape.Arc` and `Shape.Lead` are depth-tested lines that follow the view every frame. `RenderLimits.ItemDisplays` hides item displays by SkyBlock id, always or only near the camera.
Experimental `VisibleBlocks.clearTo(feet, point)` says whether no block stands between the player's eyes and a point: a place learned from a mob or an NPC is kept only once this holds.
Experimental `VisibleBlocks.line(max)` walks a level line of up to 96 cells from the crosshair for the Builder's Ruler: free cells the way the player looks, or while sneaking blocks of the aimed kind. It ends at the first cell without a clear line from the eyes. Experimental `FeatureKeyPressed` tells a feature that its own key in Controls was pressed (`platform/FeatureKeys` lists the keys), to show or hide something of ours only.
Experimental `Mobs.watchArea` and `areas()` provide replayable, complete loaded boxes including air within 40 blocks while holding `need()` (1024 cells each, 2048 total).
Experimental `Mobs.watchColumn` validates up to 32 candidate burrow surfaces separately as replayable 1×2×1 areas in loaded chunks at any distance while holding `need()`, without revealing block contents to players. `Mobs.watchBlock` shares its limit for one fixed block of the room the player is in.

The experimental `Mobs.watchBodies`, `bodies()` and `bodiesAvailable()` cover visible living entities only.
Experimental `BodyDeath` reports the entity id, vanilla type and client capture tick for watched
mob deaths seen at zero health or during the death animation. Legacy DEAD facts use the
previous body's type and tick −1. A low-health disappearance can still produce `MobDied`
with `confirmed() == false` and never produces `BodyDeath`.

Turns what the game receives into small immutable **facts** on the client thread: chat line,
action bar, title, scoreboard lines, tab list, menu opened and slot contents, item data, entity
spawn and metadata, particles, sounds, block changes, Hypixel Mod API packets, world change.

- Driven by packets and change notifications, never by polling every tick.
- Text facts carry both the plain string and the styled structure. Matching uses plain text by
  default (matching colour codes is what breaks the reference mods).
- **Demand-driven**: expensive streams (entity metadata, particles, sounds, block changes) are
  only captured while some active feature or domain parser subscribes to them.
- Location comes from the **official Hypixel Mod API** (the official Fabric implementation, not our
  own: Hypixel keeps one registration per client and detects conflicting implementations).
  Scoreboard and tab are fallbacks and detail sources, not a second truth.
- Every fact can be **recorded** to a file by a debug command and **replayed** by the test kit.
  This is the basis of all parser testing (§13).

### 5.2 Domain state (in `domain`, split per domain)

Turns facts into typed state and events: location and area, profile, purse and currencies, skills,
items (Skyblock id, rarity, attributes, parsed once per stack and cached), menus (title and layout
to a known menu type), mobs (several entities grouped into one logical mob), tab widgets,
scoreboard sections, party, mayor and calendar, prices, and per-area state such as dungeon run,
slayer quest, garden plot, commissions.

- Each domain is its own small package behind an `api` interface. No `Utils` class, no shared
  mega-parser. Area-specific state may live in that area's module and be exported from it.
- State is exposed two ways, because features need both: a **store** to ask "what is true now"
  (immutable snapshot) and **events** for "what just changed".
- Domain parsers are scoped and demand-driven like features: the dungeon parser does not run in
  the Garden, and no parser runs if nothing consumes it.
- **Chat goes through one dispatcher.** Every pattern is registered with a stable key, a default,
  at least one test example and an optional override from the data repo. The dispatcher pre-filters
  by scope and by a literal anchor before running any regex, so cost does not grow linearly with
  the number of features. Patterns are compiled once and length-limited.
- Unknown input never crashes: an unknown tab section or scoreboard line becomes a generic entry
  and, in dev builds, a "new unparsed text" report.

After equal-length `DisplayMasks`, experimental `ChatDisplay` applies layouts and inserts only while wrapping chat, using unmasked offsets and the original arrival time.

### 5.3 Events and pipelines

- Events are immutable records, dispatched by generated code, bucketed by scope so that off-scope
  listeners cost nothing.
- Plain events cannot be cancelled or modified. Where features must change what the player sees
  (hide or rewrite a chat line, suppress a sound, hide an entity, edit a tooltip), they register a
  stage in a **pipeline** with explicit ordering and a result type. The pipeline records which
  feature decided what, so "why was this message hidden" always has an answer.
- There is no general "every tick" event for features. They use the scheduler (interval or delay)
  or subscribe to the change they care about. A per-frame hook exists only for rendering and only
  produces draw data.

---

## 6. Threading

| Thread | May do | May not do |
| --- | --- | --- |
| **Client thread** | Everything in features, domain and events. All game state is owned here | Block on disk or network |
| **Network (Netty) thread** | `platform` capture only: copy the minimum into an immutable fact and queue it for the client thread | Run any feature or domain code |
| **Background workers** | HTTP, disk, heavy computation, data repo updates. Started through the feature context, cancelled when the feature deactivates | Touch game state. Results return as immutable values through a "continue on client thread" call |
| **Render phase** | Read prepared draw data | Compute game logic, allocate per frame without need |

- The API offers no events on the network thread, so the reference mods' main threading hazard
  cannot occur in feature code.
- State snapshots are immutable, so background jobs can read one they were given safely.
- Dev builds assert the thread at every API entry point and fail loudly.
- Config and storage writes are debounced, done on a worker, atomic (temp file, sync, rename,
  with a backup copy). A file that could not be used (damaged, from a newer version, held by another program) is
  kept as `<name>.broken` at the next save, and the last good `.bak` stays. Stores that write through `SaveSlot`
  keep each such copy (`.broken-2` and so on); plain `AtomicFiles.write` keeps the newest one. Downloads and saved chat leave no such
  copy: read them with `AtomicFiles.readExpendable`.
- The online backend has its own client and thread in `platform/net` ([backend.md](backend.md) section 15), so a
  server that is away never holds up saves or data downloads.
- One HTTP service for the whole mod: shared client, per-host rate limits, caching, timeouts, and
  an allowlist of hosts. No feature opens its own connection.

---

## 7. Data-driven content

### 7.1 Three tiers

1. **Data**: items, recipes, coordinates, drop tables, constants, text patterns, menu layouts.
   Always data, never hard-coded.
2. **Declarative content** with a fixed, versioned schema: waypoint sets, highlight rules, alerts,
   HUD presets, rule packs (§8). Limited on purpose: no loops, no arbitrary code.
3. **Logic**: anything that needs real computation is Java. We do not grow tier 2 until it becomes
   a programming language. If a schema needs "just one more special case" three times, the thing
   is a feature.

### 7.2 The data repository

Design, layout, delivery and signing in detail: [data-repo.md](data-repo.md).

- A separate Git repository, fetched as one archive, with a copy bundled in the jar as offline
  fallback. It must be public by the time the mod is released, because clients fetch it without
  credentials.
- **Schema-versioned**: the repo carries a schema version per data set, and the mod states which
  versions it reads. Old mod versions keep working when the data moves on (kept in parallel for a
  defined window), and a mod never loads a schema it does not understand.
- Every file is validated against its schema on load. A bad file is rejected and the last good
  copy (or the bundled one) stays in use. A pattern override is accepted only if it still matches
  its recorded test examples and has the same named groups.
- The data repo has its own CI: schema validation and pattern tests on every change.
- Third-party data (for example the NEU item repo, public price endpoints) sits behind a source
  interface so it can be swapped or mirrored if it disappears.

### 7.3 What remote data may and may not do

May: correct data, override a text pattern, **disable** a feature or a single pattern for a version
range (kill switch), show a notice, list published mod releases (version numbers and a short summary, no links).

May never: deliver or trigger code, enable a feature the user turned off, change saved user
settings, add a network host, cause any action toward the server. The kill switch is applied in
memory on top of the user's config and is always visible in the settings screen.

---

## 8. Customization

### 8.1 The spine: Values, Triggers, Actions

Three registries in the kernel, filled by domain and features, are the basis of all customization:

- **Values**: every useful piece of state is published as a named, typed, observable value with a
  display format (`skyblock.purse`, `dungeon.secrets.found`, `garden.visitors.count`,
  `player.held_item.id`). Declared by annotation on domain state, so publishing is nearly free.
  A value that other features read must not go away with one feature's switch: put its reading in a
  `SharedReading` (`api.feature`) and let everyone who needs it `join` when it activates.
- **Triggers**: events exposed with named fields (`slayer.boss.spawned`, `chat.matched:<key>`).
- **Actions**: a fixed, reviewed list of things the mod can do in response: show a title, play a
  sound, send a local chat line, add a waypoint, highlight a mob or slot, show or hide a widget,
  show a HUD line above the action bar or a stacking toast,
  start a timer, copy to clipboard.

Everything users customize is built from these:

- **Custom HUD widgets**: text templates and bars bound to values (`Purse: {skyblock.purse:short}`).
- **Conditional visibility and overrides**: any widget or setting can be made conditional on values
  ("only in dungeons", "only while holding a rod").
- **Rules**: "when Trigger, if condition over Values, do Actions". Conditions use a small
  expression language that is deliberately not a programming language: no loops, no recursion,
  bounded evaluation cost.
- **Packs**: a shareable file bundling settings, HUD layouts, rules, waypoints and custom widgets.
  Importable, exportable, and distributable through the data repo. Packs are pure data, so they are
  safe to share. This is the first and safest form of community extension.
- **Scripting**: not built now. If it is ever added it is one more front-end over the same three
  registries, and it gets exactly the Actions list and nothing else. The registries are designed
  language-neutral for that reason. Reasons not to embed a script engine early: size, performance,
  security, and that free-form scripts are how macros get written (§10).

Because built-in features use the same Values and Actions, anything a built-in feature shows can
also be rebuilt, restyled or recombined by a user without code.

### 8.2 Settings

- A feature declares each setting once (id, type, default, constraints, description key, `since`
  version). The annotation processor builds a **settings schema**. The settings screen, search,
  "what's new", presets, import/export and packs are all generated from the schema.
- The schema is ours and independent of any GUI library. The settings screen is a renderer of the
  schema and can be replaced without touching features. The screen is built on **our own retained
  UI toolkit**, split across `api`, `core` and `platform` like everything else: the UI research
  found no library that fits (owo-lib stops at 26.2, MoulConfig and Elementa need Kotlin). YACL is
  at most an optional stopgap. Every feature shows as on, off, or locked with the reason (kill
  switch, missing dependency, failed).
- Values are resolved in layers: default, then the active user profile, then context overrides
  (per island, per Skyblock profile, per condition), then the in-memory kill switch,
  with a separate session-only pause gate beside these layers.
- Storage: one file per module, keyed by stable ids. Unknown keys are preserved, so removing an
  add-on or downgrading never deletes settings. Each module carries its own config version and
  its own migrations, with tests. Atomic writes and rotating backups.
- User profiles (named full configurations), switchable in game.

### 8.3 Persistent data is not settings

Tracker totals, learned data and caches are stored separately from settings, through a storage
service scoped per Minecraft account and per Skyblock profile, in separate files with their own
versions and migrations. Alpha-network sessions use a sandbox so tests never pollute real data.

### 8.4 HUD and rendering

- Features do not draw. They describe **what** to show (a widget tree for HUD, shapes and labels
  for the world, slot decorations and tooltip lines for menus). `platform` draws it, batched and
  culled. This is what keeps rendering code out of features and makes Minecraft ports cheap, and it
  allows user restyling (fonts, colours, backgrounds, scale) of every widget uniformly.
- One HUD system: every widget is movable, scalable, anchorable to screen edges or to other
  widgets, and linked back to its settings. Layouts can differ per context (island, in menu).
- One editor for all of it. No second position system, ever.
- Built: the model, runtime and editor are in `core` ([ui-toolkit.md](ui-toolkit.md)); the painter
  and editor screen in `platform` are still to do.
- Menu overlays are chosen once when a menu opens (matched against the menu type), not per frame.

---

## 9. Add-ons

Three tiers of extension, from safest to most powerful:

1. **Packs** (§8.1): data only. Available from the first release.
2. **Add-on jars**: ordinary Fabric mods that depend on our API jar and declare their modules
   through a Fabric entrypoint. The kernel treats them exactly like built-in modules: same
   lifecycle, settings generation, kill switches and profiler. Opened to outside authors only when
   the API reaches `@Stable` (§4). Until then our own `features/*` projects are the add-ons and
   prove the mechanism daily. One of them can bring a key for a feature: `"custom": {"skyblockultimate:keys": {"<name>": "<feature id>"}}`
   in its `fabric.mod.json`, named `key.skyblockultimate.<name>` in its language file. The feature hears the experimental
   `FeatureKeyTapped` (let go within half a second) or `FeatureKeyHeld`, never both for one press.
3. **Contributions to this repository.**

Ground rules:

- An add-on states the API version range it supports. An incompatible add-on is refused with a
  clear message instead of crashing the game.
- **The mod never downloads or executes code.** Not from the data repo, not from a pack, not from
  an "add-on browser". Add-ons are installed by the user like any mod. (Malware disguised as
  Skyblock mods is common. We will not be a delivery channel.)
- Add-on failures are attributed to the add-on in every error report.
- Our own client ([client.md](client.md), 2026-12-14) installs closed add-on modules of ours the
  same way: as jars written by the launcher before the game starts, a matching mod and module set
  per release. That is a launcher's job, not the mod's, so the rule above still holds.
- The API contains no capability that breaks §10. An add-on that bypasses the API with its own
  mixins is its own mod doing so, not ours, and may not present that as part of Skyblock Ultimate.

---

## 10. Hypixel rules as a design constraint

Sources checked 2026-12-14, all primary: Allowed Modifications, Server Rules, SkyBlock Rules, the
2021 admin post on QoL modifications, the Public API policy and the Mod API documentation. Details
and links: [research/hypixel-rules.md](research/hypixel-rules.md). None gives a whitelist. Mods are used at the player's own risk, and Hypixel
publishes no list of approved Skyblock mods. Not legal advice; re-check before each release.

What the rules ban, in short: automating gameplay actions (macros, auto-clicking), changing how
the client communicates with the server, changing player movement, cancelling vanilla actions,
automatically interacting with menus, showing invisible entities, seeing through or around what the
game hides, and anything giving a significant advantage. Strictly read, even extra HUD information
is outside the allowed categories; Skyblock mods live in a tolerated grey area. Rules also change
with little notice.

Design consequences:

1. **Display and information only.** The API has no way to send packets, click, move, rotate, or
   interact with menus. This is a missing capability, not a guideline.
   Two narrow exceptions start with a real key press (Marc, 2026-12-28), and the platform alone acts: `api.world.ToolKeys` (own
   movement and break keys while a farming tool is held; a feature only says when they count) and `api.item.MenuKeys` (one press,
   one left click on one slot of the open menu; a feature only names the slot). One press is at most one action: no series, no
   toggle, no repeat, nothing held for the player, nothing without a press. Neither api has a method that presses or clicks.
2. **One outbound gateway** in `platform` for the few legitimate things a client sends because the
   player asked. **Command keybinds are in scope** (Marc, 2026-12-14): a key the player pressed or
   a button the player clicked may send one chat command. At most one server-bound action per
   deliberate user input, no chains, no repeat while held, rate-limited, logged, never triggered
   by a rule, timer, pack or game event. Rules and packs have no Action that reaches the server.
   A feature may prepare a chat line for the player's Share key (`api.command.ShareOffers`): the
   feature only offers, `ShareRegistry` in `core` decides what is current and still allowed, and only
   the key handler in `platform` hands it to `CommandSend`. The player sees the line, its channel and
   the key on screen before a press can send it.
   Accepting a party invite and repeating a refused command work the same way (`api.command.CommandOffers`): the
   feature names a player, or the command that was already sent, and never supplies one.
3. **Nothing hidden is revealed.** Capture does not expose invisible entities or data the vanilla
   client would not show, unless Hypixel itself sends it for display.
4. **Every feature carries a rules rating** in its metadata (`safe`, `grey`, with a reason). `grey`
   features are off by default (one named exception: `RulesRating.mayStartOn`), labelled in the settings screen, and can be removed for everyone at
   once.
5. **Remote kill switch** (§7.3) so that a rule change can be answered in minutes without a
   release.
6. **Mod API etiquette**: use the official implementation, request only what is needed, respect
   its per-packet cooldowns through one shared client in `platform`.
   The shared `PartyRequestGate` coalesces party requests at least 5 seconds apart and the client accepts answers requested by other mods.
7. **Public API policy**: keyless public endpoints only, cached and rate-limited. The policy
   forbids asking players for an API key, shipping a key, and proxying the API for third parties,
   so a Skyblocker-style proxy backend is **not** an option without Hypixel's approval. Features
   must not assume access to other players' data. Player data still sits behind a source interface
   in case an approved route appears. The mod must work fully with no server of ours, and states
   everywhere that it is not affiliated with Hypixel.
8. **Privacy**: no telemetry by default. Every outbound request type is listed in a privacy screen
   with a switch.

---

## 11. Minecraft upgrades

- We always target the newest Minecraft version Hypixel SkyBlock players use, and plan for a port
  with every Minecraft drop.
- A port is work in `platform` only (§2). The contract test suite for `platform` (does each `api`
  port still behave as specified) tells us when the port is done.
- Mixins live only in `platform`, are as few and as small as possible (one call into our code per
  mixin), prefer Fabric API events where they exist, and are verified at startup: a mixin that did
  not apply disables the features that depend on it and reports the conflict, instead of crashing.
- Supporting two Minecraft versions at once, if ever needed, means two `platform` builds (or
  conditional sources inside `platform` only). Feature code is never version-conditional.
- Dependencies are kept minimal (Fabric API, the official Hypixel Mod API, one JSON library). No
  Kotlin runtime. Each added library is a decision-log entry, because every dependency is something
  that can block a port.

---

## 12. Performance

Scale changes the rules: with thousands of handlers, "small per-handler cost" is the whole budget.

- Inactive features cost zero (§3.2). Off-scope listeners are never visited (§5.3).
- Parse once, share the result (§5.2). Nothing is re-read per tick or per frame.
- Demand-driven capture and parsing (§5.1).
- Rendering is retained: features update draw data when state changes, not every frame.
- **Built-in profiler**: time and call counts per feature and per handler, always available in a
  debug screen, with a warning when a feature exceeds its frame budget repeatedly. Add-ons are
  measured the same way.
- Startup: no classpath scanning, lazy loading of data sets until a feature that needs them
  activates.
- Budgets are tested: a replay benchmark (a recorded busy session, such as a dungeon run) runs in
  CI and fails on regression.

---

## 13. Testing and quality gates

- **Replay tests**: recorded fact streams (chat, scoreboard, tab, menus) are replayed through
  domain parsers and features without Minecraft, and the resulting state, events and draw data are
  asserted. Recording is a built-in debug command, so adding a regression test for a bug report is
  minutes of work. Recordings are scrubbed of player names before they are committed.
- **Pattern tests**: every text pattern needs at least one example. The build fails without it.
- **Contract tests** for `platform`, run inside the game (Fabric client game tests), including
  screenshot comparison for rendering.
- **Architecture tests**: layer rules, no forbidden imports, acyclic module graph, id uniqueness,
  file-size limit.
- **Migration tests** for every config or storage version step.
- **CI** on every pull request: build, all of the above, API compatibility check (from Phase 1),
  data-repo validation.
- **Conventions enforced by tools, not by review**: formatting, one way to do each thing (one JSON
  library, one HTTP service, one HUD system, one scheduler), every user-visible string through
  language files.
- **Diagnostics built in**: a debug report command collecting state, active features, recent
  errors and profiler data, excluding private data.

---

## 14. Build order and definition of done for the foundation

1. Gradle multi-project skeleton, CI, architecture tests, annotation processor skeleton.
2. Kernel: module index, feature lifecycle and context, event bus, scheduler, threading asserts.
3. `platform` capture and the fact recorder; test kit with replay.
4. Core domain state: location (Mod API), scoreboard, tab, chat dispatcher with keyed patterns,
   menus, items.
5. Settings schema, storage, profiles, migrations; first settings screen.
6. Rendering ports: HUD widgets and editor, world shapes, menu overlays.
7. Data repository client with schema versions, validation and kill switch.
8. Values, Triggers, Actions registries; custom HUD text widget; minimal rule evaluation.
9. Outbound gateway, HTTP service, profiler, debug report.
10. **Probe features**, chosen to stress different parts: (a) a HUD tracker with persistent
    per-profile data, (b) a chat-driven alert, (c) a menu overlay with price data, (d) a world
    waypoint feature using entity or particle capture. They must be buildable using `api` only,
    with replay tests, and survive a deliberate simulated "Minecraft port" (swap in a fake
    `platform`). Every place they need to cheat is an API gap to fix now.

The foundation is done when all four probes pass without touching anything outside `api`, and the
checks in §13 run in CI. Only then do real feature areas start, and only after three of those is
any API marked `@Stable`.

---

## 15. Known risks

| Risk | Mitigation |
| --- | --- |
| Wrapping Minecraft types is slow to build and can leak | Keep `api` types small and driven by what the probes need; contract tests; fix leaks in `api`, never in features |
| Over-engineering before any player value | Fixed foundation scope (§14) with a clear end; probes keep it honest |
| Data schemas multiply and drift | Schema versions, validation in both repos, the "three special cases means it is a feature" rule |
| Two people and two assistants diverge in style | Tool-enforced conventions, this document, decisions log |
| Hypixel rule or wording changes | Kill switch, pattern overrides, rules rating, re-check before releases |
| Third-party data sources vanish | Source interfaces, bundled fallbacks |
| Rule engine grows into a scripting language | Fixed Actions list, bounded expressions, scripting stays a separate later decision |

## 16. Settled questions and defaults

1. **Features never import Minecraft classes: kept** (Marc leans this way; research in
   [research/minecraft-isolation.md](research/minecraft-isolation.md) supports it). Revisit only if
   the probe features show most work landing in adapter companions.
2. **Command keybinds: in scope** (Marc), within the limits of §10.2.
3. **Names (defaults, Marc can change them before the first release at no cost):**
   mod id `skyblockultimate`, Java base package `io.github.maltenn.skyblockultimate`, command
   `/sbu`, data repository `SkyblockUltimate-Data` (private now, public at first release).

## 17. Inputs from the optimization, UI and visuals research

The research thread's findings are in `docs/research/README.md` (pull request 3), with sources.
The points below are adopted into this design; details and evidence stay in the research docs.

**Minecraft churn (supports §2 and §11).** Minecraft 26.4 shipped on 8 December 2026 and again
changes world-render events and HUD draw signatures; 26.2 added a Vulkan backend and 26.3 moved
the render API. Each of these would have touched every drawing feature without the `platform` wall.

**Rendering rules for `platform` (§8.4).**
- No raw OpenGL. HUD goes through Fabric's HUD element registry; world drawing uses the game's
  extract and submit split, with culling done at extraction.
- World drawing is a **closed set of primitives** (box, line, beam, label, and so on), one
  renderer per primitive. Features choose primitives; they never add renderers.
- Every custom render pipeline is registered with Iris and works with order-independent
  transparency.
- Highlights do not hang off vanilla entity renderers, because culling mods skip those.

**Kernel (§3, §5.3, §12).**
- Feature metadata is generated data, so a feature's class is loaded only when it first activates.
  (The current `FeatureDescriptor` with a factory already allows this.)
- The annotation processor will generate static event channels with a cheap "has listeners" check,
  replacing the map lookup in the current bus without changing the feature-facing API.
- **Allocation rule**: nothing on a per-frame or per-packet path allocates in steady state.
- **Leak rule**: features never hold a world, entity, screen or item object across a world change.
  Per-activation feature instances (§3.2) make this the default; views handed to features are
  valid only for the current callback unless documented otherwise.

**HUD (§8.4).** Placement is an anchor (nine points) plus an offset, auto-anchored when dropped
in the editor, clamped to the screen when drawn and not when saved. Per-context layouts are sparse
overrides of a base layout. Widgets are disabled, hidden or visible, and each provides a preview
with mock values for the editor. The editor has undo, multi-select and a resolution preview.

**Items (§5.2).** One item-identity service in `domain`. For custom item textures we interoperate
with Catharsis, the existing SkyBlock texture standard, instead of inventing a pack format.

**Process.**
- Never open the Essential mod's own source code: its licence forbids use as a reference. Essential's
  open-source libraries (Elementa, Vigilance, UniversalCraft, LGPL-3.0) are fine to read and use.
- Lunar Client's official SkyBlock Fabric pack is a real distribution path, so releases are also
  tested inside Lunar's Fabric mode.

## 18. Performance as a product feature

Decided by Marc on 2026-12-14: the mod should also raise frame rate, especially in ways that only
a SkyBlock mod can. This has two parts with different rules.

### 18.1 Our own cost: near zero (binding for all code)

These restate §12 as targets that are measured, not hoped for.

- With every feature off, the mod adds no measurable frame time: no per-frame or per-tick work
  exists outside active features.
- An active HUD widget costs only its draw. Its content is rebuilt when a value it reads changes
  (the value registry already reports changes only), never per frame.
- World overlays are retained draw data, culled before submission, batched per primitive.
- No steady-state allocation on per-frame or per-packet paths (§17).
- Text matching scales with the number of *matching* candidates, not installed features: anchors
  first, shared attempts per key (the chat dispatcher works this way today).
- The replay benchmark (§12) and the in-game profiler make each of these a number. A feature that
  exceeds its budget is reported by name.

### 18.2 Optional FPS features tuned to SkyBlock

General optimisation mods (Sodium, Lithium, Entity Culling, ImmediatelyFast) cannot know what a
SkyBlock entity *means*. We can, because the domain layer already classifies it. These are normal
features: each has a toggle, a scope, and is off-limits to anything that changes what the server
is told.

| Idea | What it does | Notes |
| --- | --- | --- |
| Armor-stand and display-entity culling | SkyBlock uses thousands of invisible armor stands as name tags, holograms and mob parts. Skip the ones that are off screen, far away or decorative | Biggest expected win on hub, garden and dungeon lobbies |
| Hologram and name-tag limits | Distance and count limits for floating text, with a keep-list for important ones | |
| Particle rules by source | Hide or thin particle types per island or situation (crop break, ability spam, other players' effects) while keeping the ones features or the player need | Driven by a data file, so new particle spam is fixed without a release |
| Other players | Hide or simplify players and their pets, armor and effects in crowded places, per island | Already common in other mods |
| Damage-number and item-drop limits | Cap floating damage text and ground items drawn at once | |
| Our own overlays | Level of detail and hard caps for waypoints, boxes and labels; a "performance preset" that lowers them together | |
| Island presets | One switch per island type that applies a tested set of the above | Shareable as packs (§8.1) |

Rules for this group:

1. **Rendering only.** Nothing is cancelled toward the server, no packet is dropped or changed,
   no entity is removed from the client world. We only decide not to draw. This keeps it inside
   Hypixel's "client performance" category and the 2021 QoL post (§10).
2. **Hide, never reveal.** These features only remove things from view. They never make hidden
   things visible and never remove something that blocks sight of what the game hides.
3. **Work with Sodium and Iris, do not replace them.** We do not touch chunk rendering, shaders or
   the render pipeline. Entity and particle decisions go through the same documented hooks that
   culling mods use, and are tested together with Sodium, Iris, Entity Culling and ImmediatelyFast
   in the client game tests. If a general mod already does a job, we detect it and step aside.
   Exception (Marc, 2026-12-24): far terrain hands the renderer chunks the game has forgotten. It hooks only the
   renderer's reads, switches off as a whole when one does not fit, and steps aside for Bobby.
4. **Decisions are cached per entity**, made when the entity appears or its data changes, so the
   feature that saves frame time does not spend it deciding.
5. **Measured before shipped.** Each one needs a before/after number from the replay benchmark or
   an in-game capture on a named scene. No number, no feature.
6. They live in `features/performance`, with the game-facing part as an adapter companion in
   `platform` (§2).

## 19. Cosmetics

Decided by Marc on 2026-12-14: cosmetics are in scope.

- **Local cosmetics first**: things only the player sees or that change only the look of their own
  game (custom item textures and models through Catharsis-compatible packs, capes or accessories
  on the own player, name and rank styling, GUI themes, HUD skins, animations). These need no
  server and fit the "aesthetic" category of Hypixel's rules.
- **Shared cosmetics** (other mod users see yours) need a service of ours that maps players to
  cosmetics. That is allowed by §10 as an optional extra: the mod must work fully without it, it
  gets its own privacy switch, it sends only the player's UUID, and it must not use the Hypixel
  API. It is a later decision with its own cost (hosting, moderation, abuse), not part of the
  foundation.
- Cosmetics never change hitboxes, visibility of other players in a way that reveals them, or
  anything a server could observe.
- Architecturally a cosmetic is declarative content (§7.1 tier 2) drawn by `platform` through the
  same closed set of primitives, plus a small set of player-model attachment points. Themes and
  skins are packs.

## 20. Target version

Decided by Marc on 2026-12-14: **the target is Minecraft 26.4** (released 8 December 2026). The
platform layer was first built on 26.3; the port to 26.4 is the first real test of §11: it should
touch `platform` and `gradle.properties` only. Any change it forces in `api`, `core` or `domain`
is recorded as an abstraction leak and fixed there.
