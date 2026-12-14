# CPU, memory, startup and network techniques: what Skyblock Ultimate should learn

Research date: 2026-12-14. Scope: Lithium, FerriteCore, ModernFix, Krypton, C2ME, ServerCore, Noxesium, spark,
Fabric Loader and Fabric API, plus Java 25 JVM behaviour. Techniques only; no code was copied.
Items marked **(unverified)** come from background knowledge and could not be confirmed from a primary source
during this research.

## Summary

- Most of these mods optimize vanilla systems (chunks, block states, models, the network pipeline). A SkyBlock
  client mod should not repeat those; players install them. What carries over are the **principles**:
  notify instead of poll, share one canonical copy of repeated immutable data, load lazily, keep the
  client thread free of blocking work, and measure everything.
- Our architecture already follows most of these principles (zero-cost inactive features, demand-driven capture,
  immutable snapshots, compile-time registration). The main additions are: a dispatch design that stays
  monomorphic or cheap at scale, a no-allocation rule for steady-state hot paths, interning of game
  identifiers, leak rules for world changes, sampled per-feature timing, and JFR events.
- Fabric API (26.3 branch) now creates **unrolled, generated invokers** off-thread with the Java 25 Class-File
  API, so that each listener call site sees one class and can be inlined. This confirms that the dispatch
  design matters at our scale (hundreds of handlers). It also shows that generating code at compile time,
  which we plan already, is the simpler way to get the same benefit.
- Java 25 is the floor. Minecraft 26.x ships the Microsoft build of OpenJDK 25. Valhalla value classes are
  only a preview in JDK 28, and `StableValue` is a preview in JDK 25, so a mod cannot use either: both
  need `--enable-preview` on the user's JVM. Virtual threads no longer pin on `synchronized` (JEP 491, JDK 24),
  so they are usable for blocking I/O.

## Per-mod findings

### Lithium (CaffeineMC, LGPL-3.0, Fabric + NeoForge)
Lithium consists of about 170 independent mixin groups, and each can be switched off in a properties file. It
does not change gameplay. Its technique families:
- **Notification over polling.** `util.block_tracking` keeps per-chunk-section counts of interesting blocks,
  so a query can skip whole sections, and it notifies registered listeners when such blocks change. Hoppers and
  block entities "sleep" (they are removed from the ticker list) until a change wakes them. Similar
  systems exist for entity movement (`util.entity_movement_tracking`) and chunk status changes.
- **Data-structure swaps.** fastutil maps and sets in place of `HashMap` and identity sets (entity attributes,
  AI memories, NBT, block entity tickers), a custom hash palette, and a hash set combined with a list for spawn checks.
- **Allocation removal** (`mixin.alloc.*`): no `Enum.values()` array clones in hot code, reused slot arrays,
  no lambda allocation in blast resistance checks, no streams for passenger lookups, fewer mutable `BlockPos`.
- **Small CPU wins**: cached hash codes for keys that are hashed often, a smaller sine table that fits the cache, and direct
  field access in place of chains of indirection.
- Client relevance for us: the **ideas** apply fully. Keep indexes up to date as things change (entities by type or
  name, updated on spawn and despawn) instead of scanning lists every tick. Use fastutil (it ships with Minecraft).
  Never call `values()`, streams, or capturing lambdas in per-frame or per-packet paths.

### FerriteCore (malte0811, MIT)
FerriteCore reduces memory. It is documented with measured savings in `summary.md` (figures from a 1.16 modpack, so treat the numbers as historical):
- **Deduplication and canonical instances**: multipart model predicates cached by (property, value), so their
  count falls from millions to hundreds; shared model instances (about 200k down to 1.5k); shared `int[]` vertex data
  of baked quads; shared voxel shapes; shared `variant` strings.
- **Compact map representations**: a per-block `FastMap` (a flat list indexed by mixed-radix arithmetic
  or bit masks) replaces a `Table` per state, about 600 MB down to about 7 MB, and also replaces the per-state `ImmutableMap`.
- **Lambda capture hygiene**: long-lived lambdas that captured an `Optional` kept millions of objects alive.
  Capturing the unwrapped value instead saved about 100 MB.
- The cost moves to load time (hash lookups while building) and is zero while playing.
- For us: any immutable data that repeats (item ids, rarities, area names, lore templates, pattern
  objects, waypoint styles) should go through a canonicalizing table when it is parsed. Long-lived closures
  (registered listeners, scheduled tasks) must capture only what they need.

