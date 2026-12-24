# Review round 14 (2026-12-24): places in combat, mining and the Garden tool level

Read after they merged: PRs #1282 and #1285, all but `features/world`. Not checked on live Hypixel.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Rescue missions, Barbarian S (`RescueRoutes`) | With layout 2 picked, an ordinary run of layout 1 (about a third as long) counted as a better way. It was saved as your own route, replaced both layouts, and switching `layout` did nothing any more | Without `record`, a run has to beat both layouts |
| Kuudra pearls (`KuudraSpots`) | One throwing place lies beside a safe spot and shares its mark. Standing there with a pearl, "Throw here" pointed to another place about 25 blocks away. The same beside your own spots | The place under your feet counts as the nearest, so no other is marked |
| Metal Detector (`MetalSpots`) | Two pairs of bundled chests are 1 to 1.4 blocks apart. After you found one, the other was no longer known, and its readings could mark the wrong one of the two | Your find replaces only the nearest bundled place |

## Checked, nothing to fix

- **Data:** both build scripts run again on the named commits give the shipped files byte for byte. Kuudra spots (3 safe, the 8 on
  the ground) and tool levels (49 steps, 200,000 a capsule) match their sources. Signs, column order and area names are right.
- **Heights:** rescue stops are floor blocks in the source, so y + 1 is right. The chest sits one block under the point
  the detector measures to, as in Skyblocker. Keeper offsets use the block of the name tag's armor stand, as there.
- **Licences:** every new file names project, commit and licence, with its notice beside it, as decisions.md asks.
- **Islands:** marks end on a server or island change. Bundled places are never saved as learned.
- **Old saves:** learned rescue routes, zones, commission places and monolith spots still load and win over bundled ones.
- **Late profile after a warp:** counters stay on the last profile until the new id, so emissaries and capsules are right.
- **Tool level:** warp, swap, profile switch, stuck tools, the pace window and the last level. The capsule line matches whole
  and takes both wordings of the reference mods.
- **Card icons, bench scenes, words and playtest steps** fit the features.

## Needs a live check or a decision

- Barbarian S has one slot for your own route, but two layouts. A recorded one shows for both until you forget it.
- Commission labels stand on the block's corner, up to half a block from the box. The bundled places are unchecked anyway.
- In the first Mines visit after starting the game the King can be the hand-in until the profile is known and you
  moved 16 blocks.
- The open questions in the docs stay: `levelable_exp` at level 50, and every bundled position.
