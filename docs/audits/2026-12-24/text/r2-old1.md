# Text audit, round 2: old patterns, first half

156 patterns older than the 2026-12-21 audit with no example in a recording or a reference. The 11 `sidebar.*` keys went to `r2-board`,
the other 145 were checked against the current sources, SkyHanni 9.8.0 and the live recordings.

| | |
| --- | --- |
| Checked | 145 |
| A named source or a recording has the text | 108 |
| Our regex was wrong or too narrow | 8, plus 9 keys and the chat filter's names outside the list with the same badge fault |
| Only an example or a label corrected | 7 |
| Still without a reference | 37 (12 already listed in round 1, 20 in this round's list, 5 below) |

I found no wording on this list that changed between SkyHanni 9.8.0 and the current version.

## Fixes

| Key | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `chat.combat.slayer_miniboss_spawned` | The server writes `MINIBOSS! An Atoned Champion spawned!`. Only `SLAYER MINIBOSS! The ...` and `SLAYER MINI-BOSS ... has spawned!` were read, so **your own slayer minibosses were never outlined or announced** (others' are off by default) | Live recording 2026-12-17, twice | `SLAYER` optional, article `The`, `A` or `An`; the feature test now uses the live line |
| `chat.fishing.creature_cap` | Waited for a line with "limit", "maximum" or "cap", which the server does not write, so the Barn timer never knew the cap was reached | Feesh `BarnFishingTimer.kt`: `There is not enough space for another Sea Creature! Kill some to make space for new ones!` | That line; the guess is gone |
| `chat.channel.party`, `chat.channel.coop`, `chat.channel.public` | A Mage's badge `ቾ` after the name is a letter, not a symbol: a Mage's messages were no party chat (wrong chat tab, could count as a server warning). Co-op chat took no badge at all, and an Ironman co-op puts `♲` in front of the rank | Odin `ChatCommands.kt`, `TemporaryWaypoints.kt`, Skysoft `PlayerBadges.kt`; SBO `PartyCommandsTest.kt` for `Co-op > ♲ [MVP+] Name:` | Badges `ቾ` and `⚒`, emblem in front |
| `chat.format.channel`, `chat.format.public`, `chat.profile_icons.channel`, `chat.profile_icons.public`, `chat.world.channel_message`, `chat.world.public_message`, `chat.combat.kuudra_fresh_party`, `chat.combat.kuudra_no_pre` (outside the list) | Same badge: coordinates, Kuudra calls, chat format and icons skipped Mages (most also Barbarians) | Same | Same |
| `chat.dungeon.party_bonus`, `chat.fishing.lootshare_call`, chat filter names (`chat.filter.ads` and others) | Same badge; `mimic slain` was not taken | Odin `DungeonListener.kt` | Badge, `slain` |
| `garden.visitor.offers_accepted` | `Offers Accepted: 1,021` was not read | SkyHanni `LogBookStats.kt` allows separators | Separators, in the reader too |
| `chat.prompt.invite` | Did not know the real invitation, `... has invited you to join their party!` | SkyHanni `AcceptLastPartyInvite.kt` | Added |
| `item.combat.stack_max` | Example only | Live lore: `At 10 stacks swipe in a random direction` | Example, VERIFIED |
| `chat.combat.slayer_level`, `chat.combat.slayer_rng` | Label only | Live recording 2026-12-17 | VERIFIED |
| `chat.auction.bid_placed` | No label | No reference | UNVERIFIED |
| `fishing.chum.title`, `fishing.chum.count` | No label | SkyHanni `ChumBucketHider.kt` | OBSERVED |
| `chat.combat.kuudra_elle` | Invented example | Odin `KuudraUtils.kt` | Real line |

## Notes

- No reference shows the server's badge in dungeon party chat; it is allowed there because it costs nothing.
- `chat.combat.slayer_claim_hint`: only the `»` form is real, the other two examples are guesses that do no harm.
- The faction badge in chat is proven by Odin's and Skysoft's readers, not by a recording of ours.
- No reference and no row in the check list: `menu.fishing.trophy_rank_caught` (goes with `trophy_rank`), `chat.everyday.bestiary_milestone`
  (SkyHanni reads the shape, without an example), and three shapes of player text: `chat.everyday.player_line`, `chat.bridge.body`,
  `chat.fishing.lootshare_call`.
