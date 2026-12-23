# PR 1223: the screen for own widgets and rules

Read whole: `core.studio` (all classes), the changes to `TextField`, `SettingsPage`, `SoundPickerPage` and `UiRoot`'s use of them,
`StudioScreen`, `PageScreen`, `SoundPickerScreen`, the commands, `Template`, `Expression`, the running part of `CustomContent`, `AlertCenter`.
Saving and `custom.json` belong to the other report.

## Fixed

| Severity | Where | What was wrong | Now |
| --- | --- | --- | --- |
| Critical | `GameSession` (chat) | A chat line the mod writes goes through the same game method as a line of the server, so it was captured and handed to the rules again. A rule "Chat has RARE DROP" with a chat note `{message}` started itself without end inside one tick: the game stood still for good. **Try it** on such a rule also ran the real rule, started its wait time and let other rules hear it | Lines that start with `[SBU] ` are still recorded, but no rule or feature reads them |
| High | `RuleDraft` | A rule text over 500 characters (values count with their full name) threw out of the key or click that left the field, which ends the game | "A text is too long"; it waits as *Not saved* |
| High | `Names`, `TemplateText` | Typing `{...}` or `{.}` made a value without a name. Drawing its name failed, so the page stayed empty, also when opened again | Braces with only dots are text; such a value in an old file shows as it is |
| High | `RuleDraft`, new `SlowPattern` | Any valid pattern was saved. `(.*)(.*)(.*)(.*)(.*)(.*)x` needs minutes and more on one chat line | A new or changed pattern is tried on four lines with a limit on steps (about 10 ms, once per change) and refused when it is over. See below: rules from commands and the file are not covered |
| Medium | `Condition` | A time was read as an amount: "time left is below 5m" meant 5,000,000 seconds, while the list shows times as `12m 40s` | `90s`, `5m`, `1h 30m`, `2d 4h`; a number alone is seconds |
| Medium | `StudioPage.pickValue` | "Part 1" of a pattern could be picked to compare, but `1` in a condition is the number 1, so the rule never ran and nothing said so. The SkyBlock date value filled in `SkyblockDate[...]` | Neither is offered to compare (both still are for texts; the date as text is `clock.date`) |
| Medium | `Form`, `StudioPage` | At 427 x 240 (a window of 854 x 480) the value to compare had 25 px, and at 320 x 240 none, with the fields beside it outside the page | The list and the wide fields give room; everything stays inside |
| Low | `StudioPage`, `Picker`, `SoundPickerPage` | A window under about 146 px high gave a negative size: an error out of the next click or drawing | Sizes stop at zero |
| Low | `Form`, `UiRoot` | A press on a row cut at the edge scrolled it at once, so the button was gone at the release and nothing happened | It scrolls after the release |
| Low | `StudioPage` | After a click beside everything in the value list, typing, Up, Down and Enter did nothing | They work as before the click |
| Low | `StudioPage.compare` | Opening the list and taking the value already chosen emptied what it was compared with | It stays |

Each has a test that fails without it (`StudioPageTest`, `StudioTextTest`, `SoundPickerPageTest`, `OwnChatLineTest` in testkit).

## Checked, nothing to fix

- 90,000 random clicks, keys, pastes, wheel turns and resizes over 60 runs, with values that appear, vanish and change type, events and chat
  meanwhile: no error, and the file read back was the same each time (after the fixes; not kept as a test).
- The right row after rename, delete, filter and with a waiting new entry; empty lists; 100 widgets, 200 rules, 3,600 values.
- **Try it** has no way to send a chat message or a command. The sound goes through the preview, which stops when the screen closes; big text, line
  and card end by themselves after 3 to 5 seconds. The preview is drawn into the page's own list and never registered with the HUD.
- The sound picker returns to the same page and rule; closing the screen saves; names, samples and the page are free after closing.
- Drawing: only when something changed and twice a second for the values.
- Rules cannot loop through events: no alert fires one, and a sound that answers a sound stops after one step.
- `Pattern.compile` threw nothing but `PatternSyntaxException` for 4 million random patterns.
- The settings buttons and the search fit from 320 px on.

## Needs a decision or belongs to `core.custom`

- **A slow pattern from `/sbu rule add` or an older `custom.json` still runs unguarded** in `CustomContent.match`, twice per chat line. The
  safe fix is there: match on a `CharSequence` that counts, as `SlowPattern.Counted` does (about 2 million steps), catch that and
  `StackOverflowError`, and switch the rule off for the session with one message. The screen's trial lines cannot prove a pattern safe for every line.
- A rule without **Wait** on a common word runs on every line. That is what it says, so nothing limits it. A default wait of a second or two for new
  rules would be kinder.
- The chat note or changed line of **Try it** stays in the chat window, as any chat line does. Only the player sees it.
- **Move** opens the HUD editor, and closing that goes to the game, not back to this screen.
- A comparison with `skyblock.date` in a condition written by hand compares the inner text.

## Needs the real game

- A rule with a chat note `{message}` on a real line: one note, no stand-still. The path was read in the 26.4 and Fabric classes, not run.
- The rule page at 854 x 480 with the game's own font.
