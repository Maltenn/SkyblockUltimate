# The changed guides against the mod, and what the other mods released

## Guides changed in PRs 1509, 1520, 1526 and 1527

| Guide | What the mod says about it | Verdict |
| --- | --- | --- |
| Sea creature XP (17.5 per level) | No feature shows or counts XP per creature. | nothing to correct |
| Trophy Frog certain catches (50 and 150, Common Frog 100 and 300) | `FrogBook.limit` has the same numbers. | agrees |
| Hoppity pity (500 and 2,500; Hitman eggs and bought rabbits count) | The mod has no counter for it. | nothing to correct |
| Rabbit Barn (+2 per level, price from the menu) | `BarnSpace` reads the price in the menu and adds 2. | agrees |
| Chocolate and Time Tower charges are lost on a prestige | The card only says when a prestige is ready, nothing about losses. | the guide's warning is an idea, its source is players' posts of 2024 |
| Auction time fee | See [r20-manager-runs.md](r20-manager-runs.md). | agrees |
| Listing fee at exactly 10M and 100M | `AuctionFees` had 2% for both, the Archfiend Dice ledger its own copy with 2.5% at exactly 100M. | the ledger uses `AuctionFees` now |
| Bazaar limit (counts when placed, both sides, one order up to a cap) | `BazaarLimit` counts on the setup line, both sides, up to 2,147,483,647 per order, and a cancel gives nothing back. | agrees; the cap keeps SkyHanni-REPO's number, the wiki's 1B is marked for confirmation |
| Dark Auction (400,000 coins, Ironman may enter) | `AuctionEntry` asks for 400,000 and turns no profile away. | agrees |
| Diana, mayors, calendar | Come from the live election and the clock, no date of the guides is in the code. | nothing to correct |

[economy-minions.md](../../game/economy-minions.md) has the time fee formula and the 10M step now.

## Other mods, 2026-12-26

| Mod | New since the last check | Shared fault |
| --- | --- | --- |
| SkyHanni | 4 commits to 391e6ec90, no release after 9.10.0. One fix: the shared corpse line named the wrong type. | no: ours names the corpse it found |
| Feesh | 1 commit to 270831e: 999,999,999 was written as 1000M. | no: `ShortNumber` moves to the next unit |
| NotEnoughUpdates-REPO (data) | 12 commits to 13ac585c: the Speckled piece in the Mithril equipment recipes, Haste Talisman as the first step of its family, Sven Packmaster to tier 5, pet numbers, portal places. | no: we had the first three. The pet numbers we use (Phoenix, King of Kings) and the warps did not change |
| Skyblocker, SBO, Skysoft, Odin | nothing | |

**New feature, not built:** SkyHanni can hide particles within 1.5 blocks of the eyes in first person.
