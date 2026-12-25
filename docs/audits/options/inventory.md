# Options audit: items and inventory (round 14)

Option by option against the rivals' settings, for the features we already have. Two passes; what the first
did not reach is in "Second pass".

## Compared

| Rival | Options read | How |
| --- | --- | --- |
| SkyHanni `config/features/inventory` (all subfolders) | about 430 | name, description and default of each, checked against our settings and code by keyword |
| Skyblocker `UIAndVisualsCategory`, `HelperCategory`, `QuickNavigationCategory` | 208 option and group names | names only, the item ones checked against our settings |
| Skysoft inventory, storage, slots, prices, tooltips, crafting helper, profit trackers | 13 config files | field names and defaults only |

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
- **Hide the order owner and trade partner lines** in Bazaar orders (SkyHanni, both off by default): we have
  no recording of those lore lines; stays as the row in better-than.md says.
- **Chocolate Factory**: a Chocolate Shop item or milestone as the reminder's goal, the leaderboard change in chat,
  and `/cf` guards without a Mythic rabbit, cookie or mixin.
- **Crown of Avarice counter anywhere** (SkyHanni, off by default): ours runs in the Hub only, for Diana. Its
  reader could serve other coin grinds; belongs to `world.diana_crown`.
- **Storage reopens where you left it** (Skyblocker and Skysoft, both off by default): would change which page a
  command opens; ours lists every page beside the menu instead.

## Deliberately not taken

- Clicks made or changed for the player: shift-click in equipment, NPC sell and brewing, middle click in the
  Chocolate Factory, number keys for wardrobe slots, loadouts, harp notes and factory rabbits, the harp's quick
  restart, blocked wrong clicks in experiments.
- Looks our theme, HUD editor and rules cover: every colour, spacing and scale option of the custom wardrobe
  (24), enchant colours per level, number formats, alignment, item scale, the menu background styles.
- Attribute overlay for Kuudra gear (attributes left the game), contributor rabbit names, party mode.
- Whole features, not options of ours: New Year Cake tracker and Supercraft loss guard (another team has
  them), craftable item list (`recipe_book.can_make` shows it per recipe), Tia's relay (done elsewhere).

## Second pass (2026-12-25)

Read by description and default: SkyHanni's estimated item value, item ability and stash options; Skyblocker's
`GeneralCategory` item parts and the item options of the two other categories; 24 Skysoft config files. The
implementation was read only where the words left it open: Skyblocker's slot text and empty tooltips, and the
SkyHanni classes behind points 5 to 9. Skyblocker's bars, tab HUD and teleport overlay are not about items.

Built:

5. **Slot labels key** (unbound; `items.slot_text.key`: hold to hide, hold to show, press to switch), as Skyblocker
   has. Only labels follow it, never solver numbers or prices. Adds the experimental `SlotLabelKey` and
   `SlotOverlays.followLabelKey`.
6. **Tooltips: name only (hold)**, a key, unbound (SkyHanni Focus Mode). An auction keeps its price and seller.
7. **Remind me of a clicked upgrade** in the Chocolate Factory (`items.chocolate_factory.goal`, on).
8. **/tab widgets** with a tick or cross (`items.slot_text.tab_widgets`, on).
9. **Museum: complete categories green**, and **the chosen Beacon effect green**.
10. **No empty tooltip box over filler panes** (Skyblocker "Hide empty item tooltips", on there too). Clicks on
    fillers are left alone.

Found to be there already: the NPC shop marks what you can pay for (`items.npc_shop.stock`: a tick, how often, what is
missing), favourite Power Stones (`items.power_stones.highlight_favorites`), the barn almost full warning (`BarnSpace`
on `swarm/batch-3`, pull request 1441), stash reminder in one line with repeats and a lower limit, part list limits and
cosmetics in the item value, wardrobe set values, ability cooldowns on slots, mask cooldowns, Chicken Head, Fire Veil
shape and Fire Freeze timers.

Not taken: exact instead of short prices per card (the tooltip shows the full price), animated enchant colours, dropped
item background styles, collapsible REI groups (the viewer's own option), copying an underbid to the clipboard (Tab fills
it in).
