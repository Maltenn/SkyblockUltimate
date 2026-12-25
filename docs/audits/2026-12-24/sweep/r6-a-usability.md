# Sweep 30, part A: usability pass (PR #1425)

Every test below was seen failing on the old code.

| Fault | Fix | Test |
| --- | --- | --- |
| Settings: Undo after "Put changes back" on a whole feature did not restore everything when one setting writes others. With the look, a style option the player had set back to its default was lost, and so was what the look wrote in other features. | The step remembers every setting the reset really changed, and Undo leaves the rest alone. | `SettingsPageTest.undoingAWholeFeatureAlsoKeepsWhatAnotherSettingWrites` |
| `/sbu line clear water` looked for a waypoint "off water": the usual verb was translated although a name followed. Same for `area`, `bestiary` and `role`. | Such a verb is only translated when nothing follows, or when the command has a form for it (`perk remove mithril`). | `CommandHelpTest.aNameThatBeginsLikeAVerbStaysAName` |
| `/sbu alias Add ...` and `/sbu hollows Add ...` worked before and were refused with a wrong hint. | The check ignores capitals. | `CommandHelpTest.aVerbInCapitalsIsStillThatVerb` |
| `/sbu HUD` answered "is not ready yet". | It names `/sbu hud`; a click fills it in. | `CommandHelpTest.aWordInCapitalsNamesTheCommand` |

## Checked, nothing to fix

- Old command words still work: `notices dismiss`, `highlight a, b`, `key import clipboard`, `profit delete/copy/paste`, `tag <player> off`.
- No setting id, value id, card id or feature id was renamed or removed, and no language key went away. `appearance.style.safe_colors` is new.
- Safe colors, High Contrast and reduced motion: settings load before they are read, and they hold with the custom look off.
- Commands that are now refused while their feature does not run: each named place matches the feature's scope.
- Number and time formats in cards: only words and units were added.

## Needs a decision

- `/sbu tag clear` removes every player note at once, without asking and without undo (before: only `/sbu tag * off`).
- A number typed on a slider counts from its first digit: typing 15 sets 1 for a moment.
