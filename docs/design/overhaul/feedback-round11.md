# Marc's feedback on round 10 (2026-12-19)

Round 11 brief: "Both. Build my picks and options for what needs it." "Built" is in the mod; "mocks"
are to play with in `mocks/r11.html` (`#tooltips`, `#scoreboard`, `#setup`).

| Screen | Answer | What we did |
| --- | --- | --- |
| Tooltips | Settings picked per look. The price at the top right and the icon block on all three; keep the colour band but play with it and the spacing; a cooler Overhaul; back towards walkthrough 7 | Built (`ItemCard`): icon block, name, price at the top right, the best enchants with the rest on Ctrl, Lite with a stepped band, Overhaul with a smooth band, gem divider and two stats per row, Vanilla in the game's own box. Mocks: 10 bands, what the band covers, 4 dividers, 3 spacings, 4 frames |
| First launch setup | Tweak: cards with icons; never a name above its message; never a chat that fades out to the right; outline plus shadow; size is chat size only; opacity fades the border too; more steps | Mocks: 13 steps (look, text, chat, scoreboard, cards, bars, tooltips, menus, SkyBlock level, sounds, motion, HUD editor, done). The scoreboard and card sizes belong to the HUD editor. The setup is not in the mod yet |
| Card opacity | It should change the border as well | Built: `Surfaces.edgeFade`; the slider runs 30 to 100 % |
| Card size | "The widgets have tons of blank space and should be scaled to what they are" | Built: `hud_min_width` 40, and only cards that are nearly as wide stretch to one edge (`CardFlow.width`) |
| HUD editor | List at the side by default, tabs as a choice; a few widgets on by default; no overlapping | Built: `Activities`, `hud_editor.activities`; every activity in view, one opens at a time, and its cards are there from any island (`FeatureManager.setEverywhere` while the editor is open); 64 more cards start off; a card dropped on one you placed moves beside it (`CardFlow.nearestFree`) |
| Scoreboard | "Back to the drawing board. Test out as many things as you can think of keeping gameplay in mind" | Mocks: 18 designs, most without glass, in the hub, the Garden, a slayer quest and a dungeon, from nothing to 10 billion, in three worlds. The mod keeps Frame until one is picked |
| Pause menu | Love it, the second look more | Kept |
| Chest buttons | Remove the named row; the side list needs fewer options | Built: the named row is gone; the side list holds 8 (`NavDefaults.SIDE`) |
| HUD card icons, settings, chat | Good | Kept; icons may be revised later |

## Standing rules from this round

- Chat: never the name above the message, never a panel that fades out from left to right. Neither
  is in the mod; keep it so.
- The setup never sets the size of the scoreboard or the cards: the presets line them up, the HUD
  editor changes them.

## Waiting on Marc

The scoreboard, the colour band per look, whether the setup is ready to build, whether Lite's cards
should start at the 45 % opacity he set in the mock, and whether the XP bar should match the health bars.
