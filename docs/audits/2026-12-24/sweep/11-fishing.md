# Sweep 11: fishing

All of `features/fishing`, 2026-12-24. Every test below failed on the old code. The whole module passes (654 tests).

| Fault | Fix | Test |
| --- | --- | --- |
| The Topaz rod's real id is `POLISHED_TOPAZ_ROD`, our list had `TOPAZ_ROD`. Holding one gave "Water rod in lava" and no lava view or trophy spots. Elle's rod was missing too. Both ids are in the public item list with "Lava Rod" as their first line. | Both ids added | `RodKindTest` |
| A player who synced the collection at Odger still got "New: Moldfin BRONZE" for a tier Odger had shown. The chat line said "dup" at the same time. | The fishing panel learns the tiers Odger showed, also from earlier syncs | `TrophyCollectionFeatureTest` |
| After a profile switch the inventory arrives before the profile id. Trophy frogs in it were saved to the old profile, with a "New frog" title. | Items wait for the profile id | `TrophyFrogsTest` |
| Every further Diamond frog was titled "New frog". | It now reads "Common Frog DIAMOND" | `TrophyFrogsTest` |
| The Lootshare card said "40% of damage" for 40% health left, and "players in range" for a count of creatures. | "40% health", "creatures in range" | `LootshareRangeTest` (one old expectation held the wrong word) |

## Read without a fault

All other classes in the module. Checked and fine: bait, bottle, Moby-Duck, junk book and trophy readings after a
warp (the client sends the inventory again when the profile id arrives), area coins across warps, and the claim
window for rare creatures.

Not read: the bundled CSV lists, the language files and most existing tests.

## Seen, not changed

- `fishing.rare_catches` counts a Double Hook as one, the session panel as two. The docs do not say which is meant.
- Another player's Treasure Dye within ten seconds of your own treasure counts as yours. The docs say so already.

## Only live Hypixel can settle

- Hold a Polished Topaz Rod in the Crystal Hollows lava: no "Water rod in lava", and the lava view turns on.
- Catch a rare creature: is the chat line ever later than its body? Then it would show as "nearby" and not as yours.
- Switch to a profile with trophy frogs in the inventory: the Frogs card counts them there only.
