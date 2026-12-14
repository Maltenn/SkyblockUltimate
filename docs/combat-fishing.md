# Milestone 3, part 1: slayer, sea creatures and command keys

Built 2026-12-14. Everything here is display only or one command per key press, as Hypixel allows
([hypixel-rules.md](research/hypixel-rules.md)). All chat and sidebar wording is **unverified**
(taken from the wiki and the reference mods' public pattern lists); a live `/sbu record` of a slayer
quest and a rare catch will confirm or correct it, and each pattern can be fixed from the data
repository without a mod update.

## For players

### Slayer (`features/combat`, feature `combat.slayer`)

- HUD widget **Slayer quest and tracker** (move it with `/sbu hud`): the boss and tier of the current
  quest, its progress (`1,234/2,400 Combat XP`, then `Slay the boss!`), bosses slain this session,
  bosses per hour and the average time from quest start to kill.
- A title and a warning sound when the boss spawns (setting `combat.slayer.spawn_alert`).
- Values for your own widgets and rules: `slayer.boss`, `slayer.progress`, `slayer.bosses_session`,
  `slayer.bosses_per_hour`, `slayer.average_seconds`. Triggers: `slayer.boss_spawned` (field `boss`)
  and `slayer.boss_slain` (fields `boss`, `seconds`). Kill counts are kept per profile (tracker
  `slayer`).

### Rare sea creatures (`features/fishing`, feature `fishing.sea_creatures`)

- A title and a bell when a rare sea creature is caught (also after "Double Hook!"): Water Hydra,
  Sea Emperor, Great White Shark, Phantom Fisher, Grim Reaper, Yeti, Reindrake, Thunder, Lord
  Jawbus, Plhlegblast, Ragnarok, Abyssal Miner, Fiery Scuttler. Settings
  `fishing.sea_creatures.title` and `fishing.sea_creatures.sound`.
- Value `fishing.rare_catches` (per profile) and trigger `fishing.rare_catch` (field `creature`), so
  a rule can do more, for example post a party message.

### Command keys (platform, `/sbu key`)

Ten keys, unbound at first, each sending one command per press.

1. `/sbu key set 1 warp garden` (the leading `/` is optional).
2. Bind "Command key 1" under Options, Controls, Skyblock Ultimate.
3. `/sbu key list` shows every key, its binding and its command; `/sbu key clear 1` empties it.

A key does nothing while a screen (chat, inventory) is open, and holding it does not repeat the
command. The commands are the settings `keybinds.key_1.command` to `keybinds.key_10.command` (an id part may not start with a digit).

## For developers

- Both modules use `api` only and are tested through `ReplayHarness` (`CombatTest`, `FishingTest`).
- The slayer quest is read from the sidebar: the line `Slayer Quest`, then `<Boss> <tier>`, then the
  progress line (brackets removed). The average time counts only kills whose quest start was seen.
- `CommandKeys` lives in `platform` because it sends the command through Minecraft
  (`player.connection.sendCommand`).

## Not done yet (milestone 3, part 2)

Fairy soul and other waypoints, own-boss highlight and boss HP need entity capture (`ENT`) and
world shapes (`WORLD`), which are not built yet. Slayer profit per hour and the RNG meter need the
slayer menus recorded first.
