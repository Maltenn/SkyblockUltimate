# Round 5, par1: chat words, chat filter kinds, party commands, bank interest, doubled drops, sack key

Scope: #1389, #1393, #1394, #1395, #1406, #1409. Checked: 47 new patterns and
the item ids, menus and tables behind them. 42 patterns confirmed, 2 fixed, 1 relabelled, 2 with weak proof only. Six rows
stay unproven (`docs/unproven-text.md`). Hidden reads found: 0.

| Fixed | What was wrong live | Proof |
| --- | --- | --- |
| `chat.drop.helmet_doubled`, `chat.drop.helmet_deleted` | The line can also begin `Your High Class Archfiend Helmet just DOUBLED ...`. We read only `You just ...`, so that drop counted once, and a deleted one still counted, in every drop tracker | SBO ArchfiendHelmet.kt |
| `everyday.bank.tab` (label) | One amount alone was called recorded; only the two co-op amounts are | SkyHanni TabWidget.kt |
| `BankPatterns` examples | Held amounts from a private recording; now made up | - |

**Chat filter.** Every chat line of all six live recordings went through it with every kind on, once alone and once in a full
replay. Hidden: warps, profile lines, other players' deaths, frames and blank lines, Bazaar steps ending in `...`, Kill
Combo, lottery, guild experience, Autopet, the event level frame, logins and one advertisement. Claims, orders that were set
up or filled, refunds, slayer lines, rare drops, votes, NPC talk and player chat all stay.

**Confirmed without change.** Tree, hunting, capture, loot share, lottery, factory, sacrifice, parkour, network, reminder and
visitor lines (SkyHanni ChatFilter.kt, GardenVisitorChat.kt, Skyblocker); event level order (recording 2026-12-17_15-08-49);
bank menus, brackets and the payout moment (all six recordings agree with the tab's own projection); party lines (SkyHanni,
Skyblocker); dungeon and Kuudra ids for joining (Odin); dye, pet and helmet lines (Feesh, SkyHanni, Skyblocker, SBO); `/gfs`
with ids and 482 recorded sack items; Supercraft button texts (Skyblocker).

**Noted for others, not changed**

- `HelmetDrops` waits 5 ticks for the helmet's line and looks at the helmet worn now. SBO waits a second and also counts a
  helmet taken off within the last two seconds; it leaves out `You dug out` drops, which the helmet does not touch.
- `chat.filter.teleport_pads`: pads with a name of their own (`Warped from the tpPadOne to the tpPadTwo!`) stay visible.
- `docs/game/economy-minions.md`, the "Bank menus" line, holds interest amounts copied from a private recording.