### ModernFix (embeddedt, LGPL-3.0; supports 26.1.x per Modrinth, updated late 2026)
A collection of startup, memory and bug-fix patches (wiki "Summary of Patches"):
- **Lazy or dynamic loading**: entity models built when an entity is first seen, DataFixerUpper started on first use,
  block state caches rebuilt lazily on first access (bulk rebuilds only invalidate), sounds and structures unloaded
  after use, "dynamic resources" (models loaded on demand).
- **Caching for startup**: a cached listing of resource pack files to avoid slow filesystem calls; memoized model
  texture dependencies; a cache of upgraded structures checked by hash.
- **Dedup and compaction**: shared ResourceLocation strings (off by default because it slows construction), NBT maps
  with deduplicated keys and array maps for small compounds, compact registries. `compact_bit_storage` exists
  specifically because legacy servers **such as Hypixel** send empty chunk sections that force storage allocation.
- **Threads**: a dedicated reload executor, and **worker threads at lower priority than the client thread** for
  smoother frames on machines with few cores. It also fixes spin-waits.
- **Leak fixes**: `world_leaks` frees old client worlds that mods keep referencing after a dimension change.
- **Diagnostics**: `measure_time` (timings for bootstrap, resource reload and world load) and optional spark profiling of launch.
- For us: lazy data sets; low-priority workers; strict rules against holding a `ClientLevel`, `Entity` or
  `Screen` past a world or screen change; built-in startup timing.

### Krypton (astei, Fabric, current master builds against Java 25 and MC 26.x)
Krypton optimizes the network stack. It is derived from Velocity and Paper. Its mixins (from `krypton.mixins.json`) cover:
VarInt encoding micro-optimizations, faster UTF-8 string sizing, a replacement frame decoder, a replacement
compression handler and encryption handler backed by **velocity-native** (libdeflate and native ciphers where available),
a replacement length prepender, and disabling Netty's resource leak detector outside debug. Its wiki says the features are
mainly for servers but it runs on both sides.
- For us: **do not** ship network optimizations. Be compatible with Krypton: never depend on Netty pipeline
  handler names or order, never add per-feature Netty handlers, and capture packets after decoding
  (vanilla already hands play packets to the client thread).

### C2ME (RelativityMC)
C2ME parallelizes chunk generation, I/O and loading across cores. It requires native code (Clang) for parts of it, and it is
almost entirely server-side or for the integrated server. Useful lesson: **undefined-behaviour sanitizers**, such as a checked random
that detects use from the wrong thread. These match our plan to assert threads in dev builds and argue for keeping those
checks in release builds where they are cheap (a single thread-identity comparison).

### ServerCore (Wesley1808, MIT/GPL parts)
ServerCore is a server mod. Two ideas transfer:
- **Activation range**: entities far away are processed less often. For us, mob detection and highlighting should be
  limited by range and relevance, not run over the world's whole entity list.
- **Dynamic performance checks**: settings adjust automatically from measured tick time. For us, this means
  **adaptive degradation**. When our profiler sees a feature repeatedly over budget, cosmetic work in that feature
  (HUD refresh rate, number of rendered waypoints) is throttled before anything is disabled.

### Noxesium (Noxcrew, Fabric client, MC 1.19 to 26.3)
Noxesium is mainly a server-to-client feature protocol (MCC Island sends location and game state). Since 2.5.0 it has "Experimental
Optimizations" for UI rendering, with no published technical detail. They are understood to cache HUD elements and redraw them only on change **(unverified)**.
Its lesson for us is architectural: **the server tells the client its state** instead of the client parsing text. This
is the same reason we use the official Hypixel Mod API for location.

### spark (lucko, GPL-3.0)
- Two engines: **async-profiler** (Linux and macOS, x86_64 or arm64; uses perf events, falls back to itimer) and a
  **Java sampler** derived from WarmRoast. The Java sampler is used on **Windows, so on most players' clients**. It
  suffers from safepoint bias (samples land only at safepoints). The Java sampler takes periodic thread dumps through
  `ThreadMXBean` **(unverified detail)**.
- Defaults: 4 ms sampling interval; allocation profiling every 512 KB (`--alloc`, `--alloc-live-only`).
- **Tick-aware**: `--only-ticks-over <ms>` keeps only samples from slow ticks. `tickmonitor` reports ticks over a
  threshold together with GC activity. Thread-pool threads are grouped by name.
- spark attributes stack frames to mods by class source **(unverified for 26.x)**. Clear package names per feature
  therefore make our features show up readably in a spark report.

### Fabric Loader and Fabric API
- From 26.1, Minecraft is **unobfuscated** and Fabric no longer remaps Minecraft or mods (new Loom, plain `jar`). There are fewer
  remapping costs at build time and in development. Loader 0.18.x and later.
