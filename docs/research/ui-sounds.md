# Research: what makes UI sounds smooth and pleasant

**2027-01-01: the motion and key rules below are set aside for the next set of sounds; see [sounds/critic.md](sounds/critic.md).**

Written 2026-12-21 for the visual overhaul (#160). Marc: "a lot of them feel too cartoony where I just
want a really smooth and pleasant experience". Five research passes: console and system interfaces, calm
acclaimed games, loot and rewards, the science, and coherent free sound sets. Nobody listened to
anything: this is what designers and studies say, plus measurements of our own files.

## What the sources say

- **Microsoft** ([Windows sound guide](https://learn.microsoft.com/en-us/windows/win32/uxguide/vis-sound), written for Windows 7):
  light, pure, glassy, airy tones with soft fades, 600 Hz to 2 kHz, under a second; frequent sounds a
  little softer; the set feels like variations on one theme; no recognisable instruments or melodies.
- **Apple** ([WWDC 2017](https://developer.apple.com/videos/play/wwdc2017/803/)): interface sounds sit far
  below notifications, never cut a tail, live with a sound for a week.
  [WWDC 2023](https://developer.apple.com/videos/play/wwdc2023/10271/): vary the pitch and level of
  frequent sounds slightly.
- **Nintendo Switch** ([CEDEC 2018 report](https://game.watch.impress.co.jp/docs/news/1139303.html)):
  confirm, on, off and back share a tempo, and sounds before and after a transition are related.
- **SEASON** ([interview](https://www.asoundeffect.com/season-game-audio)): sounds that neither distract
  nor attract, made from the score's own instruments and key; it avoids flashy reward sounds.
- **Monument Valley 2** ([interview](https://asoundeffect.com/behind-beautiful-sound-monument-valley-2-todd-baker/)):
  one soft instrument (a hang drum) tuned to each level.
- **Mini Metro** ([interview](https://designingsound.org/2016/02/18/the-programmed-music-of-mini-metro-interview-with-rich-vreeland-disasterpeace)):
  sine tones with many small variations.
- **Diablo III** ([article](https://www.killscreen.com/sounds-violence)): players tune gold sounds out
  after about an hour. **Minecraft** ([wiki](https://minecraft.wiki/w/Experience)) plays the XP orb at a
  tenth of full volume and limits how often the level sound plays.
- **A lab study of 129 sounds** ([paper](https://journals.publisso.de/de/journals/zaud/volume7/zaud000073)):
  high-frequency weight tracked annoyance best, so darken a sound before turning it down.

Not found: how the menu sounds of Zelda, Ori, Nier, Destiny 2, Persona, PS5 or Steam Deck are made, or
any study of "cartoony" against "premium". Sources disagree on instruments: Microsoft avoids
recognisable ones, Apple's calendar alert is a kalimba.

## Our rules

The numbers are our own starting points, informed by the sources. Level is against Notice.

| Role | Length | Attack | Motion | Level |
| --- | --- | --- | --- | --- |
| Click, Switch | 0.1 to 0.2 s | 2 to 3 ms | none; up for on, down for off | -5, off -6 |
| Open, Close | 0.3 s | 10 to 15 ms | a gentle rise, the same back down | -5, -6 dB |
| Done | 0.5 s | 6 ms | two notes, up a fifth | -2 dB |
| Not possible | 0.2 s | 6 ms | low, flat or down a step | -3 dB |
| Rare mob | 0.8 s | 12 ms | up a fifth, then the top note again | +1 dB |
| Notice, Timer done | 0.7 to 1 s | 10 ms | two soft notes | 0 dB |
| Coins | 0.2 s | 3 ms | none | -5 dB |
| Level up, Rare drop | 1.4 s | 15 to 20 ms | a chord opening slowly | +1 dB |
| Huge drop | 3 s | 60 ms | a wide chord, more notes | +2 dB |
| Warning | 0.5 s | 8 ms | the same note twice | +1 dB |

- One material, one key and one small dark room for the whole set; low-pass around 2 to 5.5 kHz.
- Rarity is more notes, width and tail, not volume. A bigger reward replaces a smaller one.
- In the mod: vary Click slightly, limit how often Coins plays, play only the first of several at once.

**Reads as cartoony** (mostly our inference): pitch slides, music box and toy bells, fast arpeggios,
glitter above 5 kHz, retro waves, literal "ka-ching", hard dry attacks, every sound from another pack.

## The sets in round 14

`mocks/r14.html#sounds`: Soft glass, Warm vibes, Muted keys, Quiet piano, Soft wood, and Marc's round 13
picks softened the same way. Sources, all CC0:
[snd14/SOURCES.md](../design/overhaul/mocks/snd14/SOURCES.md). Measured: every sound in the first five
sets has under 5 % of its energy above 5 kHz. Three of Marc's picks were lowered in pitch because most
of their energy sat high (Glass ring rang at about 7 kHz).
