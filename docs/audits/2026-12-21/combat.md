# Combat pattern re-audit (2026-12-21)

Scope: `features/combat/` main and test, about 150 text patterns in 170 source files. The work
was split into five groups: slayer core, slayer bosses, Kuudra and Crimson, End and Spider, and
mobs and stats. Every changed regex and every new example was run against the reference
strings before it went in. Test: `./gradlew :features:combat:test -PskipPlatform`, green
(703 tests, 0 failures, 0 skipped).

## Playtest bugs

- **#507 (slayer spawn estimate disappears on the Combat XP quest line): pattern mismatch,
  fixed.** `sidebar.combat.slayer_progress` only accepted the unit `Combat XP` or `Kills`, but
  the live sidebar shows `(1,777/10k) Combat` with no "XP". That line appears 146 times in our
  recording `testkit/src/test/resources/recordings/live/2026-12-14-guide-1.jsonl`, and
  SkyHanni's check is a plain `contains("Combat")`. Because the line never matched, the quest had
  no amount and `SlayerSpawn` hid the estimate. The same miss also disabled the `KillCheck`
  exact-count check and `SlayerWrong`'s progress steps. The unit is now `Combat(?: XP)?|Kills`,
  with the live examples and a regression test in the new `SlayerTrackerTest`.
- **#510 (Zealot card does not count Zealot Bruisers by default): wrong default, fixed.**
  `NAME` already matched Bruiser tags, but `combat.zealots.count_bruisers` defaulted to `false`,
  so every death in the Bruiser Hideout was dropped. Skyblocker (`TheEnd.isZealot`) counts any
  "zealot" mob, Bruisers included, and its bestiary total is the whole family. The setting now
  defaults to `true` and the Bruiser match is narrowed to "Zealot Bruiser". `ZealotTest` covers
  both settings, and docs/combat-fishing.md was updated.

## Counts

| Group | Patterns checked | OBSERVED confirmed | Fixed | Relabelled | UNVERIFIED -> OBSERVED | Still UNVERIFIED | Hidden reads found / moved |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Slayer core | 33 | 20 | 6 | 1 | 1 | 12 | 4 / 0 |
| Slayer bosses | 13 | 13 | 3 | 3 | 0 | 0 | 13 / 0 |
| Kuudra, Crimson | 33 + 1 new | 21 | 5 | 7 | 4 (+1 new) | 7 | 3 / 0 |
| End, Spider, Zealots, Summons | 41 | 33 | 4 | 1 (to UNVERIFIED) | 0 | 7 | 7 / 0 |
| Mobs, stats, Bestiary | 22 | 16 | 5 | 5 | 5 | 0 | 7 / 0 |
| **Total** | **142 + 1 new** | **103** | **23** | **17** | **10 (+1 new)** | **26** | **34 / 0** |

None of the hidden reads were moved into patterns. Each one is one of these:

- a pre-filter before a real pattern runs;
- a comparison with a name that `MobReader.NAME` has already parsed, or with a canonical quest
  name;
- a widget name produced by the domain tab parser;
- an item id or block id;
- a zone lookup table whose names are confirmed as sidebar locations.

The one worth changing later is `SlayerRewards.java:240`. It compares the menu title by exact
string, and could use `SlayerLevelMenus.TITLE` instead.

## Fixes

