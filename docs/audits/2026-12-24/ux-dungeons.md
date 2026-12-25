# Dungeons: easy to use (#1375)

Read: every feature in `features/dungeons`, its settings words, cards, messages, world labels and commands.
Checked by the area's tests and `SettingsWordsTest`. Not looked at in the running game.

## What was confusing, and what changed

**Internal states on cards.** The puzzle cards printed what the solver calls its states.

| Where | Before | After |
| --- | --- | --- |
| Boulder, Silverfish, Creeper Beams, Ice Fill, Teleport Maze | `plan`, `tentative (greedy)`, `no route`, `by facing ?` | Way found, Not sure, Stuck, Sure |
| Quiz card | the question's internal name | the subject, such as "Fairy Souls" |
| Livid finder | Tags only, Unsure (2), No signal | By name only, "Not sure, 2 possible", Color not seen |
| F7 boss timers | the name of the clock used | "Counted in server ticks", "By your own clock, lag not counted" |

**Short forms and lone question marks.**

| Where | Before | After |
| --- | --- | --- |
| Goldor tasks | `2T 0L 1D` | 2 terminals · 1 device |
| Extra score | `Prince +1` | Prince killed · +1 score |
| Score card | `Mimic ?` | Mimic probably ✓ |
| Blaze puzzle | `Multi-arrow bow: can fail Blaze` | Use a bow with one arrow |
| Chest profit | `?`, `no market`, `1.2M min` | no price, not sold, at least 1.2M |
| Teleport Maze and Silverfish marks | `go ?`, `?`, `hit ?` | Go?, Maybe, Hit from this side |

**Names.** About 22 cards had another name in the HUD editor than in the settings ("Breaker", "Invincibility",
"Dragons"). Both now say the same. Four features have plainer names: Dungeon score, Dungeon splits, Dungeon
records, and Mimic, Prince and Bat.

**Settings.** Units after a comma, true descriptions, more search words, 20 new search queries. The description of
the Kuudra splits summary promised all times in chat; it is one small line with the total, and now says so.

**Commands.** `/sbu practice`, `/sbu role` and `/sbu room` answer a wrong or missing word with what to type.
Copying a room with no marks now says so instead of putting an empty code on the clipboard.

## Left as it is

- **H, R, L, C on the F3 Guardians card.** Longer names make the card too wide for its place. The setting explains them.
- **Two features for the Dungeonbreaker's slot number.** `dungeons.breaker.slot` and `dungeons.breaker_slots` control the
  same number and both must be on. Merging them could change what a player saved, so only the descriptions say it now.
- **Room marks, secrets and roles**: small text changes only, because that code is being changed elsewhere.
- **"S2 Terminal 3"** for tasks in another section: short, and the section number is also in the game's own text.
- The values for a player's own widgets and rules (`dungeon.teleport_state` and others) keep their old words: saved rules use them.

## Needs a choice from Marc

- **Distance:** cards say "14 m", settings say "blocks", in the whole mod (about 146 places outside dungeons). Pick one.
- **Dungeonbreaker slot number:** one feature or two?

## Wanted in shared files

- `sbu_shared`: `setting_word.range` "Distance in blocks" to "Distance, blocks", and `setting_word.radius`
  "Radius in blocks" to "Radius, blocks".
- `SbuClientGameTest`, about line 5120: a check message still says "Live score". It looks up by id, so it still works.

## Second reader (round two)

143 setting words and every changed card, alert and answer read again against the code. Corrected:

- Quiz card: "Which is not from end dragon" is now "Not an End dragon", and "Not in the Spider's Den".
- F7 boss timers: "By your own clock, without lag" said the opposite of what is meant: "lag not counted".
- The Dungeonbreaker card keeps "Charges 17/20": the tool's name made it wider and pushed four other cards at GUI scale 4
  (`RoomLayoutTest`). It shows only while the tool is in your hand.
- Ice Fill could put three reasons in one card line, up to 58 letters. It gives one, what to do first, in 45 at most.
- Ice Fill and Creeper Beams still drew a lone `?` where Boulder and Ice Path now say "Not sure": all four say it.
- The score card said "Mimic likely" and the message "Mimic probably killed": both say probably.
- The Blaze chat line's "(best guess)" had no test: it has one. `docs/dungeons.md` still described the `?` marks.

Read and left: Simon Says lost "Repaired" and the `~` before the stage while the mod polls; neither told a player what to do.
No Hypixel text, published value or trigger changed. No test was weakened: every changed check still compares whole lines.
