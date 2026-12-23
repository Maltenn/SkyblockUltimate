# Sixth pass: Livid, Quiz, rare rooms, teammates, Frozen Treasure, wand preview, storage in net worth

Reviewed on 2026-12-23: the dungeons, everyday, items and shared parts of PR 1093 (changes since d641b9d5). The mining and
world parts are in another report. Nothing here was checked on the live server, and the game tests were compiled, not run.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Livid finder, hidden clones | The first wool or terracotta block that changed anywhere was taken for the ceiling, for the whole fight. A block restored after a Dungeonbreaker, for example, could mark the wrong Livid **and hide the real one** | The ceiling blocks that SkyHanni, Skyblocker and Odin read win over any other block. Nobody is hidden until one of them gave the colour |
| Livid finder, hidden clones, Master mode | If two Livids swapped names just before the ceiling changed, the wrong body became the "certain" one: the real one was hidden, and stayed a candidate for hiding at later changes | The certain body stays the same one while it is there. When names and ceiling disagree, everybody is drawn |
| Livid finder, hidden clones | A second body that also had the ceiling's colour was hidden | A body in the ceiling's colour is never hidden |
| Livid finder | When several ceiling blocks changed before the first look at the Livids, none was chosen, and the finder waited until the next change (in F5 there may be none) | Blocks of one colour agree with each other |
| Wand preview | The block preview kept the last world in memory after a warp, until the next preview | Forgotten as soon as nothing is previewed. No test: it needs the game |

The four Livid fixes have tests in `LividFinderTest` that fail without them. `DungeonSightGameTest` set its wool above the
player; it now stands below the real ceiling block. It must be run once (`:platform:runClientGameTest`).

## Could the real Livid still stay hidden?

Everybody is drawn again when the match is lost or unsure, when the picked body is out of range, at the kill line, at the
end of the run, after a warp and when the feature stops. Hiding only skips drawing, so hits still land. What is left: the
ceiling block and the body's own name would both have to be wrong together, or a Master mode name swap would have to come
before the very first certain match. In that last case the wrong clone counts as certain only until the ceiling changes. After
that everybody is drawn, unless that clone itself gets the ceiling's colour.

## Checked, nothing to fix

- Livid countdown, name tag rule, copilot target.
- Quiz: colours in the option lines, answer marks at the buttons (places match Skyblocker and Odin).
- Rare room alert and its share line: sent only by the player's key press.
- Teammate outlines and distances: real players only, hidden by walls, released without a team.
- Frozen Treasure marks: only items in sight, checked again on every read, released outside the cave.
- `EncasedItems`, `EntityCapture` and `MobState`: lists are emptied with the rest; a failure turns off only this reading.
- `GhostBlocks` and `WorldShapeRenderer`: without a texture the boxes are filled instead.
- Saved storage pages: version 1 is still read, damaged text is dropped, half-changed menus are skipped.
- Stored items in net worth: profile switch, warp and restart keep to the right profile; an item with its own id counts once.
- `ShareOffers.whenIdle` and `ShareRegistry`: a press shortly after a line went away only shows the new one.

## Needs a live check or a decision

- The three reference mods name three different ceiling blocks. If Hypixel moved the ceiling, nothing is hidden (safe), but the
  marks still work from any block. `/sbu playtest` has the Livid step.
- If the real Livid has the colour that the ceiling already shows at the start (red in SkyHanni and Odin), no block changes and
  the finder keeps waiting. SkyHanni and Odin assume red from the start. Not changed: it needs a recording of the start.
- Whether names change with the ceiling in Master mode is still unknown.
- "Oldest" on the net worth card now follows the storage page that was opened longest ago. That is right, but it can show a
  large number for a Backpack that is never opened.
