# Options audit: everyday, chat, HUD and looks (round 14, 2026-12-25)

Rival options read one by one against our settings (`assets/sbu_*/lang/en_us.json`) and, where the words left it
open, our code. Honest scope: the first pass (75 minutes) read every option by name and description and opened a rival's
implementation only for the to-do triggers; the second (40 minutes) is below.

## Compared

| Rival | Where | Options |
| --- | --- | --- |
| SkyHanni | `config/features/` misc 292, chat 103, gui 56, skillprogress 41, commands 32, minion 18, chroma 9, stranded 2 | 553 |
| Skyblocker | General, Chat, Misc and EventNotifications categories | about 110 |
| Skysoft | chat, custom bars, fixes, zoom, real time, day, server info, buttons, utilities, full inventory | about 120 |

Most of `misc` belongs to other areas and was only checked for whether a home exists here, not option by option.

## Built

- **To-do tasks read the sidebar, a tab section and the action bar** (`sidebar:`, `tab:`, `bar:`), as SkyHanni's do.
  Text that stays on screen counts once, never in the first three seconds after a start or a warp. SkyHanni and NEU
  shares for those places import. New experimental event `ActionBarReceived`. Not checked live.
- **One line for a locked warp.** Our "Crypts needs its Travel Scroll: 1.2M · MVP+" now replaces the server's refusal
  instead of following it. Warp suggestions already said nothing of their own. Not checked live.

## Second pass (round 15, 2026-12-25)

About 40 minutes. Compared with defaults and limits: SkyHanni chat, gui, commands, misc and skillprogress; Skyblocker
general, chat, misc, event notifications and visuals; Skysoft chat, fixes, utilities, bars, gui, buttons and full
inventory. Implementations were opened where a name was not enough, not for every option. Nothing here is checked live.

Built:

- **`/call` completion.** The first pass said it was missing; it existed but only knew names after the contacts menu
  was opened. Now all 87 contacts are known (list from NotEnoughUpdates-REPO, MIT), your own first.
- **Enchanted Clock** repeats a waiting charge every N minutes until used (0, off, by default like SkyHanni).
- **`/show` hovers** get our enchantment lore, read from the item's words.
- **Icon search** in the list editor: up to 12 pictures by name or id, vanilla and SkyBlock items.
- **`/viewrecipe`** takes any case, spaces, item names and a page number (SkyHanni only fixes the case).
- **Empty menu panes** show no empty tooltip box (Skyblocker does this by default).

Defaults changed: both stash folds are on (SkyHanni folds by default; one line replaces a block).
Default kept: "Try SkyBlock again" stays off. SkyHanni warns with a title 60 seconds after a kick by default, ours
was set quiet on purpose (#1118).
Wrong words fixed: two autocomplete switches named friends and lobby players but switch contacts and all names.

## Open, with the reason

- ~~"Your XP" beside level costs in menus (SkyHanni, on by default).~~ Built: `everyday.level_cost`.
- Crosshair in third person, ~~no heart bobbing~~ (there already: Steady vanilla hearts in `performance`), choice of time formats (Skysoft, SkyHanni): small, not reached.
- Scoreboard symbols: no written description was found in docs/; not investigated.
- Discord status buttons to SkyCrypt and Elite (SkyHanni, on by default): a public profile link is Marc's decision.
- Skill XP: SkyHanni has an all-skills list, overflow levels and a pause time per skill. Left to the skill goals team.

Whole features of their own with no row in docs/parity.md (not built here; the upgrade reminder and the clock check are in batch-3):

- Muted narrator warning (SkyHanni, on by default).
- Cake Counter: soul found and offline changes (SkyHanni).
- Century Party invitation highlighter, party member outline and a party prompt after `/boop` (SkyHanni).
- Death sounds (Skysoft), speed presets, rare drop effects (Skyblocker), Wizard Portal "Earned by" lore (SkyHanni).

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
- Position, colour, spacing, "show outside SkyBlock" and the text box: the HUD editor, theme and `/sbu widget` do this.
- Chat filter kinds, word alerts, mute lists, reminders, party short commands: another team's; not matched one by one.

## Third pass (round 17, 2026-12-25)

Built: past days and three more counters in Earnings, several reminder times per event, repeating reminders, to-do tasks on
weekdays, museum, Bestiary, Garden and minion pages in the profile viewer.
