# Round 9, part A: PR 1469 in combat, fishing, dungeons, performance, api, core, domain, platform and testkit

Read from the code, not played. Features/items, everyday, foraging, mining and world were another reviewer's part.

| Where | What was wrong | Now |
| --- | --- | --- |
| `LeaveGuard` (ask before a disconnect) | The game repeats a held key, and every repeat reaches the screen. Holding Enter or Space on Disconnect for 0.4 s counted as the second press and left the run. | One key held down is one press; the next counts after it was let go. Clicks are as before. `LeaveGuardTest` |
| `ClickTarget` (what a chat click does) | A link without a path was cut at 60 characters, in the middle of the site. `https://hypixel.net---…@evil.example` hid the real site. | The part up to the first `/`, `?` or `#` is never cut. `ClickTargetTest` |
| `IchorPools` | Your own cast within 3 blocks of a pool that still ran was taken for its party line and ignored: the ring ended too early. | Your own cast line always starts a new pool. The party line about it still changes nothing. `IchorPoolsTest` |
| `KuudraRecap` | With the supplies helper off your own name was unknown: supplies under your name, deaths under "You". | The name comes from the game's own login. `KuudraRecapTest` |
| `JawbusShield` | With several followers gone at once, only the one looked at last (no fixed order) decided whether the shield ends. One lost from sight earlier was forgotten. | "Shield ends" only if every follower was close enough to have died. `RareCreaturesTest` |
| `DyeParticles` through `SlotNetting` | Armor is reported once, then only on changes. Turned on while the inventory card already listened, dye particles stayed until the armor changed or the next warp. | A listener more gets a first reading. `SlotNettingTest` |

The fixes for `ClickTarget`, `IchorPools`, `KuudraRecap` and `JawbusShield` were seen failing in their tests first. The tests for `LeaveGuard` and
`SlotNetting` call methods the fix added, so they could not run before; for the held key, the game's `KeyboardHandler` was read (`REPEAT` goes to `keyPressed`).

## Checked, nothing to fix

- **Leaving:** no stake, an error, a missing button and a resized window all let the player out. No hook of ours is needed.
- **Walls:** no mark added here is drawn through walls (Ichor ring and label, pods, locked chests, rare creatures).
- **Sending:** the Ichor line is only offered on the Share key. `QuietNpcs` asks for the party by packet, never by chat.
- **Warps:** pools, countdowns, Vengeance and shields end with their server; ability averages and the locked chests of a run are kept.
- **Cost:** `ClickTarget` keeps its answer per style; particle rules are one set lookup; `ClusterWalk` stops at 900 rays.
- **`KeptStates`:** a type held in a circle is only remembered as harmless when the whole circle is; another test's game is left alone.
- `TickCountdown`, `AbilityHits`, `KuudraClocks`, `KuudraPod`, `AlertHistory`, `RenderLimitRegistry`, `ItemSearch`, `RoomMarks`, `SplitRecords`.

## Open

- `QuietNpcs`: somebody who joins the party after the one request is hidden beside NPCs until another party answer arrives. Off by default.
- Live only: followers and the 60/40/20 marks of Lord Jawbus; whether an Ichor Pool lies at the feet; the 178 and 102 ticks of Kuudra.

## Not read

The wording in the language files and search words, `playtest.json`, `names.tsv`, the game tests (not run), and whether the pod data's licence file is true to its source.
