# Is every recommendation right? Combat, dungeons and Diana (#1568)

The advice of `features/combat`, `features/dungeons` and Diana in `features/world`, traced by hand in the code with an early, a
middle and a late player, plus Ironman where coins appear and the odd states (nothing read, no price, maxed). The right
answer comes from [our guides](../../game/guides/README.md) unless the row says otherwise. The fixed rows have tests that failed before the
fix, except sell or salvage and the `+1` at Croesus, which share the tested fee code; the other rows were read, not newly tested. Nothing here was checked on the live server.
**Verdicts:** right · fixed · says less now · open (only the live game can answer).

## Fixed

| Where | Player | Right answer | What we said | Verdict |
| --- | --- | --- | --- | --- |
| Kuudra keys: right to buy | 12,000 with the Barbarians, 1,000 with the Mages, Mage today | Hot at most: the Emissary looks at his own faction ([crimson-isle.md](../../game/guides/crimson-isle.md#reputation-titles)) | "Can buy 1" for Infernal | fixed |
| Kuudra keys and chest profit: price before the shop was opened | 12,000 reputation | Infernal 2.4M (20% off) | 3.0M, so a chest worth 2.7M after the key was a "skip" at −300k; it is +300k | fixed |
| Kuudra keys: saved price after a new title | Read at 1,000, now 12,000 | 2.4M | 2.85M until the shop was opened again | fixed |
| Slayer, "Full in" of the RNG meter | 40 Tier III bosses, then Tier IV, 45,500 XP to go | 91 bosses (500 XP each) | about 415, and hundreds of bosses later still too many | fixed: counts what the last boss gave |
| Kuudra chest: profit, best, skip | Drop for 3.03M at the Bazaar, key 3.008M | Loss of 16k after 1.25% tax | Profit of 22k | fixed: sales after fees |
| Kuudra chest: sell or salvage | Armor on the Auction House against essence | Compare both after fees (Bazaar 1.25%, Auction House 2% to 3.5%) | Compared both before fees | fixed |
| Dungeon chests: profit, best, with key, `+1` at Croesus | Drop at 2.01M lowest BIN, chest 2.0M | Loss of 30k | "Best", profit of 10k | fixed: sales after fees |
| Kuudra chest: essence bonus of the pet | Common or Uncommon Kuudra Pet | 0%: the perk starts at Rare since patch 0.24.2 ([kuudra.md](../../game/guides/kuudra.md)) | Up to 10% and 15% | fixed |
| Slayer levels: fees to the next level | Zombie, Spider and Wolf at VII | 4% less ([slayers.md](../../game/guides/slayers.md)) | Full price | fixed |
| Diana odds and gear ranking | 500 Magic Find and more | More does nothing: cap 500 since patch 0.27.3 ([diana.md](../../game/guides/diana.md)) | Chances and gains went on rising | fixed |

## Slayer and Bestiary

| Advice | Player | Right answer | What we say | Verdict |
| --- | --- | --- | --- | --- |
| Slayer levels: cheapest tier in green | Zombie IV, VII, VIII | Highest open tier; Tier V only from level VII | Same; locked tiers are left out | right |
| Slayer levels: Aatrox | Any | Half price, 25% more XP | Same | right |
| Slayer profit, per tier and hour | Middle, late | Loot minus the fee that was really paid | Same. Loot counts before the 1.25% tax and no verdict hangs on it | right |
| Slayer: next boss, spawn soon, wrong mob, wrong place | Any | Combat XP left; mobs of that line only | Same | right |
| RNG meter: 90%, full, no drop chosen | Any | From the stored XP | Same | right |
| Slayer rewards still to claim | Early | By level reached | Same | right |
| Bestiary: cheapest tiers | Early, late | Fewest kills to the next tier, brackets of patch 0.28 | Same; five corrections are kept in the build tool | right |

## The End and the Crimson Isle

| Advice | Player | Right answer | What we say | Verdict |
| --- | --- | --- | --- | --- |
| Zealots: kills to the next Special Zealot | 0, 200, 399 kills | Sure on the kill after 400 without, 259 on average | Same | right |
| Dragon weight, place and what it opens | 0 to 8 eyes | 300 to 70 for the place, 100 per eye, up to 100 for damage | Same | right |
| Dragon profit | Eyes bought or found | Loot minus the eyes placed | Same, before tax | right |
| End Stone Protector weight | Any | Core from 250 | Same | right |
| Draconic Altar estimate | Middle | A range, not a promise | A range | right |
| Ghosts, Vanquisher: kills and chance | Any | From the player's own count; Vanquisher at 750 at the latest | Same | right |
| Blaze: which dagger | Any Blaze tier | The attunement in the name tag | Same | right |
| Crimson quests: next quest, reputation left | Early, late | 1,000, 3,000, 7,000, 12,000; either faction opens a Kuudra tier | Same | right |
| Dojo: rank and points to the next | Any | Ranks from the total | Same | right |

## Kuudra

| Advice | Player | Right answer | What we say | Verdict |
| --- | --- | --- | --- | --- |
| What a key still needs, Buy rest | Middle | Material, 2 stars, coins | Same; bought parts at the buy price | right |
| Key cost on Ironman | Ironman | Coins alone, no market | Same | right |
| Kismet Feather | Any | Lowers the profit, never turns a good chest into a skip | Same | right |
| Arrow poison, "Shoot Kuudra", stun | Basic and Hot | No bows and no stun: load the Ballista | Same since batch 10 | right |
| Crate priority, perks to dim | Each role | By crate and role | Same | open: the crate table is Odin's |
| Armor essence by star | Middle | Not in Hypixel's list | Marked `~` | open |

## Dungeons

| Advice | Player | Right answer | What we say | Verdict |
| --- | --- | --- | --- | --- |
| Score, what is missing for S and S+ | F1, F5, F7, M7 | 270 and 300, secrets needed 30% to 100% | Same | right |
| Next floor: level, clears, gear | Catacombs 5, 24, 36 | Entry level and the floor below | Same | right |
| Class and Catacombs milestones | Any | XP left by floor played | Same | right |
| Second chest: buy a key or not | Middle | Only when it beats the key | Same, with the player's own margin | right |
| Key and feather on Ironman | Ironman | Nobody buys them | Cost 0 | right |
| Catacombs RNG meter | Any | Score per run by floor | Same | right |
| Party Finder marks | Early | Level asked, class free | Same | right |
| Role and Next card | Each class | From the guides, not yet played ([#1365](https://github.com/Maltenn/SkyblockUltimate/issues/1365)) | Same | open |

## Diana

| Advice | Player | Right answer | What we say | Verdict |
| --- | --- | --- | --- | --- |
| Odds per creature | Each Griffin, 0 and 30 Tracking | Weights of the wiki, Tracking lifts the rare ones | Same | right |
| Loot share chance | Any | A fifth | Same | right |
| Gear ranking: coins per +1% | Middle, late | Fewest coins for a point; what is owned is left out | Same. Mythic Griffin stands first without a number | right |
| Gear ranking on Ironman | Ironman | By gain, no coins | Same | right |
| Magic Find left outside gear | Early | Cookie 10, Combat 20, Pet Score 13 | Same | right |
| Crown of Greed, Crown of Avarice | Any | Avarice gives +1 per digit | Same; Greed is never offered over Avarice | right |

## Compared with the other mods

SkyHanni and Skyblocker value chests before fees. SkyHanni gives no essence bonus to a Common or Uncommon Kuudra Pet, as we do now;
Skyblocker still has the older table.

## Only the live game can answer

1. Does the Emissary of the current faction refuse a key while the other faction has the reputation?
2. Do keys follow the 5, 10, 15 and 20% steps for every tier?
3. Which bonus does the lore of a Common and an Uncommon Kuudra Pet name?
4. How much essence does armor with stars give in the salvage menu?
5. Does the 4% discount of Slayer count together with Aatrox as a product (48% of the price) or a sum (46%)?

## Not traced with numbers

Trevor, Arachne, the Matriarch, the Ashfang and Magma Boss calls, deployables, Fresh Tools timers and the kills check of Slayer quests, the order of puzzle and
terminal solvers, blessings, rare rewards, the run log, essence shops and the planned route between burrows.
