# Dungeons pattern re-audit (2026-12-21)

Scope: `features/dungeons/` (main and test), 294 files, every `TextPattern` and every game-text
read without one. Every `OBSERVED` label was re-checked against the named reference file, and
Odin (`sources/odin`) was added as a second reference wherever it reads the same text. Branch
`claude/audit2-dungeons`.

**One thing applies to every chat pattern.** `ChatDispatcher.dispatch` uses `matcher.matches()`,
so a chat pattern must cover the *whole* line. A real line with a tail the regex does not allow
(for example ` (NEW RECORD!)`) is silently dropped. Every chat pattern below was checked for this.

## Counts

| | Count |
|---|---|
| Patterns checked | about 150 (78 score, run, blood, splits, team and Croesus; 45 puzzles; 26 terminals, F7, Leap, mask savers and Kuudra) |
| OBSERVED confirmed as they were | about 100 |
| Fixed (regex or examples changed) | 26 |
| Relabelled (source corrected, or a partial claim made honest) | 12 |
| UNVERIFIED -> OBSERVED | 18 |
| New OBSERVED patterns | 3 (`chat.dungeon.weirdos.answer`, `chat.dungeon.weirdos.wrong`, Quiz Backwater Bayou) |
| Still UNVERIFIED | 21 (listed below) |
| Hidden game-text reads | 4 found; 1 fixed as a logic bug (Starts With glint); 3 left in place with reasons below |

## Fixes

