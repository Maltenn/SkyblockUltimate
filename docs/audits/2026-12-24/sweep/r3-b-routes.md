# Sweep round three, b-routes: PR 1370 "Routes to secrets"

Every new class, the changed room mark classes, the list of places and the docs of PR 1370, read as a player with a whole
evening of runs. Each test below failed with its fix taken out and passes now.

| Severity | Fault | Fix | Test |
| --- | --- | --- | --- |
| Medium | A chest counts a moment after the click. Who warped on at once got the warp written down before the chest, so the saved way led across the room and back to the chest | The secret goes where the player was up to 1.5 seconds before, nearest to its block. Steps since then begin the way to the next one | `aWarpRightAfterTheClickLeadsToTheNextSecret` |
| Medium | A secret found before the room's rotation was known was saved with the way the player walked away from it | It is marked and counted, but makes no way | `aSecretFromBeforeTheRotationWasKnownMakesNoWay` |
| Medium | Wither Impact (Hyperion and its siblings) and the second of two quick warps looked like a leap to a teammate: the way was thrown away each time, so such players hardly ever got one. Item ids as in Skyblocker (`TeleportOverlay.java`) | They count as own warps | `quickWarpsAndWitherBladesAreTheirOwn` |
| Medium | Two chests side by side (Knight, Logs, Slabs) or two blocks apart (Lava Ravine) are separate secrets on the list. Taking one hid the other, and the second click was ignored as the other half of a double chest | One find stands for one place, and chests on the list are told apart | `twoChestsSideBySideAreTwoSecrets` |
| Low | A way that went on with a warp right after a secret did not show where to land | The first landing is marked too, until you are there | `aWarpRightAfterTheClickLeadsToTheNextSecret` |
| Low | With a key in the team two lines started at the player: to the door and to the secret | The line to a secret waits while the one to a door is drawn, as it does for the speedrun role | `theLineToADoorGoesFirst`, `pickupsDoorAndBloodEnd` |
| Low | The Secret Tracker mark stayed up to two minutes on a chest opened from four blocks away | It ends when room marks know that secret is taken | `aKnownSecretNearbyIsTheOneMeant` |
| Low | A short code of 130,000 bad rows froze the game for half a second (measured here: 522 ms) | More rows than rooms are refused before reading | `aCodeWithMoreRowsThanRoomsIsRefusedAtOnce` |

## For Marc: not changed

- **Where the list comes from.** `secrets.csv` names no project, commit or licence, unlike every other bundled list (rules 4 and
  10). The decision of 2026-12-24 calls the places plain facts, but the note on round 11 in CLAUDE.md still says that Skyblocker's
  secret places stay out because they come from a GPL project. Kind and height of 316 of the 367 places in rooms that could be
  matched by name agree with that list. True places would agree too, so this proves nothing either way. Whoever made the list
  should write down its source, and one of the two texts should go.
- **Through walls.** With no way walked yet, the faint line and the name of the next secret show through walls from the first visit.
  Our design rule 3 in `hypixel-rules.md` says no through-wall information that the game hides. The playtest step lost its check
  "Nothing shows through walls" in the same PR. Keep it as a decision, or let blocks hide both.

## Read without a fault

- Warps and rejoining: what was taken and visited comes back with the same run. Marks and ways belong to the account, so a late
  profile id changes nothing.
- Leaving a room, a green room, the boss fight and the score screen take marks and lines away.
- Rotation: feet, secrets and routes turn as whole blocks. Damaged saved rows are left out one by one.
- Codes: 64 KiB of text, 256 KiB unpacked, 72 steps, known rooms and bounded places, and nothing kept before the confirm.
- Cost: only the current room is worked on, every second tick, and shapes are set only when they change.

## Found, not fixed

- A secret a teammate took, or a bat that died more than eight blocks from its place, stays the goal until the room is green (documented).
- An imported way with more secrets than your own can only be replaced by hand: `/sbu room route remove`.
- A decorative player head counts as essence and can get into a way (documented for marks).
- The secret chime and the personal count still take two chests side by side for one: they do not know the room's list.

## Only live Hypixel can settle

| Question | Check |
| --- | --- |
| Are the chests side by side really two secrets? | In Logs open both, and compare the room's secret count. |
| Does a quick warp after a chest keep its order? | Click a chest, warp at once, and look at the way on the next visit. |
| Do warps join up at your ping? | Warp three times quickly to a chest, then `/sbu room route`. |
| How far off is the Secret Tracker mark? | Use it in a room whose secrets are known. |
