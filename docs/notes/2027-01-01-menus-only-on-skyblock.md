# Menus and items only on SkyBlock (#1800)

- Marc, 2027-01-01: inventory features wait until the player is in SkyBlock. On a server, outside SkyBlock, menus, the inventory, their
  tooltips and sounds and the held item's name are the game's ([design-language.md](../design/overhaul/design-language.md), end of 9.10).
- New code that touches an inventory or a menu: a feature gets a SkyBlock scope, everything else asks `SkyblockMenus.theirs(screen)` or
  `SkyblockMenus.elsewhere()`, never a check of its own.
- The cause in Ravengard: `ContainerStyle` stood back, then `MenuSkin` recolored the window as one of the game's and laid our slots and title over
  it. A screen has two ways into our look: change both.
