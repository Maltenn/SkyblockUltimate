# Second round 04: other people

Guests, co-op members, bystanders and what they type. Every fix has a test that failed on the old code. Nothing was checked on the live server.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| **High.** On another player's Garden the tab list is the owner's. Their pests, full traps, stopped composter, visitors, milestones and level were shown, announced and partly saved (visitor log, own records) as yours | `ownOnly` on `@RegisterFeature`: 20 Garden features rest on a visit, also with the HUD editor open. The tab list comes about two ticks before the sidebar title that says whose Garden it is (live recording 2026-12-14), so it waits for the title, two seconds at most | `GuestGardenTest`, `OwnGardenScopeTest`, `FeatureManagerHealthTest.anOwnGardenFeatureRestsOnAVisitAlsoInTheEditor`, `RegistrationProcessorTest.ownOnlyRestsOnAVisitAndNeedsAnIsland` |
| **Medium.** The guest title was missed when a mode symbol follows it | GUEST counts anywhere in the title, as in SkyHanni `HypixelData.kt` | `GuestGardenTest.aTitleWithAModeSymbolIsStillAVisit` |
| **Medium.** `garden.visitor_stock`: a visit to another Garden emptied your shopping list | Only your own visitors count | `VisitorStockTest.aVisitToAnotherGardenKeepsYourShoppingList` |
| **Medium.** `everyday.beacon`, `everyday.cakes`, `everyday.effects`, `garden.greenhouse`: the beacon, the cakes in a chest, the Pest Repellent and the crop diagnostics of the owner replaced your saved ones | They read at home only | `IslandBeaconTest.theBeaconOfAVisitedIslandIsNotYours`, `CakesTest.aChestOnAVisitedIslandHoldsTheOwnersCakes`, `ActiveEffectsTest.theOwnersRepellentIsNotYoursOnAVisit`, `GreenhouseTest.anotherPlayersCropDiagnosticsStartNoTimer` |
| **Medium.** `items.minion_helper`, `items.minion_storage`, `items.inferno_minion`: the owner's minions were learned as yours | Same | `MinionHelperTest.aVisitedIslandsMinionsAreNotYours` (the other two share the check) |
| **Medium.** `world.diana_loot`: any Diana mob that died in sight counted as your hunting time, and its coins, pickups and sack lines as your loot | Only an own kill (`KillCredited`) or a loot share opens the window. Coins and pickups just before a late bow credit are kept | `DianaLootTest.anotherPlayersKillIsNeitherTimeNorMoney`, `aLootShareFromAnotherPlayersKillStillCountsInTheSack`, `aBowKillCreditedLateKeepsItsCoinsAndPickups` |
| **Medium.** `world.waypoints`, `world.ordered_route`: marks and routes of your own island showed on a visited one, and `/sbu waypoint` there saved a place of that island for yours | Hidden on a visit; the command says why | `OrderedRouteTest.yourIslandsWaypointsStayHomeOnAVisit` |
| **Low.** `everyday.auctions`: opening another player's expired auction said "Auction expired" | Said from Manage Auctions only | `AuctionsTest.anotherPlayersExpiredAuctionIsNotAnnounced` |
| **Low.** Chat a player typed or pasted counted as the game's. "Alex: GULP! God Potion grants you powers for 28h!" set your saved God Potion timer; the same for mixins, a refunded gift, Grubber Stacks, a cancelled Ragnarock and a Garden visitor | These six patterns no longer reach across a sender's colon | `TypedLinesTest` |

`TypedLinesTest` keeps this out: every `chat.` and `effects.` pattern of all modules is tried with its own examples in public, party,
guild, co-op and private chat. The exceptions stand in the test with a reason.

## Read without a fault

- Far terrain and walked paths: private islands and Gardens are not kept after the visit.
- `items.island_chests`: already asks whose island it is, and waits when it is not known.
- Museum: another player's profile page is not read.
- Bacte, Ashfang, Broodmother, Vanquisher, slayer minibosses, summons and Jerries read in the code: they
  separate yours from others' by the owner line, your hits or your part in the fight. Deployables, sea creatures and lootshare: only their alerts and saves were skimmed.
- A dye or pet from a trade: a menu closes in between, so it is a move and not a gain.
- Chat patterns that name a player: skimmed for a comparison with your own name, nothing found.

## Known and left

- A God Potion line with text typed after a player's name but without a colon cannot be told from the game's. No such chat form is known.
- An auction with the same item name as one you bid on, from another seller, still shares one entry (keyed by name).

## Only live Hypixel can settle

- **Guest title:** visit another player's Garden and island. Does the title contain GUEST, and does the Garden card stay away from the first moment?
- **Co-op member:** play on a co-op Garden you did not create. The Garden card must show as usual.
- **Diana:** stand beside another hunter without hitting anything. Session time and profit must not move.
