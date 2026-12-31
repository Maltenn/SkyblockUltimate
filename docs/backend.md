# Online backend: plan

Status: **decided (section 14); phase 1 built, server and mod side, no public address yet** (section 15). Researched 2026-12-14
with four parallel research passes (hosting, identity and anti-cheat, cosmetics and party finder,
privacy and rules). Prices and limits change; re-check before building. Not legal advice.

Why: mod progression (#51), ranks and leaderboards (#52), shared cosmetics (#53) and the party
finder (#56) all need a small service of our own. Everything else in the mod keeps working without
it (architecture §10: the backend is an optional extra, never required to play).

## 1. Summary

- **Host on Cloudflare** (Workers + D1 + Durable Objects + R2), where the Discord Worker already
  runs. $0 to about 1k daily users, about $5 to $25 a month at 10k, about $60 to $100 at 50k.
  Almost no operations work for two hobby developers.
- **Identity: Mojang session-server join verification.** The mod asks Mojang to vouch for it,
  exactly like joining a server. The player's login token goes only to Mojang; we receive their
  UUID and name. No passwords, no emails, **never a Hypixel API key**.
- **Progress cannot be proven.** Everything the mod reads (sidebar, tab list, chat, menus) can be
  faked by a modified client, and Hypixel offers no signed proof. So: **rewards stay cosmetic,
  leaderboards are opt-in and checked** (plausibility rules, rate caps, review of the top, quiet
  removal). This is the main design decision, and it decides what is worth building.
- **Cosmetics:** curated items only (no uploads), assets on a CDN, one batched lookup "what do
  these nearby players wear". Free, earned by mod level. **No paid capes, ever** (Minecraft Usage
  Guidelines forbid selling capes or cape-like items).
- **Party finder:** listings live a few minutes in a Durable Object, pushed to open screens over
  WebSocket. Joining is one click = one `/party` command. Voice: a fixed pool of Discord voice
  channels handed out with short-lived invites.
- **Privacy:** store the minimum, opt-in for anything others can see, self-service export and
  delete through `/sbu privacy`, a one-page privacy notice. Many players are children, so
  high-privacy defaults and filtered free text.

## 2. Architecture

```
 Mod (platform/net, one client)                     Cloudflare
 ─────────────────────────────                      ────────────────────────────────────────
 BackendClient (HTTP + WebSocket,   ── HTTPS ──▶    api Worker  (auth, progress, boards,
   off-thread, optional, kill switch)                           cosmetics, privacy, reports)
                                                      ├─ D1: accounts, progress, scores,
                                                      │       equipped, reports, bans
                                                      ├─ KV / Cache API: board snapshots,
                                                      │       cosmetics lookups (cached)
                                                      ├─ R2 + CDN: cosmetic assets (hashed URLs)
                                                      ├─ Durable Object: party lobby
                                                      │       (one for all, WebSocket,
                                                      │        hibernation, alarm expiry)
                                                      └─ Cron: board snapshots, cleanup,
                                                              voice-pool release
 Discord Worker (exists, tools/discord) ◀── shares D1 / service binding ── admin slash
                                                      commands, report queue, voice invites
```

- One new Worker (`tools/backend/` or a repo of its own, decided at build time), same Node
  toolchain and `wrangler` deploy as `tools/discord`. Marc deploys with his own tokens, as now.
- In the mod: the backend is reached only from `platform` through one `BackendClient` service;
  features see values and events (`mod.level`, `party.board`, `cosmetics.equipped(uuid)`), never
  HTTP. Off-thread, cached, and turned off by a setting or the data repository's kill switch.
- Versioned API (`/v1/...`). The mod tolerates the backend being down: queue progress locally
  (crash-safe storage already exists) and sync later.

### Data (D1, first cut)

| Table | Columns | Notes |
| --- | --- | --- |
| `accounts` | uuid (pk), name, created, last_seen, flags (banned, shadow, board_opt_in) | name refreshed at each login |
| `progress` | uuid, profile_id, key, value, updated | quest/achievement state; keys come from data, not code |
| `xp_events` | uuid, source, amount, at | append-only, for audits and rate caps; pruned after 90 days |
| `scores` | board, uuid, score, updated; index (board, score DESC) | live values |
| `ranks` | board, uuid, rank | written by the snapshot cron |
| `equipped` | uuid, slot, cosmetic_id | only curated ids |
| `unlocks` | uuid, cosmetic_id, at | |
| `reports` | id, reporter, target, kind, ref, text, at, status | moderation queue |
| `discord_links` | uuid, discord_id, at | optional, opt-in |

**Quest design stays data.** Lucas owns quests and achievements. The backend stores only
opaque keys (`quest:garden.unlock`), states and XP amounts read from the signed quest catalogue in
SkyblockUltimate-Data, so the server can check "this quest exists and gives 50 XP" without knowing
what it is about. New quests ship as data, with no backend change.

## 3. Identity and sign-in

The flow (same shape as SkyblockOverhaul's `/auth/mojang/start|finish`, Apache-2.0, and NEU's
Ursa Minor backend):

1. Mod: `POST /v1/auth/start {name}` → server returns a random 128-bit nonce, stored about 60 s,
   single-use, bound to that name.
2. Mod calls Mojang `sessionserver.mojang.com/session/minecraft/join` (in Fabric: the session
   service's `joinServer`). The serverId is the SHA-1 of `skyblockultimate-auth:` plus the nonce, in hex. **The access token goes only to Mojang.**
3. Mod: `POST /v1/auth/finish {name, nonce}` → server calls `hasJoined?username=&serverId=` with the same hash,
   deletes the nonce, takes the **UUID from Mojang's answer**, never from the client, and returns
   a signed session token (HMAC, about 12 h). The mod re-runs the join when it expires.

Rules:
- **Only accept nonces we issued.** Otherwise any Minecraft server owner could replay a join
  hash from their own server to impersonate players.
- **Never join with the bare nonce** (#1235). A real server's login id has the same 40 hex characters, so a
  hijacked backend could hand one out and use the player's join there. The prefix is in
  `SessionServiceJoin.java` and `tools/backend/src/auth.js`; both have the same test example. Change them together.
- Sign in once per game session (Mojang reportedly allows about 6 joins per 30 s per account;
  undocumented) and keep sessions valid if Mojang is down (it had outages in July and August 2026,
  reported by news sites).
- Every account costs a paid Minecraft licence, which keeps fake accounts expensive.
- Explain it in the mod and docs in one line: "Like joining a server: your game asks Mojang to
  vouch for you. Your login token goes only to Mojang, never to us."

## 4. Trusting progress (anti-cheat)

What we can and cannot know:

| Claim | Can the server verify it? |
| --- | --- |
| This request comes from account X | **Yes** (Mojang join) |
| Player X reached Farming 50, cleared F7, unlocked the Garden | **No.** Read from the screen; a modified client can lie. No keyless Hypixel endpoint returns a player's profile |
| The claim is plausible | **Partly**: rules below |
| Game reference data (skill XP tables, collection tiers, item ids) | **Yes**, from keyless `/v2/resources/*` |

Layers, cheapest first:
1. **Stakes stay low.** Mod XP gives only cosmetics and titles; nothing tradable, nothing that
   helps in game. Achievements and quest progress are personal by default. Cheating then only
   wins a cape nobody envies, which removes most of the motive.
2. **Plausibility rules on the server:** quest ids and XP amounts must match the signed catalogue;
   counters only go up per profile; gains per hour capped per activity at the best known rate plus
   a margin; no timestamps in the future or bursts of old ones; fields must agree (skill XP fits
   the level); deltas from real sessions count more than a one-off "I am level 60".
3. **Statistics:** flag outliers against players at the same level (z-score), new accounts that
   jump straight to the top, identical report patterns from many accounts.
4. **Human review of the top:** a board shows the top N only after a moderator glance (Discord
   admin command). Review criteria stay private (osu!'s lesson).
5. **Quiet removal:** a shadow flag hides a player from boards for everyone else while they still
   see themselves. Bans and reversals through admin commands, all logged.
6. **Board design:** friends, guild and party views by default, the global board opt-in. Forgery
   matters least where people know each other.

Optional later layer, **needs Hypixel's OK first**: register our own Hypixel API application and
spot-check flagged or top players' public profiles server-side with our own key. The API policy
forbids user keys, keys in mods and proxying the API for third parties, but appears to allow a
project's own server key used for its own features (NEU's backend works this way). This changes
our earlier "no backend key" line (architecture §10), so it is a decision for Marc and a question
for Hypixel, not a plan. Players can hide API data, so "not visible" means "unverified", never
"cheater". Community APIs (Coflnet, EliteFarmers) only with their consent.

## 5. Leaderboards

- Clients write only their own scores through checked endpoints (section 4).
- A cron every 5 to 10 minutes builds snapshots: top 100 per board as cached JSON, and each
  player's rank into `ranks`. Clients read snapshots, so "what is my rank" never scans the table
  live (D1 is one thread per database, about 1,000 queries a second).
- Boards: overall mod level, season level, per area (quests done this month). Seasons reset
  scores into a new board key; history kept for titles ("Season 1 top 100").
- Only opted-in players appear by name; everyone else is hidden, not anonymised-with-hints.
  Paginated and rate-limited, no bulk export, so boards cannot be scraped into a tracker.

## 6. Cosmetics

- **Catalogue and assets:** curated items (capes, back pieces, hats, name colours from a fixed
  palette, HUD themes) with a `manifest.json` (id, type, slot, unlock rule, content hash) in the
  data repository, files on R2 behind the CDN with immutable hashed URLs. The mod checks the
  manifest at start and daily.
- **Who wears what:** `POST /v1/equipped {uuids: [≤100]}` returns ids for mod users only.
  The mod calls it when players come into view, debounced about 2 s; caches positives 5 min,
  negatives 10 min; keeps its answers when the player warps, since every island is a new connection; backs off on 429.
  The server does not cache the answer: a ban or privacy delete could not be cleared from every data centre, and it would
  save only cheap D1 reads. The mod's own cache is what saves calls.
- **Unlocks:** from mod level and achievements, checked against the server's account record, so a
  client cannot equip what it has not unlocked (although the level itself is only as honest as
  section 4).
- **Local first still works:** without the backend, the player sees their own cosmetics.
- Rules: aesthetic only, drawn only on our clients, nothing that hides or reveals players or
  changes hitboxes (architecture §19). No uploads and no free-text names: no moderation or
  copyright problems. Free only; if paid items ever come, **never capes or cape-like items**
  (Minecraft Usage Guidelines), and never anything that helps in game.

## 7. Party finder (#56)

- **What it adds:** every activity Hypixel's own finder does not cover (slayers, Diana, fishing
  and sea creatures, mining events, carries as their own type), optional voice, and a link to
  Hypixel's own Party Finder for dungeons and Kuudra instead of a copy of it.
- **Listing:** `{id, activity, tier, leaderUuid, leaderName, slots {max, filled},
  requirements {key: min}, tags[], note (≤80 chars, filtered), voice {enabled, invite?}, created,
  expires}`. Expires after 30 min unless the leader's mod renews it; closes when the Mod API's
  party info says the party is full or gone.
- **Join flow:** a player presses "Ask to join"; the leader sees the request in game and presses
  "Invite", which sends `/party invite <name>`. **Every party command comes from one click.** No
  auto-invite, auto-accept, auto-kick or auto-warp (BetterPF-style auto-kick is a rules risk).
  Requirements shown are what each player's own mod reports: a hint, not a guarantee.
- **Live updates:** one Durable Object for all activities (since 2026-12-30, so that one screen can show everything over
  one connection; it holds 1,000 listings, 200 per activity) holds listings in its
  SQLite storage, expires them with an alarm, and pushes changes over WebSocket with hibernation
  (outgoing messages are free, no charge while idle). The mod connects only while the finder screen
  is open or it has a listing; one HTTP snapshot on open is also the fallback. Polling instead
  would cost hundreds of dollars a month at a few thousand players.
- **Discord voice:** a **fixed pool** of voice channels ("Party 1" to "Party 20") in a Parties category. A listing with
  voice gets a free channel and a unique invite (at most an hour, `max_uses` = slots). The mod opens the invite link in the
  browser on click. When the channel closes (Marc, 2026-12-28, #1578):
  - It is the party's **until its time runs out**, also when the party is full or the leader closes the listing. The
    leader's next listing gets the same channel. A ban, a takedown or deleted data ends it at once.
  - After that time the 10-minute cron looks who is inside. At least two people who are not deafened count as talking,
    and they **keep the channel for as long as they stay**. An empty one goes back to the pool.
  - If nobody talks on two looks in a row, whoever is left is **moved to the server's AFK channel** (out of voice when the
    server has none), then the channel closes. If moving fails it stays taken: a party must not find a stranger inside.
  - **What the service cannot tell:** who speaks, and who is away from the keyboard. Discord gives neither to a bot
    that is not in the call itself. A party that fell asleep in the call is therefore Discord's part: with an
    **inactive channel** set in the server, the desktop app moves everybody who neither speaks nor touches mouse or
    keyboard for the set time. Playing counts as activity, so a quiet party that plays stays. Browsers and
    phones do not do this (read in [an analysis of Discord's app](https://slack.green/en/blog/discord-afk-timeout),
    not tested), so people there hold a channel until fewer than two are left.
  - **How it sees them:** Discord has no plain request for "who is in this channel". `src/gateway.js` signs in to Discord's
    gateway for a second or two, reads what it sends first, and leaves. It does so only when a channel's time is over, so at
    most 144 times a day (Discord allows 1,000), and no bot has to run all day.
  - No server id is written down anywhere: the pool's channel ids say which server it is, so the new public
    server (#1579) only needs `/sbu-voice` with its own channels.
- Listings are also mirrored into a Discord channel so people on Discord can see and join.
- Optional Discord account link through Discord's OAuth (Linked Roles), proved on our side by the
  Mojang sign-in. Gives a "Verified player" role and lets the bot DM a party (only if they opt in).

## 8. Privacy and safety

- A Minecraft UUID and name, and an IP address, are personal data under GDPR.
- **Minimum data:** no emails, passwords, hardware ids, chat logs or IPs in our database.
  Cloudflare's own logs only.
- **Basis:** the features a player turns on (sign-in, XP, cosmetics, their own listings) run as
  part of the service they asked for; anything others see that the player did not post
  (global board entry, public profile, Discord link) is **opt-in and off by default**. This also
  avoids the GDPR consent-age rules (13 to 16 by country) for the core.
- **Children:** many players are under 16, some under 13. High-privacy defaults, no nudging,
  party notes filtered for contact details (emails, phone numbers, social handles, invite links),
  preset tags preferred over free text. Discord features say 13+ (Discord's own minimum).
- **Rights, self-service** (the Mojang sign-in proves who is asking): `/sbu privacy export`,
  `/sbu privacy delete`, `/sbu privacy leaderboard off`. Export and delete also work for a banned player, who gets no session:
  the join at Mojang alone proves who asks. The ban outlives the delete as the uuid, the flags and a session counter.
- **Retention:** listings gone within hours, `xp_events` 90 days, inactive accounts deleted after
  18 months, reports a year.
- **Documents before launch:** one-page privacy notice (who, what, why, who sees it, processors:
  Cloudflare and Discord, retention, rights, children, contact), short terms, a written retention
  policy and security note (the amended US COPPA rule, in force since 2026-04-22, asks for both),
  and a short risk assessment for the UK Online Safety Act (party notes are user-to-user content;
  even small services need reporting and quick takedown). Accept Cloudflare's DPA in the dashboard.
- **Notices:** "Not affiliated with Hypixel" (already required) and Mojang's "NOT AN OFFICIAL
  MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT."

## 9. Hypixel rules fit

- Allowed Modifications cover aesthetic and information mods; nothing on the page speaks about a
  mod's own server or about other mod users seeing cosmetics. Other SkyBlock mods do both; it is
  tolerated, not confirmed (unverified gap).
- Keep the spirit of the API policy even where it does not strictly apply: rank only our own mod
  XP, never build stat histories of other players, never send other players' game data to the
  backend (only UUIDs for the cosmetics lookup), never tie a nick to a real name.
- Party commands only on a click (docs/research/hypixel-rules.md §2).

## 10. Moderation

- Free text only in party notes (≤80 chars), filtered (multilingual word list, leetspeak
  normalised, links and contact details blocked). Names come from Mojang, no custom names.
- Report and block in game (block hides a player's listings and cosmetics locally).
- Rate limits per UUID: one open listing, about 5 edits a minute, report limits; Cloudflare
  rate-limiting rules per IP.
- Admin tools as Discord slash commands in a private channel on the existing Worker: `/sbu-ban`,
  `/sbu-unban`, `/sbu-shadow`, reports, listing removal and purchases. Every action logged. Built, not registered yet:
  [discord.md](discord.md#backend-admin-commands).
- Requests of a shadow-flagged player are stored but never shown. The privacy export gives the day of a handled report,
  not its time or outcome.

## 11. Phased plan

| Phase | What | Depends on |
| --- | --- | --- |
| 0 | Decisions below; privacy notice and terms drafts | Marc |
| 1 | Backend skeleton: Worker, D1 schema, Mojang sign-in, `/sbu privacy`, kill switch; `BackendClient` in `platform` | phase 0 |
| 2 | Cosmetics sync: manifest, equipped lookup, unlock check, first free items | phase 1, art |
| 3 | Progress sync and mod XP server side, with plausibility rules | phase 1, Lucas's quest catalogue (#51) |
| 4 | Leaderboards: friends/party views, then opt-in global with snapshots and review | phase 3 |
| 5 | Party finder: lobbies, WebSocket, one-click invites, Discord voice pool and mirror | phase 1 (can run parallel to 2 to 4) |
| 6 | Seasons and the free reward track; optional Discord account link | phases 2 to 4 |

Phases 2 and 5 do not depend on progression, so they can start before Lucas's quest design is
final.

## 12. Costs (estimates, not measured)

Assumptions: 2 h play a day, about 50 requests an hour (cosmetics lookups dominate), progress
sync every 5 min, 20% of players open the party finder for 30 min.

| Daily users | Monthly cost |
| --- | --- |
| up to 1k | $0 (free tier), or the $5 Workers Paid plan for headroom |
| 10k | about $12 to $25 |
| 50k (100k peak) | about $60 to $100 (less with 15-min progress sync and good caching) |

Main risks: a Durable Object that never hibernates (about $3.50 a month each), cosmetics lookups
that miss the cache, polling instead of WebSockets. Alternatives checked: Supabase ($25 a month
from the start at real scale), a VPS with Postgres and Redis (flat price, but backups, patching and
uptime fall on us), Firebase (weak for leaderboards, strong lock-in). Cloudflare lock-in is
moderate: D1 is SQLite, only the Durable Object code would need rewriting.

## 13. Risks

- **Faked progress** on public boards (section 4): mitigated, never solved.
- **Hypixel's stance** on mod backends and shared cosmetics is unwritten; a rule change could
  force features off (the kill switch covers this).
- **Mojang sign-in** outages or endpoint changes: sessions outlive outages; everything degrades to
  local.
- **Moderation load** grows with free text and voice; keep text minimal.
- **Legal duties** for a service used by children (privacy notice, takedown, risk assessment):
  small but real; do them before public launch.
- **Bus factor:** two people. Keep it serverless, documented and scripted like `tools/discord`.

## 14. Decisions (Marc and Lucas, 2026-12-14)

1. **Host: Cloudflare** (Workers, D1, Durable Objects).
2. **Trust model: cosmetic progression counts only what can be confirmed.** Nothing a client merely
   reports unlocks cosmetics or ranks; which quests are provable is being listed in #77.
3. **Never our own Hypixel API key.** The mod confirms things itself from what the game shows
   (tab list, menus, chat, Mod API); no server-side spot checks.
4. **Cosmetics**: paid non-cape cosmetics and a supporter tier in the client; the supporter badge
   is also shown in the mod (#83); never capes for sale.
5. **Voice: fixed pool** of Discord voice channels.
6. **Privacy contact: Marc.**
7. **Go-live (Marc, 2026-12-15):** deployed now for **invite-only testing**; no public use until
   the privacy notice, Cloudflare's data processing addendum and the rate limits in #102, all
   before the beta.

## 15. Built so far (2026-12-14, issue #90)

Code: [tools/backend](../tools/backend/README.md), with the API reference and Marc's go-live steps.
625 tests run inside the Workers runtime with `npm test` (CI: `.github/workflows/backend.yml`).

- **Sign-in** as in section 3: server-issued 40-hex nonce, single use, 60 s, bound to the name, at
  most 5 a minute per name and address (never per name alone: that let anybody lock a player out). Nonces are signed, not
  stored; only used ones are kept until they end; UUID from Mojang's `hasJoined`; HMAC session tokens for 12 h, ended at
  once by logout, a ban or a privacy delete (a per-account session generation).
- **Accounts and profiles:** SkyBlock profiles registered per account (at most 12).
- **Quest progress** (issue #108, after #77): per profile, checked against the quest catalogue that the
  Worker reads from SkyblockUltimate-Data's signed releases (same Ed25519 key and checks as the
  mod; refreshed by the cron, kept in D1). Only quests the mod can prove are stored (`proof` state
  or live, never self); `sync` only for state quests; prerequisites (the `requires` list and the
  previous chain step) must be done; live completions are capped at 60 an hour. Flat XP (100 per
  quest, a level per 10 quests, both settings). **Open in #93, not decided by the code:** progress
  made before install (each completion records `via`, live or sync, so any option can be applied
  later) and achievement XP (recorded with 0 XP for now).
- **Cosmetics:** placeholder catalogue (`src/catalogue.js`) with free items and server-granted ones;
  unlocks are per account and carry over between profiles; equip checks the slot and the unlock;
  batched lookup of up to 100 UUIDs, hiding banned and shadow-flagged players. Nothing a client
  reports unlocks anything; grants come only from the admin API for now.
- **Party finder:** one `PartyLobby` Durable Object for all activities with SQLite storage, 30-minute
  listings renewed by edits, alarm expiry, hibernating WebSockets (`snapshot`, `listing.upsert`,
  `listing.remove`, `join.request` and `join.withdrawn` to the leader only), "Ask to join" requests, preset tags,
  filtered notes. Fixed voice pool (decision 6.4) leased per listing with a unique Discord invite
  (`max_uses` = party size) when a bot token is set; the cron frees leases that ran out.
- **Privacy:** export, delete (including open listings), leaderboard opt-in off by default;
  accounts unused for 18 months are deleted by the cron; banned or shadow-flagged accounts keep a
  bare uuid marker so deleting cannot undo moderation.
- **Admin:** grants, bans and shadow flags, the voice pool, an audit log (`ADMIN_TOKEN`).
- **Off switch:** `BACKEND_ENABLED`.

### Hardened (2026-12-24, issues #101, #102, #700)

Nine review and build passes, then an independent second review; every fault was first shown by a failing test. Deployed on
2026-12-31 (to update it: README, "Updating a running backend").

- **Rate limits**: sign-in per IP address, everything else per account, through Cloudflare's rate limiting bindings.
  Approximate, per Cloudflare location. The address is only a counter key, never stored.
- **Party finder safety**: one open listing per player over all activities; the Discord invite goes only to the leader and
  the players they accept; limits on edits, listings, requests and sockets; notes, tiers and requirement names pass a filter for
  contact details and a word list in ten languages, which still needs native speakers. A ban or shadow flag reaches open listings.
- **Reports** with preset reasons and a copy of the note; kept a year at most.
- **Client ownership** (#700): one record per purchase (order reference, uuid, dates, taken back or not), at most one active
  per account. It says nothing about a store. The record outlives a privacy delete and 18 months without use, and the answers say
  so. The launcher does not ask yet; the real gate has to be a check on each download, which is not built.
- **Privacy**: a delete that meets a failure can be repeated; writes that were under way leave nothing behind; the export
  names what it leaves out. Banned players can export and delete too, and nothing else. The admin log keeps its lines, with the uuid, for two years.
- **Quest catalogue**: downloads have limits, and an older, empty or damaged release never replaces a good one.

### The mod side (2026-12-23, issue #99)

Code: `platform/net`, one `BackendClient`; what features see is in `api.online`. Tested over real HTTP against a
fake server on the same PC (`BackendClientTest`), never yet against the Worker or Mojang.

- **Off by default** (`online.account`, "Online features"). The setting, `/sbu pause` and the data repository's kill
  switch (target `online.account`) all stop it, also in the middle of a sign-in. Off, or without an address, it
  makes no request and starts no thread. The address is a constant in `BackendAddress`: remote data
  may never add a host. For a test server start the game with `-Dsbu.backend.address=http://localhost:8787`
  (HTTPS only, except to this PC).
- **Never in the way:** one background thread for all requests, 10 seconds at most for each, no redirects. After an
  error, requests nobody typed wait 30 seconds, doubling up to 30 minutes; a `Retry-After` counts for typed ones too.
  One log line when the kind of trouble changes.
- **The switch alone sends nothing.** With an address built in, the player is told in chat what goes to which
  address and agrees with `/sbu privacy agree`. The agreement is for that one address, so a switch set while nothing was
  open, or a changed address, asks again. Deleting the account takes it back.
- **Signs in only when something is asked**, not at start: no feature that needs it, no sign-in. The session lives in
  memory, is renewed 5 minutes before its end and once when the server answers 401. A wrong PC clock cannot cause more
  than one sign-in per 5 minutes.
- **The Minecraft access token** is read and handed to the game's session service in one place
  (`SessionServiceJoin`). Failures become one of a few fixed sentences without a cause, so neither that token nor our
  own session token can reach a log, file, message or `/sbu diagnostics`.
- **`/sbu privacy`**: `export` saves a JSON file in `.minecraft/skyblockultimate/privacy`; `delete` asks for
  `delete confirm` within a minute and then switches online features off, because the next request would make a new
  account; `leaderboard [on|off]`. They need online features on, as nothing is sent while they are off.
- **For features:** `Cosmetics.equipped(uuid)` and `Cosmetics.watch()` (players in view are looked up only while a
  feature watches, on SkyBlock, never invisible players or NPCs, and not with "See others' cosmetics" off), and
  `PartyFinder` with the value `party.board` (below).

- **Waiting and deleting (2026-12-24):** a `Retry-After` may be seconds or a date, counts for an hour at most, and also stops
  commands already queued. After a delete that was not confirmed, nothing is sent by itself until it is, or until the player
  switches online features off.

### Party finder, live (2026-12-30, issue #100)

- **One connection for everything** (`PartyLink` in `platform/net`): `/v1/party/all/ws` is open while somebody called
  `PartyFinder.open()` (and a minute longer), or the player has a listing or waits for a leader. Otherwise nothing is sent.
- **Eleven activities:** slayer, diana, fishing, mining, garden, foraging, combat (dragons and bosses), rift, events,
  carries, other. `all` works for reading only. A listing belongs to one activity and every change names it.
- **When it breaks:** at once again after the server's hourly reconnect, a minute later when another game of the same player
  took over, otherwise after 5 seconds, doubling up to 5 minutes with some chance in it. Where sockets are blocked, the
  list is fetched every 30 seconds.
- **A leader who leaves** takes the listing along: 3 minutes after the last connection of a leader ends, it closes. A game that
  crashed comes back in time.
- **A refusal of the server is an answer, not a failure**: it becomes one sentence (`PartyLink.refusal`) and does not make
  other requests wait.
- The mod sends no game command for any of this. The screen is part of our client and not in this repository.
- Tested with the Worker's own tests and `PartyLinkTest` (real HTTP and WebSocket on one PC). Deployed by Marc on 2026-12-31. An update needs
  `npm run db:migrate`, then `npm run deploy`. Listings open at that moment are lost, nothing else.

Marc deployed on 2026-12-31 and gave the address, which is now in `BackendAddress.ADDRESS`. Online features stay off until a player turns
them on and agrees. A client game test has no address unless it names one. Before the public beta: the privacy notice and #102.

Not built yet (follow-up issues): the cosmetics renderer, 
progress sync from the mod, unlocking
cosmetics from mod levels, leaderboards, a cosmetics manifest in SkyblockUltimate-Data with assets on R2, the
store and its connection to the purchase records, and the finished privacy notice.

## Sources

Cloudflare: developers.cloudflare.com/workers/platform/pricing, /d1/platform/limits,
/durable-objects/best-practices/websockets, /durable-objects/platform/limits. Mojang join flow:
wiki.vg/Protocol_Encryption; SBO `MojangAuth.kt` (Apache-2.0); NEU ursa-minor README. Hypixel:
developer.hypixel.net/policies, support.hypixel.net Allowed Modifications and Parties,
api.hypixel.net. Minecraft Usage Guidelines: minecraft.net/usage-guidelines. Discord:
docs.discord.com/developers (channel, invites, rate limits, voice, linked roles), Developer
Policy. Privacy: ICO games guidance (Children's Code), FTC COPPA amendments (Federal Register
2025-04-22), Ofcom small-services guidance, Cloudflare DPA. Cosmetics: optifine.readthedocs.io/capes,
MinecraftCapes and Cape Provider (Modrinth). Other games: Steamworks leaderboards, osu! wiki,
speedrun.com moderation rules.
