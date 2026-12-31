# Feature round 4 (2026-12-31, #1719 to #1721)

What the next session has to know. Nothing here was tried on the live server.

- **Where to get it** (`/sbu buy sources`, #1719): every missing material with its ways, grouped into trips. A new gathering place is a row
  with its source in `data/items/gather.tsv`. To ask where something comes from use `MaterialWays`. A way is called the fastest only where times are known.
- **Armor colors** (`/sbu colors`, #1720): the remembered color of a leather piece is `PieceColor`, closeness comes from `ColorDistance`, a dyed
  icon is `ItemIcon.dyed(id, rgb)`. `dye_colors.tsv` is built by `tools/dyes/build_dyes.py`, never edited. No prices for exotic colors: nobody has honest ones.
- **SkyBlock in your language** (`everyday.game_language`, off, #1721): [languages.md](../languages.md). Only whole known lines, only what is drawn.
  Translate at the last step through `GlossaryHook`; lay out, match and search by the English text. A new phrase needs all three languages and proof in a recording.
  Classic draws some tooltips with the game's own code: a change to tooltip text has to work there too (`TooltipStyle.translate`).
- Work in `bench` without an entry in `Budget` is measured but never limited.
- In a page test the tabs of a `RankedPage` are one control: use `tab(index)` in `CritiquePages`, not `press(name)`.
