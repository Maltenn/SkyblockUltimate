# Usability pass: fishing and foraging (#1375, 2026-12-24)

Read as a player who never saw the docs: all setting words, cards, notices, chat lines and world labels of both areas.
No setting or feature id changed, no default changed. The area tests and `SettingsWordsTest` pass; nothing was looked at in the game.

## What was confusing, and what it says now

| Where | Before | Now |
| --- | --- | --- |
| Nine alert switches | "Big message ..." although a small notice appears | "Small notice ..." or "Alerts as a small notice" |
| Bait settings | "Low bait count", "Bait change title" | "Warn at, baits left", "Tell me when the bait changes" |
| Ready check | "No bait", "No fishing armor" (reads like a wish) | "Warn when I have no bait", "Warn without fishing armor" |
| Names with "(0 = off)", "sec", "(%)" | "Recast warning before, sec (0 = off)" | "Remind me to cast before, seconds", 0 explained below |
| Valuable catch | looked like an alert, showed nothing | says it only starts own rules (`/sbu rule`) |
| Low bait notice | "Fish Bait 16" | "Fish Bait · 16 left" |
| Wrong bait notice | "Lava Bait · water" | "Lava Bait · not for water" |
| Barn alarm | "Barn timer reached 240s" | "Time to kill your creatures · 4:00" |
| Area card | "Vial ×1 · 1/860 · 412 since (0.5%)" | "Vial ×1 · 1 in 860 · none in 412 (listed 0.5%)" |
| Coins with missing prices | "~20k" or "?" | "20k+" or "no price", as in the shard cards |
| Golden Fish before a cast | "waited -", "Cast within -" | "Not started", "Cast into lava to start" |
| Forest Temple | "L1", "R2" | "Left ×1", "Right ×2" |
| Hive and quest marks | "?", "Charlie?" | "Not checked", "Charlie (should be here)" |
| Fusion, attributes, Hunting Box | "owned ?", "no market", "filter on", "Surplus" | says what to do; "Spare", as the settings do |
| Coupon shop | "9.9k each · x2 · slow" | "9.9k per coupon · can buy 2 · sells slowly" |
| Moonglade Beacon | "Colour differs · using control" | "The menu shows two colors. Using the button's." |

- **Bug:** the Lootshare card counted creatures and called them players ("2 of 3 players in range"). Fixed, with a test.
- **Not by color alone:** caught Trophy Fish and frog tiers have a check (B✓ S G✓ D), switched-off Forest perks say "off".
- **Signs explained:** the Forest perk panel says what T, ? and ~ mean when they appear.
- **Names:** Fishing panel is now **Fishing card**, Wood rates **Wood tracker**, Trophy spots **Trophy Fish spots**, Hide capsules
  **Hide thrown capsules**. The old names still find them.
- **Search:** 39 new questions and words for them.

## Left as it is

- The slots tinted for "keep" and "sell" in the Trophy Fish menu differ by color, and so do ready and spare shards when the
  number is switched off. The tooltip or hover card says which it is; letters would cover the item count.
- "PB" stays in saved contest results (storage format); players see "personal best".
- Three features speak about sea creatures: Rare catch alerts (your catch), Rare creature highlights (box, others' catches) and
  Sea creature collection (first catches). Their descriptions now say which is which. Merging them would move saved settings.
- Neither area has its own `/sbu` command, so there was nothing to check there.

## For Marc to choose

1. **Other players' rare catches** give a notice and a sound by default (`fishing.rare_highlight.others_title`, `others_sound`).
   Useful for lootshare, loud on a busy island. Should the sound start off?
2. **Trophy Fish** are tracked by the Fishing card and by the Trophy Fish feature. Should the small notice move to the second?

## Shared files, not changed here

- `sbu_shared`: `setting_word.title` says "Big message on screen", untrue wherever the code sends a small notice.
  `setting_word.range` and `radius` should read "Distance, blocks" and "Radius, blocks".
- `playtest.json`: one step quotes "(#n · dup)"; the line now says "(#n · duplicate)".

## Second reader

- "Now · Best" on Fishing records is "Session · Best": the first number is this session, not the last cast.
- Starlyn contests said "-120 to your best"; now "120 below your best seen", because only results you read are known.
- Attributes: the hint says again that Advanced Mode has to be turned on.
- Barn timer: "Some are older than the timer".
- Catches per area: "none in 80" is "none in the last 80". The share hint says "Enter fills it in" like its neighbors.
- Checked and kept: "creatures in range" (the old "players" was wrong), "No Bazaar on this profile".
