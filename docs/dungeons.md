# Dungeons (milestone 5)

Module `features/dungeons`. Run features activate in mode `dungeon`. Croesus runs across SkyBlock. Roadmap
area 10. Game knowledge: [game/dungeons.md](game/dungeons.md).

## Catacombs RNG meter

On a floor's drop list, [RNG meter drop choice](prices.md#rng-meter-drop-choice) compares
S+ runs and coins after fees. It works independently of the floor labels and tints.

`dungeons.rng_meter` labels each RNG Meter icon with its floor. A soft red tint means the lore
explicitly says no drop is selected. Gold marks the selected reward. A percentage compares
Dungeon Score with the goal, capped at 100%. The menu works anywhere on SkyBlock.

The last reading belongs to this profile and the exact floor printed in the menu. F1 never
supplies a reading for M1. In the Dungeon Hub a Catacombs queue with a floor or an entry message
can prompt you to choose a drop. The run start is a second opportunity. The line appears once
per profile and floor per session, even across warps. Unknown selections stay quiet.

After Team Score, reopen the meter in the dungeon. A new reading crossing the same goal for
the same drop gives one short line. Team Score alone proves no meter gain. An already full
meter stays quiet. The optional Dungeon Hub playtest checks the menu titles and score wording.

## Dungeon copilot (`dungeons.copilot`)

Shows one action at a time, as a waypoint. SAFE, enabled by default in `dungeon`.
It hides when there is no action. It never sends, clicks, scans the world or reveals hidden locations.

`dungeons.copilot.style` says how it looks:

- **Waypoint** (default). At the top center a slim **ladder**: the step before (only when it is proven done: a key that
  merely went out of sight is not), the step now with its distance, and the one that follows if that is certain. At the place
  a mark with the step and its distance, unless the owner already marks it (doors, Goldor tasks, the relic). **Under the crosshair**, 15 px
  below it, the words of a new step for five seconds; after that only an arrow and the distance, and only while the place is
  more than 38 degrees to the side. With the place in view or unknown there is nothing.
- **Role strip**: your role, the step, arrow and distance in one bar at the top. **Arrow block**: an arrow in a block with the
  step and your role beside it. **Card**: the plain Next card. These three mark nothing and leave the middle of the screen alone.