| Key | What was wrong | Reference | What changed |
| --- | --- | --- | --- |
| sidebar.combat.slayer_progress | Required "Combat XP"; the live line says "Combat" (#507) | our 2026-12-14 recording; SkyHanni SlayerApi.kt, SlayerBossSpawnSoon.kt | Unit is now `Combat(?: XP)?`; live examples added |
| chat.combat.slayer_miniboss_spawned | Only matched the "MINI-BOSS X has spawned!" form | Skyblocker SlayerMinibossSpawnFilter.java, Skysoft SlayerQuestState.kt | Also matches "SLAYER MINIBOSS! The X spawned!"; anchor is now "SLAYER MINI" |
| menu.combat.slayer_rng_none | Line ending was fixed at "selected."; was UNVERIFIED | SkyHanni RngMeterInventory.kt | Contains-style match; now OBSERVED |
| chat.combat.slayer_rng, chat.combat.slayer_drop, mob.combat.slayer_hits, sidebar.combat.slayer_boss | Regexes were right, but reference examples were missing | SkyHanni SlayerAchievements.kt, GhostTracker.kt, DamageIndicatorManager.kt; Skyblocker SlayerManager.java | Examples added, including the `\uE01A` Magic Find form |
| SlayerAreas island scope | Compared raw modes only | api Islands.java | Now goes through `Islands.id` |
| mob.combat.hellion_shield | Exactly one space was required before ♨ | Skyblocker AttunementColors.java; SkyHanni DamageIndicatorManager.kt | Spacing around ♨ is now flexible |
| item.combat.dagger_attuned | Only had a Spirit example | SkyHanni BlazeSlayerDaggerHelper.kt; Skysoft item lore | "Attuned: Ashen" added |
| mob.combat.fire_pillar | Hit count was limited to one digit | SkyHanni FirePillarDisplay.kt; Skyblocker FirePillarAnnouncer.java | Hits group is now `\d{1,2}` |
| chat.combat.kuudra_end | Missed Elle's end-of-run line | Odin Misc.kt | Branch and example added |
| chat.combat.kuudra_collected (new) | Elle's "Great work collecting my supplies!" line was not read | Odin KuudraUtils.kt | New pattern; `SupplyRun` moves to BUILD on it |
| chat.combat.kuudra_supply_recovered | Was UNVERIFIED | Odin SupplyHelper.kt | Now OBSERVED; example without a rank added |
| mob.combat.kuudra_drop_done | Was UNVERIFIED; the real tag was missing | Odin KuudraUtils.kt ("✓ SUPPLIES RECEIVED ✓") | Now OBSERVED with the real tag |
| mob.combat.kuudra_build_total, mob.combat.kuudra_build_pile | Were UNVERIFIED | Odin KuudraUtils.kt | Now OBSERVED; regexes unchanged |
| item.combat.ragnarock_header | Could not match the real "  RIGHT CLICK" ending | Skyblocker ItemAbility.java, ItemUtilsTest.java | Optional "⦾ " prefix and a trailing part allowed; real lore lines added |
| chat.combat.ragnarock_cancelled | Two of its three examples were invented | SkyHanni ItemAbilityCooldown.kt, Odin Ragnarock.kt | Replaced with the real "due to being hit!" and "due to taking damage!" lines |
| sidebar.combat.end_boss_hp | Only accepted ❤; Hypixel now sends U+E010, so Protector and Dragon HP never read | SkyHanni ScoreboardPattern.kt, DragonFeatures.kt | Accepts ❤ or a private-use icon, and decimals |
| chat.combat.summoning_eye | Magic Find spacing variants were missing | SkyHanni GhostTracker.kt, RareDropMessages.kt | Spacing made flexible; examples added; still UNVERIFIED |
| mob.combat.zealot_bruiser | Too broad (`.*bruiser.*`) and off by default (#510) | Skyblocker TheEnd.java | Narrowed; counted by default |
| mob.combat.summon_tag | Required a trailing heart | SkyHanni MobFilter.kt | Heart is optional; `\uE010` example added |
| tab.combat.protector | Labelled OBSERVED, but the reference only proves "Protector: (text)" | SkyHanni TabWidget.kt | Relabelled UNVERIFIED |
| menu.combat.bestiary_families | Needed a value on the same line | SkyHanni BestiaryApi.kt | Value is optional; BestiaryPage now reads the last word of the bar line |
| mob.combat.corrupted | Was UNVERIFIED, had no example, and rejected trailing glyphs | Feesh EntityUtils.kt, SkyHanni MobFilter.kt | Captured example added; now OBSERVED |
| chat.combat.rune_drop | Only "◆ " was allowed before the rune name | SkyHanni ChatFilter.kt | Any glyph allowed before the name; trailing spaces allowed |
| mob.combat.type_icons | Legacy glyphs ☮ ♆ ⚙ ♣ ✰ were missing | Feesh EntityUtils.kt | Glyphs and examples added |
| combat.damage_splash | Regex was right, but reference examples were missing | SkyHanni DamageIndicatorManager.kt, Skyblocker CompactDamageTest.java | 6 examples added |
| item.combat.stack_bonus, stack_symbol, stack_max, stack_decay | Labelled "no reference" | Skyblocker ItemUtilsTest.java, SkyHanni FarmingFortuneDisplay.kt | Now OBSERVED with captured lore |
| ArmorStacks ferocity | Missed the dungeon "Skills" tab widget | SkyHanni TabWidget DUNGEON_SKILLS_AND_STATS | Now reads it too |
| Island checks in SpecialMobs, MobTypes, Deployables | Raw mode strings | api Islands.java | Now go through `Islands.id` |

## Still UNVERIFIED (need a playtest step)

| Key | Feature | In-game step |
| --- | --- | --- |
| name.combat.slayer_fight_timer | Slayer boss timer, SlayerBest | Spawn any slayer boss; record the name tags under it |
| menu.combat.slayer_level_button | SlayerRewards | At Maddox, open a boss and record the "Boss Leveling Rewards" item |
| chat.combat.maddox_phone, maddox_no_answer, maddox_no_reception | Phone cooldown | Call Maddox from the Abiphone three times: once answered, once unanswered, once from a dead zone |
| menu.combat.slayer_level_progress, slayer_level_maxed, slayer_tier_reward, slayer_line_level, slayer_tier_locked | SlayerLevelMenus | Open the Maddox menu and each tier menu; record the lore, including a locked tier and a maxed line |
| menu.combat.slayer_rng_progress ("Stored XP:" form) | SlayerRng | Open a boss RNG Meter with a drop selected |
| mob.combat.player_candidate, mob.combat.single_word | Kill XP attribution | These are our own filters, not game text |
| chat.combat.kuudra_supply_picked | Kuudra supplies | Kuudra T1: pick up a supply crate and record the chat line |
| mob.combat.kuudra_drop_open | Kuudra supplies | Record the name tag over an empty drop spot during the supplies phase |
| mob.combat.kuudra_build_pile_done | Kuudra build | Record what a pile's stand shows at 100%, or whether it disappears |
| mob.combat.kuudra_dropship | Kuudra danger | Higher tier run: record the Dropship ghast's name tag |
| item.combat.ragnarock_gain | Ragnarock | Hover a Ragnarock Axe while recording; capture the full lore |
| action.combat.ragnarock | Ragnarock | Cast Ragnarok; check whether the action bar shows "-X Mana (Ragnarok)" |
| action.combat.fire_freeze | Fire Freeze | Cast the Fire Freeze Staff; check whether the action bar shows "-X Mana (Freeze)" |
| chat.combat.arachne_bored | Arachne | Summon Arachne, leave her alive about 10 minutes, record the despawn line |
| chat.combat.dragon_eye_other | Superior Dragon | Watch another player place an eye; record the line with their rank |
| tab.combat.protector_phase, tab.combat.protector | End Protector, Area bosses | In The End, record the tab "Protector:" widget through every stage |
| mob.combat.summon_tag | Summons | Spawn a necromancy soul; record its name tag |
| chat.combat.summoning_eye | Zealots | Kill a Special Zealot; record the eye drop line |
| mob.combat.zealot_bruiser | Zealots | In the Zealot Bruiser Hideout, record a Bruiser name tag |

Labelled OBSERVED, but parts still need a live check:

- **mob.combat.fire_pillar:** whether the hit count counts down below 8, including the "1 hit"
  form.
- **mob.combat.atoned_boom:** the full tag. Only "Boom!" is known.
- **MobType glyph assignments U+E070 to E086:** only five are anchored in a reference.
- **Orb, lantern and Umberella lifetimes.**
- **Fervor and Hollow set lore.**

## Live risks unit tests cannot catch

**Ragnarock and Fire Freeze**
- A Ragnarock cast only starts from a "-X Mana (Ragnarok)" action bar part. SkyHanni reads
  "CASTING IN" / "CASTING" / "CANCELLED" instead. If the mana part never appears, the feature is
  dead. Suggested domain change: an action bar pattern for those words (see the domain notes
  below).
- Fire Freeze only confirms the cast through "Freeze" on the action bar, which is unverified.

**Health and damage glyphs**
- Hypixel's private-use health glyph U+E010 may replace ❤ in name tags. Boss HP now accepts it,
  but domain `MobReader` and the `DamageSplash` suffix should accept it too.

**Name tags near the boss**
- The Hellion shield, Bloodfiend and Boom tags are only seen if `MobReader` groups them into the
  boss's lines. Our search box differs from SkyHanni's and Skyblocker's.
- Nukekubi, glyph, Ichor, Spring and cocoon skull textures are empty by default, and so are the
  `PitWatch` pit blocks. Those features guess or stay inactive until the values are filled in.

**Zealots**
- Zealots counts every nearby Zealot death; Skyblocker counts only the ones the player hit. That
  overcounts in a crowded lobby. `MobDied.hitByPlayerRecently` is unused.
- No reference reads the Summoning Eye drop line, so the eye streak may never reset.

**Slayer quest**
- The quest is read only from the sidebar. SkyHanni falls back to the tab "Slayer" widget.
- The spawn-soon alert now runs for XP quests (85% by default); its pacing on live XP steps has
  never been tested.

**Areas and island scope**
- Arachne and Dragon area names, and the Crimson miniboss zones (Mage Outlaw's above all), are
  compared with names taken from reference map data. A ⏣ prefix or another form would hide them.
- The `@RegisterFeature` island lists use Mod API mode ids, and those are correct.
  `kuudras_hollow` and `the_end` in those lists never match a mode, but they are harmless next to
  `kuudra` and `combat_3`. All runtime checks now compare through `Islands.id`.

**Other**
- Kuudra's body is found by a magma cube at least 8 wide. It depends on the hitbox the server
  sends.
- Vanquisher does not handle the party "Vanquisher dead!" message, so a shared spawn stays until
  it times out.

## Changes for the lead (outside combat)

- `api/.../world/DeployablePatterns.java`:
  - TIMER should be labelled "SkyHanni Deployable.kt; OBSERVED".
  - OWNER should be labelled "no reference; UNVERIFIED", with a playtest step: place an orb with
    a friend nearby.
- `domain/.../world/MobReader.java`: accept `\uE010` in the health glyph class.
- `domain/.../actionbar/ActionBarState.java`: add the Ragnarock CASTING / CANCELLED action bar
  pattern (SkyHanni ItemAbilityCooldown.kt).
- `domain/src/test/.../SidebarParserTest.java:83,89`: use the live form `(12/1,500) Combat`.
  Optional.
- `docs/game-state.md`, the rows for these keys:
  - `sidebar.combat.slayer_progress`: list the live form and the recording.
  - `chat.combat.slayer_miniboss_spawned`: add the new variant.
  - `menu.combat.slayer_rng_none`: now OBSERVED.
  - The new `chat.combat.kuudra_collected`.
- `playtest.json`: steps for the UNVERIFIED table above.
