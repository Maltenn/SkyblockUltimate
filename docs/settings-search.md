# Names, words and quiet defaults

How a new player finds a setting, understands it, and is left in peace. Issue [#1118](https://github.com/Maltenn/SkyblockUltimate/issues/1118).
Checked by `SettingsWordsTest` (platform), `SettingsSearchTest` and `SettingsPageTest` (core).

## 1. Every feature and setting has plain words

They live in `platform/src/main/resources/assets/sbu_<area>/lang/en_us.json` (`sbu_shared` for all areas; older ones
in `skyblockultimate/lang`). A key may be in one file only.

| Key | What |
| --- | --- |
| `skyblockultimate.feature.<id>` | Name, 26 letters at most. What a player calls it, not our id |
| `skyblockultimate.feature.<id>.desc` | One line, 95 letters at most: what it does for you |
| `skyblockultimate.feature.<id>.words` | Words a player would type that are not in the name (never shown) |
| `skyblockultimate.setting.<id>` (`.desc`, `.words`) | The same for a setting. A `.desc` only where the name is not enough |
| `skyblockultimate.setting_word.<last part of the id>` | One name for a setting many features share (`hud`: Show card) |
| `skyblockultimate.choice.<setting id>.<value>` | Name of a choice, where the value itself is not plain |

Write: sentence case, no full sentences in names, a unit for every number ("Warn at, seconds"), what happens instead
of how ("Hide after, seconds", never "TTL"). SkyBlock's own names stay as Hypixel writes them.

## 2. Search

`SettingsSearch` looks in names, then search words, ids, choices and descriptions, and lists the best match first.
Words that mean the same find each other (`settings.same_words` in `sbu_shared`). Endings do not matter. If nothing
fits, it drops filler ("how do I turn off"), then forgives a typo, then takes any one word.
`platform/src/test/resources/settings-queries/<area>.txt` holds what players type and the feature that must be in the
first three results. Add a line with every new feature.

## 3. Fine tuning waits behind "more"

A feature with more than 6 settings shows its switches and choices; numbers, colours and free text wait behind one
row ("12 more"). `Setting....main()` keeps one in sight, `.more()` tucks one away. At most 10 are in sight.

## 4. Quiet by default

What a feature may do before the player asked for anything:

1. **Banner in the middle, with or without a sound:** only when the player loses something within about 15 seconds by
   not reacting, or started the timer themselves. Rare drops belong to `everyday.chat_alerts` and the collection log.
2. **Ready, finished, full, low:** a small notice or line, at most a soft sound, once.
3. **Hypixel already says it in chat or on screen:** nothing more by default.
4. **Cards on by default** show what is happening now and leave when it stops. Session statistics (profit, rates,
   records, weights, histories) start hidden and are added in the HUD editor.
5. **Tooltips:** by default the few lines most players read. Rare detail waits for Shift or its switch.
6. **One voice:** two features never say the same thing.
7. **Too early is noise:** a feature about gear, a quest or an area the player has not reached stays silent.

Features stay on; their loud parts start off. What Marc picked in `decisions.md` is not changed here.
