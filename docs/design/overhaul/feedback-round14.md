# Marc's feedback on round 13 (2026-12-21)

Round 14 brief: "Another round of options first". Mocks: `mocks/r14.html` (`#dungeon`, `#title`,
`#settings`, `#pause`, `#tab`, `#boss`, `#alerts`, `#sounds`, `#offered`, `#together`).

| Screen | Answer | What we did |
| --- | --- | --- |
| Dungeon card | Close. F7 tick timer on its own card. No panel: "a very light opacity box just to make it more readable", no backdrop behind Blood done and Crypts | `#dungeon`: light backing with a slider (24 %), plain text instead of chips, the tick timer beside it, and a One line version because that is the new card default |
| Icons | Right. Garden: Sunflower | Decided |
| Sounds | Closer, find more: "too cartoony", wants "smooth and pleasant"; five agents to research the best game UI sounds, research first and his picks second | [Research and rules](../../research/ui-sounds.md); `#sounds`: five whole sets plus his picks softened |
| Offered designs | "Get rid of 7 for the scoreboards"; One line is the default card | Header and tiles is gone; One line first, Ring still offered (`#offered`) |
| Together | They match | Shown again with One line (`#together`) |
| Title screen | Bring back the mockup with the instant join Hypixel button and use it | `#title`: that mockup with the island logo; soft or blocky buttons to compare. The town is our own art, a stand-in until the artist's |
| Settings | Clunky with raised rows before indented ones | `#settings`: four new row layouts next to today's; recommended: One block |
| Pause menu | What does More do? Add our logo | `#pause`: four places for the logo; More as an icon row, a clearer name, or as now |
| Tab list | More transparent, lines or something to help reading, group things | `#tab`: seven groups, five styles, an opacity slider |
| Boss bars (HUD) | Doesn't love the text | `#boss`: five new styles, with shortened words or Hypixel's own; recommended: One line |
| Pop-ups (his playtest) | "Inventory full", "Outbid" and "No Bits left" look "really ugly" | `#alerts`: five new shapes in three places; recommended: One line under the top |
| Rare mob sound (his playtest) | Not recognised | A Rare mob role in every set of `#sounds`; the pop-up names the mob |
| First setup | The card step should not be needed, only relevant cards show | Dropped; the setup is rebuilt in its own thread |
| Feature options, accent, potion effects, chat, HUD editor, chest buttons, bars, NPC dialogue, menu motion | Keep | Decided |

The tab list groups are a mock with sample data: which group a line belongs to has to follow Hypixel's
own widgets when it is built, and a line we do not know stays in a group of its own. Shortened boss bar
words need the usual proven text patterns (CLAUDE.md rule 14); anything unknown keeps Hypixel's words.
