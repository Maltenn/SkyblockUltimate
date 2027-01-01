- The title screen's Hypixel button asked about the server's resource pack at every login: Minecraft saves the answer only into an entry
  that `servers.dat` already has, and we joined with one it did not know. `HypixelJoin.server` now uses the hidden entry too and makes one
  if there is none. The file itself was never downloaded twice (`downloads/<pack>/<hash>` in the game folder, "Returning cached file" in the log).
- Anything new that joins a server takes its `ServerData` from `ServerList`, hidden entries included: `size()` and `get(int)` leave them out.
- A No is remembered only in an entry the player can see and edit. Loading the kept pack at a login (about 2 seconds) is Minecraft's own.
