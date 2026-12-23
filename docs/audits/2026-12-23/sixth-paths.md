# Sixth pass: walked paths and the Hollows map since `d641b9d5` (2026-12-23)

Reviewed: PR 1104 (walked paths) and the mining and world parts of PR 1093 (Hollows map and its saved lobbies, zone borders,
Share key for your spot, guide line). By reading the code whole and with tests. The game was not started.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `core` `WalkLearner` | Treading water or bobbing on a ladder in one spot filled a buffer after a few minutes and then threw an exception. Three of those turn the feature off, so all walked ways were gone | The buffer keeps only its newest position and goes on. An hour in the water is tested |
| `core` `WalkLearner` | A jump higher than about 1.25 blocks (jump potion) was noted along the ground until landing, so a place ended up inside the ledge and the line went into the blocks | The way goes up to the ledge as the player did |
| `core` `WalkedPathBook` | A path file that was there but could not be read (for example held by another program), with no readable backup, counted as an empty map. The next saves replaced it and then its backup | Ways are still learned for the moment, but that file is not written until it can be read again. `/sbu paths forget` still replaces it |
| `TurnedGrid` (Hollows map that turns) | Near the edge of the map the player's own mark disappeared at some angles | Always drawn |
| `TunnelGems` | Changing "through walls" left the line to the vein as it was until the way changed | Follows the setting at once |

Each has a test that fails without the fix.

## Checked, nothing to fix

- **File size.** At most 6,000 places, about 165 KB per island, written at most once a minute and only after a change. A simulated
  player running about at random for three hours used about 290 places in an 8 x 8 arena and 1,340 in a 40 x 40 one. When full, the tenth
  walked longest ago goes.
- **Damaged files.** Checksum, length, counts and links are checked. The backup is used first, then an empty map with one line in the
  problems list.
- **Teleports, warps, falls, launch pads, hooks, mounts, flying** end the way, and the next one starts unconnected. Drops up to
  10 blocks are kept one way only.
- **Wrong map.** Only a fixed list of public islands is saved. Crystal Hollows and Mineshafts are kept per server name, in memory only,
  for 520 minutes. Private islands, the Garden, dungeons, Kuudra and unknown modes are left out. On a warp the server name is there before
  the island, so a lobby never gets another lobby's ways.
- **Cost.** A step allocates nothing (tested). A search runs at most twice a second per line while the target stays. The mining lines ask only
  every ten ticks.
- **Threads.** Files are read and written on the one IO thread, in order. The loaded map is handed over through an atomic reference.
- **Negative coordinates.** Stored in eighths of a block, rounded to the nearest; cells and shared spots use floor.
- **Saved Hollows lobbies.** Damaged parts are skipped one by one, old lobbies are dropped, and player names are not saved.
- **Share key.** Your spot is offered only when nothing else waits. Nothing is sent without a key press, and one press sends unseen
  only if the player chose that.

## Needs a live check or a decision

- `ClientFooting` (what counts as a teleport, room to walk, a new wall) needs the game. Only the game test covers it, and it was not run here.
- A saved Hollows lobby is known by its server name for 520 minutes after **our** first visit. If Hypixel gives the name to a new
  lobby sooner, the old places show there until `/sbu` resets them. That was already so in memory; now it also holds after a restart.
- On the Alpha network, when only the sidebar footer gives it away, the first moment after a warp counts as the normal network. At most a
  place or two of Alpha ground can land in the normal map.
- A file from a newer format is treated as damaged. That matters only if the format changes and someone goes back a version.
