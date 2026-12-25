# Every `/sbu` command (#1375)

Scope: the command tree in `platform`, `core/command`, and how feature commands are reached. The answers written inside `features/` are other lanes'.

## What was confusing

- `/sbu` alone and `/sbu waypoint add` gave Minecraft's red "Unknown or incomplete command"; there was no help at all.
- A feature that is off answered with its id (`Turn on social.discord in /sbu settings`) or, for `/sbu pv`, `tab`, `wiki`, `history` and `compass`, with nothing.
- `/sbu tracker reset <typo>` said "session reset" and did nothing. `/sbu highlight` could only replace the whole list.
- The same action had other words per command: `delete`, `forget`, `dismiss`, `off`, `copy`, `paste`, `export`.
- "Check for updates" had no name or description in the settings: `SettingsWordsTest` does not cover the "Mod" part.

## What changed

- **`/sbu` and `/sbu help`**: seven groups by what a player wants to do, developer tools last. Hover explains, a click fills in the command. `(off)` marks a command whose feature is switched off. `/sbu help <command, group or any word>` tells more.
- **One helpful line for everything typed**: nearest word, one example for a half typed command, the feature's real name when it is off, the place when it only works elsewhere, and a pause named as a pause. Clicking it fills in the fix.
- **One table** (`CommandTable`) feeds help, answers and tab completion. `CommandTableTest` compares it with the real tree, the words in `features/`, the feature ids and places, and runs the examples of the player lists.
- **Same verbs everywhere** (`add`, `remove`, `list`, `edit`, `clear`, `share`, `import`). They are turned into a feature's own words before it runs, so every old word still works.
- Tab completes every fixed word, plus the names of your widgets, rules, waypoints, highlights and counting trackers.

| Typed | Before | Now |
| --- | --- | --- |
| `/sbu waypont list` | No command /sbu waypont | No command /sbu waypont. Did you mean /sbu waypoint? |
| `/sbu key set` | Unknown or incomplete command | /sbu key set needs a key number and a command: /sbu key set 1 warp garden |
| `/sbu timer`, switched off | /sbu timer is not on here. See /sbu settings everyday.timers | My own timers is off. Turn it on in /sbu settings My own timers |
| `/sbu sound play x` | ping, level_up, bell and the whole grammar | No sound called "x". Try /sbu sound play bell, or pick one in /sbu sound |
| `/sbu key import x` | expected a key share starting with SBU-KEYS1: | This is no keys code. Ask for one made with /sbu key share |

## Every command

The last column is what `/sbu <command> zzz` does. Empty lists say how to fill them. "Also" are usual verbs that reach the command's own.

