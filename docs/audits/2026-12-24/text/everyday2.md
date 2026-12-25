# Text audit: everyday, second half (2026-12-24)

Every new or changed pattern of this half since 2026-12-21, compared with our recordings and the reference mods'
source, plus the text its features read without a pattern.

| Checked | Confirmed | Fixed | Label or source corrected | Still unverified | Hidden reads that needed a fix |
| --- | --- | --- | --- | --- | --- |
| 80 listed, 1 more found | 65 of 80 (14 seen in our recordings, 51 read by a reference mod) | 3 | 19 | 15 of 80 | 0 |

## Fixed

| Pattern | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `chat.prompt.options` (`PromptPatterns`; not on the list) | Carnival prompts put each choice on its own line behind `➜`. Only spaces and dashes were allowed, so the prompt card never opened there, although `Sure thing, partner!` was already known as a yes. `everyday.chat_confirm` is on by default. | SkyHanni `CarnivalQuickStart.kt`, its example line | An arrow is allowed before each choice; test through the feature |
| `chat.everyday.hoppity_rabbit` | A find with the rarity `SPECIAL` would be ignored | Recording 2026-12-14_09-51-05, Chocolate Factory lore: `Max Rabbit Rarity: SPECIAL`. The chat line itself is not recorded; SkyHanni accepts any rarity there | `SPECIAL` added |
| `menu.everyday.hoppity_rarity` | The same in the collection menu | The same | `SPECIAL` added; the pattern stays UNVERIFIED |

## Labels

- **Now VERIFIED (11):** `chat.gift.reward` and its `_coins`, `_xp`, `_potion`, `_rune`; `streamer.sidebar_server`, `tab_server`,
  `chat_sending`, `server_token`; `chat.filter.kill_combo`; `everyday.networth.soulbound`.
- **Now UNVERIFIED (8):** the six `sidebar.winter.*`, `sidebar.spooky.festival` and `tab.spooky.candy`. Their source files,
  `ScoreboardPattern.kt` and `ScoreboardEventSpooky.kt`, left SkyHanni with its Custom Scoreboard in 10.0, and nothing else in our
  copy reads these lines. They may well be right, but nobody checks them any more.

## Still unverified (15)

The eight above, `menu.everyday.hoppity_rarity`, `chat.gift.reward_stack`, `menu.island_beacon.tier`,
`chat.prompt.answer_yes_guess`, `chat.prompt.answer_no_guess`, `chat.prompt.costly` (a word list that only asks for a second press)
and `chat.bridge.link` (any web address, not game text).

`tab.winter.closes_in` stays OBSERVED for its label, but the way the time is written was never seen.

## For others

- `CarnivalPatterns`, `TabSectionPatterns` and `ProfileMode` in this module also name `ScoreboardPattern.kt`. Not changed here:
  their labels need the same look.
- `docs/game-state.md` still shows the old labels for the 19 patterns above.
- No logic fault found.
