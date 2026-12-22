# Combat bug hunt (2026-12-22)

Scope: `features/combat` (281 main files), newest features first. Bugs only, no style or speed work.
Two fixes needed small changes in `domain`. Each fix has a regression test.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `domain` `MobReader` (#443) | A name tag with status icons after the heart, or after `N Hits`, did not match, so the mob was lost for every feature. | Icons after the heart or the hits are accepted. Sources: Feesh `EntityUtils.kt`, SBO `OverlayExamples.kt`. |
| `SupplyRun` (#837) | Only Giants holding a chest counted as Kuudra supplies. Odin `KuudraUtils.kt` picks them by a held item whose name ends in "Head". A Giant under the lava put the marker under the lava too. | Chest and player head both count. The marker is lifted to the surface when the Giant is under it and you are not. |
| `domain` `GameSession`, `SidebarState` | The server id came only from the sidebar, seconds after a hop. Data from the new server was filed under the old one, then wiped. A dragon already up was recorded and announced twice, and a Broodmother stage went to the wrong server. | The Mod API server name is used at once (`mini13DV` is `m13DV`, seen three times in the live recording). |
| `FactionQuestBook` | A new day was noticed only when no quest name repeated. Rescue Mission repeats daily, so daily kills, Kuudra runs, reputation and claimed marks were never cleared. | A new day is at least one quest gone and at least one new. |
| `AshfangFight` | Joining a fight near its end saved the last few seconds as your best time. | Such a fight counts as a kill without a time. Saved data still loads. |
| `PlayerTags` | The tab list shows only you for about a second after a hop. Tagged players already there were then announced as arriving. | A list with only you in it is not taken as the lobby until six polls have passed. |
| `SlayerProfit` | After joining, the first profile name dropped the quest already on the sidebar. That boss got no coins, fee or loot. | Only a real profile switch starts over. |
| `MatriarchClock` | Dying after the last pearl replaced the daily wait with ten minutes, then said "Heavy Pearls ready" with none left. | The daily reset still counts. |

## Checked, nothing to fix

- Kuudra: profit, overview, keys, priority, spots, pearls, build, health, danger, arrow poison.
- Trevor, dragon profit and the Superior alert, End Stone Protector, Broodmother, Arachne, area bosses,
  Crimson minibosses, Vanquisher.
- Dojo and its seven guides, Crimson NPCs, rescue missions.
- Slayer: tracker, spawn estimate, RNG meter, levels, rewards, minibosses, wrong quest, records, cleanup,
  Revenant, Tarantula, Voidgloom glyphs, heads and laser, Blaze daggers and fire, Bloodfiend.
- Ghosts, Zealots, Ender Nodes, special mobs, summons, deployables, Fire Freeze, Ragnarock, Healing Melon.
- Mob health, mob types, mob highlight, Bestiary, stacks, ability areas, damage numbers, cells, cocoons.

## Needs a live check or a decision

- **#837:** no recording shows what a supply Giant holds. Record one Kuudra supply phase.
- **Exact crate position:** the crate is about 3.7 (Odin) to 4.5 (Skyblocker) blocks in front of the Giant.
  We mark the Giant, because our mob data has no facing. That needs an API change.
- **"Drop here" in Kuudra:** the drop tag text is unverified. Odin uses fixed spots, so our guide may stay empty.
- **Mega servers:** no recording pairs a `mega` name with its sidebar id, so those still wait for the sidebar.
  So does the first SkyBlock join.
- **Kuudra pet bonus** on essence in `KuudraChestValue`: no reference found.
- **Dragon weight** uses a base of 300/250/200, SkyHanni 200/175/150. Ours is a documented choice.
- **Protector fight time** starts at the first sighting if you arrive late.
- **Vanquisher pity** is saved every 25 kills, so a profile switch can lose up to 24.
- **Rescue missions** reset at UTC midnight here. The real time is unverified.
- **Slayer "boss soon" alert** also shows at login if the quest is already past the limit. Wanted or not?
- **Dojo** may fire its `test_started` trigger twice if the sidebar beats the chat line.

## Tests

`:features:combat:check` and `:domain:check` are green (997 and 431 tests). The other feature modules read
the same mob names and server id, and were not run here. For seven of the eight fixes the new tests were
seen to fail on the old code. The Ashfang test needs a method the old code lacks, so it could not be run there.
