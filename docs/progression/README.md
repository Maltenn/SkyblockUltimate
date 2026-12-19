# Progression: preparation work

Guided progression (quests, achievements, mod level) is the top priority and **Lucas designs it**
(#51). These files are the groundwork the assistants prepared so Lucas can write quests and Marc
and Lucas can make the open decisions; they do not design the quest line.

| File | What |
| --- | --- |
| [quest-sheet.md](quest-sheet.md) | How to fill the quest sheet: columns, goal types, examples, and how a sheet becomes data (#78) |
| [quest-template.xlsx](quest-template.xlsx), [quest-template.csv](quest-template.csv) | The sheet itself with 26 example rows covering every goal type; the xlsx has drop-down lists |
| [quests.example.json](quests.example.json) | The example sheet converted to quest data |
| [skins.md](skins.md) | Where NPC, boss, mob and item pictures for quest menus come from; licence and rules (#78) |
| [provable-quests.md](provable-quests.md) | Which milestones the mod can confirm from the game, which only from install on, which never; options for progress made before install (#77) |

Tools: `tools/quests/` (`convert.mjs` sheet to data, `validate.mjs` checks data files,
`schema.mjs` writes the JSON Schema for the data repository, `make_sheet.py` rebuilds the xlsx;
tests: `node --test tools/quests/test/*.test.mjs`).

Decisions this follows (docs/decisions.md, 2026-12-14): flat XP, a level is about 10 quests (2.2);
everything per profile, cosmetics carry over (2.4); light checklist in the mod, full system in the
client (2.1); only confirmed progress counts for cosmetics (6.2); never our own Hypixel API key
(6.3).

Decided 2026-12-19 ([Meeting topics 2](../meeting-topics-2.md) 1.1 to 1.6): veterans get credit by
menu sync, credit by implication and redoing cheap quests (to be revisited before launch, so
switchers do not feel behind but nothing is given away); achievements give no XP, only titles and
badges; implied quests count toward cosmetics; quests on shared co-op stats complete from the co-op
total and say so in their text; leaderboards rank each player's best profile; no reward-track
seasons at launch.
