# Eighth pass: everyday, social, performance, text replacements, chat motion, HUD fixes

Changes since c64222d09: the quieter defaults and new names of #1118 in everyday, social and performance, text
replacements (#1115), smooth chat motion (#1120) and vanilla HUD fixes (#1116). The mixin targets, argument
numbers and clip handling were compared with the bytecode of Minecraft 26.4. Nothing was run in the game.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Chat filter card (`ChatFilters`) | Its switch is off and adds the card, but the card was also hidden by default. The first time a player turned it on, nothing showed and the switch jumped back to off. A second click was needed | One click shows the card |
| Pickup log, `alert_value` (words) | New on the settings screen as "Tell me about items worth (coins)". It only fires the rule trigger `pickup.valuable`: no notice, line or sound | The words say it feeds your own rules and shows nothing itself |
| [Weather](../../everyday.md#weather-478) (docs) | Said the card also appears on arrival when weather is only forecast | Says it appears only when weather is running |

The first two have a test that fails without the fix.

## Checked, nothing to fix

- **Chat motion, drawing:** the clip and the move are taken back also when drawing a line fails. The game cuts our
  clips to the window, so one reaching past the edge is safe. Text clips are not cut by the game; there we do it.
- **Chat motion, clicks:** hovering uses the moved position. Clicking uses the offset of the last drawn frame, which is
  what the player saw. Scrolling, a refresh, clearing, chat peek and a waiting message queue end the glide.
- **HUD fixes:** the crosshair's move is undone in `finally`, for all three sprites. If the extra hearts' number does not
  fit or something fails, the game's own hearts return. Hidden HUD, spectator, F3 and the SkyBlock health bar stay as they are.
- **Text replacements with streamer mode:** names are masked first, then your replacements run. If a replacement would
  bring a hidden value back, it is dropped. A chat line whose click runs a command is never changed. Menu titles and mod prices neither.
- **Off means vanilla:** with replacements, chat motion and HUD fixes off, each hook returns the game's own value.
  Every new injection is optional (`require = 0`).
- **Defaults:** each remaining alert still has a voice, and its sound follows its own switch. Confirmation prompts keep
  the card and the ping. No alert in this area warns of a loss within 15 seconds except the prompts.
- **Playtest steps:** a run shows the cards of its features even when they are hidden, so the steps still work.

## Needs a live check or a decision

- **Silent until the player finds them:** SkyBlock XP, Recent servers and Rabbit collection now start with the card hidden,
  the line off and the sound off. Values and rules still work. This follows "features stay on, their loud parts start off",
  but a new player will not notice them. One voice for SkyBlock XP (new levels only) would do. The Cooldowns card is
  hidden too, but the items feature shows the same timers on the slots.
- **Weather card:** Marc missed the weather on his screen ([playtest](../../playtests/2026-12-21.md)), so it was turned on. Since #1118 it
  no longer appears on arrival when the sky is clear and rain is only forecast.
- **Island Beacon:** if it ran out while you were away, the notice "Beacon out of power" and the line "Island Beacon has
  no power" come together. The current test expects both, so it was left. Suggestion: only the notice.
- **HUD fixes, failure:** the feature turns itself off without a line in the log. Only `performance.hud_fixes_available` tells.
- **Look at once in the game:** a gliding line with the chat above the bars, at chat scale 50 % and 100 %, and a click
  on a link while it glides.

## Not read

The unchanged parts of features only touched by a new name or place. The client game tests for the three new features were
not run. Speed per frame was judged by reading, not measured.
