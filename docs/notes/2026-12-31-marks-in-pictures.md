# Marks in the pictures (#1703, round 5)

- `context.takeScreenshot` never holds what we draw in the world. A picture meant to show boxes, beams or lines is
  taken with `SbuClientGameTest.frameShot`. `in_play` does so now, and checks for at most one beam at once.
- New scenes: `burrows`, `hives`, and `trees` (asked for by name, it takes over a minute until the profit line comes).
  The mayor in a scene is set with `elect`: the real one comes from the internet and changes what features do.
- Hypixel's own text is there already: a Vanquisher and a ready hive have an outline and no second name.
- One beam at a time leads: only the next burrow has one (`world.diana_burrows.beams_all` for all).
- A warning whose card is on screen gets no chat line as well (`GriffinCheck`, `ComposterCost`): ask `Hud.switchedOn`.
- A right click anywhere on a chat line copies it (`ChatCopy`), also between two letters. A game test that passes alone can fail
  after others: replay the sections before it in the same order.
