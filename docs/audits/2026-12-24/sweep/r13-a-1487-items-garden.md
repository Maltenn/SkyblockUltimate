# PR 1487 (rival mods, round 16): Items and Garden

| Where | What was wrong | Now |
| --- | --- | --- |
| `SlotLock`, per profile | A slot locked in the seconds after a warp said "Locked" and was open again once the profile id came. In the first seconds of a session it changed the shared set instead. | It waits and joins the set of the profile that arrives |
| `RecipeSteps` | One held block counted twice: taken apart to make "another" one. An item could also be "crafted" from itself, with a made-up profit. | Nothing is made from itself |
| `RecipeSteps`, order | "First 2x Rod, Then 1x Bar" although the second rod needs that bar | Every part is listed before what needs it |
| `RecipeSteps`, amounts | "First 3x Plank" meant three crafts, which give twelve planks | The line says how many items come out |
| `Carrolyn` | "Enough" was said again after a warp (the inventory comes before the sacks) and when a sack message was late | Waits for the profile; starts over only once less than half is left |
| `PestClock.repeat` | With the repeat on, a cooldown that started over (other gear) kept saying "Pests can spawn in 177s" for up to a minute | A cooldown of more than a minute ends the warning |
| `CropMilestones` | A count saved before this version, or read before the profile id, had no tier or an old one in the profile viewer until that crop was farmed | The tier is saved with the count when the profile comes |
| `AlertList` | An alert with the largest volume or amount that can be typed vanished when saved | It is read again |

Each has a test that fails without the fix.

## Checked, nothing to fix

- Price alerts: old saved lines load, a thin or unknown market waits, a warp does not repeat, the history is capped.
- `FarmingRate` coins: priced per crop harvested, nothing while standing still, nothing while trackers are paused.
- `MilestoneAlert` goals: goals per crop win over the shared one; one word per crop and tier, also after a warp.
- `SlotLock`: the switch off and on again brings each set back, and the shared set is not changed by a profile's own.
- `EvolvingProgress` card, `StorageBrowser` tag line, `GardenLevel` label.

## Needs a decision or a live check

- Carrolyn: the mod does not know which crops were handed in already, so a second 3,000 of the same crop is news again.
- `/sbu cropgoal wheat off` answers "No goal for Wheat" while the shared goal still counts for it.
- After an alert's price is changed, the editor still says "went off 3h ago", which was at the old price.
- "Crafting parts first" looks four crafts deep, so a high minion tier from raw items is not found.
- Live: with a lock per profile on, warp, lock a slot at once, and see that it is still locked ten seconds later.
