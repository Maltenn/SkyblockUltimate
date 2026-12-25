# Round 5, lane B: batch 2 engine review (api, core, domain, platform)

Sceptical read of `git diff 09a1a2874 HEAD -- api core domain platform` (head of PR 1435), 2026-12-25.
Reading only: no code was changed and no build or test was run, so nothing below is proven by a test.

## Faults fixed

| Fault | Fix | Test |
| --- | --- | --- |
| none proven | | |

## Read without a fault

- **One command per press.** `CommandOfferKeys` and `CommandOfferRegistry`: one fresh press (`SinglePress`/`PressOnce`), never over a
  screen, never with both keys in one tick or both on one key, only after the card was in view 400 ms; the offer ends with the send.
  A feature gives a player name (`\w{1,16}`) or the exact last sent command, never a command of its own. `/p accept` and `/rpt` without a
  name are not repeated. The sack key (`ItemKeys`) holds `sackHeld` over world and screen paths until the key is up, and is off while typing.
- **Short party commands.** `PartyShort` lets only `everyday.party_commands` through the risk check, with exactly the typed name;
  `KeyShare.risk` now also names `pk`, `pt <name>`, `rpt`, `pd` for keys, wheels and user aliases.
- **Player text as a command.** `SocialBook` takes names only from whole system lines and hover text, each `\w{1,16}`; chat lines of
  players carry `:` or `>` and cannot match. Names are completed, never sent. `/sbu chat hidden show <name>` runs a client command only.
- **Saved data.** `TrackerStore` account file (`account-<uuid>.json`, fits `SAFE_NAME`), flushed and ticked with the main store and damaged
  by `damageLabels`. `CompletionMemory` bucket `account`: 500 entries at most, nothing recorded or saved while learning is off.
- **Growth.** `HiddenLines` 300 lines, memory only, not in diagnostics. `ReelMatch` drops fresh items after 5 ticks and caught after 100.
  `BodyFadeHook.FACES` 512; `CLEAR` empties when no rule is left. `MobState.headNames` is rebuilt each scan and only while watched.
- **Hooks.** The mixin config has `"required": false` and `defaultRequire: 0`, so the new mixins without `require = 0`
  (`EntityFireMixin`, `OwnNameMixin`, `OwnNameWorldMixin`) are optional too. `BodyFadeHook`, `HeldStillHook`, `ReeledItemWatch`, the
  biome read and the sound pitch read turn themselves off on the first error and report it in `/sbu diagnostics`.
- **Threads and cost.** Everything new checks the client thread. Per frame: `BodyFadeHook.extract` leaves at once without rules.
- `ChatFilterRegistry` (kinds, `onShown`, one `decide` per line in `ChatFilterHook`), `ChatLayout` colour, `TextMatch.colour`,
  `ItemGuardRegistry` press, `SoundQuietRegistry` pitch, `GameSession` lobby value and `GameContextLeaving`, `HiddenChat`, `GhostHeads`.

## Seen, not fixed (small, none proven by a test)

1. **Account trackers ignore the Alpha network.** `TrackerStore.setNetwork` does not reach the `account` store, so what a feature counts
   per account on Alpha lands in the main account file. Only `world` LobbyHunt uses it today. Low.
2. **Guild members and friends are never dropped from the completion memory** except by `/f remove`: somebody who left the guild stays
   a suggestion after `/g kick` until 500 newer names push the entry out. Low.
3. **Friends and guild are saved per PC, not per Minecraft account** (`CompletionMemory` bucket `account`): a second account on the
   same PC gets the first one's names suggested. Low, privacy only between the PC's own accounts.
4. **Sack key from a held letter.** In the world `ItemKeys` does not use `PressOnce`: a letter key held while a chat screen closes can
   count as a press through key repeat and send one sack command. One command only; needs the key rebound to a letter. Low.
5. **`CommandOfferRegistry.press`** reads `live.get(kind)` again after the gateway returned. A listener that clears the offer while
   the command leaves would make this a `NullPointerException` (caught by the tick guard, after the command was sent). No such listener found.
6. **An invite offer does not outlive a warp on the engine side**: closing the feature's handle clears it. The feature has to offer again
   from kept state after the restart (features lane).
7. `CommandOfferKeys.tick` builds both key names twice and a `Keys` record every tick. Small cost, not measured.

## Not read

`playtest.json`, lang files, `names.tsv`, settings query files, the game tests, the `api.skyblock.*Patterns` texts (text audit lane),
`RenderLimitRegistry`/`RenderLimitHook` additions, `RecipeAccess`, the JEI and REI plugins, `InventoryPartsHook`, `GhostBlocks`,
`WorldShapeRenderer` beyond its scope change, `DiagnosticsReport`, `NarratorHint`, `HelmetDrops`, `Rarity`, `Shape`.

## Only live Hypixel can settle

- Friend and guild list lines (`autocomplete.friend_page`, `guild_row`): run `/f list` and `/g list`, then type `/f remove ` and `/g kick `
  and check that the listed names are suggested.
- A guild MOTD line that reads like "Friend request from Name" would put that name first after `/f accept `: check with a real request
  that only the requester shows.
- Accept key: get a party invite, warp before pressing, and check the card and key still work on the new island.
