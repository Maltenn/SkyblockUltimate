# Small screens, round 9 of the screen checks (#1703, 2026-12-31)

- All `in_play` scenes played in a 1366 x 768 window at GUI scale 3 (455 x 256 GUI pixels, what "Auto" picks on such a laptop). To repeat: replace
  1920 and 1080 in `platform/build/gametest-launch.args` and pass `-Dsbu.scale=3 -Dsbu.gametest.only=in_play`.
- Found and fixed: the first-drop banner stood over the "slain" card at the top right, and six lines of chat reached the crosshair. The chat is now at
  most as wide as the space left of the crosshair when it does not fit beside the hotbar; the player's own width slider still wins.
- The four recordings of 2026-12-14 replayed with the preset Everything: two cards and three lines in all. The recorded F5 run: "Blood done" stood
  through the whole boss fight, now it goes at the portal.
