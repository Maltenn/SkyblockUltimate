# Sweep, round 2: settings at their ends

Lens: every setting of every feature. Does a change take effect at once, what happens at each end, does every choice
have its own branch, does off mean off, is there a setting nothing reads.

How: scripts over all setting ids (about 3800 in 560 features) and their uses, and a temporary probe that changed settings
during every replay test and compared cards, marks, sounds, chat and values before and after.

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. A colour typed or pasted as `#FF0000` was accepted and shown as a swatch on the settings page, but features read plain hex and drew their default colour (seen in Kuudra build, Kuudra danger, ability areas, dungeon doors). | The settings page stores it without the `#`, unless the setting's own default is written with one. | `SettingsPageTest.aColourTypedWithAHashIsStoredTheWayFeaturesReadIt` |
| Low. A HUD card that reads a setting while it builds stayed old after a change, until one of its values changed (seen in Diana burrows, the chain step). | Every card builds again after any setting reads differently. One place in core, for all cards. | `DianaBurrowsTest.chainGuessBecomesTreasure` |

New check for all features: `AfterEveryTest` now ends each replay test with every setting of the running features at its
lowest, highest, empty and odd values and each choice in turn (`SettingEnds` in `testkit`, [testing.md](../../../testing.md)).
Nothing may fail. It has no exceptions, and no feature failed it. Its own test: `AfterEveryTestTest.aSettingWhoseEndBreaksTheFeatureFails`.
It proves "does not break", not "shows the right thing", and only for features a replay test turns on.

## Read without a fault

- No id is defined twice with a different kind or default, and every public setting is read somewhere.
- Every choice value has a branch or is the plain other case.
- Numbers where 0 means off are treated that way. Colour readers fall back to their default on anything else.
- Sounds, alerts, cards and marks hang on the switch that names them. No pair of settings that exclude each other clashes.
- Differences between "changed now" and "set from the start" in the probe were all history: a count or a sound already made.

## Found, not fixed

- Colours with 8 digits (with transparency) show as valid on the settings page, but dungeon doors, floor drops, Critter
  Capsules, cooldown slots and minion marks take six digits, as their docs say, and draw their default colour.
- A colour saved with `#` before this fix stays as it is until it is typed again.
- `fishing.trophy_frogs` plays one sound when the collection is complete, without a switch of its own. It happens once.

## Only live Hypixel can settle

- Nothing depends on the server. In game: open `/sbu settings kuudra build`, paste `#00FF00` as a colour, and the marks turn green.
