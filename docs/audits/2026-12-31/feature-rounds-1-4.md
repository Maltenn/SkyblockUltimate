# The pages of feature rounds 1 to 4, reviewed

Kits, dyes, item comparison, `/sbu earned`, `/sbu minions`, `/sbu clean`, drop chances, `/sbu skill alchemy|carpentry`,
`/sbu recipe @profit`, the sources in `/sbu buy`, `/sbu colors` and the game language: read in code and played on paper as a new player,
in the middle, late, on Ironman, and after a year away. Nothing here was seen on the live server.

## Fixed

Each one has a test. The clean out and dyes ones were tested before or beside the fix, the price notes after it.

| Page | Who | What was wrong | Now |
| --- | --- | --- | --- |
| Clean out | everybody | A piece the Museum misses was *Donate* although nobody knew its price, also in the first seconds of a session. Donating cannot be taken back. | Your call: "Museum misses it, price not known" |
| Clean out | mid, late | Two copies of one item both said *Donate* | One goes to the Museum, a soulbound one first |
| Clean out | late | An armor set was held against the resale limit piece by piece, `/sbu museum` takes the whole set. A mate in an unusual color counted as free to give. | The sum of the set; such a mate keeps the set out |
| Clean out | Ironman | Every dungeon drop without upgrades was *Salvage*, because its value was taken as 0. The marks in the Salvage menu said to keep the dear ones. | Both go by the market value. Without a price, or before an unused item has waited, it is never salvage |
| Clean out | everybody | One listing far below the usual price made a dear item salvage, a donation or a cheap sale | "Price far below usual", your call |
| Clean out | everybody | Bait, arrow poison and Booster Cookies in sacks and chests, known by name only, were *Sell on the Bazaar* | "You use it up", kept |
| Clean out, minions, skill levels | returning, offline | Old prices looked like today's. The skill page said "Nothing found at today's prices" with none loaded. | The page says "No prices yet" or how old they are |
| Crafts that pay | returning, offline | Listed profits from prices hours or days old | Empty from one hour on, with the age |
| Dyes | Ironman | The Price tab was sorted by market prices it does not show | By name, under "No price" |

## Checked and fine

| Page | What was looked at |
| --- | --- |
| All | A profile switch or a warp: what is kept is kept by profile, and the pages let go of the old one when the profile id is cleared |
| Kits | Worn and carried items, pages never opened, an item in two places |
| Clean out | Chests and pages without lore say that upgrades are not known; days of playing only make an item younger when in doubt |
| Item comparison | Nothing worn, equipment not seen, pinned item, silence when a change cannot be weighed |
| `/sbu earned` | First hour, one lucky find, session against 60 days, the goal on NPC prices |
| Drop chances | Magic Find per profile, its cap, no progress where a meter decides, the Rift left out |
| Dyes | Meter, own drops and Vincent's guide are not counted twice; a new year asks for the new ones |
| Skill levels, crafts, minions | Prices that move with the amount; no shop recipe in our data has a requirement, so reading it in only some pages changes nothing today |
| Minions and `/sbu earned` | Two readers of the bank text: same result for every form the tab list pattern has examples of |
| `/sbu buy`, `/sbu colors` | Sources and trips; unusual colors without a claim about their price |
| Game language | Only whole lines are replaced, unread lines stay as they are, a file that cannot be written says so |

## Left open

| What | Why |
| --- | --- |
| Skill levels on Ironman count a material that has only a shop price at that price, the minion planner says "No price" | Each says what it counts. One rule for both belongs in a round of its own. |
| `MinionUpgrades` divides a crafting cost by the output of the first recipe, not of the cheapest | No effect: every upgrade in the list gives one |
| "Price far below usual" also shows for an item whose price really fell by a third within three days | Asking is the safe side; it goes away as the average follows |
| Whether players understand "Your call" and the reasons beside it | Needs a player: step in the live playtest |
