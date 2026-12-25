# Rounds 12 and 13 (PR #1443): items, world, mining and garden

Read as a diff against `2f0cd9b10`, main sources only.

| Fault | Fix | Test |
| --- | --- | --- |
| Pin key over a sack item whose id has a colon (Lapis Lazuli is `INK_SACK:4`, Cocoa Beans `INK_SACK:3`): it said "No room for more than 12 pins" and pinned nothing, even on an empty list. | Such an item is pinned by its name, which the pins already understand. | `SackPinsTest.theKeyPinsAnItemWithAColonInItsId`, seen failing on the old code |

## Suspected, not tested

- Equipment values (`Equipment.value`): opening the menu while there is no price yet replaces a saved worth with 0. The card then
  shows the lowest BIN of a plain copy until the menu's items change or it is opened again.
- Shop rates (`ShopRates.quote`, garden): when one material has no price, the breakdown says "no price" for the others too.

## Checked, no fault

- Setting the spawn from the plot map: menu panels are rebuilt once a second, so "Click again" does not stay after its three seconds.
- Corpse coordinates for the party are whole numbers before they are cut, also below zero. The mineshaft line is offered again in the
  next shaft of the same kind, because a new world clears what was sent.
- Farming Fortune sets its last crop before the first refresh.
- Saved formats of storage, equipment and accessories still read what older versions wrote.

## Not read

- Tests, bundled data and licence files of this pull request.
- World: the last lines of the diff (end of `FairySoulShapes`, `SoulBook`).
- Items was read once, as a diff and quickly; classes around the changes were opened only where something looked wrong. No recording
  or reference mod was consulted for the new text patterns.
