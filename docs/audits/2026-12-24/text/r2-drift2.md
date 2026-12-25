# Game text audit, round 2: what the reference mods changed since 2026-10-01

String changes in the history of Skyblocker, SBO, Odin, Feesh, Skysoft, SkyOcean, SkyHanni-REPO and
SkyblockAPI, each compared with our reading of the same text. Skysoft's history starts on 2026-10-25.
Most new wordings were already accepted (bait names, `(+N Magic Find)` with its icon, lootshares, trophy fish without an
article, page numbers in titles, Golemforge, shard catches, punchcards, sacks). Nothing here is played live.

## Fixed

| What was behind | Proof | Now |
| --- | --- | --- |
| Slayer weapons read as type `SLAYER SWORD`: no reforge advice and no missing upgrades | Live recordings (`EPIC SLAYER SWORD`) | Treated as swords |
| Gemstone strengths before patch 0.27.3, so mining ticks were wrong for 7 of 12 gems | SkyHanni-REPO `constants/Mining.json`, c9d52b4 (MIT) | Ruby 2,500, Topaz 3,500, Jasper, Onyx, Aquamarine, Citrine and Peridot 4,000 |
| Sven Packmaster V minibosses unknown | SkyHanni-REPO `slayer.miniboss.sven`, SkyblockAPI `SlayerAPI.kt` | `Follower Soul`, `Primal Soul` |
| Crystals tab line `✖ Not Placed` (held, not placed) not accepted | SkyblockAPI `CrystalType.kt` | Counts as found |
| Professor cue for Fire Freeze 6 s after his line | Odin `TickTimers.kt`, 3bf7574 (2026-10-24) | 3 s. Skyblocker still waits 5.7 s, so this needs a run |

## Logic faults, not fixed

- Odin b06b9d2 (2026-10-23): the action bar no longer shows `-N Mana (Gravity Storm)`; Odin now counts the wand's
  witch particles. Our Gyro area (`combat.ability_areas`) takes its cooldown from that line and may never turn grey.
- `fishing.notices` with `light` on `bait` never fires for today's Epic and Legendary Bait. Known and documented.
- An Archfiend Helmet can double or delete a drop; drop counters do not know.

## New texts we do not read

- `SLAYER BOSS! The Revenant Horror IV spawned!` (Skysoft)
- `SUPER WOW! [MVP+] Player1 lootshared an Iceberg Dye!` (Feesh)
- `JACKPOT! You just DOUBLED a Enchanted Raw Cod x8!` and `WOMP WOMP! You just DELETED a Isopod Husk!`
- `> Your bottle of thunder has fully charged!`, and the Storm and Hurricane lines (we read the item instead)
- `SHINY! You received a Shiny Token from the Shiny Pig's orb!`
- `Yum! You gain ... for 48 hours!` and `Big Yum! You refresh ...` (Century cakes)
- `MAYHEM! Your ... from your Mineshaft Mayhem perk!`, all buffs except the scrap one
- `Favored Bait: ...` in loadouts and `You are playing on this profile!` in Profile Management
- `Shift Left-click to claim into Sacks!` on Bazaar orders (nothing depends on it)
- Raw copper, iron and gold blocks and copper ore, which the Pickobulus can break (Skyblocker 1a84f65; strengths unknown)
- `SUPREME` as a rarity in SkyHanni's checks: no item seen with it
