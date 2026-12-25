# Sweep round two, 08: open items in combat and dungeons

The open items of reports 01 to 07, and a second look at the fixes of round one. Each test below failed on the old code
and passes now.

| Severity | Fault | Fix | Test |
| --- | --- | --- | --- |
| Medium | With the score card off nobody published the floor and the time of the run. The copilot never said "Enter the boss", and Discord status, key contexts and templates had no floor | `DungeonClock` publishes both once, for as long as the score card, the copilot or the map is on | `theFloorIsStillKnownToEverybody`, `theCopilotStillSaysToEnterTheBoss` |
| Medium | The skill part of the live score started at 100, so S and S+ were announced too early on a half cleared map. Skyblocker (`DungeonScore.java`) and Odin (`DungeonUtils.kt`) give it room by room | 20 + 80 x cleared rooms, 10 per puzzle. Blood and the boss room count as done, as they do there | `halfAClearedMapIsNoSRank`, `readsTheRunAndAlertsOnceAtSPlus` |
| Medium | One line with a mistake in the player tag list was deleted by the next command, edit or sighting, and the note with it | Lines that cannot be read are written back. A second line for a tagged player still goes | `aLineWithAMistakeSurvivesTheNextEdit` |
| Medium | New with round one's `TerminalVisit` (part of it older): a terminal can show for one tick while its items still arrive from the top (57 of the 1003 menus in our live recordings do). Such a half board could say "solved" (a rule of the player's ran, and the next reopen was a new visit) or "starts again", and Starts With forgot the glinting items already clicked | `TerminalVisit.filling`: without the last pane of the black frame a board gets its marks, but counts for nothing else. The frame is as in Odin's `TermSimGUI.kt` | `aHalfFilledScreenAnswersNothing`, `aHalfFilledScreenIsNeitherSolvedNorReset` |
| Low | When Hypixel named the profile after the inventory was read, the faction quests forgot the items held until the next change | The first name of a profile keeps what was read | `theItemsStayKnownWhenTheProfileIsNamedLate` |
| Low | In the same moment the Bestiary forgot its tab widget and asked the player to add it | The widget and the open menu are read again | `theWidgetStaysKnownWhenTheProfileIsNamedLate` |
| Low | Walking up to another player's cocoon halfway taught the timer a time that was too short, and that cocoon's own countdown was too long | The countdown starts from the stand's age. Only cocoons seen from the start teach | `aCocoonFoundHalfwayDoesNotTeachAShortTime` |
| Low | One finished pile in view, without the total, announced "Ballista built" | While the phase is known only the total or Elle's line ends the build | `oneFinishedPileInViewIsNotTheBallista` |

## Shown to be no fault

- **Ragnarock.** A cancelled cast uses the whole cooldown in SkyHanni too (`ItemAbilityCooldown.kt`).
- **Key lines.** Odin (`DoorHighlight.kt`) counts the named and the unnamed line as one key each, so only one of them comes
  per key. No second callout.
- **Two key holders.** Settled in round one: the opener's own key, else the unnamed one, else the oldest.

## Round one fixes, read again

All 27 fix commits in combat and dungeons since `2c857530a` were read line by line. One brought in a new fault: the terminal
visits (above). Looked at closely and found right:

- A slain boss (`SlayerWrong.finished`, `QuestGap`, `FightClock`): the next quest's start line or its first counted progress
  ends the state, also with Auto-Slayer and after a cancelled quest.
- `KuudraProfit.followReset`: claims made before the profile was named are saved in the same step, so none is taken for a reset.
- `KuudraPatterns.tier` gives 0 while unknown, and the overview ignores 0, so a short gap in the sidebar keeps the route.
- Spirit Leap keys: the named and the unnamed line of one key count once in either order.
- Terminal sounds already skipped half filled boards.

## Read without a fault

The other places that read `dungeon.floor`: splits, starred mobs and the clean end keep their own clock. `dungeons.roles` does
not publish the floor, because it also runs outside a dungeon. With only the roles on, the floor stays unknown.

## Not fixed

- Chest profit on Ironman keeps its own price source: a decision.
- Paul's perk borrowed by Jerry is known only while the Mayor panel is on.
- Other menu readers also see a half filled menu for one tick. Those read here correct themselves on the next tick. Only
  `dungeon.leap_menu_opened` can carry too low a `ready` count.
- Party Finder learns a class changed inside a dungeon at the next Catacombs Gate. No reference mod reads a line for it.
- An always glinting item stays green after another click on the same screen. Clicking it again clears it.

## Only live Hypixel can settle

| Question | Check |
| --- | --- |
| The live score against the server's | At half a cleared map compare the card with the number in brackets behind `Cleared: 50%`. No recording holds that line. |
| Dragon weight for places 1 to 3 (ours 300, 250, 200 from the wiki; SkyHanni 200, 175, 150, so the references do not settle it) | Compare the loot after a top three place with the card. |
| Arachne's bored line | Summon her, wait ten minutes, and see whether the cards clear. |
| Protector tab after it has risen | Record the widget during the fight. |
| Heavy Pearls and rescue tier resets | Look just before and after 00:00 UTC. |
| Ice Path exit (Skyblocker uses fixed places, ours the farthest opening) | Compare the line with the real exit. |
| Terminal that comes back within half a second | Compare Solve Order's seconds with Terminal times. |
| Order of the sacks line and the item | `/gfs spirit_leap 1` in a run: no chime. |
| Simon Says for somebody who only watches | Stand beside the player and read the card. |
