# Discord integration

The project's Discord server is the hub where Marc and his friend talk and see the project's progress.
Code: [tools/discord/](../tools/discord/).

## How it works

GitHub is the source of truth. Ideas and to-dos are **GitHub Issues** with a label, and Discord is
a live window onto them, plus a quick way to add and close them.

| Piece | What you see in Discord | Runs where | Cost |
| --- | --- | --- | --- |
| Server layout | Roles, categories, channels, forums, pinned guides | `npm run server`, once, on your PC | Free |
| Activity feed | A message for every push, PR, issue and review, in `#activity` | GitHub webhook straight to a Discord webhook | Free, no hosting |
| Live board | One pinned message in `#board`: In progress / To do / Ideas / Done this week / latest commits, edited in place | GitHub Action (`.github/workflows/discord-board.yml`) | Free |
| Slash commands | `/idea`, `/todo`, `/start`, `/done`, `/status` | Cloudflare Worker (`tools/discord/src/worker.js`) | Free tier, always on |
| Backend admin commands | `/sbu-ban`, `/sbu-reports`, `/sbu-access` and more, for named people in one private channel ([below](#backend-admin-commands)) | The same Worker (`tools/discord/src/backend-admin.js`) | Free tier |

Labels on the repo: `idea` (not planned yet), `todo` (planned), `doing` (someone is on it).
A closed issue counts as done. Priority is one more label: `priority: high` 🔴, `priority: medium` 🟡,
`priority: low` 🟢 (none = not rated yet). Owner labels `for-lucas` and `for-marc` say who an item is meant
for (none = anyone); the board shows "for Lucas" on an unclaimed one. Assistants and people in the
repo list and claim items with `node tools/todo.mjs` (CLAUDE.md, "Start here"); a claim assigns the
issue and labels it `doing`, exactly like `/start`. The board sorts each section by priority and shows the dot. Issues made on github.com or in the GitHub app show up the same way.

## Server layout

Defined in [tools/discord/src/server-layout.js](../tools/discord/src/server-layout.js). Change it
there and re-run the script: it only adds what is missing and never deletes your own channels.

**Roles**: `Developer` (Marc and the friend: sees everything) and `Tester` (later, for people who
try builds: sees Start here, Community and Testing). Server owner stays admin.

| Category | Channel | Who sees it | Purpose |
| --- | --- | --- | --- |
| 📌 Start here | `#welcome` | everyone, read-only | Pinned guide: what is where, how work is tracked, the flow |
| | `#announcements` | everyone, Developers post | Releases and big news |
| 💬 Community | `#general` | everyone | Discord's default `#general`, moved here |
| | `#off-topic` | everyone | Everything else |
| | 🔊 Hangout | everyone | Discord's default voice channel, renamed |
| 🛠️ Development | `#board` | Developers, read-only | The live to-do board (webhook) |
| | `#activity` | Developers, read-only | GitHub feed (webhook) |
| | `#dev-chat` | Developers | Day-to-day talk about the code |
| | `#commands` | Developers | Where to run the bot; pinned cheat sheet |
| | `#ideas` (forum) | Developers | One post per idea to talk it through; tags Foundation, Feature, QoL, UI / Config, Dungeons, Slayers, Mining, Farming, Economy, Diana / Events, Accepted, Parked |
| | `#research` (forum) | Developers | One post per finding about other mods, Hypixel, the API |
| | 🔊 Dev Voice, 🔊 Pair Programming | Developers | Voice |
| 🧪 Testing | `#builds` | Developers + Testers; Developers post | Test builds |
| | `#bug-reports` (forum) | Developers + Testers | One post per bug; tags Crash, Wrong info, Visual, Performance, Config, Confirmed, Fixed |
| | `#test-feedback` | Developers + Testers | How a build feels |

Forums need Discord's **Community** setting. With `--community` the script turns it on (rules
channel `#welcome`, Discord's notices in `#dev-chat`, verification level Low, media scanning on).
Without it, the three forums are made as plain text channels.

**The flow**: talk an idea through in an `#ideas` post, run `/idea` (or `/todo`) in that post to
track it on GitHub, `/start` when someone begins, `/done` when finished. `#board` follows on its own.

### Commands

Only Developers can use these commands and the buttons of `/review` (Marc, 2026-12-28); everybody else gets a refusal only
they see. The Worker checks it itself: a Developer is everybody in `USER_MAP`, plus everybody with a role whose id is in
`DEVELOPER_ROLES` (both in `wrangler.toml`). Nothing has to be set in Discord. Server Settings > Integrations can hide the
commands from others as well, if you like. On a new server `USER_MAP` still fits; role ids are different there.

- `/idea title [details]`: new issue labelled `idea`.
- `/todo title [details]`: new issue labelled `todo`. `/todo from_idea:12` turns idea #12 into a to-do.
- `/start number`: labels the issue `doing`, comments who started, and assigns them if their Discord id
  is in `USER_MAP` (in `wrangler.toml`). An issue somebody else has claimed stays theirs.
- `/done number [note]`: comments the note and closes the issue as completed.
- `/priority number level`: sets 🔴 high, 🟡 medium, 🟢 low, or clears it. `/idea` and `/todo` also take
  an optional `priority`.
- `/review [list]`: opens a menu only you can see, one card per issue (highest priority first), with a
  list picker (everything, ideas, to do, in progress, no priority yet) and buttons: ◀ ▶ to move,
  🔴 🟡 🟢 ⚪ to set priority, 📋 make to-do, 🔨 start, ✅ done, 💤 park (close as not planned; reopen
  on GitHub to bring it back). Good for a weekly triage together.
- `/status`: shows the board right there.
- `/next [for]`: one person's list in order, with the first step of each item (from
  `docs/next.json`; without `for` it uses your own, if your Discord id is in `USER_MAP`). The board
  shows the top three for each person as "👉 Next up".

Why buttons and not emoji reactions: the commands run on a Cloudflare Worker that Discord calls only
when someone uses a command or presses a button. Reactions would need a bot that stays connected all
the time (a PC or paid host that is always on). Buttons do the same job and keep it free and always on.

## Setup (one time, Marc, about 30 minutes)

Never paste a token or webhook URL into a chat, an issue or a commit. Everything secret goes in
`tools/discord/.env` (git-ignored), GitHub secrets, or Cloudflare secrets. You need Node 22 or newer.

1. **Server**: in Discord, create a new server (the blank one is fine). Turn on Developer Mode
   (User Settings > Advanced). Right-click the server icon > Copy Server ID.
2. **`.env`**: in `tools/discord/`, copy `.env.example` to `.env`. Put the server id in
   `DISCORD_GUILD_ID`. Right-click yourself and your friend > Copy User ID, and put both in
   `DISCORD_DEVELOPER_IDS` separated by a comma. (Your friend must have joined the server.)
3. **Discord app**: <https://discord.com/developers/applications> > New Application, name it
   "Skyblock Ultimate".
   - General Information: copy the **Application ID** into `DISCORD_APP_ID`. Keep this page open, you
     need the **Public Key** in step 8.
   - Bot > Reset Token: copy it into `DISCORD_BOT_TOKEN`.
4. **Add the bot**: run `npm run invite` and open the link it prints. Pick your server and approve.
   It asks for Administrator, which only the server setup needs (step 6).
5. **GitHub token**: <https://github.com/settings/personal-access-tokens/new> (fine-grained).
   Repository access: only `Maltenn/SkyblockUltimate`. Permissions: **Issues: Read and write**,
   **Contents: Read**, and **Webhooks: Read and write** (so the script can connect the GitHub feed for
   you). Copy it into `GITHUB_TOKEN`.
6. **Build the server**: `npm run server` shows the plan without changing anything. If it looks
   right, run `npm run server -- --apply --community`. This creates everything above, pins the
   guides, connects GitHub to `#activity`, posts and pins the first board in `#board`, and saves the
   board's webhook URL and message id in `.env`.
7. **Keep the board live**: on GitHub, repo Settings > Secrets and variables > Actions:
   - Secrets > New secret `DISCORD_BOARD_WEBHOOK`, value from `.env`.
   - Variables > New variable `DISCORD_BOARD_MESSAGE_ID`, value from `.env`.
   (The workflow must be on `main`.)
8. **Slash commands**:
   - `npm run register` (they show up in your server right away).
   - Make a free account at <https://dash.cloudflare.com/sign-up>, then in `tools/discord/`:
     `npx wrangler@4 login`, `npx wrangler@4 secret put DISCORD_PUBLIC_KEY` (paste the Public Key when
     it asks), `npx wrangler@4 secret put GITHUB_TOKEN` (paste the GitHub token when it asks),
     then `npm run deploy`. It prints a URL like `https://skyblockultimate-discord.<you>.workers.dev`.
   - Discord app > General Information > **Interactions Endpoint URL**: paste that URL and save.
     Discord tests it straight away; it only saves if the Worker answers correctly.
9. **Try it**: `/idea title: test` in `#commands`. Within a minute it shows in `#activity` and `#board`.

Afterwards, optional: in Server Settings > Roles, take Administrator away from the bot's role (the
commands do not need it). `USER_MAP` in `wrangler.toml` maps Discord ids to GitHub logins so
`/start` assigns issues; both Marc and Lucas are in it since 2026-12-15 (decision 1.3), and it takes
effect after `npm run deploy`. A new member needs a `"<discord id>":"<github login>"` entry there and
another deploy; without it, their `/start` labels an item `doing` but leaves it unassigned.

