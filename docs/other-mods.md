# Beside other mods

Many players keep a mod they know next to ours. Two things make that pleasant: nothing appears twice, and our
screens go along with what the other mod changes. Asked for by Marc on 2026-12-30 (#1690).

## Doubled features (`/sbu doubles`)

When SkyHanni, Skyblocker or SBO is installed, one chat line says how many things both mods do, with a button to the
page. The page lists ours with a switch each and what the other mod calls it. **Nothing is ever turned off by itself,**
and we never write the other mod's settings: to keep ours, the page names their command (`/sh`, `/skyblocker config`,
`/sbo`).

- The line comes once per mod, 25 seconds after joining SkyBlock, and only when both really have the feature on.
- A feature of ours that went off on the page stays listed there. When no other mod does it any more, one line says so.
- Their settings files are only read, on the game's start and when the page opens: `config/skyhanni/config.json`,
  `config/skyblocker.json`, `config/sbo/config.jsonc`. They save a change when their settings screen closes or the game does.
- A switch that is not in their file, or a file that cannot be read, counts as "not known": no line, no row.

The code is `core/overlap`: `Overlaps` reads the files, `DoubledFeatures` decides what to say, `DoubledPage` is the page.

### The list

`core/src/main/resources/skyblockultimate/overlaps.tsv` holds about 420 pairs: the mod, our feature, their switches, what
they call it. A pair belongs there only when a player would see, hear or be asked the same thing twice.
`#card` behind our feature: theirs is our card, so it counts only while that card is on the screen (most start hidden).
`#part`: ours does clearly more, so the page says "in part" and "Turn ours off" leaves it to its own switch. Filters, looks
and data that go together without harm stay out. The list was made by reading both sides, so it is not complete.

**When one of the three releases something,** or when a feature of ours is new, renamed or gone:

```
python -I tools/overlap/check.py --skyhanni <clone> --skyblocker <clone> --sbo <clone>
```

says which switches are gone or renamed; `--missing` lists those of theirs that no row names. `OverlapNamesTest` stops the
build when a row names a feature of ours that has no name.

## The item look from before Hypixel's pack

Marc's decision (2026-12-30): we do not build this ourselves, because **Detexturify** and **PackDisabler** do it well. Our
mod works beside both, and they are not part of our modpack. A player adds the jar to the mods folder; the launcher
only removes files it installed itself.

- Detexturify gives every item card its own frame, `detexturify:vanilla`. We used to take that for a frame somebody designed
  and left our item card away. `TooltipStyle.foreign` now treats it like Hypixel's.
- Both go by the SkyBlock id on the item. The pictures we make for cards and pages had none, so they kept the new look beside
  slots with the old one. `PackPictures` writes the id on them while one of the two mods is there.

## Checked in the game

In the cloud on 2026-12-30, Minecraft 26.4, with the real jars:

| Beside | Item cards | Pictures | `/sbu doubles` | Menus, keys, lists |
| --- | --- | --- | --- | --- |
| Detexturify 0.1.6 | yes | id only: its item list could not be downloaded there | opens | yes, 789 checks with both at once |
| PackDisabler 1.1.8 | yes | old look, seen in a picture | opens | not run |
| SBO 0.9.0 | not run | not affected | 11 rows with SBO's own defaults | yes, 789 checks with both at once |

SkyHanni and Skyblocker have no version for 26.4 yet. Their rows are checked against their source only; play beside them as
soon as they release one.

To repeat: download the jars with Fabric API and Fabric Language Kotlin into a folder, then
`tools/cloud/gametest.sh other_mods -Dfabric.addMods=<jar>:<jar>`, and the same with `-Dsbu.gametest.tooltips=true` or
`-Dsbu.gametest.slots=true` in place of the section.
