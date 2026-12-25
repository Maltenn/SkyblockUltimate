# Options audit: items and inventory (round 14)

Option by option against the rivals' settings, for the features we already have. One 75-minute pass; what it
did not reach is listed under "Not compared" so nobody takes it for covered.

## Compared

| Rival | Options read | How |
| --- | --- | --- |
| SkyHanni `config/features/inventory` (all subfolders) | about 430 | name, description and default of each, checked against our settings and code by keyword |
| Skyblocker `UIAndVisualsCategory`, `HelperCategory`, `QuickNavigationCategory` | 208 option and group names | names only, the item ones checked against our settings |
| Skysoft inventory, storage, slots, prices, tooltips, crafting helper, profit trackers | 13 config files | field names and defaults only |

Most of it is covered or bettered already: the search for each SkyHanni group found a setting of ours for
auctions, Bazaar, sacks, chest value, pickup log, compactors, experiments, Chocolate Factory, reforges, Fann,
stats tuning, the minister and Oringo in the calendar, wardrobe, tooltips and slot numbers.

## Built

1. **Slot label corner** (`items.slot_text.corner`, More): bottom right (default), top left, top right or
   bottom left for every label. A stack keeps its count bottom right, so a label for that corner still moves
   top left; with the label top left the small book or sack letters go bottom right. Adds the experimental
   `api.item.SlotCorner` and `SlotOverlays.textCorner`. Not seen in the game yet: ask for a look at a pet, a
   starred item and an enchanted book in each corner.
2. **`/sbu buy X 128` on a listed item changes its amount**, in its place on the list. Only the same line
   again, or the name alone, takes it off.
3. **Bait Bag and Fishing Bag no longer share a net worth page.** Both titles carry no page number, so each
   replaced the other; the Bait Bag keeps pages of its own inside the Fishing bag row.
4. **Ended auctions are marked in the menu** (`everyday.auctions.marks`, on): in Manage Auctions green for
   sold or ended (coins to claim) and red for expired; in Your Bids also orange where you are outbid. SkyHanni
   has the first two as "Highlight Auctions", on by default; we had the chat line and the card only. The
   status line is the one already in the catalogue (`menu.auction.status`, SkyHanni's strings, OBSERVED).

## Open, with the reason

- **Auctions browser paging by keyboard, and scrolling through pages** (SkyHanni Page Scrolling): a key or
  the wheel would have to click Hypixel's Next Page slot. Nothing in `api` or `platform` clicks a slot of a
  server menu for the player today, and our rule says the mod never clicks. It needs a decision from Marc
  (one key press, one click, as with one command) before anybody builds it.
- **Bazaar limit after a restart**: read and tested again. The day survives a restart and a profile switch
  (`BazaarLimitTest`, two restart cases). One hole is left: trades on profile A, a restart, then a join on
  profile B that was not opened since those trades. The day is saved with each profile, and there is no store
  per player in `api.track`. Small, but it needs that store first.
- **Slot labels on a key** (Skyblocker: hold to show, press to toggle, hold to hide): ours are always on.
  Labels are cached per item in the overlay registry, so this belongs in `SlotOverlays`, not in a setting alone.
- **Hide the order owner and trade partner lines** in Bazaar orders (SkyHanni, both off by default): we have
  no recording of those lore lines; stays as the row in better-than.md says.
- **Name-only tooltips on a key** (SkyHanni Focus Mode, off by default), **NPC shop: mark what I can afford**
  and its cost lines, **favourite Power Stones**, **Museum: completed categories green**, **the chosen Beacon
  effect** and **enabled widgets in /tab**: each a small mark or switch we lack. Not built for time; none is
  on a new player's screen on day one except the last three, which SkyHanni turns on by default.
- **Chocolate Factory**: barn almost full warning (SkyHanni "Rabbit Crush"), leaderboard change in chat and a
  chosen upgrade as a reminder are missing; `/cf` guards without a Mythic rabbit, cookie or mixin too.

## Deliberately not taken

- Clicks made or changed for the player: shift-click in equipment, NPC sell and brewing, middle click in the
  Chocolate Factory, number keys for wardrobe slots, loadouts, harp notes and factory rabbits, the harp's quick
  restart, blocked wrong clicks in experiments.
- Looks our theme, HUD editor and rules cover: every colour, spacing and scale option of the custom wardrobe
  (24), enchant colours per level, number formats, alignment, item scale, the menu background styles.
- Attribute overlay for Kuudra gear (attributes left the game), contributor rabbit names, party mode.
- Whole features, not options of ours: New Year Cake tracker and Supercraft loss guard (another team has
  them), craftable item list (`recipe_book.can_make` shows it per recipe), Tia's relay (done elsewhere).

## Defaults compared

SkyHanni turns on by default what we also show without a switch (compactor contents, stats tuning, essence
shop, minister and Oringo in the calendar, hex colours, unclaimed contest rewards). Where it was ahead out of
the box, own auctions, it is now built and on. Nothing of ours was made louder.

## Not compared

SkyHanni's estimated item value, item ability and stash options live outside `config/features/inventory` and
were not read. Skyblocker's and Skysoft's options were read by name, not by description and implementation;
`GeneralCategory`'s item parts were not opened. A second pass should start there.
