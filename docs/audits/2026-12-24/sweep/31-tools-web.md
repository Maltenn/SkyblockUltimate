# Sweep 31: tools, website, workflows, bundled data

Every test below was seen failing on the old code. Nothing was deployed and no live service was called.

| Fault | Fix | Test |
| --- | --- | --- |
| Backend: a banned player's party listing (with its voice invite) stayed up for up to 30 minutes, and their open finder screen kept receiving. A deleted account's screen stayed open too. | A ban clears every lobby like a privacy delete does, and both close the player's sockets. | `party.test.js` "takes down a banned player's listing" |
| Backend: the Discord voice invite ended after 30 minutes although the listing had been renewed, so joiners got a dead link. | An edit makes a new invite when the old one would end more than 5 minutes before the listing. | "gives a renewed listing an invite that still works" |
| Backend: asking again for a listing with voice while you have one leased a second channel and made a Discord invite before it was refused. | Checked before the lease. | same test (one invite made) |
| Backend: contact details got through: in the tier, in requirement names, as "discord: name", and with invisible characters inside a word. | Tier and requirement names use the note filter; the pattern and the cleaning are repaired. | "refuses contact details in the tier", two note filter rows |
| Backend: a quest behind a "player ticks it" quest, or behind one hidden in the profile's game mode, could never be recorded. | Such a quest is passed over; what it needs counts instead. | `progress.test.js` "is not blocked by a step" |
| Backend: the same completion sent twice at once answered 500. | The first one stands, the second is accepted. | "takes the same completion sent twice" |
| Backend: a banned or shadow-flagged account unused for 18 months kept its name; a deleted one kept its leaderboard opt-in. The docs promise a bare uuid marker. | Both are cleared. | `accounts.test.js`, two marker tests |
| Discord board: "Done this week" and the open lists read one page, which pull requests fill. On 2026-12-24 the first 50 entries held 29 issues, while 544 were closed that week. | All pages are read (up to 2,000 entries). | `worker.test.mjs` "lists reach past the first page" |
| Discord `/start` and the review button took an issue away from the person who had claimed it. | Refused with their name, like `todo.mjs claim`. | "start leaves an issue that someone else has claimed" |
| "Linked issue" check: the first pull request from a fork that names a free issue fails, because its token may not claim. | The link counts, the message says a maintainer can claim. | `prlink.test.mjs` "a PR from a fork passes" |
| Recording scrubber left names in titles, chat hovers and entity tags, and the real account ids of party members. | All strings of a fact are covered; one id stays one made-up id. | `tools/playtest/test/test_scrub.py` |
| Playtest report: `--model medium` after a first run silently showed the old transcript. | Another model or language transcribes again. | `test_report.py` "another model" |
| Website: Downloads was 354 px wide on a 320 px phone. | The button wraps. | Playwright at 320, 390, 768 and 1280 px (by hand) |
| Website: `og:image` was a relative address, which the Open Graph format does not allow. Privacy said nothing is ever sent, although Discord status can be turned on. | Full address; one line about the option. | read only |

The committed live recordings hold no title or party facts, so the scrubber leaked nothing into the repository. Its output for
one of those recordings is the same as before.

## Read without a fault

Backend sign-in, tokens, cosmetics, admin, quest catalogue signature checks. Discord signature check, plans text, server layout
script. Quest converter and checks. Playtest frames and notes. `todo.mjs`, `sync-data.mjs`. Website links, anchors and keyboard
use (every control is a real button, link or summary). `data/` is release 1, with nothing in the kill switch, notices or overrides.

## Found, not fixed

- Sign-in: five `auth/start` calls a minute with somebody's name keep that player from signing in, and anyone can send them. It needs
  the limit per IP address that is planned in #102, not a change of the cap per name. Before the beta.
- Voice pool: one player can list in all eight activities and hold eight of the channels. A limit per player is a design choice.
- A channel is handed to the next party while people of the last one may still sit in it, and their invite can live on up to 30 minutes.
- `discord-plans.yml` checks out the pushed commit and pushes the thread ids without a rebase. If main moves while a new plan
  gets its thread, the id is lost and the plan gets a second thread. It has happened with none of the 26 plans.
- CI runs none of `tools/discord/test`, `tools/recipes/test_*.py` and `tools/fairysouls/test_*.py`. All pass today.
- A malformed percent sign in a backend address answers 500 instead of 400.
- The privacy draft talks about sending crash reports with consent; the launcher does not send any yet.

## Only live services can settle

- With the bot token set, renew a voice listing after 26 minutes and open the new invite from a second account.
- After the next deploy of the Discord Worker, compare "Done this week" on `#board` with the closed issues on GitHub.
