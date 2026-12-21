# Marc's feedback on round 14 (2026-12-21)

Round 15 brief: "Another round of options first" and "Things are starting to look great". Mocks:
`mocks/r15.html` (`#tab`, `#sounds`, `#settings`, `#title`, `#pause`, `#dungeon`, `#together`).

| Screen | Answer | What we did |
| --- | --- | --- |
| Dungeon card | Ring; close, change a few things (no note said which); No panel backing 7 % | `#dungeon`: Ring first, 7 %; asked what is off |
| Title screen | Our blocks, "Hypixel", hub art; "skyblock ultimate part bigger and remove the island logo" | `#title`: the words alone, three sizes and three kinds of letters |
| Settings rows | Branch; worried about a feature with many options | `#settings`: a feature with 15 options, five ways; recommended: Groups that fold (up to five options show straight away) |
| Pause menu | Logo on the level card, More as an icon row; no island logo anywhere except icons (shortcut, taskbar) | `#pause`: the words on the level card |
| Tab list | Colour edges, 80 %; "still feels really messy", wants a more organized, clean way | `#tab`: started over from recorded tab lists, five layouts, three places |
| Boss bars | Name and value above, shortened words | Decided |
| Pop-ups | Icon card, top right | Decided |
| Sounds | Warm vibes for most, Soft glass Warning, his picks for Level up and Huge drop; big drops were dull; more difference between on and off, open and close | `#sounds`: four pairs each for switch and open/close, brighter options for the three big moments; the rest is decided |
| Offered designs | Badge is the default card, the rest is good | Decided; One line stays offered |
| Together | They match | `#together`: all picks, in the Garden, the Blood room and the F7 boss |

## The tab list, sorted

From three recorded sessions: Hypixel sends four columns of 20 rows. The first two are players, with the
heading repeated even when the second is empty. The other two mix the place (area, server, weather), your
profile, your pet, the widgets of this island, skills, stats, election and event, in an order that changes
per island. The new order is always the same:

1. **You and where you are:** area, server, weather; profile, level, bank; pet; gems.
2. **Here:** this island's own widgets (Garden: pests, visitors, contest, composter; Crimson Isle:
   reputation, faction quests, daily bosses, trophy fish).
3. **You:** skills with their progress, stats.
4. **Soon:** event, election (the leader only), interest, fire sale.
5. **Players:** small, sorted as Hypixel sorts them, the count once.

When built it reads the typed widgets we already have (`TabWidget`). A widget we do not know goes under
Here with Hypixel's own words, so nothing is lost.

## The sounds

Everything stays in C and G so sounds can overlap. Layers were moved to that key by measuring their
notes: shimmer +3 semitones, pad +3, stars and sparkle +1 against their pitch in round 14.
