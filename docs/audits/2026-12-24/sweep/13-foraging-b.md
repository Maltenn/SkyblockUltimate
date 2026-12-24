# Sweep 13-foraging-b: foraging, classes I to Z

Each test failed on the old code and passes now, except where the row says guard.

| Fault | Fix | Test |
| --- | --- | --- |
| A lasso click just before the REEL tag was read showed "Too early", and the catch the game then confirmed was not counted. | Capture chat for the same creature within three seconds turns the early click into a catch. An earlier, really early click stays counted. | `LassoHuntTest.aCatchTheGameConfirmsWasNotTooEarly`, `anEarlierEarlyReelStaysCounted`, `anotherCatchDoesNotExcuseAnEarlyReel` (guard, also passed before) |
| With `any_tree` on, another player's tree that fell nearby counted as yours. | Only a tree that named you or a number of cutters counts when its tag disappears. Chat still confirms the rest. | `TreeProgressTest.anotherPlayersTreeIsNotYours` |
| "You caught an a Shinyfish Shard!" was listed as "a Shinyfish", without a price. The line is an example in SkyHanni's AttributeShardsData.kt. | The pattern takes a doubled article. | `ShardLinesTest.aDoubledArticleIsNotPartOfTheName` |
| `/sbu tracker reset foraging_shards` left the old shards on the card. | The list follows the reset. | `ShardTrackerTest.theResetCommandClearsTheListToo` |
| The tree and Throwing Axe session values kept old counts after a tracker reset. | Both read the tracker. | `TreeProgressTest.theResetCommandShowsOnTheNextTree`, `ThrowingAxeTest.theResetCommandStartsTheCountAgain` |

## Read without a fault

Park quests, Sweep, Safari, round guide, Tree Gifts, tree and tool sounds, wood rates, sell source, Queen Ant, plants, Phantoms,
refill, the shard card and levels, trap reading, the lottery, Lotum frogs, Terracotta, the temple, shulker colours, Invisibugs,
and the lasso bar, owner and card.

Not read in full: the helpers `AxeCut`, `AxeSight`, `AxeFlight`, `BugTrail`, `BugFilter`, `DailyRoll`, `HotfPerk` and `HuntPlaces`.

## Found, not fixed

- The Safari checklist hears captures only while the Shards feature and its `capture` source are on, and skips ignored shards.
  The docs say to keep Shards on.
- The Lasso card works on Galatea and Torrhus Canyon only.
- `FishingPatterns.CATCH` in `api` takes one article, so it reads the same doubled article as "a Shinyfish Shard". Outside this area
  and not tested here.

## Only live Hypixel can settle

- **Lasso:** click as REEL appears. Does the catch line come within three seconds, and does the card say caught?
- **Given critters:** SkyHanni reads "You have been given a ...!" as a shard. Does a CAPTURE line come too? If not, we miss it.
- **Safari:** does a plain "You caught a ... Shard!" line appear there? Our checklist counts capture lines only.
- **Other trees:** turn on `any_tree` and stand by another player's tree. What does its cutter line say?
- **Wood rate:** put logs from the inventory into the sacks. Does a [Sacks] line come? Then those logs count twice.
