# Hypixel's other games (Marc, 2026-12-31)

- Ravengard (server type `PROTOTYPE`) draws its whole HUD as text in a font of its resource pack. Our scoreboard, boss bars and red
  letters covered the screen there. Outside SkyBlock whatever `ServerArt` recognises is now the game's to draw
  ([how](../design/overhaul/design-language.md), end of 9.10).
- Anything new that restyles text of the server or a picture of the game's HUD asks `ServerArt` first; `StyledText.plain` loses the font.
- Our font has its own GUI shader (`OwnTextPipeline`): a server pack may replace `core/text`. Our boxes still use the game's `core/gui`,
  which that pack replaces too; they looked right there.
- Not seen live yet: Ravengard with this fix, and which picture its three boss bars have (the recording holds no boss bars).
