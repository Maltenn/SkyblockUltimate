# Text audit: everyday, first half

80 patterns and the 111 source files AliasBook to StreamerMasks.

| | |
| --- | --- |
| Checked | 80 |
| Confirmed as they were | 64 |
| Regex fixed | 3 |
| Relabelled | 13 (12 to VERIFIED, 1 to UNVERIFIED), 9 more source notes corrected |
| Not proven | 13 |
| Hidden reads | about 40 item ids, item names, areas and prefixes compared with the references or the recordings; no fault, none had to move |

## Fixed

| Key or file | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `chat.format.public`, `ChatParts` | It demanded `[level]` in front. All 43 public chat lines in our recordings (at least 14 of them certainly on the Hub) have none, so Chat format and Markdown did nothing for public chat there | recordings 2026-12-14 (`[VIP+] Player1: hello`, `Player1: hello`); SkyHanni `PlayerChatManager.kt` has the level optional | Level optional, also without a rank. Words such as `Wiki:`, `Server:` and `Bits:` are not a sender |
| `menu.magical_power.tuning_points` | The game writes `Your Tuning Points: 167`; ours began at `Tuning` | recording, Stats Tuning in Loadouts | `Your` optional |
| `sidebar.everyday.carnival_area` | The `⏣` never arrives: icons are stripped from the sidebar. The feature compares the parsed area, so nothing was dead | glyph table, `SkyblockValues.AREA` | Icon optional |

## Relabelled

- To VERIFIED (in our recordings): `menu.magical_power.total`, `.selected`, `.tuning_points` (in Loadouts only),
  `menu.profile.skill`, `.skill_counter`, `.skill_max`, `tab.profile.skill`, `.skill_max`, `tab.section.continuation`,
  `.header_count`, `.key_value`, `tab.weather.line`.
- To UNVERIFIED: `tab.section.group_dungeon_party`. `Dungeon Player 1` is a name inside Skyblocker's code, not server text. The
  game sends `Party (4)`, which already is its own section, so the group never appears.
- Eight Carnival sidebar lines name SkyHanni's `ScoreboardPattern.kt`. SkyHanni has removed that file, so they could not be
  checked again. They keep OBSERVED with that note.
- `tab.weather.none` named a recording we do not have; Feesh `WeatherTimer.kt` is the source.

## Not proven

Carnival sidebar lines (8), `carnival_game_complete`, `carnival_goals_complete`, `tab.great_spook.fear`, `tab.fire_sale.time`
(only hours were seen) and `group_dungeon_party`. In part: "Catch a Fish" as an end line (SkyHanni reads the other two games
only), a stock without `k`, and the lore of Maxwell's Stats Tuning button.

## For others

- `domain` `TabPatterns.KNOWN_WIDGET` also lists `Dungeon Player 1`.
- `WinterPatterns` and `SpookyPatterns` (everyday, second half) name the removed `ScoreboardPattern.kt` too.
- In plain text a system line of the form `Word: text` cannot be told from a player without a rank. Such a line can only take the
  name colour or Markdown marks.