- Entrypoints run on the main thread during startup. Everything done in `onInitializeClient` adds to every
  player's launch time.
- Mixins are applied when the target class loads. Cost grows with the number of mixins and target classes. Failing
  injections with `require` hide nothing, but each extra mixin adds transform time and compatibility risk.
- **Event invokers (26.3 branch, Fabric API 0.169.x)**: `ArrayBackedEvent` keeps an immutable array of
  listeners per phase (copy on register). A shared generated **loop invoker** is used immediately. For 2 to 128
  listeners, a background thread ("Fabric event invoker generator", minimum priority) generates an
  **unrolled invoker** with the `java.lang.classfile` API: one call site per listener, so each site is
  monomorphic and inlinable. A `StableInvoker` wraps it in a hidden class with an `invokedynamic` onto a
  `VolatileCallSite`. The JIT treats the target as a constant and deoptimizes only when listeners change. A
  per-listener try/catch costs nothing until an exception is thrown (it is only an exception-table entry).

## JVM techniques (Java 25)

- **Allocation in hot paths.** TLAB bump allocation is cheap and a short-lived event record per occurrence is fine.
  The cost comes from steady per-frame or per-listener garbage: iterators over collections, boxing (`Map<Integer,…>`), varargs,
  `String.format`, string concatenation in log or debug calls, `Optional` chains, streams, capturing lambdas,
  and `Enum.values()`. Rule: **zero allocation per frame in steady state; allocation per event is allowed; allocation per
  listener per event is not.**
- **Escape analysis limits (C2).** An object is scalar-replaced only if it does not escape the compiled method
  after inlining. Inlining stops at megamorphic call sites, at large methods (hot methods up to about 325 bytes of bytecode,
  cold ones about 35) and at depth limits. An event passed through a megamorphic listener loop **always escapes**, so do not rely on
  escape analysis to remove event allocation. Instead, do not build the event when a bucket has no listeners.
- **Records and value types.** Records are ideal for facts and snapshots (final fields give safe publication to
  worker threads). JEP 401 value classes are a preview in **JDK 28** (August 2026) and not usable by us. Design
  records to be "value-ready": no identity use (`==`, `synchronized`, identity hash).
- **Lazy constants.** `StableValue` (JEP 502) is a preview in JDK 25, so it cannot be used. Use the holder-class idiom or
  `static final` fields initialized on first class use. The JIT folds `static final` fields.
- **Virtual threads.** Appropriate for blocking HTTP and file I/O with simple sequential code. JEP 491 (JDK 24) removed
  pinning on `synchronized`. Pinning remains for native frames that call back into Java. Not for CPU work: use a small,
  bounded platform pool with **low thread priority** (lesson from ModernFix). `java.net.http.HttpClient` is
  already asynchronous, and a mod makes few concurrent requests. Virtual threads are a convenience here, not a performance gain.
  Avoid large `ThreadLocal`s on virtual threads.
- **GC.** Generational ZGC is the only ZGC mode since JDK 24. G1 remains the JVM default, and the launcher's own
  flags are not verified for 26.x **(unverified)**. Compact object headers (JEP 519) are a product flag in JDK 25 but
  off by default. All of these are the user's choice. Our part is a low allocation rate, no large
  long-lived caches without bounds, and no huge arrays (G1 humongous regions) such as reading a whole repository
  archive into one `byte[]`. Stream the archive instead.
- **Strings and Components.** Do not use `String.intern` for unique text such as chat lines. Canonicalize identifiers
  (Skyblock item ids, areas, mob names) through our own table, and map hot ones to **int ids** for fastutil
  primitive maps (`Object2IntOpenHashMap`, `Int2ObjectOpenHashMap`). `Component.getString()` flattens and
  allocates. Capture it once per fact (planned). Cache built `Component`s and render sequences for HUD text, and rebuild
  them only when the value changes.
- **Dispatch mechanisms.** Since JDK 18 (JEP 416) reflection runs on method handles, but `Method.invoke` still boxes
  and allocates an argument array. `LambdaMetafactory` creates a hidden class at runtime: near-direct
  speed, but it adds startup cost and shared call sites become megamorphic. A `static final MethodHandle` with
  `invokeExact` folds well but cannot be stored in arrays efficiently. **Compile-time generated direct calls**
  (our annotation processor) are best: no runtime class spinning, readable stack traces, nothing reflective.
- **Startup.** The AOT cache (JEP 483, ergonomics in JEP 514, profiling in JEP 515) is set up by the user or launcher, and its gain
  for classes loaded by Fabric's own Knot class loader is limited **(unverified for 25)**. What we control: few classes
  loaded at startup, few mixins, no classpath scanning, and no blocking I/O in the entrypoint.

