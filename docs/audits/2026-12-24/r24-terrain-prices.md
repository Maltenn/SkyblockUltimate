# Review round 14 (2026-12-24): far terrain and the age of auction prices

Read after they merged: PRs #1289 (far terrain, `RealChunks`) and #1279 (price age). The other PRs of this round are in
[r24-world.md](r24-world.md) and [r24-places.md](r24-places.md). Not checked on live Hypixel.

## Fixed

1. **A full island was forgotten.** An island keeps at most 4096 chunks, and a file with more is refused. Chunks seen before the
   file was read (or with **Keep between visits** turned on during a visit) came on top of a full file, so the next save could not be
   read again and the whole island started anew. The oldest now go when the file is read.
2. **Alpha ground in the real island's file.** The sidebar can say "Alpha" after the server named the island. The visit had begun
   under the real network by then, and ending it saved the Alpha map there. That visit now saves nothing; the next one goes to the
   Alpha file. The far terrain game test checks it.

## Read and found right

| Question | Answer |
| --- | --- |
| Diana guesses with Bobby | All block reads ask `RealChunks`: no `hasChunk` is left in our code but the renderer's own. Bobby's ground counts as not loaded, so it can neither confirm nor rule out a guess. |
| Ours, without Bobby | Remembered ground never enters the chunk store, so block reads, line of sight and collision stay the server's. |
| Warps | A new world shows nothing until its own location arrives; the last island's location is not taken for it. |
| Files | Written beside and swapped in, with checksum; another game version, damage or age only means starting anew. Saving, reading and deleting run in order on one thread. |
| A hook that no longer fits, or an error | The whole feature goes off and the view returns to the game's own. |
| Price age | Taken from the file, for downloads and for the copy on disk. A file without a time, or with one in the future, counts as made when it was received. The next download is still planned from the last one. |
| Who uses the age | Auction check, auction browser, tooltips and trades all compare with the same time. |
