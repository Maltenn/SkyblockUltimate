# Small cards, round 6 of the screen checks (#1703, 2026-12-31)

- All `in_play` scenes looked at in the Lite look at GUI scale 4, with world marks. Nothing overlaps.
- The holiday edge (`SeasonEdge`) hung into the first row of every card: a card's text begins 3 pixels down and has an
  outline. Cards now get `CARD_ROWS` (2), only our scoreboard keeps the longer icicles. A new season must stay above `free`.
- `ToldInChat`: what another player wrote counts only for news made from that very line (a shared Inquisitor). Seconds
  later it no longer silences a notice.
- New scene `critters`: outlines only, no names of ours. Hideonleaf is dye `green` (13), not lime.
- Names on marks further than 32 blocks are small on purpose (Marc, 2026-12-29). Do not "fix" that.
- Round 7: scene `login` (10 hours away, forge, auction and Bazaar waiting): nothing for the first seconds, then the one card "Waiting for you",
  gone after its 20 seconds. Lists no longer end with "+1 more" (`Ui.shown`); a new list uses it.
