# Round 6, fight: combat, fishing, mining and foraging of PR #1469

Scope: `eaf305996..HEAD` in `features/combat`, `features/fishing`, `features/mining` and `features/foraging`.

7 new patterns, 1 hidden read (`Jawbus Follower`), the constants and the pod data were checked. In what could be checked, no regex, scope or label
was wrong. Fixed: 2 invented examples, 5 source notes. **Five patterns, the lengths and the pods could not be checked, see the next section.**

## Not checked: Athen and IQ

Both mods are cited but are not in `sources/`, and this round worked without GitHub. So nobody re-read them here. Their labels
stay as the author set them; this round does not confirm them:

- `chat.combat.kuudra_cannonball` (Odin only proves the perk's name, `RemovePerks.kt`), `title.combat.kuudra_cannon_count`,
  `chat.combat.kuudra_fuel_recovered`, `chat.combat.ichor_cast` (the Skysoft item list only proves the spell's name) and
  `chat.combat.ichor_party`.
- The lengths in `KuudraClocks` (178, 102, 9 and 35 + 20 per number) and that Vengeance runs from the first hit.
- `KuudraPod`: the boxes, the landing place, the commit, the copyright line and that Athen is BSD-3-Clause. The licence file
  holds the full BSD-3-Clause text; no local source knows the pods.

To settle it: put both projects in `sources/` and compare those files.

## Changed

| Where | What was wrong | Proof | Change |
| --- | --- | --- | --- |
| `chat.combat.kuudra_death` | The example ended in `and became a ghost.`, a form the references only quote for dungeons | SkyHanni `PlayerDeathManager.kt`; the four different deaths in the recordings of 2026-12-17 (other mobs) have the plain form | Plain example, source named. The pattern reads both |
| `chat.combat.ability_hit` | Invented numbers | Skyblocker `ImplosionFilterTest.java`, `SpiritSceptreFilterTest.java` | Their example and names |
| `IchorPools` radius and time, and the doc | Said to be the wand's text. The wand names only the spell and 30 stacks | Skysoft `items.json`, `HOLLOW_WAND` | Named as the wikis' numbers |
| `Vengeance.DELAY`, and the doc | Only wikis and Athen named | Skysoft `items.json`, all three fire daggers: `after 6s if the Hellion Shield has switched attunement` | Source named |
| `Jawbus Follower` | No test with a real tag | Feesh `EntityUtils.kt`: `[Lv250] ♆✰☮ Jawbus Follower 3M/3M❤` | Test in `MobReaderTest`, old and new icons |

## Confirmed

- Fire dagger ids and the attunement line: Skysoft `items.json`. Shield hits after ` ♨`: SkyHanni `DamageIndicatorManager.kt`.
- Elle's lines that start and stop the clocks: Odin `KuudraUtils.kt`, Skyblocker `Kuudra.java`.
- Hollows edge: 202 to 823 on both axes, Skyblocker `CrystalsLocationsManager.java`. Worm cooldown 30 s: SkyOcean `Scathas.kt`.
- Safari: mode `safari` (SkyHanni `IslandType.kt`, Skyblocker `Location.java`); catches and shares as in SkyHanni
  `AttributeShardsData.kt`. A floor drop is rightly no catch.
- Cocoons: the caught line (SkyHanni `CocoonAPI.kt`, SBO `DianaMobDetect.kt`). The rare names follow our own lists, by test.
- No real player name or balance in the new tests and docs of this share.

## For the joined list of unproven text

- **Drop row** `chat.combat.ability_hit`: Skyblocker's tests quote the line.
- In the row with `chat.combat.kuudra_fuel_recovered, chat.combat.kuudra_death`: drop the second key.
- **Replace row** `JawbusShield.java#followers`: the tag is proven. Open is when the shield stands: `JawbusShield.java#shields`.
- New row `KuudraClocks.java#lengths`.