| Group | Command | Needs | Alone | Can follow | Nonsense |
| --- | --- | --- | --- | --- | --- |
| Looks | `settings` | - | Open the settings | `<words>` | taken as <words> |
| Looks | `hud` | - | Open the HUD editor | `held` | *No /sbu hud zzz. See /sbu help hud* |
| Looks | `tour` | - | Open the setup tour | - | *Type only /sbu tour* |
| Looks | `style` | - | Open your styles | `<code>` | taken as <code> |
| Looks | `sound` | - | Open the sound picker | `find <words>`, `play <sound>`, `list` | *No /sbu sound zzz. See /sbu help sound* |
| Looks | `guiscale` | Menu and tooltip size | Show the sizes | `<size>`, `last <size>`, `last reset`, `tooltip <size>` | taken as <size> |
| Looks | `look` | Custom item looks, on SkyBlock | the feature says what to type | `name <new name>`, `glint on`, `glint off`, `glint normal`, `model <item id>`, `dye <color>`, `trim <material> <pattern>`, `head <item id>`, `list`, `undo`, `reset`, `helmet <change>` (also `clear`) | the feature says what to type |
| Looks | `tab` | Player list cards, on SkyBlock | List the parts and their lines | `lines <part> <line numbers>` | *No /sbu tab zzz. See /sbu help tab* |
| Looks | `perf` | Hide players and clutter, on SkyBlock | Show the preset | `off`, `light`, `strong`, `custom` | *No /sbu perf zzz. See /sbu help perf* |
| Search | `area` | Area guide, on SkyBlock | Pick from a list | `<place>`, `near`, `off`, `forget <place>` (also `clear`, `list`) | taken as <place> |
| Search | `line` | Guide line, on SkyBlock | Where it leads now | `<x> <y> <z>`, `<waypoint>`, `clipboard`, `off` (also `clear`) | taken as <x> <y> <z> |
| Search | `waypoint` | - | List this island's | `list`, `edit`, `add <name>`, `remove <name>`, `import`, `import confirm`, `import cancel`, `import sbu`, `share`, `export sbu`, `export sbu <route>`, `style`, `style <kind> <part> <value>`, `style <kind> reset` | *No /sbu waypoint zzz. See /sbu help waypoint* |
| Search | `route` | Ordered routes, on SkyBlock | Where you are on it | `use <route>`, `next`, `back`, `jump <stop number>`, `restart`, `auto`, `loop`, `reverse`, `optimize <route>`, `structure <route> <stops>` | the feature says what to type |
| Search | `find` | Island chests, on SkyBlock | the feature says what to type | `<item>`, `clear`, `forget all` | taken as <item> |
| Search | `storage` | Storage search, on SkyBlock | Open the storage screen | `<item>` | taken as <item> |
| Search | `recipe` | Recipe book, on SkyBlock | Open the recipe book | `<item>`, `uses:<item>`, `@forge <item>` | taken as <item> |
| Search | `wiki` | Wiki lookup, on SkyBlock | Of the held item | `<item>` | taken as <item> |
| Search | `history` | Price history, on SkyBlock | Of the held item | `<item>` | taken as <item> |
| Search | `highlight` | Mob highlight, on SkyBlock | Show the list | `list`, `add <mob>`, `remove <mob>`, `clear` | *No /sbu highlight zzz. See /sbu help highlight* |
| Search | `bestiary` | Bestiary, on SkyBlock | Show the list | `<mob>`, `off` (also `clear`, `list`) | taken as <mob> |
| Search | `hollows` | Crystal Hollows places, in the Crystal Hollows | List them | `add <place>`, `remove <place>`, `share`, `reset` (also `clear`, `list`) | *No /sbu hollows zzz. See /sbu help hollows* |
| Search | `veins` | Hollows gemstone veins, in the Crystal Hollows | How many you know | `share`, `remove`, `clear` (also `list`, `remove`, `share`) | the feature says what to type |
| Search | `room` | Secrets in this room, in a dungeon | This room and its marks | `edit`, `add`, `add <name>`, `warp`, `set <look>`, `remove`, `share`, `share all`, `import`, `import confirm`, `import cancel`, `pack`, `pack use <pack>`, `clear mine`, `clear learned`, `clear imported` (also `list`, `share`) | the feature says what to type |
| Search | `relics` | Spider's Den relics, in the Spider's Den | How many are left | `all`, `none` | the feature says what to type |
| Search | `paths` | Walked paths, on SkyBlock | How much is known here | `clear` (also `clear`) | the feature says what to type |
| Track | `log` | Collection log, on SkyBlock | Open the collection log | `<words>`, `add <item>`, `remove <item>`, `kc <source> <kills>` | taken as <words> |
| Track | `pv` | Profile viewer, on SkyBlock | Open the profile viewer | `list`, `<profile>` | taken as <profile> |
| Track | `timer` | My own timers, on Hypixel | Show them | `<time>`, `start <timer> <time>`, `pause`, `finish`, `reset` | taken as <time> |
| Track | `todo` | To-do list, on Hypixel | Show it | `list`, `edit`, `add <short name> <what to do>`, `done <task>`, `undo <task>`, `remove <task>`, `label <task> <what to do>`, `move <task> <position>`, `reset <task> <when>`, `count <task> <how often>`, `on <task> <trigger>`, `chat <task> <chat text>`, `off <task>`, `only <task> <island>`, `template`, `template <list>`, `share`, `import`, `clear` | *No /sbu todo zzz. See /sbu help todo* |
| Track | `profit` | My profit, on SkyBlock | the feature says what to type | `list`, `new <name>`, `add <tracker> <item>`, `drop <tracker> <item>`, `price <tracker> <item> <coins>`, `here <tracker>`, `anywhere <tracker>`, `reset <tracker>`, `remove <tracker>`, `share <tracker>`, `import` (also `clear`, `import`, `remove`, `share`) | the feature says what to type |
| Track | `tracker` | - | Show the trackers | `list`, `reset <tracker>` | *No /sbu tracker zzz. See /sbu help tracker* |
| Track | `diana` | Past Diana events, on SkyBlock | Open or close them | `<year>`, `profit`, `rate`, `burrow`, `creatures`, `share`, `close` (also `share`) | taken as <year> |
| Track | `crown` | Crown of Avarice (Diana), in the Hub | the feature says what to type | `reset session`, `reset event`, `reset profile` (also `clear`) | the feature says what to type |
| Track | `perk` | HotM costs, on SkyBlock | the feature says what to type | `<perk>`, `clear <powder>` (also `remove`) | taken as <perk> |
| Track | `compass` | Wishing Compass, in the Crystal Hollows | */sbu compass needs one more word: reset* | `reset` (also `clear`) | *No /sbu compass zzz. See /sbu help compass* |
| Lists | `key` | - | List them | `list`, `edit`, `set <key number> <command>`, `combo <key number> <keys>`, `when <key number> <condition>`, `remove <key number> <variant number>`, `move <key number> <from> <to>`, `test <key number>`, `clear <key number>`, `share`, `share <key numbers>`, `import`, `import confirm`, `import cancel` | *No /sbu key zzz. See /sbu help key* |
| Lists | `alias` | Short warp commands, on SkyBlock | List them | `list`, `edit`, `add <short word> <command>`, `remove <short word>`, `on <short word>`, `off <short word>`, `reset` (also `clear`) | *No /sbu alias zzz. See /sbu help alias* |
| Lists | `nav` | Menu shortcuts, on SkyBlock | List them | `list`, `edit`, `add <short name> <item id> <command>`, `remove <short name>`, `move <short name> <position>`, `label <short name> <text>`, `icon <short name> <item id>`, `confirm <short name> <on or off>`, `only <short name> <island>`, `hide <short name> <island>`, `share`, `import`, `reset` | *No /sbu nav zzz. See /sbu help nav* |
| Lists | `radial` | Shortcut wheel, on SkyBlock | List it | `list`, `edit`, `add <short name> <item id> <command>`, `remove <short name>`, `move <short name> <position>`, `label <short name> <text>`, `icon <short name> <item id>`, `only <short name> <island>`, `hide <short name> <island>`, `share`, `import`, `reset` | *No /sbu radial zzz. See /sbu help radial* |
| Lists | `tag` | Player tags, on SkyBlock | List them | `list`, `edit`, `add <player> <note>`, `remove <player>`, `clear` (also `add`, `clear`, `remove`) | taken as a player |
| Lists | `replace` | Text replacements, on SkyBlock | the feature says what to type | `edit`, `list`, `add <text> => <text>`, `remove <rule number>`, `on <rule number>`, `off <rule number>`, `where <rule number> <places>`, `test <text>` | the feature says what to type |
| Lists | `widget` | - | List them | `list`, `edit`, `add <text>`, `set <name> <text>`, `if <name> <condition>`, `remove <name>`, `share <name>`, `import`, `import <code>` | *No /sbu widget zzz. See /sbu help widget* |
| Lists | `rule` | - | List them | `list`, `edit`, `add <name> <rule>`, `remove <name>`, `on <name>`, `off <name>`, `share <name>`, `import`, `import <code>` | *No /sbu rule zzz. See /sbu help rule* |
| Play | `pause` | - | Pause, or go on | `<minutes>`, `off` | taken as <minutes> |
| Play | `zoom` | Camera zoom, on SkyBlock | Zoom, or stop | - | *Type only /sbu zoom* |
| Play | `mouselock` | Mouse lock, in the Garden | Lock, or unlock | - | *Type only /sbu mouselock* |
| Play | `protect` | - | Never drop, sell or salvage it, or allow it again | - | *Type only /sbu protect* |
| Play | `practice` | Terminal practice | Pick one | `order`, `panes`, `starts_with`, `color`, `same_color`, `melody`, `random`, `section`, `random <ping in ms>` | *No /sbu practice zzz. See /sbu help practice* |
| Play | `role` | Speedrun role, on SkyBlock | Show it | `<role>` (also `clear`) | taken as <role> |
| Trouble | `help` | - | Every command | `<command or group>` | taken as <command or group> |
| Trouble | `diagnostics` | - | What works and what does not | `copy`, `copy short`, `search <word>` | *No /sbu diagnostics zzz. See /sbu help diagnostics* |
| Trouble | `note` | - | Open the note box | `<text>` | taken as <text> |
| Trouble | `notes` | - | Say how many there are | - | *Type only /sbu notes* |
| Trouble | `update` | - | Check, with a link | - | *Type only /sbu update* |
| Trouble | `notices` | - | Show them | `clear` | *No /sbu notices zzz. See /sbu help notices* |
| Trouble | `privacy` | - | Show it | `agree`, `export`, `delete`, `delete confirm`, `leaderboard`, `leaderboard on`, `leaderboard off` | *No /sbu privacy zzz. See /sbu help privacy* |
| Trouble | `discord` | Discord status, on SkyBlock | Show the connection | `retry` | *No /sbu discord zzz. See /sbu help discord* |
| Trouble | `chat` | - | */sbu chat needs one more word: history* | `history`, `history clear` | *No /sbu chat zzz. See /sbu help chat* |
| Trouble | `terrain` | Far terrain, on SkyBlock | How much is saved | `clear` (also `clear`) | the feature says what to type |
| Developer | `status` | - | Print it | - | *Type only /sbu status* |
| Developer | `cost` | - | Measure for ten seconds | - | *Type only /sbu cost* |
| Developer | `values` | - | List them | `<word>` | taken as <word> |
| Developer | `record` | - | */sbu record needs one more word: start or stop* | `start`, `stop` | *No /sbu record zzz. See /sbu help record* |
| Developer | `guide` | - | Show or hide the card | `list`, `reset` | *No /sbu guide zzz. See /sbu help guide* |
| Developer | `playtest` | - | Show how far you are | `start`, `start full`, `start <area>`, `next`, `back`, `skip`, `mark`, `mark <note>`, `mic on`, `mic off`, `stop`, `reset` | *No /sbu playtest zzz. See /sbu help playtest* |

