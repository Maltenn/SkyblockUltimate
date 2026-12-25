# Options compared: events, the Rift, pets and world guidance (2026-12-25)

Question: does somebody who comes from another mod miss an option in a feature we already have?
Nothing below was checked on the live server.

| Rival | Read | Options, about |
| --- | --- | --- |
| SkyHanni | `config/features/event`, `rift`, `pets` | 530 |
| SBO | all setting categories, without debug | 190 |
| Skysoft | `EventFeatureConfig.kt` | 60 |
| Skyblocker | `OtherLocationsCategory.java` | 20 |

## Built

1. **Waypoint import keeps the look.** Replacing a place kept neither marker type nor opacity. Now it does, and SBU shares carry both.
2. **Disabled places stay hidden** when they come from Skyblocker or Skytils, unless the whole group is off.
3. **Waypoint look for every module.** Chests, hotspots, crystals, veins, shafts, pests, visitors, nodes, plants, supplies and
   more follow `helpers`. Marks on mobs, danger rings and puzzle steps keep their own look on purpose.
4. **Galatea warps by its menu name**, `moonglade`. `galatea` still finds it.
5. **Siamese Lynx:** green outline on the cat that can be hit (`world.diana_info.lynx`, on). From SBO (Apache-2.0).
6. **Line to the nearest shared rare mob** (`world.diana_share.line`, on).
7. **Only the rare mob while it lives** (`world.diana_burrows.rare_focus`, off): hides burrow markers meanwhile. SkyHanni's Focus.
8. **Line to the next burrow is on by default**, as in SkyHanni, SBO and Skysoft, and starts at the body, so it does not lag.
9. **Low particle setting:** after three casts without a trail one line names `/pq extreme`. Skysoft sends the command itself, we do not.
10. **Hide players around a rare mob** (`world.diana_rare.hide_players`, off). Party members stay.
11. **Other blocks an arrow may mean** (`world.diana_burrows.arrow_others`, off).
12. **Line when all eggs are out** (`world.hoppity_eggs.all_out`, off).

Also removed: a trigger in the docs (`diana.lootshare_everyone`) that no code has.

## Open

- **Loot share of the party** (who is safe, a line to tell them): SBO and Skysoft have it. Left to the parity thread, which has it.
- **Buttons Enigma Soul** (built since: `world.rift_buttons`)**:** SkyHanni marks the 56 wooden buttons left to press. Left to the team on Rift souls. The places are in
  SkyHanni-REPO `constants/rift/RiftWoodenButtons.json` (MIT).
- **Hide players around an egg:** SkyHanni makes them see-through. Only worth it if players ask, eggs are rarely crowded.
- **Rift time on other players' name tags:** the text below a name is not something our name tag api can change.
- ~~**Splatter hearts:** SkyHanni marks them. A new feature.~~ Built: `world.rift_hearts`.
- ~~**Shiny Orbs and the Pig pet warning:** SkyHanni. A new feature.~~ Built: `world.shiny_pigs`.

## Not taken on purpose

- Automatic party or all-chat posts (SBO, Skysoft, SkyHanni): a key press sends one line in ours.
- A key that answers the Sphinx, faster Aspect of the Void, click helpers in Ubik's Cube and the Carnival: against our rules.
- Blocking the use of a portal and clicks: we warn, the player decides.
- Achievements, recording clips and a chunk cache for the Hub (SBO).
- Styles for pet icons, orbit and ring (SkyHanni), position switches and most colour switches: `/sbu hud`, looks and the shared
  waypoint look cover them.
- Own text for each drop message (SBO): `everyday.chat_alerts` has templates with placeholders.
