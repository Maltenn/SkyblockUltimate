# What was already so when the player came (2026-12-30)

Question for every feature: it reacts to a change. What does the player see when the thing was already so on arrival, after a warp
or a rejoin, or when the feature was turned on later? Read by hand: about 100 features that listen to blocks, chat, titles, sounds,
particles, menus, the sidebar, the tab list or a value of another feature. A script listed every `observe` without a `get`.

## Fixed

| What the player saw | Where | Proof |
| --- | --- | --- |
| "The narrator is on, but muted" was never said. The options are read from the title screen on, the feature starts on Hypixel and only heard changes. | `NarratorCheck.java` | `SkyblockUltimateClient` sets the value every 200 ticks, also before joining; `Values.observe` does not call with the present value. Test: value set before joining |
| "Your PC clock is … slow" was not said when the first downloads had answered before joining | `ClockCheck.java` | The same. Whether three answers are there that early depends on the downloads |
| Back in a dungeon with a key in hand, doors were amber ("Need key"), and the Next card did not say "Open the Wither door". The same for a key taken out of hearing. | `DoorKeys.java`, `SpeedrunRoles.java`, `KeyLedger.java`, new pattern `sidebar.dungeon.keys` | Recording `2026-12-29-f5-solo-mage`: `Keys: ■ ✗ ■ 1x` after each Wither Key, `■ ✓ ■` with the Blood Key, back to `0x` and `✗` after the door. SkyHanni 9.8.0 reads the same line. Reported on 2026-12-24 (r5-dun2.md), not fixed until now |
| Game closed or crashed in a run, then back: "Milestone 0: no chest yet" at the boss with ❺ done, and "Milestone 0" on the dungeon card in the fight | `ClassMilestone.java`, `MilestoneBook.java` | Same recording: `Your Milestone: ☠⓿`, then `☠❷` to `☠❾`, 5 to 19 ticks after each chat line |
| Fishing share key turned on while in no party: the hint did not say "not in a party" | `FishShare.java` | The answer about the party comes once per server; the feature waited for a new one |

The sidebar and the tab list come up to two seconds after chat. So the key line counts only when it changed, and the tab list can only
raise the milestone. Neither says anything by itself.

## Looked at and fine

- **Dungeons:** Water Board, Creeper Beams, Simon Says, devices, Goldor tasks, M7 dragons, boss phase, Blood room, tick timers, Teleport Maze,
  Three Weirdos, Quiz, Boulder, Ice Fill, Tic-Tac-Toe, relics, crypts, masks, next run, Dungeonbreaker, leap count (the phase comes with the
  next sidebar), puzzle list.
- **Slayer, Crimson Isle, Kuudra:** End Stone Protector, Dojo, Kuudra danger, Voidgloom glyphs, Ender Nodes, Superior Dragon, dragon profit, area bosses,
  Arachne, minibosses, Ashfang, Magma Boss, Matriarch, Blaze daggers, Broodmother, Bloodfiend, rescue, Trevor, slayer tracker, Cells Alignment.
- **Rift, Hub, Diana:** Living Metal and its snake, Agaricus, Berberis, Timite, hearts, dance, Gecko, Bacte, Kloon, vermin, burgers, races,
  rare Diana mobs, Hoppity eggs, Shiny Pigs, Sphinx.
- **Mining, Garden, fishing, foraging:** mining events, goblins, kings and cult, Hollows pass, Mineshafts, pickaxe ability, Metal Detector, treasure
  chests, Flowstate, Puzzler, Scatha; Crop Fever, sprays, visitors, visitor stock, cape, composter, plot borders, mouse lock; Golden Fish, trophy
  spots, geysers, hotspots; plants, tree timers, Safari, capsules, lottery, honeyhives, critters, floor drops.
- **Everyday, items:** Time Tower, Winter, Carnival perks, Hidden Jerry, Superpairs, Bazaar fill, sprint key.
- The inventory and the first sidebar and tab list come again after a warp, so a feature that waits for them is fine.

## Still open

Some of these were fixed the same day: [r2-left](r2-left.md).

- **Kuudra after a disconnect.** The phase starts at "arrival" again until Elle speaks or a supply is seen, so the build card stays away in the middle
  of a build. The tag `Building Progress 45%` could tell, but `KuudraBuildTest.wholeRun` wants tags ignored before Elle's line, and no recording
  shows which tags hang there before the build. Needs a recorded Kuudra run.
- **Kuudra overview** turned on in the middle of a run stays empty until the next phase.
- **F4 Spirit Bear** after a rejoin says "3+ kills" from the next kill on. The lamps could be read at once; rare, and what it says is true.
- **F6 Terracottas** need the greeting of the boss: nothing after a rejoin in that phase.
- **Mimic, Prince and Trinity** are remembered through a disconnect, not when the game was closed. No line that names them was found in the recorded sidebar or tab list.

Not read for this question, or only by the script: Great Spook, Cakes, active effects, chat channel, Dark Auction, Barn fishing timer, wormholes, creature
routes, Slugfish timer, the Diana burrow guesses, contest calendar, Beacon tuner. Read only in part (how it starts, not every later step): most menu helpers, Safari,
capsules, critters, puzzles. Nothing here was played live.
