# Usability: settings screen, search and words across areas (#1375)

Lane `settings`, 2026-12-24. Checked with unit tests only, not in the running game.
## What was confusing and what changed

**Finding what you changed.** Nothing listed it, and a feature could only be put back setting by setting.
- `changed` in the search (also "what have I changed"), or the **Changed** button beside the list of areas, lists it.
- Each changed feature carries the same `↺` as a setting: switch and settings go back in one step, with one Undo. It never
  touches free text (lists, learned spots). Pointing at a mark says what comes back: "Back to 30", "Put 3 changes back".
- Delete puts the focused setting back, so it works without a mouse.

**Numbers.** A click on a slider's number set it to the maximum. Now it lets you type the number. Numbers with a text field
kept the old value without a word when yours did not fit. Now the row shows "0 to 5,000" and, if needed, "Not set: type a number".

**Settings that are off.** An open feature that is off says "Off. Turn it on to change these settings".

**Moving cards.** Players look for it here: **HUD editor** has a button beside the list of areas and beside a search for it.

**Search.** Tried with questions in the words of SkyHanni, Skyblocker, NEU, Skytils, Odin and Patcher users.
- "display", "overlay", "solver", "tracker", "custom" and the like no longer hide a feature that lacks the word ("croesus overlay").
- "ping" no longer finds "shopping". Pairs such as comms, term and inq find each other.
- 187 new questions are in `settings-queries/players.txt`; 23 more wait there for the area words below.

**Words.** The area called "Waypoints" holds the Rift, Diana and Hoppity: now "World". Appearance lost its jargon: "Chat backing" is
"Panel behind chat", "Filler panes" is "Glass panes in menus", "Tab ads" is "Ads in the player list". Shared names: "Distance, blocks",
"Lines on the card". HUD editor: "Cards", not "Widgets". Rules: "Big message", "Small notice", "Chat message".

**Narrator.** It read "Pest alert on". It now says the kind of control, that it is disabled, the line under it and the keys.

## For the lead, after merging the areas

1. `docs/audits/2026-12-24/ux-settings-names.tsv` holds 386 exact changes (file, key, now, proposed). `python3
   docs/audits/2026-12-24/apply_names.py . docs/audits/2026-12-24/ux-settings-names.tsv` puts them in and prints each text its area
   changed since: compare those by hand.
2. Empty `platform/src/test/resources/settings-words-todo.txt` (230 keys that `namesFollowTheWordList` lets pass).
3. Take the `#` from the last block of `settings-queries/players.txt`.
   Tried in this order on this branch, then taken back: all nine tests of `SettingsWordsTest` pass, with all 210 questions found.

## Overlap between areas

| Features | Decision |
| --- | --- |
| Chat filter (Everyday) and the Hide switches of Chat (Appearance) | Both hide Sky Mall, ads and joins. Appearance only moves them to the System tab and now says so; it points to Chat filter |
| Hide repeated messages, Count repeated messages | One hides, one counts. Names and a pointer say so |
| Ability cooldowns, Slot cooldowns | Second one: "Cooldowns on item slots" |
| Active pet and level, Equipped pet | Second one: "Mark my pet in the menu" |
| Bits, Cookie and Bits | First one: "Bits left to earn" |
| Fishing clutter, Crowded fishing spots | Nearly the same switches. "Less clutter while fishing" and "Hide bobbers in crowds"; merging needs a decision |
| Mining, Garden and Fishing panel | They are cards on the HUD: "Mining card" and so on |
| Guide line | Also our word for every line on the ground: "My own guide line" |

## Open

- **Two warnings for one thing:** `everyday.extra_stats.air_alert` (3 seconds) and `fishing.air` (4 seconds) are both on by default.
- `performance.name_tag_distance` and `performance.distance.name_tags` have the same name in two features and do the same job.
- A setting cannot say that it needs another one: `Setting` has no such field. Descriptions have to do it.
- Not found because no feature does it: no hurt cam, soulflow, wardrobe keys.
- **For Marc:** merge the two fishing clutter features?
