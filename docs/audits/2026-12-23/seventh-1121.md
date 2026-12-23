# Seventh pass: PR 1121

Smooth teleport (#1105), custom item looks (#1106), inventory, armor and equipment cards (#1107) and Crystal Hollows
veins (#1108). The feature, core and hook code was read whole. The order of a frame and of a position packet was
compared with the bytecode of Minecraft 26.4. All but custom item looks are off by default, and looks do
nothing until `/sbu look` is used.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Hollows veins (`HollowsVeins`) | It learned only from breaks the client predicts. On mining islands the server breaks the blocks ([mining.md](../../game/mining.md); SkyHanni's `MiningApi.kt` reads server block changes), so the book would probably have stayed empty for good. Inferred, not seen live | The server removing the gem block under your crosshair counts too. Blocks taken by others or by Mining Spread do not |
| Item looks (`ItemLookRegistry`) | A damaged file was accepted as readable, so its backup was never tried. All looks were gone and the next edit wrote over them | The previous save is read instead |

Each has a test that fails without the fix.

## Checked, nothing to fix

- **Smooth teleport, the server:** the packet hook only reads the position before and after the game applies it. The
  answer to the server is built from the player, which is never touched.
- **Smooth teleport, aim:** the game picks the target before the picture is made. The camera is moved only while the
  world is collected and put back before the HUD, also when no world is drawn or our part fails.
- **Smooth teleport, camera left behind:** it cannot stay. The offset ends after 200 ms at most and the game sets the
  camera anew each frame. Warp, death, riding, spectating, sleeping, F5, disconnect, another world or a changed setting
  drops it at the next frame, packet or tick. One use allows one jump. A jump without a use of its own cuts, also in the
  middle of a glide. Chained offsets stop at 65 blocks. Item ranges equal Skyblocker's.
- **Item looks, leaks:** only the picture, the held name and the tooltip title are replaced, on copies. Prices,
  protection, slot marks, recordings and features read the real stack. Every server menu shows the real item. The
  tooltip names the real item in its second line. Looks go by the item's own UUID, so no other item can take one over.
  Accounts have separate files.
- **Slot reading (`SlotNetting`):** worn pieces never enter the inventory snapshot, gains or losses. Turning the armor
  card on causes one extra full snapshot, which readers treat as the same state. After a server change an empty
  inventory is not taken as a reading. Profile changes ask for a fresh one.
- **Inventory, armor and equipment cards:** no swap is shown after a warp, on the first menu or for a slot not known
  before. Another profile starts empty.
- **Hollows veins:** hidden veins belong to one lobby and come back after a warp to it. A mark goes only after a clear
  view and a complete read; the block scan runs often enough for that. No scan adds a vein. The book is capped at 1,000 veins,
  and a lobby counts once however often you return.

## Needs a live check or a decision

- **Do client-predicted breaks happen at all on mining islands?** If not, these also miss blocks: `GemProfit` (blocks),
  `Flowstate`, `SpreadMap`, `Mineshafts` (`count_breaks`), `Monoliths`, `TreasureChests` and the mined marks in `TunnelGems`.
  They were not part of this review and are unchanged. Playtest step `hollows-veins` answers it for veins.
- At high ping, a block can disappear after you already look at the next one. That break is not counted. A vein
  has many blocks, so it should still be learned.
- Another player who holds an item you gave a look (sold or lent) is drawn with your look, on your screen only.
- The equipment card shows the last menu reading. After equipping from the hotbar a "missing" card stays until the
  menu is opened again (documented).
- A damaged veins book starts empty as a whole (documented and tested that way).
- The client game tests for these features were not run, and those for item looks and the HUD layer were not read.
