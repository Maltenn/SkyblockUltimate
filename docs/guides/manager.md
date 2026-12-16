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
1. **Pull.** `git -C G:\SkyblockUltimate pull --rebase` on main. Read `docs/parity.md`.
2. **Harvest finished workers** (`workers.ps1`; state `finished`, `failed` or `dead`). For each:
   - Read `result.md` and the diff (`git diff origin/main...codex/<id>`).
   - Check the rules: features import no `net.minecraft`/Fabric; nothing copied from `sources/`
     (compare suspicious blocks; SkyHanni is ideas only); no UI theme or styling changes; no
     progression; tests exist and are meaningful; docs updated.
   - Build in the worktree: `.\gradlew.bat build -PskipPlatform` (JDK: see CLAUDE.md, Marc's PC),
     plus `:platform:build` when platform changed.
   - Small problems: fix them yourself in the worktree. Bigger ones: relaunch the worker with a
     fix brief (same id reuses the worktree and branch). A second failure: set the row to
     `blocked` with the reason and move on.
   - Good: rebase on origin/main, push the branch, open the PR with the repo template (attribution
     lines, `Closes #<n>`, and "Better than theirs: ..."), wait for CI, **merge when green**
     (squash; delete the branch and worktree only after `gh pr view` says MERGED: a squash can fail
     on a doc conflict right after another merge, and deleting the head branch closes the PR for good),
     `node tools/todo.mjs done <n> "PR #<pr>"`, set the row to `done`
     with the PR, remove the worktree (`git worktree remove G:\sbu-manager\wt\<id>`). Red CI: fix or relaunch, never skip
     tests.
3. **Fill the slots.** Up to 4 workers running at once (the number in parity.md's header wins).
   Pick rows with state `next` from the top of the queue; never two workers on the same feature
   module (`features/<area>`) at once, and nothing in `platform/ui` or themes. For each:
   - Make or reuse the issue (`node tools/todo.mjs new "Parity: <feature>" --body ...`) and claim
     it with `--agent "Codex (manager)"`.
   - Study theirs before writing the brief: the docs/mods section, then the actual files in
     `sources/` (spend real effort here, a subagent per feature is fine). The brief names their
     approach, what is weak about it, what ours does better, the classes and tests to add, the
     values/triggers to publish (so players can build widgets and rules on them), and what needs a
     recording to verify.
   - Write the brief to `G:\sbu-manager\briefs\<id>.md` and start the worker detached:
     `Start-Process powershell -WindowStyle Hidden -ArgumentList '-NoProfile','-ExecutionPolicy','Bypass','-File','G:\SkyblockUltimate\tools\manager\codex-worker.ps1','-Id','<id>','-PromptFile','G:\sbu-manager\briefs\<id>.md'`
   - Set the row to `codex` with the issue number.
4. **Keep the queue full.** If fewer than 10 rows are `next`, promote the best `todo` rows
   (value high first, then effort S/M) and say why in the run log.
5. **Usage limits.** If a worker's `err.txt` shows a Codex usage or rate limit, lower the slot
   count in parity.md by one and note when; raise it again (max 6) after two clean runs.
6. **Write down and push.** Update parity.md (states, the Log section: one line per run with what
   landed and what started), `docs/better-than.md` rows that changed, CLAUDE.md Status when an area
   changes; commit to main (docs only) and push.
7. **Milestones.** When an area's last `high` row lands, or every 10 merged features, add a line to
   the Milestones section of parity.md and send Marc a push notification. Nothing per PR.

## Boundaries

- Never touch the visual overhaul (`platform/ui`, themes, `docs/design/`) or progression.
- Never work on an issue assigned to a person.
- Rows that need the live server (new text patterns) still land, marked `unverified` in their
  pattern confidence, and the row says "needs recording".
- Decompiled or downloaded code never enters a commit, a doc, a brief that is committed, or an issue.