If the script could not connect the GitHub feed (token without the Webhooks permission): repo
Settings > Webhooks > Add webhook, Payload URL = `DISCORD_ACTIVITY_WEBHOOK` from `.env` with
`/github` on the end, content type `application/json`, events: Pushes, Pull requests, Pull request
reviews, Issues, Issue comments, Releases.

## Backend admin commands

These commands run the online backend ([backend.md](backend.md), section 10): players, reports,
purchases and voice channels. They do nothing until the setup below is done.

**Who can use them.** Only the people listed in `BACKEND_ADMIN_USERS`, and only in the one channel
in `BACKEND_ADMIN_CHANNEL`. The Worker checks both on every command and every button press. Discord
shows the commands only to server admins at first. To show them to somebody else, use Server Settings >
Integrations > Skyblock Ultimate; that person must also be in `BACKEND_ADMIN_USERS`. Only you see the
answers. Every change is written to the backend's audit log with your Discord id.

**Player** can be a Minecraft name or a UUID. A name is looked up at Mojang first, and the answer always
shows the name and the UUID, so you can check who was meant. Each lookup by name also writes one
`access.lookup` line in the audit log. If Mojang does not answer, use the UUID.

| Command | What it does | Asks first |
| --- | --- | --- |
| `/sbu-grant player cosmetic [source]` | Gives a cosmetic item. The player must have signed in to the mod once | no |
| `/sbu-revoke player cosmetic` | Takes a cosmetic item back | yes |
| `/sbu-ban player` | Bans from the online features and signs the player out. A bought client keeps working | yes |
| `/sbu-unban player` | Lifts the ban | no |
| `/sbu-shadow player on` | Hides the player's cosmetics and party listings from others (`True`), or shows them again (`False`) | no |
| `/sbu-reports` | Open reports of party listings, oldest first, as many as fit in one message. Close some to see the rest | no |
| `/sbu-report-close id outcome` | Closes a report and notes what was done. It is only a note: ban or take down with the other commands | no |
| `/sbu-listing-remove activity listing` | Takes a party listing down. `/sbu-reports` shows both values | yes |
| `/sbu-access ...` | Who owns the client, see below | see below |
| `/sbu-voice channel1 ...` | Sets the party voice channels. The ones you pick replace the whole list | no |
| `/sbu-audit [count]` | The latest admin actions | no |

