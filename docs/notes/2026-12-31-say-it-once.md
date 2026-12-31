# Say it once (#1703, PR 1705)

- No card with sample numbers (return `Element.EMPTY`, samples go in `.preview`), nothing the scoreboard, the name tag, the item's tooltip or chat just said, short rows:
  [quiet-screen.md](../quiet-screen.md#say-it-once-1703).
- The game test section `in_play` plays 21 activities and fails when one gets too full: give a new activity a scene there.
- A panel beside a menu lists the best few, and two never answer the same question. `-Dsbu.scene=menus` takes a picture of 110 menus and 12 tooltips.
- A running count (kills, session profit) is on the details key: it does not stay on screen after its activity.
- A state that a card shows until it is over gets a sound when it starts, not a line in chat as well.
