# Game text audit: combat, second half

Rule 14 check of the text merged since 2026-12-21: 55 listed patterns and the 117 listed files, plus the
patterns those files share with the slayer menus, the RNG meter and the Bosses card. Proof is a recording
of ours first, a reference mod second.

| | |
| --- | --- |
| Listed patterns checked | 55 |
| Confirmed as written | 52 (17 live, 35 by a reference) |
| Listed patterns whose expression was wrong | 1 (`bestiary_magic_find`) |
| Wrong text beside the list, fixed | 6 (below) |
| Relabelled | 34, of which 33 up to VERIFIED and 1 down to UNVERIFIED |
| New patterns | 4 (`arachne_defeated`, `slayer_progress_bar`, `slayer_level_current`, `slayer_rng_percent`) |
| Listed, still UNVERIFIED | 2 (`trevor_time_left`, `trevor_location`) |
| Hidden reads of game text | none found that needed a pattern |

"By a reference" means another mod reads the same text live, not that we saw it. For Ashfang's
`ashfang_own_death` only the general death line is known, not one with his name.

## Fixes

| Where | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `menu.combat.slayer_rng_progress`, SlayerRng.java | The selected drop writes `Progress: 10.5%` and the amounts on the next line. Only the other drops have `Slayer XP: a/b`, so the meter never filled from the menu. | recording 2026-12-17 (Revenant Horror RNG Meter) | Reads the two lines |
| `menu.combat.slayer_level_progress`, SlayerLevelMenus.java | The heading `Wolf Slayer XP to LVL 8:` stands alone and the amounts follow as `154,765/400k`. Level and XP were never read in a boss's menu. | recording 2026-12-17 (Boss Leveling Rewards) | Reads the next line and k/M amounts, `Current LVL: 7` as a fallback |
| SlayerLevels.java | Sven Packmaster V exists (1,500 XP). The panel and the tier tooltip left it out. | recording 2026-12-17 (Sven Packmaster menu) | Tier V for Wolf. Voidgloom and Inferno stay at IV |
| SlayerLevels.java | The Tier V boss is also called `Packmaster Soul` | SkyHanni MobFilter.kt, BossType.kt | Known as the Wolf boss |
| Tier tooltip, SlayerLevelMenus.java | The hovered lore holds icon glyphs that the menu's lines have lost, so no Sven tier matched | recording 2026-12-17 (Bloodfrenzy line), ItemHooks.java | Compared without icons |
| `chat.combat.arachne_awakening`, Arachne.java, AreaBosses.java | After a Crystal she says `So it is time.` at once and `I have been waiting.` 6 s later. Both counted as her arrival: the countdown vanished at once and the fight clock ran about 20 s too long. Her last words also counted as a fight. | recording 2026-12-17; arrival lines from SkyHanni ArachneKillTimer.kt | Both lines belong to the awakening. While a countdown runs only the two arrival lines or her body start the fight. New `arachne_defeated` |
| `menu.combat.bestiary_magic_find` | Menu lore has lost the icon: `+6  Magic Find` | recording 2026-12-14 (menus) | The icon is optional |

Examples nobody had recorded were replaced (`[BOSS] Arachne: Welcome!`). Two Trevor sources named SkyHanni
files that do not exist: Pelts is in CurrencyApi.kt, and `Tracker Mob Location:` has no reference at all.

## Notes, not changed

- `SlayerLevelMenus.LOCK` is a guess. With wrong words the panel recommends a tier the player has not
  unlocked, and Sven V is now one of them.
- BossClock.java estimates 40 s for a Crystal. In the one recorded summoning her third line came after 12 s;
  the Arachne card expects 21 or 37 s.
- `iconLines` gets the raw lore, `MenuItem` the cleaned lore. ComposterUpgrade and PlotCosts (garden) look their
  tips up by lore too: worth a check by that area.
- docs/game-state.md still shows the old labels of the patterns relabelled here.
