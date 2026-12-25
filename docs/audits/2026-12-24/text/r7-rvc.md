# Round 7, rvc: combat, fishing, foraging and mining of rival gap rounds 14 and 15

Scope: `git diff 27534c272 bec76272e` in the four modules. One new pattern (`chat.fishing.own_death`), the new names, item ids,
places, island scopes and menu names were checked. Everything else in the diff is settings order, counters, cards and wording of our own.
No text was dead live. Fixed: 1 wrong condition, 1 regex, 1 place, 4 source notes, 1 invented test tag. No new unproven rows.

## Changed

| Where | What was wrong | Proof | Change |
| --- | --- | --- | --- |
| `Etherwarp.hop` (off by default) | Any Necron's Blade showed a 10 block jump. Without scrolls, or with one, it does not teleport | SkyHanni `SkyBlockItemModifierUtils.kt` (`ability_scroll`, also `ULTIMATE_WITHER_SCROLL`); Skysoft `items.json`: Shadow Warp alone throws a distortion | Only with all three scrolls, test |
| `OdgerMark` | Two blocks too high, source not in `sources/` | SkyHanni `OdgerWaypoint.kt` and SkyHanni-REPO `Garden.json`: y 207 | -373.5 207 -810.5, source and doc |
| `chat.fishing.own_death` | A name in lower case (gorF) was refused | Feesh `SeaCreatures.kt` | Accepted |
| `CombatTest`, Golden Ghoul | Invented level and health | Recordings: `[Lv65] <undead icon> Golden Ghoul 20,000/20,000❤` | Real form |
| Notes at `WORM_THE_FISH`, `LavaViewPlan`, `Etherwarp.hop`, `ROAMERS` | Source missing or not at hand | Feesh `FishingProfitDrops.kt`, SkyHanni `GoldenFishTimer.kt` (Stranded), Skyblocker `TeleportOverlay.java`, recordings | Named |

## Confirmed

- `You were killed by`: Feesh `PlayerDeathAlert.kt` lists the same names, with both helpers. SkyHanni `PlayerDeathManager.kt` has the leading space.
- Roamers: SkyHanni `AreaMiniBossFeatures.kt`, `MobHighlight.kt`; Golden Ghoul and Voidling Extremist are in the recordings. Corrupted ones have
  their own outline already.
- Hunting tools: SkyOcean `hunt_axes.json` (all five); lassos, nets, Black Holes and the type words (`RARE AXE`, `UNCOMMON FISHING NET`) in Skysoft `items.json`.
- Ascension Rope: it is in the recorded Crystal Hollows Sack, and its text names the Dwarven Base Camp (Skysoft `items.json`).
- `Enabled: No` for the red attribute mark: SkyHanni `AttributeShardsData.kt`. `Enabled: Yes` is recorded.
- Stridersurfer is caught in lava on Galatea: Feesh `SeaCreatures.kt`. Safari entrances: the four biome nodes of SkyHanni-REPO `SAFARI.json`.
- Trophy catch lines, sea creature lines, summon tags and Heart menus are read by patterns of earlier rounds. The items of `/hotm`, `/hotf`, the Fusion
  Machine and the beacon are in no recording, so the new hover cards were not replayed.
- No real player name or balance in the new tests.

## For others

- `SmoothTeleport.range` (performance) has the same condition: a Necron's Blade without the three scrolls counts as a 10 block jump.
- No row of `unproven.tsv` to drop or replace.
