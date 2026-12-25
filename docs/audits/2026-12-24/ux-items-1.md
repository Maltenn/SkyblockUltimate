# Usability: items, first half (#1375)

`items.accessories` to `items.guardian_check`, read as a player who never opened the docs.

## What was confusing

- **Jargon and bare symbols.** `?`, `~`, `p3`, `×5`, `Typical (3d)`, `short 50`, `Points 3`, `Depth`, `37%+`.
- **Ages without a word.** `3m` could be an age, a wait or a duration.
- **Bazaar and auction names.** "Orders", "Fill", "Flips" and "Browser" said nothing on their own.
- **Colour alone.** Green, red and orange tints in Manage Orders and the salvage menus.
- **`/sbu look`** alone, or with a wrong word, did not say what it can do.

## Before and after

| Where | Before | After |
| --- | --- | --- |
| Auction tooltip | 20% under 3d (1.2M) | 20% below usual price 1.2M |
| Auction deals card | -20%? · 5m · p3 | about -20% · 5m left · page 3 |
| Bazaar fill card | Read / Queued / Unknown | Exact / In the queue / No estimate yet |
| Outbid line | Outbid · Wheat · top 5.3 | Outbid · Wheat · best price now 5.3 |
| Join line | Orders ready · 1 | 1 Bazaar order ready to claim |
| Market panel | Refresh 1:40 | Prices update in 1:40 |
| Chocolate Shop | Balance worth · ×5 | Your chocolate · buys 5 |
| Essence shop | All tiers · short 500 | All levels · 500 missing |
| Salvage tooltip | Salvage: safe (~12k) | Safe to salvage, worth ~12k |
| Pet Exp Sharing | 37%+ | at least 37% |
| Fame | = 13M Bits, ~1,060 cookies of Bits | Spend 13M Bits, Bits from about 1,060 cookies |

- Order marks also carry a tick (filled) or `!` (outbid), and items to keep a gold `K`.
- `/sbu look` alone or with an unknown word now answers with one line and an example. Its errors say what to do.
- About 100 setting names and lines are plainer. "0 is off" moved from names into the line below.
- 22 new search queries, and search words for 18 features.
- Two broken links to the Chocolate Factory section in the docs work again.

## Overlap

Nothing was merged. Each feature answers its own question, and the names now say which:

- Bazaar order marks (tint in the menu), Bazaar order alerts (card and lines), Bazaar fill estimate (how far, how long).
- Auction deals (ranking while browsing), Auction comparison (one listing), Auction listing price (your own sale).
- The auction summary still steps aside while the Auction deals card shows.

## Left, and why

- Defaults: none changed.
- City Project and Coral's panels keep short labels (`Total`, `+ Shopping list`): their panel is 18 letters wide.
- `Est. value` stays: the item tooltip in the other half uses the same words.
- Nothing was looked at in the running game. The longer lines passed the width tests that exist, but not every card has one.

## Needs a change outside this area

- `NoteHost` (platform) prints the raw `hud.*` key for a card without its own name. The HUD editor falls back to the feature name.
- The guided playtest (`playtest.json`) says "Auctions Browser card" and "Flips card". They are now "Auction deals" and "Bazaar flips".
- `items.cookie_bits` and `everyday.bits` both show Bits. A choice for Marc: one card, or both as now.