## Event bus design for speed

1. **Fabric**: arrays of listeners with copy-on-write, a shared loop invoker, and unrolled generated invokers swapped in
   off-thread. The fastest steady state, at the cost of runtime code generation.
2. **Forge EventBus 7**: one bus per event type held in a `static final` field (`EventBus.create(…)`), with record events
   (`RecordEvent`). The invoker is "tailored on the fly" to the listener set. Always-cancelling listeners are folded into
   branchless calls, and an annotation processor (`eventbus-validator`) validates at compile time, so the runtime checks
   less. Benchmarked with JMH. EventBus 6 and earlier wrapped `@SubscribeEvent` methods with `LambdaMetafactory` **(unverified for 7)**.
3. **Our plan**: generated code, buckets by scope, immutable records.

Recommended design: each event type gets a generated `static final` channel. A channel holds an immutable
array of active handlers per scope bucket, rebuilt (copy-on-write) only when a feature activates or deactivates. That is rare
and happens on the client thread. The handler objects are generated classes that call the feature method directly. The loop's call site
is megamorphic once there are many handler classes, which costs a few nanoseconds per call. At tens to hundreds of active handlers
per event this is noise next to the handler bodies. Measure it with JMH before adding unrolled generation like
Fabric's. The things that matter more:
- `hasListeners()` checked before an event object is built. Capture of a stream is switched off entirely when it has no subscribers (planned).
- No iterator, no boxing, and no per-listener allocation in dispatch. Iterate a plain array.
- Exceptions are caught per handler and counted. A try/catch is free until something throws.
- **Chat**: the dispatcher's literal-anchor pre-filter is more valuable than the dispatch mechanism. Use one combined
  prefilter per scope (a map from the first literal token or a fixed prefix to patterns) so that most lines run zero regexes.

## Profiling and budgets

- **Per-feature counters always on**: call counts and failure counts are plain `long` fields, written only on the client thread
  (no atomics).
- **Timing is sampled or switched on**: `System.nanoTime()` costs roughly 20 to 30 ns per call **(unverified, platform-dependent)**,
  which doubles the cost of a tiny handler. Time every handler only while the debug screen or profiler is open.
  Otherwise time one in N calls, or time whole dispatch batches per event type. Keep the totals in per-feature
  ring buffers (last N frames) to report p50, p99 and maximum.
- **Allocation per tick**: `com.sun.management.ThreadMXBean.getCurrentThreadAllocatedBytes()` read at tick
  boundaries gives the client thread's allocation rate. It is cheap enough per tick, too costly per handler.
- **Budgets**: frame time at 144 fps is about 6.9 ms. Suggested starting budgets: all our per-frame work under 0.5 ms on average, render
  preparation for any one feature under 0.1 ms, and steady-state allocation by our code close to 0 bytes per frame. Repeated
  breaches trigger adaptive degradation (ServerCore idea) and then the warning (planned).
- **JFR**: define a few custom `jdk.jfr.Event` types (feature activation, slow handler, data repository load, HTTP
  request), disabled by default and checked with `shouldCommit()`, so they cost almost nothing until a recording
  runs. In development, JFR **Method Timing** (JEP 520, JDK 25) can time every method that carries an annotation,
  for example our handler annotation, without changing code. Its overhead is high for many methods, so use it
  for investigations only.
- **spark compatibility**: name threads clearly (`sbu-io-N`, `sbu-worker-N`) so spark groups them, and keep packages per feature
  so that reports point to the feature. A replay benchmark in CI (planned) should use JMH-style warm-up and report time and allocation.

## Recommendations for our foundation

1. **Kernel and startup**: the generated module index holds feature **metadata as data** (ids, scopes, setting
   defaults, descriptions), so the settings screen and scope logic do not load feature classes. A feature class loads
   on its first activation. Entrypoints only register. Data loading and HTTP start after the title screen, on workers.
   Built-in startup timing (like ModernFix `measure_time`) is logged on every launch.
2. **Mixins**: keep the count low, put them in `platform`, and prefer Fabric API events. One capture point per stream, not
   one mixin per feature. Track the number of mixins and the time spent in mixins in CI.
3. **Event bus**: generated `static final` channels per event type, immutable arrays per scope bucket with copy-on-write on
   activation, direct-call generated handlers, `hasListeners()` before building an event, and try/catch per handler.
   A JMH benchmark in the repository from day one. Unrolled generation (like Fabric) only if measurements show a need.
