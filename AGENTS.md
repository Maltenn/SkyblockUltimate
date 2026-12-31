# Skyblock Ultimate: instructions for AI agents (Codex, ChatGPT, Antigravity and others)

You are working in a repo shared by two people, Marc (GitHub `Maltenn`) and Lucas (`v1dd7`), each
with their own AI assistants. **[CLAUDE.md](CLAUDE.md) is the full shared context and applies to
every agent, not only Claude: read it before changing anything.** This file repeats the parts you
need first; if the two ever differ, CLAUDE.md wins (and fix this file). The newest notes are one file each in
[docs/notes/](docs/notes/README.md): read them all, and write yours there, not in CLAUDE.md.

## Pre-flight (do all four, every task)

1. `git pull --rebase`, then `node tools/todo.mjs next`.
2. **Claim before you write anything:** `node tools/todo.mjs claim <n> --agent "<you>"`. No issue
   yet? `node tools/todo.mjs new "Title"` first, then claim it.
3. **The PR description says `Closes #<n>`** (or `Part of #<n>`, or `No issue: <why>`). The
   "Linked issue" check fails without it, and it claims the issue for the PR's author if you forgot.
4. **After merging:** `node tools/todo.mjs done <n> "PR #<pr>"` if the issue is not closed yet, update
   `docs/next.json` if your person's list changed, and push the docs you touched.

## Start every session like this

1. `git pull --rebase`.
2. **Run `node tools/todo.mjs next`** (Node 22+; GitHub login via `gh auth login` or a
   `GITHUB_TOKEN` with Issues read/write). It prints your person's list **in order**, each item with
   its first step (from `docs/next.json`). Show it to your person and propose the first item.
   `node tools/todo.mjs` shows the whole list (claimed, free, taken).
3. Unless your person picks another, take the first item you are not already on and claim it:
   `node tools/todo.mjs claim <n> --agent "Codex"` (or "ChatGPT", "Claude Code"...). Never work on an
   issue assigned to someone else, and do not take a `for-marc` item for Lucas (or the reverse)
   without asking.
4. Branch from main, do the work, commit and push in small steps with clear messages.
5. Long item: `node tools/todo.mjs note <n> "progress"`. Finished: open a PR (`Closes #<n>`), merge
   once CI is green (Lucas's PRs: docs and data merge on green; a PR that changes code needs one
   approving review from Marc or his assistant first, decision 3.4 of 2026-12-15), then `node tools/todo.mjs done <n> "PR #<pr>"`. Cannot finish:
   `node tools/todo.mjs release <n> "why"`. New work found: `node tools/todo.mjs new "Title" --body "..."`.

If you cannot run commands (plain ChatGPT reading the repo), read the open issues on GitHub
(labels `todo`, `doing`, `idea`, `for-lucas`, `for-marc`; assigned = taken) and tell your person
what to claim; they can claim in Discord with `/start <n>`.

Before picking up anything the other side started, or a `/sbu record` recording, read
[docs/guides/working-together.md](docs/guides/working-together.md). Setup for Lucas:
[docs/guides/lucas-setup.md](docs/guides/lucas-setup.md).

## Standing rules

- **Game text from proven sources (Marc, 2026-12-17).** Check every chat, sidebar, tab, menu, lore
  or name-tag pattern against a reference mod that reads the same text live; use their examples and
  variants, register it in the catalogue as `OBSERVED` with the source. Details: CLAUDE.md rule 14.
- **Better, not equal (Marc).** The goal is to own this market: every feature must beat the best
  version in SkyHanni, Skyblocker and SBO, not just match it. Check theirs first (docs/mods/), say
  in the PR what ours does better, and keep [docs/better-than.md](docs/better-than.md) current.
- **UI style (Marc):** really clean, smooth, minimal wording, responsive, blue (the `modern` theme).
- **Document as you go.** Findings go in `docs/` (decisions in `docs/decisions.md`, research in
  `docs/research/` or `docs/mods/`), and CLAUDE.md's Status section stays current. A finding that
  only lives in your chat is lost to the other person.
- **Commit and push after every task**, so the other person can pull the latest.
- **Keep the issues in sync** (they are the Discord to-do board): claim when you start, close with a
  link to the PR or decision when done, open follow-up issues for what is left.
- **Every big plan** gets a doc in `docs/` and an entry in `docs/plans.json` (it becomes a Discord
  `#plans` forum thread when it lands on main).
- **Other mods' code** (decompiled or downloaded) stays in `sources/`, git-ignored, never committed.
  Adapting a file is only allowed under the license rules in CLAUDE.md rule 4; SkyHanni is ideas only.
  Never open the Essential mod's own source repository.
- **No secrets** in the repo; keys go in `.env` (git-ignored). The repo goes public at the first
  beta, so keep private terms between Marc and Lucas and personal details out of it.
- **Progression (quests, achievements, mod levels) is Lucas's design.** Do not build it without Lucas.
- **Code:** Java 25, Fabric, Minecraft 26.4. Read `docs/architecture.md` before writing code; only
  `platform/` may touch Minecraft. Build and test: `./gradlew build` (without Fabric's servers:
  `./gradlew build -PskipPlatform`). Warnings are errors.
