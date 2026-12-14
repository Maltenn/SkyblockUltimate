# Discord integration

How the project shows up in Discord, and how to set it up. Code: [tools/discord/](../tools/discord/).

## How it works

GitHub is the source of truth. Ideas and to-dos are **GitHub Issues** with a label; Discord is a
live window onto them, plus a quick way to add and close them.

| Piece | What you see in Discord | Runs where | Cost |
| --- | --- | --- | --- |
| Activity feed | A message for every push, PR, issue and review, in `#activity` | GitHub webhook straight to a Discord webhook | Free, no hosting |
| Live board | One pinned message in `#board` listing In progress / To do / Ideas / Done this week / latest commits, edited in place whenever anything changes | GitHub Action (`.github/workflows/discord-board.yml`) | Free (Actions minutes) |
| Slash commands | `/idea`, `/todo`, `/start`, `/done`, `/status` from any channel | Cloudflare Worker (`tools/discord/src/worker.js`) | Free tier, always on, no PC needed |

Labels on the repo: `idea` (not planned yet), `todo` (planned), `doing` (someone is on it).
A closed issue counts as done. Issues created on github.com or the GitHub app show up the same way.

### Commands

- `/idea title [details]`: new issue labelled `idea`.
- `/todo title [details]`: new issue labelled `todo`. `/todo from_idea:12` turns idea #12 into a to-do.
- `/start number`: labels the issue `doing`, comments who started, and assigns them if their Discord id
  is in `USER_MAP` (see `wrangler.toml`).
- `/done number [note]`: comments the note and closes the issue as completed.
- `/status`: shows the board right there.

The board updates on its own after each command, because every command changes an issue and the
Action runs on issue changes.

## Setup (one time, Marc)

Never paste a token or webhook URL into a chat, an issue or a commit. Tokens go in GitHub secrets,
Cloudflare secrets, or `tools/discord/.env` (git-ignored).

### 1. Discord server and channels

1. Create a server (or use an existing one). Add channels `#activity`, `#board`, and a chat channel.
2. Invite the friend.

### 2. Activity feed (5 minutes)

1. In Discord: `#activity` > Edit Channel > Integrations > Webhooks > New Webhook > name it "GitHub" >
   Copy Webhook URL.
2. On GitHub: repo Settings > Webhooks > Add webhook.
   - Payload URL: the copied URL **with `/github` added to the end**.
   - Content type: `application/json`. Secret: leave empty.
   - Events: "Let me select individual events": Pushes, Pull requests, Pull request reviews,
     Issues, Issue comments, Releases. Save.
3. GitHub sends a ping; Discord should show nothing for it, and the next push will appear.

### 3. Live board (5 minutes)

1. In Discord: `#board` > Edit Channel > Integrations > Webhooks > New Webhook > name it "Board" > Copy URL.
2. On GitHub: Settings > Secrets and variables > Actions > **Secrets** > New secret
   `DISCORD_BOARD_WEBHOOK` = that URL (without `/github`).
3. Actions tab > "Discord board" > Run workflow. It posts the board and the run summary shows its
   message id.
4. Pin the message in Discord. Then Settings > Secrets and variables > Actions > **Variables** >
   New variable `DISCORD_BOARD_MESSAGE_ID` = the id. From now on it edits that message instead of posting.

The workflow must be on `main` for issue events to trigger it.

### 4. Slash commands (15 minutes)

1. **Discord app**: <https://discord.com/developers/applications> > New Application "Skyblock Ultimate".
   - General Information: note the **Application ID** and **Public Key**.
   - Bot > Reset Token, copy it into `tools/discord/.env` as `DISCORD_BOT_TOKEN` (copy `.env.example`
     to `.env` first). It is only needed to register commands.
   - Installation (or OAuth2 > URL Generator): scope `applications.commands` (and `bot`), open the
     link, add the app to your server.
2. **GitHub token**: <https://github.com/settings/personal-access-tokens/new> (fine-grained).
   Repository access: only `Maltenn/SkyblockUltimate`. Permissions: **Issues: Read and write**
   (Metadata read is added automatically; add **Contents: Read** so `/status` can show commits).
   Put it in `.env` as `GITHUB_TOKEN`.
3. **Register the commands** (needs Node 22+), in `tools/discord/`:
   `npm run register`. With `DISCORD_GUILD_ID` set, they appear instantly in that server.
4. **Cloudflare Worker**: make a free account at <https://dash.cloudflare.com/sign-up>, then in
   `tools/discord/`:
   - `npx wrangler@4 login`
   - `npx wrangler@4 secret put DISCORD_PUBLIC_KEY` (paste the Public Key when asked)
   - `npx wrangler@4 secret put GITHUB_TOKEN` (paste the GitHub token when asked)
   - `npm run deploy`. It prints a URL like `https://skyblockultimate-discord.<you>.workers.dev`.
5. Back in the Discord app > General Information > **Interactions Endpoint URL**: paste that URL and
   save. Discord tests it right away; saving only succeeds if the Worker answers correctly.
6. Try `/idea title: test` in your server.

Optional: fill `USER_MAP` in `wrangler.toml` with `{"<discord user id>":"<github login>"}` for both of you
and redeploy, so `/start` assigns the issue.

## Changing it

- Command code: `tools/discord/src/`. Tests: `npm test` (no network, no tokens needed).
- After changing `src/commands.js`, run `npm run register` again. After any change to `src/`, `npm run deploy`.
- The board layout is in `src/board.js`; the Action picks up changes on its next run.

## Why this design

- GitHub Issues as the store means nothing is lost if Discord or the Worker goes away, and Claude
  sessions can read and update the same list with the GitHub API.
- A Discord webhook plus a GitHub Action covers the feed and the board with no server at all.
- Slash commands need something always reachable. An HTTP interactions endpoint on a Cloudflare
  Worker is free and always on, unlike a gateway bot on a home PC that stops when the PC sleeps.
