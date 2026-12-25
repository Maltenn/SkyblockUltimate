# Game text audit 2026-12-24, round 4: commissions, fishing cues, Egglocator, bug fixes

Scope: the main code of 83a665928 (#1384), 550c4f9b9 (#1387), 0bd169db6 (#1397) and dfd2b8ee0. The six recordings
were replayed with every feature on and with defaults: 1,807 menu pages, 0 feature errors.

## Fixes

| Key or file | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `fishing.party_catches` | Feesh also writes `--> A VANQUISHER has spawned <--` to the party, on by default. The line was read and then dropped: no such sea creature in our list. | Feesh AlertableSeaCreatureTypes.kt, SeaCreatures.kt | A friend's Vanquisher is told like a catch. |
| `chat.mining.bad_signal` | Labelled OBSERVED. Skyblocker reads any `[NPC] Fred: ✆ ` line with a scrambled part; the four sentences are only in its test, from the wiki. | RedialOnBadSignal.java and its test | UNVERIFIED, reason in the comment. |
| `EggTrail` | Named the wrong playtest step. | playtest.json | `hoppity_locator`. |

## Confirmed

| Text | Proof |
| --- | --- |
| `Queen Mismyla`, `Left-click to call!`, menu `Abiphone XIII Jade` | recording 2026-12-17; in the replay the contact is learned from that page |
| `Commission Complete!` line | SkyHanni MiningCommissionsBlocksColor.kt, Skyblocker CallMismyla.java |
| Commissions menu: title, writable book, `COMPLETED`, `Click to claim rewards!`, `0%` | Skyblocker CommissionHighlight.java, SkyOcean CommissionHighlighter.kt |
| `/call mismyla`, `/call fred`, `/warp forge`, `ROYAL_PIGEON`, `The Forge`, `Forge Basin` | Skyblocker, SkyOcean ForgeReminder.kt, SkyHanni DiscordLocationKey.kt |
| Party lines of Feesh, SkyHanni and RFU, `The Sea Emperor` for the Loch Emperor | Feesh RareCatchAlert.kt and RareCatchMessage.kt, SkyHanni SeaCreatureFeatures.kt and SeaCreatureCocoonWarning.kt; no rare creature of Feesh or SkyHanni-REPO is missing in our list but the Vanquisher and SkyHanni's Carrot King (left out: rarity rare) |
| Slugfish quest line, 20 s and the Slug pet's share | SkyHanni CrimsonIsleReputationHelper.kt, Skyblocker FishingHudWidget.java (a bobber timer that does not name the Slugfish) |
| Immune creatures, 48 Lotus numbers, Treasure Dye odds | equal to Feesh, compared by script; Feesh took the Lotus numbers from the wiki |
| Frog item names, product `Lotus`, `Slugfish BRONZE` | recorded sack and Bazaar pages |
| Egglocator: right click, 5 s cooldown, only during the Hunt; particle, count, speed, curve | recorded auction page; SkyHanni HoppityEggLocator.kt, PolynomialFitter.kt, LocationUtils.kt |
| Island scopes (`crimson_isle`, dungeon, Kuudra, mineshaft) | `Islands`, raw modes compared through it or named in both forms |

dfd2b8ee0 adds no game text. Accessory pages and the Museum replay without an error; no `Auctions: "..."` page was recorded.

## Unproven

Ten rows in the unproven list. No Commissions menu, Fred, fishing or Egglocator use is in the recordings.
