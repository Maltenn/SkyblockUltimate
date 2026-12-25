# Round 7 b: Montezuma, Garden mutations and chips, Dark Auction purse

Commits 4a5dd8705, 8f4bba9e0 and 306ee911c, every new class read whole.

## Fixed

| Where | What was wrong | Now | Test |
| --- | --- | --- | --- |
| `world.montezuma` | When the Dead Cat Detector in hand counts a new piece before its chat line comes, the piece counted twice: 7 became 9, and the guide ended with one piece missing. The last piece fired no `world.montezuma_all` | A count that rose in the hand within three seconds before the line has that piece already | `MontezumaTest.aDetectorThatCountsBeforeTheChatLineCountsThePieceOnce` |
| Dark Auction, `bring 400k` | Shown on a Stranded profile, which never gets to the Hub | Silent there, as on Bingo | `EverydayTest.theDarkAuctionNoteLeavesOutWhoCannotJoin` |
| Dark Auction, `bring 400k` | In a co-op the tab shows `Bank: 25M / 3.4M`. Only the first account was read, so a player with enough on their own account got no hint | Both accounts count. New experimental value `skyblock.personal_bank` (small change in api and domain) | the same, and `TabListParserTest.aCoopsBankHasTheOwnAccountBesideIt` |

## Checked, nothing to fix

- Montezuma: joins `GuideLines` as `STARTED`, waits, leads and rests like the other hunts, and is in `OneLineTest`. The book is read again when the
  profile id comes, the half hour survives a warp and ends with the profile. A damaged save starts empty. All nine places equal VolcAddons' file at the named commit.
- Mutations: the table's plants, ground, size and stages agree with the Greenhouse guide in all 40 rows. Big plants count by the slots they fill.
- Chips: only on the own Garden, only beside the menu. No Bazaar price means no coins, never 0. Ironman gets no Bazaar price. Copies, shop prices and
  Sowdust between caps agree with the guide. The item ids exist.
- Both bundled files name project, commit and licence, and both licences are MIT at the source.
- All patterns match whole lines.

## Open

- `garden.mutations`: with the sacks unread but some of a plant in the inventory, Shift says `You have 1/6` in red, although the sack may hold the rest.
  A player without that sack is told the truth, and the two cannot be told apart yet.
- With `remind_seconds` above 300 the one reminder comes before the purse note starts (five minutes); the card still says it.

## Only live Hypixel can settle

- Click a new piece with the detector in hand: does its lore count before or after the chat line, or only later?
- Hover a chip below, at and above its cap: is the price one `100,000 Sowdust` line, and does the `Redeem ... to upgrade this chip to EPIC!` text
  fit on one line? Wrapped over two, the card falls back to "up to 4 chips".
- Go to the Dark Auction with less than 400,000 coins: are you turned away?
