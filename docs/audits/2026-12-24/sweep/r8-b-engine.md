# PR 1456: engine (api, core without core/hud, domain, processor, testkit), 2026-12-25

No fault found, no code changed. Every changed line in scope was compared with the old one.

## Old and new run side by side (throwaway programs, all random input, not committed)

| What | How | Result |
| --- | --- | --- |
| `ChatDispatcher`, `onAny` against one `on` per pattern in the old class | 30,000 runs: two lists that share a pattern, single patterns, handlers that add and close, closing twice, corrections (also invalid ones), switched-off patterns | same calls in the same order |
| `SimpleEventBus` | 30,000 runs with priorities, adding, closing and posting inside handlers | same |
| `MobReader` | 360,000 reads: moved, renamed, resized, shuffled and missing entities, another player name | same mobs, order and colours |
| `Id`, `CleanText.clean`, `ActionBarState.segments` | 2 million texts each, and every 16-bit character through `clean` | same |
| `TextMemo` | 200,000 reads | same answers, same number of times read |
| `FactWindow` | 900 reads with repeated ids, missing and huge ages | gives back exactly what went in |
| `JsonRows` against `JsonParser` | 1.5 million damaged texts | same, except that a `#` right behind the closing brace is now taken for a comment (26 texts). Harmless: the object before it is whole |

## Read line by line, nothing to fix

- `PatternCatalog.match` reuses its matcher: no reader keeps one over a second match of the same pattern, and every caller found runs on the client thread.
- `MobState`: unchanged tags keep their list; no feature was found that takes a new list for a new read. Deaths see the same ids.
- `SettingsStore` chain (closing twice, closing or adding while told), `ValueRegistry`, `TriggerRegistry`, `FeatureManager`, `TooltipRegistry`,
  `ChatFilterRegistry`, `PublishedValues`, `WorldShapeRegistry` (shapes copy their lists, so equal means equal), `MenuState`, `MenuTypes`,
  sidebar and tab parsers, `Playtest`, `GameText`, `ProductNames`, `BazaarPatterns`.
- `ItemCatalog` and its service, `RecipeData`, `PriceTables`, `BazaarHistory`, `HttpDataFetcher`, `WalkSearch`, `DrawList`, `ElementLayout`, the processor.

## Differences on purpose, left alone

- `PackedBook` drops a price level with over a million orders or 8.8 trillion items. No real level has that.
- `TerrainBook` no longer writes a file only because a chunk was seen again within a day, so a chunk's age in the file can be a day behind. It is forgotten after 45.

## Not covered

`core/hud` (another review), the callers in `features` and `platform` beyond the threads and uses named above, and the new tests, which were run in part but not reviewed.
