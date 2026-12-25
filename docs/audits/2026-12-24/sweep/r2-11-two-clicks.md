# Sweep, second round, 11: clicks, keys and typed commands

Everything that reacts to a click, a key or a typed `/sbu` command, across the whole mod.

| Fault | Fix | Test |
| --- | --- | --- |
| **High.** Item protection checked only a shift-click on your own item in a shop, salvage menu or trade. The shop itself says "Click items in your inventory to sell them", so a plain click sold a protected item without a word. | A plain click is checked too | `MenuTypesTest.aPlainClickHandsAnItemOverToo` |
| **Medium.** A protected item in a locked slot, shift-clicked in a shop, asked twice for one click: once for moving it, then for selling it. | One click asks once, about the more costly of the two | `ItemGuardSlotsTest.oneClickAsksOnce` |
| **Medium.** Holding the slot lock key locked and unlocked the slot again with every keyboard repeat. | A held key counts once | `ItemKeysTest`, `HeldKeysTest` |
| **Medium.** The key for the next NPC dialogue page (Enter by default) skipped pages while held, also when it was still down from sending a chat line. The playtest keys repeated in the same way. | A held key counts once | `HeldKeysTest` |
| **Low.** With the pointer over an item, typing a letter in an anvil's name field could lock a slot or open a page, and the letter was lost. | Item and tooltip keys wait while a text field of the menu has the keyboard | `HeldKeysTest.everyMenuKeyWaitsWhileANameIsTyped` |
| **Medium.** `/sbu tracker`, `/sbu key set 1`, `/sbu diagnostics search` and every other unfinished command went to Hypixel, which answered "Unknown command". | They show their usage | `CommandTreeTest` |
| **Low.** `/sbu tag`, `highlight`, `protect`, `nav`, `todo` and others said "Tagged" or "Locked" while the feature that acts on it was off. | A second line says that it is off and where to turn it on | `CommandTreeTest` |
| **Low.** `/sbu tracker reset <typing mistake>` answered "session reset". | "No tracker called ..." | `TrackerStoreTest` |
| **Low.** `/sbu key share abc` and `/sbu nav move pets abc` answered with Java's own text (`For input string: "abc"`). | Plain words | `KeyShareTest`, `NavBookTest` |

Every test was seen failing on the old code. The click and key hooks themselves were not played: the tests cover the rules behind them.

## Checks that stay

- `HeldKeysTest` reads the platform sources: whoever counts key presses must tell a held key apart, and whoever listens
  for keys over a menu must leave a focused text field alone. Exceptions are listed there with a reason.
- `CommandTreeTest` walks the whole `/sbu` tree: no word may reach Hypixel.
- `TypedCommandsTest` (in `bench`) types 22 odd endings, such as huge, negative and non-Latin ones, behind every
  feature's own `/sbu` word on 11 islands with every feature on. It found no fault.

## Found, not fixed

- `/sbu record stop` without a recording says "Recording stopped, 0 facts written to null". Seen in the code only.
- The tooltip page keys still act while our own menu search has the keyboard, if a player binds them to letters.
  They are Page Up and Page Down by default.

## Read without a fault

Number keys, drop key, double-click and dropping outside the menu in the item guard, the use guard, the menu search,
sign and price suggestions, the Bazaar key, command keys and combinations, the camera, zoom, wheel and share keys,
the note key, and the waypoint, rule, widget, sound and record commands otherwise.

Not read for this lens: clicks inside our own screens (settings, HUD editor, tour, style builder), and each feature's
own menu buttons.

## Only live Hypixel can settle

- Lock a cheap item with `/sbu protect`, open an NPC shop and left-click it once: one warning, nothing sold. Click again
  within three seconds: sold, without a second warning.
- Drag a protected item over several slots of a salvage menu. The guard does not look at drags; does Hypixel take the item?
- Hold the slot lock key over a slot for two seconds: it locks once.