A place is known only for: a door you saw or that is on the map in your hand, the first door on the way of your
[role](#speedrun-roles-dungeonsroles), an open puzzle or Fairy room on that map, a Goldor task whose tag stands open, the altar of the relic you
carry. Never a key (it can lie behind a wall) and never a secret. Marks from the held map show through walls. It draws no line of its own: the
line is the one of the door or the role. Any other step has words alone.

An own distance appears in the values too, for the matching known door or a live Goldor task. An absent action clears the
card and values immediately. A change must last 400 ms. A lower priority cannot
displace a still-valid step during its first two seconds. Changing a distance or count
updates the line silently. A returning step after an island switch also stays silent.

### What wins

Read down the table within the current stage. No waiting messages. The teammate roster
identifies self for exact ready-name matching. While you are dead the card only says [how to come back](#while-you-are-dead).
The team death count alone cannot identify a ghost.

| Stage | Rules in order | When shown |
| --- | --- | --- |
| Lobby | `ready_up`, `your_role` | Countdown until your own ready line, then your [role](#speedrun-roles-dungeonsroles) until the start |
| Clearing | `pick_up_key`, `role_leap`, `role_door`, `open_blood_door`, `open_wither_door` | Follow the key guide. With a role, doors are only for those who rush. Pickup is generic because the guide omits the stand kind. |
| Clearing | `kill_blood` | Spawned Blood with enemies left. With a role, once your own job is done; without, for the Mage |
| Clearing | `role_rush`, `role_camp`, `camp_wait`, `role_clear`, `role_secrets`, `role_blood` | What your role asks for now |
| Clearing | `solve_puzzle` | First open puzzle that has a name, and the count of others. Nothing while all are still `???` |
| After Blood | `find_secrets`, `kill_crypts`, `kill_mimic` | Below target, suggest the secrets for full exploration points, then crypts up to five, then an open Mimic on F6/F7/M6/M7 |
| After Blood | `enter_boss` | Known floor other than Entrance, no higher action. Entrance also skips score preparation. |
| Clearing | `find_key` | A locked door needs a key |
| Boss | `your_terminal`, `f7_terminal`, `m7_dragon`, `relic`, `livid`, `boss_job` | Your own open terminal first, your class's job last. Live task kind and distance or `Gate opening` after tasks, then priority dragon, carried relic or Livid colour |
| Boss | `boss_step` | Everything else in the fight, by [phase](#boss-phases-dungeonsboss_guide) |
| Any | `class_ability` | Your ultimate is ready and fits now. Goes before all of the above, for six seconds |
| Done | `open_chest` | Best known chest and nonzero profit |

### While you are dead

One line: the best way back that is open now. The first that fits wins. It goes when you are back, at the end of the run
(Team Score included, for a lost one) and with a warp.

| Step | Line | When |
| --- | --- | --- |
| `back_stone` | Your Revive Stone brings you back | The tab list shows one of yours. It is used by itself. |
| `back_fairy` | Fairy room: kill a fairy to come back | Clearing, with the Fairy room opened on the map. From Floor IV on not after four fairies died, as they stop coming back there |
| `back_healer` | Use Revive when it is ready | You are the Healer and a teammate lives |
| `back_wait` | You come back by yourself | Clearing Entrance, F1, F2, M1 or M2. No seconds: the wiki pages disagree about them |
| `back_ask` | Ask Alex for a Revive Stone | The tab list shows one of a living teammate. Not between Blood and the boss, which is free |
| `back_boss` | You come back when the boss starts | Clearing, a teammate lives |

In the boss with no stone in the party it stays silent. Left out: the Wandering Soul in the Blood room and the two fairies in the
F4 arena, because no source says clearly what a ghost can do there.
Sources: the fairy way is in SkyHanni's chat filter (`Yve the Fairy: You killed me! I'll revive you ...`), on the Fairy and Ghosts pages of both
wikis and in our [guide](game/guides/dungeon-runs.md#death-and-coming-back). Floors and the Healer come from the Minecraft Wiki. None is
played live. Fairies are counted from chat (`chat.dungeon.fairy_killed`) and the count survives a rejoin; it misses those that die out of your hearing.

### Sources and controls

Inputs under `dungeon.` are `stage`, `seconds`, `floor`, `blood_done`, `key_step`,
`wither_keys`, `blood_key`, `nearest_door`, `nearest_door_distance`, `blood_phase`,
`blood_left`, `puzzles_open`, `puzzles_open_names`, `score`, `rank`, `secrets_needed`,
`crypts`, `mimic`, `prince_killed`, `team_my_class`, `team_dead`, `map_roster`,
`p3_state`, `p3_nearest`, `p3_nearest_name`, `p3_nearest_distance`, `p3_gate`, `dragon_priority`,
`relic_current`, `livid_color`, `chest_best` and `chest_best_profit`. The snapshot also
includes optional `map_unopened`, `map_blood_open`, `map_room` and `map_room_state`.
Routes by role come from the feature below. No per-secret hints yet.

Under `chat.dungeon.`, `countdown` and `ready` track readiness. Reused cues
`start`, `wither_door_open`, `key_picked_up`, `key_obtained`, `blood_open`,
`blood_spawned`, `blood_done`, `boss_entry` and `run_end` supply phase evidence.
Owner values take precedence. Missing door data never creates a key instruction.

Under `dungeons.copilot.`, `style` is `waypoint`, `role_strip`, `arrow_block` or `card`; `hud`, `ready_up`, `keys_and_doors`, `puzzles`, `score_check`,
`boss`, `chests` and `distances` default on. `target_score` defaults to 300 (250–317).
`blood_everyone` and `alert` default off. Alert plays a single ping on a new step.
The trigger `dungeons.copilot_step` carries `step`, `text`, `previous`.
Read `dungeon.copilot_step`, `dungeon.copilot_text` and `dungeons.copilot_card`.

**Not verified yet.** No live dungeon run in the dev recordings. Check the exact
countdown and ready wording and rank prefixes in the Dungeon copilot playtest.

## Speedrun roles (`dungeons.roles`)

Pick your job in the run and be led to the next room for it (#1363). SAFE, on by default in `dungeon`. The words are on
the **Next** card above, a ◆ marks the room on the [dungeon map](#dungeon-map-dungeonsmap-954), and a line goes
through the doors to it. Where the roles come from: [research](research/dungeon-speedrun-roles.md).

| Role (`/sbu role <word>`) | What it leads to |
| --- | --- |
| `auto` | By class, floor and party, see below |
| `camp` | The room at the next locked door until it is clear, the door, up to 10 s of secrets in the room before Blood, then Blood |
| `rush` | The same up to Blood, then a branch |
| `door` | The next Wither door, wait there and open it, then a branch |
| `big` | The biggest branch, to its end, then its secrets backwards, then the next free branch |
| `small` | Secrets in the first room, then the same from the smallest branch |
| `near` | The nearest free branch, then as above |

**By class:** on F7 and in Master Mode the Mage gets `camp`, the Archer `rush`, the Healer `door`, the Berserk `big`, the
Tank `small`. Without a Mage the Archer holds Blood, then the Berserk. Below F7 one player rushes: Berserk up to F3, Mage from F4.
A second player of a class gets `near`. Alone you rush. Everybody with the mod sees the same team, so the roles fit together.

**How the route is found** (`RolePlanner`): only from the held map, which the game shows to everyone. The way to Blood is
the main path. What hangs off it is a branch. Locked doors are not walked through, and a room nobody opened is called "next room", never named.

Every room is weighed as **points per second**: what clearing it or its secrets still bring, against the time it takes and the
way there. So a room next door comes before a larger one far away, and what lies on the way is taken along.

- **Your team counts.** A room with a teammate in it is theirs. Whoever only runs through does not take yours away. Teammates who
  are done are expected at the open room nearest to them, so you are sent to another one; the names break a tie, so two
  players with the mod are never sent to the same room. After 90 seconds in an open room (45 in a cleared one) a teammate no longer holds it.
- **Everything taken** and Blood done: "Help in ..." the nearest open room that two can clear.
- **Secrets** only while they still raise the score, with their number where the map or the room list knows it ("3 secrets in Altar").
  A cleared room is given up when you leave it for 8 seconds although its secrets were asked for, or after a minute in it without a find.
- **Blood:** once the Watcher is done and mobs are left, the player who rushes goes back ("Kill the mobs in Blood"). At the target score everybody goes there.
  With `dungeons.copilot.score_check` off, the way is the boss once Blood is done.
- **Alone** you take the secrets a room is known to hold before the next door. A Quiz comes first.

The weights were tried out on 100 made-up dungeons (`TeamSim`, `TeamSimTest`): seconds until every room is clear and every secret found, before and after.

| Who follows the advice | Before | Now |
| --- | ---: | ---: |
| All five | 612 | 239 |
| Two of five | 317 | 254 |
| One of five | 325 | 280 |
| Nobody | 366 | 366 |
| One alone | 1112 | 926 |

These are made-up rooms and walking times: they compare rules with each other and say nothing about a real run.

The line shows only while the map and the ground agree on your room, and the line of
[door keys](#doors-and-keys-dungeonsdoor_keys-372) rests meanwhile. A line you asked for by name (`/sbu line`, `/sbu area`) goes before it. Without the dungeon map the Next card works as before.

**Floor VII and M7** (`boss_jobs`): one line for your class in Maxor and Storm, your own terminal, lever or device while
it is open ("Yours: Terminal 5 · 14 m"), and your relic. Where no source names a job, nothing shows.

**Maxor's Energy Crystals.** Four seconds after you picked one up, the line says "Place your crystal", for whoever has it, until it
is placed. After Maxor's first time in the laser the Archer and the Berserk read "Left crystal again" and "Right crystal
again", after the second nothing. The trigger `dungeon.crystal_placed` says how many seconds you carried it. When two
crystals are on the way and one is placed, only the item leaving your hotbar proves that it was yours. Without that proof the
reminder stops. That a crystal is active comes as a subtitle, the rest from chat. All texts come from one mod (NoammAddons,
ideas and texts only) and are not in our recordings: if they are wrong, nothing shows. Its countdown to the next crystals (34 ticks) was left out, because it is
older than patch 0.27.2 for all we know.

`/sbu role` works on every island, so a party can settle it before the run.

Settings under `dungeons.roles.`: `role`, `line`, `map_mark`, `boss_jobs`. Value: `dungeon.role`.

**Not verified yet.** One recorded run, alone on F5 (2026-12-29): it showed the Next card empty for minutes, advice to find 28 more
secrets and a call to kill Blood from 128 blocks away, all changed since. No run in a party has been recorded. Open questions for Lucas: #1365. Playtest step "Speedrun role".

## Boss phases (`dungeons.boss_guide`)

One line on the **Next** card for each phase of F1 to F4, F6 and the end of F7, normal and Master Mode, with a second line
that says how or why. SAFE, on by default in `dungeon`. It has no card of its own. The lines, times, sources and what is
unsure: [dungeon-boss-phases.md](research/dungeon-boss-phases.md).

- A phase begins and ends with the boss's own chat lines. Where the time is known, the card first counts down until the
  boss can be hit ("Bonzo within 9s": the times are those of the long talks, and since patch 0.27.2 a party that has cleared the
  floor waits less). Between two phases nothing shows.
- F3 follows the [Guardians](#guardians-dungeonsguardians-770) readings: lower all four, hit the one that is behind, kill all, or finish the
  others before the first is back. F4 follows the [Spirit Bear](#spirit-bear): animals left, the bear, then shoot with the bow in your hand.
- Livid, the F7 phases up to the core and the dragons keep their own steps, which go first.
- **Your class's part** shows where a source names it: M4, M6, a Tank at Sadan's hole and the Mage at Necron.
- **Your ultimate** is named once each time the game says it is ready: Wish when a teammate is at 25% or two are low, Castle
  of Stone when a teammate is low in the boss, the other three once a boss can be hit. Nothing tells us that it was used, so
  the hint does not repeat, and the first one of a run needs a ready line. At Necron it waits until he has dropped.

A rejoin goes on in the same phase. Settings under `dungeons.boss_guide.`: `phases`, `countdown`, `class_jobs`, `ultimate`, all on.
The switch `dungeons.copilot.boss` turns off the boss lines of the Next card altogether.

**Not verified yet.** No live run. The times come from SkyHanni and the wiki, the Wish line is a guess. Playtest step "Boss phases".

## Clean dungeon view (`dungeons.cleanup`)

In Catacombs mode (`dungeon`), this SAFE feature hides decorations and pickup markers by default.
Walking through drops still collects them. Nothing is removed from the world, clicked or sent.
It has no card, chat output, alert or trigger. Leaving for the Dungeon Hub clears the limits.

Settings under `dungeons.cleanup.` take effect on the next five-tick plan. All default on except
`clean_end` and `boss_splashes`, because players may still want boss-room cues.

| Switch | Effect |
| --- | --- |
| `enabled` | Turn the whole feature on or off |
| `props` | Hide Superboom TNT, Blessings, Revive Stones, Premium Flesh and Journal Entries |
| `skulls` | Hide worn Skeleton Skulls at the same position in two consecutive samples |
| `healer` | Hide Healer orbs and the fairy |
| `soulweaver`, `tentacle` | Hide the corresponding worn heads |
| `archer`, `explosions` | Hide dropped bone meal and suppress explosion particles and emitters independently |
| `clean_end` | From the first defeat cue, suppress lightning, sky flashes and particles and hide the ending scene except you, unnamed chest stands and selected keeps |
| `end_players`, `keep_guardians` | Keep teammates and F3/M3 Guardians visible without sneaking |
| `end_music` | During clean end, mute note blocks until Team Score or a transfer |
| `end_sounds` | During clean end, mute explosions, lightning, wither spawn and death, dragon death and fireworks until Team Score or a transfer |
| `boss_splashes` | Hide floating damage numbers from boss entry until reset. The stands stay in the world so combat hits, DPS and values keep updating |

Cleanup listens for Bonzo admitting weakness (F1/M1), Scarf’s “Whatever...” (F2/M2),
the Professor’s last Guardian boast (F3/M3), the correct Livid reveal (F5/M5),
Sadan’s “THIS IS IMPOSSIBLE” (F6/M6) and Necron’s “All this, for nothing...” (F7 only).
On M7 that starts the Wither King phase. The run summary’s defeat line covers missed cues,
unknown floors, Entrance, F4/M4 and M7. It never restarts the mute. No health reader is needed.
Rules can read `dungeons.boss_defeated` from either cue until reset, even with clean end off.

Unlike SkyHanni's formatted checks, keyed plain tags survive colour changes. A matching label
also hides the closest unnamed head horizontally within half a block and up to 2.5 blocks below.
Only Soulweaver, Tentacle and fairy detection needs texture hashes. Skyblocker covers Soulweaver
and SBO has no equivalent. Odin removes entities. Our render hook leaves pickups and other readers intact.

The shared mob reader runs for labels and skulls only when the entity hook works. TextMemo reuses
tag matches. Skull history holds up to 4,096 positions per sample. The frame path checks one flag
when off and reuses primitive verdicts by id when on. Each verdict and count cache holds 4,096 ids.
Missing hooks leave vanilla drawing in place. Check counts and health in `/sbu status` or
`/sbu diagnostics`. Rules can read `dungeons.cleanup_active`, `dungeons.cleanup_hidden` (props and splashes since
startup), `dungeons.cleanup_end` and `dungeons.cleanup_available` (entity hook).

### Not verified yet

Record orb tails, tag offsets, current textures, the `JOURNAL_ENTRY` and `REVIVE_STONE` ids and
the delay from each death line to the summary and chests. Record one F1–F3 kill and one F6 or F7
kill with `/sbu record`, plus F4 and M7 for missing lines. Check whether “Whatever...” marks Scarf’s
death, how many Os Sadan uses, whether splash names arrive before the first frame and which
sound ids play after a kill. In the cleanup playtest step turn on
`dungeons.cleanup.clean_end` and `dungeons.cleanup.boss_splashes` manually. Check pickups, teammates, Guardians, chests and music.

### Not in this run

Particles near hidden props, Livid or Blood mob clutter, mage beam
and Kuudra.

## Disconnecting and rejoining a run

A disconnect restarts every feature. State that must last for the run (score alerts, bonus events, splits,
class milestone, room names, your secrets) goes in `KeptRun`, synced after each sidebar. It recognises the run by server id,
floor and a run clock within 30 seconds. What the tab list already shows at the first reading, such as a ghost
or a solved puzzle, is a baseline and fires nothing. Not kept: see
[the audit](audits/2026-12-22/new-dungeons-world.md).

## Client cost, 2026-12-21

The [dungeon measurements](own-cost.md#dungeon-results) cover a synthetic F7 run because the
live benchmark does not exercise a dungeon run. Keep these boundaries when changing readers.

- Each run clock owns its floor and time matchers. It still reads every sidebar, including time
  resets between score polls. The score keeps only the tab inputs across equal snapshots.
  Clearance, elapsed time and bonus points remain live.
- Puzzle solvers reuse the last matching states, in tab order, while the tab and both patterns
  agree. A new snapshot still reaches the solver even when its text is unchanged. The combined
  card checks whether it hosts a part before the standalone widget reads or renders that part.
- Starred mobs and Shadow Assassin remember text matches for two scans. Positions, health,
  danger settings and sighting times are evaluated again. Teammates still count each health
  sample and keep the first teammate in display order on a tie.
- Kuudra rewards compare complete net profits once per menu, sharing results for equal lore.
  Ties still highlight every winner. Menu and price updates discard the comparison. Changes to
  valuation or the active lore patterns also force a fresh comparison.

## Text audit, 2026-12-17

[Game state](game-state.md#additional-dungeon-patterns) records a source and confidence for
each reader. The plain Croesus title is verified. The other dungeon text still needs live
replays. Observed means a reference reads that wording. Some patterns also accept older or
synthetic alternatives. The dungeon steps in `/sbu guide` cover the remaining gaps.

- The score reader accepts both Catacombs location glyphs, decimal percentages and puzzle
  rows with a player suffix. The party and Leap readers keep class and level separate from
  rank and profile symbols. A class level may be truncated on the sidebar.
- Timed and untimed defeat banners end a run. Neither counts as a player death. The
  Professor's ultimate cue accepts both the plain line and the leading ellipsis.
- Party reports support the Skytils Mimic marker. We still require a party sender and an
  exact report to avoid counting questions or unrelated chat. A standalone Mimic kill
  announcement from Hypixel has no confirmed source.
- Watcher tags include Watchful Eye. Fels, Diamond Guy and decorated Livid names are
  recognised. The alternate star glyph comes from SBO's Diana reader and still needs
  confirmation in a dungeon.
- Croesus accepts both capitalisations of Opened Chest and fractional coin costs. The menu
  reader accepts numeric page prefixes. Stored snapshots still cover pages 1–3 only.

## Dungeon score (`dungeons.score`)

Every half second it reads the sidebar and the whole tab list (searching every line, since we do
not know yet how the dungeon tab list splits into widgets):

| Text | Where | Used for |
| --- | --- | --- |
| `The Catacombs (F7)` (E, F1-F7, M1-M7) | sidebar | floor |
| `Time Elapsed: 05m 12s` | sidebar | time |
| `Cleared: 60% (180)` | sidebar | rooms cleared |
| `Secrets Found: 50%` and `Secrets Found: 30` | tab | secret share and count |
| `Crypts: 2`, `Team Deaths: 1`, `Completed Rooms: 18` | tab | bonus, skill |
| `Water Board: [✔]` / `[✖]` / `[✦]` | tab | puzzles solved, failed, open |

Score = skill + exploration + speed + bonus, the community formula, assuming the boss dies and open
puzzles count as failed. Read on 2026-12-21: hypixelskyblock.minecraft.wiki "Dungeon Score" (edited 2026-11-14,
some parts marked as unconfirmed), compared with Skyblocker's `DungeonScore.java` and Odin of that month.

- skill = 20 + 80 × rooms done − 10 per failed or open puzzle − 2 per death (min 20). The Blood room and the
  boss room count as done ahead, since the tab list adds them late.
- exploration = 60 × rooms done + 40 × secrets found / the floor's requirement: F1 30 %, F2 40, F3 50, F4 60,
  F5 70, F6 85, F7 and Master Mode 100
- speed = 100 within the limit: F1–F3 and F5 10 min, F4 and F6 12, F7 14, M1–M5 8, M6 10, M7 14. Then one
  point per 12 s down to 90, per 24 s to 80, per 30 s to 70, per 40 s below.
- bonus = crypts (max 5) + Mimic (2 on F6/F7/M6/M7) + Prince (1) + one Bat per player (max 5) + 10 while
  Paul's EZPZ perk is active (as mayor, as minister, or borrowed by Jerry when the Mayor panel knows it)
- The Entrance counts 70 % of every part. Its limit of 20 min is only in Skyblocker.

S+ needs 300, S 270 (269.5 rounds up), A 230, B 160, C 100. **Secrets for S+** on the card counts deaths, puzzles,
time and bonus so far. With S+ out of reach it shows all secrets that still count.

Known gap: a first death with a legendary Spirit pet costs one point less. Whose pet that was needs the API, so we
count two. Skyblocker's speed steps follow a share of the limit and differ from the wiki on floors without a
10-minute limit; ours follow the wiki. Nobody reads the sidebar's own number (`Cleared: 90% (275)`): what it
includes needs a recording.

HUD widget `dungeons.score`, no title (the sidebar shows the floor and the run time): `Score 287 S`
and `Secrets +6` (amber while secrets are missing) on the HUD; crypts, deaths, puzzles, full speed,
PB and the run time while the HUD details key (Left Alt) is held and in the editor. It stays up from
the start of the run until you leave, so the blood room, the boss and a puzzle's answer never fade with it
(until alpha.21 it went 10 s after the last change of the score and took them along). Alerts once per run at S (a small line) and S+ (one corner notice
with a ping); settings `dungeons.score.s_alert`, `dungeons.score.s_plus_alert`. Values:
`dungeon.floor`, `dungeon.seconds`, `dungeon.score`, `dungeon.rank`, `dungeon.secrets_needed`,
`dungeon.crypts`, `dungeon.deaths`, `dungeon.puzzles`, `dungeon.full_speed_left`. Trigger
`dungeon.score_reached` (`score` 270 or 300). All but the trigger stay when the score card is
off (`ScoreReading`, joined by the Next card, roles and the bonus kills): the Next card still counts secrets and crypts
before it says **Enter the boss**. Floor and run time also reach the map, Discord status and `/sbu key` contexts.

### One card for the whole run

Marc, rounds 12 to 15 of the overhaul: what you need at a moment is on the card, the rest is not
(`DungeonCard`, moments in [feedback-round13.md](design/overhaul/feedback-round13.md)).

- Always: floor, time and score. Nothing in the start room.
- Until the boss: secrets left, crypts below 5, open puzzles, a living Mimic. Three Weirdos joins with the first clue heard.
- Deaths above 0; "Blood done" from then on.
- Joining while they have something to say, each with its own switch: Livid, Simon Says, Arrow Align, the Goldor tasks
  (one line, without the nearest task), the F3 Guardians, the F6 Terracottas, the puzzles and the blood room. They draw their own card only when the score card is off,
  in the settings or in the HUD editor.
- Finished puzzles leave. Starred mobs are off the card and hidden by default; tick timers are their own card, and
  Spring Boots and the M7 dragons take turns with them. Lag shows there from one second on.
- Your secrets, bonus events, unclaimed chests, full speed and best time wait for the details key.

The stage comes from the boss entry and "Defeated" chat lines (`SplitCues`).

### After the run

At `Team Score` the same card turns into the summary (`RunSummary`, made by `dungeons.stats`) and stays until you
leave or another run starts: final score and rank, the two biggest losses in points (`Secrets 8 · Time 5`) or that
the boss was not beaten, time against your best, your secrets, and the best chest once you have looked at one. `Server lag 6.4s lost` joins from two seconds on. The
losses come from our estimate just before the end, so they can miss a point. With `dungeons.stats` off
the running card stays as it was.

## Mimic, Prince and Bat (`dungeons.special`, #250)

Hold Left Alt for the score card's Bonus row. A check means killed, a dash means open and
`Mimic probably ✓` means 100% secrets suggested a kill. That guess counts for two points until confirmed.
The row turns green at full bonus points and amber when the Mimic is still open at 80% cleared.
Only F6, F7, M6 and M7 show the Mimic or request mob tracking. Prince and Bat availability
on every floor is unverified.

Tracking starts with a sidebar floor and positive elapsed time. A new floor, a clock rollback
or leaving the dungeon resets the run. Strongest evidence wins, in descending order:

1. An exact server line (`hypixel`). The Mimic announcement may not exist.
2. A small zombie without armour dying nearby before the boss (`seen`): the Mimic has no name tag of its own.
3. An exact Party channel call such as `Party > [MVP+] Alex: Mimic dead!` (`party`).
   The channel identifies party messages. A false call during a run can still count.
4. All secrets found on a Mimic floor (`inferred`).

Only the first report fires `dungeon.mimic_killed`, `dungeon.prince_killed` or
`dungeon.bat_killed` with `source` and `player` (party sender or empty). A stronger report
updates the display silently. A local Mimic sighting or server announcement prompts the
player to tell the party. The guess from all secrets says nothing: the row shows `Mimic ?`. Nothing is sent automatically.

Values are `dungeon.mimic` (`open`, `guess`, `killed`, absent on other floors),
`dungeon.prince_killed`, `dungeon.bat_killed` and `dungeon.bonus_points` (Mimic 2, Prince 1, one per player with a Bat, at most 5).
`dungeon.mimic_missing` tracks the warning and fires once per run with elapsed `seconds`.
**The Mimic's chest** (`mimic_chest`, on) is the only trapped chest of a dungeon. On its four floors it gets a red box and the
word Mimic until the Mimic is dead or the boss begins, never through a wall: a player who looks sees the red latch too. Odin
tints the chest the same way.

The `dungeons.special` settings `enabled`, `mimic_alert`, `prince_alert`, `bat_alert` and
`mimic_hint` default on. Set `mimic_hint_cleared` to change the threshold (0–100).
Disabling the feature removes the row and special points. Muting alerts keeps tracking active.
Each kill is one small line, without a banner or a chat line.

## Callouts (`dungeons.callouts`)

Each callout is a small line, because the game says the same in chat. Only `puzzles` starts on:
keys are on the copilot card, and Blood is on the dungeon card. `deaths` makes a sound.

| Chat line | Callout | Trigger |
| --- | --- | --- |
| `Player1 has obtained Wither Key!`, `A Blood Key was picked up!` | `Wither Key picked up` | `dungeon.key` |
| `[BOSS] The Watcher: That will be enough for now.` | `Blood spawned` | `dungeon.blood_spawned` |
| `[BOSS] The Watcher: You have proven yourself. You may pass.` | `Blood done` | `dungeon.blood_done` |
| `PUZZLE FAIL! ...` | `Puzzle failed`, unless Puzzle status offers a First Draft | `dungeon.puzzle_failed` |
| ` ☠ ... became a ghost.` | warning sound (off) | `dungeon.death` |

Each has a switch: `dungeons.callouts.keys`, `.blood`, `.puzzles`, `.deaths`.

Where the keys go: see [Doors and keys](#doors-and-keys-dungeonsdoor_keys-372).

For countdowns and landing marks see [Blood room](#blood-room-dungeonsblood-438).

## Doors and keys (`dungeons.door_keys`, #372)

Blue means anyone on the team can open the door. Amber means you need the matching key.
Violet marks a dropped key. Walk over it to pick it up, then right-click a door to spend it.
The optional line points to the nearest door you can open, even if another door is closer.
Doors can show through walls because the dungeon map shows them. Floor keys never do.

Every five ticks the guide checks nearby blocks in a cube extending 12 blocks from your feet.
It looks for connected coal (Wither) or red terracotta (Blood) walls 3–5 blocks wide and tall,
1–3 thick and at least 60% full. It remembers up to 32 doors, keeping the closest. A complete
nearby scan can remove an opened door even if chat missed it. A Wither opening line removes
a door immediately only when exactly one Wither door is within eight blocks. Chat counts the
team's keys at once, and the sidebar line `Keys: ■ ✗ ■ 1x` (Blood Key, then Wither Keys) sets the count right
up to two seconds later: after a rejoin, or for a key taken out of hearing. If block reads fail,
scanned doors disappear and only doors from the map stay. With none, the door values including `dungeon.doors_known` disappear. Pickup tracking,
floor key marks and the next step still work.

**Far doors.** A door the scan has not reached yet comes from the Magical Map in hotbar slot nine: black is a Wither door,
red is Blood. It gets only a faint box and a label that ends in “map”, such as “Need key · map”. The line and the next step
use it too. It appears only once the map shows it, and only while your arrow on the map stands in the same room as you, so a
map that does not fit the room grid marks nothing. In a doorway, with your arrow between two rooms, the marks stay. The map gives no height: the box uses y 69 to 73, where Skyblocker and Odin draw
every door. When you come within the 12-block cube the blocks decide: a found door takes over, and a place without
door blocks loses its mark. Turn it off with `map`.

A Wither door with a visited room on both sides is open, whatever colour the map still has there. That also removes a door you
scanned earlier and a teammate opened while you were away, so the line does not lead back to it. The score map at the end has no doors.

Guidance starts with the run timer and stops at Blood open (including the Watcher's greeting)
or boss entry. The final score also stops a scan if earlier cues were missed. Counts and
`done` remain until a new run, profile change, departure or disabling the feature.

### Values and rules

| Value | Meaning |
| --- | --- |
| `dungeon.wither_keys` | Number of Wither keys held by the team |
| `dungeon.blood_key` | Whether the team holds the Blood key |
| `dungeon.key_step` | While guiding, in priority order, `open_blood_door`, `open_wither_door`, `pick_up_key`, `find_key` or `explore`. Ends at `done`. |
| `dungeon.doors_known` | Located doors still locked, from the scan or the map |
| `dungeon.nearest_door` | Closest locked door, `wither` or `blood`, absent if none |
| `dungeon.nearest_door_distance` | Blocks to that door's centre to one decimal, absent if none |
| `dungeon.nearest_door_map` | Whether that door is known only from the map |

`dungeon.door_opened` supplies `door` (`wither` or `blood`) and `player` (empty for Blood).
`dungeon.door_near` needs a scanned door. It fires once per door per run within five blocks of its centre, with
`door` and `has_key` (`true` or `false`). To alert `No key` when `has_key=false`, use

```
/sbu rule add nokey trigger dungeon.door_near if has_key == "false" do title "No key"
```

### Settings

Under `dungeons.door_keys.`, `enabled`, `doors`, `map`, `keys` and `guide_line`
default on, `mark` ([marks](marks.md)) through walls with the name. `guide_range` defaults to 48 blocks (8–128). Use six hex digits for `color_ready`
(`5B8CFF`), `color_locked` (`FFB347`) and `color_key` (`C38CFF`). Invalid colours use their
defaults. Display changes apply at the next poll.

**Not in this run.** Keys are not on the map, so far keys stay unknown. Build your own HUD with
`/sbu widget` using the values above. The score panel stays with `dungeons.score` and pickup
titles, sounds and `dungeon.key` stay with Callouts. No party sharing, automated chat, clicks,
door opening, pickups, pathing or movement. Entrance and Master Mode use the same blocks and lines.

### Not verified yet

Use `/sbu record` for a whole floor through Blood open, solo and in a party. Stand beside
both door types before and after opening. Pick up both keys yourself and watch a teammate pick one up.

- Check coal and red terracotta IDs, dimensions, thickness and whether blocks vanish immediately
  or animate. Tune `DoorScan` and check puzzle rooms (especially water), Trap and Fairy for false matches.
- Compare personal and teammate chat. Do both pickup lines appear or only one? The 1,500 ms
  same-kind window can merge two fast pickups. Tune or remove `DEDUPE_MILLIS` after recording.
- Check that a door from the map sits on the real door, on a small floor (F1) and a full one (F7), and that its
  height fits.
- Confirm ranked and unranked `opened a WITHER door!` wording, key tag text and height.
- Look for a direct count in tab or sidebar to replace chat estimates. Check how the 12-block
  scan feels in large rooms.

## Dungeon records (`dungeons.stats`)

Works without the score card. Another run on the same connection starts clean: a boss line or a missing score of the
run before changes nothing in the next.

On `Team Score: 287 (S)` at the end of a run: counts the run in tracker `dungeons` (`runs`,
`runs_f7`, `score_f7`, `s_plus_f7`), keeps the best time per floor in the setting
`dungeons.stats.best.<floor>` (seconds; a run ranked below S needs its `Defeated` line, so a failed run never counts) and plays a sound when it improves
(`dungeons.stats.pb_alert`). The run card says "New best"; the chat line `New best on F7: 6:30` comes only without that card. Values `dungeon.best_seconds`, `dungeon.runs_session`,
`dungeon.last_score` and `dungeon.run_lag`; triggers `dungeon.run_finished` (every run) and `dungeon.boss_defeated` (won runs only, field `floor`).
Both triggers still come with the statistics off (`best` is then always false), as the Croesus count, the arrow check
and to-dos wait for them.
Floor and time come from the sidebar, so this also works with the score card switched off.

`dungeon.run_lag` is the time the server fell behind since Mort's first line, in seconds, on every floor (`TickClock`: heartbeats
counted one by one, else the world clock). It is absent if you joined later or no server time came. Put it on a widget of your
own to see it during the run. The F7 timers keep their own count for the boss phases (`dungeon.tick_lag_run`).

## Run history (`dungeons.run_log`, #1457)

`/sbu runs` opens the profile's Catacombs history, newest first under each local day. Pick a run to see when it
ended, your class, secrets, deaths, teammates and how its time compares with wins on that floor. Missing readings
stay blank. `/sbu runs f7` (or `7`, `m7`, `e`) starts on one floor. The title button cycles the floors played.
Totals include losses, S+ and runs per hour when known. One floor adds best and median win times.
When the latest 20 wins all have times, the page compares the last ten with the previous ten by median.
The list updates while open and keeps the selected run while it is still in the list.

With both histories on, **By floor** compares win rates, best and typical times across floors and Kuudra tiers.
Dungeon rates use the kept runs. Kuudra uses lifetime finishes and unfinished attempts. A single enabled history
opens on its own. If the window cannot open, chat shows the last ten runs and totals as before.

```
F7 6:12 · 305 S+ · Mage · 14 secrets · 1 death · 25m ago
F7 5:58 · 180 B, lost · Mage · ~6 secrets · 3 deaths · 12m ago
2 runs · 1 lost · 1 S+ · 6.5 runs/h
```

- **A run** is stored once, when Hypixel prints `Team Score`. Below S it counts as lost until its `Defeated` line comes, also after a
  disconnect in between. A run you leave before the end is not in the list.
- **Secrets** are Hypixel's own number from the end screen; `~` marks our count from [personal secrets](#personal-secrets-dungeonssecrets-353).
- **Deaths** are your own. Joining more than a minute into a run leaves them out, as earlier ones were not seen. The class comes from
  the teammate reading, so it is missing with that feature off.
- **Runs per hour** goes from the start of the first run to the end of the last one, over the latest runs with less than 15 minutes
  between them. Queueing and Croesus count.
- The newest 100 runs are kept per profile on this PC and sent nowhere. Best and typical time are over these runs;
  `dungeons.stats` keeps the lasting best.
- **Played before** (`dungeons.run_log.together`, on): the names of your teammates at the end of each kept run. Pick a run in `/sbu runs`
  to see them. The [Party Finder](#party-finder-dungeonsparty_finder) hover shows `2 runs together · last F7 S+` under a name you know, with your own
  [tag](combat-fishing.md#player-tags-combatplayer_tags) in front, and a shorter `2 runs · last F7 S+` stands behind the line when someone joins through the Party Finder.
  Facts only, no rating. `/sbu runs forget` clears the names of this profile, on the disk and in the backup at once, and keeps the runs; the switch off stops noting them.
  The names are in your local save alone: not a setting, so no pack, share code or diagnostics report has them. Streamer mode hides them and your tags there.
  Kuudra finishes count too. A hover can show both histories. The join line favors the activity being played and falls back to
  the other one when that is all you know. In `3 Kuudra · last T5 2:41`, three counts all tiers and T5 describes only the last finish.
  A renamed player is a new one. Turning off Dungeon run history hides both histories and stops collecting names. Turning off
  Kuudra run history stops new Kuudra entries and leaves the dungeon log working.
- **No chest profit.** Croesus names a run by floor and age only and the end-room chest does not say that you bought it, so matching
  coins to a run would be a guess.

## Dungeon splits (`dungeons.splits`, #228)

Mort starts the clock once. The card compares the current segment against its fastest
successful time, shows completed deltas (green ahead, red behind) and previews the next best.
Hold HUD details for segment and cumulative times alongside their separate PBs. Sum of best
adds the fastest individual segments, even across runs. It appears once every segment has a time.

Blood opening or a Watcher greeting ends the rush. On Entrance the Watcher is the boss.
On other floors, Watcher clearance and the first floor boss line mark two more boundaries.
Master floors share the following routes but keep their own records.

| Floor | Boss segments |
| --- | --- |
| 1, 2 | Bonzo or Scarf, phases I and II |
| 3 | Guardians, Professor, Ultimate |
| 4, 5 | Thorn or Livid |
| 6 | Terracottas, Giants, Sadan |
| 7 | Maxor, Storm, Terminals, Goldor, Necron, then Dragons on M7 only |

The injected clock measures milliseconds between cues. A discrepancy over two seconds
resets elapsed time to the sidebar. The defeat line commits the sidebar total. Leaving,
changing profile or reaching Team Score without victory discards provisional times. The
defeat line may come up to a second after the score.
Missing boundaries leave gaps in segment records. Per-profile tracker `dungeons.splits`
keeps `<floor>.segments`, `<floor>.cumulative` (last entry is the run PB) and
`<floor>.history` (ten most recent wins, newest first). Each line holds comma-separated
cumulative milliseconds in route order for history, with zero for missing marks.

Values are `dungeon.split`, `dungeon.split_seconds`, `dungeon.split_delta`,
`dungeon.boss_seconds` and `dungeon.sum_of_best`. Times are seconds. The `dungeon.split`
trigger reports `name`, `segment`, `cumulative`, `best_segment` and `delta` (current minus
previous best, zero if unavailable). After a win, `dungeon.split_pb` repeats those fields
for each first or improved segment. Record victory and failure chat with the sidebar to
verify the cue order, especially Entrance, Master phases and the last timer update.

## Croesus (`dungeons.croesus`, #216)

Open every page of Croesus to refresh the count. The tracker stores the latest observation of
each page per profile, using the title prefix for page numbers. A plain title means page 1 of 1.
Vesuvius currently shares the same storage estimate. Confirm that assumption in a Kuudra recording.
Loading screens leave counts alone. A shorter page count removes old pages and `No Treasures!`
(any case) clears an empty menu. Unvisited pages can be missing or stale when runs move.

The 28 inner slots count toward the 60-run limit when their lore identifies a run.
`No chests opened yet!` gets a light tint and counts as unclaimed. `Opened Chest: Wood` and
`No more chests to open!` count only toward capacity. Short labels show the floor or Kuudra tier.
Each won run above the Entrance and each finished Kuudra run adds one estimated unopened run until the next populated or confirmed
empty storage menu. Expiry uses the displayed duration when available. Otherwise it is estimated
at 72 hours from first sight of that slot and floor/tier, or completion for provisional runs.
Reordering can change this estimate. Expired entries leave both counts.

On the open Croesus page, **Finished runs** defaults to `dim`. Choose `keep` to leave the
usual floor label and brightness, or `hide` for an empty-looking slot. It still opens. A Catacombs or Master Mode run is finished when it says
`No more chests to open!` or shows an opened chest and a crossed-out Dungeon Chest Key.
Without formatting only the first signal works. A small `+1` on an opened run means you own
a Dungeon Chest Key and may have another chance. It goes once you have looked into the run and no chest left
pays for its coins and a key, by the prices and `key_margin` of Chest profit (`key_advice` off keeps every `+1`).
A run you did not look into, a drop without a price or a chest that did not load keeps the mark. What was seen
is kept per profile until the game closes; after a new run it is followed to its next place by the lines of
its icon, and dropped when they do not fit. A `K` on a run still to open means its Kismet
Feather is used (the feather line is crossed out, as SkyHanni reads it). All slots keep their tooltips and clicks.
Chest profit marks clear on return from the rewards list.

- `dungeon.croesus_finished` counts confirmed finishes on the open page only.
- `dungeon.croesus_unclaimed` appears on the dungeon panel when positive.
- `dungeon.croesus_capacity_left` gives free spaces. Both counts reflect seen pages and estimates.
- `dungeon.croesus_next_expiry_seconds` counts down to the earliest unopened expiry when known.
- At run completion or Dungeon Hub entry, `dungeon.croesus_near_full` fires with `stored` and
  `unclaimed` and posts a chat warning once at or above `dungeons.croesus.threshold`
  (default 50). Falling below the threshold re-arms it.
- At the same moments `dungeon.croesus_expiring` fires with `count` and `seconds` and posts one chat line for
  unopened runs gone within `dungeons.croesus.expiry_hours` (default 6, 0 turns it off). Runs that come near later wait for the next line until those are gone.

Kuudra icons retain the coin-only estimate using live item names and essence. Missing
prices or costs show `?`. Catacombs labels and tints use Chest profit below.

Record paged menus, all three states, expiry, Master floors, Kuudra tiers, free and paid
rewards to verify the new patterns. Tests currently use synthetic examples.

### Chest profit (`dungeons.chest_profit`)

Enabled by default across SkyBlock. In a Catacombs run menu, hover a chest for all drops (the best one is already listed in the panel when it has four or fewer).
After a run, inspect each reward chest to add it to the comparison. The newest reading
replaces that tier. The list resets at Croesus, on another run title, server or profile,
or when leaving the dungeon and Dungeon Hub. Identical titles alone cannot distinguish runs.

The panel reads `Contents` up to the blank line and checks cost and claim state below it.
An open chest needs both reward and reroll buttons. Its stacks use item price keys.
Books, shards and essence have dedicated keys. Spirit uses the cheaper of Epic and
Legendary because colour is unavailable. Missing quotes on known unsold drops show
`not sold`. Other unknown drops give `at least`, unknown costs give `not known`.
Drops count after their fees (experimental `api.price.SaleFees`: the Bazaar tax, or listing and collecting at the
Auction House), keys and feathers at what buying one costs (the Bazaar's buy price, whatever `price` says). The tracker of opened chests takes them at their price
([why](prices.md#before-or-after-fees)).
Only complete positive profits can win. Cheaper openings win ties. The second tint
requires enough profit to cover a Dungeon Chest Key plus the chosen margin. Once a
chest is claimed, all remaining costs include one key. No clicks or chat are sent.

Under `dungeons.chest_profit.`, `panel`, `breakdown`, `hover`, `slot_marks`, `essence`,
`steady_prices`, `key_advice` and `kismet_cost` default on. Steady prices cap lowest BIN
at the three-day average when available. `price` defaults to `auto`, which follows
`prices.valuation`: NPC prices on Ironman, Stranded and Bingo, where a drop without one is unknown and keys and
feathers cost nothing, else the Bazaar's sell price. `sell` and `buy` always use the market. Set `key_margin` in coins (default 0). Positive `reroll_below` suggests a feather
for the highest tier seen. Positive `alert_value` enables valuable-drop rules. Both default
to 0. From `keep_from` (default 5,000,000, 0 turns it off) the Reroll button of a chest you have not rerolled is
tinted red and the panel says **Keep this**. Otherwise that button carries the number of Kismet Feathers you
have (`feathers`, on by default), and a reroll hint names it too, in amber when you have none. It adds the inventory to
a sack reading from the last day. Before the inventory was read, nothing shows. Names in `favorites`, separated by commas, get a star on the
chest, the drop and the panel, and count as worth keeping at any price. While a chest is being revealed
none of these marks show. See [customization](customization.md) for `dungeon.chest_*` values and triggers.

Record all six tiers, both title forms, button slots, key and coin order, opened and
rerolled lore, single essence and shard quantities, books, starred and shiny drops and
Spirit. Iron is supported only by Odin and excluded here. A used feather is charged
only from the open reroll button.

### Chest reveal (`dungeons.chest_reveal`)

Off by default. In a dungeon, Obsidian and Bedrock blocks cover the loot pictures.
Each turns into a brief flash of glass in the drop's rarity colour, then the item.
The real tooltip, stack count, chest cost and buttons remain available. Claim immediately
if you like. The chest profit panel and covered slot labels return as the loot appears.

Move to a covered slot to show that drop. The first slot under the pointer is ignored
until you move to another slot. Hold Shift over a slot or move to Open or Reroll
to skip the rest. Reopening a chest with the same tier and drops skips the effect,
even across warps. A reroll with different loot plays again. The last 32 combinations
are remembered until you turn the feature off or quit. Identical rolls can look alike.

Under `dungeons.chest_reveal.`, `obsidian` and `bedrock` default on. Set `seconds` from
1 to 5 (default 2). Turn on `croesus` to include Dungeon Hub chests. The run list
always shows its usual contents and cost. Chest profit's price settings put the most
valuable drop last. Unpriced drops go first by rarity and slot. Without full contents
within 250 ms, the reveal uses slot order. `sound` defaults on for a final drop worth
at least `sound_value` coins (default 5,000,000). Skipping is silent.

**Not verified yet.** Check for a frame of exposed loot before the first menu reading,
whether loot arrives in multiple packets, and the live names of books and essence.

## Three Weirdos (`dungeons.weirdos`, #263)

Talk to the NPCs. The dungeon panel shows possible names, then the agreed holder. World labels
show **Maybe**, **Not here** and **Reward**. A question mark on the answer means the assumed liar
count failed but every remaining interpretation agreed. Check the clues before opening a chest.
The solver never opens anything, changes an entity or sends a message. DungeonCallouts still owns
the failure title. The feature switch and `mark_world`, `mark_chest`, `mark_wrong`, `chat` and
`hud` all default on. Turn off `mark_chest` to keep just the NPC marks.

The solver checks three possible reward locations against eight combinations of honest speakers.
It assumes one liar, then tries every liar count if no combination fits. A holder needs unanimous
agreement, including alternatives involving unseen NPCs. A denial alone can be true or false.
The latest statement replaces the speaker's previous one. An unknown clause invalidates the whole
statement. New combinations of known clauses work automatically. Wording for an existing logical
form can be corrected in the data repo. A new logical operation would need code.

While active, `dungeon.weirdos_state` is `open`, `narrowed`, `solved`, `solved_loose`, `conflict` or
`unknown_line`. Read `dungeon.weirdos_candidates`, `dungeon.weirdos_heard` (0–3 parsed statements)
and `dungeon.weirdos_chest` (only when solved). Once per puzzle, `dungeon.weirdos_solved` reports
`npc`, `heard` and `loose` (text `true` or `false`), and `dungeon.weirdos_conflict` reports `heard`.

**Unverified.** Record all three clicks in several runs, the actual reward, the solved and failed
chat messages and tab changes. Add every new wording as a pattern example and check the one-liar
assumption. Confirm player bodies and name tags versus lone armor stands. With a tab entry the
HUD and chat work without bodies. Before tab, a matching nearby row is required. Without a clean
row only recognized bodies get marks. Confirm the chest side in each rotation. For a middle NPC
one block south of the outer pair the guess is one block east of each NPC, rotated with the row.
No world block reading or room recognition is required.

## Tic Tac Toe (`dungeons.tictactoe`, #304)

The filled green outline marks the recommended button. The dungeon panel names the cell from
your side of the wall. The label shows **Win**, **Draw** or **Lost** under perfect play, or
**Block** for a move that stops an immediate line without winning immediately. Turn off
`label` (on by default) to hide it. Enable `alternatives` for white outlines on equally good
moves or `through_walls` to see marks through blocks. Both default off. The feature only shows
information. It never clicks, presses buttons, edits the world or sends chat.

While watching before the boss, the shared entity scan fingerprints loaded map colours with
CRC32. With 1–9 loaded frames it checks a 5×5 square on each wall for up to 64 distinct buttons.
A failed optional read disables board capture for the session and appears in `/sbu status`.
The nearest complete 3×3 grid wins. A frame takes priority over a button. The larger picture
group must lead by one for your turn. Its identity sticks to that board until the puzzle ends.
Missing cells, conflicting counts, the AI's turn and finished games get no hint. A completed
or failed tab entry, a named failure in chat or the boss cue stops watching even if frames remain.

Full minimax prefers the quickest win and slowest loss. Among equal moves it favours the most
losing replies for the AI, then the fewest winning replies, then centre, corners, edges and
reading order. A test plays every answer against every reply: it never loses. Rule values clear when the board disappears.

- `dungeon.tictactoe_state` gives `your_move`, `waiting`, `won`, `lost`, `draw` or `unknown`.
- `dungeon.tictactoe_move` names the suggested cell (such as `top_left` or `center`) only on your turn.
- `dungeon.tictactoe_outcome` gives `win`, `draw` or `loss` when sides are known. Equal counts
  on first sight mean `waiting` with no reliable outcome yet.
- `dungeon.tictactoe_your_move` fires once per new playable position with `move` and `outcome`.
  There is no default alert.

**Unverified in game.** Use `/sbu record` for a win attempt and ideally a failure, then add a
scrubbed replay test. Check the frame and empty button blocks share a wall plane with unit spacing,
that other decorations never make a false grid, and that each mark has a stable picture within
and across runs. Check when map data arrives relative to the frames, who opens on each floor,
reply speed and whether the AI makes mistakes. Confirm `Tic Tac Toe: [✦]`, the ✔ and ✖ variants
and solved and failed chat wording.

## Quiz (`dungeons.quiz`, #404)

Enabled by default, rated SAFE. In the F4+ Quiz room, read the three options, then look for
`Quiz ✔ ⓑ Rick` in local chat. Click your own choice and confirm it with the chamber button.
A click is a vote. One wrong confirmation fails the puzzle. The mod never clicks, presses
buttons or sends party chat, commands or any other message to the server.

The HUD shows the round out of three, a short question label and the answer, `unsure` or
`unknown`. Quiz listens before the first tab snapshot or while the tab shows `Quiz: [✦]`.
A solved or failed tab entry or statue announcement ends the puzzle. Leaving the dungeon
releases the widget and listeners. A new run starts fresh.

Before a question the card counts down to it: 11 seconds after Oruo's greeting, 5 seconds after
`2 questions left...` and `One more question!` (lines and times from Odin's QuizSolver.kt).
It counts server ticks, so lag moves it along.

### Answer data

Skyblocker’s Trivia.java supplies questions and answers. SkyHanni’s DungeonChatFilter.kt
supplies statue chatter and votes. The opening warning about answering incorrectly is
chatter. The statue’s “Yikes” ends the puzzle. The final fragment “glass?” identifies the
wrapped Wool Weaver question. Both Ghast and Zombie Villager are night answers. [The Fairy Souls guide](game/guides/fairy-souls.md) gives newer
figures. We accept 273 or 295 total, 80 or 81 in the Hub and 21 or 22 in Deep Caverns.
Gold Mine (12) and Golemforge (15) have separate questions. Unique minions accepts 69 and the older 61.
Gold Mine and the exact live soul counts still need confirmation. Two plausible options give `unsure` with their letters. Zero gives `unsure`
without a suggestion. An unfamiliar question gets `Quiz: answer not known`.

For an odd one out, we look for the only option outside the seven End dragon kinds or the
[documented Spider's Den mobs](game/combat-slayers.md). Cave Spider is an outsider in the reference quiz. A
missing member can affect elimination. For the year we check the SkyBlock clock now and
60 seconds either side, including both years near rollover. The same exactly-one rule applies.

Each [question and answer](game-state.md#quiz-404) has a data-repo key. A short phrase can
match either line of a wrapped question. Dispatch joins matches for the same line and reports
once after three distinct letters, or at the next non-option if fewer arrived. The filter
runs earlier with built-in data. If it removed the click on the answer dispatch selects,
a local correction and log warning explain the mismatch. Filtering stops for that question
key for the rest of the dungeon session, including run restarts. A line removed with `hide` cannot be restored.

### Colours and the marked post

Wrong options turn red with a ✖ and the answer turns green with a ✔. Only the look changes:
the click on every option stays. A name that is no answer turns red at once. A count (souls
or minions) waits until the answer is known. If every option would turn red, the data is out
of date, so the last one stays plain and that question is left alone afterwards.

The post with the answer gets a green outline and its letter. [Dungeon rooms](#dungeon-rooms-dungeonsrooms)
says that this is the Quiz room and how it is turned, so that feature must be on. The three
posts stand at room coordinates (20, 70, 6), (15, 70, 9) and (10, 70, 6). Skyblocker's
Trivia.java and Odin's QuizSolver.kt agree on them. Walls hide the mark, and it goes when
the question ends. An unsure answer marks nothing.

### Values and rules

| Value | Meaning |
| --- | --- |
| `dungeon.quiz_state` | `waiting`, `answer`, `unsure` or `unknown`. `done` and `failed` are visible during their triggers, then all values clear. |
| `dungeon.quiz_answer` | Letter and text, for example `ⓑ Rick`, only for a single answer |
| `dungeon.quiz_question` | Question slug or `unknown` |
| `dungeon.quiz_round` | 1 to 3 |
| `dungeon.quiz_next_in` | Seconds until the next question, only while it counts |

| Trigger | Fields |
| --- | --- |
| `dungeon.quiz_answer` | `question`, `letter`, `text`, `source` (`data`, `exclude` or `clock`) |
| `dungeon.quiz_unknown` | `question` (slug or `unknown`), including uncertain rounds |
| `dungeon.quiz_vote_wrong` | `player`, `picked`, `answer` (both letters) |
| `dungeon.quiz_mismatch` | `question` |
| `dungeon.quiz_done`, `dungeon.quiz_failed` | No fields |

### Settings

Changes under `dungeons.quiz.` apply immediately to subsequent lines. The HUD toggle also
updates the current card.

| Setting | Default | Effect |
| --- | --- | --- |
| `hud` | on | Show the Quiz card |
| `unknown_line` | on | Print unsure and unknown results locally |
| `wrong_options` | `dim` | `dim` colours the options in place and keeps their clicks. `hide` removes wrong lines once the answer is known. `keep` changes nothing. |
| `button` | on | Mark the post with the answer |
| `vote_check` | on | Warn for three seconds once per player per question when a vote differs, including your own |
| `hide_chatter` | off | Hide statue flavour lines while keeping votes and results |
| `sound` | off | Ping with a known answer |

`dim` is the default because it can no longer cost a click. With `hide`, options before the
right one stay, which limits damage from stale data.

### Not verified yet

Use `/sbu record` through several Quiz rooms. Check exact wording and wrapping, indentation,
circled glyphs, units after counts, actual Fairy Soul and minion figures, Oruo/Ouro vote,
correct, done and failed messages, tab transitions and whether the answer appears immediately
after the options, that a coloured option still votes, and that the mark sits on the right
post in every room rotation. Include a wrong vote and a failure if available.

Out of scope are party call-outs, moving feature
patterns to the domain catalogue for filter overrides, and mayor or date questions without
recorded evidence.


<a id="blaze-order-dungeonsblaze-issue"></a>

## Blaze order (`dungeons.blaze`, #350)

In Higher or Lower, green marks the next blaze. A white line leads to the one after it.
The dungeon panel shows remaining/total with ↑ for lowest health first and ↓ for highest first.
**Next?** means a height guess. **Next, same health** means equal health keys make the order ambiguous.
With no direction, check the orange **Lowest?** and **Highest?** ends. Only visible bodies
get marks. Nothing shows through walls, aims, attacks, clicks, edits entities or sends chat.

`mark_next`, `hud` and `warn_bow` default on. Holding Runaan's Bow or Hurricane Bow warns once
per puzzle. Enable `numbers` for the remaining order or `chat` for one local direction hint.
Set `order` to `lowest_first` or `highest_first` to override `auto`.

The shared mob reader supplies max health (current if max is absent). Unreadable tags are
skipped, so check the count. The largest group within 20 horizontal blocks of its centre
qualifies with three blazes before tab or one while listed. A death counts immediately,
as does one disappearance within 16 blocks while the rest remain visible. After three
seconds without a Blaze failure, the first accepted end kill locks the order. Until then
a placed chest above the column means highest first, below means lowest first. The nearby
block scan reaches only a 12-block cube. The room name comes before both: Skyblocker and
Odin agree that Higher Blaze is lowest health first and Lower Blaze highest first, so the
order stands on entering. A remembered chest beats the entry guess. A
median more than three blocks above entry suggests lowest first, below suggests highest
first. An accepted unexpected kill shows **Check order** and corrects the guess when
possible. A middle kill leaves the order uncertain. DungeonCallouts owns failure titles.

- `dungeon.blaze_state` gives `searching`, `active`, `tie`, `mismatch`, `done` or `failed`.
  The last two stay until the run changes. `dungeon.blaze_hud` mirrors the panel switch.
- `dungeon.blaze_direction` gives `lowest_first`, `highest_first` or `unknown`.
  `dungeon.blaze_source` gives `setting`, `room`, `kill`, `chest`, `height` or `none`, with
  `_conflict` on disagreement.
- Read `dungeon.blaze_left`, `dungeon.blaze_total` (largest simultaneous count),
  `dungeon.blaze_killed`, `dungeon.blaze_next_health` when known and
  `dungeon.blaze_warning` (`multi_arrow` only while holding a listed bow, `bouncy_arrows`
  for an Archer, whose arrows bounce by the wiki; one small line per puzzle, also `warn_bow`).
- Triggers under `dungeon.` include `blaze_found` once with `total`, `direction`, `source`,
  `blaze_direction` with `direction`, `source` on a new known order, `blaze_killed` with
  `left` and text `in_order` (`true`, `false`, `unknown`), `blaze_done` and `blaze_failed`.

A failed room opens again after somebody uses Architect's First Draft: the tab showed ✖ and
then ✦. The same holds for Tic Tac Toe, Three Weirdos, Quiz, Ice Fill and the puzzle status.
Which class shot a wrong blaze is not known: the game does not say whose arrow it was.

**Unverified in game.** Use `/sbu record` in both chest variants. Pause five seconds at
the door, look up and down the column, kill in order and stop recording. Ideally capture
a separate wrong kill. Check level prefix, health format and heart glyph, stripped name
`Blaze`, body visibility and movement, tab name and ✔/✖ changes, whether a normal or
trapped chest appears before completion and where, entry height versus median, failure
wording, bow IDs and whether every kill emits `MobDied`.

## Starts With terminal (`dungeons.terminal_text`, #324)

In Goldor's room, look for green slots whose names start with the requested letter. Matching
ignores case, formatting and leading symbols. Each stack counts once. The shared `TerminalMenu`
reader uses the menu height to exclude the outer ring. Starts With skips panes and treats a
glint as completed, so reopening a puzzle picks up the progress visible in the new snapshot.
The mod never clicks, blocks clicks, hides items or replaces stacks.

Both settings default to on. `dim_others` darkens other unfinished items. `floor7_only` accepts
F7, M7 and an unknown floor in dungeons. There is no default HUD, chat, title or sound.

- While the board is visible, `dungeon.terminal` is `starts_with`, `dungeon.terminal_letter` is the
  uppercase letter and `dungeon.terminal_left` counts remaining matching slots.
- `dungeon.terminal_opened` fires once when contents arrive with `terminal`, `letter` and `left`.
  `dungeon.terminal_cleared` fires on the first visible zero with `terminal`, `letter` and `seconds`
  since opening. Closing alone does not confirm completion.
- Hypixel answers each click by closing and reopening the screen. The five click terminals (Starts With,
  Order, Lights On and both colours) count that as one visit when the same unsolved board is back within
  half a second (`TerminalVisit`). `seconds`, "once per open" and resets are per visit.
  The game can show a screen for one tick while its items still arrive from the top. Such a half filled
  board gets its marks, but opens, solves and resets nothing.
- An item that always glints, such as a nether star, looks the same after its click. It counts as done
  when the screen reopens after your click and no other item began to glint.

### Your own clicks (all terminals but Melody)

With `instant` on (default, one setting per helper) the marks, counts and values move on as you click, before the
server answers. Nothing is sent, held back or repeated: only the drawing changes. When 600 ms pass
after your last click without an answer (Odin waits as long, commit `925f0863`), or a later click was answered and an
earlier one was not, the click counts as lost and its mark comes back. Cleared and reset only
follow the server's board. Hypixel may close and reopen a terminal after a click, so a board of the same title within
half a second continues the attempt. In Starts With, an item that always glints (a bottle o' enchanting, a nether
star) looks the same after a click, so it counts as done once you clicked it, also with `instant` off. It is
marked again if nothing else is left for 1.5 seconds, or when the board resets.

**Needs a live recording.** Check the title and straight versus curly quotes, six rows and pane
border, name prefixes and formatting, and whether `skyblock.island` or mode reads `dungeon` in
the boss room. Record correct and wrong clicks to check for glint, item replacement, panes or
other changes. Capture whether the menu closes itself before zero is visible and any completion
line such as `activated a terminal! (n/7)` for a future terminal HUD.

### Wasted clicks (`dungeons.wasted_clicks`, #1685)

On by default, in all terminals but Melody, also with the helpers off. A slot fades from red for 0.4 seconds when the click on it
did nothing: the frame, a wrong or finished slot, or a click the server did not take, found as described above. With
color-blind safe colors it shows ✖ too. Only a picture: no click is held back, changed or repeated, and nothing is counted
on screen. A slot of a board we cannot read never flashes. With a ping of 400 ms or more, a click that is only late does not flash
either. In Correct Panes a finished pane does not flash, because that click does something: it turns the pane back.
**Not checked live:** how soon after opening a terminal takes its first click, which should show as a flash.

## Order terminal (`dungeons.terminal_order`, #414)

On by default (SAFE). In Goldor's `Click in order!` menu the strongest green marks the lowest
unfinished stack size. Fainter greens show the following numbers. All stacks and numbers stay
visible. The feature never clicks, blocks input or sends anything.

Each menu update replaces the board. Inside the border, red panes are unfinished and lime or
glinting red panes are done. Only positive stack sizes count. Tied targets all light up. Even a
partial or reopened board guides from the panes visible now, so the total can change as items arrive.

### Values and triggers

- `dungeon.terminal_order_next` is the next number, absent when finished.
  `dungeon.terminal_order_left` counts unfinished panes and `dungeon.terminal_order_total` counts
  all recognized panes. All three clear when the board goes away.
- Order shares `dungeon.terminal_opened` and `dungeon.terminal_cleared` with Starts With.
  Both fire once per menu with `terminal = order` and `total`. Opened includes `left` on the
  first readable board. Cleared includes `seconds` since opening when zero remain.
- `dungeon.terminal_reset` carries `terminal = order` and `done_before` when the completed count
  drops from positive to zero in the same visit. Closing alone never signals a reset or clear.

### Settings

Under `dungeons.terminal_order.`, `ahead` shows 0 to 4 distinct numbers after the target
(default 2). `dim_done` darkens completed panes (off by default). `floor7_only` defaults on
and allows F7, M7 or an unknown floor. Changes update the open menu immediately.

### Not verified yet

The pane count is 10 since SkyBlock 0.27.2 (6 October 2026, before that 14), says the community wiki's page Terminal
(read 2026-12-24); the helper takes any count.

Use `/sbu record` during F7 or M7 phase 3. Check the exact title including trailing spaces or
symbols, rows and border, both pane ids, colour changes and glint, whether stack size always
gives the number, and today's pane count. Capture a wrong click to see whether contents reset,
the screen closes or both. Check for a reopen after each click and confirm `skyblock.island`
reads `dungeon` in the boss room.

Color, Lights On and Melody have their own sections. The progress HUD and
`activated a terminal! (n/7)` tracking belong to `dungeon-terminal-hud`. Moving the local title
into `MenuTypes` or `TerminalMenu.Kind` can wait until more terminals exist. No reset sound or chat.

## Lights On terminal (`dungeons.terminal_lights`, #463)

In Goldor's panes menu, click the green highlights. A darkened pane is already lit and
isn't in the answer. The optional white number on the first target counts clicks left.
This SAFE feature is on by default. It only decorates slots. It never handles or blocks
clicks, hides or replaces stacks, or sends anything to the server.

The local title pattern accepts `Correct all the panes!` with optional punctuation and
trailing spaces. Inside the border, lime and glinting red panes count as lit. Other red
panes need lighting. The board follows each server snapshot, including teammate changes,
resets and reopens. A dropped click cannot advance the count.

Initially each click is assumed to flip one pane. If two snapshots of the same layout
differ by exactly one pane and all its present orthogonal neighbours (at least two
changes), the session switches to cross mode. A step in which you clicked more than once teaches nothing, and one pane
flipping alone switches back. Your own clicks are not drawn ahead in cross mode.
A lit pane can then be a target. The solver tries all solutions up to 4,096, preferring
the fewest clicks and then lower slots. Above that limit it uses one valid solution.
An impossible cross board gets single-pane marks for that snapshot only.

### Values and triggers

While a board is readable, `dungeon.terminal_lights_left` counts clicks in the answer,
`dungeon.terminal_lights_total` counts panes and `dungeon.terminal_lights_rule` reports
`single` or `cross`. All three clear when the board goes away.

Every trigger includes `terminal = lights`.

- `dungeon.terminal_opened` gives `left`, `total` and `rule` on the first readable board per open.
- `dungeon.terminal_cleared` gives `total` and `seconds` since open once all panes appear lit, once per open.
- `dungeon.terminal_reset` gives `done_before` when the lit count drops from positive to zero in the same visit.
- `dungeon.terminal_rule_learned` gives `rule = cross` once per session.

Closing alone signals neither a clear nor a reset.

### Settings

Under `dungeons.terminal_lights.`, changes apply immediately to the open menu.

| Setting | Default | Effect |
| --- | --- | --- |
| `dim_done` | On | Darken lit panes outside the answer. |
| `show_count` | Off | Put clicks left on the lowest target slot. |
| `learn_rule` | On | Learn cross mode from snapshots. Off forces single mode. |
| `floor7_only` | On | Allow F7, M7 and an unknown floor. |

### Not verified yet

Use `/sbu record` in F7/M7 phase 3 through a panes terminal. Check the exact title,
menu height and border, unlit and lit item IDs, glint on lit panes, current pane count
and shape, whether one click flips one pane or a cross, and whether clicking a lit pane
unlights it. Check for reopens after each click, a final snapshot before close and
`skyblock.island` reading `dungeon` in the boss room.

The gate 2 Lights device uses in-world levers and lamps and needs separate block reads.
Click handling and wrong-click blocking are excluded, also for the last click of a terminal (Odin 0ebcc08): cancelling
vanilla clicks is on the list of things the [Hypixel rules](research/hypixel-rules.md) forbid. The HUD and `activated a terminal! (n/7)`
tracking belong to `dungeon-terminal-hud`, times to `dungeon-term-times` and practice to
`dungeon-term-practice`. The title stays outside `MenuTypes` and `TerminalMenu.Kind`.
The manager handles the `playtest.json` step.

## Color terminals (`dungeons.terminal_color`, `dungeons.terminal_same_color`, #482)

Both SAFE helpers are on by default in dungeons. They only decorate slots. They never
click, block or rewrite clicks, hide or replace stacks, or send anything to the server.
Each server snapshot supplies the title and progress, including teammate changes, resets
and reopens. Both helpers skip the outer ring at any chest height, even for BLACK.

For `Select all the LIGHT BLUE items!`, click the green highlights. Other readable
colours are dimmed. Glinting items count as done and stay unmarked. Unknown items also
stay unmarked. The longest matching vanilla colour prefix distinguishes light blue from
blue and light gray from gray. SILVER means light gray. Only item ids count. The reader
recognises dye, wool, stained glass and panes, terracotta, concrete and powder, carpet,
candles, beds, banners and shulker boxes, plus bone meal, lapis lazuli, cocoa beans and ink sacs.

For `Change all to same color!`, white counts on green mean left clicks. Amber counts
such as `1R` mean right clicks. Dark panes are already on target. The assumed forward
cycle is red, orange, yellow, green, blue, then red again. A right click goes back one
step. The helper compares all five totals, breaking ties by most panes already on target
and then earliest colour in the cycle. Three red, two green and two blue panes take
five clicks to reach blue, compared with six to reach red. The goal then stays: while you follow the counts it cannot
flip to another colour that costs the same. Only when another one saves more than two clicks, after wrong clicks, does it move.

### Values and triggers

These values clear when the board goes away.

| Value | Meaning |
| --- | --- |
| `dungeon.terminal_color_target` | Requested colour, e.g. `light_blue`. |
| `dungeon.terminal_color_left` | Highlighted items remaining. |
| `dungeon.terminal_color_total` | Remaining plus glinting items. |
| `dungeon.terminal_color_unknown` | Unreadable inner items. |
| `dungeon.terminal_same_target` | Cheapest colour. |
| `dungeon.terminal_same_clicks` | Total clicks remaining. |
| `dungeon.terminal_same_left` | Panes still needing clicks. |
| `dungeon.terminal_same_total` | Recognised cycle panes. |

Each trigger carries `terminal = color` or `terminal = same_color`.

- `dungeon.terminal_opened` gives `colour` and `total` on the first readable board per
  open, plus `left` for Color or `clicks` for Same Color.
- `dungeon.terminal_cleared` gives `total` and `seconds` since open the first time
  a readable board has zero left.
- `dungeon.terminal_reset` gives `done_before` when progress drops from positive to zero
  in the same visit. Color counts glints. Same Color checks for the loss of every pane
  of the previous target colour before choosing a new target.

Closing alone signals neither a clear nor a reset.

### Settings

Changes apply immediately to the open menu.

| Feature | Setting | Default | Effect |
| --- | --- | --- | --- |
| Color | `dim_others` | On | Darken other readable colours. |
| Same Color | `both_ways` | On | Use the shorter direction. Off recalculates the target and counts using left clicks only. |
| Same Color | `show_button` | On | Append R to amber counts. |
| Same Color | `dim_done` | On | Darken panes already on target. |
| Each separately | `floor7_only` | On | Allow F7, M7 and an unknown floor. |

### Not verified yet

Use `/sbu record` in F7/M7 phase 3 through both terminals. Check exact titles, spacing,
`!`, trailing spaces, all colour words (especially SILVER versus LIGHT GRAY), menu heights
and border ids. Check which item families appear on Color and whether clicked items glint.
A `dungeon.terminal_color_unknown` above zero flags a missing family. On Same Color check
pane ids, grid size, cycle order and whether right clicks step back. Check whether a wrong
click resets or closes the menu, whether each click reopens it, whether a final snapshot
arrives before close and whether `skyblock.island` reads `dungeon` in the boss room.

Separate work covers Melody (`dungeon-terminal-melody`), the HUD and
`activated a terminal! (n/7)` (`dungeon-terminal-hud`), times (`dungeon-term-times`) and
practice (`dungeon-term-practice`). Click blocking and prediction are excluded. These titles
stay outside `MenuTypes` and `TerminalMenu.Kind`.
The manager handles the `playtest.json` step.

<a id="personal-secrets-dungeonssecrets-353"></a>

## Personal secrets (`dungeons.secrets`, #353)

The dungeon panel shows **Mine** just below Secrets. `~14 · 37%` means an estimated
14 of the team's finds. The percentage disappears at zero. The row turns positive at
an equal share or better in a party and stays neutral otherwise. The party header wins
over counting members. Dead players still count, empty slots do not. Solo is the fallback.

Every five ticks during a run we check for a changed tab list. The first count sets a
baseline, so joining late gives nobody credit for earlier finds. After a rejoin
your count goes on, finds made while you were away count for the others, and a saved run is not saved twice. A decrease sets a new
baseline without undoing credits. Each increase uses the oldest recent local clues first,
one per secret, with at most 16 clues waiting for up to three seconds. Remaining finds
count for everyone else together. The tab percentage measures floor progress separately.

[Secrets](game/dungeons.md#secrets) include both halves of a double chest, dropped items,
Wither Essence skulls and bats. We check the direction of a SkyBlock item use against
nearby placed chests, trapped chests, player heads and optionally levers. A searched-chest
message cancels the newest pending chest click. A tagged bat death requires a recent left click
by you: Combat XP from the other mobs in the room would make a teammate's bat yours. Levers only suggest a possible pickup. They are not secrets themselves. Item
pickups have no direct signal, and a teammate's find after your click can look like yours.

Team Score stops scanning and starts a five-second wait for a personal summary.
With `SUMMARY_IS_PERSONAL = true`, a matching line settles your count up to the tab total,
removes the tilde and attributes the remainder to the party. This works even if Team
Score was missed. On timeout or leaving after Team Score we save the estimate. A reset
or exit without either end line saves nothing. The tracker stores the latest 20 counts
per profile and floor (newest first), best ever, and run and secret totals overall and
by floor. Estimates also enter history. The first run sets a best silently.

Enabled by default. Under `dungeons.secrets`, `hud` and `count_levers` default on.
The optional local line (`summary_chat`, off) looks like `Secrets: you 14 of 38 (37%) · F7 avg 11.2`
with `· new best` on improvement. `pb_alert` defaults off and plays a level-up sound
on improvement. Nothing is sent to the server or party. No API key, lookup or proxy.

### Values and rules

All IDs below start with `dungeon.`.

| Values | Meaning |
| --- | --- |
| `secrets_found`, `my_secrets`, `others_secrets` | Tab total, yours and everyone else's combined. Live attribution starts at the baseline. |
| `my_secrets_source`, `my_secrets_hud` | `estimate` or `hypixel`, and the row switch. |
| `party_size`, `my_secrets_share`, `my_secrets_fair` | Party size, your rounded percent of a positive team total, and team total divided by party size to one decimal. |
| `my_secrets_last`, `my_secrets_estimate_error` | Latest finished run on this profile and settled count minus estimate. Error is absent after an estimate-only finish. |
| `my_secrets_best`, `my_secrets_avg`, `my_secrets_session` | Current floor best and rolling mean to one decimal, plus session secrets across floors. |

Run values clear on reset or exit. A run where neither the tab list nor the summary was readable is not saved. When the summary has more
secrets than the tab list showed last, the summary counts. Tracker history survives exit and feeds the values
again on activation. `dungeon.secret_found` fires once per increase unit with running
`team`, text `mine` (`true` or `false`) and `kind` (`click_chest`, `click_trapped_chest`,
`click_essence`, `click_lever`, `bat` or `unknown`). Settlement does not replay finds.
`dungeon.my_secrets_final` fires once with `floor`, `secrets`, `team`, `party`, `share`
(zero for no finds), with `team` and `share` zero when the tab list was never readable, `source` and text `best` (`true` or `false`).

Individual teammate counts need party sync (`dungeon-secret-sync`) under the no-API
decision. A room counter would need a keyed action-bar pattern in `ActionBarState`
publishing room found and total values. Pickup evidence needs a platform event for an
item entity you collect. Treasure Hunter lifetime totals from the achievements menu,
a chime (`dungeon-secret-chime`), waypoints and room detection are separate work.

### Not verified yet

Use `/sbu record` through the entire results block solo and in a party of at least two,
ideally five. Open several chests holding a weapon, pick up an item, click an essence
skull, kill a bat, reopen a teammate's chest and flip a lever. Stand still while
teammates find secrets too.

- Measure the delay to tab `Secrets Found: n` and teammate finds inside the three seconds
  after your clicks to tune `EVIDENCE_WINDOW_MS`. Check the header, levels, ranks,
  emblems, `DEAD` and `EMPTY`.
- Compare the exact summary line with the tab and known personal finds. Check whether
  it exists, whose number it shows, the record suffix and whether failed runs include it.
- Confirm searched-chest wording, whether bats have tags and emit `MobDied`, and whether
  holding a weapon when opening a chest produces `ItemUsed`.

<a id="secret-chime-dungeonssecret_chime"></a>
## Secret chime (`dungeons.secret_chime`, #810)

Hear a short note for your own clicks and inventory gains, and for a secret bat dying nearby.
A lever can point to a secret behind a wall. It does not count towards Hypixel's secret total.

### Settings

| Setting under `dungeons.secret_chime` | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Listen during a dungeon run |
| `sound` | `game:block.note_block.chime 80% 1.6` | Sound, volume and pitch |
| `item_sound`, `bat_sound` | blank | Override the main sound for pickups or bats |
| `chests`, `essence`, `items`, `bats` | on | Switch each type off independently, including values and rules |
| `levers` | `opened` | Require the opening message within 1.5 seconds. Choose `all` for clicks after a short wait for rejection, or `off` |
| `in_boss` | off | Continue after boss entry (blood door on Entrance) |
| `mute_chest`, `mute_lever` | off | Mute positional chest opens or lever clicks during clear only. Harp notes and boss devices stay audible |
| `line` | off | Show a small line such as “Secret · chest” for 1.5 seconds |

Use `ping`, `level_up`, `bell`, `rare`, `warning`, `game:<id>`, `file:<name>` from the sound library
or `none` for silent tracking. Append volume (number or percent) and pitch. The sound board's mode and volume apply.

### Values and rules

The timer must be running. The first two seconds after activation or a new run ignore stale inventory updates.
A chest waits 1.5 times median ping plus 100 ms (200–800 ms, or 350 ms without samples).
A searched or locked reply cancels the latest waiting chest. A secret gain or harp within two blocks of
the centre can confirm it immediately. Otherwise it chimes unconfirmed at timeout. Delayed loot within
1.5 seconds of the click can still be absorbed. Adjacent chest halves share a chime. Heads and levers
also chime once per position per run. Revive Stones only confirm chests. Other items require a gain in
your inventory, including a matching name for Healing VIII splash potions. A refill from the sacks
(`/gfs`) is no find: the named item is ignored for half a second after its chat line, here and in room marks.

Bat deaths must be within eight blocks and have a bat within three blocks of the sound with 100 or
200 max health. If body tracking is unavailable, volume must be at most 0.2. Duplicate sounds at the
same spot within 500 ms are ignored. Hurt sounds never count. Team Score ends listening.

- `dungeon.secret_chimes` counts decisions this run. `dungeon.secret_chimes_confirmed` counts chests confirmed before timeout.
- `dungeon.secret_last_kind` gives `chest`, `trapped_chest`, `essence`, `lever`, `item` or `bat`.
- `dungeon.secret_chime` fires with `kind`, `confirmed` (text `true` or `false`) and `count`. Sounds within 150 ms share one playback. Every decision still reaches rules.

### Not verified yet

Use `/sbu record` for a full party run. Check whether chest loot enters inventory directly or needs
another step, whether teammates' pickups ever appear as local gains, the Healing VIII name and exact
lever replies. Measure searched and locked reply delays and check whether refused clicks emit
`BlockUsed`. A late rejection can miss the hold. Check the chest jingle's ID, location and who hears it.
Record bat death ID, volume and client max health, including the unverified doubled-health mayor case.
A nearby teammate's kill can chime because death sounds carry no killer identity.

Check normal rooms for decorative heads. All player heads currently count as essence, including Redstone
Keys. Distinguishing decorations needs placed skull textures in `BlockSeen`. A future action-bar reader
for `3/7 Secrets` could corroborate other types. Personal secrets could reuse these clicks and inventory
gains later. This feature adds no boxes, waypoints or room detection.

## Close chests by key (`dungeons.chest_close`)

One press of forward, back, left, right or jump closes a secret chest exactly as Esc does, through the screen's own close.
Off by default. `keys` set to `any` takes every key except Esc and the inventory key (they close it anyway), Shift, Ctrl,
Alt, the F keys and the keys for items (hotbar, drop, swap, pick).

It never closes anything by itself. It leaves alone:

- a key that was already held down when the chest opened,
- mouse clicks, so taking an item stays a click,
- a chest while an item is on your cursor, or while you type in the menu search,
- every menu that is not a plain chest (`Chest` or `Large Chest`, in any game language): reward chests, terminals and
  Spirit Leap. Outside a run it does nothing.

The key logic is `ChestCloser` in platform; the feature publishes `dungeon.chest_close_keys` for it.

**Not verified yet.** Whether the secret's item reaches your inventory without a click, and what happens to one left in the
chest. Closing by key does the same as Esc either way. The game test `chest_close` has not run yet.

## Room marks (`dungeons.room_marks`)

Start with an empty book. Stand in a confirmed room (`dungeons.rooms` may be off). Look at a
block and type `/sbu room add test`. The outline and name follow the room when it rotates
in a later run. Walls hide both, even with a global waypoint style. No card, alert or sound.
Changes go straight to the account-wide `saved` setting. Each room holds 24 entries and the
whole book holds 600, including tentative finds. A boss room holds 100. New finds stop at the limit.

### Commands

| After `/sbu room` | Result |
| --- | --- |
| Nothing | Count placed marks and known secrets here |
| `edit [room]` | Open the editor for this room, or for a named one |
| `warp [name]` | Mark the block you look at, up to 48 blocks away, as an Etherwarp spot. Without a block in sight it takes the one underfoot |
| `set <words>` | Change the mark at the crosshair or the closest within three blocks. Any words in any order: a colour (`red`, `#55ff00`), a marker (`edges`, `box`, `flat`, `name`), a size (`small`, `normal`, `large`), a kind (`note`, `etherwarp`, `chest`, `essence`, `lever`, `item`, `bat`), or `plain` for the usual look |
| `pack` | List the packs, which are off, and where new marks go |
| `pack use <name>` | Put new marks in this pack from now on, also after a restart |
| `pack move <name>` | Move the mark at the crosshair to a pack |
| `pack on <name>`, `pack off <name>` | Show or hide a pack |
| `pack copy <name>` | Copy one pack over all rooms |
| `pack remove <name>` | Delete a pack and its marks. Repeat within ten seconds |
| `add [name]` | Place or rename at the crosshair block, falling back to your feet. Names allow 24 characters |
| `remove` | Remove a targeted mark or the closest within three blocks, including learned spots |
| `clear mine`, `clear learned`, `clear imported` | Clear that source in this room. Append ` all` and repeat within ten seconds for every room |
| `copy [all]` | Copy placed and imported marks here or everywhere. Learned secrets stay private |
| `import` | Preview the clipboard locally. A new attempt replaces the preview, even on failure |
| `import confirm`, `import cancel` | Apply or discard the preview within 60 seconds |
| `import undo` | Take the last import back, also after a warp |

In a boss room `set` also knows its phases, the five classes, `always` (the whole fight) and `everyone`: see [boss rooms](#marks-in-a-boss-room).

A code starts with `SBU-DR1:` followed by URL-safe Base64 of zlib-deflated UTF-8 lines
`room|x|y|z|label`. As soon as one mark has a look, a kind or a pack, the code starts with `SBU-DR2:` and
each line goes on with `|kind|pack|colour|marker|size`, where empty means the usual one. Old codes and
old saves keep loading, and a plain book is still written the old way. Coordinates are integer blocks
relative to the blue clay, including Y. Limits are 64 KiB of text, 256 KiB unpacked, 600 lines and 20
packs. Unknown names, malformed rows and positions outside ±140 horizontally or −140 to 10 vertically
count as skipped. Existing blocks win. If any room or the book would overflow, nothing is added. No URL fetches.

An imported pack never joins one that holds marks of your own: it becomes `Route 2`, so removing it leaves
yours alone. A newer copy of a pack you imported before joins the first and adds what is new.

### A pack from Odin

Players may bring their own Odin waypoint packs ([decision](decisions.md)); we ship none. Copy a pack in Odin, or open its file in
`config/odin/dungeon-waypoints/` and copy all of the text, then type `/sbu room import`. A chat line says what is in it, with **Add
them**; the line after that has **Undo**. A link is never opened. Copying the whole file works up to 2 MiB.

| Odin | Here |
| --- | --- |
| `NORMAL`, `NONE` or no type | Note, with its title |
| `ETHERWARP` | Etherwarp spot |
| `SECRET` (or the older `secret: true`) | The chest, lever, item, bat or essence our own list has at that place, otherwise a note called Secret |
| Any other type | Note, and the chat line counts and names it |
| Color, filled, size of the box | Color, box or edges, small, normal or large |
| Depth check off (seen through walls) | Not taken over: our marks never show through walls |

The rooms are matched by name; Odin's list of 140 names and ours are the same (compared 2026-12-28). Waypoints in other rooms are left
out and the line names those rooms. The pack is called `Odin` and has limits of its own, 60 marks a room and 3,000 in all, so it never
takes the room of your marks and finds. What does not fit is left out and counted. `/sbu room pack remove Odin` works as for any pack.

Odin counts blocks from the same terracotta corner, but saves the world's height, and ours count from the roof. So these marks wait
until you stand in the room, then keep the right height for good; they cannot be copied before. **Not checked live:** in rooms longer
than one cell Odin assumes the first possible direction, while we read the terracotta. If such a room can be turned around, its marks
sit on the wrong side there.

The reader is our own; the format is that of Odin's `DungeonWaypointConfig.kt`.

### Packs, looks and the editor

A mark you place starts in `Mine`, one from an old code in `Imported`. The editor (the one behind
`/sbu waypoint edit`) lists the room by pack. A click on a heading turns that pack on or off everywhere.
Name, kind, marker, size, colour and pack change at once; an empty colour goes back to the kind's own.
Learned secrets stand under `Found`, where they can be deleted but not restyled.

A placed mark with a secret's kind goes away when that secret is taken, like a learned one, and is drawn
once when both exist. Small markers reach the top face of the block, so they also show on a solid one.

An **Etherwarp spot** is a small tile on the block to land on. While you sneak with an Aspect of the Void or
End that has Etherwarp, or hold an Etherwarp Conduit, it becomes a filled block with its name and distance,
up to 61 blocks away. Blocks in front still hide it. Whether a landing would work is the job of
`combat.etherwarp`, not of this mark.

### Marks in a boss room

From the boss's first line to the end of the run, `/sbu room` works on the boss room: `Floor 1 boss` to `Floor 7 boss`, where a
master floor shares the room of its normal floor. The rooms never rotate, so these marks are world coordinates. We ship none:
no open source has good places, and we do not guess them.

- **`/sbu room add Healer spot`** marks the block you look at (or your feet) for the phase that runs now.
- **`/sbu room set healer`** makes it one class's mark, `set tank storm red` changes class, phase and look at once, `set always`
  shows it in the whole fight, `set everyone` for every class.
- **Editor:** `/sbu room edit Floor 7 boss` works in any dungeon and has a Phase and a Class for each mark.
- **Packs and codes** work as in rooms. A line in a code gets `|phase|class` only when a mark has one. An older version skips the
  boss marks of a code and takes the rest.

| Floor | Phases |
| --- | --- |
| 1, 2 | `first`, `second` |
| 3 | `guardians`, `professor`, `ultimate` |
| 4, 5 | none, the whole fight |
| 6 | `terracottas`, `giants`, `sadan` |
| 7 | `maxor`, `storm`, `terminals`, `goldor`, `necron`, and `dragons` in M7 |

A mark goes with its phase. Walls hide it. The phase comes from the boss's lines (`BossRoom`, the cues of the splits), survives a
disconnect, and does not need the splits card. Your class comes from the team list; while it is not known, the
marks of all classes show. Nothing here counts as a secret, is learned, or joins a route. Not checked live.

### Secrets from the first visit

`built_in` (on) marks 470 places in 122 rooms (chests, essence, items, bats and the levers that open something) as soon as
the room and its rotation are known. The list (`data/dungeons/secrets.csv`) holds room, kind and position only. It is **not
checked live**, and levers may be missing. The other 18 rooms have no secrets by the room table. Apart from Golden Oasis (two more here) every room
has as many places as that table counts; a test keeps it so. One find of yours replaces one place from the list, two chests
side by side are two secrets, and the list
is never saved, copied or counted as yours. Rooms nobody has entered are not named or marked.

Golden Oasis, Redstone Crypt and Redstone Key also mark the **Redstone Key** and the block it goes on. Placing it is the secret, so
only that block counts as left. A key is never learned as Wither Essence, and one that an older version saved is ignored there.

When the **action bar** shows all secrets of the room as found (`6/6 Secrets`), the marks, the line and the count left are done,
whoever found them. The count is used only if its total fits the room, and not in the first 1.5 seconds after a door, when it
may still be the last room's. Which chest a teammate opened is not known until you click it, so while some are open its mark stays.

### The way from secret to secret

`route` (on) leads to one secret at a time. Its dots are filled where you walked it before and hollow where it was worked out:

- **Around walls from the first visit.** The mod reads the blocks of the room you stand in, and of no other: where one can
  stand, steps and jumps up one block, drops of any height, jumps over gaps of up to three blocks, ladders, water and doors that stand open.
  A closed door or gate is a wall: Hypixel's maps let no hand open them (assumed for dungeons, not played).
  From that it works out the way to every open secret, about one to two seconds after the room and its rotation are known, two and a
  half to three in a 2x2, an L or a 1x4 (`RoomSprintTest`, made-up rooms), up to five in a crowded 2x2. Dots keep their place in the world while you walk along them. Until then a faint line gives the direction as far as you can see it, which turns to another secret
  when you walk towards that one; it stays so for the whole visit if the blocks cannot be read. A wall that opens is noticed and the ways are worked out again. Should the hook for changed blocks be missing
  (`/sbu status`), the room is read again every five seconds instead.
- **Through a wall** (`break_walls`, on): with a Dungeonbreaker in your inventory, a way may go through a few plain blocks
  when that is much shorter. The next blocks to break stand in one frame with their number ("Break 3"), red when too few charges are left. Walls hide the frame like any other mark. Chests, levers and other blocks that
  the tool cannot break are never part of it. Nothing is broken for you.
- **No way there** (a hidden wall, a closed gate, a ledge): the hollow dots end at the closest place you can reach, and a faint
  one points on from there. It does not know which wall breaks or which lever opens it.
- **Walls hide all of it**, the faint lines and the name of the secret too: the game does not show what is behind a wall
  ([rule 3](research/hypixel-rules.md#5-design-rules-derived-see-architecturemd-10)).
- **Your own ways.** While `learn` is on, the mod remembers how you went from a door to a secret and from secret to secret, and
  keeps the best of each, up to four ways per secret and 24 per room. So a room gets a complete way over many visits, also when a teammate took
  half of it. Coming back to a place cuts everything since, so fights and wrong turns drop out, also at 500 speed. Your way is
  followed when it passes by and is about as short as the worked out one (15 % and four blocks more at most), or when there is no other.
- **Warps and pearls** in your own ways show the block to land on as a small tile, from where you clicked. Only the next one has a name:
  `Etherwarp` (more than 13 blocks), `Warp` (Aspect or Wither Impact) or `Pearl`. A chain counts hop by hop. The worked out way never
  suggests them.
- **Order.** The shortest round over the open secrets by blocks to walk, for up to ten secrets exactly. Before the ways are known it
  is a guess from the distance. A secret nobody can reach now comes last. The goal only changes for a clearly better one.
- **Levers** are marked but are no goal, as nobody knows what they open. One exception: no way leads to a secret, and each time
  you went there you came from a lever that is still up. Then the line leads to that lever first.
- **Taken by a teammate.** When the action bar counts more finds in the room than your own, four seconds beside a secret (in reach of a
  hand, which is where the line ends) without
  taking it lead on to the next; the wait begins anew with every find. Its mark stays. While the action bar says that nobody else
  found one the line stays, so a fight beside a chest skips nothing. Without a count it takes ten seconds. A chest that answers
  `This chest has already been searched!` to your click is done at once: its mark goes and the line leads on. Which secret the teammate
  took is a guess: the one you stood beside may still be there.
- **Nothing to lead to** (no secret known, all taken, a green room): the blocks of the room are not read.

What breaks a way: a leap to a teammate or a lag jump (the next one begins in the middle of the room and only fills a gap), your
death (nothing counts until your next secret) and leaving the room.

Not covered: diagonal jumps over gaps, jump boost, trapdoors, and gaps that only high speed can cross. Ways do not avoid traps or mobs.
An item counts as reached from two and a half blocks away, the others from where they can be seen and clicked.
Everything was tested with made-up rooms, nothing was played live: 120 random rooms where every way found is held against a plain
search over the blocks and a body pushed along each line (`RoomWalkFuzzTest`), 40 visits where walls, secrets, rooms and loaded
ground change in the middle of a search (`RoomWaysFuzzTest`), and 1,000 random visits for the ways you walk (`RoomRouteTest`).

The line waits while the [speedrun role](#speedrun-roles-dungeonsroles) leads to another room, while
[door keys](#doors-and-keys-dungeonsdoor_keys-372) lead to a door you can open, and while a line you asked for
leads. It ends in a green room and in the boss fight. The mark of a secret that a teammate took stays until the action bar shows all as found, the room turns green, or you click the emptied chest.

| After `/sbu room route` | Result |
| --- | --- |
| Nothing | Secrets your own ways lead to here, and the length of the shortest to each together |
| `copy [all]` | A code (`SBU-RT1:`) with the ways of this room, or with all |
| `import`, `import confirm`, `import cancel` | Look at a code, then take or leave it. Taken ones replace yours for that room |
| `remove [all]` | Forget it; `all` needs a repeat within ten seconds |

A row is `room|own or imported|steps`, each step one letter and three numbers in base 36, at most 72 steps. A room has one row per
way, beginning with the secret it starts at, if any. A longer chain from an older version is split when it is read.

### Locked chests

A chest that answers `That chest is locked!` to your click keeps a red outline and the word **Locked** (`locked`, on). It still
counts as an open secret, but the way leads elsewhere. The mark goes when a lever you pull in that room opens something, when the
chest opens for you, or with the run. A teammate's lever is not told to you, so then the mark stays until you try the chest.

### Settings and learning

`enabled`, `placed`, `secrets`, `learn`, `hide_taken` and `locked` default on, `mark` ([marks](marks.md)) as an outline.
`range` defaults to 32 blocks (8 to 64). [Customization](customization.md#room-marks)
lists the values and triggers. Learning uses the secret chime's decisions independently during
clear. Up to eight finds wait for rotation in the same room. Adjacent chest halves at the same
height count once. Heads and levers match exactly, and a lever needs the opening message.
Items use your feet at pickup, ignoring loot within three blocks of chests. Items within three
blocks and bat deaths within eight match the nearest spot. Both need two runs before they get
a smaller outline. Each spot counts once per run, including after rejoining. A green map room
hides all learned spots. Boss entry and Team Score clear the display.

### Not verified yet · needs recording

Record the same room in two rotations. Check the clay corner, roof height and delay until
rotation resolves. Check item and bat distances. A nearby teammate's bat can be learned.
Decorative player heads can register as Essence. Check that the action bar's count ends the round.
Golden Oasis shows two more than the table counts, and Stone Window may have an item where we mark one of two bats.

### Not in this run

Odin or Skyblocker imports, an edit mode with mouse and keys, sizes as numbers,
superboom and stonk spots, places where a Prince may stand (nothing tells whether one is there), room preview, boss room marks and party sync.

## Secret Tracker (`dungeons.secret_tracker`, #1369)

Use the game's Secret Tracker item: its particles give the direction and its chat line the distance, together the place. The
mark shows through walls, because the item itself just told you. When a secret we know lies within four blocks, the mark sits
exactly on it and carries its kind. It goes away once that secret is taken, within three blocks, after two minutes, in the boss fight and on
"There are no missing secrets near you!". `dungeon.tracked_secret` is the distance.

Chat lines and particles as SkyHanni reads them live. **Needs a recording:** the length of the trail and how far off the mark is.

## Spirit Leap (`dungeons.leap`, #380)

Spirit Leap and Infinileap keep the vanilla menu visible. Click the real head to leap.
The card beside the menu shows ready teammates over everyone listed, then one row per
named head with class, level and status. Class tints and letters identify the same heads
in their original slots. A missing tab match gets `?` and stays in the list.

Lore takes priority over the tab. Offline (`OFF`) wins over dead (`DEAD`), and both
dim the head. The last known class and level survive a death. A death message starts
the timer and a living tab line clears it. Wither key pickups count per player. A door takes
a key of whoever opened it. If they hold none, it takes one whose finder no line named, else
the one held longest, because any teammate can use any key. The Blood key stays with its last observed holder until the blood door opens.
These are estimates from observed messages. A confirmed leap marks the last target.
Changing floors or starting another run clears the history.

SkyHanni and Skyblocker replace the menu and click slots for you. Skyblocker can also
announce a leap in party chat. Our Hypixel rule permanently excludes click, key and chat
shortcuts. We never hide, replace or close the menu, or send a leap announcement.

**Two lines for each player.** With `tall` (off by default) a name stands on its own line in the colour of its class,
and level, room and keys below it. The names of players you cannot leap to are grey.

**Who is where.** While the [dungeon map](#dungeon-map-dungeonsmap-954) knows the teammates, each ready row ends with the
room and a rough distance, like `Altar ~60 m` or `Same room`: a name you have learned by entering it, else its kind, else the
distance alone. Below the list stands the same map with faces and names. Both come from the held map only, are read again once a
second, and are missing in the boss room and while the markers cannot be matched to names. The menu's own heads are the
icons to click, so the list has none. Class glow in the world and teammate ability readiness are left out.

### Values and rules

- `dungeon.leap_targets` counts ready heads only while the menu is open.
- `dungeon.last_leap` is the last confirmed target name this run.
- `dungeon.leap_menu_opened` fires once on first contents with `ready`, `dead` and
  `offline` counts.
- `dungeon.leaped` carries `player`, `class` (lowercase id or `unknown`) and `seconds`
  (elapsed run time, or -1 without a timer).

### Settings

Enabled by default in dungeons. Under `dungeons.leap.`, `panel` and `slots` switch
the two displays independently. `chips`, `dim_unavailable`, `keys`, `deaths` (elapsed
time), `rooms` (room and distance), `map` (the map below the list) and `last` also default on. `slot_level` adds the level (`M42`). `numbers` takes
priority and prefixes the row position (`1M`). Both default off. Numbers are labels only.

`sort` defaults to `class`, breaking ties by name with unknown classes last.
`ready_first` groups available players first, then uses the same ordering within
each group. `menu` follows slot order. `class_order` defaults to
`healer,tank,mage,archer,berserk`. Unknown and repeated entries are ignored.
Missing classes follow in default order.

### Not verified yet

Use `/sbu record` through one run with several Spirit Leaps and one Infinileap.
Include key pickups, a death, a leap menu with a dead teammate and another after
a disconnect. Check both titles and slot counts, head colours and prefixes, full
alive/dead/offline lore, whether your own head appears, tab emblems and level brackets,
`DEAD` and `EMPTY`, how quickly a revived member returns, and the confirmation chat
line. Check panel fit with the map below and slot readability at GUI scales 2 and 3.
Compare each row's room and distance with where that teammate really is.

## Leaped to you (`dungeons.leap_count`, #1457)

In the F7 and M7 boss, while you hold a spot, the **Next** card says "Leaped to you 3/4" and below it who is not here yet. Once
all living teammates are here, one line says so (`alert`, on; `sound`, off). SAFE, on by default.

- There is no list of spots. Somebody has come when they stand within four blocks of you and were more than twelve away, or not
  to be seen, one read before. Whoever already stood beside you counts too. So it works at any place a party agrees on.
- It begins with a leap to you while you have stood still for a second, and ends when you go more than eight blocks away,
  15 seconds after the last arrival, or three seconds after the last one came. Your own leap never counts as theirs.
- Ghosts are not waited for. Nothing says where a missing teammate is: the game only sends players near you.

Needs the copilot, not the team card. Value `dungeon.leaped_to_you`, trigger `dungeon.all_leaped`. **Not verified yet:** no
live run. A teammate who warps to you with an Aspect of the Void looks the same as one who leaps.

## Teammates (`dungeons.teammates`, #392)

The Team card sits just left of the sidebar in a dungeon. While the [dungeon map](#dungeon-map-dungeonsmap-954) says what everybody
does, it only comes before the start, for a missing or doubled class (never when you are alone), and while you hold the details key. It counts living players and
shows each member's class, level and health. It stays while somebody is dead or low, while a class is
missing or doubled before the start (for a Healer too); otherwise it shows for ten seconds
when the party, a death or a revive changes. Health moving does not wake it. Before the first health rows or elapsed
time, it flags missing and doubled classes. A unique class doubles its positive bonuses.
Missing classes require a complete tab roster with known classes. Spirit Leap and this
card use the same roster reader, so a ghost keeps their last known class and level.

Other players' percentages compare current health with the **highest reading seen since
the run began or their last revive**. Their true maximum is unknown. Below a peak of
1,000 the card waits for three readings. If you first see someone injured, the estimate
can be too high. Your own percentage uses your reported maximum. The card identifies
you by elimination when all other names appear in the sidebar, or immediately when solo.

A death starts a timer. Chat, tab and sidebar evidence count once, with chat setting the
death time when available. A revive message or a return to health or class ends the
timer. A tab member missing from the sidebar for over five seconds while others remain
is provisionally offline. This heuristic never applies to you. Ultimate cooldown and
revive-stone readings require lines immediately following the member in tab order.
The ready badge uses the cooldown, and seconds the tab shows appear as `Ult 17s` (UNVERIFIED: no reference shows that form). The ↺ count tracks observed revivals.

### Outline and distance

A living teammate you can see gets an outline in their class colour. Walls hide it: it never
shows where someone is behind one. The card adds whole metres, for example `· 12 m`, only
while there is a clear line from your eyes to theirs, and then shows health as a percentage alone. Real players are matched by name with
the team, so strangers and NPCs get nothing. Bodies are read only while a living teammate
exists, distances on every second read, and a distance change never wakes a resting card.

### Values and rules

Under `dungeon.`, use `team_size`, `team_alive`, `team_dead`, `team_low` and
`team_deaths` (all deaths this run). `team_lowest` and `team_lowest_percent` pick
the lowest known living percentage excluding you. `team_my_class` is your class id.
`team_missing_classes` lists missing ids separated by commas and clears when none
are missing or the list is uncertain. `team_card` and `team_in_sight` supply the HUD view.

All three triggers include `player` and `class` (id or `unknown`).
`dungeon.teammate_low` adds `health` and `percent` even with alerts off.
`dungeon.teammate_died` adds `self`, that player's `deaths` and run `seconds`
(-1 when unknown). `dungeon.teammate_revived` adds `self`, `dead_seconds` and
`by` (empty if unknown).

`dungeon.team_mage_reduction` is the percent a Mage's class takes off item cooldowns, absent unless you are the Mage:
25 plus half the class level, that half doubled when you are the only Mage (Odin's formula).
[Item ability cooldowns](everyday.md#item-ability-cooldowns-308) use it.

### Settings

Under `dungeons.teammates.`, `enabled` and `hud` start on. Turning off just the
card keeps rules and alerts active. Turning off `enabled` ends card, outlines and alerts; who is in the team, alive and
of which class stays known to the Next card, the map, roles and the boss guide (`TeamReading`). `chips` shows class letters in place of the class name, `levels` adds levels,
`show_self` includes your row, `outline` and `distance` control the section above, `death_timer` shows ghost age, `deaths` shows ☠ counts
and `class_hint` shows the pre-start advice. All start on. `meters` adds health bars
and starts off. `sort` defaults to `class` in Spirit Leap's default order. Choose
`health` for lowest first with ghosts last, or `tab` for roster order.

`low_alert` defaults to `healer` (only when you play Healer). Choose `always` for
all classes or `off` for silence. Another player dropping below `low_percent`
(35, range 5–90) can alert once. They must recover ten points above the threshold
and drop again, with at least `low_cooldown` seconds between alerts for that player
(8, range 2–60). Rules use the same limits. `low_sound` adds a ping and `death_alert`
shows a local death line. Both start off.

### Not verified yet

Use `/sbu record` from a missing-class lobby through a four- or five-player F3 or
higher run. Capture heavy damage, a death, a Revive Stone or Healer fairy revival
and a disconnect if possible. Check class brackets, level spelling, health separators
and suffixes, whether ❤ survives cleaning, `DEAD`, whether your row is omitted and
whether rows persist in the boss room. Compare disconnects in both lists. Check revive
wording and variants, and whether `Ult Cooldown` and `Revives` belong to each member
in the order the reader delivers. Compare estimated percentages with the green,
yellow and red bands to tune the default. Correct wording in the data repository.

Check too that outlines and distances fit in a real room and that nothing shows through a
door or wall. Glow through walls, beams and directions to unseen teammates are left out on
purpose. Which room a teammate is in is said by the dungeon map and the Spirit Leap list. Finder comparisons (`dungeon-party`) and teammate secrets
(`dungeon-secret-sync`) are separate work. No Hypixel API lookups for class XP or
Catacombs levels. This feature never opens menus, clicks, sends party chat or makes
automatic callouts to the server.

## Starred mobs (`dungeons.starred`, #399)

**Icons before the star (2026-12-30).** Tags now begin with the icons of a mob's types: `\uE084 ✯ Zombie Soldier 302.5k❤`. The
pattern wanted the star first, so no starred mob was known on the live server until Marc's F5 run showed it; that run now counts
more than 100. The game writes star, name and health over each of them, so our outline comes without a second text, except
"Last ✯". A miniboss is a figure like a player, and the game says of none that it died: one that stood within 16 blocks and is
gone while the player is still there counts as killed.

On by default, rated SAFE. The Starred card shows the number of nearby starred mobs,
the nearest miniboss in range with its current health, and starred and miniboss kills
this run. A warning colour marks a nearby miniboss. Its first approach gives a local
two-second notice once per entity ID. Nothing goes to the server.

**Last ✯** means exactly one star remains in the current read within range and a
different starred mob died less than 60 seconds ago inside that same radius around
you. Walking away from a group or spotting a lone mob alone is insufficient. The
last star in a normal room or a miniboss can yield a Wither or Blood key and blessings.
The radius can cross room boundaries or miss distant mobs, so the hint cannot
guarantee a drop or a room clear.

Tag names take priority in this order — Lost Adventurer, Angry Archaeologist,
Redstone Warrior, Shadow Assassin, King Midas and Frozen Adventurer all count as
minibosses, then comes Fel, then the leading ✯ in the raw tag, then your danger
rules. Each mob counts once. A visible tag alone can count and give a miniboss
notice. Only a reported body gets an outline or health label. Neither draws
through walls and there is no glow. Mimic, Prince and bat notices stay with
`dungeons.special`.

**Sleeping Fels** lie on the floor as a head. One in sight within `range` gets the
same outline in the Fel colour and the words **Fel · asleep**, under the `fels` switch.
Walls hide it like every mark here. When the head goes, the mark stays for up to a
second as **Fel** until the standing Fel is drawn with its own mark. That bridges the
gap in between, and one Fel does not get two marks. A sleeping Fel is a mark only: no
star, no kill, no part in **Last ✯**, no alert, trigger or card.
The head is known by its skin, from [Skyblocker](https://github.com/SkyblockerMod/Skyblocker)'s
`HeadTextures.java` (LGPL-3.0-or-later, commit `a82a6ab4`, `fel_head.LICENSE.txt`).

**Secret bats** in sight within `range` get the outline of a starred mob and the word **Bat** (switch `bats`). They have no name tag, so we look for
bat bodies with 100 health, or 200 under Derpy. The bats of a Spirit Sceptre have less. A mark only: no star, kill, alert or trigger.

### Values and rules

- `dungeon.starred_near` and `dungeon.starred_last` give the current count and hint
  condition. `dungeon.miniboss_near` is the closest name and clears when none is near.
- `dungeon.starred_kills` and `dungeon.miniboss_kills` count observed deaths regardless
  of who landed the hit. Missing IDs expire after 10 seconds. Another run or floor
  resets the count, a disconnect does not.
- `dungeon.starred_killed` gives `kind`, `name`, `kills` for that kind and `last`
  immediately before death. Kinds are `starred`, `miniboss`, `fel` and `danger`.
- `dungeon.miniboss_seen` gives `name`, `distance` in blocks and `health` when known.

### Settings

Under `dungeons.starred.`, `outline`, `minibosses`, `fels`, `bats`, `last_hint`,
`hud` and `alert_miniboss` start on. The optional notice `sound` starts off.
`range` defaults to 24 blocks (4–64) for counts, the nearest miniboss, notices and sleeping Fels.
`danger_names` takes comma-separated exact names ignoring case. `danger_health`
matches known maximum health at or above the threshold (0 disables it, up to
1,000,000,000). Both start inactive. Set `color_starred`, `color_miniboss`,
`color_fel` or `color_danger` to RRGGBB or AARRGGBB. Empty or invalid entries
use gold, pink, violet and orange respectively.

### Not verified yet

Use `/sbu record` through a full F3+ run. Check the star glyph and placement,
each miniboss name and ✯ or ☠ prefix (possible second outline from
`combat.boss_highlight`), the Shadow Assassin tag during invisibility, the
Fel tag after waking, whether dungeon deaths produce `MobDied`, and how well
24 blocks fits actual rooms.

Sleeping Fels are not checked live either. Find one and look whether its stand carries
the skin as a head item, whether the box sits on the head (it is tall enough for a
full-size and a small stand, because the read does not say which it is), whether the
mark reads well in a dark room, and whether one second bridges the waking.

The bats' health agrees with SkyHanni's `MobFilter.kt` (100 for a secret bat, 6 for a sceptre's) and needs the same live check. Outside this work are a crosshair line, room counts
from `dungeon-map`, Livid finder, boss-phase mobs, a sound-based Shadow Assassin
jump warning and changes to `combat.boss_highlight`.

## Crypts left (`dungeons.crypts`)

Behind the crypt count on the dungeon card: **Crypts 2/5 · 3 here** in a room that has some, and once Blood is done
**Crypts 2/5 · Altar 3** for the nearest room you have been in with some left. It ends at five, which is all the score counts, and in the boss room.

How many a room has comes from the room list (Odin, BSD-3-Clause, `rooms.csv`), so one of [Dungeon rooms](#dungeon-rooms-dungeonsrooms), room marks or rare rooms has to be on. Nothing is said about
a room before you stood in it, and no crypt is marked: the only list of places we know is GPL. A crypt opened while you are in a room
with crypts counts as one of them, so with a team the rest can be off by one or two. A disconnect keeps the rooms.

Rules read `dungeon.crypts_here` (0 in a room without any) and `dungeon.crypts_room`. Both are absent when no more crypts are needed.
Not verified yet: the room list's numbers against the game (`Admin` has 34), playtest step `blood_camp`.

## Shadow Assassin jumps (`dungeons.shadow_assassin`)

Enabled by default in the Catacombs, rated SAFE. This covers the jump warning
listed under Starred mobs. The server sends world-border settings that vanilla
uses for its warning tint. When a full reset carries warning time 10000, we
show "Assassin behind you" for 1.5 seconds and play a warning sound. The cue
comes from the packet. We never locate or reveal an invisible mob.

### Values and rules

Ignore the first three seconds after joining, changing island or switching
servers. Merge resends within 1.5 seconds of the last counted jump. A single
boss-room rule applies on every floor from boss entry to run end or reset,
replacing SkyHanni's floor 3 exception.

- `dungeon.shadow_jumps` counts jumps this run, including unseen jumps muted
  by the sighting check. Run end, island, server, profile and fresh connection
  changes reset it.
- `dungeon.shadow_alert` is true for 1.5 seconds after a title or sound,
  then absent. Both values disappear outside dungeons or when disabled.
- `dungeon.shadow_jump` fires once per counted jump with `floor`, `jumps`,
  `seen` and `alerted`. No names or coordinates are included.

### Settings

Under `dungeons.shadow_assassin`, `title` starts on and `sound` defaults to
`warning` (use `none` for silence). Turn on `boss_rooms` to allow boss cues.
Turn on `require_seen` to warn only after a sighting within the last 30 seconds.
Both switches start off. Every ten ticks we check for an assassin within
`range` blocks (32 by default, adjustable from 8 to 64).

### Not verified yet

Record F3+ runs to confirm whether each jump sends warning time 10000 on
initialization only to its target and measure milliseconds before the hit.
Check for the same value on join, death and boss transitions. Check whether
delay-only updates ever carry it (recorded and ignored) and whether the tag
remains in the mob list during invisibility, which affects `seen`.

### Not in this run

No marker, outline, direction arrow, distance, HUD card or dodge advice.
Kuudra and other border uses are outside this feature.

<a id="ice-fill-dungeonsice_fill-issue"></a>

## Blood room (`dungeons.blood`, #438)

The Blood card starts on the door. The Watcher's greeting is the zero for everything after it, however long the
door was open before. All times below are server ticks: a count of every [heartbeat](game-state.md#server-heartbeats-503),
or the world counter and heartbeat windows when that is not available. When neither is, our own clock goes on
from the last known tick, and the times say so with a wider margin.

**Only near the room.** More than 28 blocks away the card, its count of mobs and its calls rest: nobody can count or kill them from
there. The Next card says when to go back.

**What the Watcher does, and what the card says.**

| Phase | Card |
| --- | --- |
| Door open, no greeting yet | Wait for the Watcher |
| He fetches the first mobs, which must live | **Kill in ~12s**, **Next** with the next three mobs, **Mobs out** 3/~16 |
| He is quiet although his time is up | Wait for his line |
| "Let's see how you can handle this." | **Kill in 2.1s**, then the title **Kill blood** a little early |
| He works again | **Next** and **Mobs out** |
| "That will be enough for now." | **Kill the rest · 5 left**, the usual end |

**When to kill the first ones.** The first room on a floor counts to 410 ticks after the greeting (Odin). On some floors he
talks longer, and mobs killed before his line spoil the skip, so the call never comes before the line. Without any line it comes
after 36 seconds, the latest move in the table of OdinLegacy. From the second room on we count to this floor's own time: we watch
the Watcher stand still, say his line and set off, and keep the median of the last ten rooms. If his line comes so late that less than two seconds
would be left, the shortest pause seen there is used. The call is dropped once he works again.
[Players' advice](https://hypixel.net/threads/how-to-consistently-dialogue-skip.5775146/) (2024) is the same: let the first four live, wait for this line, then kill.

**Each head.** A head counts from its first step inside the Blood room, or within `radius` of the Watcher while the player has not
stood in the room. Before the line it flies 16.1 blocks in 78 ticks, after it 11.9 in 38 (Odin). Once two rooms on a floor agree on other numbers, those are used.
The stop lies on the line from its start through its latest place, so it gets better with every look. The time counts from the first step, and the place corrects it: a head
further on than the clock says started earlier, one that lags more than four ticks behind was held up. So a stall or a lost packet moves the
time instead of ending the flight. Marks read `1 · 1.9s ±0.2s`, numbered by which mob stands up first. The margin is 3 ticks (OdinLegacy: flights vary from 37 to 41),
more for a head first seen on its way, without the server's clock, or after lag. A head has landed when it disappears late in its flight or lies still for ten ticks.
All marks respect walls, and nothing is drawn for a head we no longer see.

**How many.** 9 in the Entrance and one more per floor, "9 + (floorTier)" as a Hypixel developer wrote on 2026-10-06
([wiki](https://hypixelskyblock.minecraft.wiki/w/The_Watcher)). Odin and others read the boss bar as 8 plus the floor, so the total has a `~`.
**Mobs out** is the larger of his summon lines and the heads seen flying. After spawning ends, **Mobs left** counts living tags in the
room (or around the opening position), without the Watcher and known teammates.

No class, Mayor perk or item is known to change his pace. Hypixel sped up his spawning and talking on
[2026-09-30](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/September_30), for everybody. Odin's numbers are from December 2026.

The profile tracker `dungeons.blood` keeps ten successful rooms per `<floor>.history`, separating Entrance, normal and Master
floors. Rows from before 2026-12-24 timed the first landing instead of the Watcher, which never worked: the first mobs stand before his line. Only
their clear time still counts. Failure, a profile or floor change and a new run discard an unfinished room. A disconnect keeps it.
Only Callouts announces spawn end and clear. Splits keeps the segment bests. The card stays for five seconds after success.

### Values and rules

All values start with `dungeon.blood_`. `phase` is `open`, `spawning`, `spawned`, `done` or
`failed` and clears on reset. `seconds` counts from the greeting, `summons` and `left` are counts,
`move_delay` (greeting to his line) and `lag` are seconds, `kill_in` clears when the first mobs may be killed and
`done_in` counts down to the floor median, stopping at zero.

| Trigger | Fields |
| --- | --- |
| `dungeon.blood_move` | `delay`, `lag`, `predicted` in seconds (zero without a prediction), `source` learned/default/none, `timing` server/client |
| `dungeon.blood_kill_now` | `wave`, `source` |
| `dungeon.blood_cleared` | `floor`, `seconds`, `spawn_seconds` (zero if missing), `summons`, `predicted_error` in ms when we saw him set off (positive means later than we said) |

### Settings

Under `dungeons.blood.`, `enabled`, `hud`, `marks`, `announce`, `alert_kill` and `learn` default
on. Turning learning off preserves existing predictions without saving more. `sound` adds a
ping to the title (off). `lead_ms` defaults to 250 (0–2000), `radius` to 20 blocks (8–40).
`color_stop` takes RRGGBB or AARRGGBB, empty for blue. Enter a floor such as `F7` in
`reset_floor` to erase just that history. The field clears itself.

### Not verified yet

Playtest step `blood_camp`. Use `/sbu record` standing in Blood on two floors. Check exact Watcher wording and order,
whether “handle this” occurs every run and when, on which floors it comes after 410 ticks, whether he stands still for a second
around it, unnamed head visibility during travel, stop distances and times before and after the line, his name tag,
dungeon `gameTime` packet rate, mobs per floor and whether `MobDied` fires for Blood mobs. The simulations in `BloodMotionTest` prove
the arithmetic (four rotations, both speeds, 37 to 41 ticks, lost packets, a stall), not Hypixel's numbers.

Outside #438 are shipped defaults per floor (need recordings), the Watcher's boss bar (the api does not read boss bars), skin hash
identification, predicting the next case from the Watcher's position, Wandering Soul alerts,
party sharing and changes to Callouts or Splits. No blood skip, automated input or server messages.

## Ice Fill (`dungeons.ice_fill`, #423)

Enabled by default in dungeons, rated SAFE. While the tab lists Ice Fill as open,
the feature looks for connected ice floors in the radius-12 block scan. It accepts
3×3, 5×5 and 7×7 squares at least half covered in ice. Gaps and non-air blocks
above the ice are obstacles. Aligned floors one level apart give the direction
of travel. With just one floor, approach the middle of the entry edge to give
the solver the best indication of which way to go.

Follow the brighter steps and the outline on the next tile. Slow down at
`turn` labels so a corner doesn't register as a diagonal. Positions are read every
4 ticks: tiles you ran over in between count as taken, until the ice shows another way. The route covers
each open tile once and ends at the opposite middle tile. The solver checks
chessboard colours and connectivity and stops after 200,000 search steps.
With a way found it looks on for one with fewer turns.

In the known room (`dungeons.rooms`) the three squares, their entry and their exit are exact
and nothing is searched. A square with a whole row still missing is left out until it has loaded. On the 15 squares Odin has recorded ways for, in all four rotations,
ours have as few turns or fewer, except the emptiest 7×7 (18 or 19 turns, 16 are possible).
Opposite middle tiles have the same colour, so a complete route needs an odd
number of walkable cells. A full 3×3 or 7×7 also has the wrong colour counts.

Packed ice and your own footsteps count towards progress. A wrong turn
starts a new search from your feet. Stepping off clears local footsteps,
and a drop in the packed count starts a fresh attempt. After leaving a
completed board, only the first step previews the next one. All marks
respect walls. Nothing moves the player, clicks, presses keys or sends
anything to the server.

If the block above a tile is unknown, the solver assumes that tile is open.
The card says **Obstacles not seen** and a `?` marks the entry on a tentative
route. With incomplete evidence or a search limit, an unsuccessful search
shows **Unreadable** and draws nothing. **No way left: step off to reset** means the
solver ruled out every path on a fully read board.

### Values and rules

| Value | Meaning |
| --- | --- |
| `dungeon.ice_fill_state` | `waiting`, `route`, `off_route` (two seconds after recovery), `no_route`, `unreadable`, `failed` or `done` |
| `dungeon.ice_fill_board` | Board 1, 2 or 3 by size |
| `dungeon.ice_fill_left` | Free cells still to walk |
| `dungeon.ice_fill_obstacles_read` | Whether every ice cell has a reading above it |

`dungeon.ice_fill_off_route` supplies `board` and `left`.
`dungeon.ice_fill_board_done` supplies `board` and `seconds` on it.
`dungeon.ice_fill_done` supplies total `seconds` since the puzzle opened.

### Settings

Under `dungeons.ice_fill.`, `route`, `full_route`, `turn_marks` and `hud` start on.
`ahead` highlights 3 steps by default (1–49). Turn off `full_route` to hide the
rest. `color_route` and `color_next` take RRGGBB or AARRGGBB. Empty or invalid
values use 7AA2F7 and 9ECE6A respectively. Changes apply immediately.

### Not verified yet

Use `/sbu record` through Ice Fill on F7. Check the tab name, free and walked
floor ids, obstacles and the floor under them, relative board origins and
heights, and whether radius 12 covers the whole 7×7 from its entry. Capture
a misstep to distinguish a reset from failure and leave an unfinished board
to check whether it resets.

Outside this work are party sharing, automatic movement, key presses and sounds.

## Boulder (`dungeons.boulder`, #512)

While the dungeon tab lists Boulder as open, the card shows the next press
and progress against the first solution. Numbers and arrows mark the next
buttons. If a button is missing from the scan, a thin outline marks the
expected face. Directions are relative to looking in from the entrance.
Once a gap opens, follow the line to the far edge and walk to the chest.
All marks respect walls. Nothing clicks, moves you or sends chat or commands.

The reader looks for groups of 3×3 plank footprints on the same layer in
any rotation. In the known room (`dungeons.rooms`) the board is exact. Without it the
chest locates the middle column and the goal side, five blocks behind the grid. Otherwise it takes the entrance from where
you stand outside the boxes and fits the grid to their outer edges. A
short span can leave the frame uncertain. Look for a `?` after
the step and at the entrance. The reader requests 28 blocks sideways and 4 vertically.
Without evidence beyond the usual 12-block cube it keeps earlier readings
outside the cube. **Move closer** means more of the board needs a reading.
A chunk that is not loaded gives no blocks, which looked like an empty floor. Now that part of
the board counts as unread until its chunk is there (`GroundBlocks`, one layer above the rooms).

Breadth-first search counts only presses. Walking is free, including along
the entrance. Each plan uses the fewest presses by those rules. For the eight boards
Odin knows (`boulder.csv`, BSD-3-Clause) its recorded way is used when it is shorter: some
of those presses push a box into a place our rules call taken. After every press the board
is read again, so a way that does not hold is planned anew. A click
shows a pending hint for up to two seconds. Only a moved box advances the
plan. A different move, including a teammate's, starts a fresh search.
**No solution from here** means the search exhausted the possibilities.
**Board not readable** covers an unavailable scan or the 200,000-state limit.

### Values and rules

| Value | Meaning |
| --- | --- |
| `dungeon.boulder_state` | `waiting`, `reading`, `plan`, `open`, `no_route`, `unreadable` or `done` |
| `dungeon.boulder_presses_left` | Presses left on the current solution |
| `dungeon.boulder_presses_total` | Length of the first solution, unchanged after a new plan |
| `dungeon.boulder_next` | One-based row from the goal and column from the left, e.g. `row 3 col 5 forward` |
| `dungeon.boulder_exact` | Whether both axes could be placed without estimating an edge |

`dungeon.boulder_found` supplies `presses` and `exact` on the first solution.
`dungeon.boulder_off_plan` supplies `left` after a different move.
`dungeon.boulder_open` supplies `seconds` since the first board reading.
`dungeon.boulder_done` supplies `seconds` and observed `presses` on tab completion.
Multiple pushes between reads can make the observed count low.

### Settings

Under `dungeons.boulder.`, `enabled`, `hud`, `marks` and `path` start on.
`ahead` shows 2 presses by default (1–10). `color_next` and `color_later`
accept RRGGBB or AARRGGBB. Empty or invalid values use 9ECE6A and 7AA2F7
respectively. Changes apply immediately.

### Not verified yet

Use `/sbu record` from the door. Check the tab name and states, birch and
jungle plank ids, height and floor Y, and whether every face has a stone
button and where. Check the chest id, middle-column alignment and distance
from the grid. Can you walk along both the entry and far sides? Does the
wide read see the full board and chest from the door? Capture a correct
press, a wrong press, a teammate's press and whether a blocked board resets
or fails.

Outside this work are party sharing, sounds and titles, automatic presses and key presses.

## Creeper Beams (`dungeons.creeper`, #539)

While the puzzle is open in tab, follow matching numbers at both ends
of each beam. The nearest unfinished endpoint determines which beam
lights up next. The HUD counts completed pairs against the current plan.
All marks respect walls. This SAFE feature only reads client observations.
It never aims, shoots, clicks, moves you or sends anything to the server.

The nearest creeper standing on a sea lantern or prismarine supplies the
centre of its bounding box. Its support block is excluded. Without a visible
creeper, the solver looks for a cluster where at least three segments cross.
**Not sure** marks a tentative centre or a greedy plan. In the known room (`dungeons.rooms`)
the centre is exact without either, and lanterns of other rooms are ignored.

Only segments at least four blocks long passing within 1.85 blocks of the
centre qualify (the real beams miss it by up to that much), with the centre projected between 5% and 95% along them.
After reserving completed pairs, the solver maximizes the number of disjoint
pairs, then minimizes total squared miss. Above 24 candidate endpoints it
uses a tentative greedy plan. One prismarine block alone can still be a target.
Two newly dark endpoints can confirm an unexpected pair. The rest are
matched again as readings change. Simultaneous links can be ambiguous.

After ten stable scans with a centre, the wide block read stops. Block
changes still update remembered targets outside scan range. An unknown
change or moving over eight blocks from the last full read restarts it.
The top of the scan is only 12 blocks above the player. In the known room the
two lanterns on the ceiling are read one by one, so none is out of reach. In an
unknown one an unmatched upward line can warn of a missing high partner.
Lantern places: Odin (`creeper_beams.csv`, BSD-3-Clause).

### Values and rules

| Value | Meaning |
| --- | --- |
| `dungeon.creeper_state` | `waiting`, `reading`, `no_creeper`, `plan` or `done` |
| `dungeon.creeper_beams_done` | Completed pairs |
| `dungeon.creeper_beams_total` | Current matched pairs, including completed ones |
| `dungeon.creeper_exact` | Body centre and exact matching, even if the scan is incomplete |
| `dungeon.creeper_out_of_reach` | Unpaired targets with no candidate whose ray exits through the top |

`dungeon.creeper_found` gives `beams` and `exact` on the first plan.
`dungeon.creeper_beam` gives `done` and `left` per new completion.
`dungeon.creeper_off_plan` gives `left` after an unexpected link.
Tab completion fires `dungeon.creeper_done` with `seconds` since the first
plan and observed completed `beams`, then only the done state remains.

### Settings

Under `dungeons.creeper.`, `enabled`, `hud` and `marks` start on. Turn on
`show_done` for faint outlines of completed endpoints. `color_next` and
`color_later` accept RRGGBB or AARRGGBB. Empty or invalid values use
9ECE6A and 7AA2F7 respectively. Changes apply immediately.

### Not verified yet

Start `/sbu record` at the door and link one beam. Check tab name and
states, creeper visibility, type id, box and supporting block. Confirm
lantern and prismarine ids, counts, heights above the floor, decoys,
initial prismarine and whether the scan sees every target from the floor.
Check bow versus click, both resulting blocks, whether a wrong link is
possible or reversible and how many beams solve the puzzle.

### Not in this run

Party sharing, sounds, titles, aim help and automatic shooting are outside
this feature.

## Ice Path (`dungeons.silverfish`, #540)

While Ice Path is open in the dungeon tab, follow the bright line to see
where the silverfish should slide. Stand on the square marked `hit` and
hit it yourself. For example, stand south to send it north. A wall behind
the fish changes the label to `hit ?`. Later stops have numbers and
fainter lines. All marks respect walls.

The nearest visible silverfish standing on ice selects the floor height.
The reader follows connected ice and packed ice in four directions and
takes the bounding rectangle. Holes and any non-air block standing on the
floor are walls. The board is 17×17 with an open edge. In the known room
(`dungeons.rooms`) the way out is exact, and a row or column that has not loaded yet means
`reading`, never a wall. Otherwise a 17×17 board leaves
through the middle of its far side, and other sizes go by their gates. The wide scan reaches 24 blocks horizontally and
three vertically outside the normal scan.

Adjacent open border cells form a gate. With several gates the solver
picks the one farthest from the first player position seen after opening
and marks it **Not sure**. Without obstacle data it treats all ice as free and
marks any plan the same way. No route with missing obstacle data means
`unreadable`. No visible fish means no marks.

Each push slides to the last free cell. Breadth-first search minimizes
pushes, then total cells slid, then breaks ties north, east, south, west.
A change of cell keeps the old marks and shows Sliding. Two consecutive
reads in the same cell confirm a stop. The expected stop advances the
plan. A teammate’s push or a wrong hit that ends elsewhere starts a new
search. The client only sees movement, so it cannot identify the hitter.

### Values and rules

All names below use the prefix `dungeon.silverfish_`.

| Value | Meaning |
| --- | --- |
| `state` | `waiting`, `reading`, `plan`, `sliding`, `no_route`, `no_exit`, `unreadable` or `done` |
| `pushes_left` | Remaining pushes in the plan |
| `next` | Slide direction in world axes, north (−z), east (+x), south (+z) or west (−x) |
| `exact` | One gate and readable obstacles |

`found(pushes, exact)` fires on the first plan. `push(left, on_plan)`
reports an expected stop and `off_plan(left)` reports a deviation.
`done(seconds, pushes)` reports time since the first plan and observed
pushes when the fish stops at the exit or the tab shows success.
Failure, run changes, departure and disabling clear the read.

### Settings

`dungeons.silverfish.enabled`, `.hud`, `.marks`, `.full_path` and
`.hit_marks` default on. Set `.color_next` and `.color_later` to RRGGBB
or AARRGGBB. Empty uses 9ECE6A and 7AA2F7 respectively.

### Not verified yet

Start `/sbu record` at the door and push once. Check the tab name and
states, floor and wall ids, board dimensions, silverfish type id, box
and visibility. Check where the gate is, whether the entrance also makes
a gap and whether the 24-block scan covers the board from the door.
We assume the fish must stop on the gate. If crossing it suffices,
switch `PASS_THROUGH`. Check whether the fish disappears and a chest
appears on solve.

### Not in this run

Hit chat lines (need reference-backed patterns), party sharing, sounds,
titles, hit, aim or movement assistance beyond drawing are outside #540.

## Teleport Maze (`dungeons.teleport_maze`, #550)

While Teleport Maze is open in the dungeon tab, the card counts unused
outer pads. Used pads have a thin outline. A faint outline with `Maybe` marks
a possible answer. Look for a filled pad marked `Go` or `Go?`. The card
gives its distance and compass direction. All marks respect walls.

The solver reads placed End Portal Frames within 32 blocks horizontally
and four vertically. It ignores pads over 20 blocks from the centroid and
waits for at least six pads. In the known room (`dungeons.rooms`) the start and
the end are exact. Otherwise the two pads that share no cell with others form the
centre, the first of them you stand on or leave is the start and the other
the presumed end.

A jump must cover more than four blocks in one client tick. Both feet
positions must be on a pad or within 1.5 blocks of one. This filters out
ordinary Aspect of the End moves, leaps and deaths away from pads. A
different teleport between pads could still count. Missing position
samples break the sequence. Each jump records both pads as used and
remembers the destination. Reverse links are assumed until tested.

The solver checks three sources in order.

1. **Seen** means you jumped to the presumed end. The origin wins over
   predictions. Tracking stops on this jump or a solved tab entry.
2. **By facing** looks along the arrival yaw from where you stand. A pad must be at
   least two blocks ahead, within 32 blocks, and the line must meet a box .75 blocks
   wider than the pad on each side. The solver keeps
   unused outer pads common to the hints. One match from two or more
   agreeing hints counts as exact. A single hint or a best guess after
   disagreement gets a `?`. Ties stay visible as possible pads.
3. **By elimination** picks the last unused outer pad when there is no
   facing answer.

While the answer is open, the pad of your cell worth trying next is marked `next`: the one
the hints leave, else an unused one. Over 1000 random mazes this always found the end, in
fewer than nine jumps on average.

### Values and rules

Under `dungeon.teleport_`, `state` is `waiting`, `reading`, `exploring`,
`candidates`, `found` or `done`. Use `jumps`, `pads_left`, `candidates`,
`exact`, `source` (`jump`, `look`, `last_pad`) and `distance` in whole
blocks. Source and distance are absent when unavailable. Completion
clears guidance and leaves the done state until reset.

The triggers are `dungeon.teleport_jump` (`new_pad`, `left`),
`dungeon.teleport_found` (`source`, `exact` when the answer appears or
changes) and `dungeon.teleport_done` (`seconds` since the first jump,
`jumps`). A run restart, end cue, failed puzzle, leaving or disabling
clears the tracker.

### Settings

Under `dungeons.teleport_maze.`, `enabled`, `hud`, `marks`, `show_used`,
`look_hint` and `next` default on. Turn on `show_centre` for `start` and
`end`. Set `color_good` and `color_used` to RRGGBB or AARRGGBB.
Empty fields use 9ECE6A and F7768E respectively.

### Not verified yet

Start `/sbu record` at the door and use at least five pads. Check the
tab name, trailing space and states, block id and height, centre choice
and pad counts from the door and a far cell. Check every jump registers,
whether the arrival yaw points to the final pad or the next pad in that
cell, whether destinations pair and whether teammates affect the puzzle.
Note the solved tab mark, chest or chat at the end.

### Not in this run

Teammate teleports, party sharing, tracers, sounds and titles are out
of scope. There is no packet hook. If ticks miss jumps, an experimental
`PlayerPosition` event could follow. The solver never aims, moves, clicks
or sends anything.

## Water Board (`dungeons.water_board`)

The room has four boards with ten sets of three closed doors each. For all forty we have two
plans that players timed (`water_plans.csv`, with their notices beside it), chosen with `plan`:

- `steady` (default): Skyblocker's plans. Some levers before the water, then few and far apart.
  Their authors measured the time from the water lever to the last door: 10.8 to 16.6 seconds.
  The card shows it as the finish time.
- `fast`: Odin's optimised plans. The water first, then 3 to 10 pulls within 5.7 to 10.5 seconds,
  the last doors soon after. Some follow in under half a second and need speed. Odin gives no
  finishing time, so the card shows none.

A plan starts from a dry board with any levers already pulled: the ones to put back come first,
down one side of the room and up the other. Before the water the order does not matter. The
clock starts when you pull the water lever and counts server ticks. A pull up to 1.5 seconds
beside its time keeps the plan. In every other case (joined midway, a wrong lever, other doors)
the solver below plans from what it reads. When it finds nothing while the water runs, the card
says **Water off, then a new plan**, waits until the board is dry and starts again.

### The solver

With Water Board open in tab, the known room (`dungeons.rooms`) or seven placed levers define
the rotation and height.
The solver reads two complete boxes through `Mobs.watchArea`. One holds the 19 × 24 front
and back planes and the other holds five doors and the wool below them. Air and water
are passable. A switch material on the back plane means a retracted block. Other solid
materials form the walls. Five bottom holes lead to purple, orange, blue, green and red.
Column wool takes precedence over an observed outlet and gate change, then the default
order along the left axis. A `?` warns when the default is in use.

The simulator starts with the observed water and switches. Water falls, then follows
the closer drop within five cells on landing. Ties feed both sides. With no such drop,
water spreads up to seven cells each way. A cut supply drains one layer at a time.
An outlet toggles once per wet interval. Fall, spread and drain each take five ticks
per cell, as water does in Minecraft, pending a recording.

The client spends roughly one millisecond per planning slice. It tries pre-water settings
and up to five timed moves at switch, landing and settled events, bounded to 512 nodes
and 480 simulated ticks ahead. It rejects contact with open gates and prefers the earliest
successful finish, counting half a second for each lever before the water, then fewer flips.
Two pulls are never closer than the walk between their levers, and the first leaves time to
get there. A late pull keeps the plan when the rest, moved along, still opens the doors. This is a bounded search. The card stays hidden while reading or planning.
If no plan is found, only a useful aimed result (outlets reached or drainage) appears
as a single line. Unchanged scans reuse the projected paths and lever marks. Aim at a lever or switch material
to compare paths and see filled extensions or outlined retractions.

Near the board, the dungeon card and standalone widget show the next numbered step,
its countdown and the predicted total time once running. Marks respect walls.
The pull of the water lever starts the clock, or the entrance water without one. When joining mid-flow or missing the event, the first
wet entrance scan supplies the time origin, so times are relative to observation.
Movement of a switch within one second of lever use checks its identity. A correction
shows `Levers checked again`. Wrong or missed flips and water deviations trigger a fresh search
with a short `New plan` hint. Nothing clicks, changes input or sends chat.

Under `dungeons.water_board.`, `enabled`, `hud`, `marks`, `path` and `preview` start on.
`plan` is `steady` or `fast`; a change counts from the next start.
`color_next` and `color_later` accept optional RRGGBB overrides.
Values under `dungeon.water_board_` include `state` (reading, planning, draining, ready, running,
replanned, restart, open once every door is open, no_plan or done), `next`, `next_in` in seconds, `steps_left`, `finish` in seconds
and initial closed `gates`. Triggers under the same prefix are `flip` (lever, step),
`replanned` (reason water, lever or identity) and `done` (seconds, flips, replans).

### Not verified yet

Record from before entry through the chest opening. Check lever shape, height, identities,
handedness (+X assumed left), bounds, entrance, walls, door and wool positions, whether
three present gates mean closed, and whether each outlet has a colour marker. Match each
outlet to the gate it toggles. Measure fall, spread and drain intervals, check the five
and seven cell limits and whether water sends id changes or only block state changes.
Compare predicted and actual finishes before drawing speed conclusions. Time both plans on the
same board, and check that the water lever turns the water off and that the board then drains.

### Not in this run

Live speed calibration, party sharing and default sounds.

## Simon Says (`dungeons.simon_says`, #446)

Enabled by default, SAFE and display only. Goldor's greeting arms the reader on F7 or M7
(or while the floor is unknown). On a confirmed seventh floor a terminal, lever or device
progress line can substitute for a missed greeting. The Core opening, leaving the dungeon,
a profile change, a new run or 30 seconds after Done releases the watch and clears the values.

The board learns a vertical 4×4 area from obsidian and sea lantern transitions. Returning
stone buttons establish the side facing the player and refine the bounds. Columns A–D run
left to right, rows 1–4 top to bottom. Until orientation is known the card uses step numbers.
Watch the showing, then press the numbered buttons by hand. Green marks the next press,
amber the later ones. Marks respect walls. Your presses advance the display. A nearby start
button clears the sequence. A wrong press leaves progress intact and can give a local warning.

The experimental `BlockChanges.watch` subscription requests sea lanterns and stone buttons.
`BlockChanged` reports server changes on the client thread when either vanilla id is watched,
with the old and new ids, integer corner and time. Chunk loads and state-only changes are
excluded. Flashes count when they light. If the hook is unavailable, the game is
polled every four ticks. Simultaneous detections are sorted by cell name and flagged Not sure.
`BlockUsed` reports one local right-click on a block with any item or empty hand, including
the id, corner and time. It cannot confirm server acceptance.

Each showing should replay the last sequence plus one flash. Repaired means the previous
order filled gaps in a compatible partial showing. We cannot infer an unseen new step.
Conflicting observations are kept and flagged Not sure. A single flash is a new first stage.
The device has four stages (community wiki, page Terminal, read 2026-12-24; Odin counts to four as well). Pressing the
whole fourth stage finishes it locally; a fifth would still be followed. After 20 seconds without another showing at stage
four, or when the buttons stay away and a device completion line came, we infer completion by someone else.
If the buttons go away and nothing lights up for three seconds the card says **Stopped**: the device waits for its start button.

Presses of the start button within a second of each other belong together. After several, a first showing of three
flashes asks for the last two (Odin, commit `925f0863`). Sources differ about any other count, so that says Not sure.
Presses by teammates cannot be seen. Done stays on the card for five seconds.

### Values and rules

- `dungeon.simon_state` is `waiting`, `showing`, `input`, `stopped` or `done`. `dungeon.simon_timing` is `event` or `polled`.
- `dungeon.simon_stage`, `dungeon.simon_progress` and `dungeon.simon_left` give sequence length, correct own presses and remaining steps.
- `dungeon.simon_next` gives the next cell during input. `dungeon.simon_sequence` lists cells separated by spaces.
- Triggers are `dungeon.simon_stage` (stage, repaired, uncertain, timing), `dungeon.simon_wrong` (stage, expected, pressed) and `dungeon.simon_done` (seconds since the first showing, stages, by_you).

### Settings

Under `dungeons.simon_says.`, `hud`, `marks`, `numbers`, `fill` and `alert_wrong` default on.
`ahead` outlines 1–5 buttons (default 2). Numbers cover every remaining step.
`sound` adds a ping to the local warning and defaults off. `color_next` and `color_later`
accept RRGGBB or AARRGGBB. Leave them empty for the defaults.

### Not verified yet

Check a live run for obsidian, sea lantern and stone button ids, single-block updates reaching
the hook, full replays and repeated cells, flash length and gaps versus polling, button removal
and return, start button location, wrong-press restart, right-click delivery to `BlockUsed`
and possible left-click use. Confirm `chat.dungeon.p3_progress`, button-face alignment and
the block change hook line in `/sbu status`.

Outside #446 are blocking or cancelling wrong presses, automatic presses or other player
actions, Lights and Sharpshooter (see [Devices](#devices-dungeonsdevices-870)), Arrow Path,
block facts in `/sbu record`, teammate presses
(Hypixel sends no updates for them), party sharing and device timers or personal bests.

## Arrow Align (`dungeons.arrow_align`, #545)

Enabled by default, SAFE and display only. On F7 or M7, Goldor's greeting starts the
watch. A terminal, lever or device progress line also works if you join mid-phase.
The Core opening, a new run, a floor or profile change, leaving or disabling the feature
clears the display and releases the watch.

The experimental `Mobs.watchFrames` API supplies `FramedItem` snapshots through
`framedItems()` while holding `need()`, with availability reported by `framedItemsAvailable()`.
The reader groups frames on the same vertical plane facing the same way and picks the
nearest group up to 5×5 containing arrows, lime wool and red wool. It needs no fixed
coordinates. The top row and viewer's left edge anchor the layout.

Turn each arrow by hand as many times as its label says. Labels respect walls.
The solver follows every arrow next to each lime start, requiring all arrows to lie
on routes to red ends without loops. It checks orthogonal directions only. A `?`
means several directions work across the solutions. The label and total use the
fewest clicks for that frame. These choices can come from different solutions, so
Done is a local estimate. At 64 solutions or 50,000 search steps, guidance stops
and the card asks you to turn by hand.

Of the nine layouts in Odin and Skyblocker the paths decide eight. In the ninth the middle arrow could point up or down;
both mods say up, so we do too.

When a device completion appears with the board in view and all certain frames
correct, the reader saves the current cardinal rotations. On the same layout these
replace the solver's suggestions. The completion message does not identify the device.

### Values and rules

- `dungeon.arrow_state` is `waiting`, `solved` (exact guidance), `unsure`, `no_solution`,
  `unavailable` or `done`.
- `dungeon.arrow_clicks_left` and `dungeon.arrow_frames_left` give totals when known.
  `dungeon.arrow_exact` indicates a single target for every arrow.
- `dungeon.arrow_found` reports frames, clicks and exact. Unknown click totals use zero
  in this event. `dungeon.arrow_done` reports seconds since discovery and clicks observed
  as rotation steps between reads. They can include teammates' turns and miss full turns.
  `dungeon.arrow_learned` reports the layout fingerprint.

### Settings

Under `dungeons.arrow_align.`, `enabled`, `hud`, `marks` and `learn` default on.
`show_done` defaults off and faintly outlines correct frames until completion.
`color_next` and `color_unsure` accept RRGGBB or AARRGGBB. Empty uses `9ECE6A`
and `E0AF68` respectively. Clear `learned` to forget saved answers. It holds up to
32 semicolon-separated layouts, oldest removed first.

### Not verified yet

Use `/sbu record` at Arrow Align in F7 or M7. Check the item ids, glow versus normal
frames, facing and rotation (0 upper right, 1 right, 3 down, 5 left, 7 up), and
whether one click advances one step. Capture the board before and after solving,
whether either direction works for an ambiguous arrow, entity read range from the
usual standing position and the device completion line.

### Not in this run

Hypixel rules exclude blocking or cancelling wrong clicks and auto-rotation. This
feature never aims, clicks or sends chat or commands. Sounds, titles, other devices
such as Target Practice and a layout table in the data repo are outside #545.

## Livid (`dungeons.livid`, #473)

Safe and on by default. Livid's entry or clone dialogue starts the watch on F5 and M5,
including when the floor is still unknown. On a known fifth floor a Livid tag in an
existing mob read can also start it. The feature watches server changes to dyed wool and
terracotta. The ceiling blocks that SkyHanni, Skyblocker and Odin read (6 109 43, 5 110 42, 5 108 43)
win over any other block and end the search. Until one of them changed, any changed block may give
the colour, but nobody is hidden. A visible Livid tag colour can confirm a change for five seconds. Two different dyes at the same spot within that
window also confirm it if no other spot changed. Further changes at that position
immediately replace the signal, including during Master mode.

The **unverified** dye table applies to both block families. Plain terracotta is ignored.

| Dye | Accepted text colours |
| --- | --- |
| Red, yellow, blue, white, black | Same name |
| Lime | Green |
| Green | Dark green |
| Magenta, pink | Light purple |
| Purple | Dark purple |
| Light blue | Aqua |
| Cyan | Dark aqua |
| Orange | Gold |
| Brown | Gold or dark red |
| Light gray | Gray |
| Gray | Gray or dark gray |

**The ceiling is read as it hangs (Marc's F5 run, 2026-12-29).** On his run the real one was red ("Hockey Livid"), and red
is what hangs there from the start: no block ever changes, so a finder that waits for changes says nothing all fight.
SkyHanni and Odin start from red for the same reason. One second after several bodies carry names we read the three ceiling
blocks themselves, and two of them have to agree. In Master mode each later change still counts at once.

**A body's name beats the colour of its tag.** Every tag there reads `\uE07B\uE073 Livid 7M❤` with a yellow icon in front and
a red `BOSS` line above, the same for all nine. The colour of the tag is therefore taken from the word itself, and only used
while no body carries a name like "Hockey Livid" yet.

One matching tag identifies the target. Endermen are excluded. Multiple matches keep
the previous target only if it still matches the same signal. With no matches the last
target can stay at half opacity briefly while its id is still present. A dye change
cancels that hold. Unresolved matches show **Not sure** with a count and no body mark; a colour nobody in sight has says **Out of sight**.
Only a reported body gets an outline, a Real Livid label and a distance. Both marks
respect walls.

**Wrong clones disappear** once the ceiling itself (one of the three blocks above) and one body agree. Clones are the bodies
whose own name ends in Livid ("Hockey Livid") and that Hypixel made (their account id is
no real player's). A teammate is never a candidate, whatever their name. While the match is
unsure, waiting or done, everybody is drawn. A short hold keeps the clones hidden only for
the body that was already certain. That body stays the certain one while it is there, and a clone in the
ceiling's colour is never hidden. It is on by default: it only takes
away what you must not hit, and only when certain. Hits still land on hidden clones.

**Can be hit within 12s** counts down his protection: 340 server ticks after his welcome line
(Odin) or 260 after his line about the orb (13 seconds in SkyHanni), whichever we saw.
It uses server heartbeats, so lag does not shorten it. The copilot says `Hit … Livid`
only afterwards, and no more once he is dead.

Experimental `Mobs.tagColor(id)` reads the first letter of the top tag line, past Hypixel's icons,
as RGB while mob reads are requested. Old recordings, uncoloured text and unavailable
capture yield no colour. With no usable body colours, **By name only** compares rendered
spans against the dye. A single pending position can supply a provisional dye for those
edits without selecting a body. **Color not seen** means block updates are unavailable and
all marks are off. The real kill shows **Done** for up to 20 seconds. The run end,
a restart, a profile change or leaving the dungeon clears the watch and values.

### Values and rules

- `dungeon.livid_color` gives the dye in lower snake case. `dungeon.livid_distance` gives rounded blocks. Each clears when unknown.
- `dungeon.livid_state` is `waiting`, `found`, `held`, `unsure` (including Tags only), `no_signal` or `done`.
- `dungeon.livid_hit_in` counts the seconds until he can be hit and then clears. `dungeon.livid_hidden` is the number of hidden clones.
- `dungeon.livid_wrong_kills` counts wrong-kill lines. `dungeon.livid_signal_changes` counts confirmed dyes including the first. The card shows changes after the first in M5.
- `dungeon.livid_found` gives `color`, `changed` (a different target id), `matches` and optional `distance`. `dungeon.livid_wrong` gives `name` and `count`. `dungeon.livid_done` gives `name`, `seconds` since the first signal (zero if unknown) and `wrong`.

### Settings

Under `dungeons.livid.`, `hud`, `outline`, `mark_tag`, `hide_wrong`, `hit_timer`
and `alert` default on.
The first confirmed pick and each newly matched dye give a local notice. `sound`
adds a ping and defaults off, as does `hide_wrong_tags`. `hold_seconds` defaults to 3
(1–10). Leave `color` empty for the tag colour or enter RRGGBB or AARRGGBB.

### Not verified yet

The generic mob reader drops a standalone line like `﴾ Livid 7M❤ ﴿` with a closing
bracket after the heart. Replay covers this case through By name only. Body marks require
the reader to report a mob, as it does for `Livid 7M❤`.

Body names, tags, boss entry and the kill come from Marc's F5 run, and `RealRunTest` plays it (the ceiling itself is
not in a recording, so the test hangs it in red). Still to check in game: the ceiling's material in the other colours,
distance, blindness timing and repeated Master changes, whether the
names change with the ceiling in M5, that all teammates stay visible, and both countdowns. Look for doubled outlines from `StarredMobs` or
`combat.boss_highlight`.

Outside #473 are regeneration timers, crosshair lines, skin matching, learning variant names and
changes to those other highlights. Nothing goes to the server. Party announcements
are excluded, with at most an opt-in copy button for later.

## Invincibility (`dungeons.invincibility`, #488)

Safe and on by default on every island. A save message for Bonzo's Mask, Spirit Mask
(including both starred variants) or the Phoenix pet starts a local warning and a
countdown in tenths of a second. The longest remaining protection window wins.
The card also tracks each cooldown. It is up while you are invincible and for ten seconds after a save,
a helmet swap or a mask getting ready, not for the whole cooldown (hold the details key for that; the bar
on the item counts too). Phoenix appears while summoned or after a save
this session. Party, guild, co-op and private message copies are ignored.

A cooling mask shows a refill bar and seconds (minutes above 99 seconds). The tooltip
shows time left and flags a settings-only estimate. Ready masks have clean slots and
a Ready tooltip. The mask in your helmet slot says **Worn** beside its time. It follows every swap at once, counts as ready without being carried and
teaches its cooldown lore from your head. If another carried mask is ready
when a mask saves you, a local line suggests swapping helmets, never the one already on.
When the helmet slot is empty, vanilla or cannot be read, the last mask to save you counts as
worn until it reappears in your carried inventory.

We read cooldown lore once per item UUID, falling back to the item id. Lore overrides
the configured base. Dungeon reduction applies next. An earlier repeat save caps
future estimates at the observed gap rounded down to whole seconds (minimum one).
Timers and learned limits survive server and island changes and reset on profile change.

Nothing goes to the server. There are no automatic swaps, party announcements or teammate tracking.
The optional save animation below runs independently. A Remnant of the Eye is consumed on use
and has no cooldown row. Gravity Talisman-style items and Spirit pet need recordings before inclusion.

### Values and rules

- `dungeon.saver_invincible_tenths` clears when protection ends. `dungeon.saver_worn` is `bonzo` or `spirit` and clears when unknown.
- `dungeon.saver_bonzo_seconds`, `dungeon.saver_spirit_seconds` and `dungeon.saver_phoenix_seconds` give whole seconds left, zero when ready and worn, carried or active. Otherwise they clear once cooling ends.
- `dungeon.saver_ready_count` counts ready worn and carried masks and the ready active Phoenix. `dungeon.saver_procs` counts saves this session.
- `dungeon.saver_proc` gives `saver` (`bonzo`, `spirit` or `phoenix`), `island`, `invincible_tenths`, `cooldown_seconds` and `learned`. `dungeon.saver_ready` gives `saver` once per cooldown. `dungeon.saver_learned` gives `saver` and `seconds` when a gap shortens the estimate.

### Settings

Under `dungeons.invincibility.`, `hud`, `title`, `sound`, `ready_alert`, `swap_hint`,
`item_bar`, `item_text`, `tooltip`, `learn` and `phoenix` default on. Turning off
`title` uses a local line. Ready notices are silent. Disable `learn` to ignore caps
or `phoenix` to ignore the pet. Set `mage_reduction` from your class perks (0–50%,
default 0, dungeon only). Leave it at zero if lore already includes the reduction.

| Saver | Base seconds (range) | Protection seconds (range) |
| --- | --- | --- |
| Bonzo | `bonzo_cooldown` 360 (10–900) | `bonzo_invincible` 3 (0.5–10) |
| Spirit | `spirit_cooldown` 30 (5–300) | `spirit_invincible` 3 (0.5–10) |
| Phoenix | `phoenix_cooldown` 60 (10–600) | `phoenix_invincible` 4 (0.5–10) |

Sources: item lore in NotEnoughUpdates-REPO says 360 s for both Bonzo masks and 30 s for both
Spirit masks, with 3 s of immunity. SkyHanni (`HighlightBonzoMasks.kt`) uses the same cooldowns.
Odin falls back to 180 s for Bonzo when it cannot read the helmet; we keep 360, as the lore on
your own mask replaces it anyway. Rekindle lasts 2 s on a level 1 Phoenix and 4 s at level 100
(NotEnoughUpdates-REPO `petnums.json`; Odin always uses 4), so with the default setting ours follows
the level of the pet you have out, and uses 4 when it is unknown. Your own number always wins.

### Not verified yet

Use `/sbu record` for both masks as Mage and another class in dungeons and for a
Phoenix save anywhere, for example from Glacite cold. Check all three messages,
the starred symbol, whether others' saves reach us, both lore lines and whether they
include Mage reduction. Measure cooldowns and protection lengths, Phoenix level
scaling and server-switch behaviour. Swap masks by hand and from the wardrobe and check that
the word **Worn** follows. Confirm Spirit Mask still works after its
2026-02-24 removal from the Dark Auction and Mort's requests.

## Save animation (`dungeons.save_animation`)

Off by default. Anywhere on SkyBlock, a save from Bonzo's Mask, Spirit Mask, Phoenix or a
Remnant of the Eye can play the vanilla totem effect locally. A matching helmet spins with
its own skin or dye, including starred masks. Otherwise the effect uses the item picture,
then a vanilla totem if the picture is missing. Phoenix can use a generic pet picture until
you see one. A running animation keeps playing and a repeated line for the same saver
within one second counts once. Warping clears that short memory.

Under `dungeons.save_animation.`, `bonzo`, `spirit`, `phoenix`, `remnant`, `item` and
`particles` default on. Turn off `item` to keep the crosshair clear for the two seconds
the animation can cover it. Turn off both visuals for sound alone. The `sound` default is
`game:minecraft:item.totem.use 50%`. Choose another game sound, your own file or `none`.
Invalid choices are silent. The timer's separate warning sound still follows its own switch.
This feature adds no card, title or chat line.

Rules can read `dungeon.save_animation_available` for hook health, checked every 20 ticks.
Each accepted save fires `dungeon.save_animation` with `saver` set to `bonzo`, `spirit`,
`phoenix` or `remnant`. Remnant never fires `dungeon.saver_proc`.

**Live check pending.** Record whether Hypixel plays its own effect and when, whether other
players' saves reach chat and whether the mask is still equipped at that instant. Confirm
the Remnant line in The End (SkyOcean's `InvulnerabilityAnimation.kt` is the only source),
the picture before seeing a Phoenix and crosshair visibility during a boss fight.

<a id="tick-timers-dungeonstick_timers-issue"></a>

## Tick timers (`dungeons.tick_timers`, #496)

On by default, rated **SAFE**. The card below [Dungeon splits](#dungeon-splits-dungeonssplits-228)
adds phase and run lag alongside the real-time splits. It accepts F7, M7 or an unknown floor.
All times start when the client receives the boss line. The mod cannot see the pad,
damage pulse, platform break or the precise server tick that sent the line.

| Card | Starts on | What to watch |
| --- | --- | --- |
| Storm pads | Storm greeting Maxor | Meter repeats every 20 ticks until Storm dies. |
| Lightning (row on Storm's card) | Storm greeting Maxor | F7: count down 520 ticks, amber in the last five seconds, then **any moment** until 620. M7: count down 420 ticks to the earliest moment, then **any moment** until 520. Then the row goes away. |
| Purple pillar (row on Storm's card) | Storm's first “ENERGY HEED MY CALL!” or “THUNDER LET ME BE YOUR CATALYST!” | Count down 55 ticks to the crush under the purple pillar, then a **Crush Storm** alert. Later charge lines are ignored. |
| Crushed (row on Storm's card) | “Oof” or “Ouch, that hurt!” | Storm's crushes so far. After the second one a **Last pillar** line: three of the four pillars work and each crushes him once, so at most one is left. |
| Terminals in | First of Storm's two death lines received | Count down 64 ticks until terminals and devices work. A second line keeps the original timing. |
| Goldor tick | Goldor's greeting | Meter repeats every 60 ticks until the core opens. When the countdown ends before his greeting is seen, the cycle runs from that moment with a `~` and re-anchors on the greeting. |
| Necron in | Necron's “I'm afraid, your journey ends now.” | Count down 60 ticks and keep zero visible for three seconds. |

The defaults for Storm, the pillar, the countdown and Goldor's cycle, and the lines they start
on, are Odin's (`TickTimers.kt`, 0.4.3: 20, 520, 55, 64 and 60 ticks). No other reference mod times
them. Until 2026-12-22 ours waited 100 ticks after Storm's death and ran Goldor's cycle from the
end of that wait, which no source backs. Necron's line and
60 ticks come from OdinLegacy (`TickTimers.kt`, one source). Until 2026-12-24 ours counted from
his “Finally” intro or “You went further”, which come earlier, so the call was too soon.

The two crush lines are read live by NoammAddons (`F7Titles.kt`, text only); two within five seconds count as one. The
count of working pillars is from the wiki ([boss notes](game/dungeons.md)). A pillar that Storm breaks himself is not
seen: no reference mod reads that line or tells a whole pillar from a broken one by its blocks. So the card never says how many are left for sure.

| Constant (ticks) | Ours | Other values found |
| --- | ---: | --- |
| Goldor start | 64 (Odin 0.4.3, NoammAddons) | 104 OdinLegacy, 100 devonian |
| Goldor cycle | 60 (all four) | none |
| Storm pads | 20 (Odin, OdinLegacy, NoammAddons) | none |
| Purple pillar | 55 (Odin) | 56 devonian, 62 NoammAddons |
| Lightning | 520 (Odin only) | A guide (skykings.net, 2026-12-20) has the Giga Lightning last 10 s, 5 s in Master Mode. Odin names no floor for its 520: if it is the F7 time, M7 strikes 100 ticks sooner; if it is the M7 time, F7 strikes 100 later. Each floor says "any moment" over its half of that doubt; one recorded run of each settles it |
| Necron | 60 (OdinLegacy only) | none |

**Exact** counts the server's per-tick
[heartbeats](game-state.md#server-heartbeats-503) one by one from the boss line, in packet
order, so lag never moves the count and it stands still while the server does. A `~` marks
everything else: a fallback line, or one of the estimates below, used when no heartbeat
came before the line, one was missed, or heartbeats and world time disagree by more than two
seconds. **Server** uses interpolated world time (up to two seconds of extrapolation) or fully
covered heartbeat windows. **Projected** adds up to two seconds at 20 ticks per second
after a closed window. A heartbeat age over 250 ms stops projection at the last beat.
New samples can correct the meter in either direction. A rewind of at least three ticks
counts as a resync internally and never repeats a cycle alert. **Client** uses elapsed
time when server readings are unavailable and shows `?` for lag.

Lag is elapsed time less 50 ms per tick. The card shows it only with the details key held: nobody can act on it in a fight,
and the run summary names what it cost. Run lag sums completed phases with measurements,
including countdowns. Defeat, a new session, island, server or profile change, or switching
the feature off clears the run silently.

### Values and rules

- `dungeon.tick_phase` is `storm`, `goldor_start`, `goldor` or `necron_start`.
  `dungeon.tick_lightning` and `dungeon.tick_pillar` give the ticks left while Storm counts them down.
  `dungeon.tick_crushes` counts his crushes, absent before the first.
  `dungeon.tick_next`, `dungeon.tick_count` and `dungeon.tick_cycles` give ticks remaining,
  ticks elapsed and cycles passed. `dungeon.tick_source` is `exact`, `server`, `projected` or `client`.
- `dungeon.tick_lag` and `dungeon.tick_lag_run` give seconds to one decimal when measured.
  Only the run total persists between phases.
- `dungeon.tick_phase_start` supplies `phase`, `estimated` and `floor` (empty if unknown).
  `dungeon.tick_cycle` supplies `phase` and the latest one-based `index`, even after skipped cycles.
- `dungeon.tick_storm` supplies `event`: `lightning` (on M7 at its earliest moment) or `pillar`, once each when its countdown ends, or `crush` for each crush.
- `dungeon.tick_countdown_done` supplies `phase` and `lag`. `dungeon.tick_phase_end` supplies
  `phase`, `ticks`, `real_seconds`, `lag` and `source`. Trigger lag is −1 when unknown.

### Settings

Under `dungeons.tick_timers.`, changes apply immediately. `hud` hides only the card when
off. `storm`, `goldor` and `necron` enable individual timers, `lightning` and `pillar` the two
rows on Storm's card, `pillar_alert` the Crush Storm alert and `crushes` the count with its last-pillar line. All default on.
`unit` accepts `ticks`, `seconds` or `both`; the default is `seconds`.

| Setting | Default ticks | Range |
| --- | ---: | ---: |
| `storm_cycle_ticks` | 20 | 5–100 |
| `lightning_ticks` | 520 | 20–1200 |
| `pillar_ticks` | 55 | 5–200 |
| `goldor_start_ticks` | 64 | 0–400 |
| `goldor_cycle_ticks` | 60 | 5–200 |
| `necron_start_ticks` | 60 | 0–400 |
| `warn_ticks` | 0 | 0–40 |

`start_alert`, `title` and `sound` default on for “Terminals open” and “Necron”, and `title` and
`sound` also shape “Crush Storm”.
Turn off `title` for a local line. Goldor's `cycle_sound` and `goldor_warn_sound` default off.
The early ping needs positive `warn_ticks`. At zero the card still highlights the last
10 ticks. Storm's pads and lightning stay silent.

This feature sends nothing to the server and draws nothing in the world. A player can
choose to share timings through a rule. Automatic party announcements, an Outbounds
timer (no reference for its line or length), M7 dragons (`dungeon-dragons`), terminal times (`dungeon-term-times`),
tick-based split records and PBs, and learning offsets from health drops are outside #496.

### Not verified yet

Use `/sbu record` through three F7 or M7 boss fights, ideally including one laggy server.
Check the exact Storm death and Necron intro wording and order, whether world time arrives
about once a second and whether heartbeats arrive every server tick in the boss room
(the card should count without `~` and without the word `Estimated`).
Check that each crush gives one “Oof” or “Ouch” line and that a pillar cannot be used twice.
Measure the pad period and offset from Storm's greeting, the lightning and the pillar crush, the delay from Storm's death
and the Goldor cycle against health drops in a forbidden spot. Confirm Necron's drop line
and delay to the platform break. Compare M7 and replace the defaults with measured
durations in a follow-up.

<a id="terracotta-timer"></a>

## Terracotta timer (`dungeons.terracotta`, #749)

In `dungeon` (both live mode and island id), Sadan's greeting starts the F6 or M6 clock.
The card shows elapsed time, how many Terracottas are waiting and when the next returns.
Each new flower pot gets a countdown above it, visible only in line of sight. Green turns
amber at five seconds and red at two. A removed pot clears early. A `~` marks projected
or client-clock countdowns. Counted heartbeats time the phase when available. Pots are seen as
soon as the block changes, up to a tick or two before the heartbeats of the same client tick. If block updates are unavailable, the phase clock still runs.

The timer shares the observed boss entry, Terracottas and run-end cues with Dungeon Splits.
At “ENOUGH!” the labels disappear and the final time stays for three seconds. Run end,
leaving, a fresh connection or a server or profile change clears everything silently.
The feature is display only and sends nothing.

### Settings

Under `dungeons.terracotta.`, `hud`, `labels` and `estimate` default on. `max_labels` defaults
to 12 (1–40), soonest first. `next_sound` optionally pings at two seconds and defaults off.
`f6_ticks` and `m6_ticks` default to 300 and 240 (20–1200). Changes apply immediately,
including to pending timers. An unknown floor uses the F6 delay and skips learning.

Each profile keeps five completed lengths per floor. The largest group of at least two
within 60 ticks supplies the median for `~m:ss left`. Ties favour the most recent group.
Once the estimate runs out the card shows elapsed time again.

### Values and triggers

During the phase, `dungeon.terracotta_seconds`, `dungeon.terracotta_left` (only with an
estimate) and `dungeon.terracotta_waiting` are whole numbers. `dungeon.terracotta_next`
gives fractional seconds when a pot is pending. Time uses 20 ticks per second.

- `dungeon.terracotta_start` gives `floor` (empty if unknown).
- `dungeon.terracotta_respawn` gives `waiting` after each deadline reached.
- `dungeon.terracotta_end` gives `floor`, `seconds`, `ticks`, `respawns` (including early
  removals) and `source` (`exact`, `server`, `projected` or `client`).

### Not verified yet

Record the optional Sadan step on F6 and M6. Check both chat lines on each difficulty,
which of the 26.4 plain or potted flower pot IDs appears and whether decorative pots also
change. Compare returns with Odin's assumed 15 s and 12 s. Repeat fights to check whether
phase length is fixed. No fixed phase duration is assumed.

### Not done yet

Particle and damage splash hiding, Giant health and Sadan health are outside this timer.

## Guardians (`dungeons.guardians`, #770)

The Professor's greeting starts the card on F3, M3 or an unknown floor. Two Guardian
sidebar lines on F3 or M3 also start it if you join late. It reads the game's own
floating names and sidebar lines. The nearest matching tag wins for each kind in the
latest entity read, with the sidebar covering Guardians across the room.

The first line shows the combined health of known Guardians and the current call.
Below it the four Guardians stand by name, two on a line
(`Healthy 68% · Reinforced 71%`, `Laser 12% · Chaos 70%`), and only the one a call is about
is coloured. Zero means down and `–` means unknown. Details add the percentage spread, the revive count and who loses health
fastest (`Laser −6%/s`, over the last five seconds), then the
sidebar contribution or, with all four tags and `both`, individual health.
The maximum is the highest seen in this fight, including any explicit tag maximum.
Seeing a damaged Guardian first can make its percentage look too high.

Zero health counts as down. So does losing a tag last seen within 40 blocks with
no sidebar number, or losing a numbered sidebar line while another Guardian line
remains and there is no current tag. The first death with others alive starts a
countdown. At zero the card says `Too late`. Only positive health after a death counts
as a revival. It clears the window and re-arms the calls.

`Hold Laser`, for example, means Laser is low and another Guardian is more than
the configured gap above it. `Kill now` means all four are known and every survivor
is low. Hold alerts fire once per kind and ready once per phase, then again after
a revive. The chip prioritises a revival for three seconds, then the countdown,
Too late, Hold and Kill now. Labels above living tags stay in sight only.

The “one weakness” line or three seconds with all four down ends the phase. The
Professor's own health and percentage follow on one line with a meter, hiding
after ten seconds without a reading. With `professor` off, a three-second final
time and revive count take its place. Run end, a new run, leaving, and server or
profile changes clear the display.

### Values and rules

Under `dungeon.guardians_`, widgets get `health`, `max`, `percent`, `known`, `alive`,
`lowest`, `highest` (kind ids when two or more live), `spread`, `ready`,
`window_tenths` (open window only) and `revives`. Use `dungeon.guardian_healthy_health`
and `dungeon.guardian_healthy_percent` or substitute `reinforced`, `laser` or `chaos`.
Unknown readings are absent. Percentages have one decimal place. After the phase
use `dungeon.professor_health` and `dungeon.professor_percent`.

- `dungeon.guardians_start` gives `floor` (empty if unknown).
- `dungeon.guardian_down` gives `kind`, `alive`, `window_seconds`.
- `dungeon.guardian_revived` gives `kind`, `revives`.
- `dungeon.guardian_ahead` gives `kind`, `percent`, `highest`, `highest_percent`.
- `dungeon.guardians_ready` gives the highest living `percent`.
- `dungeon.guardians_done` gives `seconds` and `revives`.

### Settings

Under `dungeons.guardians.`, `hud`, `labels`, `professor`, `alert_ready` and
`alert_ahead` default on. `sound` defaults off. `numbers` defaults to `both` and
also accepts `health` or `percent`. `ready_percent` defaults to 15 (1–50) and
`ahead_gap` to 30 points (5–90). `window_seconds` and `window_seconds_master`
accept 1–30 seconds. Changes apply immediately. Display switches keep tracking active.

### Not verified yet

Record both floors with the optional Professor step. The 10 s F3 and 7 s M3
defaults are wiki estimates only. Check whether and when Guardians revive and at
what health. Capture both health texts, number formats below 1,000, suffixes,
hearts (❤ or U+E010), and whether death removes a line, shows zero or uses a word.
Check sidebar persistence, both later Professor forms, whether all four tags are
within 48 blocks of the centre, and the names of Rogue and Elder adds.

### Not in this run

No through-wall or distance-scaled labels, outlines, beams, name changes, damage
rates, time-to-kill, ability calls, Rogue counts, party messages or API additions.
`combat.fire_freeze` owns the cast cue and `dungeons.splits` owns phase times.

## Class milestones (`dungeons.class_milestone`, #782)

### How it works

On F1–F7 and M1–M7 the first milestone line or boss entry wakes the card. The Entrance
has no milestones. We read the step from chat, so missing ❶ still lets us recognize ❷.
A private-use symbol has no known number. Only then do we count a line and show the
estimate with `~`. The tab list (`Your Milestone: ☠❺`) raises the step for whoever comes back into a run without having
seen the lines, so nobody hears “no chest yet” with ❺ done. It never announces a step. The everyday `everyday.chat_filter.dungeon_class` filter can hide
these lines from chat, but the card still sees them.

Only ❷ and ❸ affect rewards. Boss entry is the only alert, once per run. Below ❷
you still need a chest unlock. At ❷ you still need ❸ for full Catacombs and class XP.
The score card carries the step below ❸. With score off, the standalone card shows
the next known target or a chest reminder. By default it shows success for five seconds
at ❸ and then stays quiet. Hold details for the last amount, time and team share when known.

[Wiki targets](game/dungeons.md#classes) have not been checked live. Mage and Berserk use
total damage, Archer ranged damage, Tank damage tanked and dealt, Healer health healed.
Healer thresholds are from the wiki table, check live. Mage F2 uses 2M for ❸.
Tank and Healer on Master floors know ❷ and ❸ from the [Master Mode guide](game/guides/master-mode.md#what-opens-each-floor):
rounded, with the even floors halfway between, so the card and the boss line write them with `~`.
No targets for ❺–❽, for Tank or Healer at ❹, or for their other steps in Master Mode.

Team damage and healing come from Tab labels every ten ticks. Click Hypixel's own
EXTRA STATS line for your final totals. We never send a command. Your share uses
the last positive team total for the same stat, and is absent if the last reading
was zero or missing. The first summary line or ten seconds after run end fires
one summary. Later lines can complete the values without another announcement.

### Values and rules

Under `dungeon.`, `milestone` starts at zero. `milestone_class` uses your line first
and the teammates feature as fallback. `milestone_next`, `milestone_amount`,
`milestone_chest` and `milestone_full_xp` describe the target, last reported amount
and eligibility. `team_damage`, `team_healing`, `my_damage`, `my_healing` and
`my_share` (whole percent) appear when known.

- `dungeon.milestone_reached` gives step, class, amount, seconds and counted.
- `dungeon.milestone_short` gives step, need, target and class at boss entry.
- `dungeon.milestone_summary` gives step, reached, class, damage, healing and share.
  Unknown trigger fields use -1. No player names are included.

### Settings

Under `dungeons.class_milestone.`, `hud` and `boss_warn` start on. `sound` (missing
chest only) and `summary_line` (one local chat line) start off. `show_after` defaults
to `three`. Choose `nine` to stay until ❾ or `never` to skip the success moment at ❸.

### Not verified yet

Record each class word for word. Only Mage and Tank have reference chat examples.
Check Archer, Berserk and Healer, today's ❷, ② or private-use step, the time after
`so far!`, and whether rejoining replays milestones. Capture both team number formats, the EXTRA STATS block including
class XP and any other end-screen milestone text. Check thresholds by floor and in Master Mode.

### Not in this run

No source shows live progress between steps. No class or Catacombs XP tracking,
teammate milestones, hiding or rewriting chat, sending `/showextrastats` or other
commands, API additions, domain catalogue migration or progression changes.

## Spring Boots (dungeons.spring_boots)

Wear Spring Boots in a dungeon and sneak to charge. The first pling opens a card with
the step count and a meter. After a jump, the same step also shows your highest measured
rise on this profile, in blocks. Until then it shows `~` and the height Odin lists for that charge
(`SpringBoots.kt`, BSD-3-Clause). Only two of the low plings count there. A pling of unknown pitch
leaves the height blank. The card stays for one second after charging ends.
The feature is on by default, rated SAFE and display only.

The API has no sneak read. While the boots are equipped, each pling within two blocks
of your body centre (one block above your feet) counts once. Relative sounds are the
interface's own, such as another alert's ping, and never count. That filters distant teammates, though another sound close enough can still count. The same
rule applies to the firework launch and eating sounds. Eating, silence or taking the
boots off cancels the charge. A launch starts sampling your feet every tick until you
fall one block from the peak or three seconds pass. Missing feet or a rise below one
block gives no measurement. The tracker saves each best rise in tenths of a block.

On F7 and M7, Maxor's greeting opens the **Crystals** window even if the floor is still
unknown. Storm's “Pathetic Maxor” closes it. By default, crossing the mark during that
window shows **Boots ready** once for 1.5 seconds. Entering the phase already charged
stays silent. Run end closes both alert windows. Changing worlds clears live state.

### Settings

All settings start with `dungeons.spring_boots.`.

- `enabled` and `hud` default on. Hiding the card keeps alerts and measurements active.
- `alert_where` defaults to `maxor`. Choose `boss` for the whole F7/M7 boss fight
  or `never` to disable ready calls. `title` defaults on and `sound` (a ping) defaults off.
- `ready_steps` ranges from 1 to 40. The default 5 follows SkyHanni pending a recording.
  Set `ready_height` to 1–80 blocks to use the smallest measured step that reaches that
  height. Zero (default) or no qualifying jump uses the step setting.
- `gap_ms` allows 200–2000 ms between plings, default 700.
- `forget` clears this profile's measurements and switches itself off. Use it to
  recalibrate if the boots change and old best heights are too high.

### Values and triggers

`dungeon.spring_charging`, `dungeon.spring_steps`, `dungeon.spring_height` (when measured)
and `dungeon.spring_ready` describe the current charge. `dungeon.spring_last_jump` is the
last valid rise in blocks. `dungeon.spring_window` tracks Maxor's crystal phase.

`dungeon.spring_ready` fires on an eligible crossing with `steps` and, when known,
`height`. `dungeon.spring_jump` fires for each measured jump and `dungeon.spring_record`
for a new best at that step. Both give `steps` and `height` in blocks.

### Not verified yet

- Record the pling, launch and eating sound IDs, positions or relative flags, plings
  per step and maximum charge. Check whether every jump launches audibly and what eating means.
- Check that `SoundHeard` still arrives with game sounds turned down.
- Measure heights by step and tune `ready_steps` to reach the F7 crystals.
- Confirm Maxor's entry and “Pathetic Maxor” bracket the crystal phase on F7 and M7.

## Next (part 2)

Remaining puzzles, F7 terminals other than Starts With and Order, room detection and the map.

## Puzzle status (`dungeons.puzzle_status`)

**Architect's First Draft** (`draft`, on by default) adds one local line per newly failed
puzzle before boss entry. It leaves the original failure visible. The reminder checks
inventory first. For sacks it gives the count and the command to type yourself,
`/gfs architect's first draft 1`. Both this reminder and the Croesus key mark accept only
exact sack readings at most 24 hours old. Joining with failed rows gives no reminder.
Whether a draft still resets Quiz needs a live check.

Puzzles shows how many rooms are open and who solved or failed each one. Open rooms come
first, followed by failed, solved and unknown rows. Within each group the first tab order
sticks. A long list ends with a count of extra rows, within eight rows in all.

The panel scans the whole tab list. A sparkle means open, a check means solved and a cross
means failed. Other symbols show as unknown. A result in chat appears immediately, even
before the room appears in tab. A completed tab row can correct the result and supply a
player in parentheses. Without a name the panel keeps the one from chat. A delayed open
row cannot undo a result. A row the tab itself showed as failed and then as open again was reset
with Architect's First Draft: it counts as open, and a second failure is told again. Missing rows stay until reset, with a hint such as `2 of 3 read`.
Results stay through the boss fight; a new run, floor or profile clears them.

### Values and rules

- `dungeon.puzzles_total` counts tracked rooms. `dungeon.puzzles_open`, `dungeon.puzzles_solved`
  and `dungeon.puzzles_failed` count known states. `dungeon.puzzles_open_names` lists open rooms
  in order, separated by commas.
- `dungeon.puzzles_state` is `none`, `open`, `has_failed` or `all_done`. A failure takes priority.
  Unknown states or missing rooms prevent an early all-clear.
- `dungeon.puzzle_solved` and `dungeon.puzzle_lost` carry `puzzle`, `player` and run `seconds`.
  Losses also carry `text` (empty for tab only). Unrecognized failures leave `puzzle` empty.
  A confirming tab update does not repeat a chat result. `dungeon.puzzles_cleared` carries
  `seconds` once per run when every puzzle is solved and at least one is known.

### Settings

Under `dungeons.puzzle_status`, `enabled`, `hud`, `who` and `before_run` default on.
Turn off `who` to hide names or `before_run` to wait for Time Elapsed. Turn on `hide_done`
to remove solved rows after 30 run seconds while keeping the headline. Hiding the HUD
leaves the values available.

### Not verified yet

Use `/sbu record` through a full run with a solve and a failure. Check the Puzzles or
Dungeon Puzzles header and count, all room names (Tic-Tac-Toe versus Tic Tac Toe,
Higher Or Lower versus Blaze), Teleport Maze trailing space and `???` before reveal.
Check which rooms list players, extra glyphs, failure timing between chat and tab,
Oruo's wrong-answer line, Blaze wording and any other solved messages. Check the boss
room and short floors too.

### Not in this run

The panel never sends party chat or other automatic messages. Per-room timers and room
names need the map reader. Solver help, sounds and titles stay with their own features.
There are no Architect's First Draft shortcuts, map changes, score changes or changes to
the existing DungeonRun puzzle row.

## Blessings (`dungeons.blessings`)

The team card puts Power and Time first, then Life, Stone and Wisdom. Other names follow
alphabetically. Levels use plain numbers. Empty rows disappear, and the card stays hidden
until a blessing is active. Hold the details key for the last finder when chat names one.

In Marc's recordings "A Blessing of Power was picked up!" has no level: it stands in the "DUNGEON BUFF!" line and the tab list, which is where we read it.

Chat adds a pickup immediately. In `Power ~29 +5`, the team has an estimated 29 levels
including the latest five. Every ten ticks the feature checks the Tab footer. A rise
replaces the estimate with the displayed total. Once a section has been seen, an
unconfirmed pickup expires after five seconds. With no section yet, estimates persist.
A missing section preserves totals. An explicit empty section clears confirmed levels.

A Tab rise can arrive first. Chat within two seconds can supply the name without a second
gain. Different messages for the same type and level within 1.5 seconds count once.
Repeated messages of the same kind count separately. The first section sets a silent
baseline. Boss entry keeps the buffs. A new floor, elapsed time going backwards, a
profile or server change, leaving the dungeon or switching the feature off clears state.

Rules read `dungeon.blessing_power`, `dungeon.blessing_time`, `dungeon.blessing_life`,
`dungeon.blessing_stone` and `dungeon.blessing_wisdom`. Missing types become zero once Tab
shows the section. `dungeon.blessings` lists totals and `dungeon.blessings_estimate` flags
unconfirmed levels. `dungeon.blessing_gained` carries `type`, `level` gained, `total`,
`player` (empty if unknown) and `source` (`chat` or `tab`).

Under `dungeons.blessings`, `hud`, `finder`, `show_life`, `show_stone` and `show_wisdom`
default on and change only the card. `flash_seconds` defaults to 5 (0–15, zero hides
the gain). Turn on `alert_time` for a local line when the team gains Time.

### Not verified yet

Record a full F7 run from the first blessing through the boss. Check the footer heading,
order and extra text, whether levels stack, every pickup message, duplicate messages
and text after the exclamation mark. Capture the Quiz reward and Time in Tab, and the
Wizard's exact line. Check footer lag, whether the section remains in the boss room
and whether Tab settings can hide it. The shared parser needs a recognized Tab column
heading before it exposes the footer.

### Not in this run

Stat amounts and percentages need more evidence. The snapshot covers only Life and
Power, and Paul's Benediction changes the amounts. No chat or item hiding, drop markers,
party messages, run or floor history, score card changes or per-type colours.

## Melody terminal (`dungeons.terminal_melody`)

On by default, display only. In `Click the button on time!` the cell of the running row under the magenta column is purple.
When the lime pane reaches it, that cell and the lime button turn green: click now. The board is read as Odin reads it
(magenta pane, last lime pane and button; `MelodyHandler.kt`, commit `925f0863`), with any number of rows. The community wiki
says three rows since SkyBlock 0.27.2, four before (page Terminal, read 2026-12-24).

`dungeon.terminal_melody_left` and `dungeon.terminal_melody_total` count rows. `dungeon.terminal_opened` carries
`terminal = melody`, `left` and `total`. Under `dungeons.terminal_melody.`, `button` lights the button and `floor7_only`
allows F7, M7 or an unknown floor; both are on. There is no cleared trigger: nobody has recorded the last picture.

**Not verified yet.** Record one: the item ids, whether finished rows keep a lime button, how fast the pane moves, and
what a click at the wrong time does (the wiki says about two seconds of waiting, without a source).

## Terminal sounds (`dungeons.term_sounds`)

Off by default. Turn it on and try `/sbu practice order 100`. A correct click gives a ping
after the simulated delay. The last click gives just the level-up sound. Each board in a
practice section has its own finish. See [sound choices](customization.md#sounds).

In a dungeon the first board is silent. Order checks the next number, Panes checks a newly
lit pane, Starts With and Color check a newly selected target, and Same Color checks one
step that brings the terminal closer to done, on any of the equally short ways. Misses, repeated snapshots, changes to several slots and
Melody movement give no click cue. A solved board or your own terminal line finishes the
attempt once. Like Terminal times, the line can arrive up to 1.5 seconds after closing.
Melody waits for the line. This works with Terminal times switched off.
Hypixel closes and reopens a terminal after each click (Skyblocker `ContainerSolverManager.java`).
Within half a second the new board is compared with the one before it.

Only the positional note-block pling at volume 8 and pitch 4.047619 is replaced during
the terminal and for 500 ms after accepted progress. Melody keeps it, since
no click cue takes its place there. Team progress, gate and Core lines
let one matching note through. If the note was already muted within 100 ms, a local
pling stands in. Identical simultaneous notes have no player ID. Use Keep server pling
to leave all server audio alone.

**UNVERIFIED** until an F7/M7 recording checks the signature (Odin `TerminalSounds.kt`
only), menu reply delay, batched updates and ordering of team chat and audio.

## Terminal times (`dungeons.term_times`)

On F7 and M7, Goldor's greeting or a late team counter starts tracking. Opening Order,
Panes, Starts With (Letter), Color, Same Color or Melody starts your timer. Only your
own terminal activation line confirms a finish. The timer ends at the earlier of that
line and menu close. Closing leaves 1.5 seconds for confirmation. Reopening the same
kind within 0.5 seconds continues the attempt. Resets cost time. Without a matching
player name there is no personal time. Other players contribute only to counts.

Section 1 starts at the greeting. As in Odin's `TerminalTimes.kt`, the first three
sections need both a full counter and a destroyed gate, in either order. The later
signal starts the next timer. The core opening ends section 4. Repeated counts do
not change the timer or personal tally. A lower count means a missed boundary: with a
different total the next section, with seven again section 4 (or unknown if section 2 was never seen). Unknown starts get no time or best.
On a late join, /8 identifies section 2 and /7 alone
leaves the section unidentified. An unknown floor permits timing without a section
record. Timing stops after section 4 or at the core. The card hides eight seconds
after the core opens.

Per profile, F7 and M7 share each type's fastest real time, fastest available server
tick estimate and last 20 real times. Only 0.30–120 seconds enter these records.
Section bests are separate per floor. The first result establishes a baseline.
The signed difference uses the previous best. Expand the card for ticks alongside
seconds, the updated median, your run count and finished sections. Counted
[heartbeats](game-state.md#server-heartbeats-503) give whole ticks. A `~` marks an estimate from
world time or a short projection. Client-only readings are omitted.

Enabled by default. Under `dungeons.term_times`, `hud`, `line` (one local line),
`sections` and `ticks` default on. `best_sound` defaults off. Display settings leave
tracking active. Nothing is sent, clicked or blocked.

Values under `dungeon.term_` are `last` (type ID), `seconds`, optional `ticks`,
`best`, `delta` (zero on first), `mine`, `section` and `section_seconds`.
Rules can use `dungeon.term_done` with `terminal`, `seconds`, `ticks` (−1 when absent),
`best`, `delta`, `new_best` and `dungeon.term_section_done` with `section`, `seconds`,
`best`, `new_best`, `mine`. Best and delta use seconds. Zero best means unavailable.

### Not verified yet

Record the close/chat order and delay, window reopens on clicks or resets, the Melody
title, counter resets and the 7/8/7/7 totals. A live recording is still needed to
confirm whether an early device can repeat the previous counter (for example,
a terminal at 1/7 followed by a device at 1/7). Check whether nicknames match the local
name. A mismatch prevents a time.

### Not in this run

Party messages, teammate times, locations, missing terminals, practice, device timing,
in-menu timing and changes to solvers or dungeon splits.

## Goldor tasks (`dungeons.terminal_hud`, #758)

On F7 and M7, Storm's defeat or Goldor's greeting starts section 1. The card shows
the team counter, terminals, levers, device and gate. Expand for each player's
contribution, yours first. The card counts nearby open tasks from the game's own
floating names. The nearest row shows the closest one and its distance, even if
that kind's marks are off. A missing name within 40 blocks drops immediately.
Farther away it expires after 30 seconds without a sighting.

Terminals have the numbers of [Skyblocker](https://github.com/SkyblockerMod/Skyblocker)'s list (LGPL-3.0-or-later, commit
`a82a6ab4`, `goldor_tasks.csv`, built by `tools/dungeons/build_places.py`): 29 places by section. A place only
names a task whose own floating name we see within five blocks of it. Nothing is marked or listed from the table alone. So the card says
**Terminals 2/4 · open 1 3** and **Nearest: Terminal 3 14 m**, the last call says “Last: terminal 3” (only “Last: terminal” right
after another terminal, whose name can still be in sight), and a mark of another section
reads “S2 Terminal 1” and is never the nearest. Levers and devices have no number. A name at an unknown place keeps
its plain kind. The list was added by a Skyblocker contributor in their pull request 934 with no other source named.
The places were not checked in the game by us.

After a disconnect the section, counter, gate and tally go on once the sidebar shows the same run (same server, floor
and run clock). What the team did meanwhile was missed: an open task of the section in sight proves that it still runs.
Without that, a counter that jumped by more than one, or a counter of seven after section 2 was missed, shows `?`.

Joining late shows `?` until a total of eight identifies section 2. A full
counter waits for the gate, unless it broke early or this is section 4.
**Who is on Melody** (`melody`, on): when a teammate's mod says so in party chat, the card shows "Sam · Melody 2/3". It
goes when they finish a terminal, die, or say nothing for 40 seconds. Only messages that say nothing but Melody and the
progress count, in the wordings of Odin, NoammAddons, NoFrills and devonian. Odin's own progress display between its users goes
through a server of theirs, which we do not read. We never send such a message.

A falling counter or a repeated non-device count suggests a missed boundary.
A device at an unchanged count goes into the player's early tally. A later
section with a gap can credit it. Other missing tasks stay unknown, so the
server counter gives the reliable total left. The last task gets one local
line. At the Core, marks disappear and the tally stays for eight seconds.

### Values and rules

Under `dungeon.p3_`, use `section` (absent if unknown), `done`, `total`, `left`,
`terminals_left`, `levers_left`, `device_done`, `gate` (closed, destroyed, none),
`state` (working, waiting_gate, done), and optional `nearest` (the kind), `nearest_name` (such as `Terminal 3`) and `nearest_distance`.
All withdraw at the Core. Triggers use the same prefix and section zero means unknown.

- `task_done` carries kind, player, by_you, early, section, done and total.
- `last_task` carries section, kind (possibly unknown) and task (`Terminal 3`, or empty when we cannot tell).
- `gate_destroyed` carries section and early.
- `section_done` carries section, terminals, levers, device, unassigned and mine.
- `phase_done` carries tasks and mine for the whole phase.

### Settings

Enabled by default. Under `dungeons.terminal_hud`, `hud`, `tally`, `melody`, `nearest`, `marks`,
`mark_terminals`, `mark_levers`, `mark_devices` and `alert_last` start on.
`compact` and `sound` start off. `max_marks` defaults to 6 (1–16).

### Not verified yet

Record the three open names, their finished text, range and whether later names
exist from the start. Check both gate lines (automatic and player break), the
wiki's five-second delay, that every name is within five blocks of its place, early-device and next-section counters, totals of
7, 8, 7, 7 and the local name when nicked.

### Not in this run

No through-wall marks, beams, marks from the table without a name seen, player positions,
sending party messages, hidden names, changed titles or sounds, gate
countdown or API changes. Times and the separate early-device issue in
`TermSections` stay with `dungeons.term_times`.

## Terminal practice (`dungeons.term_practice`)

Run `/sbu practice` anywhere with a player, including singleplayer. Pick a board or use
`/sbu practice <order|panes|starts_with|color|same_color|melody|random|section> [ping]`.
For example, `/sbu practice panes 100` delays each click by two ticks. Random picks one board.
Each new board ignores presses until its first client tick. Timing starts on the first
playable click (including a miss), before simulated ping. Section keeps that clock running
across four distinct random boards until the final solve.
Esc abandons the run and drops pending clicks.

- **Order** uses 10 shuffled stacks across two rows. Click the lowest red number first.
- **Panes** toggles one of 15 panes. Turn all of them lime.
- **Starts With** uses 21 names and one of A B C D G M N R S T W. Select each match once.
  A naturally shiny target changes to a glinting book when selected.
- **Color** uses 28 items. SILVER means light gray. Select each matching item once.
- **Same color** cycles nine panes forward on left click and backward on right click.
- **Melody** advances when a button click takes effect while lime is aligned with the target.
  There are three playable rows between two marker rows.

The first five use the live readers on local `Menu` snapshots. Order uses the next stack,
Panes uses `PaneSolver` with `SINGLE`, the two selection boards use remaining matches and
Same color uses the shortest two-way `ColorCycle` plan and takes any step that shortens the way. Generation rejects solved boards and
requires a plan. Melody checks alignment locally and needs three hits. The start menu shows
last, best, median and the latest clicks used versus optimal in this session. Wrong clicks
stay quiet. Click Reset bests twice within three seconds to clear practice history.

With **Marks on** (the dye in the start menu, setting `marks`, on by default) the boards carry the marks of the live helpers in
their default look, and they move on with your clicks under simulated ping as they do in a dungeon. Every press of a fast
double click counts.

Under `dungeons.term_practice`, `enabled` defaults on. `ping` (0–500 ms) and `jitter` (0–100 ms)
default to zero. Each click samples ping ± jitter, floored at zero and rounded up to ticks.
Clicks apply in order and never spill into the next board. `melody_speed` is 4–20 ticks per
step (default 10). `best_line` defaults on for one short line on an improvement. The first
time sets the baseline silently. Hidden `practice_times` stores a separate TermBook-format
history for each board and section, with a best and up to 20 recent times. Live
`dungeons.term_times` records are untouched.

Values are `dungeon.practice_open`, `dungeon.practice_last` (kind), `dungeon.practice_seconds`,
`dungeon.practice_misses` (last finished run) and `dungeon.practice_best_<kind>` in seconds
for the six command words and section. Stored bests load silently. The command fires
`dungeons.term_practice_open` (terminal, optional ping). Completion fires `dungeon.practice_done`
(terminal, seconds, clicks, best_clicks, misses, ping). Only beating a prior time fires
`dungeon.practice_best` (terminal, seconds, previous).

The experimental `ClientMenus` service shows a local vanilla chest. Its screen is excluded
from menu capture. No inventory transfers or server clicks occur. Only the open trigger
listener runs while idle. The screen ticks the model while open and reads items on version changes.

The counts of 10 and 3 are those of SkyBlock 0.27.2 (community wiki, page Terminal, read 2026-12-24).

**Not verified yet.** Compare Melody speed, row count and button column 7 with live play.
Check the letters and match counts, single-pane toggles, backward right clicks and queued
click order under lag. Check the container look in the game test screenshots and then in game.

**Not in this run.** An opening key bind,
Lights On and Target Practice devices, online leaderboards and movement
through Goldor's full phase.

## Devices (`dungeons.devices`, #870)

In F7/M7 phase 3, Storm's defeat or Goldor's greeting starts observation even before the floor
is known. The progress counter also works on a confirmed seventh floor. The Core, run entry or
end, travel and profile changes clear everything. The dungeon card and visible-only marks appear
at one device at a time. No coordinates ship or persist.

- **Target Practice** takes priority. On your light weighted plate, blue terracotta turning emerald
  within 24 blocks starts the board. Distinct targets establish a constant x or z within six
  blocks of the first. The live target is outlined green. Emerald returning to blue counts as
  a hit and leaves a filled mark. Stepping off hides everything immediately. Hits still count
  for under a second, and longer than a second away resets the attempt. If the change hook is
  unavailable, a 24 horizontal by 12 vertical radius emerald scan estimates hits (shown with ~).
- **Lights On** finds the nearest plane of four or more levers within eight blocks of standing
  eye height (feet plus 1.62). It allows a span of five sideways and four vertically, excluding
  levers within two blocks of Not Activated. The optional `Mobs.blockPowered` read uses the
  BLOCK recording's maxHealth field because flips keep the same block id. Only known off levers
  count and get outlines. Unknown readings alone give no guidance. One second with all known
  levers powered completes the device.
- Your device completion line or the nearby device tag becoming Active within 16 blocks also
  finishes either board. Another player's line alone does nothing. An Active tag within two
  seconds confirms it, as does the tag alone. Already Active on arrival stays silent. Done
  lasts three seconds at the board, once per device per phase. No title, sound or chat.

Settings under `dungeons.devices` are `enabled`, `hud`, `targets`, `lights`, `marks_hit` (all on),
and `color_target`, `color_hit`, `color_lever` (RRGGBB or AARRGGBB, empty for defaults).
Values under `dungeon.` are `device_at` (target_practice or lights_on), `device_state` (working
or done), positive `target_hits`, `target_up` while live and known `lights_left`. Triggers under
the same prefix are `target_hit` (hits, seconds), `device_done` (device, by_you, how, seconds,
plus bow hits) and `device_reset` (device, hits, only after scoring). Only own chat confirms
by_you. Watches and mob demand run only in phase. Mob updates supply proximity and state,
one five-tick task handles board timeouts, and marks rebuild only on changes (16 bow or 8 lever).

**Not verified yet.** Record both devices. Check emerald, blue terracotta and plate ids, hit
versus reset transitions, plane, size, repeats and step-off timing. Check lever count, layout,
lamps and whether off means flip. Verify single-block events and the hook line in `/sbu status`,
Inactive and Active distances, both `completed a device! (n/m)` lines and any other device chat.
Confirm sections (Lights On believed 2, Target Practice 4). Detection ignores section numbers.

**Not done yet.** Lamp logic, teammate progress, party messages, personal bests and timers
(see `dungeons.term_times`). Aim help, automated actions and input changes are excluded by rule.

## King relics (`dungeons.relics`)

After Necron's last line on M7, small labels mark the five places where relics appear and count
down to them. A label goes when its relic is picked up, all go while you carry one, and after 30
seconds nothing is left. The places and the 42 ticks are OdinLegacy's (BSD-3-Clause, one source for
the places). devonian counts 45 ticks from the same line. NoammAddons counts 61 from another moment.

In M7 P5 (Wither King), carrying a King relic marks its cauldron and starts a timer.
The item identifies the phase even before the floor appears. Any inventory slot counts.
Nothing goes to party chat.

Cauldron corners from Odin `KingRelics.kt` (BSD-3-Clause). OdinLegacy has the same ones. Not checked live.

| Relic item ID | Corner (x, y, z) |
| --- | --- |
| `GREEN_KING_RELIC` | 49, 7, 44 |
| `PURPLE_KING_RELIC` | 54, 7, 41 |
| `BLUE_KING_RELIC` | 59, 7, 44 |
| `ORANGE_KING_RELIC` | 57, 7, 42 |
| `RED_KING_RELIC` | 51, 7, 42 |

Right-click a cauldron (including filled variants) or an anvil within one block of the
corner on each axis. The relic must leave inventory within two seconds to confirm placement.
The time ends at the click. Losing a relic without a matching click clears the marks silently.
Each pickup starts a new timer. A relic present on the first snapshot is partial.
Only complete times from 0.20 to 60 seconds count toward the colour's best and last 20 times.

### Settings

Under `dungeons.relics`, `enabled`, `beam`, `outline`, `timer` and `line` (local placement
message) default on. `guide_line` draws a line from your eye to the block and `best_sound`
plays on an improvement. Both default off. `spots` (default on) shows the places after Necron and
`spawn_ticks` (default 42) sets the countdown.

### Values and triggers

- `dungeon.relic_spawn_ticks` counts down until the relics appear.
- `dungeon.relic_current` is the lowercase colour and `dungeon.relic_seconds` counts tenths in seconds.
- `dungeon.relic_last`, `dungeon.relic_last_seconds` and `dungeon.relic_last_ticks` give the last
  colour, real time and server ticks when measurable. `dungeon.relic_best` is that colour's best
  in seconds. `dungeon.relic_delta` is last minus previous best, absent on the first.
- `dungeon.relic_picked` and `dungeon.relic_lost` carry `relic`. `dungeon.relic_placed` adds
  `seconds`, `ticks` (−1 if unavailable), `best`, `delta` (zero without a comparison) and `new_best`.

### Not verified yet

Record M7 P5 to check the five places and their countdown, all five corners, the cauldron block ID, whether the click fires
`BlockUsed`, the relic slot (expected hotbar index 8), display name and any pickup or placement
chat. Check whether relics can be dropped or passed, which would count as lost.

## M7 dragons (`dungeons.m7_dragons`)

The Dragons card puts your target first. It shows spawn countdowns and live health as a
share of each dragon's highest observed health. Unknown health stays blank. Spawn boxes,
labels and alerts are local. Nothing clicks or sends a message. The header counts dragons done
out of five. The Wither King's line confirms a kill at the statue. A dragon that died elsewhere
comes back, so its row returns with the next spawn and one line says so.

The M7 sidebar floor and Necron's final line open the phase. A one-second M7 position
check also catches a missed line or reconnect at y below 45, x 0–115, z 40–140.
The end cue, another floor, island, server or profile clears the phase. Outside the phase
there are no body, block or particle watches. Missing packet support leaves health available.
A dragon already in a box links silently without a start time.

Coordinates from Odin `WitherDragonsEnum.kt` (BSD-3-Clause), not checked live. Differences between
sources: Blue's box starts at y 13 in Odin and at 16 in the three others (ours: 16). Red ends at
x 37.5 and Orange at z 76 in devonian. Statue heights differ by four blocks (NoammAddons and
devonian 18 or 19) and Purple's statue is at z 128 in NoammAddons, so ours accepts the statue's
column within five blocks. All agree on the 100 ticks from flames to spawn. Flames count at y 19
and at y 27, where only devonian looks too.

| Colour | RGB | Flame x | Flame z | Spawn | Statue | Box min | Box max |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Red | FF5555 | 24–30 | 56–62 | 27,14,59 | 32,22,59 | 14.5,13,45.5 | 39.5,28,70.5 |
| Orange | FFAA00 | 82–88 | 53–59 | 85,14,56 | 80,23,56 | 72,8,47 | 102,28,77 |
| Green | 55FF55 | 23–29 | 91–97 | 27,14,94 | 32,23,94 | 7,8,80 | 37,28,110 |
| Blue | 55FFFF | 82–88 | 91–97 | 84,14,94 | 79,23,94 | 71.5,16,82.5 | 96.5,26,107.5 |
| Purple | AA00AA | 53–59 | 122–128 | 56,14,125 | 56,22,120 | 45.5,13,113.5 | 68.5,23,136.5 |

### Settings

- `enabled`, `hud`, `boxes`, `timers`, `title` and `danger` default on. A fifth spawn
  with four alive takes precedence over the target title. `health_labels`, `guide_line`,
  `sound` and the local `kill_line` default off. `unit` defaults to `seconds` or accepts `ticks`.
- Spawning dragons take priority over live ones. The earliest spawn wins unless others
  start within `split_ticks` (10 by default, range 0–40). The title waits for that window.
  `order` ranks a split, defaulting to `orange green red blue purple`: one team takes the
  first, the other the last. Without a split everyone takes the first of `together`,
  by default `red orange blue purple green`. Unknown words are ignored and missing colours
  follow in default order. Both orders match OdinLegacy or posts on hypixel.net
  (threads 5788844 of 2024-10-19 and 5479620 of 2023-08-31).
- `side` accepts `first`, `second`, `none` (spawn order) or the default `auto`.
  Berserk and Mage take first, Archer and Tank second. Healer uses `healer_side`
  (first by default, or second). Unknown class uses spawn order. A split needs Blessing of
  Power `split_power` (default 22), or `split_power_purple` (default 19) when Purple is one of
  the two. A Blessing of Time adds 2.5. These are OdinLegacy's numbers. Paul's bonus is not
  counted. An unknown blessing does not stop a split.
- `missed_line` (on) says when a dragon missed its statue, only after one kill at a statue was seen.
  `spray` (on) marks a dragon that has Ice Spray. `hide_tint` (on) leaves out the red flash
  of a hit dragon, during this phase only.

### Values and triggers

During the phase, rules can read `dungeon.dragon_priority`, `dungeon.dragon_priority_ticks`
while spawning, `dungeon.dragon_priority_health` when known, `dungeon.dragons_alive`,
`dungeon.dragons_done` and `dungeon.dragons_spawning`. A timed kill sets `dungeon.dragon_last`,
`dungeon.dragon_last_seconds` and `dungeon.dragon_best` for that colour.
Only confirmed deaths with known starts and durations from 1 to 300 seconds update
the profile's last and best. Statue air and 50 ticks of absence end tracking without a time.

- `dungeon.dragon_spawning` supplies dragon, priority and split after the split window.
- `dungeon.dragon_spawned` supplies dragon on a timed spawn.
- `dungeon.dragon_killed` supplies dragon, seconds (−1 if unknown), best (0 if none),
  new_best and real. Only an observed death sets real.
- `dungeon.dragons_danger` supplies alive.
- `dungeon.dragon_counted`, `dungeon.dragon_missed` and `dungeon.dragon_sprayed` supply dragon.

### Not verified yet

Needs recording via the optional M7 dragons playtest. Check 20 flames at y 19 (or 27) with
integral x/z and spread 2/3/2, the 100-server-tick delay, every range, box, label and
statue corner, and whether a kill changes the statue to air. Check the billion-scale
client health, zero or death animation, 128-block coverage and 50-tick loss threshold.
Confirm earlier rooms stay at negative x/z outside the fallback. The colour order and
class sides are community conventions for Marc to confirm. Check that the red flash stays away and
that packed ice on stands means Ice Spray on that dragon.

### Not done yet

OdinLegacy and NoammAddons also list how long after a spawn a dragon can be killed early (red 50,
orange 62, green 52, blue 47, purple 38 ticks). The numbers share one origin, so there is no window yet.
Party calls are excluded by the information-only rule.

## Kuudra splits (`dungeons.kuudra_splits`)

The timer lives in dungeons to share its split records, HUD calculations and server clock.
It works in both `kuudra` and `kuudras_hollow`. It only displays information locally.

Elle's supplies-in-lava line starts a fresh clock. The sidebar has ten seconds to supply
the tier. A phase cue before the tier is known cancels the attempt. Joining late gives no
estimate. The sidebar's Time Elapsed is shown separately and never adjusts the timer.

| Tier | Phases in order |
| --- | --- |
| T1 Basic and T2 Hot | Supplies, Build, Kill |
| T3 Burning and T4 Fiery | Supplies, Build, Stun, Kill |
| T5 Infernal | Supplies, Build, Stun, Damage, Lair |

Supplies ends at Elle's collection message. If combat detects the final delivery first,
we remember its time and wait up to three seconds for Elle. The Ballista ready line
ends that wait immediately and finishes Build. Stun ends at the first distraction line.
Damage ends at Elle's lair question. Only `KUUDRA DOWN!` ends Kill or Lair. POW is ignored.

A missed boundary leaves gaps on both sides. Observed cues can advance past missing
phases. Unverified cues only count in their own phase. Only completed runs save real-time
segment and cumulative bests per tier and profile, plus the last ten sets of marks.
A first time establishes the baseline. Leaving, changing profile, server or tier, a fresh
connection, a new start or 30 minutes without completion discards an unfinished attempt.

Pace adds completed time, the greater of live time and the current phase best, and
all later phase bests. It needs all those bests. Expand for completed phases, tick time
when both endpoints have readings, pace versus run best, sum of bests, lag and Hypixel time.
The result names the biggest loss or counts improved phases against previous records.

Under `dungeons.kuudra_splits.`, `enabled`, `hud`, `ticks` and `summary` default on.
`lines` adds local phase messages and `best_sound` plays a chime for a new run best.
Both default off. Summary takes priority on the last phase. `result_seconds` defaults
to 20 (0–120, zero hides immediately).

Live values under `kuudra.` are `split` (lowercase phase), `split_seconds`, `split_delta`,
`run_seconds`, `run_pace`, `run_lag`, `run_best` and `sum_of_best`. Unknown values are absent.
`last_run_seconds` survives the result until leaving or a session or profile reset.

- `kuudra.split` fires once per recorded phase end with numeric `tier`, display `name`,
  `seconds`, `ticks` (tick time in seconds), `total`, `best`, `delta` and `new_best`.
  Missing starts give −1 seconds and missing tick time gives −1. Here `new_best` means
  faster than your best so far. Only completed runs confirm and count phase bests.
- `kuudra.run_done` gives `tier`, `seconds`, `lag` (−1 if unavailable), `best`, `delta`,
  `new_best` and `phase_bests`. Both events use previous bests in seconds and signed
  differences. Missing comparisons give zero delta. First times give false for `new_best`.

### Not verified yet

Record each tier. Confirm the supplies and stun lines, a single start on each tier,
a standalone `KUUDRA DOWN!`, the order of POW, lair and completion, whether T1 or T2
ever needs a stun, when Time Elapsed starts and what a wipe prints.

### Not in this run

Fuel, eaten, individual supplies and Fresh Tools splits, party messages, a history
screen, rewards, runs per hour (`kuudra-records`, `kuudra-profit`), body health splits,
a SupplyRun fix or changes to DungeonSplits, SplitHud or SplitRecords.

## Kuudra history (`dungeons.kuudra_records`)

Each profile keeps the newest 100 finishes per tier plus lifetime counts, timed count,
total time, best time and date, and unfinished count. A standalone `KUUDRA DOWN!` counts
once in ten seconds if the sidebar gives a tier at completion or during this attempt.
A same-tick, same-tier Kuudra splits result supplies time and lag. With Kuudra splits off the history
measures both itself from Elle's line and fires `kuudra.run_done` (`phase_bests` 0, `best` from the history).
Joining late still counts. A dash means unknown and those measurements stay out of the statistics.
Results wait in memory until the profile ID arrives.

With [Played before](#run-history-dungeonsrun_log-1457) on, the Hollow (live mode `kuudra`) requests the official party roster
on entry and at the start. At `KUUDRA DOWN!` a party UUID must resolve to a name and that name must still point to the same UUID
in the current listed players. This excludes unlisted players, unrelated tab entries and NPCs. We skip self and keep at most
three others. Missing party data, an unknown local name or an ambiguous group leaves the run anonymous. A departure after the
line cannot change that snapshot. An untimed finish still has a tier. Abandoned attempts get no names.
The local `mates1` through `mates5` labels attach names by finish timestamp to the newest 100 rows of each tier. Older versions
still read the original rows. A damaged name line cannot change the times or totals. Streamer mode, turning off
Played before and `/sbu runs forget` also remove names from the open page.

After Elle starts a run, another start, a new server, a fresh connection or 30 minutes
without completion adds one **Not finished** for a known tier. Switching profiles drops
the attempt. The percentage uses finished and unfinished attempts together.

**Kuudra history** shows the current or last tier, runs, last time, best and typical
time (median of up to 20 recent timed runs). Expand for today's local count, the median
of up to 20 known paid offers (after their cost), unfinished attempts, and the last five times and offers.
The card compares the median of the last five times with the previous five. Green means faster.

`/sbu kuudra` opens [Run history](#run-history-dungeonsrun_log-1457) anywhere in SkyBlock, with finishes
from all tiers together by local day. `/sbu kuudra 5` opens T5. The title button cycles tiers with finishes.
Pick a finish for time against the tier's lifetime best and recent median, lag, paid offer and teammates when known.
The page compares the last ten finishes with the ten before when all have times. Without a window the original
one-line answer gives the selected tier's totals and last ten finishes.

The first Paid Chest opened on the fight server supplies the offer from the first item
with readable contents and cost. Missing prices leave it unknown. The amount subtracts
the listed cost and says nothing about whether you claimed it. A cost named as a Kuudra Key
is priced by `combat.kuudra_profit` (trigger `combat.kuudra_chest_value`), so with that feature
off those offers stay unknown. The Kuudra chest marks also live there.

The feature, `hud` and `chest` start on. The card itself starts hidden in `/sbu hud`. Turning off `chest` keeps past offers.
`result_seconds` defaults to 30 (0–300). Turn on `on_isle` to keep the card visible
on the Crimson Isle once you have a finish.

Values under `kuudra.records_` are `tier`, `runs`, `today`, `unfinished`, `chest` (coins),
`best`, `typical` and `last` (seconds). Unknown values are absent.
`kuudra.run_recorded` carries tier, seconds, runs, today and typical (unknown times use -1).
`kuudra.run_unfinished` carries tier and count. `kuudra.paid_chest` carries tier and coins.

### Not verified yet

Record which Paid Chest item carries contents and cost, whether it opens on the fight
server, what a failed run prints and whether `KUUDRA DOWN!` can appear twice.

### Not in this run

Vesuvius, free chests, rerolls, a full history screen, party statistics
or messages, and changes to KuudraSplits, SplitRecords or Croesus.

## Rare rewards (`dungeons.rare_rewards`)

On by default in the dungeon and Dungeon Hub. Opening a chest alone stays quiet.
A personal `RARE REWARD!` chat line qualifies even if the menu was missed. A plain
item line qualifies only while a reward chest is open or for three seconds after
it closes, and only if listed or worth at least the threshold. Island and server
changes clear the window, recent matches and floor. The first matching line wins
for two seconds per item. A party announcement for the same item within three
seconds of your claim is treated as an echo. This can suppress a teammate's
simultaneous find. An announcement that names you is yours, whichever line comes first.

Under `dungeons.rare_rewards.`, `own` defaults to a three-second icon `notice`
with a rare sound (`sound`), with `line` and `off` alternatives. `party` defaults
to a quiet `line` and can be `off`. `show_value` includes known prices by default
and respects NPC valuation. Edit the 18 comma-separated `items` without regard
to case or a leading Shiny. Set `min_value` (default 5,000,000 coins) to zero
to use only the list and server flags. Changes apply to the next chat line.

When the Collection log shows its banner for the same item, this notice stays out. It waits half a second to know.

Your first claim starts `dungeon.rare_rewards_session` (count),
`dungeon.rare_reward_last` (item) and `dungeon.rare_reward_value_session`
(known coins). Repeats show the item's session count as “2nd today” and so on.
**Chest lines of other players** (`others`, default `rare`): their `RARE REWARD!` lines in chat are hidden unless the item is truly
rare: one of a short list (`RareRewardList.GREAT`: Necron's Handle, the Wither scrolls and the like) or worth `others_value`
(50,000,000 coins). `all` shows every line, `none` hides them all. Yours always stay.

Values clear when the feature stops. Both personal and party rewards fire
`dungeon.rare_reward` even with display off. Its fields are `item`, `item_id`,
`tier`, `floor` (last finished run, empty in the hub), `player` (empty for you),
`own`, `flagged` (server prefix), `value` and `count_session` (your count of
that item). Unknown text is empty and unknown value is zero. Chest profit
previews are independent. A first collection log unlock may also show its
banner. This feature never fires `drop.rare` or credits the log.

### Not verified yet

Record claim indentation, which items get a prefix, headers, separators and
glyphs. Compare Croesus claims in the Dungeon Hub. Check whether your own
announcement reaches you, before or after the personal line, ranks, a/an, shiny and starred names, and Kuudra paid chest lines.

### Not in this run

Kuudra chests, RNG meter progress, hiding chat, sharing to party, full-screen
item animation and per-floor history.

## Rare rooms (`dungeons.rare_room`)

Watch for Trinity while clearing if you see **Possible Trinity · 5 puzzles**.
The number comes from the Tab puzzle header, even when the rooms still show
as unknown. Five or more puzzles is a clue from SkyHanni's
`DungeonTrinityHelper.kt`, which cites [this forum discussion](https://hypixel.net/threads/best-way-to-get-trinitys-number-instead-of-acquiring-actual-friends.5489159/).
Only Trinity has a known puzzle-count clue.

**Trinity room** (or Tomioka, Duncan) follows when you enter it and [Dungeon rooms](#dungeon-rooms-dungeonsrooms)
recognises it from its blocks, also with that feature off. Nothing is said about rooms you have
not entered. It shows once per run, also after a rejoin, and a found Trinity stops the hint.
Press the Share key within a minute to tell the party `Trinity room found!`. Without the key
nothing is sent.

The feature checks changes to Puzzles and checks Tab every ten ticks. It can
warn once before the timer starts or through 60 seconds, including when the
header arrives late. A first timer above 60 seconds marks a late join and
suppresses the hint for that run. A tab that arrives before any timer can
still look fresh on reconnect. A floor change, timer rollback or profile
change clears the values and ignores the old tab until it changes.

Both `dungeons.rare_room.enabled` and `dungeons.rare_room.alert` default to on.
Turn off `alert` to mute the four-second line and keep widgets and rules.
Leaving the dungeon or disabling the feature clears the values immediately.
An existing line can finish its four seconds.

`dungeons.rare_room.rooms` lists the rooms to announce, separated by commas. It starts as
`Trinity, Tomioka, Duncan` and takes any room name the mod knows. `share` (on) offers the
party line to the Share key.

- `dungeon.rare_room` holds the found room. The trigger `dungeon.rare_room_found` has `room`,
  `type`, `floor`, `seconds` and `expected` (whether the hint came first).
- `dungeon.puzzles_declared` holds the count (Long) once seen. Tab checks
  stop at the hint, so the count then stays fixed for the run.
- `dungeon.rare_room_possible` holds `Trinity` (String) after the hint.
  The trigger of the same name fires once with `room`, `puzzles` (Long),
  `floor` (empty if unknown) and `seconds` (Long, zero before the timer).

### Not verified yet

Record which floors show five puzzles, how often Trinity appears on those
runs and when the header appears relative to the timer on entry and rejoin.
Check that Trinity, Tomioka and Duncan rooms are recognised: their cores come from Odin
(BSD-3) with the other rooms and have not been seen live by us.

### Not in this run

No automatic party message and no reading of other players' calls. Skyblocker's room data derives from GPL-3.0 DungeonRoomsMod
and cannot be included in this LGPL project.

## Party Finder (dungeons.party_finder)

Safe and enabled by default. Open the Catacombs Gate in the Dungeon Hub to learn your
selected class from slot 45. Then use `/pf` anywhere. Only Catacombs listings get marks,
so Kuudra heads in the same menu stay untouched. The helper only draws. It never clicks,
refreshes, joins, kicks, sends chat or looks up stats.

The corner shows E, F1–F7 or M1–M7; the panel says how many of five are in. Hypixel's lock
message takes priority and dims the slot. Green means your selected class is missing,
there is space and all listed minimums are satisfied. Amber means your class is taken.
Other parties stay neutral. Hover to see missing classes, how many of your
class there would be with you, requirements, lock reason, and members who are below your minimum or whom you have played with. A tick or cross
compares the class minimum with your last observed level. Unknowns have no check.
Your own Catacombs level comes from the Dungeoneering menu (Skills), with all class levels.
The dungeon tab list and the level kept by [Next floor](#next-floor-dungeonsnext_floor), which grows with every run, name it too.
The Party Finder itself proves it as well: once one party with a Catacombs minimum was red for your level, a party that is not
red for its minimum shows that you have at least that level. Until one of these is known a Cata minimum prevents green.

The tracker saves the selection and each observed class level per profile. Only your
own named listing, dungeon tab lines, the Dungeoneering menu, Next floor and Hypixel's own red mark teach levels. No name or level is inferred from
the leader, a party join or the selected class.

Settings under `dungeons.party_finder.` are `tint`, `floor_label`, `panel`, `dim_blocked`
and `mark_carries` (on), `mark_non_pug` (off) and `min_level` (0 disables warnings,
1–50 warns below the threshold). Carry needs both price and carry wording. Non-pug
marks permanent group or voice chat notes. Both marks can appear together.

Rules read `dungeons.party_finder_open`, `dungeons.party_finder_matches`,
`dungeons.selected_class` and `dungeons.class_level_<class>` (lowercase class id).
`dungeons.catacombs_level` is your Catacombs level as the menu shows it.
`dungeons.party_finder_match` supplies `floor` and `leader` for a newly matching leader
on refresh. Opening and island changes establish a quiet baseline. No default alert or sound.

### Not verified yet

The 2026-12-14-guide-1 capture confirms only the Party Finder title. Record complete
heads including your own, Kuudra differences, exact Dungeon, Floor and Members lines,
Empty slots, colours of lock lines and Catacombs Gate slot 45. Check the exact prefixes
of Class Level Required and Dungeon Level Required against Skyblocker's trailing-number
rule. `Floor: Entrance` is our variant of SkyHanni's line ending in Entrance.

## Dungeon rooms (`dungeons.rooms`)

Room identification works without the Magical Map. It runs (`RoomReading`) while this feature, room marks or rare rooms
is on; this feature's own switch ends its line and the names on the map. Every five ticks it checks
which [cell](game-state.md#dungeon-room-grid) you occupy. Two identical, separate reads
of its centre column confirm a core. The bundled table covers 140 names from Odin
`rooms.json` at 925f086 (BSD-3-Clause, see `data/dungeons/rooms.LICENSE.txt`).
Core 1140917779 belongs to both Ice Fill and Withermancer in that file. We omit it
from both so the name stays unknown. Skyblocker's skeletons and secret locations
derive from GPL DungeonRoomsMod. Keep them out of future waypoint data.

Only a room you enter can be named. In a multi-cell room, adjacent columns can confirm
additional segments of that same room. Other results are discarded.

The shape of a room narrows its rotation, and the blue terracotta in one roof corner decides it. An L has one way, shown by
the missing cell, and needs no look. A long room has two (0 or 180 along x, 90 or 270 along z) and a 2x2 has four (three cells
are enough to know the fourth), the same ways Skyblocker tries (`Room.getPossibleDirections`). Odin 925f086 (`DungeonRoom.kt`)
looks for the clay in single cells only and takes 0 for every 2x2, 0 along x and 90 along z. We look at that corner first, so both agree
where Odin is right; which of the two holds is not settled live. Single-block reads look at the possible corners until one is blue. The corners are read
one block each through `Mobs.watchBlock`, at any distance inside the room you are in, so a high roof or the far end of a long
room no longer matters (until 2026-12-25 a read reached 40 blocks). In a room of several cells the last corner left counts as
blue, so one corner of a long room is enough and three of a 2x2. A 1x1 always needs the blue block itself, because Fairy has none. Until the
rotation is known the room has its name but no marks and no way. Corners in a chunk that is not loaded are asked for again. Without a hit it looks again when you
come back, up to eight times. You are in the room everywhere below its roof. Only Supertall's roof (159) is above the
column that is read. Even Fairy requires evidence. `RoomFrame` uses the clay block as the origin on all axes.
Degrees run clockwise from northwest (0) through northeast (90), southeast (180) and
southwest (270). This differs from both Odin and Skyblocker.

`enabled` and `map_names` default on. Turn on `hud` for a single line with name, shape
and any known secret total. The line sits directly above the dungeon map by default,
leaving space below it for other cards. The entrance and unknown rooms stay blank. No sound, clicks
or messages. [Customization](customization.md#dungeon-rooms) lists the `dungeon.room`
values and `dungeons.room_entered` trigger. Start, island and server changes reset the
baseline. Boss entry releases all reads and clears the run.

### Not verified yet

Record full F1+ and F4+ runs with `/sbu record`. Check cell edges, doors, roof heights,
the Block{id} hash format, leading air and gold, bedrock padding, unknown cores and
catalogue counts. Check blue clay position and height in each shape, especially Fairy,
Entrance, Blood and Trap. Check the rotation of an L, which comes from the shape alone, and how soon a 1x4 and a 2x2 find their corner: nothing was played live.
Exact matching can miss a room after a single column block changes.

## Dungeon map (dungeons.map, #954)

The blue HUD card redraws the Magical Map in hotbar slot 9. The editor controls placement and scale.
The project rates this SAFE like `mining.hollows_map`. Hypixel names minimaps as disallowed. This
rating covers only a redraw of the item the server gives you. Never scan the world, predict unopened
rooms or draw a room, door or player absent from the item. No network calls or clicks.
Switching off `dungeons.map.enabled` removes the card, values and watch completely.

**With a bow in hand** the server puts the arrows in slot 9. The map is still yours, so the card goes on with the last map
id, as Skyblocker does. An empty slot, another map or another server ends that.

The client checks slot 9 every five ticks while watched. Changes in map ID, pixel checksum or
decorations produce a new snapshot. Rooms are read again only when the pixels change. Each such snapshot recalibrates from the square green entrance
(16 or 18 pixels, four pixels between cells, up to six rows and columns). If it is missing, the
[Odin floor offsets](game-state.md#dungeon-map-954) are provisional. The first grid of
a run needs your arrow in a discovered room; after that the card stays, also in a doorway or in the middle of a big room. Full-width gaps join adjoining parts, narrow connections
draw short door stubs. The card is as large as the floor: 4x4 rooms on the Entrance, 4x5 on F1, 5x5 on F2 and F3, 6x5 on F4,
6x6 above, worked out from where the grid starts. The score at the end is drawn on the same map over its whole surface
(first pixel filled, as in Odin): the card goes away then, because the end summary has the same numbers as text. Normal doors are blue-grey, Wither 119 amber like a
locked door in the world (black would vanish on the card), and blue-grey once both rooms are visited. Blood 18 red, fairy 82 pink.

| Room | Map byte | Card fill |
| --- | ---: | --- |
| Entrance | 30 | #28735F |
| Normal | 63 | #795640 |
| Puzzle | 66 | #774CAC |
| Trap | 62 | #B65A29 |
| Miniboss | 74 | #AC852C |
| Fairy | 82 | #BB618D |
| Blood | 18 | #A53648 |
| Unopened | 85 | #35435A |

A centre 119 also means unopened (?). A five-point cross votes on the check pixels.
White 34 means cleared, green 30 means all secrets, red 18 means failed. The Entrance ignores
checks, and Blood, red itself, only white and green. Other visible rooms start discovered. The legend (`legend`, off by default) names only the visible special kinds and wraps to the width of the map.

**What everybody is doing** (`team`, on). Under the map stands one small line for each teammate: who, what, and for how long
from ten seconds on. "Clears Altar", "Quiz", "Trap", "Blood", "Secrets" (more than six seconds in a white room), "On the way",
"22% health", "Dead 20s". It comes from the marks on the held map and the party list alone (`TeamJobs`). While these lines are up the
[Team card](#teammates-dungeonsteammates-392) stays away. After a death the number of marks can differ from the party for a
moment: each mark then keeps the name it had, unless two stand too close together to tell. Rooms that turned white or green
while a teammate was in them are counted, and the Team card shows the number.

A single purple room changing within three seconds either side of a matching tab result gets
the first word of the puzzle name after the window closes. Hold details for open puzzle names.
With `dungeons.rooms.map_names` on, discovered rooms can also show the first word
of a name confirmed by entering that room. Existing puzzle labels take priority.
The table never creates a tile or names an unopened room.

**Secrets per room.** The action bar says `3/7 Secrets` for the room you are in. The card keeps the last count of every room
you were in, on its last square (a room of one square shows the count in place of its name) until the check is green. It is
what the game said while you were there, so what teammates find later is missing. For 1.5 seconds after a door an unchanged
bar may still belong to the room before and is ignored. A rejoin into the same run brings the counts back.

**People.** You are a white dot with a fading view towards where you look, the same on every map of ours (`own_arrow`). It stands on the exact spot, worked out from your own position as long as it agrees with the map to
half a room, and follows your view in eight directions, falling back to the marker. Without a frame, feet identify your
discovered room for values and notices. Teammates stand where the map puts them, four readings a second, and glide in
between. A leap jumps. Their faces have an edge in the class colour, with the class letter until the game knows the skin
(`heads` off: letters only). With a Spirit Leap or Infinileap in hand their names stand beside them. Markers
are matched to living non-self teammates in tab order. A count mismatch gives dots without names and
`dungeon.map_marks_unsure`. Equal counts cannot prove the order.

Under `dungeons.map`, `cell` defaults to 10 (6–16). The switches `enabled`, `hud`, `legend`,
`players`, `heads`, `leap_names`, `secrets`, `own_arrow`, `checkmarks`, `unopened`, `puzzle_names` and `hide_in_boss` default on.
`color_entrance`, `color_normal`, `color_puzzle`, `color_trap`, `color_miniboss`, `color_fairy`, `color_blood` and
`color_unopened` take six hex digits (defaults in the table above, an invalid one uses its default).
North is always up, as on the item. Turning off boss hiding still requires a live item. [Customization](customization.md#dungeon-map-954)
lists the card, counts, current room, flags and `dungeons.map_room_state` trigger.
The first picture on activation or recalibration sets a silent baseline.

### Room done

A white check shows “Room cleared” for two seconds and green shows “All secrets found”.
When known, the puzzle label or the finished room’s name appears immediately, as in
“All secrets · Altar”. A cleared room adds what is still in it: “Room cleared · Altar · 3/7”. The current room and the last room left within two seconds count.
Each check counts once per run. Going straight to green skips white. Fairy, Blood, failed checks
and boss fights stay quiet. Rejoining or recovering a missing map sets a silent baseline.

Under `dungeons.map`, `room_done` defaults to `secrets`, so only a finished room speaks. Pick
`both`, `cleared` or `off` to change the notices. The line defaults on and sound defaults to `none`. Rules still get
`dungeons.room_done` with notices off. Hiding the HUD keeps both notices and rules working.
Disabling the map feature stops both.

### Not verified yet

Compare video with the vanilla item on low and high floors and Master Mode. Check slot and ID,
frame versus player, marker order, floor offsets, 18 px checks, fairy doors, puzzle labels,
crowded rooms and removal or replacement in the boss. Recordings currently omit map pixels.
Check that the card stays with a bow in hand, that the `3/7 Secrets` count belongs to the right room, whether Blood gets
a check, whether faces appear for teammates far away, and that your arrow is on the right spot in every corner of a room.
Room done needs recording. Time the gap from the last kill to the check against the two-second
grace period. Check which colour appears for rooms without secrets and for solved puzzles,
and whether a multi-cell room shows a single check. Use video or a live playtest.

## Dungeonbreaker (`dungeons.breaker`)

Hold a Dungeonbreaker in the Catacombs to see **Charges 17/20**. By default, the
card sits four HUD pixels to the right of the dungeon map at 60% size, with
their bottom edges aligned. It stays visible alongside puzzle and boss cards.
The slot number is yellow while partly charged and red at zero. Both displays
disappear at full charge. Turn on `show_full` to keep the card at full charge. Putting the pickaxe
away hides the card. `card` toggles the card and the feature `dungeons.breaker_slots` the
slot number. Enable `slot_everywhere` to use the overlay on other SkyBlock islands too.

After two rises, **Full in** estimates remaining seconds from the median time per
charge over the last eight increases up to 60 seconds apart. Using a charge or swapping
items in between starts over, since part of an interval would look too fast. The estimate updates
with the count. Nothing is saved to disk.

Insufficient-charge chat sets the held pickaxe to zero until fresh lore arrives.
Enable `empty_line` for a quiet "Dungeonbreaker is empty" when charges drop to zero.
The first reading after changing islands stays quiet. `hide_lines` (off) hides the four chat lines
about blocks it cannot break, the ones Skyblocker filters.

The recorded lore says two charges come back each second. Use `/sbu record` to capture mining at
zero, the chat response and the timing of lore updates during mining and refill.

## Next floor (`dungeons.next_floor`)

On by default, without a card of its own. It speaks at three moments:

| When | What |
| --- | --- |
| The summary card after a won run | **F6 needs · Cata 19 · ~9 F5 clears**, or **F6 · open now** once; **+40% clears today · up to 4 left** |
| The Catacombs Gate | The same two lines beside the menu |
| Hover a locked party in the Party Finder | **Needs F5 clear**, or the level and the clears to it |

- **Level and XP:** the Dungeoneering menu (`The Catacombs 24`, `Progress to Mastery 25: 37.3%`, recorded live; no number means level 0), the dungeon
  tab list's `Skills: Catacombs 42: 12.3%` (not proven: the line is there, but the only sample we know names another skill) and each run's
  `+… Catacombs Experience`. Menu and tab round to 0.1%, so every count is an estimate.
- **Your XP per clear** is the average of your last five won runs on the floor you cleared last, bonuses included. Without the +40% it takes a few more.
- **Clears of the floor before** are known from runs with the mod: a win proves its floor, standing in a floor proves the one before. Until then the
  line names the clear instead of a count, because the floor needs both. Someone far above a floor's level gets no "open now".
- **Bonus clears:** five a day per profile, a day in UTC as Skyblocker reads it from Hypixel's own profile data. Clears without the mod are not seen, so
  it says "up to". Lost runs do not count.
- **Malik** (`convert`): while an item lies in *Convert to Dungeon Item*, a small card says when it would need a higher level than yours. The level comes
  from Hypixel's item list (`catacombs_requirements`), not from text.
- **M4 and M5** (`gear`): Spiritual on a bow you carry, Thorns or Reflection on armor you wear. Shown when you hover such a party, and as one line per
  session in the start room. It is the advice of one player guide ([master-mode.md](game/guides/master-mode.md)), not a rule of the game.

Mort's Combat 15 is left out: the reference mods read no line for it at the gate, and Mort says it himself.
Switches: `summary`, `gate`, `convert`, `gear`.

**Not verified yet, needs recording:** the XP line itself (Odin gives an expression, no example), whether a run's bonus stands in a second line, Malik's
menu with an item in it, and whether the Entrance uses up a bonus clear.

## Next dungeon

`dungeons.next_run` is on by default across SkyBlock. Your three-line Catacombs entry
message starts a 30-second wait. It follows you across warps and profiles. Without a
local name we assume the entry is yours. Enable `party` to accept other players too.
Turning the feature off forgets the wait.

Outside a dungeon the card shows **Next dungeon · in 18s** after five seconds for the
transfer. Enable `in_dungeon` to see it in the start room too. The ready line appears
once where the timer is useful. Expiry during a transfer stays silent. Both `hud` and
`ready_line` default on. Set `seconds` from 5 to 120. This never sends chat, requeues
or blocks commands.

**Not verified yet — needs recording.** Record entry and an early return to the Hub.
Check the wording, separators, whether the message precedes the move, whether the
wait is still 30 seconds and whether only the starter has to wait. No reference reads
a Kuudra entry line, so Kuudra needs a recording before adding support.

## Spirit Bear

`dungeons.spirit_bear` is on by default. On F4 or M4, or after Thorn's greeting, it
watches coal blocks turning into sea lanterns and back on the arena ring at Y 77.
The dungeon card counts unique lit lamps. **14/25 kills** is progress toward a bear.
**12+ kills** means the greeting or earlier lamps were missed. An unknown floor has
no total. No lamp changes means no row.

When the lamp at (7, 77, 34) lights, one small line announces the bear. The row counts
down 68 server ticks, marking estimates with `~`, then says **up** until that lamp
goes dark. Counting resumes from the remaining lamps. The fight clears on exit.
The `hud` and `alert` switches default on, `sound` defaults off, and `spawn_ticks`
accepts 20 to 200. Without block changes the feature stays quiet.
Switched off, the boss guide still knows when the bear comes and is up (`BearReading`).

**Not verified yet — needs recording.** Record two rounds on each difficulty to
check block IDs, lamp order, the final lamp, spawn delay and ring reset. Odin uses
25 kills on F4 and 30 on M4. [Game notes](game/dungeons.md) also cite 50 on Master.
