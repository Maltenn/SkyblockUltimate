# Review of PR 1262: core, combat, foraging

2026-12-23, after it merged (dd269bdb9). Old and new code compared for every changed method in `core`,
`features/combat` and `features/foraging`. In `bench` only the scenes and limits were read.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Attributes (`AttributeBook`) | A shard that says the same is saved again once an hour. A warp loads the save, so the time of the last look went back by up to an hour: the Diana gear panel said "59m ago" for a menu read just before the warp, and could add "stale" an hour early. Levels and the Attribute panel were right. Low severity | The page times are saved exactly. With every page read, no shard counts as older than the oldest page. Nothing more is saved. Test: `aWarpKeepsTheTimeOfTheLastLook` |

With some pages unread the age can still be up to an hour too old after a warp; the oldest shard decides it then anyway.

## Checked and right

- **Render limits.** The client tick reads the limits every tick in SkyBlock and drops them outside it, so a stopped
  feature's limit goes with the next read, within a tick as before. No code outside the class uses `version()`, and
  there is no listener. Another thread gets the last merged set, never a half-made one. Two valid rules always merge
  into a valid one, so the merge cannot fail in the render hook instead of in the feature that set the rule.
- **Slot marks.** Every place that dropped remembered marks still does: a new menu, a provider added or removed,
  `refreshMarks`, once a second. Order, `addFirst` and providers that come or go while a slot is asked are as before.
- **Kuudra build.** Same piles, percent and helpers; a corrected pattern forgets the texts. A kept shape is only used
  for the same place, percent and colour.
- **Deployables.** Without a stand now or before, the skipped part did nothing. The two matchers are never used at once.
- **Faction quests.** Fetch counts are the same for the names asked for, also when the inventory comes before the tab
  list or a sack changes. The first reading after a warp is still silent.
- **Mob health.** A reused entity id with another name or level, a forgotten family and a cleared book look the family
  up again. Label place, percent text (0 to 100), nearest tag and the 10 second limit give the old answers.
- **Attributes, Fusion, Hunting Box.** Leaving for another menu still closes the views, the same menu after another one
  is shown again, and title patterns follow corrections. The kept level table is dropped when any field of a shard changes.
- **Bench.** The old limits, scenes and assertions are unchanged; the new scenes run after them and fail when they
  measure nothing.

Not checked: the game itself and live Hypixel. The bench was read, not run.
