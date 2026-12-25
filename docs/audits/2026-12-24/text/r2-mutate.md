# Round 2: mutated examples (`mutate`)

Every declared pattern (2,349) was tried with realistic variations of its own examples: 43,214 lines in all
(icon glyphs, stripped icons, separators and k/M/B, singular and plural, Magic Find tails, emblems and badges
around names, ranks, name shapes, Roman tiers, time forms, page prefixes, spaces). 4,384 pattern and variation
pairs still stop matching after the fixes. The reverse was tried too: recorded and reference lines that match only after such a
change is undone (23,475 rows). Every kind of failure was judged against the recordings and the reference mods.

About three quarters of the failures are leading or trailing spaces, which `CleanText` or the reader strips first
(checked in the consumers of the menu lore patterns that have such a line in the recordings). Most of the rest
are forms the line never takes: fixed quiz answers, item names, constants, system lines with a rank or an emblem.

## Fixed

| Key | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `chat.channel.party`, `chat.channel.coop`, `chat.channel.public` | On the Crimson Isle a faction mark can follow the name. `ቾ` (Mage) is a letter, so the line was no player chat and went to System | Odin `ChatCommands.kt`, `TemporaryWaypoints.kt`; the marks stand in the live tab list | the mark is accepted after the name |
| `chat.channel.public`, `chat.channel.guild`, `chat.channel.officer` | Emblems that are letters (`ツ`, `ௐ`) or `⸎`, and emoji emblems, of which `CleanText` leaves only a space | live tab list; SkyHanni `PlayerChatManager.kt` allows any character | any symbol or foreign letter, or the lone space |
| `chat.channel.coop` | `♲` before the rank | SBO `PartyCommandsTest.kt` | emblem accepted |
| `chat.format.public` and channel, `chat.profile_icons.*`, streamer mode | as above: the line kept its old look, and streamer mode did not see the sender | as above | faction mark accepted |
| `chat.world.channel_message`, `chat.world.public_message` | Shared coordinates from a player with a faction or profile mark (`♲`, `Ⓑ`) made no waypoint | Odin `TemporaryWaypoints.kt`; SkyHanni `PlayerChatManager.kt` (`♲` after the name) | mark accepted |
| `chat.combat.kuudra_fresh_party`, `chat.combat.kuudra_no_pre` | Calls of Mage players in Kuudra were not read | Odin `ChatCommands.kt` | `ቾ` accepted beside symbols |
| `chat.dungeon.party_bonus`, `chat.fishing.lootshare_call` | Party calls with a mark after the name | Odin `ChatCommands.kt` | mark accepted |
| `chat.filter.ads`, `chat.filter.show_off` | Adverts and item shows of marked players passed the filter | SkyHanni `PlayerChatManager.kt`, Odin | mark accepted |
| `garden.visitor.bonus`, `garden.visitor.bonus_amount` | `+1 Pelt` was read as an item reward | live recording 2026-12-14: `+1 Pelt` is the game's singular (other lore line); the reward itself is not recorded | `Pelts?` |
| `chat.mining.muncher_reward` | Fossil Essence of 1,000 or more, if written with a comma as the powder is | no reference; stays UNVERIFIED | comma form accepted too |

`chat.profile_icons.*` still skips lines that already carry `♲` or `Ⓑ`: the icon is there.

## Left as they are

- Paged titles (`(1/3) `): no recording or reference shows a page on the titles that fail.
- Decimal Magic Find, singular blocks, degrees, arrows and levels: no source writes them.
- `item.combat.slayer_weapon` misses `+0.5☯`, which only pets have; its reader skips pets.

No logic faults for others.
