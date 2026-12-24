# Round 27: world and faction quests (PR 1333)

Read whole: AreaList, AreaGuide, AreaReach, AreaSearch, AreaPlaces, GuideLine, BerberisSizes, BerberisFields, BerberisDisplay (changes),
RiftBerberis, DianaBlade, DianaGear, DianaGearRead, DianaGearPlan, DianaPetRules, RiftGuide, RiftGuidePlaces, QuestLead, QuestPlace,
CrimsonQuests (without its last helpers), their data, tests and words, tools/world, and `WalkedPaths.mappedGround`.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| DianaBlade, DianaGearRead | A blade stores today's Looting as `looting_new` and an old one as `looting` (old 5 is today's 7), and Prosecute in capitals. So a finished blade was told that Looting and Prosecute are missing, and Looting VII was ranked as an upgrade (SBO AchievementManager.kt, Skyblocker ItemUtilsTest.java) | Both names and both spellings are read |
| DianaGear | Looting VII was priced under the Bazaar's old id, which has no orders (SBO ItemPrices.kt) | The new id first, then the old one |
| DianaPetRules | A rule with a favourite Griffin has a star before its level ("Equip: ⭐ [Lvl 100] Griffin", Skyblocker ChoosePetLevelAdder.java). It counted as missing | It counts |
| AreaGuide | A press on a place whose last entrance was dropped while the list was open failed with an exception, and the list closed without a word. Easy to meet: the entrance is dropped three seconds after a line ended there | A bundled place of that name, else the same message as the command |
| AreaList | Opened while the island was not known yet, or kept open over a change of island without a new connection, it stayed empty or on the old island | It fills itself; the typed words stay |

## Checked, nothing to fix

- `/sbu area near`, `off`, `forget`, names and brackets keep yesterday's rules (PR 1331): any entrance is an arrival, own entrances survive a
  line that ended early, the exact name wins. A warp closes the list. No bundled places on Alpha. Every island opens and searches (new test).
- Distances are measured once from where the list was opened, at most ten places in a tick for a whole kind; the Rift list once a page.
- The Rift list names a place only after a word like "Talk to" and only when one place fits; people with several places are left out.
- The bush count needs the wand in hand in the Dreadfarm, and leaves once the field was learned.
- Blade and pet rules are kept per profile; the blade in hand is read again when the profile arrives late.
- Quest marks: at most three, only while the way shows, gone with it, after a warp, in a rescue and with the switch.
- `WalkedPaths.mappedGround`: one list for a map, dropped with the island and the setting. No fault found.

## Data

SkyHanni-REPO at cf1cf3a7 has an MIT licence, and the files used carry no other notice. `berberis_fields.csv` and `diana_blade_enchants.csv` are the
file's values; the 13 new rows of `area_places.csv` are its nodes one block lower (eye to feet), as the older rows are.

## Needs a live check or a decision

- Hold a Daedalus Blade with Looting VII and Prosecute VI and hover it: neither may be listed.
- Open the Autopet rules with a favourite Griffin in a rule: "set", not "missing". Is the title always "Autopet...", and what do two pages look like?
- Rift Guide: is each listed place the one the task means? The task texts are UNVERIFIED (no mod reads them).
- Is The 7th Sin a place a player can reach? The source also tags that node `dev`.
- SBO's guide has Sharpness and Smite on one blade; we call them alternatives, so a blade with one is not told of the other.
- Not in this PR: DianaDrops prices a Looting VII drop under the old Bazaar id too, and the enchantment tables in `features/items`
  (EnchantTable, EnchantShort, AnvilPlan) do not know `looting_new` or `PROSECUTE`.
