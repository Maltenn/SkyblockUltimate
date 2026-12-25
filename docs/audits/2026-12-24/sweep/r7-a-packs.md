# Round 7a: packs (`/sbu pack`)

Commits 80b906079 and 2fbd8aacd, read whole: `core/pack`, `PackFacts`, `PackPage`, `CodeText`, `ShareCode`, `RouteNames`, `PackScreen`, the command,
and what they lean on (`LayoutCodec`, `HudLayout`, `WaypointStore`, `SettingsStore`, `StyleCode`, `Styles`, `CustomContent` up to its file writing).

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `Packs.undo` | Waypoints set after the pack, on an island the pack touched, were deleted without a word. A widget made since lost its place | They stay |
| `Packs.undo`, `add` | When a part could not be put back, the only backup was deleted and the page said "Everything is as before the pack" | The page says so, the backup stays as `kept-before-*.json`, older packs can still be undone |
| `PackPolicy`, `Packs.plan` | A pack could turn off Dungeon salvage or its keep rules, and with it the guard on starred and high quality items. It could also turn off any other feature whose click guard the player has on | Left out, and said |
| `Packs.plan` (HUD) | Cards the friend never moved lost their "where the feature puts it" mark and were pinned to an old place | The mark travels |
| `PackFacts` (waypoints) | The preview listed all waypoints of the island, also the player's own unchanged ones, and did not name the ones it replaces or removes | New, replaced and removed ones, each by name |
| `PackFacts` (HUD) | Cards hidden only on some islands were not counted under **Hides** | Counted |
| `PackFacts` (own pack) | The text inside your widgets was not shown before you give it away; for rules it was | Shown |
| `PackPage` copy, save | A setup over 1 MB of text or 5,000 waypoints zips small and was copied, but no game accepts it | Refused, with the reason |
| `PackPage` paste | "You have all of this already" when in truth nothing was allowed or there was no room | "Nothing in this pack can be added here" |

## Checked, nothing to fix

- Size and depth: 1 MB pasted, 1 MB unpacked, deep nesting, damaged characters. Reading changes nothing.
- All 4,616 settings against `PackPolicy`: 4,208 travel. By their names none sends chat, runs a command, goes online, holds text, or acts once.
- Command keys, short commands, the wheel and text replacements never travel. Rules have no command action, and unknown fields are refused.
- Slow chat patterns are refused. Waypoint island names are bounded, so nothing becomes a path.
- The look code has a checksum and a fixed table and holds appearance settings only.

## Open

- **Undo last** puts card places back as they were before the pack, so cards moved since move back too.
- A waypoint kept from shared coordinates can have the sender's name, and it travels. The page shows every name before **Copy code**. A decision for Marc.
- A pack made by hand can add waypoints on a private island. The preview shows them.
- Not checked: dropping a file on the window and the screen itself in the real game.
