# Options audit: everyday, chat, HUD and looks (round 14, 2026-12-25)

Rival options read one by one against our settings (`assets/sbu_*/lang/en_us.json`) and, where the words left it
open, our code. Honest scope: this pass had about 75 minutes. Every option was read by name, description and default;
a rival's implementation was opened only for the to-do triggers. Two gaps were built, not the 10 to 20 the round aims
for, so the list of what stays open below is the main result.

## Compared

| Rival | Where | Options |
| --- | --- | --- |
| SkyHanni | `config/features/` misc 292, chat 103, gui 56, skillprogress 41, commands 32, minion 18, chroma 9, stranded 2 | 553 |
| Skyblocker | General, Chat, Misc and EventNotifications categories | about 110 |
| Skysoft | chat, custom bars, fixes, zoom, real time, day, server info, buttons, utilities, full inventory | about 120 |

Most of `misc` belongs to other areas (item value, trackers, Trevor, navigation, minions) and was only checked for
whether a home exists here, not option by option.

## Built

- **To-do tasks read the sidebar, a tab section and the action bar.** SkyHanni's custom to-dos match all four places;
  ours only matched chat and refused such shares. A task's text may now start with `sidebar:`, `tab:` or `bar:`.
  Text that stays on screen counts once, when it appears, and never in the first three seconds after a start or a
  warp (SkyHanni counts on every match). SkyHanni and NEU shares for those places import. New experimental event
  `ActionBarReceived`, posted only while a feature listens. Not checked live.
- **One line for a locked warp.** Our "Crypts needs its Travel Scroll: 1.2M · MVP+" now replaces the server's refusal
  instead of following it. Warp suggestions already said nothing of their own. Not checked live.

## Open, with the reason

Known items from the task that were not reached in the time:

- Quick navigation icon search (Skysoft has it): needs a picker in the platform editor.
- `/show` hovers with our enchantment lore (SkyHanni).
- Scoreboard symbols: no written description was found in docs/; not investigated.

Gaps a player moving over would notice, inside features we have:

- Tab completion for `/call <contact>` and for guild members (SkyHanni, the first on by default). Needs the
  Abiphone contact list read from its menu.
- Enchanted Clock: repeat the reminder every N minutes until used (SkyHanni, off by default).
- Discord status: buttons to the SkyCrypt and Elite profile (SkyHanni, on by default). Not built: a public profile
  link is a privacy decision for Marc first.
- Skill XP: SkyHanni has an all-skills list, overflow levels and a pause time per skill. Trackers by period and
  skill goals are another team's this round, so nothing was touched.

Whole features of their own with no row in docs/parity.md (not built):

- Account and profile upgrade finished reminder (SkyHanni, on by default).
- Warning when the computer clock is off, which would also protect our event timers (SkyHanni, on by default).
- Muted narrator warning (SkyHanni, on by default).
- Cake Counter: soul found and offline changes (SkyHanni).
- Century Party invitation highlighter and party member outline (SkyHanni).
- Party prompt after a `/boop` (SkyHanni).
- Death sounds (Skysoft), speed presets and rare drop screen effects (Skyblocker).
- Piece of Wizard Portal "Earned by" lore (SkyHanni).

Already in docs/parity.md and so not listed: chat translation, compact tab list, area navigation, last storage,
reverse party transfer, the Coral fish helper, Frog Mask, auto sprint.

## Same or better here (checked by setting name, not live)

Chat peek, copy with modifiers, longer and saved history, repeats, compact potion, Bestiary, coin, stash, contest and
experiment lines, chat format with part order, level brackets and YouTube ranks, profile icons, channel card,
Discord bridge, markdown, timestamps, tabs; real time with 12 h and seconds, TPS and ping, beacon power, tab
sections as cards, text replacements, movable vanilla HUD parts, zoom with every Skysoft option, non-God-Pot effects
with warnings, Bits on Cookies and gain lines, Enchanted Clock per boost, recent servers, time away with the rejoin
reminder, server restart warning, hide armour per piece, particles by kind and distance, fire overlay, stereo mute.

## Deliberately not taken

- Party chat commands that act for others (`!warp`, `!pt`, `!allinv`), auto-accept of the last invite, queued
  commands after the transfer cooldown, auto join SkyBlock: a key press or click sends at most one command here.
- Chroma text, rainbow action bar, crash on death, animal sounds on chat words, arrow and player trails, transparent
  tooltips: style or jokes; the theme and the rules cover what is useful in them.
- Position, colour, spacing and "show outside SkyBlock" switches: the HUD editor, the theme and `/sbu widget` do this.
- SkyHanni's text box: `/sbu widget` makes the same card with live values.

Chat filter kinds, word alerts, mute lists, reminders, party short commands and skill goals were left to the team
that builds them this round; SkyHanni's 30 filter kinds were therefore not matched one by one.
