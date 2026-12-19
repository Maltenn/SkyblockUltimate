# Marc's feedback on walkthrough 8 (2026-12-19)

Round 9 brief: more polish first. "Built" is in the mod; "mocks" are options to pick from in
`mocks/r9.html` (`#settings`, `#chest`, `#chat`, `#scoreboard`, `#cards`, `#tooltips`).

| Screen | Answer | What we did |
| --- | --- | --- |
| Menu motion | Slide, but between Snap and Slide; speed good | Built: parts slide 12 to 28 gp sideways and settle (`Motion.slide`) |
| SkyBlock level | Best: 1. His note: 2 is the default; 1, 3 and 7 are options in customization; 4's nameplate backs the name everywhere and in the pause menus | Built: `LevelPlate`, setting `appearance.style.level_display`. Read as: **2 Ten blocks is the default**, since the note says so in words |
| Level colours | Off; Marc and Lucas will send Hypixel's official hex codes | The game's own chat colours per 40 levels stand in until then (`LevelPlate.TIERS`) |
| Font | Oxanium | Built, everywhere we draw smooth text. The website and launcher still use Space Grotesk |
| Pause | No currency, no "Escape" on Back to game, Lite's font a little thicker | Built: neither was ever in the mod's pause menu, only in the mock. Lite now has our pause menu too (`appearance.surface.pause`), its labels half a gp heavier |
| Settings | Drop "27 of 27 on"; every option a block you can click; bigger switches; clearer on and off | Count removed. Mocks: 4 row styles, 4 colour pairs |
| Chest | Font ugly, buttons out of place | Mocks: 4 button layouts, 3 fonts |
| Chat | Tabs follow the chat's width; top at the crosshair; a transparency mode; trial: clear while playing, blue when open; align names and messages | Built: tabs, height, `appearance.chat.background` (`open` default, `always`, `clear`). Mocks: 5 alignments, 5 backings |
| Tour | Good | |
| Glass scoreboard | Clearer; try fonts, styles, animations; more compact than the normal one | Mocks: 5 styles, 3 fonts, 3 animations, beside the normal one |
| HUD editor | Good. Double click opens the widget in the sidebar; the eye hides but keeps it on; the lock means only while doing the task; percent typeable | Built |
| HUD cards | Labels clear; still bare and messy; maybe opacity | Mocks: 5 styles with an opacity slider |
| Tooltips | Rainbow enchants and info too much; the value list only needs names left and amounts right; keep trying | Built: calm gold enchants, the value list is names and amounts, the advice under it needs Ctrl. Mocks: 4 styles, 3 enchant lists |
| NPCs | Skins great; look more towards the player. More to come | Built: the resting turn is smaller (`PortraitIdle`) |

## Waiting on Marc and Lucas

The official level colour codes, the picks from the mocks, more NPC feedback, whether the XP bar
should match the health bars, and whether the style builder flow feels right.
