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
- **Rescue missions** reset at UTC midnight here. The real time is unverified.
- **Dojo** may fire its `test_started` trigger twice if the sidebar beats the chat line.

## Tests

`:features:combat:check` and `:domain:check` are green (997 and 431 tests). The other feature modules read
the same mob names and server id, and were not run here. For seven of the eight fixes the new tests were
seen to fail on the old code. The Ashfang test needs a method the old code lacks, so it could not be run there.

## Second pass: warps

Every island change starts all features again with empty fields. `WarpMemory` now keeps what must stay. It forgets on
a profile switch and when the feature is turned off. Quest state is also dropped after a minute away. Tests:
`WarpTest`.

| Where | What was wrong | Now |
| --- | --- | --- |
| Slayer tracker | After "SLAYER BOSS SLAIN" and a warp to Maddox, the claim line counted a second boss | Counted once |
| Slayer profit | The same claim charged the quest cost and counted the tier again; a warp mid-quest lost the learned cost | The open quest stays, the ended one stays ended |
| Average boss time | The quest clock restarted on every warp, so times were too short | Runs from the real quest start |
| "Boss soon" alert | Repeated after each warp, and shown at login for a quest already past the limit | The first reading is a baseline, so no alert for a state already there |
| "Boss spawned!" alert | Shown when you arrive and the boss is already up | Only if the quest was seen before the boss |
| "1 boss to LVL" alert, wrong area line | Repeated on every warp | Once per game session |
| Maddox reminders | Claim reminder on every hub visit; "No slayer quest" and the phone cooldown lost by warping | Claim reminder once, the other two run on |
| Vanquisher pity | Kills since the last save (up to 24) lost on every warp | All kept, also on a profile switch |
| Damage, cocoon and summon session counts | Zero on every island | Kept for the session |
| Area bosses, End Protector, dragons, Broodmother, armor stacks, rescue missions | The late profile line cleared what the tab list had shown; the tab does not repeat itself | Only another profile clears it |
| Area bosses | "Egg respawning!" on arrival fired `area_boss.killed` | No kill without a dragon seen |

### Checked, nothing to fix

- Already keep what they need: Blaze fire, Voidgloom glyphs, heads and laser, Kuudra supplies.
- Saved per profile, or only true on one server: Zealots, Ghosts, Bestiary, Ender Nodes, Matriarch, Crimson quests,
  NPCs and minibosses, Dojo, Kuudra keys and profit, Trevor, Tarantula, Revenant, Bloodfiend, daggers, slayer records.
- Skimmed only: Slayer cleanup and minibosses, boss and mob highlight, and Kuudra build, danger, fresh tools, health,
  poison, priority and spots. Their state belongs to one fight or server.

### Needs a live check or a decision

- **Order of tab list and profile line** after a warp: our recording is scrubbed and does not show it. Both work now.
- **"<set> full"** for armor stacks (off by default) can repeat if the first reading after a warp is already full.
- **Deployables:** the one-minute pause between reminders is lost by warping.
- **Slayer RNG meter:** a warp between kill and meter line loses that one learning sample.
