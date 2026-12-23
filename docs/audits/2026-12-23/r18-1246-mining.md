# Eighteenth pass: PRs 1246 and 1250, mining

Every changed method in `features/mining` (38 classes) compared line by line with the version before (`81e2f7800`).

## Fixed

Nothing. No case was found where something shows, counts or saves differently in a way a player could notice.

## Checked, nothing to fix

- **`LineMatcher`:** the anchor is skipped as soon as a correction or the kill switch replaces the expression. Every new anchor is in every text its expression accepts, in the same case. Groups are always taken before the next line, and no matcher is used by two nested reads.
- **Gemstone prices:** the remembered quote is keyed by price source and sell size, and dropped on a price update and every second. A late item list or profile kind shows within a second, as the card did before.
- **HotM perks:** a remembered perk needs the same name, lore and expressions, and the lore lists cannot change. The page is written again on any changed perk, saved labels on any changed field; reset, profile change and a late profile id always write everything.
- **Commissions:** the shared reading compares all lines and the expression, and its list cannot be changed by a caller. Zone borders and gem veins skip only when the wanted set is the same in the same order; both redraw on their own timer.
- **Mining weight:** the experience saved on its own is read together with the old list, and the newer of the two wins by its time. Old saves load. Readings taken before the profile id arrives are merged and saved as before. The late-written details use the time and score of the card.
- **Fossils:** the reused lists are one per search depth, end with a zero, and the search has no way out that skips giving one back. Identical tiles in a row are skipped only when their lore is equal, so the last reading is the same.
- **Slots 0 to 35:** the inventory event never holds others, so gemstones, Fetchur, Muncher and Gourmand count the same stacks.
- **Goblin raid, cold, heat, forge, powder, pity, collections, map colours, commission labels:** same results and same order.
- **Numbers:** besides the module's own tests, 20 million random texts (commas, points, units, spaces) read the same as with the expression, and pity percentages round the same.

## Needs a live check or a decision

- None.

Not read again: mining classes these PRs did not touch, except where a changed method calls them.