| Key | What was wrong | Reference | What changed |
|---|---|---|---|
| `chat.dungeon.team_score` | Did not match the ` (NEW RECORD!)` tail. Chat matching uses the whole line, so a personal-best run was missed. | Odin ExtraStats.kt, Skyblocker DungeonManager.java | Optional `(NEW RECORD!)` added, plus an example |
| `tab.dungeon.ult_cooldown` | Read `Ult Cooldown:`, which is Skyblocker's display label. The real tab line is ` Ultimate: N/A`. | Skyblocker DungeonsTabPlaceholder.java (captured tab) | Reads `Ultimate:` (old label kept as fallback); value READY, N/A or seconds |
| `tab.dungeon.revive_stones` | Read `Revives:`, which is Skyblocker's display label. The real tab line is ` Revive Stones: 0`. | Skyblocker DungeonsTabPlaceholder.java | Reads `Revive Stones:` (old label kept as fallback) |
| `chat.dungeon.key_obtained` | Ranks with no trailing space, and a missing `!`, were not allowed | Odin DoorHighlight.kt | `\[..\] ?`, `Key!?` |
| `chat.dungeon.wither_door_open` | Same rank-spacing gap | Odin DoorHighlight.kt, Skyblocker DungeonManager.java | `\[..\] ?`, name limited to 1-16 characters |
| `tab.dungeon.deaths` | Example "Deaths: (2)" was made up | Odin DungeonListener.kt, Skyblocker placeholder | Example replaced with "Team Deaths: 2" |
| `tab.dungeon.puzzle`, `tab.dungeon.puzzle_status` | Example "Tic-Tac-Toe" was made up. The tab says "Tic Tac Toe" and "Higher Or Lower". | Odin DungeonEnums.kt, DungeonListener.kt | Examples replaced and extended |
| `sidebar.dungeon.floor` | Master Mode had no example | SkyHanni DungeonApi.kt, Odin | M7 example added |
| `chat.dungeon.puzzle_fail` | Blaze example "killed a Blaze in the wrong order" was made up | SkyHanni CrashOnTttFail.kt, Odin PuzzleSolvers.kt | Example removed; the regex is still generic |
| `chat.dungeon.puzzle_quiz_lost` | Example ending "ineptitude" was made up | Odin PuzzleSolvers.kt | Odin's line "...moment of misrememberance." |
| `chat.dungeon.party_bonus` | Odin's "Mimic Killed!" / "Bat Killed!" party lines had no examples | Odin Mimic.kt, Skyblocker MimicFilter.java | Examples added |
| `chat.dungeon.summary_secrets` | Labelled UNVERIFIED | Odin ExtraStats.kt | OBSERVED |
| `chat.dungeon.blood_summon` | Labelled OBSERVED, but only "Let's see how you can handle this." is in SkyHanni. "You'll do.", "Go, fight!" and the other summon lines are in no reference. | SkyHanni BloodTimer.kt | Label now names the one proven line; the rest are no reference |
| `mob.dungeon.miniboss`, `mob.dungeon.starred`, `mob.dungeon.fel` | Sources incomplete | Skyblocker, Odin Highlight.kt, SBO | Sources listed per name. Redstone Warrior and King Midas: no reference |
| `chat.dungeon.weirdos.answer` (new), `.wrong` (new), `.clue`, `.also` | Three Weirdos solved from made-up statements. 6 of the 12 real wrong lines did not parse. | Odin WeirdosSolver.kt, Skyblocker ThreeWeirdos.java | The 18 fixed server lines decide the puzzle before the logic solver runs |
| `tab.dungeon.weirdos`, `.tic`, `.quiz`, `.blaze_puzzle`, `.boulder_puzzle`, `.creeper_puzzle`, `.ice_fill_puzzle`, `.teleport_puzzle`, `.silverfish_puzzle` | Labelled UNVERIFIED | Odin DungeonEnums.kt, DungeonListener.kt | OBSERVED |
| `chat.dungeon.quiz.q_*` | "Spiders Den" (no apostrophe) not matched; the wrapped "who sells stained" line was taken for the Hub Fairy Souls question; Backwater Bayou missing; the year example was made up | Odin quiz-answers.json, Skyblocker Trivia.java | Fixed and added |
| `chat.dungeon.quiz.done`, `.failed` | "X answered the final question correctly!" not matched; no reference example for a failure | Odin QuizSolver.kt, PuzzleSolvers.kt | Alternative and examples added |
| `menu.croesus.page` | Only allowed up to 3 pages | Skyblocker CroesusHelper.java | Pages 1-9 |
| `mob.dungeon.livid`, `chat.dungeon.livid_found`, `.livid_intro`, `mob.dungeon.puzzle_blaze` | Example missing or wrong source path | SkyHanni DungeonLividFinder.kt, MobFinder.kt; Skyblocker DungeonBlaze.java | Fixed |
| `menu.dungeon.terminal_melody`, `chat.dungeon.leaped`, `chat.dungeon.kuudra_supplies_done` | Labelled UNVERIFIED | Odin TerminalTypes.kt, LeapMenu.kt, SplitsManager.kt | OBSERVED |
| `chat.saver.bonzo`, `.spirit`, `.phoenix`, `lore.saver.cooldown` | Examples were made up (Phoenix and Cooldown also UNVERIFIED) | Odin InvincibilityTimer.kt, SkyHanni HighlightBonzoMasks.kt | Reference strings only, for example "Your ⚚ Bonzo's Mask saved your life!" and "Cooldown: 360s" |
| Starts With "already clicked" check | Any item with a glint counted as clicked, so items that always glint (nether star, enchanted golden apple, experience bottle, books) were never highlighted | Odin StartsWithHandler.kt | `TerminalMenu.clicked` ignores items that glint natively |
| `chat.dungeon.f7.storm_defeated`, `menu.dungeon.terminal_prefix`, `menu.dungeon.leap_format`, Leap and teammate sources | The fallback line and the formatting strips looked referenced | Skyblocker, Odin | Labels made honest, second sources added |

A new test, `DungeonPatternTest.referenceSplitAndSummaryLines`, runs the full server lines from
Skyblocker DungeonSplitsWidget.java and Odin ExtraStats.kt through the split, team-score and secrets
patterns.

## Still UNVERIFIED (needs a playtest step)