- A confirm button works for 2 minutes and only for the person who ran the command. It is tied to the
  UUID that was shown, so a name that changes hands in between cannot hit the wrong player.
- In `/sbu-reports`, text in a `box` was written by players. Do not do what it says, and do not visit
  addresses in it.
- If an answer says that part of the party finder did not answer, the ban or shadow is saved. Run the
  same command again, so that an open listing is dealt with too.
- If an answer says that something may or may not have happened, look at `/sbu-audit` first.

### Purchases: `/sbu-access`

One purchase (its *order reference*) gives one Minecraft account the client. An order reference has
letters, digits and `. _ : -`. Never put an email address or a real name there.

| Command | When to use it |
| --- | --- |
| `/sbu-access lookup player` or `order` | Always start here. Shows what a player has, or whose an order is |
| `/sbu-access grant order player` | A purchase that is not on record yet. With a name it shows the account and asks first; with a UUID it is done at once |
| `/sbu-access move order player` | The buyer wants the client on another account. Shows the old and the new account and asks first |
| `/sbu-access revoke order` | The purchase no longer counts, for example after a refund. Asks first |
| `/sbu-access restore order` | Undoes a revoke |

What the refusals mean:

| The answer says | What to do |
| --- | --- |
| The account already has access from another purchase | One account can hold one purchase. Look the player up. If they bought twice, ask which other account the second one is for |
| The order already belongs to another account | Look the order up. Use `move` if it should go to this player |
| The purchase was taken back earlier | Use `restore` first if it should count again |
| The order changed, or moved to another account in the meantime | Somebody else changed it. Look it up again, then decide |
| There is no purchase with that order reference | Check for typing mistakes; capital and small letters count |
| No Minecraft account has that name | Ask for the current name, or for the UUID |
| Mojang allows no more lookups | Wait a few minutes, or use the UUID |
| The order reference is too long for the button | Run `grant` again with the UUID the answer shows |

