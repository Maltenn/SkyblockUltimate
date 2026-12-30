# Names, words and quiet defaults

How a new player finds a setting, understands it, and is left in peace. Issue [#1118](https://github.com/Maltenn/SkyblockUltimate/issues/1118).
Checked by `SettingsWordsTest` (platform; also the mod's own `sbu.*` part), `SettingsSearchTest`, `SettingsPageTest` and
`SettingNeedsTest` (core).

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

### The same word for the same thing

American spelling in everything a player reads (color, armor, gray, favorite, canceled): that is how SkyBlock writes it.
Code comments and docs are free. A text pattern keeps the exact letters Hypixel sends.

| Say | For | Not |
| --- | --- | --- |
| card | a box on the HUD | widget, panel, overlay, box |
| panel | a box beside an open menu | card, sidebar |
| line | one line of a card, or one line in chat | row, entry |
| big message | the large words in the middle of the screen | title, banner, popup |
| small notice | the box at the top right | pop-up, toast, notification |
| chat message | our own line in chat | chat line, chat output |
| outline, light beam, name | the three ways to mark a thing in the world | glow, ESP, beacon, tag, label |
| guide line | the line on the ground that leads somewhere | trail, path, route line |
| marker | a mark at a place | waypoint, except the player's own `/sbu waypoint` |
| hide, show, mute | for things, things and sounds | disable, suppress, filter |
| profit, income | after costs, before costs | gain, earnings |
| Distance, blocks | how far away | range, reach, radius (keep radius for a circle) |
| teammate, party | in a run, the group | ally |

- **Units** come after a comma: `Warn at, seconds`. Never `(seconds)` or `in seconds`.
- **"0 is off"** belongs in the description, not the name.
- **A switch says what happens when it is on.** No "Don't", "No" or "Disable" in a name.
- **Two switches that nearly do the same** become one, or their names say the difference.

### Errors and answers in chat

One short line. What went wrong in the player's words, then what to do: `No waypoint called "gate". See /sbu waypoint list`.
Never a bare "Invalid" or "Unknown", an id, a class name, or a list of every possible use. A command without the words it
needs says one example that works. A command that did something says what: `Added gate`. Empty lists say how to fill them.

## 2. Search

`SettingsSearch` looks in names, then search words, ids, choices and descriptions, and lists the best match first.
Words that mean the same find each other (`settings.same_words` in `sbu_shared`). Endings do not matter. If nothing
fits, one word of three may be missing, then a typo is forgiven, then any one word is enough. Filler ("how do I turn
off") never counts. A word that few features have counts more, and so do words that stand together ("boss bar").
Matches far weaker than the best are left out, and more of them when many features fit ("waypoint").
`platform/src/test/resources/settings-queries/<area>.txt` holds what players type and the feature that must be in the
first three results. Add a line with every new feature.

## 3. Fine tuning waits behind "more"

A feature with more than 6 settings shows its switches and choices; numbers, colours and free text wait behind one
row ("12 more"). `Setting....main()` keeps one in sight, `.more()` tucks one away. At most 10 are in sight.

### Colors, and settings that need another one

- A color is `Setting.color(id, "AARRGGBB")`, never a text: the player picks a name or types one. Read the value with
  `ColorCode.of(value, SETTING)`, which gives the default for what is no color. An empty default means "it depends".
- A setting that counts for nothing while another one is off says so: `SOUND_VOLUME = ....onlyIf(SOUND)`,
  `.onlyIf(PRESET, "custom")`, `.onlyIfNot(MODE, "off")`. The other one is declared above it, or named by its id. The row is
  dimmed and says "Needs Play a sound". The feature is not changed by it, so mark only what the code really skips:
  a number that a rule, a value or a second switch still reads is not marked.
- `SettingsWordsTest` finds a color that is a text, a needed setting that is not there, a choice it does not have, and circles.

### "Show card"

`CardSwitches` (core) joins a feature's `hud` or `card` switch to its card in the HUD editor: the row says on only when
the card is really on the HUD, and turning it on brings a card that starts hidden. A feature without such a switch gets
the row by itself, so do not add a `hud` setting only to show or hide a card; use `hiddenByDefault()`.

Texts go through `Words.of(key)`. `I18n.get(key)` without values shows "Format error" for every text with a `%`.

## 4. Quiet by default

What a feature may do before the player asked for anything:

1. **Banner in the middle, with or without a sound:** only when the player loses something within about 15 seconds by
   not reacting, or started the timer themselves. Rare drops belong to `everyday.chat_alerts` and the collection log.
2. **Ready, finished, full, low:** a small notice or line, at most a soft sound, once. Small notices are off until the player
   turns them on (`appearance.notices.show`): `Alerts.notice` then writes one gray chat line, or nothing when chat has just said
   it. Do not add a chat line of your own beside a notice. `Alerts.line` follows the same switch. `Alerts.toast` always
   shows: only for the few moments a player waits for ([pop-ups](quiet-screen.md#pop-ups)).
3. **Hypixel already says it in chat or on screen:** nothing more by default.
4. **Cards on by default** show what is happening now and leave when it stops. Session statistics (profit, rates,
   records, weights, histories) start hidden and are added in the HUD editor.
5. **Tooltips:** by default the few lines most players read. Rare detail waits for Shift or its switch.
6. **One voice:** two features never say the same thing, and no two switches do the same job. How:
   - Before adding an alert, search the other modules for the same chat line, value or trigger. One event gets one
     message, in one place on the screen. A notice, a line and a chat message for the same news are three voices.
   - Who says it best speaks: the one that knows more, or that the player set up. It calls
     `OneVoice.tell(...)` (`api.feature`) when it really showed it. The other asks one tick later with
     `unlessTold(...)`, because the order in which two features see a line is not fixed. A card the player may have
     hidden only `promise`s, and tells once it is on screen. Triggers and values go on, for the player's own rules.
     News that reaches the two from different places (chat, tab list, inventory) comes seconds apart: wait a little
     longer and look further back with `told(news, within)`. Nothing can wait while a feature stops: then speak at once.
     Whatever the player asked for by name is said in any case. Check it in `OneVoiceTest` (`bench`).
   - A feature that stays silent because the player asked for it says so too, when another one would speak instead: the
     Garden tells `CONTEST_UNWANTED`, and the clock leaves that contest out. What it does not know, it does not silence.
   - A sound belongs to its words: both stand behind the same check.
   - A notice for something that was already waiting when the player logs in goes through `SessionCard.unlessCarried`, with a
     row in `WaitingRows` (everyday): after a real absence the card [Waiting for you](everyday.md#waiting-for-you-everydaywaiting)
     tells all of them at once.
   - Two settings for one thing become one. The old value goes to the one that stays in `SettingMoves` (`core.setting`),
     with a case in `SettingMovesTest`: what the player saved keeps its effect, and an old value without effect gets none.
     Packs and their backups hold old ids too, without the settings around them: decide in `SettingMoves.pack` and `backup` what the
     move does when those are missing (never turn a feature on by a guess), with a case in `PacksTest`.
   - Two limits that look alike (how many, how far) name each other in their descriptions.
7. **Too early is noise:** a feature about gear, a quest or an area the player has not reached stays silent.

Features stay on; their loud parts start off. What Marc picked in `decisions.md` is not changed here.

### One line at a time

There is one line above the action bar. A new line waits until the one on screen was there for 1.5 seconds, at most three
wait, and one that waited five seconds is dropped, or later if a long urgent line was in the way. The same words from the same feature with another number take the place of
the old ones. The narrator reads a line when it shows. `/sbu recent` also lists what was dropped. In chat, the mod's name in front
of a line says [who wrote it](everyday.md#who-wrote-this-line).

`Alerts.urgent` shows at once and keeps all of its time. A line it cuts off comes back after it. Use it only for:

1. a boss's move, or another thing to react to within seconds;
2. a countdown of seconds;
3. danger to the player;
4. the answer to a key or command the player just used.

News, drops, records, progress and "ready" are never urgent: they use `Alerts.line`. What the player turned on
by name uses `Alerts.asked`, which shows even while small notices are off.

### News that can wait

`InFight` (`api.skyblock`) is the one answer to "in a dungeon run, a Kuudra run or a slayer boss fight" (value `player.fight`).
A run ends with its score, not with the warp away. Do not keep a list of busy islands in a feature.

- News nobody can act on in a fight goes through `Alerts.hold(key, words, sound)`. In a fight it is kept and `hold` returns true;
  outside it returns false and the feature speaks as always. Three seconds after the fight one card tells all of it:
  "While you fought", three pieces at most and how many more there are. It makes one sound if a piece asked for one.
- Call `Alerts.settled(key)` when the news is over: collected, claimed, bid again, price gone, menu opened.
- The words must still be true half an hour later: no "in 40m". A feature with a running number waits itself with `InFight.now`.
- It is kept per profile and through warps, and while the connection is gone, not when the game closes. What must not be lost also stands on a card.
- Not held: a timer the player set, an auction the player leads that is ending, and everything about the fight itself.
- Hypixel's own line said it already: outside a fight stay silent, in a fight `hold` it.

## 5. Checking it

- `./gradlew :bench:firstHours` replays the live recordings (about 16 minutes on SkyBlock) as someone who just installed
  the mod, on the [preset Everything](settings-presets.md#0-what-is-built), and again on Balanced: which cards show and for how long, and
  everything that spoke up, then what each preset costs. `FirstHoursTest` keeps both at three cards, no banner and less than one alert a minute.
- `./gradlew :platform:runClientGameTest -PsbuFirst` (5 min) visits Hub, Gold Mine, Spider's Den, Dungeon Hub and
  Garden in all three looks on Everything with nothing changed, then searches the settings: pictures `first-*`, checks for card count,
  overlap, banners and clashing keys.
- What needs mobs, blocks or particles is in neither; `/sbu playtest` covers it live.

Measured 2026-12-23: 501 features (459 on by default), 3,411 settings. In the recordings a new player sees no card
about half the time, one card most of the rest, three for ten seconds.

After the quieter defaults of 2026-12-28 (#1577), the same recordings before and after: a card on screen for 355 seconds of
17 minutes, now 137; never more than two at once, before three; no banner, line or sound in either.
