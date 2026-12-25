# Round 2, replay: chat, action bar, sidebar, tab list, name tags

All eleven feature modules were started in the test kit's `ReplayHarness` and fed Marc's six raw recordings
(2026-12-14 and four of 2026-12-17, never committed) and the four committed ones, once with every feature on
and every card shown, once with defaults. A throwaway test (not committed) wrote, per session, every fact beside
every card text and every alert, and matched all declared patterns against every distinct line.

## Counts

| | |
| --- | --- |
| Distinct lines replayed | chat 331, action bar 540, sidebar 749, tab 1,148, tab header and footer 21, name tags 1,329 |
| Chat lines matched by the dispatcher | 205 of 331; the other 126 read one by one |
| Text faults fixed | 5 (all with a scrubbed test) |
| Feature errors during replay | 0 |
| Unproven rows | 5 (`/work/unproven2/replay2.tsv`) |

## Fixes

| Key or file | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `effects.footer_god` (new), `effects.footer_hint` (new), `EffectPatterns.lines` | The footer says `You have a God Potion active! 4 days`. Nothing read it, and the line ended the section, so `Celestial Mason Jar I 7h` under it was skipped too. The card said **God Potion Off** for a player with four days left (the warning is on by default). | recordings 2026-12-14 and -17; SkyHanni TabListReader.kt (`12 Hours`) | Both lines are read; the potion's time is the least the words allow. |
| `world.fairy_souls`, `FairySouls.tab` | The tab line `Fairy Souls: 80/81` counts the island (Hub 80/81, Crimson Isle 29/29, The End 12/12, Spider's Den 19/19). It was taken for all of SkyBlock: the card said `Hub 0/81`, and the overall number fell from 112 to 29 after a warp. | same recordings | The line under `Area:` is the island's count when that area is the island; a list left from another island is skipped. `SkyblockValues.FAIRY_SOULS` says so. |
| `world.fairy_souls`, guide menu | The guide's items came in two parts a tick apart (10 islands, then 18). Only the first was read: eight islands stayed at 0. | recording 2026-12-14 | Read on every change of the menu. |
| `chat.combat.slayer_miniboss_spawned` | Live: `MINIBOSS! An Atoned Champion spawned!`, without `SLAYER` and with `An`. The pattern needed `SLAYER MINI`, so the alert for the own miniboss never came from chat (a body alone alerts only with "others" on). | recording 2026-12-17 | `(?:SLAYER )?` and `The|An?`; anchor `MINI`; label VERIFIED. |
| `sidebar.combat.slayer_progress` | The sidebar cuts the XP line: `(660/6.6k) Combat X` for Voidgloom II. Not read, so no kills left for the first minute of that quest. | recording 2026-12-17 | `Combat(?: XP?)?`. |

## Proven end to end (card or alert equals the raw text)

Coins (sidebar purse, +10,000 gift coins, quest cost), skill XP in all three action bar forms (`(81.18%)`,
`(313,199,245/0)`, SkyBlock XP), pet card and Autopet, every tab section seen (Area, Profile, Pet, Skills, Stats,
Election, Event, Fire Sales, Minions, Composter, Pests, Pest Traps, Visitors, Jacob's Contest, Faction and Daily
Quests, Trophy Fish, Mage Reputation), server and TPS card and server history, event timers (the SkyBlock date
equals the sidebar, the contest time equals the tab list), slayer: quest, kills left, boss health and time, profit,
RNG meter, level, fight time, Maddox phone, wrong-quest warning; Protector stage, Broodmother, the whole Arachne
fight with brood count and `Your Damage: 0 (Position #4)`; Zealot kills, mob health and mob types from name tags,
Dominus stacks from the action bar, vitality and absorption, deployables (and silence for an orb 30 blocks away),
rare drops, sack changes with hover, pickup log, Bazaar orders, flips and limit, gifts, Sweep and wood rate, the
first sea creatures, chat channel, Booster Cookie and Bits, Garden card, minion helper, Magical Power.

## Not covered by any recording

Mining (commissions, Forge, powder, Glacite), dungeons, Kuudra and every Crimson fight, the Rift, farming itself
(the Garden was only visited), Diana, fishing beyond two catches, Galatea, a dragon fight, slayers other than
Revenant V and 15 seconds of Voidgloom II (no glyph, laser, Blaze, Tarantula, Sven, Vampire), party and trade
chat, auctions, events other than the advent calendar.

## Lines nothing reads (no fault, a feature could)

`SLAYER BOSS! The Atoned Horror spawned!` (the sidebar says it 23 ticks earlier), `✆ RING...` and
`» Slay 10,000 Combat XP worth of Zombies.` (SkyHanni's filter hides them; ours has no slayer category),
`ADVENT CALENDAR 2026 - Day 17 1st Gift Claimed!`, `HUB FISHING CHALLENGE! You caught your first Sea Archer!`,
`Paul now has 59.6% of votes with 132,420 votes!`, the `\uE067 <area>` segment of the action bar.

## For other teams (not text)

- **Menus that arrive in two parts:** in 67 of 1,197 recorded menus the first contents hold fewer items than
  the next, one tick later. `MenuChanged.contentsArrived()` is true only for the first. Read once on it:
  `HoppityCollection`, `Gifts`, `GardenShops`, `FarmWeight`, `Museum`, `MiningWeight` (and `Greenhouse` in part).
- `/effects` lists every God Potion effect as its own item (`Absorption VIII`, `Remaining: 100:11:57`): the card
  shows them as rows of their own and counts 35 effects.
- `everyday.bits` says "No Bits left to earn" on the first read of every session (a state that already held).
- A sack line `+1 item, -1 item` of the same item leaves a `+0` row for ten minutes.
- With a quest active and nobody fighting, the +5 coins of the purse count as slayer profit.
