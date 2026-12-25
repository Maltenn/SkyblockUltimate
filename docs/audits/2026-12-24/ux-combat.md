# Usability round: combat (#1375, 2026-12-24)

Every combat feature read as a player who never saw the docs: settings, search, cards, alerts, chat and
`/sbu tag` and `/sbu bestiary`. Read in code and checked by tests, not played on the live server.

## What was confusing, and what it says now

| Where | Before | Now |
| --- | --- | --- |
| Kuudra danger, big message | Danger 6 Move! | Move! Floor 6/6 |
| Kuudra keys | coins ? · rep ? | purse not seen yet · reputation not seen yet |
| Kuudra keys | -54k coins | needs 54k coins |
| Kuudra chest profit | Net, `~ default`, ? | Profit, usual price, No price |
| Area bosses | Protector! · Dragon! | End Stone Protector spawned · Dragon spawned |
| Crimson minibosses | Up, Up?, – | Alive, Probably alive, Not seen |
| Wrong slayer mob | Revenant quest · X is Tarantula | Revenant quest, but X counts for Tarantula |
| Slayer rewards | Phone ready | Maddox can be called |
| Slayer records | not from spawn | Start of the fight not seen |
| Fire Veil without proof | ~Burning | Maybe burning |
| `/sbu tag` with no tags | No tagged players. /sbu tag <player> <note> | No player tags yet. Add one: /sbu tag Steve carry |

- **Unknown values:** rows that only said `-` are left out until there is a value.
- **Not by color alone:** an aligned pearl also says "Throw now", and a slayer boss that cannot spawn
  here also gets a ✖.
- **Settings:** about 45 names and 20 descriptions, for example "Minimum gap, seconds" is now "With
  Fewer, a sound every, seconds". Bare names such as Card, When, Check, Mark and Where say what they do.
- **Search:** about 30 new player queries, and search words where a feature was not found.
- **Overlap:** Slayer cleanup and Enderman sounds both quiet Endermen; the setting now points to the other.

## Bug fixed

- Kuudra crate order: the sound setting did nothing while the big message was off. They are independent now.

## Left as it is, and why

- Setting ids, feature ids, published values and trigger names, because players' own rules use them.
  So a rule can still see "Mana" or `cancelled` where the card says "Not enough mana" or "canceled".
- `~` in front of a number stays: it marks an estimate.
- Loud defaults of features whose purpose is one alert (Superior Dragon, Vanquisher, Kuudra crate order).

## For Marc

- `slayer_level.alert` is on and repeats the level up line Hypixel already sends. Off by default?
- Vanquisher uses a big message, a sound and a chat line for one spawn. Is one of them enough?

## Needs a change outside combat

- `setting_word.range` and `setting_word.radius` say "Distance in blocks" and "Radius in blocks"; the
  word list says "Distance, blocks".
- `SbuCommands` (`/sbu highlight`): "No mobs highlighted. /sbu highlight <name>, <name>..." should give an
  example, such as "/sbu highlight Zealot, Ghost".
- `playtest.json` types `/sbu tag <friend> colour aqua`: still works, but should read `color`.

## Second reader (round two)

138 setting words and every changed card, alert and answer read again against the code. Corrected:

- Dojo card said "not done" for tests whose menu was never open: now "not seen yet", and "no score" in the menu.
- Armor stacks lost the `~` on a maximum and time that were not read from the armor.
- Kuudra floor title: the action comes first again, and level 3 no longer reads like level 1.
- "Your pillar is within, blocks of boss" and its like were not English. "Hide with the boss within" hides particles only.
- The hint about `/sbu key` for calling Maddox is back, as the line under its setting.
- HUD editor names equal the feature's: Ballista build, Kuudra health, Arrows and arrow poison, Zealot tracker, Deployable timers.
- Fire Freeze: "Up and down, blocks" did not say what; it is "Freezes up and down, blocks". "Professor cue after" used a word
  its neighbors no longer use: "Cast at the Professor after, seconds".
- Area bosses lost "placed" from its line, so the search "eyes placed dragon" no longer found it: "Counts placed eyes".

Read and left: `~` before a number stays as the mark of an estimate. Vanquisher's hint still says "approx.".
No text that must equal Hypixel's was touched, and no published value, trigger or saved word changed. The sound of
Kuudra crate order without its big message is a wanted change and has its test.
