# Cards that repeat the scoreboard, round 8 of the screen checks (#1703, 2026-12-31)

- New `in_play` scenes: `lava`, `festival` (Spooky), `workshop` (Jerry's Workshop during an attack), `safari`, `atoll`. A made-up scoreboard has at most
  15 lines, like Hypixel's: with 16 the red score numbers show.
- `SaidTwiceTest` in `bench` feeds the scoreboard examples of our patterns, island by island, with the preset Everything. It found five cards:
  Jerry's Workshop (wave, damage), Dojo (points, time, and seven rows "Not seen yet"), Dark Auction (the item), Magma Boss (all of it) and Trevor's zone
  while the player stands in it.
- `everyday.winter.defense_card` is off now, the Magma Boss card is hidden by default, the others say only what the scoreboard does not: the points
  to the next Dojo rank, what an item is usually sold for.
- The test cannot see what needs a position in the world (Kuudra, routes) or other features' chat. The `in_play` pictures are for that.
