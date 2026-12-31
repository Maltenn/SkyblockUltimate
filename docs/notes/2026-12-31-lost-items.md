# Lost items (#1727)

- `items.lost_items`: `/sbu find` also lists valuable items that are no longer where they were, and why ([how](../prices.md#lost-items-itemslost_items)).
  Nothing here was tried on the live server.
- To ask what became of an item use `LostLedger` (through `LostSearch`), never a memory of your own. In doubt an item is still there: a new
  menu that keeps items on pages or in sets goes into `LostPlace.KEEPS`, or what is put into it counts as missing.
- Only the first `InventorySnapshot` after a menu closed says what the player has. An older one still holds what was just put away.
- Places are saved as codes. Never save a menu title: trade and visit titles hold player names.
- Which island chest is open is in `OpenChest`; only `IslandChests` sees the click on the block.
