# Round 3, c-backend: PRs 1424, 1426 and 1422

Checked by reading and by tests. Nothing was deployed, no live service was asked. Each new test was seen failing on the old code.

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. Live data: when a new release had a data set the mod could not read, the previous copy stayed only until the game was restarted. Then the mod fell back to the copy in its jar, so a feature switched off for everybody came on again | The release before the bad one is kept beside it (`whole-*`), and the start takes the bad data set from there | `DataRepoClientTest.aBadDataSetKeepsItsLastGoodCopyAfterARestartToo` |
| Medium. The party note filter refused normal dungeon talk: "insta start", "insta leap to me", "insta 1 shot", "runs 5:30, 5:45, 6:10", "cata 45 48 42 44 46", "need 104,672,425 xp", "discord: optional", "dc: no", "rank #1532" | These forms are allowed. Handles, names and phone numbers that look like them stay refused | `filter.test.js`: 20 allowed lines that failed before, 19 refused ones beside them |
| Low. A join request taken back and sent again kept its first time, so it could vanish from the leader's list seconds later while the player went on waiting | It waits its full ten minutes again | `party-safety.test.js` "a request sent again waits its full ten minutes" |

## Read without a fault

- Backend: rate limits and their keys, sign-in nonces, sessions, claims and their leftovers, voice leases and invites, bans and shadow
  flags against open listings, reports, purchases (all changes are single statements), quests, cosmetics, housekeeping, all six migrations.
- Privacy delete: what stays is what the documents say (moderation marker, open reports, admin log, purchase).
- Discord: person and channel are checked on every command and every button, answers are private, the token stays out of errors and redirects.
- Core: version ranges, kill switch lookup, clock set back or ahead, offline, retry waits, prices that keep the last good file, item list.
- Mod side: `BackendClient`, `BackendHttp`, `OnlineFeatures`.
- Launcher (#1422): rollback floor per channel, Debug output, own hosts. Its tests were not run here, nothing in it was changed.

## Found, not fixed

- A banned player gets 403 on the privacy export and delete too, so they cannot remove their data themselves. A decision for the privacy notice.
- Three numbers alone ("300 301 302") and "use discord, gg" are still refused: they look like a phone number and an invite.
- "ass" for the Assassin set, "call me when ready" and "snap to block" are refused by the word list. Left as they are for the children's sake.
- Logging out leaves open party finder sockets until they end by themselves, within an hour.

## Only live services can settle

- After the next deploy: `/v1/health` says that every limiter is there.
- Write "insta start, dc: no" as a party note: it is accepted.