`/sbu profile` is `/sbu pv`. An add-on's commands show under "More" in the overview.

## Left as it is

- Feature commands answer wrong words themselves: checking them first by the table would replace the texts other lanes are writing now. `CommandHelp.check` can do it later in one place (`ModCommandRegistry.run`).
- `/sbu status`, `cost` and `playtest` keep their technical words: they are for us.
- `todo`, `nav`, `radial`, `alias` and `tag` can be edited while their feature is off; the answer then adds that it is off.

## Open

- Not seen in the game: the look of the overview, its hover texts and the click that fills the chat box. A line for `/sbu` in the client game test would settle it.
- `GuiScale.command` still says "Turn on items.gui_scale first"; a player no longer reaches it.
- The last page of the setup tour could name `/sbu` (for "every command") beside `/sbu settings`.
- `SettingsWordsTest` should also load the "Mod" part (pause, updates).

## Second reader

Every command text and answer was read again against the code. Fixed, with tests:

- A verb is only translated when it is one: `/sbu line clear water` and `/sbu area list of gods` are names, not "off" and "near".
- `/sbu tag remove Bob the builder` wrote the tag "the builder off"; it now removes Bob's tag.
- A mistyped verb (`/sbu highlight remov wolf`, `clear wolf`) replaced the whole list; it now asks and changes nothing.
- `/sbu nav reset farm` and `/sbu radial reset farm` reset everything; they now say how to take one away.
- Capital letters work in `alias`, `todo`, `nav` and `radial`. `/sbu help timer start` shows `timer`. `/sbu compass clear` works.
- "a what to do" and "an on or off" read as sentences now. `crown`, `veins`, `paths` and `terrain` say the same words as the help.
- `/sbu profit` named its old words (`delete`, `copy`, `paste`) and every use at once; it now points to the list and the help.
  Typing `remove` twice still deletes: the test proves it.
- Checked and left: every click only fills the chat box, so no command runs by one click. `todo clear`, `tag clear`,
  `alias reset` and `find forget all` run at once without asking: they need Marc's choice (ask first, as `veins clear` does?).
- Known limit: a player called Add, Remove or Clear is tagged with `/sbu tag add Remove <note>`.
