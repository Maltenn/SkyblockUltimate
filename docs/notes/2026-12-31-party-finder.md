# Party finder

**Party finder for everything (#100, Marc 2026-12-30):** server and live connection are here (`tools/backend`, `PartyLink`, experimental `api.online.PartyFinder`),
the screen is closed client code and never goes into this repository. One lobby for all eleven activities, one WebSocket, only while somebody looks, leads or waits.
A leader's press sends one `/party invite`; nothing invites, accepts or kicks by itself. Not deployed: [backend.md](../backend.md#party-finder-live-2026-12-30-issue-100).

- A request that ends (withdrawn, account deleted, ban) reaches the leader as `join.withdrawn`; asking again is a new `join.request`.
- `PartyLink` replaces a connection that did not answer the last ping. "No socket" may only be said when the server itself answers.
- A new activity also goes into `tools/discord/src/backend-admin.js`, or its contract test fails.
