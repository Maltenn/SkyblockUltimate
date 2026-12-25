# Sweep 04-combat-d: combat classes S to Z

One cause was behind most faults: what stays on screen after a slayer boss dies. The sidebar can still say
`Slay the boss!` for a moment, and then says `Boss slain!` until the reward is claimed (SkyHanni SlayerApi.kt, state SLAIN).
Several readers took these lines for a running or a new quest. Each test below failed on the old code.

| Fault | Fix | Test |
| --- | --- | --- |
| Slayer tracker (medium): a sidebar change right after the kill, such as the purse, gave "Boss spawned!" with its sound and rule a second time | The boss counts as up until the sidebar says something else | `WarpTest.aLateSidebarAfterTheKillIsNoSecondBoss` |
| Fight times (medium): the old boss line or the falling body started a new fight after the kill. It ran until the claim and could be saved as a "clean" time, even a best one | The dead body is left out for five seconds, the old line until it changes | `FightClockTest.theDeadBossStartsNoNewFight` |
| Maddox reminder (medium): `Boss slain!` counted as a new quest, so "No slayer quest" never came after a kill without Auto-Slayer. It came four seconds after the claim instead | Only counted progress is a new quest. The claim of the same boss does not remind again | `WarpTest.theQuestReminderComesWhileTheBossWaitsToBeClaimed` |
| Wrong quest (medium): with a slain Voidgloom, the way to Maddox in the Hub showed "Quest mobs in The End" and fired the wrong-area rule | A slain boss is no running quest | `WarpTest.aSlainBossHasNoWrongArea` |
| Wrong quest (medium): killing on without a new quest gave no "No slayer quest" while the boss waited to be claimed | Same fix | `SlayerWrongTest.killsAfterAnUnclaimedBossHaveNoQuest` |
| Slayer profit (low): during a quest `RARE DROP! You dug out a Griffin Feather!` and `RARE DROP! You dropped 48x Enchanted Melon Slice!` (SkyHanni DianaProfitTracker.kt, CropFeverTracker.kt) became the last slayer drop, and the session profit got a `~` | The two sentences are no mob drops | `SlayerProfitTest.diggingAndFarmingAreNoSlayerDrops` |

## Read without a fault

- Slayer: spawn estimate, XP per kill, RNG meter, levels and their menus, rewards book, minibosses, cleanup, loot table.
- Voidgloom glyphs, heads and laser; Tarantula; Superior Dragon; Vanquisher and its sharing; Zealots; special mobs.
- Summons and souls, Shurikens, Sacrifice, armor stacks, Trevor, Kuudra supplies and safe spots, damage splashes, mob types, target picker.
- Dojo guides (Swiftness, Stamina, Tenacity) and the small helpers.

## Seen, not changed

- The quest is read from the sidebar only. SkyHanni falls back to the Slayer widget in the tab list (listed on 2026-12-21).
- Other `RARE DROP!` lines during a quest, for example ghosts, still count as slayer income. The line does not say where a drop is from.
- Small purse gains on any island count as mob coins during a quest. This is documented as an estimate.

## Only live Hypixel can settle

- **After a kill:** without Auto-Slayer, record the kill, ten seconds of waiting and the claim. Check how long `Slay the boss!`
  stays, that `Boss slain!` follows, and that the reminder comes once.
- **Fight times:** kill two bosses in a row with Auto-Slayer. The second fight must start at its own spawn.
