# Fourth pass: items, net worth and coupons, 2026-12-22

Scope: from PR 1008 and 1018 net worth in the profile viewer, the Inferno minion with its minion helper and
storage changes, Starlyn coupons, Dark Auction and the NPC shop change. From PR 993 the item estimate, reforge
fees, upgrade parts, slot labels, short enchantment names and cooldowns on slots. Nothing here was checked on
the live server.

## Fixed

Each has a test that failed before the fix.

| Where | What was wrong | Now |
| --- | --- | --- |
| `NetWorthBook` | The Forge's pet choice is also titled "Pets". Opening it replaced all saved pets with the few it lists. | Only the menu with the "Pets" title icon in slot 4 is read. Source: SkyHanni `PetStorageApi.kt`, `PetStoragePatterns.kt`. |
| `NetWorthBook` | A reading that had not changed kept its first age. A bank balance unchanged for days was marked as old while the tab list was showing it. The same held for worn armor and reopened pages. | What the game shows again counts as seen now. Estimates that another feature only remembers keep their age. |
| `NetWorthTracker` | `profile.networth_crossed` fired again for the same step when the total dipped and came back, such as taking armor off and on. | A step fires once until a higher one is reached. New prices, settings and warps set a new starting point. |
| `NetWorthTracker` | Readings taken before the profile ID were saved under the bare name. Another profile with the same name (second account, deleted profile) got them in its total. | Nothing is saved or loaded under a bare name. |
| `InfernoMinion` | After every warp the session's profit and fuel count were empty until a minion was opened. | They show again as soon as the profile ID is known. |
| `DarkAuction` | When the sidebar named a lot before Sirius did, `items.dark_auction_lot` fired twice. | Once. The later line only adds the starting bid. |

The older test `netWorthTabsAndProfileIsolation` switched profiles by name alone and relied on the bare-name
save. It now also sends the profile IDs, as the server does. What it checks is unchanged.

## Checked, nothing to fix

- **Inferno numbers:** all 11 tier times, the three fuel speeds, specialty amounts, the 24 hours and the 4/5 share
  match Skysoft `items.json`. The Chili, Vertex, Reaper and Apex rates match Skysoft `obtain_sources.json`,
  including what each is counted per. Fuel and pickup slots and the eyedrops cost match SkyHanni.
- **Net worth:** no double count by UUID, the worn wardrobe column, coin suffixes, the soulbound split, price modes,
  damaged saves.
- **Coupons:** tax, stacks, extra materials, shop titles and coupon ids (SkyHanni).
- **Dark Auction:** chat lines (SkyHanni), win proof, median, damaged saves, profile switch.
- **Estimates:** Silex count (SkyHanni), potato books, gem slots, stars, stand-in prices. SkyHanni takes the reforge
  fee one rarity lower on a recombobulated item. We do not need that while each stone in our table has one flat fee.
- **Slot labels, short names, cooldown marks:** order, limits, flashes, settings, restart after a warp.

## Needs a live check or a decision

- **Storage age in net worth:** the storage, museum and worn-set estimates are worked out again when prices change,
  and then count as just seen. Old storage can look fresh. Those features would have to publish when they read it.
- **Coupon cost lines** have no reference text. If they read differently live, the coupon card is empty, and the
  resale card is hidden in those shops too. Record both shops.
- **Inferno collections** are measured as storage going down while the menu is open. A compactor working at that
  moment would look like a collection.
- **Inferno drop rates** come from a wiki, not from the game.
- **Other features that read the pets menu** (`PetLevelProfit`, `MenuValue`, `FortuneBook`) also open for the Forge's
  pet choice. They were not part of this pass.