4. **Allocation rule** in the coding guide: no streams, `Optional`, boxing, varargs, `values()`, string formatting or capturing
   lambdas in per-frame, per-packet or per-tick code. Events may allocate once per occurrence. Enforced by code review, by
   allocation numbers in the replay benchmark, and by an ArchUnit or Error Prone check where possible.
5. **State layer**: records for facts and snapshots (value-ready, no identity use). Structural sharing: a new snapshot
   reuses unchanged sub-objects. Canonicalize ids at parse time. Hot ids become int ids with fastutil
   primitive collections. Keep indexes up to date on change (entities by type or name on spawn and despawn) instead of scanning.
6. **Leak rules**: no field outside the feature context may hold `ClientLevel`, `Entity`, `Screen`, `ItemStack` or
   `Component` past a world or screen change. The context clears on world change. Store entity ids, not entities. A dev-build check
   warns if old worlds are still reachable after a change (ModernFix found this to be a common mod bug).
7. **Threads**: one bounded platform pool for CPU work at low priority. Virtual threads (or the async `HttpClient`) for
   blocking I/O, all behind the single HTTP service. Clear thread names. Results return to the client thread through one queue
   that is drained once per tick. Keep cheap thread assertions in release builds too (C2ME-style sanitizers).
8. **Network side**: no Netty handlers of our own, and no dependence on pipeline names. Capture after decoding on the client thread
   wherever vanilla already moved the packet there. Copy only the minimum on the Netty thread. Test together with Krypton.
9. **Storage and data repository**: stream-parse JSON (Gson `JsonReader` ships with Minecraft) into canonicalized
   records. Load data sets lazily per consumer. Stream the archive, never read it into one big array. Cache the parsed result
   with a content hash so an unchanged repository costs no parsing (the idea behind ModernFix's structure cache). Debounced atomic writes on a worker (planned).
10. **Rendering and HUD**: cache built text and layout. Rebuild only when the state changes (retained mode, planned).
    Throttle the refresh rate as the first step of adaptive degradation.
11. **Profiler**: counters always on, timing sampled or switched on, per-tick allocation, p99 per feature, custom JFR
    events, and a published performance guide for add-on authors with the same budgets.
12. **Do not replicate** Lithium, FerriteCore, ModernFix, Krypton or Sodium. Recommend them in our documentation, and test our mod
    with them installed, because Hypixel players commonly run them.

## Sources

- Lithium README and Fabric mixin config: https://github.com/CaffeineMC/lithium ,
  https://raw.githubusercontent.com/CaffeineMC/lithium/develop/lithium-fabric-mixin-config.md
- FerriteCore summary: https://raw.githubusercontent.com/malte0811/FerriteCore/main/summary.md
- ModernFix patch summary: https://github.com/embeddedt/ModernFix/wiki/1.20.4-Summary-of-Patches ; Modrinth: https://modrinth.com/mod/modernfix
- Krypton: https://github.com/astei/krypton , wiki https://github.com/astei/krypton/wiki ,
  mixins https://raw.githubusercontent.com/astei/krypton/master/src/main/resources/krypton.mixins.json
- C2ME: https://github.com/RelativityMC/C2ME-fabric
- ServerCore: https://github.com/Wesley1808/ServerCore
- Noxesium: https://github.com/Noxcrew/noxesium ; 2.5.0 notes https://modrinth.com/mod/noxesium/version/2.5.0
- spark: https://github.com/lucko/spark , https://spark.lucko.me/docs/Command-Usage ,
  https://spark.lucko.me/docs/misc/Using-async-profiler
- Fabric API event implementation (26.3 branch): https://github.com/FabricMC/fabric/tree/26.3/fabric-api-base/src/main/java/net/fabricmc/fabric/impl/base/event
- Fabric for 26.1: https://fabricmc.net/2026/03/14/261.html
- Minecraft 26.1 Snapshot 1 (Java 25, unobfuscated): https://www.minecraft.net/en-us/article/minecraft-26-1-snapshot-1
- Forge EventBus 7: https://github.com/MinecraftForge/EventBus ,
  https://maven.minecraftforge.net/net/minecraftforge/eventbus/7.0.6/eventbus-7.0.6-changelog.txt
- JDK 25 JEPs: https://openjdk.org/projects/jdk/25/ ; JEP 491 https://openjdk.org/jeps/491 ;
  JEP 520 https://openjdk.org/jeps/520 ; JEP 401 https://openjdk.org/jeps/401 and
  https://infoq.com/news/2026/08/jep401-value-objects-preview ; JEP 502, 519, 483, 514, 515, 416 on openjdk.org/jeps
