# Marc's feedback on round 11 (2026-12-19)

Round 12 brief: "Another round of options first." "Built" is in the mod; "mocks" are to play with in
`mocks/r12.html` (`#scoreboard`, `#tooltips`, `#cards`, `#sounds`).

| Screen | Answer | What we did |
| --- | --- | --- |
| Scoreboard | Getting closer. Kept 1 Solid block, 5 Ledger, 10 Place header, 12 Tiles, 14 Cleaned Hypixel, 17 Receipt. "I think the cleaned default one should stay"; a couple of options people can choose between, then one per look | Mocks: those six cleaned up (one width, numbers on one edge, the task last) plus two mixes, with switches for pictures, lines and colour. Each can be picked for Vanilla, Lite or Overhaul |
| Tooltips | "I set the button settings to my favorite combo": Embers, header only, gem, roomy, glow, Oxanium, 46 %, width 182, opacity 100 % | Mocks: eight examples around that combo, with the number and shape of the embers, more embers on rarer items, and a quiet version for Lite |
| First launch setup | Wait until everything else is final | Nothing built. His choices are kept below |
| Sounds | "DEFINITELY need a rework. Lets not make the sound effects try and find some" | Mocks: 78 found sounds for 13 moments, in four sets. All CC0, sources in `mocks/snd12/SOURCES.md` |
| HUD editor | Good, but things that cannot be on screen together should be one widget that changes, and a part that is switched off never shows on it | Built: cards that take turns (`HudWidget.Builder.takesTurns`), see below |
| HUD cards | "The icon shouldn't show wheat next to a wheat icon"; a skill's icon is the one in the skills menu; keep playing with the look | Built: the icon rule in `CardLook`, and skill icons from our own recording of Your Skills. Mocks: ten card looks |
| Chest buttons, side list | Good | Kept |

## Cards that take turns

One place on the screen, one card at a time: the first with something to say. Each part keeps its own
switch, listed under the card it belongs to.

| Card | Parts, the first to show first |
| --- | --- |
| Dungeon score | Livid, Simon Says and Arrow Align, terminal times, the puzzle you are in, Blood room, starred mobs, then the score |
| Kuudra supplies | Build, Kuudra's health |
| Area bosses | Vanquisher, Arachne and the End Stone Protector, Crimson minibosses |
| Blood Effigies | Volt, Vermin |
| Mirrorverse | Dance Room |

Not joined, because they do show at the same time: F7 tick timers (they run during Simon Says),
teammates, splits, blessings, Kuudra danger, Rift Time, the Rift Guide, Zealots and Ghosts.

## Icons

A card never shows the same picture twice. When a picture leads its only row with one, it moves into the
icon block; a card whose rows already have pictures gets no block.

## His setup choices, for when the setup is built

Look Overhaul; Oxanium, outline plus shadow; chat panel 52 %, size 115 %, width 236, 6 lines; scoreboard
Ledger; cards icon block 71 %; carved bars with numbers; tooltips Fade, gem, best enchants; purple
blocks, short side list; ten blocks; sounds Full 51 %; motion Full; list at the side; a few cards.

## Waiting on Marc

A scoreboard, tooltip and card look for each of the three looks, and a sound for each moment.
