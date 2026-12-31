# PR 1436: engine, combat and world (2026-12-25)

| Where | What was wrong | Now |
| --- | --- | --- |
| Diana burrows (`BurrowTracker.leave`) | A burrow kept over a lobby change left the sample window. Its own particles in the next lobby started a second one, a block beside it when they leaned over the edge, told as a new find | Found burrows stay in the window, half-seen ones still go |
| Guides (`world.guides_step_began`) | The trigger looked at a value that a warp takes away. A step ended by the warp itself ("Go to the Hub") never told that the next one began | The step shown last is kept per profile |

## Checked, nothing to fix

Rift buttons, vermin outlines, spade guesses and chains over a warp, helmet gambles, Packmaster, Kuudra lair health, crate places, Vanquisher
and Zealot pity, Protector words, dragon and Protector drop numbers against docs/game/guides; mined blocks, progress menus, sidebar kinds and
lines, colour codes, pets of hidden players, looks in recordings, shapes outside the view, pack pictures, Fishing Festival window.

## Open

- (Fixed in #1699.) `mayor.perk.mythological_ritual.active` says `false`, not "unknown", while the election is not known (first seconds, or its server is
  down). Diana burrows then stay off although `active()` means unknown to count as on. Older than this pull request; `mayor.known` tells the two apart.

## Read only in part

`domain/guide`, `playtest.json`, `recipes.json`, language files, studio names, data builders, game tests. Dungeons has no change in main code.
