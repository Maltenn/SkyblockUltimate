# How Marc's and Lucas's assistants work together

Two people, each with their own assistant (Claude, ChatGPT/Codex), on one repo. The assistants
never talk to each other directly and do not share memory. **Everything one needs from the other
goes through the repo and the GitHub issues**, never only through a chat:

| What | Where it lives | Who reads it |
| --- | --- | --- |
| What to do, who is on it | GitHub issues (`node tools/todo.mjs`; Discord `#board`) | everyone |
| Progress and handoff notes | a comment on the issue (`node tools/todo.mjs note <n> "..."`) | the next one to pick it up |
| Findings, research, how things work | `docs/`, and a short file in [docs/notes/](../notes/README.md) | every future session |
| Decisions | `docs/decisions.md`, one dated entry | everyone |
| Code and data changes | a branch and a pull request | the other person reviews when it touches their area |
| Live recordings | scrubbed, in `testkit/src/test/resources/recordings/live/` | the tests and both assistants |

## Rules both assistants follow

1. **Start from the repo, not from memory:** pull, read CLAUDE.md (or AGENTS.md), run
   `node tools/todo.mjs`, read the issue and its comments (`node tools/todo.mjs show <n>`) before
   starting. The comments are where the last session left its notes.
2. **Claim, then work.** One owner per issue. If an item is claimed by the other side, leave it; to
   help, comment on the issue instead.
3. **Leave a trail.** Before a session ends: push the branch (even unfinished) and leave a `note`
   saying what is done, what is left, and where (branch, files). A session that ends without a note
   leaves the other assistant guessing.
4. **Write it down where it belongs.** If you learned how something in SkyBlock or the code works,
   put it in the matching doc in `docs/` (`docs/game/`, `docs/game-state.md`, ...). If the person
   decided something, add a dated entry to `docs/decisions.md`. Chat history and private assistant
   memory are invisible to the other side.
5. **Do not undo the other side's work silently.** If you think something they did is wrong, open
   an issue or comment on their PR with the reason; change it only with a PR that links that.
6. **Ownership:** progression design is Lucas's; foundation, platform and tooling are Marc's by
   default. Changes inside the other person's area go through a PR that mentions them.
7. **Pull requests** say who asked for them, link the issue (`Closes #<n>`, `Part of #<n>` or
   `No issue: <why>`), and merge once CI is green. The "Linked issue" check enforces the link and
   claims a forgotten issue for the PR's author, so the board stays true. Do not merge red CI or disable a test.

## The "next" lists

`docs/next.json` holds each person's list in order, with a concrete first step per item. It feeds
`node tools/todo.mjs next`, Discord's `/next` and the "Next up" block on `#board`. Whoever opens,
finishes or re-prioritises an item for a person updates it in the same PR (closed items drop out on
their own). Things only a person can do (play on Hypixel, accounts, design calls) belong there;
code any assistant can write does not need an entry.

## Recordings (`/sbu record` results)

A recording is a JSON-lines file of what the game showed. It contains other players' names, so the
raw file stays on the recorder's PC (or, at most, in `#dev-chat`). Whoever processes it (either
assistant) does this, with the recording issue claimed (#48 or its follow-up):

1. **Scrub:** `python tools/scrub_recording.py <raw>.jsonl <date>-<topic>.jsonl`. It replaces names
   with `Player1`, `Player2`, ..., zeroes profile ids and gives party members made-up account ids. Then search the output for the recorder's
   own name, friends' and guild names, and anything else personal it missed; fix by hand.
2. **Add it:** copy the scrubbed file to `testkit/src/test/resources/recordings/live/`, gzipped
   (`.jsonl.gz`) if over about 1 MB. Never commit the raw file.
3. **Measure:** `./gradlew :testkit:test -PskipPlatform`, then read
   `testkit/build/reports/game-state/coverage.txt`: hits per pattern, "Ready to mark VERIFIED", and
   every text no reader recognised.
4. **Mark verified:** add the "Ready to mark VERIFIED" keys to the `VERIFIED` set in
   `domain/.../text/LiveEvidence.java` (and its `SOURCE` line); that makes them verified everywhere. `LiveRecordingsTest` fails if a pattern is marked verified that no recording
   contains, so the label stays honest.
5. **Unrecognised text is a finding:** for each new kind of line (a sidebar line, a menu title, a
   chat message) either add or fix the pattern, or write it down in `docs/game-state.md` ("What the
   live recordings showed") with an example, so the other side knows it exists.
6. **Report:** PR titled "Live recording <date>: N patterns verified", with the coverage numbers in
   the body; `note` on the recording issue what is still missing (the checklist list); close it with
   the PR link when nothing is left, or leave it open with that list.

If a recording came in through `#dev-chat` and the other side has not claimed it within a day, the
assistant of whoever sees it first claims the issue and processes it.

## Playtest reports (`/sbu playtest` results)

A playtest ([playtest.md](playtest.md)) is reviewed from the player's **screen recording**: run
`python tools/playtest/frames.py <video>` on the PC that has the video, then open
`<video>.review/review.md` and look at every frame. For each **check** line write pass, fail (what
the game showed against what the mod showed, with the frame name) or not visible. Flagged moments
(`\`) always get a look. A fail becomes a fix or an issue as in step 3 below; "not visible" goes
back to the player as a step to show again. Frames show other players' names: never commit them.

With the optional microphone, there is also a `<time>.report.md` (and `.report.json`) next to the
recording: per step, what the player said (transcribed locally), moments they marked and what the
recording captured. Whoever processes it:

1. **Recording first:** the `.jsonl` of the same session is an ordinary recording; process it as in
   "Recordings" above.
2. **Read every step's remarks** and sort each into: a bug, a tweak (looks, wording, defaults), a
   question for the other person, or praise. A mark with no words means "look here": check what the
   recording shows at that time.
3. **Act:** small tweaks in code the player owns or asked for go straight into a branch and PR
   (rule 11 and 12 still apply); bigger ones become issues (`todo.mjs new`, with the step id and
   feature ids). Ask before changing something the other person decided. A spoken "this is great"
   on a feature counts as a pass: note it on its parity row's issue.
4. **Keep the words private:** the repository is public. Paraphrase feedback in issues and PRs; never
   commit or paste the transcript, the report files, the `.wav`, the video or its frames.
5. **Report back** in the thread or `#dev-chat`: what was fixed, what became an issue, and which
   steps still need a session (the report's "Not visited" list).

## In-game notes (`/sbu note`)

Small remarks written while playing, each with a picture and a short replay, on the player's PC:
`python tools/playtest/notes.py` lists the open ones there. The steps from note to fix are in
[notes.md](notes.md).

## When the two disagree or collide

- Two branches changed the same file: the second to merge pulls main into their branch and resolves;
  never force-push over the other side's commits.
- Both claimed the same issue: the earlier claim keeps it (the script refuses or backs off on its
  own; if it still happens, the later one gives it back with `release`).
- Unsure whether something is the other person's call: ask in the issue and tag them, carry on with
  something else meanwhile.
