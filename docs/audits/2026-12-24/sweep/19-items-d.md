# Sweep 19-items-d: features/items, classes S to Z

All four new tests are in `ItemsWarpTest` and failed on the old code first. Full `:features:items:test`: 1,591 tests, green.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. After a warp the profile id comes seconds late. A `[Sacks]` summary in that time was dropped by Sack contents, Pinned sacks and Sack watch, and the old count stayed up as if exact. | Such summaries wait and are counted, with their own time, once the profile is known. A change to another profile drops nothing onto the old one. | `sackChangeBeforeTheProfileIsKnownCounts` |
| Low. A sack opened in the same seconds was never read by Sack contents and Pinned sacks unless its contents changed again. | The open menu is read once the profile is known. | `sackOpenedBeforeTheProfileIsKnownIsRead` |
| Low. In the same seconds Sack changes showed Hypixel's line and our own short line, and the change was missing from the 10 minute window. | It goes on with the last profile's state until the id arrives. | `sackLineBeforeTheProfileIsKnownIsNotDoubledAndStaysInTheWindow` |
| Low. With Sack contents switched off, Pinned sacks and Sack watch jumped back to old saved counts at every warp. | Their private copy lasts across warps, per profile, until the game closes. Saved data is still never written by them. | `pinsAndWatchCountOnWithSackContentsOff` |

## Read without a fault

Search, Sign layout, Storage, Wardrobe, Set and Worn books, Salvage, Supercraft, Shopping list, Shop, Sell, Slot (labels, lock,
names, text), Stonks, Stray watch, Superpairs, Ultrasequencer, Trade, Top orders, Title match, Tooltip scrolling, Tuning, Use guard,
Value, Upgrade, Star parts, Stacking, Shortbow overlay, Smooth swap, Wand preview, Wiki, XP rates, and the other Sack classes.

## Seen, not changed

- Sack changes: a summary that comes before the id of a newly chosen profile counts for the last profile's window, as the saved
  tracker already did. It is a few seconds, and holding it back would delay the chat line.
- Sack contents switched off for a while and on again: the counts look exact although changes were missed. The age shows it.
- A sack opened, then a warp inside 30 seconds: the next summary can count items the menu already held.

## Only live Hypixel can settle

- Does a sack menu ever have pages ("(2/3)")? No reference mod shows one. Check: open the fullest sack and note its title. If it
  has pages, open page 2 first and see that page 1's items keep their counts.
- How often a summary beats the profile line. Check: mine, warp at once, and compare the Pinned sacks count with the sack.
