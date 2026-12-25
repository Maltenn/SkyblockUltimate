# Everyday, social and chat words, read as a new player (#1375)

Every feature of `everyday` and `social`, and the words of `chat`, compared with the code.

## What was confusing, and what changed

**Commands.** A bare word, nonsense, a missing word or an empty list often gave a list of verbs, a raw Java
error or silence. `todo`, `nav`, `radial`, `alias`, `replace`, `profit`, `log` and `tab` now say what to do.

| Typed | Before | Now |
| --- | --- | --- |
| `/sbu todo` (empty) | To-do list | No tasks yet. Try /sbu todo add pets Feed the pets or /sbu todo template |
| `/sbu nav move pets x` | For input string: "x" | Say which place: /sbu nav move pets 1 |
| `/sbu radial remove x` | Unknown slice | No shortcut called "x". See /sbu radial list |
| `/sbu profit` | /sbu profit new \| add \| drop ... | your lists, or: Start your own profit list with /sbu profit new Gems |

**Cards and messages.** Short forms and bare symbols became words.

| Before | Now |
| --- | --- |
| ? division by zero at 1 | Cannot work it out: nothing can be divided by 0, letter 1 |
| Network stall 1.3s | Froze 1.3s · your network |
| 12k · cookie off | 12k · no Cookie active |
| Legion at cap | Legion is full |
| Sorrow LS | Sorrow, Loot share |

**Settings words.** Units after a comma, "0 is off" in the description, and a description where a text field
wants a special form (item names, island names, colors, events). "Pop-up notice" is "Small notice" wherever the
code shows one. Search got words for 37 features and 33 new test lines.

**Not by color alone.** An outbid auction says "Outbid", owned cakes and finished raffle tasks get a check mark.

## Bugs fixed, with tests

- `/sbu log kc`, `add` and `remove` said "set" for bosses and items that do not exist, and changed nothing. They
  now check the log first, and take names ("Revenant Horror") as well as ids.
- Items to leave out of Item pickups only worked with internal ids. Names work now too.

## Left as it is

- Quiet defaults: no default was changed.
- `chat_filter.blank_lines` and `chat_repeat.blank_lines` do nearly the same. Both are off by default and work
  alone, so merging would need a rule for saved settings.
- Three fields still want ids or fixed words: Griffin check's other items, islands to skip, weather types.
- Enchanted Clock's "Problem" is Hypixel's own word.

## Needs a choice from Marc

- The chat look (`appearance.chat`: Merge repeats, Hide ads, Hide lobby chatter ...) and Chat filter plus Hide
  repeated messages cover the same ground in two places. One home would be clearer.

## For the owners of shared files

- `SbuCommands`: "Turn on social.discord in /sbu settings.", "Zoom works on SkyBlock with everyday.zoom on." and
  the mouse lock line show internal ids. `/sbu tab` says nothing, and `/sbu log` edits confirm, while the feature is off.
- `playtest.json` quotes "Hold HUD details" for Inventory HUD; it is now "While I hold the details key".
- `core` `SoundChoice`: the help line is a grammar (`ping|level_up|...`), not a sentence.
- Nothing here was seen in the running game; card widths were only checked by the module tests.
