# Online backend (Cloudflare Worker)

The mod's own small service: Mojang sign-in, accounts and SkyBlock profiles, cosmetics sync, the
party finder with Discord voice channels, and self-service privacy. Design and reasons:
[docs/backend.md](../../docs/backend.md). The mod never needs it to play; everything degrades to local.

Cloudflare Workers + D1 (SQLite) + one Durable Object class (`PartyLobby`, one per activity).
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
| `src/app.js` | Routes, the off switch, housekeeping (expired nonces, voice leases, accounts unused for 18 months) |
| `src/auth.js` | Mojang join sign-in and HMAC session tokens |
| `src/accounts.js` | `/v1/me`, profiles, privacy export, delete and leaderboard opt-in |
| `src/cosmetics.js`, `src/catalogue.js` | What a player owns and wears, the batched lookup, the placeholder catalogue |
| `src/party.js`, `src/lobby.js` | Party finder routes and the `PartyLobby` Durable Object (SQLite, alarm expiry, hibernating WebSockets) |
| `src/voice.js` | Fixed pool of Discord voice channels and invites |
| `src/filter.js` | Filter for party notes (links, contact details) |
| `src/progress.js`, `src/datarepo.js` | Quest progress per profile; the quest catalogue read from SkyblockUltimate-Data's signed releases |
| `src/admin.js` | Admin endpoints (grants, flags, voice pool, audit log) |
| `migrations/` | D1 schema; add a new numbered file for every change, never edit an applied one |

## API (v1)

All bodies are JSON. "Session" means `Authorization: Bearer <token>` from the sign-in.
Errors are `{error, message}` with a fitting status.

**Sign-in** (the access token goes only to Mojang, never to us)

| Call | What |
| --- | --- |
| `POST /v1/auth/start {name}` | Returns `{nonce, expires}`: 40 hex, single use, 60 s, bound to the name; at most 5 a minute per name |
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
| `DELETE /v1/privacy/account` | Session. Deletes the account, profiles, unlocks, equipped items and party listings (`/sbu privacy delete`) |
| `PUT /v1/privacy/leaderboard {optIn}` | Session. Off by default |

**Quest progress** (per profile; quests come from the signed `datasets/quests/v1` of SkyblockUltimate-Data)

| Call | What |
| --- | --- |
| `GET /v1/profiles/:profileId/progress` | Session. `{catalogue, quests, achievements, xp, level, xpIntoLevel, xpPerLevel, done: [{questId, via, at}]}` |
| `PUT /v1/profiles/:profileId/quests/:questId {via}` | Session. `via` is `live` (seen as it happened) or `sync` (read from game state, only for `proof: state` quests). Refuses `proof: self` quests (422), missing prerequisites (409, with `missing`; a `proof: self` quest or one hidden in the profile's game mode is passed over, and what it needs counts instead), more than 60 live completions an hour (429). 503 until a quests dataset is published |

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

**Party finder** (`:activity` is one of `slayer diana fishing mining garden rift carries other`)

| Call | What |
| --- | --- |
| `GET /v1/party/activities` | Public. Activities and preset tags |
| `GET /v1/party/:activity/listings` | Session. Open listings |
| `POST /v1/party/:activity/listings {tier, slotsMax, slotsFilled?, tags?, requirements?, note?, voice?}` | Session. One per player per activity; lasts 30 min. Tier and requirement names pass the same filter as the note |
| `PATCH /v1/party/:activity/listings/mine {slotsFilled?, note?, tags?}` | Session. Renews it, with a new voice invite when the old one would end more than 5 minutes before it; a full party closes it |
| `DELETE /v1/party/:activity/listings/mine` | Session |
| `POST /v1/party/:activity/listings/:id/join` | Session. "Ask to join"; the leader then clicks Invite in game (`/party invite <name>`) |
| `GET /v1/party/:activity/listings/mine/requests` | Session. Pending requests (fallback without a socket) |
| `GET /v1/party/:activity/ws` | Session, WebSocket. `snapshot`, `listing.upsert`, `listing.remove`, and `join.request` (leader only); send `{"type":"ping"}` for `{"type":"pong"}` |

**Admin** (`Authorization: Bearer <ADMIN_TOKEN>`, optional `X-Admin-Actor: <who>`; all logged)

| Call | What |
| --- | --- |
| `POST /v1/admin/unlocks {uuid, cosmeticId, source}` / `DELETE` | Grant or take back an item (only for players who signed in) |
| `POST /v1/admin/flags {uuid, banned?, shadow?}` | A ban ends sessions, closes finder screens and takes down party listings at once; shadow hides cosmetics from others |
| `PUT /v1/admin/voice-channels {channels: [{id, name}]}` | Sets the voice channel pool |
| `GET /v1/admin/audit?limit=50` | Latest admin actions |

`GET /v1/health` always answers. With `BACKEND_ENABLED` set to anything but `"true"`, every other
call answers 503 (the off switch; the data repository's kill switch turns the mod side off).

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
   browser: it should show `"ok":true`.
6. **Secrets:** `npm run secrets`. It makes both secrets itself and hands them to Cloudflare
   without showing them; there is nothing to type or paste.
   - `SESSION_SECRET` is never shown or saved anywhere else. Changing it later
     (`npm run secrets -- SESSION_SECRET`) signs every player out.
   - `ADMIN_TOKEN` is also saved to `tools\backend\.admin-token` (git-ignored) because you need it
     for admin calls. Copy it from there into your password manager, then delete the file.
7. **Voice channels** (optional, can wait):
   1. In Discord, make a "Parties" category with voice channels "Party 1" to "Party 10", and give
      the existing bot "Create Invite" there.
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
