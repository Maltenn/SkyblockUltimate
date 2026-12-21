# Marc's feedback on round 12 (2026-12-21)

Round 13 brief: "Another round of options first", plus a review of everything already decided, now
that the final look is coming together. Mocks to play with: `mocks/r13.html` (`#dungeon`, `#icons`,
`#sounds`, `#offered`, `#together`).

| Screen | Answer | What we did |
| --- | --- | --- |
| Scoreboard | Receipt for Vanilla, Lite and Overhaul. Pictures on, Bits and date shown, island colour, full numbers, Oxanium. "Offer all of them except 2 (Solid block). Include Cleaned Hypixel (1), because people like that OG stuff." | Decided. `#offered` shows Receipt first, then Cleaned Hypixel, Ledger, Place header, Tiles and the two mixes |
| Tooltips | Overhaul: your combo (1) with many diamond embers, more on rarer items, header 46 %, glow 14, width 182. Offer 4, 5 and 6 | Decided. `#offered`: Your combo, Burning frame, Aurora, Forge light |
| HUD cards | Ring for every look. Offer 3 One line, 4 Big number, 7 Tiles, 8 No panel, 9 Badge. Icons as accurate to Hypixel's pack as possible, better art where it has none, a new Garden icon | Decided. `#icons`: the game's and the pack's real art, each matched to what Hypixel's own menus show; Garden picture to pick |
| Sounds | Picks for nine moments; calmer, quick and short options near each pick, nothing loud like a gong or a bell; Huge drop may be longer. None for Open, Close, Coins and Level up meant "none of these", not "no sound" | `#sounds`: 71 sounds, his pick first then five calmer ones, new options for the four. All CC0, one loudness (-24 LUFS), sources in `mocks/snd13/SOURCES.md` |
| One dungeon card | Only what is needed at each moment: score and secrets always, Blood once it starts, Simon Says only while doing Simon Says, Livid only during Livid. Use the wiki | `#dungeon`: the card through ten moments of a run, below |
| Overall | Another round of options first, and a review of what is finalized | The review page has a keep-or-change question for each decided look, from today's game test screenshots |

## The dungeon card, moment by moment

Worked out from [docs/game/dungeons.md](../../game/dungeons.md) and the Fandom wiki. The header is
always the floor, the boss when there is one, and the run time.

| Moment | On the card |
| --- | --- |
| Waiting in the start room | No card: nothing to act on |
| Clearing | Score with rank, secrets left, chips for crypts (until 5) and puzzles (until all done); deaths only above 0, Mimic on F6 and up until killed |
| In a puzzle room | The same, plus that puzzle's answer; it leaves when solved |
| Blood door open | Blood: killed and the next spawn. Blood stays from now on |
| Blood done | "Blood done" chip; full chips leave |
| Boss room | Secrets and crypts can no longer change the score, so they leave. Score and Blood done stay |
| Livid (F5) | Which Livid is real, only during that fight |
| F7 phase 3 | The current section: terminals, levers, the device, the next tick |
| At a device (Simon Says, Arrow Align) | That device's solver, only while standing at it |
| Run done | Final score and splits until you leave |

Starred mobs leave the card. Every part keeps its own switch, so a switched-off part never shows.
Building it needs a change from "cards that take turns" (one whole card at a time) to one host card
with a "now" section that parts join and leave; that comes once Marc confirms the moments.

## Icons

The mod currently draws a SkyBlock item as its base vanilla item plus skin and dye. Hypixel's server
pack picks its art through the item model component (`hypixel_skyblock:item/<folder>/<id>`), so the
plan is to set that component when the pack is loaded and fall back to today's look without it.
Card icons follow what Hypixel's menus show for the same thing (from our menu recording), and the
pack's own item where the menu uses a head.
