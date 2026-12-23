# Eighth pass: items, garden, fishing, foraging

Everything changed since `c64222d09` in these four modules, plus the crafting helper (#1114), own dye, trim and head
on armor (#1123) and the settings words of these areas. Base: `bd8de0132`.

## Fixed

| Severity | Where | What was wrong | Now |
| --- | --- | --- | --- |
| Medium | `GoldenFish` card | The recast warning is off by default now, and the card took its yellow colour from it. A clock of 8 minutes or more could run out with only 5 red seconds as a sign | Yellow for the last 20 seconds, whatever the warning is set to. Regression test in `GoldenFishTest` |
| Low | `garden.pest_profit.alert_value` | The default is 0, but the label did not say that 0 means off | "Big message above, coins (0 = off)" |
| Low | `fishing.barn_timer.show_from` | It now also holds back the "kill the pile" reminder, and nothing said so | Has a description |
| Low | `items.george` | The price in the pet tooltip moved to Shift, and nothing said so | The description says Hold Shift |

The three text fixes have no test of their own; `SettingsWordsTest` checks their length and that the keys exist.

## Checked, nothing to fix

Read in the code, not seen in the game.

- **Crafting helper:** marks, choices, the way back after a warp, and progress per profile. It only draws: clicks on our
  panels are cancelled locally and none is sent.
- **Own dye, trim and head:** only the own player is changed; other players and server menus show the real items. Looks
  saved by older versions (version 1) load, and a damaged file starts empty (`CustomLookTest`).
- **Other quiet defaults:** features not listed below keep at least one voice.
- **Settings that are new on the screen:** the ones added in these modules are read live and do something.

## Needs a live check or a decision

**On, but silent by default** (card hidden and every alert off). Not changed:

| Feature | Before | Now |
| --- | --- | --- |
| `fishing.volcano` | card hidden, change and gusher alerts on | nothing |
| `fishing.fights` | card, line and record alert | nothing |
| `fishing.species` | card hidden, first catch alert on | nothing |
| `garden.harvest_feast` | card | nothing |

Either turn these off by default or give each one voice back.

- **Golden Fish:** losing the clock is also silent now (the "clock reset" line needs the warning). The card shows it
  only while you look at it. Consider the warning back on at 20 seconds.
- **Playtest:** step `volcano` judges a card that is hidden, without saying to add it. The same goes for the Trophy Frog
  and Treasure cards.
- **Bazaar limit:** a player who had switched its card on must show it again, because the setting is gone and the card
  is hidden by default.
- **Stats tuning:** its panel steps aside for the Power Stones panel, but follows that switch only when the menu is
  opened again.
- **Crafting helper:** marks may blink for up to a second if the server sends the same menu with new colours only.
- **Item looks:** files are now version 2. After going back to alpha.12, saved looks would not load there.
- **Descriptions** saying "Hidden until you add it in the HUD editor" are slightly dated: Show card does it too.

**Marc's choices.** No default changed here goes against a choice I found written down. One is still open:
[review-sheet.md](../../review-sheet.md), "Even quieter defaults", asks Marc to confirm that extra Classic tooltip lines wait for Shift.
"Few cards on by default" in [decisions.md](../../decisions.md) supports the hidden cards.

## Not covered

The game was not run. Not read: the search words and test queries, unchanged parts of the feature classes, the core
settings search and Show card code, and tests beyond their changes.
