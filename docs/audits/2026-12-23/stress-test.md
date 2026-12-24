# Stress test: long sessions, updates, other mods, unusual setups (2026-12-23)

Issue #1249. How to run each check again: [testing.md](../../testing.md#long-sessions-old-saves-and-unusual-setups).

## Long sessions: fine

16 hours of made-up play in one game with every feature on and 320 island changes: memory 27.5 to 30.1 MB, tick time
steady at 210 to 255 µs, all saved files together about 170 KB, no feature error. The game's log gets one line per
command we send, none per tick. `LongSessionTest` now watches this in every build.

## Updating: fine

- Saves played with alphas 2, 4, 7, 9, 11, 13 and 14 open without an error, and nothing is lost.
- The settings of all 13 alphas against main (3954 settings): four card switches are gone with the settings they became
  part of, and a few retired choices fall back to the default. No feature, card or tracker changed its name.
- 168 damaged save folders (empty, cut off, zeros, wrong types, with and without the backup): no crash, the backup is
  used, and an unreadable settings file is kept beside the new one. The game also starts with **every** file damaged at
  once, settings, HUD layout, styles, chat history and price caches included.

## Other mods

57 popular mods for 26.4 together and in smaller groups, and 18 SkyBlock mods (SBO, SkyOcean, SkyblockAddons, SkyCofl,
Athen, CaribouStonks and others): the game starts, and all our hooks apply. SkyHanni, Skyblocker, Odin and Feesh have no
26.4 build yet, so they are untested.

| Found | Now |
| --- | --- |
| JEI and REI drew their item list over our cards beside a menu and took the clicks | They get our cards' places and keep off (`MenuExtras.around`) |
| Reliable Recipe Viewer draws its list under our cards; clicks reach us, but its tooltip can lie over a card | Fixed on 2026-12-24 (`SbuRrvPlugin`). The first try had no effect because our side only answered when JEI or REI was installed |
| Stella 1.0.8 crashes the game on a click outside an open menu | Its own bug (`onClickedSlot` gets no slot), not ours |
| FancyMenu's welcome window takes every click until it is closed | Nothing to fix: it is a window in front, shown once |

## Unusual setups

| Found | Now |
| --- | --- |
| On a computer set to Arabic, some messages had Arabic digits | `Locale.ROOT` everywhere, and the build stops on new ones |
| Six-row menus in the smallest space (320 x 240, or with the button list on the left): the search box covered the title | It takes the end of the title's row |
| The title over the Social Interactions tabs was dimmed by the tabs, and long words there brought the game's own tab back | Fixed; long words are cut with "…" |
| Title screen in other languages: the word on the small Quit button did not fit | The button grows with its word |
| Key Binds title cut off at the left on narrow screens | Stays on the screen |
| `/sbu guide` left out the patterns that commands bring | They join the list |

Every screen in every look was drawn with every feature on at 640 x 480, and in German at 320 x 240 GUI pixels; the
Overhaul also in Japanese at 3440 x 1440. No feature failed and no card or button left the screen. In 320 x 240 the collection log's last tab is cut off, and Minecraft's
own Key Binds list is wider than the screen; both are left alone, since the game never picks that scale by itself.

The self-test (`-PsbuSelfTest`) had three outdated checks and failed on a slow computer; it passes again.