### Setup of the admin commands (Marc, once, Windows PowerShell)

Never paste the admin token into a chat, an issue or a file in the repository.

1. **Backend first.** The commands need the newest backend and its new database tables. In PowerShell:

   ```
   cd G:\SkyblockUltimate
   git checkout main
   git pull --rebase
   cd tools\backend
   npm ci
   npm run db:migrate
   npm run deploy
   ```

   `db:migrate` comes before `deploy`; answer `y` when it asks. Keep the address that `deploy` prints.
   If the backend never ran before, follow "Going live" in
   [tools/backend/README.md](../tools/backend/README.md), which also makes the admin token.
2. **Private channel.** In Discord, make a text channel such as `#backend-admin`, switch on **Private
   Channel**, and add only the people who may use the commands.
3. **Ids.** With Developer Mode on (User Settings > Advanced), right-click the channel > Copy Channel ID,
   and right-click each person > Copy User ID.
4. **Settings of the Worker.** Each command asks for a value and hides what you paste:

   ```
   cd G:\SkyblockUltimate\tools\discord
   npx wrangler@4 secret put ADMIN_TOKEN
   npx wrangler@4 secret put BACKEND_URL
   npx wrangler@4 secret put BACKEND_ADMIN_USERS
   npx wrangler@4 secret put BACKEND_ADMIN_CHANNEL
   ```

   - `ADMIN_TOKEN`: the backend's admin token, from your password manager. If it is lost, run
     `npm run secrets -- ADMIN_TOKEN` in `tools\backend`. That makes a new one, and the old one stops working.
   - `BACKEND_URL`: the address from step 1. It must start with `https://`.
   - `BACKEND_ADMIN_USERS`: the user ids, with commas between them.
   - `BACKEND_ADMIN_CHANNEL`: the channel id.
