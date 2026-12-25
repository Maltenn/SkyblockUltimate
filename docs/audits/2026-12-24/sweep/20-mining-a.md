# Sweep 20: mining, classes A to G

Every class in `features/mining` whose name starts with A to G, and the helpers they call.

## Fixed

| Fault | Fix | Test (failed before, passes now) |
| --- | --- | --- |
| `mining.gem_profit`: gems bought in the Bazaar or taken out of an Ender Chest or backpack in the mines counted as mined. Five Flawless gems for the Forge showed as millions of profit. | What is new in the first inventory reading after a menu is not mined. Sack withdrawals still balance in either order. | `GemProfitTest.gemsTakenOutOfAMenuAreNotMined` (`takingGemsOutOfTheSackMenuKeepsWhatWasMined` guards the sack orders) |
| `mining.forge`: the same 30 second item (Bejeweled Handle) started again right after collecting stayed on "Ready" and gave no second alert, because its end was within 90 seconds of the last one. | Once the tab list itself said "Ready!", a time in that slot is a new process. | `MiningTest.theSameShortItemAgainIsANewProcess` |

## Read without a fault

Zone borders, breakpoints and block table, carpets, chests (book, sounds, rewards), cold, commissions, their targets, places
and route, corpse profit, compass geometry, Fetchur, Flowstate, fossil profit and solver, goblins, gem prices, Cult schedule.

## Seen, not changed

- `foraging.wood_rate` reads the inventory the same way as gemstone profit did, so logs taken out of a menu probably count as
  chopped. Not tested, other area.
- `mining.nucleus` without the Crystals tab widget forgets found and placed crystals in another lobby, although the game keeps
  them. A test expects this (`partyOnlyAndLobbyIsolation`), so it needs a decision.
- `CompassSolver` names the place by zone only. Skyblocker gives no name when that region's crystal is already found. Where
  the compass points then is not known here.

## Only live Hypixel can settle

- Buy one Fine gem in the Bazaar in the Crystal Hollows with a drill in hand: the Gemstones card must not move.
- Forge a Bejeweled Handle twice in a row in one slot: two "ready" alerts, and the countdown in between.
- Does the Forges widget show seconds, or whole minutes rounded down? With minutes the alert can come up to a minute early.
- Use a Wishing Compass in a region whose crystal you already have: where does the trail lead?
