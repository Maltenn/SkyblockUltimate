# Should features touch Minecraft's code directly?

Written 2026-12-14. Question from Marc: the draft architecture says only one layer (`platform`)
may use Minecraft classes. What are the pros and cons, and is it the right call?

**Recommendation: keep the rule**, with the three cost controls in section 4.

## 1. The options

| | A. Direct (what the three reference mods do) | B. Direct plus preprocessor (Stonecutter, Essential-style) | C. Isolated: features see only our API |
| --- | --- | --- | --- |
| Who imports `net.minecraft` | Any file | Any file, with `//? if` version blocks | Only `platform` |
| Minecraft port | Fix every file the update broke | Same, plus maintain version blocks and the transform chain | Fix `platform`; features untouched |
| Two Minecraft versions at once | Not possible | Yes, at the price of conditional code in features | Yes, as two `platform` builds |
| Unit tests without the game | Hard (Minecraft classes need bootstrapping) | Hard | Easy: features run against fakes and recordings |
| Speed of writing the first features | Fastest | Fast | Slowest at first |
| Access to anything in the game | Immediate | Immediate | Needs an API addition first |

## 2. Why it matters more for us than for the reference mods

- **Ports are routine.** Minecraft now ships several versions a year and Hypixel SkyBlock follows
  the newest ones, so every few months the whole code base faces a port. The cost of option A grows
  with the number of feature files; the cost of C grows only with the size of `platform`.
- **Scale.** At SkyHanni's size (about 2,500 files) a rendering or item-format change touches
  hundreds of files. We plan to be larger.
- **Two people with AI assistants.** A hard compile-time wall is the only convention that survives
  many hands. The studies show all three mods had "features should not do X" rules that eroded.
- **Add-ons and the rules.** If features can reach Minecraft they can send packets and click
  slots. With C the API simply has no such thing, which is our strongest protection against a
  feature or add-on that breaks Hypixel's rules.
- **Customization.** Draw descriptions, values and widgets that are our own types can be
  restyled, exported in packs and replayed in tests. Raw Minecraft draw calls cannot.

## 3. The real costs of isolation

1. **Upfront work.** Text, items, entities, menus, positions, input and drawing all need our own
   small types before the first feature exists.
2. **Leaky or lagging abstraction.** Minecraft changes concepts, not just names (item NBT became
   components; rendering became extract-then-draw). A wrapper designed around today's shape may
   need redesign. And when a feature needs something the API lacks, someone must extend the API
   first.
3. **Performance overhead** if every item or entity is copied into a wrapper object.
4. **Unusual for Minecraft modding.** Outside contributors know Minecraft's classes, not ours, and
   cannot paste snippets from other mods.
5. **Some features are inherently close to the game** (dungeon map decoding, custom entity
   rendering, screen replacements). Forcing these through a generic API is awkward.

## 4. Cost controls (adopted into the architecture)

1. **Views, not copies.** API types such as `ItemView` or `EntityView` are interfaces. `platform`
   makes Minecraft's own classes implement them through mixin interface injection, so passing an
   item to a feature allocates nothing and reads live data. Parsed Skyblock data is cached on the
   object once.
2. **Describe, do not wrap.** We do not mirror Minecraft's API. Features state intent ("box here,
   this colour, through walls", "text widget with these lines"), which is far smaller and more
   stable than a drawing API, and survived the extract-then-draw change in the reference mods'
   own renderers.
3. **Adapter companions as the escape hatch.** A feature area that truly needs raw game access
   gets a small companion in `platform` (for example `platform/dungeons`) that exposes a narrow
   interface to the feature. The Minecraft code stays in the one place ports look at, and the
   count of such adapters is a visible metric. No feature is ever blocked; it just has to put the
   game-facing part on the right side of the wall.
4. **The API grows from need.** The four probe features define the first API; nothing is designed
   on speculation.

## 5. What would change this recommendation

If the probe features show that most of the work ends up in adapter companions, the wall is in
the wrong place and we revisit it then, with evidence. That is cheap to detect early and is part
of the foundation's definition of done.
