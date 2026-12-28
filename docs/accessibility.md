# Accessibility

## For players

Search the settings (`/sbu settings accessibility`) for everything in one list.

| You want | Do this |
| --- | --- |
| Colors you can tell apart (also the last part of `/sbu tour`, shown on values, slots and marks in the world) | **Color-blind safe colors**: light blue is good, yellow is soon, orange red is bad, violet is information. One set works for red-green and blue-yellow color blindness. Marks that only their color told apart also get a word or a sign: in the world, on dungeon terminals and for special rooms on the dungeon map |
| No movement or flashing | **Reduce motion**. The damage flash of our health bar and the flash of the dungeon chest reveal also stop with Minecraft's own **Hide Lightning Flashes** |
| Easier text | **Font**: *game* is Minecraft's own. **Text edge** and **Card opacity** help over a bright world. Minecraft's **High Contrast** also makes our quiet text bright and our cards solid |
| Bigger text | Minecraft's **GUI Scale** enlarges everything. **Chat size** is for chat, **Menu and tooltip size** for menus. HUD cards: `/sbu hud`, Ctrl+A, then `+` |
| Messages read aloud | Minecraft's **Narrator**. It reads our big messages, notices and lines, and every control of our screens |
| No mouse | Tab and the arrow keys work in every screen of ours. In the HUD editor Page Up and Page Down pick a card, arrows move it, `+` and `-` size it, H hides it |

The first two also count while **Custom look and colors** is switched off, and are never part of a shared style.

## For whoever builds a feature

- **Color:** use a `Tone`, never a fixed color, for good, soon and bad. `SafeColors` knows the fixed shades features
  already use (and on item slots also the game's own green, red and gold) and swaps them centrally; a new fixed shade is
  not in its lists. A color that names a thing (a gem, a dragon, a rarity) stays, and needs a word beside it.
- **A mark in the world with the game's own colors:** keep the color and say what it means, once:
  `shapes.meaning(0x55FF55, Tone.SUCCESS)`. Nothing changes until the player turns the safe colors on, and a color the player
  picked stays. Only for a color that means good, soon or bad in that group.
- **Never color alone:** a card says it in words or a number too. For marks in the world that differ by color only, pass the
  words with `shapes.set(marks, words)`: they are drawn only with the safe colors on. Anything else (a sign on a slot, a map)
  reads `Comfort.safeColors(values)` and observes `Comfort.SAFE_COLORS`, so the switch counts at once. A test says both in one
  line: `SafeMarks.check(game, 0x55FF55, Tone.SUCCESS, "Ready")`.
- **Motion:** take time from the `AnimationClock`; with reduced motion every tween ends at once. A drawing hook without a
  clock asks `HudHost.calm()`, a feature asks `Comfort.noFlashes(values)`. A `Shape.Slide` already stands at its end then. Nothing flashes more than three times a second.
- **Sound:** a sound always comes with something to see, and what needs a reaction also has a sound or a chat line.
- **Narrator:** `title`, `notice`, `line` and `toast` are read out by `AlertCenter`; do nothing yourself.
- **Screens:** a page extends `PageScreen`, which reads out the page and the control with the keyboard. Give every
  control a label, and end the page's test with `WithoutMouse.check(root)`: it presses Tab through the page at
  640x360, 480x270 and 320x240 and fails on a control without a name, without a role, out of reach or off the screen.

## The colors

`SafeColorsTest` simulates protanopia, deuteranopia and tritanopia (Machado and others, 2009, full strength) and asks
for a CIEDE2000 difference of 15 between every two tones; the set reaches about 18.5. Our normal tones fall to 6
and the game's own to 4. `ThemeContrastTest` runs the whole contrast table again with the safe colors, with high
contrast and with both. Violet and the indigo accent look alike to some players: the accent only marks what is chosen.
