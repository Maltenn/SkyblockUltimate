# Easy to use: Garden and Performance (#1375)

Read as a player who has never seen our docs. Checked in code and unit tests, not in the running game.

## Changed

About 280 setting texts, about 100 card and message texts, and 48 new searches (25 Garden, 23 Performance).

| Was confusing | Before | Now |
| --- | --- | --- |
| Promised FPS that `performance.md` never measured | More FPS in crowds: hide other players... | Hides other players, name tags, damage numbers and items. Hidden things are still there. |
| A choice that is not on the screen | With the Custom preset. | Only with "My own numbers". |
| Rules packed into names | Players beyond (blocks, 0 off) | Players beyond, blocks / 0 is no limit. Always shown in Dungeons and Kuudra. |
| "Crowded islands" never explained | (nothing) | Hub, Dungeon Hub, Crimson Isle and Dwarven Mines |
| Five settings said big message but show the small box | Big message when it starts | Small notice when it starts |
| Settings that show nothing by themselves | Message every, weight | Report every, weight / Only for your own rules (/sbu rule) |
| Old game word | copper | Brass (copper still finds it) |
| Raw words from the code on cards | Hooks off, watched types, `busy`, `KNOWN`, `pest Fly` | Not working, kinds for helpers, Crowded island, Fly kills |
| Angle chip "Off" read as switched off | On / Close / Off | Angle right / Almost right / Wrong angle |
| Short forms | base, est., Coins/1k, /FF, excl. | without upgrades, estimated, Coins per 1,000, per Fortune, without |
| Unknown prices | ?, Unpriced, Missing price | No price |
| Metres and minutes were both "m" | 96 m | 96 blocks |
| Key message showed an id | Plot borders: current | Plot borders: the plot I am on |

- What a player gives up is now said for hidden players, mobs, drops, armor, fire, whip dust and far terrain.
  "Hide dying mobs" says it never applies in Dungeons, Kuudra or the Garden.
- Names tell similar features apart: Pest count and traps, Pest finder, Pest profit, Pests in Configure Plots;
  Visitor queue, Visitor costs and rewards, Labels above visitors, Visitor shopping list.
- No longer by color alone: too slow or too fast on the speed row, "many particles" on the Particles card,
  "Your target" at the right trap bait.
- Text settings now show an example, and a wrong line in "Own crops per weight" says how to write it.

## Left alone

- `Profit/h` and the `Insta / Order / NPC` strip on the Garden card: Marc's pick (decisions.md).
- `~` for "about": common, and its rows carry the reason where there is one.
- Saved values, setting ids and defaults: nothing changed. No default broke the quiet rules.
- Two places limit name tags and dropped items (Hide players and clutter, Hide far-away things). The strictest wins.
  Merging them would change what a saved setup does, so only the texts changed.

## For shared files (not edited)

- `setting_word`: "Rows on the card", "Distance in blocks" and "Radius in blocks" do not follow the unit rule
  ("Distance, blocks").
- `SbuCommands`: `/sbu perf` speaks of off, light, strong and custom, the screen of Off, Some, A lot and
  My own numbers. `/sbu mouselock` prints the id `garden.mouse_lock` instead of the name Mouse lock.
- Lists of islands need ids such as `crystal_hollows`. A picker or accepting plain names needs `api`.

## For Marc

- Merge the two places for name tag and item limits into one?
- Colors are typed as eight letters and digits. A color picker in the settings screen would replace eight explanations.

## Second reader (round two), Performance only

121 setting words and both cards read again against the code. Corrected:

- Particles: "The numbers below only count with My own numbers" was wrong for the distances and the "too many" limit.
- Bobbers: "While I fish" also waits for its number of bobbers. The FPS test takes minutes, not "a short while".
- Item frames always stay in Dungeons. HUD editor names equal the feature's.
- Fewer potion icons: "Potion effects can hide them all" could be read as a warning. It says which switch hides every icon.

Read and left: the card is titled "Crowded fishing spot" while the feature is "Hide bobbers in crowds"; the title has no room for it.
## Second reader

- Garden texts: no fault that needed a change. Distances say "blocks" here and "m" on the world, mining and fishing cards.
- `/sbu terrain` answers with `clear`, the word the help shows.
- Farming speed showed "?, aim for ?" before the first reading; it says "unknown".
