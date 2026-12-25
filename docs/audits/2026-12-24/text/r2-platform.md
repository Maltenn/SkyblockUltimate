# Game text audit 2026-12-24, round 2: platform

Scope: `platform` line by line for hidden reads of Hypixel text, names in the recipe viewers, and what can run in a cloud container.

## Fixes

| Where | Wrong | Change |
| --- | --- | --- |
| `RecipeStacks` (REI and JEI) | Shards, potions and enchanted books showed raw ids (`LOOTING NEW 5`). | Names come from `RecipeBook.name`, which uses `ProductNames`. |
| `RecipeBookSearch.label` (also the recipe book) | `POTION_SPEED;5` and the pets with the tiers Divine, Special and Very Special showed their key. | `Speed V Potion` (form of the recorded `Fire Resistance I Potion`), `Phoenix (Very Special)`. A test reads every bundled recipe and finds no key as a name. |
| `ContainerStyle`, `ItemGuardHook`, `ItemKeys`, `GameCapture` | The raw screen title was compared with patterns and with the cleaned title of the menu state. A glyph or a non-breaking space in a title would have switched off the menu layout, sale protection and item keys there. **Precaution: none of the 501 recorded titles has one.** | New `GameTexts.title`, the same cleaning as `MenuState`. |
| `ItemHooks` | Lore without colour codes was looked up in lines that could still hold them. Also a precaution. | Both sides lose the codes. |
| `TooltipGameTest`, `ItemsHelpGameTest` | The slots game test stopped: the Bazaar table has a third part since 330a7c3c5, and the shard now stands before the mob it drops from. | Both tests follow the code. |

No other proven fault. Sidebar and tab styles were run over the recorded lines; the lines their patterns leave alone are plain lines and headings.

## Open

- `fishing.chum.*` in core `RenderPlan` matches SkyHanni's ChumBucketHider but was never recorded by us.
- `SNEAK RIGHT CLICK` in `HeldItemHook`: see `item.lore.ability`; only `RIGHT CLICK` is in our recordings.
- Only armor stand name tags are read as tags. SkyHanni reads the arrows of its wormhole finder from text displays; we do not read those.
- Outside platform: `VisitorStockBook` and `MuseumPanel` show upper-case id words when no name is known.

## What ran in the container

- `:platform:compileJava`, `:platform:test` and `:features:items:test`: green.
- `:platform:runClientGameTest -PsbuSlots` with software rendering, about 20 minutes: every part ran, all checks passed except the two of the
  recipe book above. After their fix only that part ran again, and passed; the whole run was not repeated.
- In a first run "the covered sword shows its own tooltip" failed and later passed unchanged. It asks for a tooltip drawn in the last 200 ms, which
  software rendering may miss; the picture showed the tooltip.
- Not run: the full game test, and anything on Hypixel. `api.hypixel.net` is blocked here, so names came without Hypixel's item list.
