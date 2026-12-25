# Round 5: Kat, pet items, minion hoppers, George, Rabbit Barn, Greenhouse layouts

Scope: the commits for #1415, #1408 and #1392, three small follow-ups, and the new patterns in `api/` and `domain/`.

| | |
| --- | --- |
| Patterns checked | 42: 14 in `features/items`, 18 in `api/`, 10 in `domain/` (friends, guild, two menu titles) |
| Confirmed | 41, one of them (the growth boosts) only in part |
| Fixed | 1 pattern, 1 name table, 1 doubled key |
| Hidden reads found | 1 (pet names turned into price ids) |
| Labels changed | 0 |
| Not proven | 2 texts, in the shared list |

## Fixed

| Where | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `menu.pets.page` (George, Taming cap) | Expected `Pets (1/3)`, but the game writes `(1/3) Pets`. With more than one page of pets no spare pet was ever remembered, so the card never said "have" for a pet in the menu. The label said VERIFIED and the test used the wrong form too | our recording: 21 of 22 Pets titles have the counter in front, one has none; SkyHanni `PetStoragePatterns.kt` lists both forms | Both forms; `TamingCapTest.readsTheRecordedPetsPages` runs over the recorded titles |
| `TamingCap`, `PetLevelProfit` | `T-Rex` became `T_REX` and `Iron Golem` became `IRON_GOLEM`: no price, no Kat way and never "have" for those two pets | Skysoft `PetInternalNames.kt` (`TYRANNOSAURUS`), our recipe catalogue (`GOLEM`), our recording (the name `Iron Golem`) | `Part.petType`, used by both |
| `chat.minion.picked_up` | Declared in `api/` and again in `features/items`: a correction from the data repository had two owners with different text | the code | Only the one in `api/` |

## Compared and right

- **Kat:** her line is on 468 recorded items in one form only. The two chat lines and the menu title are Feesh's.
- **Pet items:** every recorded `Held Item:` line with a boost has the new `Growth Boost` name; the old `Exp Boost` still matches.
- **Hoppers:** slot 28, `Held Coins:` and `You received ... coins!` as in SkyHanni and Skyblocker.
- **George:** slot 41 and the pet lines as in SkyHanni. Taming LII costs 4.6M in our recording, as our table says.
- **Rabbit Barn:** `Your Barn: 386/398 Rabbits`, `+2 Capacity` and the level's cost are in our recording.
- **Greenhouse:** all 60 rows of `greenhouse_crops.csv` have the name, number, stand name and skin of Skyblocker's
  `GreenhouseCrops.java`; the SkyShards order, sizes, x and z directions, block height and both formats agree with its
  `SkyShardsLayout.java` and `GreenhousePaste.java`. The names in the recorded Mutations Sack (`All-in Aloe`,
  `Do-not-eat-shroom`) are found too. 59 item ids are in Skysoft's item list, `INK_SACK:3` is in our recording.
- **`api/` and `domain/`:** Century Party, dyes, the Archfiend Helmet, Moby-Duck, lobby presents, stash, friends, guild
  and the instance ids, each with the named file open.

## For others

- `HelmetDrops`, `CommandOffers`, `BodyFades` and the other new services read no game text of their own.
- `KatTable` and `PetRoute` leave out the Rock because the catalogue has its old price: drop that when it is renewed.
