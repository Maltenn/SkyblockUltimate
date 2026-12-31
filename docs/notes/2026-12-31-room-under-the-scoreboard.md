# Room under the scoreboard (round 12, #1703)

- Minecraft's "Auto" GUI scale leaves 480 x 270 GUI pixels at 1080p and 426 x 240 at 1440p and 4K. That is what most players
  who never touched the setting have: look at new cards there too (`-Dsbu.scale=4` at 1920 x 1080, 3 at 1280 x 720).
- In dungeons the cards under the scoreboard had no room there and went into the middle of the view. Now the scoreboard goes up
  for them (`Dock.foot`, `Dock.lifted`, drawn by `SidebarStyle.lift`), and on the smallest screens the cards may use the empty
  rows over the health bar. It comes back down after 4 seconds without need. A scoreboard the player moved never moves by itself.
- A card in the middle of the top steps aside for the scoreboard, never down over the crosshair (`Dock.aside`).
- A time on a mark says "in 60m": "60m" alone reads like a distance. No chat line after a Safari visit under a minute.
- Lite and Classic keep the game's own line of health, defense and mana over the bars, so those rows are not free there. When the
  cards do not fit over it, they and the card at the top middle go to the left side, over the chat (`HudRuntime.noRoomUnderBoard`).
- A new drop's door takes at most a quarter of the screen's height (`HudRuntime.onSmallScreen`), in whole window pixels so that it
  stays sharp. A size the player chose is kept. All scenes and 134 menus were looked at in this size, Lite and Classic included.
