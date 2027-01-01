# Silent recording (`/sbu record silent`)

A silent recording (a capture) records what the server sends while you play, when each part of it arrives, what you did, and when the mod
showed something for it. From that we find where the mod waits longer than it has to. Asked for by Marc on 2026-12-29.

## For the player

1. Type **`/sbu record silent`** once. From then on every visit to SkyBlock is recorded, also after a restart, with
   **nothing on screen**: no checklist, no card, no chat line.
2. Play as usual. `/sbu record stop` ends it, `/sbu status` says whether it is on.

`/sbu capture on|off` is the same switch under its first name. `/sbu record start` is the other kind: it shows the checklist
of what we still miss ([recording.md](recording.md)).

**Everything stays on this PC**, in the game folder under `skyblockultimate/captures/`. Nothing is sent anywhere, and the
mod sends the server nothing extra for it. All captures together take at most 2 GB: the oldest go first.

## What is in a file

One file per 20 minutes or more, ending at a warp (`<time>.jsonl.gz`). It is a recording like `/sbu record` writes, so
`Recording.read` and `ReplayHarness` play it, with the PC's clock in `at` (milliseconds) and eleven more kinds of lines:

| Line | What |
| --- | --- |
| `menu_click` | the slot the player clicked |
| `command` | the first word of a command, and the place for `/warp`. Never what is said to somebody |
| `pose` | where the player stands and looks, up to 5 times a second, only when it changed |
| `shown` | a card of ours that came, changed its words or went, and every alert, with the feature it is from |
| `held` | what the player holds: slot, item, name and lore, when one of them changed (so also charges) |
| `item_try` | a drop, by key or in a menu, and every click, right click (`use`, `frame`) and menu close our item protection stopped. `sent` is false for a stopped one |
| `broke` | a block the player broke or mined |
| `people` | the 30 nearest other players the game has loaded: name, place, direction, item in hand. Twice a second, only when changed |
| `particles` | which particles the server sent within 6 blocks of the player in half a second, and how many packets of each. Dust has its color behind it (`minecraft:dust#ff0000`) |
| `dungeon_map` | the map in the hotbar during a run: colors (128 x 128 bytes, deflated, Base64; null when only the heads moved) and heads |
| `guide` | the line along the ground: which feature has it, where it ends, 0 steps while no way is drawn |

Mobs near the player and server ticks are captured all the time, not only while a feature asks for them. **Left out:** what
players write (party, guild, private and public chat, invites). Names still stand in the tab list, in `people`, in drops and
in name tags, so a raw capture never goes into the repository, an issue or a pull request.

## Reading captures (assistants)

On the PC that has them:

1. `python tools/capture/analyze.py` reads every capture it has not read yet and writes `captures/findings/<time>.md`
   and `.json`. `--all` reads all of them again, a file name reads that one (`/sbu record` files work too, by client ticks),
   `--places` puts every spawn place into the json. The file the game still writes to is left for next time.
2. Read the report:

   | Section | A finding is |
   | --- | --- |
   | 1. How often each source changes | a source with a beat: whatever waits for it is half a beat late on average |
   | 2. What tells it sooner | a chat line, click or menu that says the same seconds earlier. Read that first, keep the late source as the backup |
   | 3. How long the server takes | what no code of ours can make faster, so that nobody tries. Also how long a guide has no way to show |
   | 4. How long the mod takes | a card or alert that comes a steady second after its cause: a poll or a timer of ours |
   | 5. Where things pop up | spawn places per island, for data lists with their own counts |

3. A pattern in there is a hint, not a proof: look at a few cases in the capture before building on it. Rows from three
   cases can still be luck.
4. Write what holds into the log below, open one issue per thing to make faster (`node tools/todo.mjs new`), and copy no line
   that names a player. `tools/scrub_recording.py` makes a test fixture from an unpacked capture.

## Findings

