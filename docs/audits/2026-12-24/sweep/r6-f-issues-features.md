# PR 1436, features: everyday, items, foraging, mining, fishing, garden, performance

| Where | What was wrong | Now |
| --- | --- | --- |
| Bank interest | "Since you've been away you earned ..." can arrive before the profile id. It was then counted for the profile played before, or for none on the first join. | It waits for the id and goes to the profile joined. |
| Bank interest reminder | It could fire before the profile id, when it cannot know whether this payout was already told: twice on a first join. | It waits for the id. |

## Checked, nothing to fix

Changed main code only, read as a diff: bids and listings, bank transfers, Collections, event windows by mayor, level tasks, scoreboard lines,
skill actions left, bait costs and sack loot, attribute orders, known fusions, sweep steps, Sowdust, listing fees, shop upgrades,
missing upgrades and enchantments, Flowstate, spread map, mining event times, fossil essence, pity weights, busy-island preset.

## Open

- Your auctions (`AuctionListings.read`): two equal items at one price, listed within an hour of each other but on different pages of
  Manage Auctions, count as one. The page cannot tell a twin from a listing that moved, so one end may go untold. Rare.
- Shop upgrades: if the shop sends the old "Click to start upgrade!" icon once more after the "You started" line, the exact end is lost until
  the shop shows "Currently upgrading!". Needs a recording.
- Collections: a direct change from one profile id to another drops up to a minute of counted gains. Warps save first.
