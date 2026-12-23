# Eighth pass: combat and dungeons (2026-12-23)

Everything changed in `features/combat` and `features/dungeons` since `c64222d09`, and the settings texts of both
areas. Combat 1,102 and dungeons 1,107 tests pass, and so does the platform's `SettingsWordsTest`. Nothing was seen in the game.

## Fixed

| Severity | Where | Was | Now |
| --- | --- | --- | --- |
| Medium | `MinibossClock.next` | Alerts now cover "the one here, or the next one" by default. A miniboss announced and then left behind stayed "next" for good, so outside the boss areas every other reminder was lost | It counts as next for one minute |
| Low | `AreaBosses` | A Superior gave the "SUPERIOR DRAGON" title and a small "Dragon!" line at once; before, the title replaced the banner | Only the title. The line stays when that title or feature is off |
| Low | `dungeons.secrets.pb_alert` text | "Say when you beat your most secrets", but it only plays a sound | "Sound when ..." |
| Low | `dungeons.callouts.deaths` text | "a teammate dies", but your own death sounds too | "someone dies" |
| Low | `combat.kuudra_keys.keep` text | "Say when you have fewer keys than", but it only shows the card | "Show the card with fewer keys than" |
| Low | `combat.bestiary.rows` text | "Rows on the card", but it limits the list beside the menu | "Mobs in the list" |
| Low | `combat.cocoon.warn_names`, `combat.summons.valuable_*` texts | "Only these", as if the timers and the card were limited too | Say that only the message, sound or warning is |
| Low | `docs/customization.md`, `docs/combat-fishing.md` | Old default of `dungeons.map.room_done`, old Superior title behaviour | Corrected |

The two code fixes have tests in `QuietDefaultsTest` that fail without them. The texts have no test of their own.

## Checked, nothing to fix

- With every default, each changed feature still says or shows what it is for. No banner that became a line announces
  something lost within 15 seconds.
- `dragon_profit`, `kuudra_profit`, `ender_nodes` and `kuudra_records` start hidden, keep counting and firing rules, and
  "Show card" brings them back. No other card is placed under them; Sacrifice shares the place of `dragon_profit`.
- `slayer_wrong.arrival` stays off and its card row stays, as Marc asked.

## Needs a live check or a decision

- **One line at a time.** After a slayer kill the drop, RNG meter and level lines can come in the same second, and the last one
  replaces the others. Core has no queue for lines.
- **Low summon.** The warning is now a small line without a sound. A valued summon can die soon after it.
- **Endstone Protector.** The chat line with the place comes only if the place is known when it starts rising.
  Found later, it is only on the card.
- **Playtest texts** (not edited): the `arachne` step checks the recap, which is off by default now; the quick `kuudra` step covers the
  Kuudra history without saying that its card must be added in `/sbu hud`.

## Defaults near something Marc chose (not changed)

| Default | His words |
| --- | --- |
| Most combat and dungeon alerts lost their sound | "Every moment gets a sound", `docs/decisions.md:376` (the same line asks for calm, quick sounds) |
| News such as a Vanquisher from the party, slayer drops and levels is a line near the crosshair | News is a card at the top right, `docs/decisions.md:322-323` (marked there as our choice) |
| `dungeons.map.room_done` is `secrets` | Fits the open question in `docs/review-sheet.md:128`; the secret chime itself was not changed |
