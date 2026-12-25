# Sweep 14a: Garden, classes A to H

Every test below was seen to fail on the old code and pass on the new. `:features:garden:test` is green.

| Fault | Fix | Test |
| --- | --- | --- |
| The contest widget says "Melon Slice", so a crop list with Melon never warned, and spray, bait and disc advice missed Melon contests. | `ContestWatch` uses the name Melon everywhere. | `GardenTest.aMelonContestWarnsAMelonFarmer` |
| During a contest the Garden card called its crops "Next contest". | The row says "Contest crops" while one runs. | `GardenTest.theCropsOfARunningContestAreNotTheNextOnes` |
| Harvests in the seconds before the profile id after a warp replaced the saved count of a crop whose collection was never opened. The farming weight fell to almost nothing. | They are added to the saved count. | `FarmWeightReplayTest.farmingBeforeTheProfileIdKeepsTheWeight`, `FarmWeightInputsTest.harvestsBeforeTheProfileIdAddToTheSavedCount` |
| With a long lead (60 minutes) and a base tank (100 minutes) the low Composter warning came once and never again. | It rearms half way from the lead to a full tank when that is less than twice the lead. | `ComposterCostTest.aSmallTankRearmsALongLead` |
| The first crop after a pause counted the pause as farming: an ETA of days, and that pace was saved and spoiled Fastest and Best crop. | A pause of 20 seconds starts a new window. A pace replaces a measured one only after 10 seconds of farming. | `CropMilestonesTest.aStrayCropAfterAPauseIsNoPace` |
| A Garden Desk opened before the profile id after a warp was thrown away for the older saved level. | The newer reading stays and is saved. | `GardenLevelTest.aDeskOpenedBeforeTheProfileIdStays` |
| Farming Fortune pages read before the profile id were lost. | They are read into the profile's book when the id comes. | `FortuneTest.aMenuReadBeforeTheProfileIdIsKept` |

The Melon Slice name comes from Skyblocker's contest widget, the header of a running contest from SkyHanni's.

## Read without a fault

Angles, bait guide, Best crop, blocks per second, Composter inputs, levels, quotes, upgrades and cards, contest rewards, claims, medal
book, pace and cards, crop blocks, Crop Fever and its effects, crop ranking, Desk pests, DNA Analyzer, drops per block, farming income,
farm lanes, farm start, farming weight tables and cards, farming tools, Harvest Feast, Fortune helpers, disc, quiet sounds, shops, tab
helpers and Greenhouse.

Not read to the end: `ContestMedals`, `FarmLaneWalk`, `FortuneSnapshot`.

## Seen, not changed

- Composter profit and upgrade payback use Bazaar prices on Ironman, Stranded and Bingo too. The doc only describes Bazaar prices: a decision.
- Unclaimed contests that moved to page 2 are missing from the count until page 2 is opened.
- Greenhouse diagnosis and Harvest Feast menus read before the profile id are lost.
- A Composter lead longer than a full tank warns once.
- "Breaks not seen" can show for a few seconds after you stop farming. A test asks for it.

## Only live Hypixel can settle

- Contest crop name: set `garden.contest.crops` to Melon and wait for a Melon contest. The warning must come.
- Running contest: look at the Garden card during one. It must say "Contest crops".
- Guest visit: visit another Garden and look at the Garden card. Does it show that player's numbers as yours?
- Profile id delay: warp to the Garden, open the Desk at once. The Garden level row must show the page's numbers.
