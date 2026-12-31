# Online backend (Cloudflare Worker)

The mod's own small service: Mojang sign-in, accounts and SkyBlock profiles, cosmetics sync, the
party finder with Discord voice channels, and self-service privacy. Design and reasons:
[docs/backend.md](../../docs/backend.md). The mod never needs it to play; everything degrades to local.

Cloudflare Workers + D1 (SQLite) + one Durable Object class (`PartyLobby`, one lobby for all activities).
Node 22+. License LGPL-3.0-or-later like the rest of the repo.

## Run the tests

```sh
cd tools/backend
npm ci
npm test
```

The tests run inside the real Workers runtime (workerd, through Miniflare) with a local D1 and the
Durable Object; no Cloudflare account and no network. Mojang's session server and Discord are
stood in for by `test/helpers.js`. CI runs them on every PR that touches this folder
(`.github/workflows/backend.yml`).

Run it locally against a local database:

```sh
printf 'SESSION_SECRET=%s\nADMIN_TOKEN=local-admin\n' "$(node -e "console.log(crypto.randomBytes(48).toString('base64url'))")" > .dev.vars
npm run db:migrate:local
npm run dev            # http://localhost:8787/v1/health
```

(`.dev.vars` and `.wrangler/` are git-ignored.)

## Files

| File | What |
| --- | --- |
| `src/index.js` | Entry module: `fetch`, the 10-minute cron, and the `PartyLobby` export. It may export nothing else (workerd refuses it) |
| `src/app.js` | Routes, the off switch, housekeeping (used nonces and voice leases every 10 minutes; accounts unused for 18 months, old reports and log lines once a day) |
| `src/limits.js` | Rate limits through Cloudflare's bindings; the numbers are in `wrangler.toml` |
| `src/auth.js` | Mojang join sign-in and HMAC session tokens |
| `src/accounts.js` | `/v1/me`, profiles, privacy export, delete and leaderboard opt-in |
| `src/cosmetics.js`, `src/catalogue.js` | What a player owns and wears, the batched lookup, the placeholder catalogue |
| `src/party.js`, `src/lobby.js` | Party finder routes and the `PartyLobby` Durable Object (SQLite, alarm expiry, hibernating WebSockets) |
| `src/voice.js` | Fixed pool of Discord voice channels and invites, and when a channel closes |
| `src/gateway.js` | A short look at who is in which voice channel |
| `src/activities.js` | Activities, preset tags and report reasons |
| `src/reports.js`, `src/moderation.js` | Reports of party listings, and the admin side of them |
| `src/access.js` | Who bought the client (#700): records, the launcher's question, admin changes. Knows nothing about a store |
| `src/filter.js`, `src/words.json` | Filter for party texts: links, contact details, and our own word list in ten languages |
| `src/progress.js`, `src/datarepo.js` | Quest progress per profile; the quest catalogue read from SkyblockUltimate-Data's signed releases |
| `src/admin.js` | Admin endpoints (grants, flags, voice pool, audit log) |
| `migrations/` | D1 schema; add a new numbered file for every change, never edit an applied one |

## API (v1)

All bodies are JSON. "Session" means `Authorization: Bearer <token>` from the sign-in.
Errors are `{error, message}` with a fitting status.

**Sign-in** (the access token goes only to Mojang, never to us)

| Call | What |
| --- | --- |
| `POST /v1/auth/start {name}` | Returns `{nonce, expires}`: 40 hex, single use, 60 s, bound to the name; about 5 a minute per name and address, and 30 sign-in calls a minute per address |
| *(mod)* | Mojang `POST /session/minecraft/join` with the SHA-1 of `skyblockultimate-auth:` + nonce as `serverId` (Fabric: the session service's `joinServer`) |
| `POST /v1/auth/finish {name, nonce}` | Server asks Mojang `hasJoined`; returns `{token, uuid, name, expires}` (12 h). The UUID comes from Mojang's answer |
| `POST /v1/auth/logout` | Session. Ends every session of the account |

**Account and privacy**

| Call | What |
| --- | --- |
| `GET /v1/me` | Session. Account, leaderboard opt-in, profiles |
| `PUT /v1/profiles/:profileId {cuteName?, gameMode?}` | Session. Registers or touches a SkyBlock profile (at most 12) |
| `DELETE /v1/profiles/:profileId` | Session |
| `GET /v1/privacy/export` | Session. Everything kept about the caller (`/sbu privacy export`) |
| `DELETE /v1/privacy/account` | Session. Deletes the account, profiles, unlocks, equipped items and party listings (`/sbu privacy delete`). Answers 200 with `{kept, note}` when a purchase record or a ban stays, otherwise 204. A ban or shadow marker stays, with the uuid only |
| `POST /v1/privacy/export {name, nonce}` | The same export after a Mojang join, without a session or an account; also works for banned players. The mod uses this one |
| `POST /v1/privacy/delete {name, nonce}` | The same delete after a Mojang join; also works for banned players and does not lift the ban. The mod uses this one |
| `PUT /v1/privacy/leaderboard {optIn}` | Session. Off by default |

**Quest progress** (per profile; quests come from the signed `datasets/quests/v1` of SkyblockUltimate-Data)

| Call | What |
| --- | --- |
| `GET /v1/profiles/:profileId/progress` | Session. `{catalogue, quests, achievements, xp, level, xpIntoLevel, xpPerLevel, done: [{questId, via, at}]}` |
| `PUT /v1/profiles/:profileId/quests/:questId {via}` | Session. `via` is `live` (seen as it happened) or `sync` (read from game state, only for `proof: state` quests). Refuses `proof: self` quests (422), missing prerequisites (409, with `missing`), more than 60 live completions an hour (429). 503 until a quests dataset is published |

Flat XP (decision 2.2): `QUEST_XP` per quest, a level every `QUESTS_PER_LEVEL` quests (100 and 10,
in `wrangler.toml`). Achievements are stored without XP, and progress made before install is
not treated specially, until #93 decides both; `via` is kept so either answer can be applied later.

**Cosmetics**

| Call | What |
| --- | --- |
| `GET /v1/cosmetics/catalogue` | Public. Slots and items |
| `GET /v1/cosmetics/mine` | Session. `{owned, unlocks, equipped}` |
| `PUT /v1/cosmetics/equipped {slot, cosmeticId \| null}` | Session. Only free items or ones granted by the server |
| `POST /v1/cosmetics/lookup {uuids: [≤100]}` | Session. `{players: {uuid: {slot: id}}}` for mod users who wear something |

**Party finder** (`:activity` is one of `slayer diana fishing mining garden foraging combat rift events carries other`;
the list and the socket also take `all`)

| Call | What |
| --- | --- |
| `GET /v1/party/activities` | Public. Activities and preset tags |
| `GET /v1/party/:activity/listings` | Session. Open listings |
| `POST /v1/party/:activity/listings {tier, slotsMax, slotsFilled?, tags?, requirements?, note?, voice?}` | Session. One per player over all activities; lasts 30 min, and closes 3 min after the leader's last socket ends |
| `PATCH /v1/party/:activity/listings/mine {slotsFilled?, note?, tags?}` | Session. Renews it; a full party closes it |
| `DELETE /v1/party/:activity/listings/mine` | Session |
| `POST /v1/party/:activity/listings/:id/join` | Session. "Ask to join"; the leader then clicks Invite in game (`/party invite <name>`) |
| `GET /v1/party/:activity/listings/mine/requests` | Session. Pending requests (fallback without a socket) |
| `POST /v1/party/:activity/listings/mine/requests/:uuid/accept` | Session, leader. Send it with the Invite click; that player may then see the voice channel |
| `DELETE /v1/party/:activity/listings/:id/join` | Session. Withdraws a request |
| `GET /v1/party/:activity/listings/:id/voice` | Session. The voice channel and invite, for the leader and accepted players only |
| `POST /v1/party/:activity/listings/:id/report {reason}` | Session. Reasons are in `/v1/party/activities`; one per player and listing, 10 a day |
| `GET /v1/party/:activity/ws` | Session, WebSocket. `snapshot`, `listing.upsert`, `listing.remove`, `join.request` and `join.withdrawn` (leader only) and `join.accepted` (that player only); send `{"type":"ping"}` for `{"type":"pong"}` |

**Who owns the client** (#700; one purchase, one Minecraft account)

| Call | What |
| --- | --- |
| `GET /v1/access` | Session. `{uuid, ownsClient, statement}` |
| `POST /v1/access/check {name, nonce}` | The same after a Mojang join, without a session or an account; also works for players banned from the online features |

`statement` is signed and valid for 7 days, so the launcher can work offline. It is `null` until the optional
secret `ACCESS_SIGNING_KEY` (Ed25519, PKCS#8, base64) is set.

**Admin** (`Authorization: Bearer <ADMIN_TOKEN>`, optional `X-Admin-Actor: <who>`; all logged)

| Call | What |
| --- | --- |
| `POST /v1/admin/unlocks {uuid, cosmeticId, source}` / `DELETE` | Grant or take back an item (only for players who signed in) |
| `POST /v1/admin/flags {uuid, banned?, shadow?}` | A ban ends sessions and closes the listing and open screens; shadow hides cosmetics and listings from others. `lobbiesReached: false` in the answer: send it again |
| `PUT /v1/admin/voice-channels {channels: [{id, name}]}` | Sets the voice channel pool |
| `GET /v1/admin/audit?limit=50` | Latest admin actions |
| `GET /v1/admin/reports?status=open&limit=50` | Reports of party listings, open ones oldest first |
| `POST /v1/admin/reports/:id/close {outcome}` | `no_action`, `listing_removed`, `shadowed` or `banned` |
| `DELETE /v1/admin/party/:activity/listings/:id` | Takes a listing down |
| `GET /v1/admin/access?uuid=`, `?name=` or `?orderRef=` | Purchase records. A name is looked up at Mojang |
| `POST /v1/admin/access {orderRef, uuid or name}` | Gives access. The same order never counts twice |
| `POST /v1/admin/access/move {orderRef, from, uuid or name}`, `/revoke {orderRef}`, `/restore {orderRef}` | Moves it to another account, takes it back, gives it back |

The same as Discord commands: [docs/discord.md](../../docs/discord.md#backend-admin-commands).

**Rate limits.** 429 `rate_limited` with `Retry-After`. Per minute and account: 240 reads, 120 writes, 10 party
changes, 10 privacy calls. Sign-in counts per IP address, which is only a counter key and never stored. A limiter that is
missing or fails lets calls through; `/v1/health` then says `"limits": false`.

`GET /v1/health` always answers. With `BACKEND_ENABLED` set to anything but `"true"`, every other
call answers 503 (the off switch; the data repository's kill switch turns the mod side off).

## Updating a running backend

`npm run db:migrate` first, then `npm run deploy`. The old code runs on the new tables, but the new code does not run on
the old ones. Then open `<address>/v1/health`: it must say `"ok":true` and `"limits":true`.

## Going live (Marc does these; never paste a token into a chat)

Windows PowerShell on Marc's PC. Every command runs in `G:\SkyblockUltimate\tools\backend`.

1. **Get the code.**

   ```
   cd G:\SkyblockUltimate
   git checkout main
   git pull --rebase
   cd tools\backend
   npm ci
   ```

2. **Sign in to Cloudflare:** `npx wrangler login` (the account that runs the Discord Worker).
3. **Database:** done 2026-12-14. `skyblockultimate` exists and its id is in `wrangler.toml`.
4. **Create the tables:** `npm run db:migrate` (answer `y` when it asks).
5. **Deploy:** `npm run deploy`. It prints the address, like
   `https://skyblockultimate-backend.<your-subdomain>.workers.dev`. Open `<address>/v1/health` in a
   browser: it should show `"ok":true` and `"limits":true`.
6. **Secrets:** `npm run secrets`. It makes both secrets itself and hands them to Cloudflare
   without showing them; there is nothing to type or paste.
   - `SESSION_SECRET` is never shown or saved anywhere else. Changing it later
     (`npm run secrets -- SESSION_SECRET`) signs every player out.
   - `ADMIN_TOKEN` is also saved to `tools\backend\.admin-token` (git-ignored) because you need it
     for admin calls. Copy it from there into your password manager, then delete the file.
7. **Voice channels** (optional, can wait):
   1. In Discord, make a "Parties" category with voice channels "Party 1" to "Party 10", and give
      the existing bot "View Channel", "Connect", "Create Invite", "Manage Channels" (to take invites back) and "Move
      Members" there. Hide the channels from everyone else, or any member can walk in without an invite.
      Then make a voice channel "AFK", give the bot "View Channel" and "Connect" there too, and choose it in Server
      Settings as **Inactive Channel**, with an **Inactive Timeout** of 15 minutes. Discord then moves people who are away
      by itself, and the service moves whoever is left when a party's time is over (docs/backend.md §7).
   2. `npx wrangler secret put DISCORD_BOT_TOKEN`; paste the bot's token from `tools\discord\.env`
      at the prompt (it hides what you paste).
   3. With Developer Mode on in Discord, right-click each channel, Copy Channel ID, and register
      them (add one `{"id": ..., "name": ...}` per channel):

      ```
      $admin = Read-Host "Admin token"
      Invoke-RestMethod -Method Put -Uri "<address>/v1/admin/voice-channels" `
        -Headers @{ authorization = "Bearer $admin" } -ContentType "application/json" `
        -Body '{"channels":[{"id":"<channel id>","name":"Party 1"}]}'
      ```

8. **Before the public beta:** accept Cloudflare's data processing addendum in the dashboard, and
   publish the privacy notice (docs/backend.md §8, issue #102; Marc is the privacy contact).

**Switch it off at once:** Cloudflare dashboard, Workers and Pages, `skyblockultimate-backend`,
Settings, Variables: set `BACKEND_ENABLED` to `false`. Or change it in `wrangler.toml` and
`npm run deploy`.
