# Manager runs: always-on feature work with Codex

Marc (2026-12-16): use Codex and Claude around the clock to bring over every useful feature from
SkyHanni, Skyblocker and SkyblockOverhaul (SBO), studied first and built better than theirs.

A **manager run** is a Claude Code session started by the scheduled task `sbu-feature-manager` on
Marc's PC (every 20 minutes while the desktop app is open; Codex workers finish in about 10 minutes, so an hourly run left them idle most of the hour). It does not write features itself: it keeps
up to **4 Codex workers** busy, reviews what they finish, and lands it. The backlog and the current
state live in **[docs/parity.md](../parity.md)**, so every run continues where the last stopped.

Only Marc's PC can run this (Codex is signed in there). Lucas and his assistant can read
parity.md and pick rows by hand: set the row to `lucas` first so the manager skips it.

## Pieces

| Piece | Where |
| --- | --- |
| Backlog and state | `docs/parity.md` (manager-owned; workers never edit it) |
| Worker launcher | `tools/manager/codex-worker.ps1`: worktree `G:\sbu-manager\wt\<id>`, branch `codex/<id>`, Codex with write access and network for Gradle |
| Worker list | `powershell -File tools/manager/workers.ps1` |
| Worker files (local, not in git) | `G:\sbu-manager\workers\<id>\` : `prompt.md`, `status.json`, `result.md`, `log.txt`, `err.txt` |
| Lock | `G:\sbu-manager\manager.lock` (one manager run at a time) |
| Run log | `G:\sbu-manager\runs.log` (one line per run) |

## What one manager run does

0. **Lock.** If `manager.lock` exists and is younger than 3 hours, a run is still going: append
   "skipped, locked" to `runs.log` and stop. Otherwise write the lock (time and session) and
   delete it at the end, whatever happens.
   **Quiet window.** Another thread sometimes needs the PC quiet for an FPS measurement. The window is in
   `G:\sbu-manager\quiet-window.json` (`from`, `until`, `for`, local time); no file, or `until` in the past,
   means no window. Read it at the start and again before every worker, Gradle build and game test:
   - In the last 45 minutes before `from`, start only what will be done by `from` (a worker takes up to
     25 minutes, the batch gate with the game test about as long). Leave the rest for the run after it, and
     end the run before `from`. Work that is already running is never cut off.
   - A run that starts inside the window appends "skipped, quiet window" to `runs.log` and stops before
     taking the lock. A run still going when it begins starts nothing until `until`.
   - The first run after `until` works as normal. The measuring thread may delete the file to end it early.
1. **Pull.** `git -C G:\SkyblockUltimate pull --rebase` on main. Read `docs/parity.md`.
2. **Harvest finished workers** (`workers.ps1`; state `finished`, `failed` or `dead`). For each:
   - Read `result.md` and the diff (`git diff origin/main...codex/<id>`).
   - Check the rules: features import no `net.minecraft`/Fabric; nothing copied from `sources/`
     (compare suspicious blocks; SkyHanni is ideas only); no UI theme or styling changes; no
     progression; tests exist and are meaningful; docs updated.
   - **Game text check (Marc, 2026-12-17, after his live playtest found broken features):** every
     new pattern for chat, action bar, sidebar, tab list, menu titles, lore or name tags is in the
     pattern catalogue with a source naming the reference mod and file or key it was checked
     against (`Confidence.OBSERVED`), and its examples are the reference mod's example strings,
     with every variant they handle. Grep the diff for `Pattern.compile` in `features/`: game
     text there is a reject. `UNVERIFIED` is allowed only with source "no reference" and a
     playtest step (`domain/src/main/resources/skyblockultimate/playtest.json`). Open the
     reference file yourself for at least one pattern per feature and compare.
   - **Island check (#663):** scopes and comparisons use Hypixel's live mode (`dynamic`, `combat_3`,
     `kuudra`, `foraging_1`), not only our data ids: list both names in `islands`, compare through
     `Islands.id`, and the tests feed the live mode. Every brief says so.
   - **Words and quiet defaults (#1118, 2026-12-23):** `SettingsWordsTest` fails a feature or setting without a plain
     name and line, and `FirstHoursTest` one that makes a new player's screen busier. Every brief says: words in
     `assets/sbu_<area>/lang/en_us.json` (with `.words`, what a player would type), a line in
     `settings-queries/<area>.txt`, `public static final` settings, loud parts and statistic cards off by default,
     no `hud` switch (the settings screen adds "Show card"). Rules: [docs/settings-search.md](../settings-search.md).
     The worker preamble says so too. When one of the two fails, fix the words or the default, never the test or its
     limits. In a merge conflict in `en_us.json`, keep main's wording of keys that main already has. A branch started
     before PR 1131 lacks both tests: merge main into it before reviewing.
   - **Warp check:** the build warps after every feature test and fails on news told twice or a
     damaged save that breaks a feature ([docs/testing.md](../testing.md)). A `@NoWarpAfter` in the
     diff needs a reason you believe; "the test fails without it" is a reject.
   - **Input check:** a change to key binds, text fields, signs, screen clicks or chat input must
     come with a client game test, and the batch gate then also runs
     `.\gradlew.bat :platform:runClientGameTest --no-daemon` (it opens a game window; run it in
     the background and wait). A panel beside a menu must not cover the item tooltip.
     **No game test while Marc plays (Marc, 2026-12-21):** the game test opens a Minecraft window
     over his game. Skip it, and say so in the run log and the PR, when `G:\sbu-manager\no-game-test`
     exists (delete it only when Marc says testing may resume) or when any Minecraft client that
     is running at all (a `javaw`/`java` process whose command line has `minecraft`,
     `net.fabricmc` or `gametest`, ours included: other sessions run game tests on this PC too,
     and only one Minecraft may run at a time). Never stop or touch his game. A
     skipped game test holds back only the features that need it; the rest of the batch merges.
     **A test game left hanging:** a game test started by our runs (its command line names a folder
     under `G:\sbu-manager\wt\`) that has run for more than 45 minutes, or whose Gradle run already
     ended, is stuck: stop that process by its id and say so in the run log. Never stop any other
     Minecraft. Workers do not run the game test themselves (codex-worker.ps1 preamble, 2026-12-22).
     **On GitHub's runner** (when it may not open here): push a `throwaway/gametest-<run>` branch with a temporary
     workflow, set up as in [visual-test.md](visual-test.md): EGL packages, `SDL_VIDEO_FORCE_EGL=1`, `+extension GLX`.
     Without them Minecraft finds no window, waits on an error box forever and tests nothing: the 2026-12-23 03:02 run
     lost an hour that way. Look at the log's first minutes, and stop the run on "Failed to create backend OpenGL".
   - Build in the worktree: `.\gradlew.bat build -PskipPlatform` (JDK: G:\sbu-manager\jdk25; add --no-daemon),
     plus `:platform:build` when platform changed.
     `BudgetTest` in it fails when a feature costs too much time or memory; make the feature cheaper
     ([own-cost.md](../own-cost.md)) rather than raising the limit.
   - Small problems: fix them yourself in the worktree. Bigger ones: relaunch the worker with a
     fix brief (same id reuses the worktree and branch). A second failure: set the row to
     `blocked` with the reason and move on.
   - Good: the feature joins this run's **one batch PR** (below). Do not open a PR per feature.
   - **Batch PR** (one PR per run keeps CI cheap and the board quiet): make the branch
     `manager/run-<yyyyMMdd-HHmm>` from origin/main and add each good feature as one squashed
     commit `Parity: <feature> (#<n>)` (`git merge --squash codex/<id>` then commit; resolve doc
     conflicts by hand). On that branch run the **local gate** first:
     `.\gradlew.bat clean build --no-daemon --no-build-cache` (whole project, platform included; the
     cache once hid a test that no longer compiled, #662) and
     `node --test "tools/launcher/test/*.test.mjs" "tools/quests/test/*.test.mjs"` plus
     `node tools/quests/validate.mjs docs/progression/quests.example.json`. Push, open one PR with
     the repo template: attribution lines, one `Closes #<n>` line per feature, "Better than theirs"
     per feature, and "Verified locally:" with the commands and test counts. Merge it with
     `gh pr merge --merge` (keeps one commit per feature) once the local gate **and GitHub CI** are
     green (the repository is public since 2026-12-17, so Actions minutes are free again; if CI
     cannot start at all, the local gate alone is enough). Never merge red CI. Delete branches and worktrees only after `gh pr view`
     says MERGED. Then per feature: `node tools/todo.mjs done <n> "PR #<pr>"`, row `done` with the
     PR, `git worktree remove G:\sbu-manager\wt\<id>`. Before any removal, check that no
     process has the folder in its command line, and leave folders of another run alone: a run releases the lock while
     its last game test may still be going (2026-12-24, a forced removal took files from under one). A red gate: drop the failing feature from the
     batch (fix or relaunch it), never skip or disable tests.
3. **Fill the slots.** Up to 4 workers running at once (the number in parity.md's header wins).
   Pick rows with state `next` from the top of the queue; never two workers on the same feature
   module (`features/<area>`) at once, and nothing in `platform/ui` or themes. For each:
   - Make or reuse the issue (`node tools/todo.mjs new "Parity: <feature>" --body ...`) and claim
     it with `--agent "Codex (manager)"`.
   - Study theirs before writing the brief: the docs/mods section, then the actual files in
     `sources/` (spend real effort here, a subagent per feature is fine). The brief lists **the
     exact reference files and pattern keys that read each piece of game text**, with their
     example strings and the variants they handle (number formats, plural forms, other quest
     lines), and their edge cases (for example XP-based slayer quests, Zealot Bruisers). It names their
     approach, what is weak about it, what ours does better, the classes and tests to add, the
     values/triggers to publish (so players can build widgets and rules on them), and what needs a
     recording to verify.
   - Write the brief to `G:\sbu-manager\briefs\<id>.md` and start the worker detached:
     `Start-Process powershell -WindowStyle Hidden -ArgumentList '-NoProfile','-ExecutionPolicy','Bypass','-File','G:\SkyblockUltimate\tools\manager\codex-worker.ps1','-Id','<id>','-PromptFile','G:\sbu-manager\briefs\<id>.md'`
   - Set the row to `codex` with the issue number.
4. **Queue only useful work (2026-12-23; replaces "keep ten rows queued").** There is no minimum; the
   scheduled task's prompt still says 10+ rows, and this step replaces that line. A row is `next`
   only when it is both:
   - *useful:* value high or medium, or a real cost, bug or `docs/better-than.md` gap a player would notice. Never
     promote a low-value row to fill a slot.
   - *ready:* it can be finished now, without a live recording, surveyed positions, data whose licence we cannot use (decisions.md, 2026-12-24), an outside
     service, or an answer from Marc or Lucas. A row that needs one of these is `blocked`, with what it waits for.

   Look for new work in the `todo` rows, `docs/better-than.md` items still behind, and open GitHub issues (`todo`
   label, unassigned, not `for-lucas` or `for-marc`, not progression or the visual overhaul). Nothing that belongs to
   our own closed client ([client.md](../client.md): party finder, shared cosmetics, leaderboards, ghost guide)
   goes into this public repository without Marc.
   **Nothing ready:** land what is finished, probe the Codex limit (step 5), check for new issues, new answers and
   failed CI, write one line "idle, nothing useful ready" in `runs.log`, release the lock and stop. No filler rows,
   no extra reviews, no builds or game tests.
5. **Usage limits.** If a worker's `err.txt` shows a Codex usage or rate limit, lower the slot
   count in parity.md by one and note when; raise it again (max 6) after two clean runs.
   `err.txt` is UTF-16, so a plain `grep` misses the message: strip the null bytes first
   (`tr -d '\0' < err.txt | grep -i 'try again'`), or read the last `rate_limits` entry
   (`used_percent`, `resets_at`) in the newest file under `~/.codex/sessions/`.
   **Claude workers when Codex is out (Marc, 2026-12-22, before his Christmas trip):** when the weekly
   Codex limit is spent (`used_percent` 100, or every new worker stops on the limit), do not fall back
   to reviews and merges only. Keep building the ready rows (step 4) with Claude workers until Codex resets
   (`resets_at`; the 2026-12-22 window resets 2026-12-28 12:52), then go back to Codex. Each run:
   - First read the live limit (the last `rate_limits` entry under `~/.codex/sessions/`, or a small
     test worker): a reset can come before `resets_at` (Marc expects one around Christmas), so go back
     to Codex in the first run that finds `used_percent` below 100, not on a fixed date.
   - Marc set Codex to allow a usage reset on request (2026-12-22). If the limit message or the Codex
     CLI offers a free reset, take it and say so in the run log; never one that costs money or uses
     paid credits. If it can only be requested in the Codex app, Claude workers cover the gap.
   - Pick up to 3 `next` rows (same module rule as step 3), make or claim their issues with
     `--agent "Claude (manager)"`, and write their briefs as usual.
   - Prepare each one without Codex:
     `powershell -NoProfile -ExecutionPolicy Bypass -File tools\manager\codex-worker.ps1 -Id <id> -PromptFile G:\sbu-manager\briefs\<id>.md -PrepareOnly`
     makes the worktree and branch `codex/<id>` and prints the path of `full-prompt.md`.
   - Start one Agent per row in a single message (they run in parallel), and no `isolation`, since
     the worktree already exists. Model: Opus 5.6 (`claude-opus-5-6`, on this PC since 2026-12-22;
     Marc asked for it). Leave `model` out so the worker inherits the manager's model, and check the
     model the first worker reports; effort stays at the default (medium). Its prompt: "Work only in
     `G:\sbu-manager\wt\<id>`. Your instructions are in `<full-prompt.md>`: read and follow them. Run
     Gradle there with `.\gradlew.bat` and `-Dorg.gradle.java.home=G:\sbu-manager\jdk25`. Do not commit
     if git refuses; leave the work in the tree. Never start Minecraft (`runClient`,
     `runClientGameTest`): the manager runs the game test. Run the tests for what you changed, once,
     and the module's build once at the end. Don't benchmark, compare old and new, or re-run passing
     tests (except for a performance item, where measuring before and after is the job). Do what the
     job asks; list other work worth doing at the end and leave it alone. Aim for about 60 minutes."
     Three workers share one PC, so the extra checking Opus 5.6 does by default costs everyone time.
     The batch gate, game test and CI stay as they are. A worker can stop early: check its tree for
     unfinished work before harvesting.
   - Briefs for Opus 5.6 workers: give the goal, the limits, how the result is judged and how to check
     it yourself, rather than a list of steps. Keep the exact reference files, pattern keys and example
     strings: those cannot be guessed.
   - Wait for them in this run (the lock allows 3 hours), write each agent's final message to
     `G:\sbu-manager\workers\<id>\result.md`, set its `status.json` state to `finished`, and harvest
     them as in step 2, in this run or the next. Set the row to `claude` with the issue while it runs.
6. **Write down and push.** Update parity.md (states, the Log section: one line per run with what
   landed and what started), `docs/better-than.md` rows that changed, a file in `docs/notes/` when an area
   changes; commit to main (docs only) and push.
7. **Milestones.** When an area's last `high` row lands, or every 10 merged features, add a line to
   the Milestones section of parity.md and send Marc a push notification. Nothing per PR.

## Boundaries

- **Quiet until it matters (Marc's playtest, 2026-12-21, docs/playtests/2026-12-21.md):** alerts
  fire only when the player can act now, never for a state that already held before a world
  change; cards stay hidden until they have something to show (no "nothing yet" cards); minor
  news is a small line, not a banner. Every brief says so, and the review checks it.
- **Card and alert checklist (audit of the features after PR 723, [report](../audits/2026-12-21-late.md)).**
  Each of these was wrong in at least one merged feature:
  - A feature starts again on every island change. The first inventory, sack, tab or menu reading after
    that is the baseline: never announce it. Test it: reach the state, change island, send it again, no alert.
  - `happening(CARD present)` only works when CARD goes away by itself. A card about results or stock needs a
    separate signal that is true for a short while after an event (`BazaarFlip.RECENT`); the details key
    still shows the rest.
  - Everyone visits an island or a festival. Show the card once the player takes part, not on arrival.
  - A tracker's `perHour` is 0 until it has measured: use `Ui.perHour(rate, text)`, never `rate + "/h"`.
  - Leave out a row whose value is 0 or unknown ("Profit 0", "Chests 0", "0 breaks ago").
  - Compare islands through `Islands.id`, never the raw mode.
  - A new card that shares its default place with another card uses `takesTurns`
    ([design-system.md](../design-system.md)). Only the full client game test catches overlapping default
    places, not the build or CI: Trevor's card sat on the slayer card and broke main until PR 990. A
    batch that adds a card or moves a default place needs that game test before it merges.
  - Search every reference mod, not one, before writing "no reference". Rarities and prices change with
    updates: the patch notes win over a reference mod.
- **New HUD cards and settings follow the merged visual overhaul** (PR 771,
  `docs/design/overhaul/design-language.md`): use its card looks and setting rows, do not invent
  styling.
- **Batch PRs target main, never another open batch PR.** If the last batch is still open,
  rebase this one onto main without it, so one stuck PR never holds back the next.
- Never touch the visual overhaul (`platform/ui`, themes, `docs/design/`) or progression.
- Never work on an issue assigned to a person.
- Game text follows the reference mods (above); a row whose text no reference mod reads still
  lands with `UNVERIFIED` and a playtest step, and the row says "needs recording".
- **Pattern audit (2026-12-17), before any new feature:** one worker per module re-checks the
  game text of every merged feature in it against the reference mods and fixes mismatches. Ids:
  `audit-domain`, `audit-everyday`, `audit-items`, `audit-combat`, `audit-dungeons`,
  `audit-fishing`, `audit-mining`, `audit-garden`, `audit-foraging`, `audit-world`. Their briefs
  are ready in `G:\sbu-manager\briefs\<id>.md`; use them as they are, open one issue
  "Pattern audit: <module>" each, and log them in parity.md. Same one-worker-per-module rule;
  the batch PR says how many patterns were checked, fixed and moved to OBSERVED.
- Decompiled or downloaded code never enters a commit, a doc, a brief that is committed, or an issue.
