# Game text audit: combat, first half

Rule 14 check of the text merged since 2026-12-21: the 55 listed patterns and the listed files (Kuudra, Dojo, Matriarch,
dragons, End fights, Ghosts, Healing Melon, quests, head skins). Proof is a recording of ours first, a reference mod second.

| | |
| --- | --- |
| Listed patterns checked | 55 |
| Confirmed as written | 54 (3 of them, the slayer menu lines, were settled by the second half) |
| Listed pattern that could not match | 1 (`slayer_level_progress`, fixed by the second half) |
| Text faults fixed here | 4 (below) |
| Relabelled to VERIFIED | 6 (`reputation_header`, `reputation_count`, `slayer_quest`, `broodmother`, `dragon_eyes`, `protector_phase`) |
| Listed, still UNVERIFIED | 0 of ours; parts of some patterns stay unproven, see the last section |
| Hidden reads | 1 found and fixed (the tab lines below); the others compare an id, a parsed word or a proven area name |

"Confirmed" mostly means that a reference mod reads the same text live: we have no recording of a Kuudra run, the Dojo,
the Matriarch or a dragon fight.

## Fixes

| Where | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| AreaBosses, Broodmother, EndProtector, SuperiorDragon, DragonProfit (tab list) | The boss lines are indented lines under `Area: The End` and `Area: Spider's Den`. Five features waited for widgets named `Protector`, `Eyes placed`, `Dragon` and `Broodmother`, which never come, so nothing was ever read from the tab list: no Broodmother or Protector stage on the Bosses card, no eyes or dragon for someone who joins late | recording 2026-12-17: `Eyes placed: 0/8`, `Protector: Agitated`, `Broodmother: Imminent` | `AreaTab` hands each of those lines over once until it changes |
| `tab.combat.protector` on the Bosses card | The stage words seen live, `Disturbed` and `Agitated`, were unknown to it | recording 2026-12-17 | It also reads `protector_phase`, in the order the Protector card uses. `Resting` shows no row |
| Matriarch.java | Heavy Pearls were found by item id only. The skin the settings text called known was in no list | SkyHanni MatriarchHelper.kt reads the skin; SkyHanni-REPO constants/Skulls.json `HEAVY_PEARL` (MIT) | Added to `HeadSkins` |
| FactionQuest.java | Trophy fish quests for `Obfuscated-1` to `-3` were spelled with a space, so they were not known as fishing quests | recording 2026-12-17 (Trophy Fish widget and chat) | Hyphen |

Reading the tab list for the first time needed two guards, both tested: the tab list comes a moment after chat, so its
`Eyes placed` can raise the count and never lower it, and a dragon that shows there before the chat line is only "late"
when no eye was seen before.

Four of those five features are in the second half's files; that audit had not touched the tab lines.

## Notes, not changed

- The order Resting, Dormant, Agitated, Disturbed, Awakening is from the wiki. In our recording the End shows
  `Disturbed` on one visit and `Agitated` on another, never a change between them.
- `chat.combat.kuudra_end` accepts extra wordings nobody has seen, beside the known one. Harmless.
- `KuudraProfitPatterns.STAR` counts stars by colour code. Menu lore has lost its colour codes, so a chest opened from
  the Croesus-like overview may show no star count; the salvage hint then stays away.
- Live, the Crimson Isle tab list also has `Daily Quests:` with ` Matriarch: Available`. The Matriarch timer could read it
  instead of estimating the reset.

## Still unproven

One line each, with what to do about it, is on the coordinator's list: Kuudra key material lines and star colours, the
`Dropship` and supply tags, the Dojo's area name, protection line, minutes and negative points, Healing Melon hearts, the
plural of the Matriarch's cubs line, other players' eyes in chat, the dragon essence amounts, and the words `Resting` and
`Dormant`.
