# Thirteenth pass: PR 1185, drop outlines, terminal sounds, Magma Boss

Scope: `DropOutline`, `DropOutlines`, `DropOutlineRegistry`, `DropOutlineHook`, `DropSight`, `DropSizeHook` and their mixins, `TermSounds`,
`TermReaction`, `TermAttempt`, `PracticeSession`, `TermPractice`, `ColorCycle`, `MagmaBoss`, `MagmaPatterns`, the sidebar reader, and the PR's changes in
`EntityCapture`, `MobReader`, `MobState`, `Mobs`, `BodySeen`, `DiagnosticsGather`.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `TermSounds` | Hypixel closes and reopens a terminal after every click (Skyblocker `ContainerSolverManager.java`, `ColorTerminal.java`). The first contents of each window were taken as a fresh start, so in a real terminal no click ever made our sound, while the server's own note was muted. Practice and the tests keep one window, so it looked fine there. | The new board is compared with the last filled one of the same attempt. A board still filling is waited for. |
| `TermSounds` | In Melody the server's note was muted although we have no click sound there: silence. | Melody keeps the server's note. |
| `DropSight` | A clear sight line was checked every three ticks but only holds for 0.55 blocks of movement. Sprinting covers 0.84 in that time, so outlines blinked while walking. | When you leave the checked corridor it is checked again on the next tick. Same budget of 24 checks a tick. |

## Checked, nothing to fix

- **Never through walls:** vanilla draws outlines without depth, so the check in `DropSight` is what matters. It needs air in every block the corridor
  touches, unloaded chunks count as blocked, and a block change, chunk load or unload withdraws the line at once. If that hook is missing the
  mark can be three ticks old at most. The new recheck uses the same test.
- **The outline is really drawn:** 26.4 decides on the outline pass after the entities are submitted, so setting the colour at the end of
  `extractVisibleEntities` is early enough. Read in the 26.4 bytecode, not seen on screen.
- **Off = vanilla:** both mixins are optional. Without rules each item costs one flag and one null check, and the caches are released. An existing glow is kept.
- **Cost with many drops:** at most 24 sight checks a tick, nearest first. Each stack's rarity is read once and shared with drop size.
- **Sidebar:** `lines()`, `sections()` and `unparsed()` are unchanged and the old constructor still works. The extra `SidebarChanged` comes only when a bar
  changes colour alone. The other listeners already get repeated lines with every purse change.
- **Magma Boss:** a warp, another server or leaving the chamber clears it. It does not depend on the profile, so a late profile id does no harm.
  The return line needs a fight seen before the boss formed. The card and the miniboss timer take turns.
- **Practice:** sounds follow the simulated ping, and closing drops the queued clicks and their sounds.

## Needs a live check or a decision

- **Unproven text:** the Magma Boss keys name SkyHanni `ScoreboardPattern.kt`, but that file is not in our copy in `sources/`, and no recording has these
  lines. I could not confirm them. Check them with the `magma_phase` playtest step.
- **Outlines miss some visible drops:** items on slabs, carpet, farmland or in grass and water, items within half a block of a wall, and everything while
  the camera is that close to a wall. This is the safe side and documented, but it may look broken in dungeons.
- **More than 24 drops in view at a run:** the nearest are kept current, the ones behind them can lose their outline until you slow down.
- **Terminal note:** volume 8 and pitch 4.047619 come from Odin `TerminalSounds.kt` only. Two clicks answered in one update stay silent.
- **Diagnostics** say "Dropped item outlines" is unavailable until the first item has been drawn. Documented.
