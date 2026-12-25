# PR 1503, part b: Garden, items, everyday and mining

Read at `1e9d67e57` against `463a13389`.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `Sprays` | Five seconds after you enter a plot the tab list is read once more. The tab list is seconds behind the chat, so a plot sprayed in those seconds lost its spray again, a repellent just drunk was gone, and a spray just washed off came back, until the next tab update | A spray, wash or repellent line in chat starts the five seconds again. Test: `SpraysTest.theSecondReadingWaitsForWhatTheChatSaid`, fails without the fix |

## Checked, nothing to fix

- **Bazaar orders:** orders are matched by side, product name, amount and price, never by id, so dropping the shared id loses no order. An old saved order gets its id from its name at the next price update. `BazaarReorder` looks up a missing id by name too.
- **Spray lengths:** an old save has none and is measured against the shortest Sprayonator that fits. A damaged line counts as unknown. The repellent has no bar.
- **Sun's Grasp:** gloves changed, hand filled and emptied, in the tool check and the mouse lock.
- **Pest clock:** eight pests without a cooldown line, then the line back, then one killed.
- **Omelette:** documented prices always rise, so the price of the level shown cannot be the next one. Pinned perks use the paid level.
- **Superpairs:** a captured menu holds only its own slots, so an ultra-rare in your inventory is not seen as one on the board.
- **Pet items:** both chat lines are in SkyHanni `PetStoragePatterns.kt`.
- **Loadouts:** the recording `2026-12-14-menus` has both pages. The page of one loadout is titled `Loadout 1` and shows its own power (Itchy, while Hurtful was worn). It is not of the type `loadouts`, so only the power you wear is read.
- **Compactor sizes:** still shown nowhere.
- `DropLine.dug`, `GreenhouseCode`, `PlotMapCard` and the new line in `playtest.json`.

## Open

- **Pet items:** if Hypixel sends "You removed ... from your pet!" also for a pet that is not out, the item of the pet that is out goes blank until the next pet reading. Live check.
- **Sun's Grasp:** known only after Stats & Equipment was open once, as the code says.
- **Omelette:** that the menu shows the lent level with the price of the paid one is not recorded.

## Not read

`ChatAlerts`, `MagicalPower`, `HotmCost`, `FarmingRate`, `ReorderBook`, `SkillCompactors` and `TuningOverview` only around the changed lines or where they use them. Nothing was tried in the game.