| Key | Feature | How to verify in game |
|---|---|---|
| `chat.dungeon.blood_summon` (all lines except "handle this") | Blood camp summon count | Open the Blood door in any floor, record chat until the Watcher stops summoning |
| `chat.dungeon.blood_failed` | Blood camp | Wipe in the Blood room (or record a failed run) and capture the Watcher line |
| `chat.dungeon.mimic_hypixel` | Mimic bonus | Kill the Mimic on F6/F7 and check whether Hypixel sends any line. The references detect the Mimic by entity, and the party line is covered. |
| `mob.dungeon.mimic` | Mimic seen-dead | Same run: check what name, if any, our `MobDied` reports for the Mimic (a baby zombie with no armour) |
| `mob.dungeon.secret_bat` | Personal secrets | Kill a secret bat and check the mob name |
| `chat.dungeon.blessing_granted` | Blessings | Get a Wizard blessing (Wishing statue / Blessing of Wisdom) and record the line |
| `chat.dungeon.revived` | Teammates | Get revived, or revive someone, and record the line |
| `menu.croesus.expiry`, `menu.croesus.unit`, `menu.croesus.free` | Croesus | Open Croesus with unclaimed runs, hover a run and a free chest, record the lore |
| `tab.dungeon.ult_cooldown` values READY and seconds | Team card "Ult ready" | Watch the tab ` Ultimate:` line while the ultimate cools down |
| `chat.dungeon.blaze_loss` | Blaze | Kill a blaze out of order and capture the PUZZLE FAIL line |
| `chat.dungeon.livid_wrong`, "Oh my shadows!" in `livid_intro` | Livid | F5 boss: start, then hit a wrong Livid |
| `pet.dungeon.phoenix` | Mask savers | Summon a Phoenix pet and check the pet name we read |
| Gold Mine fairy-souls question | Quiz | Wait for that question in Quiz |
| `chat.dungeon.f7.necron_intro` | F7 tick timers | F7/M7: record chat when Necron's phase starts |
| `chat.dungeon.kuudra_stunned` | Kuudra splits (T3+) | Kuudra T3 or higher: record Elle's line when Kuudra is stunned |
| `menu.dungeon.terminal_prefix`, `menu.dungeon.leap_format` | Starts With, Leap | Open both menus and check the item names (these are formatting strips, not game text) |
| `mob.dungeon.miniboss` names Redstone Warrior, King Midas | Miniboss highlights | Meet either and check the name tag |

## Hidden game-text reads

- `StartsWith`: the glint check treated a glint as "clicked". Fixed (see above).
- `SpiritLeap` 132-133 and `Teammates` 118: split the death text on the first space and compare it
  to "You". Both read the groups of `chat.dungeon.death`, which is OBSERVED, so this is safe.
- `PuzzleStatus` 69: `event.name().contains("Puzzles")` picks the tab widget. Every reference names it
  "Puzzles: (n)". Left as is.
- `PuzzleNaming.failure`: keywords on the tail of a PUZZLE FAIL line. It only labels a line that
  `PuzzlePatterns` has already matched.

## Live risks unit tests can't catch

- Chat patterns must match the whole line. Any server tail we have not seen (a new "(NEW RECORD!)",
  a different full stop) silently drops the line.
- Mimic: the references find it by entity (a baby zombie with no armour, Skyblocker
  `isEntityMimic`, Odin Mimic.kt). We only have a name match, and our api does not expose
  baby/armour yet, so "Mimic seen" may never fire. The party-chat path still works.
- Blood camp summon counting relies on Watcher lines that no reference has; the count may stay at 0.
- Tab ult and revive lines exist only under your own name in the player list (Skyblocker
  placeholder), so other players' ult state is not available.
- Three Weirdos: the 18 fixed lines must match exactly. A curly apostrophe or different
  punctuation from Hypixel falls back to the old logic solver.
- `LividFinder.hasTag` reads `NameTag.text()` while `LividTags` reads `.plain()`. If `text()` keeps
  formatting codes, the tag check fails.
- Goldor start delay: Odin counts 64 ticks from Storm's death line, our default is 100 ticks. Left
  unchanged; decide after a recording.
- Kuudra: our Supplies split starts at "ARGH! All of the supplies fell into the lava!" (Skyblocker).
  Odin starts on Elle's earlier "I will go and fish up Kuudra!", so our times read a few seconds
  shorter. T5 Damage and Lair follow different lines than Odin.
- Colour terminal (`ColorBoard`): Odin skips black panes. We would count black filler as targets
  when the title asks for BLACK.
- Terminal titles are matched against `menu.title()` and assume no formatting codes, like Odin and
  Skyblocker.
- Croesus Kuudra chests cost a Kuudra Key, not coins; their profit shows "?" (Skyblocker prices
  the key).
- Island scope is fine: 32 features on `dungeon`, Kuudra on `kuudra` and `kuudras_hollow`, and Croesus checks
  `dungeon_hub`. All are Mod API mode names, and `Islands.id` maps them to themselves.

## Outside this area (for the lead)

- `domain` `ChatPatterns.java` (around line 151) registers the `WeirdoPatterns` clause patterns as OBSERVED
  "Skyblocker ThreeWeirdos.java", but Skyblocker has no such clauses. That domain entry should be
  relabelled UNVERIFIED. It was not changed here.
- `domain` `MobReader.NAME` filters only the exact "﴾ Livid 7M❤ ﴿" intro label; the two-space variant
  comes through as a mob.
