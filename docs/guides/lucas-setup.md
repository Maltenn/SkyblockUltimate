# Setup guide for Lucas

Everything you (Lucas) need once, so that you and your AI assistant (ChatGPT/Codex or Claude) can pick up
to-dos from the repo and follow the same rules as Marc's. About 20 minutes. This page is also the
pinned thread "Guide: setup for Lucas" in Discord `#plans`, and it updates there when it changes.

## 1. Accounts (5 minutes)

1. **GitHub:** accept the invite to `Maltenn/SkyblockUltimate` for your account `v1dd7`
   (<https://github.com/Maltenn/SkyblockUltimate/invitations>, or the e-mail from GitHub). The repo is
   private until the first beta, so nothing works before this.
2. **Discord:** you need the `Developer` role on the server (Marc gives it). Then you see `#board`
   (the live to-do list), `#activity` (everything that happens on GitHub), `#dev-chat`, `#plans`
   (every plan and guide, including this one) and the forums.
3. **Discord commands** (in `#commands`): `/status` shows the board, `/start <n>` claims item n,
   `/done <n>` closes it, `/idea` and `/todo` add items, `/review` walks through the list with
   buttons. Marc adds your Discord id to the bot once, so that `/start` assigns you.

## 2. Tools on your PC (10 minutes)

Install these (all free; on Windows `winget` does it in one line each, or use the websites):

| Tool | Why | Windows |
| --- | --- | --- |
| Git | get and send the code | `winget install Git.Git` |
| Node.js 22 or newer | runs the to-do script | `winget install OpenJS.NodeJS.LTS` |
| GitHub CLI (`gh`) | logs the to-do script and your assistant into GitHub | `winget install GitHub.cli` |
| Prism Launcher | the Minecraft instance for testing and recording | `winget install PrismLauncher.PrismLauncher` |

Then, in a new terminal:

```
gh auth login            (GitHub.com, HTTPS, log in with the browser)
git clone https://github.com/Maltenn/SkyblockUltimate.git
cd SkyblockUltimate
node tools/todo.mjs      (should print "To-do list for @v1dd7")
```

Building the mod yourself is optional (test builds come as GitHub pre-releases). If you want it:
JDK 25 (`winget install EclipseAdoptium.Temurin.25.JDK`), then `./gradlew build`.

## 3. Your AI assistant (5 minutes)

Open the `SkyblockUltimate` folder in your assistant. It reads the project rules by itself:

- **Codex** (ChatGPT's coding agent, the app, CLI or IDE extension) reads `AGENTS.md`.
- **Claude Code** reads `CLAUDE.md`.
- **Plain ChatGPT** (the chat, no terminal) can read the repo through its GitHub connector but cannot
  run the to-do script. Claim items yourself with `/start` in Discord and let it help with the
  thinking.

A good first message to your assistant:

> Pull the repo, read AGENTS.md (or CLAUDE.md) and docs/guides/working-together.md, run
> `node tools/todo.mjs`, and tell me which items are meant for me and which you would take first.

From then on the loop is: **list, claim, work on a branch, write findings in `docs/`, push, PR,
done**. The full rules are in CLAUDE.md ("Start here" and "Working rules"); the ones people forget:

- Pull before you start; commit and push after every task so Marc can pull.
- Claim an item before working on it, never work on one assigned to Marc.
- Anything learned goes in `docs/`, not only in your chat.
- No passwords, keys or private agreements in the repo: it goes public at the first beta.
- Recordings contain other players' names: never commit or post one unscrubbed (see
  [recording.md](recording.md)).

## 4. What is waiting for you

In this order:

1. **[Meeting topics 2](../meeting-topics-2.md)** with Marc ([page with tick boxes](https://claude.ai/artifact/JfTY9NRR5qpPqSz3ancED1)):
   18 questions, the first four (progress before install, achievement XP) block quest work.
2. **#92: write the first quest chains** in the quest sheet ([quest-sheet.md](../progression/quest-sheet.md)).
3. **#48: the guided recording** ([recording.md](recording.md)); it also captures NPC and boss
   skins (#95).
4. **#79: the guide mascot**, once its direction is picked in Meeting topics 2.

`node tools/todo.mjs` always shows the current `for-lucas` items. Progression design (quests,
achievements, mod levels) is yours; the assistants prepare templates and data for you.
