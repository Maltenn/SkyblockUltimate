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
- ~~Crosshair in third person~~ (built: `performance.hud_fixes.back` and `.front`), ~~no heart bobbing~~ (there already: Steady vanilla hearts in `performance`), ~~choice of time formats (Skysoft, SkyHanni)~~ (one for the whole mod since round 18): all there now.
- Scoreboard symbols: no written description was found in docs/; not investigated.
- Discord status buttons to SkyCrypt and Elite (SkyHanni, on by default): SkyCrypt is built (`social.discord.skycrypt`, off by default, Marc 2026-12-28); Elite stays out.
- Skill XP: SkyHanni has an all-skills list, overflow levels and a pause time per skill. Left to the skill goals team.

Whole features of their own with no row in docs/parity.md (not built here; the upgrade reminder and the clock check are in batch-3):

- ~~Muted narrator warning (SkyHanni, on by default).~~ Built in round 18.
- ~~Cake Counter: soul found and offline changes (SkyHanni).~~ There already: `everyday.cake_counter`.
- Century Party invitation highlighter, party member outline ~~and a party prompt after `/boop`~~ (built) (SkyHanni).
- Death sounds (Skysoft), ~~speed presets~~, ~~rare drop effects (Skyblocker)~~ (built: `everyday.chat_alerts.animation`), ~~Wizard Portal "Earned by" lore (SkyHanni)~~ (built).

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

## Fourth pass (round 18, 2026-12-25, #1492)

Built: to-do tasks with a picture and on days of the month, one time format for the whole mod, muted narrator warning, the
name on traded Wizard Portal pieces, an invite by key after a `/boop` (off by default), any sound for a chat word, and the
sound list plays what you turn down.

There already: the Cake Counter (gain since the last visit, soul found), and a speed per crop. Tab fills the speed of the crop
on the Rancher's Boots sign (`garden.farm_guide`), and a command key can send `/setmaxspeed 327` under a condition.

Not built then: rare drop effects, party member outlines and death sounds. The totem animation for a rare drop came later
(#1522, `everyday.chat_alerts.animation`, off by default). The crosshair in third person was listed here by mistake:
`performance.hud_fixes` has it ("Show crosshair in back view" and "Show crosshair in front view", both off).

### Settings per island: a design, not built

What is there does not carry it. `SettingsStore` has one layer of temporary values over the player's own, and the kill switch,
the playtest and the look previews share it. An island's value put there would replace or remove theirs, and theirs would
end with the next warp.

1. **A layer of its own** in `SettingsStore`, between the player's value and the temporary one: `Map<island id, Map<setting
   id, value>>` and the current island. Reading stays two map look-ups. `Settings.get` and `onChange` need no change, so no
   feature needs one either.
2. **Changing island** compares old and new values for the settings that either island names, and calls `onChange` only for
   real changes. It has to happen before the features of the new island start, so they start with the right values. While no
   island is known (a warp), the last one stays.
3. **Saving:** a block `islands` in `settings.json` beside the values, with the same checks (unknown id kept, wrong value
   ignored). An older version ignores the block. `Setting.validate` applies.
4. **Not every setting:** lists, notes, keys, private, online and protection settings and the look stay the same everywhere.
   A setting says so itself, by default from its kind (switch, choice, number and color can differ).
5. **Screen:** one small island button in the row's details, "Here only: Garden", as the HUD editor's scope chip does. The row
   shows a dot while an island has its own value, and Reset takes the island's value first.
6. **Packs, search and `/sbu diagnostics`** have to know the block: packs list it as changes like any other.

The open question is the feature switch (`<feature>.enabled`): a feature with its own island scope would get two answers to
"does it run here". Proposed: the island's value can only turn it off where it could run, never on where it cannot.
