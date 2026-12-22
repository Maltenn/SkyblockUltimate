# Fifth pass: combat, dungeons and mining changes since `938269d1` (2026-12-22)

Reviewed: healing pools, ability areas, Atoms, Shurikens, Kuudra perks, mob health, Ragnarock and Trevor (combat); Spirit Bear
lamps, next run, room marks, chest reveal and chest profit (dungeons); Fossil Muncher and its row on the Mining card. By reading
the code and with tests. The game was not started.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `core` `TextEditState` (every text field) | When a saved text was longer than its field allows, Backspace, Delete or typing threw an exception. `SettingsScreen` does not catch it as far as we read, so it could crash the game (not tried in the game) | Such a text can be shortened as normal; it just cannot grow |
| `core` `SettingsPage` (text settings) | The field allowed 256 characters, but the default Shuriken name list (`combat.shuriken.names`) is already 321. No name could be added, and Backspace hit the error above | Text settings allow 4,096 characters |
| `MiningHud` | The Fossil Muncher's price counted as news, so each price change showed the Mining card again for 10 seconds with nothing to do | Price changes no longer wake the card; the price is still shown on it |

The first two are in `core`, outside this area. They are small and the Shuriken setting does not work without them. All three have
a test that fails without the fix.

## Checked, nothing to fix

- **Next run** never joins a dungeon by itself: it has no command, chat or click code, only a card, a line and triggers.
- **Chest reveal** is off by default, never blocks a click and ends within 5 seconds.
- **Kuudra perks** only tint slots and are off by default. The perk names match Odin's list.
- **Spirit Bear lamps:** all 56 lamp entries in Odin's F4 and M4 lists lie inside our ring.
- **Healing pools:** the particle checks agree with Skysoft's.
- **Fossil Muncher:** the riddles match Skyblocker's.
- **Room marks:** the limits (24 per room, 600 in all) hold every secret in the room list (399, at most 10 per room).
- **Next run's "entered" line** agrees with Odin's pattern, and its 30-second wait is the one Odin uses.
- Atoms, Shurikens, ability areas, mob health, Ragnarock, Trevor and chest profit: warps, profile switches and damaged saves.

## Needs a live check or a decision

- **Trevor:** changing server during the 20-second wait after a hunt loses the "ready" line. The label over Trevor stays. The
  wait is also not kept per profile.
- **Ragnarock:** the cooldown on the card is cleared by a warp. This is documented as intended.
- **Room marks:** adding a mark without a name on top of an existing one erases its name. "This room is full" is also shown when
  the whole book is full. Marks for a room that is no longer in the room list are dropped at the next save.
- **Fossil Muncher:** arriving on foot, the reminder waits for the next inventory change. A test expects this.
- **Text no reference proves yet:** the Fossil Muncher's "ate", "reward" and "full" lines, its fossil order and the reset at
  midnight US Eastern, and Ragnarock's strength and ability lines.

## Not covered

- Nothing was seen on the live server or on screen, so positions, colours and particle looks are unchecked.
- The rest of `core` was not reviewed, only the text field and the settings page around these fixes.
