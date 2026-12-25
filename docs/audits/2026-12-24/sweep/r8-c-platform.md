# Round 8, part C: PR 1456 in `platform/`

Old and new code compared line by line, with the game's own classes decompiled beside it where a cache or a hook depends on them.
Nothing here was played or looked at on a screen.

| Where | What was wrong | Now |
| --- | --- | --- |
| `TerrainVisit.open`, `TerrainCodec` (far terrain) | The new packing got a new header, so every island file from before the PR was refused and then overwritten by the next save: all remembered ground was lost. The docs said so, but nothing forced it. | A file with the old header is read, each chunk packed anew and saved in the new form. Chunks already seen in this visit win, a damaged chunk is left out, the age and the sample for "the map has changed" stay. `TerrainCodecTest` |

A full file (4096 chunks) is packed anew once, on the writer thread; that may take some seconds, not measured. If the game closes
meanwhile, the old file is still whole and is read again the next time. Ground that an earlier build of this PR already
overwrote cannot come back.

## Checked, nothing to fix

- **Far terrain:** slots shared between threads and let go after five seconds, the wait for the writer thread, flat light layers that nobody
  writes to, light gaps, `hasFluid` (no renderer asks, neither the game's nor Sodium's), chunks that leave and come back.
- **Capture:** tab entries and menu items kept by object, not by text; cleared on closing, another menu, a disconnect and at every double check.
  The sidebar counter goes to -1 (always read) until its hook has worked.
- **Names and ids:** mob names forgotten on unload, world change and every 25 reads. Ids belong to registries that no resource reload changes.
- **BlockScan:** same order and same blocks as before, also below and above the world and where nothing is loaded.
- **Marks:** `BoxGizmo` draws the game's faces and edges in its order (test); depth and "through walls" are unchanged, and marks on
  living mobs keep the `living` look added after the PR.
- **UI:** `QuadBatch` when a turned rectangle joins straight ones and when its arrays grow; `TextCopies` with its mixin missing (each copy
  places its own letters, as before); outline order; cached texts and a new language (the game keeps the letter order per language);
  sidebar and its size after a settings, theme or mask change (at most 0.25 s late); chat widths only for drawn lines.
- **Diagnostics:** the settings are listed with the first report instead of at the start; same rows, same order.

## Not read

The game test and cost classes under `src/gametest`, and `Playtest` in `domain`, which now gets its route later.

## Needs a live check

- Visit an island with a terrain file from before 2026-12-25: the far ground shows, and `/sbu terrain` counts its chunks.