| Date | From | Finding | What came of it |
| --- | --- | --- | --- |
| 2026-12-29 | 7 `/sbu record` files, 67 minutes, no mining island | The info sections of the tab list (Stats, Pet, Profile, Event, Minions) change in steps of 3 s: 184 of 197 gaps under 10 s. News there is 1.5 s old on average, 3 s at worst | Read chat or the menu first, the tab list as the backup |
| 2026-12-29 | same | The sidebar and the player names in the tab list change in steps of 1 s, the action bar 0.5 s | |
| 2026-12-29 | same | After a warp the island is known at once, the tab list knows the area after 0.45 s (slowest tenth 1.0 s) | |
| 2026-12-29 | same | A menu opens with its items in the same tick (1,228 menus) | Nothing to gain there |
| 2026-12-29 | same | Whether the claim menu names the next commission before the tab list: **open**, no recording holds a commission | Needs a capture of about 5 commissions |
| 2026-12-29 | `/sbu record` file of a solo F5 run, and game logs | Our drop protection and SkyBlock's own double tap ("You must double tap the drop button to drop this item!") ask in turn: four presses for one drop | Goes to the item protection rework |
| 2026-12-29 | same | Fresh dungeon drops carry a reforge and enchantments (25 of 25), so "upgraded" stopped every salvage | Same |
| 2026-12-29 | same | In a dungeon the tab list changes every second, not every 3 s as on the mining islands (Dwarven Mines: 3 s again) | The 3 s rule is for islands, not for runs |
| 2026-12-29 | same | Keys and doors in a run: chat says it 0.5 to 0.6 s before the sidebar and the tab list (4 of 4 each, 0.95 s at worst) | Read chat first there too |
| 2026-12-29 | same | Our Next card was empty for 224 s after the Blood door, because Blood mobs count only near the player; the room reading dropped out 27 times inside a room | Goes to the dungeon rework |
| 2026-12-29 | same | `/sbu record` holds no clicks, held items, other players' items or dungeon map | Added to the silent recording |
| 2026-12-30 | that F5 run, scrubbed, now a test fixture (`2026-12-29-f5-solo-mage.jsonl.gz`) | The Team card showed "1/1 alive" to a player alone. After the dungeon rework the Next card is empty for 81 s after the Blood door instead of 224 s | Team card fixed; `RealRunTest` plays the run on every build |
| 2026-12-30 | 3 silent captures, 47 minutes, Dwarven Mines, Glacite Tunnels and Mineshafts, 39 commissions claimed | The Commissions menu names the next commission 0.10 s after the click, the tab list 1.30 s later (3.0 s at worst). Our line follows the menu within 0.05 s. Chat never names it | `CommissionBoard` is right to read the menu first |
| 2026-12-30 | same | "Commission Complete" in chat comes 1.75 s before the tab list says DONE (2.9 s at worst); our notice 0.05 s after the chat | Nothing to gain |
| 2026-12-30 | same | Two of 39 finished commissions got no notice: Mineshaft Explorer is done on joining, 0.15 to 0.8 s before the first tab list there | The chat line alone is enough now |
| 2026-12-30 | same | The commission line blinked 14 times. 11 times the player ran or teleported through a stop and the line pointed back to it from 13 blocks away; twice in the air after a teleport; once with a new plan | A stop counts as left 10 blocks further out, and the last way stays for 2 s |
| 2026-12-30 | same | The line jumped to the gem veins and back 15 times under 2 s, mostly on reaching a stop | The line stays with the route at a stop |
| 2026-12-30 | same | No place was known for Glacite, so the route led nowhere for 15 and 30 s | One place added, from where Marc mined it |
| 2026-12-30 | same | Quick Craft asked for every one of 11 equal gem crafts | Goes to the item protection rework |
| 2026-12-30 | `CaptureFileTest` failed once on a busy PC (cause likely, not proven) | A new file had one try, and one failure ended the recording until the next start. At quit, the writer waited for the disk at the lowest priority | Four tries, never over an existing file, a failed clean-up ends nothing, normal priority while the game quits |
| 2026-12-30 | 7 silent captures, 175 minutes, alpha 44: 178 Revenant Horror V quests, Hub, Torrhus Canyon, Crimson Isle and more | 167 of 184 slayer minibosses were announced twice, the second time about 1.2 s later, when they died: the name tag stays about 16 ticks at 0 health after the body is gone, with an id of its own | A tag alone at 0 health is no new miniboss |
| 2026-12-30 | same | "Gummy Polar Bear" came 178 times, once per quest | Once per Slayer until the effect ran again |
| 2026-12-30 | same | 101 of 110 rare drop notices were Revenant Viscera and Foul Flesh | A cheap drop that came in the last 15 minutes too is no news |
| 2026-12-30 | same | Our boss time ran from the sidebar line to the kill message: 4.0 s for a fight of 1.4 s. The boss's tag is there 1.2 s after the sidebar line and at 0 health 1.4 s before the kill message | First sight to 0 health (PR 1673) |
| 2026-12-30 | same | The honeyhive line blinked 8 times, the line to the next tree 4 times: no way was known for a moment | The last way to the same place stays for about 2 s in all foraging guides |
| 2026-12-30 | same | The Fire card stood 35 s on the Crimson Isle with numbers made up for the HUD editor, without a pillar | Empty without a pillar; `MadeUpCardsTest` checks all cards on every island |
| 2026-12-30 | same | A pet change by Autopet is in chat 1.5 s before the tab list shows it (3.0 s at worst, 355 times) | Nothing to gain: `PetReader` already reads the chat line |
| 2026-12-30 | same | On the Crimson Isle no line led to the Town Board in the 51 s after "Fetch quest ready" | Goes to the Crimson Isle helper |
| 2026-12-31 | 3 silent captures, 122 minutes, alpha 48: Dark Monoliths in the Dwarven Mines, 162 Revenant Horror V quests | Yesterday's fixes hold: minibosses announced twice 8 of 183 (was 172 of 184), Gummy line 1 (was 178), rare drop notices 10 (was 110). No guide drew a line, so the blink fixes are still open | Nothing to do |
| 2026-12-31 | same | The 8 double minibosses: once the body is gone, its tag shows the old health for up to 4 ticks before 0 | A tag where that body just was is no new miniboss |
| 2026-12-31 | same | "Kills not counting" came 4 times and was wrong each time: the sidebar counts in jumps, up to 4 s late, and a goal that goes from 51 to 26 was not taken as progress | 6 s of patience, and a new goal counts |
| 2026-12-31 | same | The Dark Monolith card changed its place 213 times in 22 minutes, 50 times back to the one before within 10 s | One place stays until it is checked or another is less than half as far |
| 2026-12-31 | same | The activity card said "Combat 281.4M/h": one Scythe Blade (4.7M) in the first minute, times 60 | Coins until 10 minutes, then an hourly rate |
| 2026-12-31 | same | 45,600 coins left the purse for each quest, we counted 50,000: 4,400 too much, about 700k in that session | The 4% and 5% discounts are known now |
| 2026-12-31 | same, the `particles` lines | A Dominus swipe is drawn with `flame` alone; a Revenant spawn with `witch`, `enchant`, `entity_effect` and one `explosion_emitter`, a miniboss with `explosion` | Calm Crimson armor hides only flames now; Calm boss spawns already had them all |
| 2026-12-31 | same evening, 18:38 to 21:14 UTC, 451 quests | A buy order for 21.3M took the coins card from −3.2M/h to −8.9M/h; Marc read it as his slayer profit | What you buy no longer counts there, and it says "Purse/h" |
| 2026-12-31 | same | 453 Revenant Viscera crafted from the sacks (173, 173 and 107 at once) counted as drops, about 16.6M in "Combat … /h" | A craft with several ingredients is recognized in the sack message |
| 2026-12-31 | the rest of that evening, 19:24 to 21:17 UTC, 288 slayer quests | The activity card came back for 10 s every minute while the player stood still: its minutes counted as news | Only coins wake it |
| 2026-12-31 | same | The boss alert comes 48 ms after the sidebar says "Slay the boss!", 0.85 s before the chat line | Nothing to do |
| 2026-12-31 | same | The kill card waits for "SLAYER QUEST COMPLETE!", 0.95 s after "Boss slain!" in the sidebar | Left alone: quest times end at the chat line, and an earlier end would beat every old best by a second |
| 2027-01-01 | 3 silent captures, 25 minutes, alpha 52: menus | The purse card said "Purse/h 3.5M" for 50,000 coins after 50 s | An hourly rate after 10 minutes, as on the activity card |
| 2027-01-01 | 2026-12-31 played again through today's code | Purse gain +2.2M, the old card said −19.6M: the 21.3M order and the bank are left out. "Kills not counting" 0 times (was 3) | Yesterday's fixes hold |
| 2027-01-01 | every recording of Marc's since 2026-12-14, all 2,839 patterns run over them | 616 texts no test could prove are there. Five patterns missed their real line: SkyBlock level-up (heading and level are two messages), the second Mineshaft line, your Catacombs level in the tab list of a run, "You need a tool with", "Request join for Hub mini…" | Fixed. The list is `proven.tsv`, and the recording guide no longer asks for these |

## For developers

- `domain/fact/CaptureFile` writes on a thread of its own: the client thread only hands facts over. At most 20,000 wait.
  A crash costs the last 5 seconds.
- `platform/CaptureHost` decides when, and adds the lines of our own after the features had their tick.
- Tests: `CaptureFileTest`, `tools/capture/test`, and the section `capture` of the game test.