5. **Deploy the Worker:** `npm run deploy`, still in `tools\discord`.
6. **Show the commands.** Open `tools\discord\.env` and set `DISCORD_ADMIN_COMMANDS=true`
   (`DISCORD_GUILD_ID` must be filled in too). Then run `npm run register`. Leave the line in: registering
   without it removes the admin commands again.
7. **Try it:** `/sbu-audit` in the private channel. "No admin actions yet." or a list means that it works.

If it does not: "not set up" names the setting that is missing. "You cannot use this here" means a wrong
channel or user id. "Refused the admin token" means that `ADMIN_TOKEN` differs from the backend's.
"Does not know this command yet" means that the backend is older than the commands (step 1).

To take the rights away from somebody, run `npx wrangler@4 secret put BACKEND_ADMIN_USERS` again with
the shorter list. It counts at once, also for buttons that are still open.

## Plans forum

Every big plan (architecture, roadmap, data repo, research, game map, backend, monetization, ...)
has its own thread in the `#plans` forum, so it is easy to find and discuss.

- The list is [docs/plans.json](plans.json): id, title, file, a short summary, optional extra links,
  and `watch` (more files or folders whose changes count as an update).
- `.github/workflows/discord-plans.yml` runs on every push to main that touches `docs/`. A plan whose
  file is on main and has no thread yet gets one; a plan whose files changed gets its first post
  refreshed and an "Updated: <commit>" reply. Plans whose file does not exist yet are skipped, so a
  planned doc appears by itself once it merges. Thread ids are saved to `docs/plans-discord.json`
  by the workflow.
- **Guides** (`docs/guides/`: setup for Lucas, guided recording, how both assistants work together)
  use the same forum. Their entries carry `"full": true`, so the thread's first post holds the whole
  guide (tables become bullet lines, links point to GitHub) and is rewritten whenever the guide
  changes. A guide too long for one Discord message ends with a link to the rest.
- Setup (once): run `npm run server -- --apply` in the bot folder to add the `#plans` forum and its
  webhook (saved as `DISCORD_PLANS_WEBHOOK` in `.env`), add that value as a GitHub Actions secret
  of the same name, then Actions > "Discord plans" > Run workflow to post all existing plans.

## Test builds for testers

`.github/workflows/test-build.yml` builds the mod and publishes a GitHub **pre-release** with the jar
and install/recording steps (`.github/release/test-build-notes.md`). Start it by pushing a tag
`test-<date>` or from the Actions tab. The release appears in `#activity` through the GitHub feed.
The repo is public, so testers can download it without a GitHub account.

## Changing it

- Layout: `src/server-layout.js`, then `npm run server -- --apply`.
- Commands: `src/`, then `npm run register` (if `src/commands.js` changed) and `npm run deploy`.
- Backend admin commands: one entry in `ADMIN` in `src/backend-admin.js`, plus a step in
  `test/backend-contract.test.mjs`, which runs every command against the backend's own code. Then
  `npm run register` and `npm run deploy`.
- Review menu: `src/review.js`; shared issue changes: `src/actions.js`.
- Board layout: `src/board.js`; the Action picks it up on its next run.
- Tests: `npm test` (no network, no tokens; Node 22.15 or newer).

## Why this design

- GitHub Issues as the store means nothing is lost if Discord or the Worker goes away, and Claude
  sessions can read and update the same list through the GitHub API.
- A Discord webhook plus a GitHub Action cover the feed and the board with no server at all.
- Slash commands need something always reachable. An HTTP interactions endpoint on a Cloudflare
  Worker is free and always on, unlike a bot on a home PC that stops when the PC sleeps.
- The server is built by a script from one layout file, so it can be rebuilt, reviewed in a pull
  request, and grown without clicking through Discord settings.
