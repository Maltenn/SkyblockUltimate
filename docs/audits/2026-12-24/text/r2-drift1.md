# Game text audit, round 2: what changed between SkyHanni 9.8.0 and its current source

Every string literal, `REGEX-TEST` line and constant that differs between the two source trees was listed by a script and
read: 590 files differ and 38 exist in one tree only. Almost all of it is Kotlin 2.5 syntax, renamed events and the removed
Custom Scoreboard. SkyHanni is a reference for facts only; no code was taken.

| | |
| --- | --- |
| Real changes in game text | 10 |
| Already read by us | 4 |
| We were behind somewhere, fixed | 5 |
| Read by nobody of ours, no feature uses it | 1 |

## Real changes

| Game change | SkyHanni file | Ours |
| --- | --- | --- |
| Copper is called Brass (sidebar, visitor rewards, SkyMart, composter costs) | CurrencyApi.kt, GardenVisitor*.kt, SkyblockCurrency.kt | Sidebar, tab list, visitors, shops and composter read both. **Fixed:** the prompt guard `chat.prompt.costly` knew only `copper`, so a Yes/No that costs Brass needed one press, not two |
| Wolf Slayer Tier V: `[Lv487]  ☠ Packmaster Soul 28.4M/40M❤` | MobFilter.kt, BossType.kt | Name tag, quest and levels already knew it. **Fixed:** the boss menu title and the default Shuriken targets |
| Its timer stand: `Vulnerable (2s) 1 03:18`, `Vulnerable (5s) Protected (80%) 03:49` | WolfSlayerFeatures.kt | **Fixed:** only a bare `03:18` counted, so the boss timer went away while it showed a state or stacks |
| Wolf minibosses `Follower Soul`, `Primal Soul` | SlayerType.kt (tier: Skyblocker SlayerType.java) | **Fixed:** no alert and no outline for them |
| Starred backpack title `Small Backpack ✦ (Slot #9)` | ChestValue.kt, also Skysoft StorageOverlayController.kt | **Fixed in 5 patterns:** the storage browser and previews, quick navigation, New Year Cakes, Diana gear and the menu type did not know such a page |
| Dwarven Lantern is `Golemheart Lantern` | Deployable.kt | Both read |
| Pet Luck is `Pet Growth` | SkyblockStat.kt | Both read |
| Wolves also count in `Restless Cave` (Galatea) | SlayerApi.kt | Known |
| `CATCH! You caught ShinyFish Shard`, Rift Storage titles, punchcard ranks, comma in pet levels, hyphen in pet names, sidebar powder lines | AttributeShardsData.kt, ChestValue.kt, PunchcardHighlight.kt, PetStorageApi.kt, PetNametag.kt, HotmData.kt | SkyHanni's own fixes, not new text; where we read these, all variants match |
| The tuba's howl is `hypixel_skyblock:mob.wolf_howl1` / `2`, no longer `entity.wolf.death` | ItemAbilityCooldown.kt | No feature reads it |

Removed with the Custom Scoreboard, but not from the game: its sidebar patterns. 9.8.0 stays the reference for those lines.

## Ideas

- Bloodfrenzy stacks from the timer stand, with a "right click" hint at a chosen count.
- Which wolf the Packmaster Soul has possessed (Warrior, Ranger, Howling or Explosive Wolf).
- Quiet the Wolf Repellent.
- Hypixel now plays its own sounds (`hypixel_skyblock:...`). A quiet list with vanilla ids, such as Slayer cleanup's wolf
  sounds, may miss some; a recording of a Wolf fight would tell.
