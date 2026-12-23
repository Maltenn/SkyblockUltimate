# Ninth pass: PR 1144, combat, world and fishing marks (2026-12-23)

Read whole, with their tests: Etherwarp, Gunther's race, the Motes orb switch, the particle switches of totem,
wormhole and hotspot, the dungeon RNG meter, treasure chest sounds and HotM perk goals, plus the shared code they use.
Nothing was seen in the game.

## Fixed

| Severity | Where | Was | Now |
| --- | --- | --- | --- |
| Medium | `dungeons.rng_meter` | A floor once read as "no drop" stayed so when the overview later showed its icon without that line but with nothing else we can read. "Choose an RNG drop" then came for a floor that has one | The icon without the empty line clears it |
| Medium | `combat.etherwarp` (`EtherwarpRay`) | An invisible barrier up to 61 blocks away got an outline and a label, showing a wall the player cannot see | A barrier ends the preview without a mark. Barriers still count as "No room" above a visible block |
| Low | Gunther's race | A cancel or finish message with other words after it was missed, so the clock ran on. SkyHanni `RiftGunthersRace.kt` accepts any tail | Any tail counts. The start stays exact |
| Low | `world.races` text | Did not name Gunther's race | Names it |

The first three have a test that fails without the fix.

## Checked, nothing to fix

- **Etherwarp:** height rules, standing room, range (57 plus tuners) and eye heights agree with Odin `Etherwarp.kt`.
  World edges, cell borders, negative coordinates, unloaded chunks and open screens are handled. The mark and label are
  always behind walls, even with the marker look on "always". Off, or without a capable item, nothing runs.
- **Gunther's race:** a warp drops the run (right, it is over), attempts and bests stay, and bests are apart from the Hub.
  The sidebar area does not flicker: a sidebar without the line keeps the last one. NPCs are never hidden.
- **Particles:** all four switches are off by default and hide only beside a mark that is drawn. Finding orbs,
  wormholes and rings reads the server packets, so hiding does not blind them. Marks and filters go together on a warp.
- **RNG meter:** once per profile and floor across warps, no alert for a queue that was already there, F and M apart,
  damaged saves read as unknown.
- **Perk goals:** pins survive a warp, the first reading gives no alert, spending does not either, a maxed perk drops its
  pin, Core changes powder without replacing another pin. The powder values clear on a profile change.
- **Chest sounds:** both switches off by default, one exact note each, only near the player and only after the message.
  Nested sounds keep their own decision.

## Needs a live check or a decision

- "RNG meter full" only comes when the meter is opened in the same dungeon after Team Score, as
  [dungeons.md](../../dungeons.md) says. Opening it back in the Hub stays silent, because the warp forgets the run.
- Leaving West Village ends the race at once. If the course touches another named area, a good run is lost. SkyHanni
  only stops drawing there. Run the course once with the card on.
- Gunther's race hides strangers by default, SkyHanni does not. It waits for party data that another feature asks for;
  with the party card and Diana lobby off, nobody may ever be hidden.
- Etherwarp says "Ready" where the server refuses it (F7 boss, some rooms, other players' islands). Documented; Odin does the same.
- What Hypixel does on a barrier, and the block exceptions listed in [combat-fishing.md](../../combat-fishing.md).
- The words on an RNG meter icon with a drop chosen, the floor menu titles, and whether chest sounds come after their message.
- "Hide the totem's particles" needs the ring on. The docs say so, the setting's name does not.
