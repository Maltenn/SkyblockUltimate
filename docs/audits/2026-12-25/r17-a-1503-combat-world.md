# PR 1503, part a: combat, world, fishing

Read at `1e9d67e57` against `463a13389`: every change in `features/combat`, `features/world`, `features/fishing` and `EntityCapture`.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `RareBook`, `DianaRare` | Only a mob already decided as yours kept its owner through a cocoon. One still "maybe yours" (killed in its first second, or two of a kind close together) hatched as "not yours". `TimerBook` called the same mob "maybe yours" | It hatches as "maybe yours", also on the card while it is in the cocoon. Test: `RareBookTest`, fails without the fix |

## Checked, nothing to fix

- **Slayer cocoon:** chat line before or after the sidebar loses the quest; a boss that never returns (the clock ends after ten seconds); the next Auto-Slayer boss; failed and new quests; a warp meanwhile (starts fresh, no alert). `SlayerProfit` keeps its quest: the same boss shown again is no new one.
- **Death and burrows:** only a mob or unknown burrow within 4 blocks of where the mob was dug up goes. Start and treasure burrows stay. After two seconds real particles bring it back.
- **Chain end:** guesses are checked against found burrows (3 blocks) before steps are given out, so a found burrow gets its end back in the same pass. A cast's guess takes nothing from its own step.
- **Fishing profit:** CHARM!, catch and RARE DROP! lines do not match each other, so no shard counts twice. A shared shard takes back only what the inventory added in the last second, never what a chat line said. The full bottle in the inventory is no second gain.
- **`EntityCapture`:** a bobber whose owner is not loaded stays unknown, as before. Only one held by a mob is `npc`.

## Open

- **Empty bottle without a price:** the charged bottle then counts in full. Right if the empty one is worth nothing, too much if its price is only missing. Needs a look at real prices.
- **Death by something else:** any own death within five minutes of digging up a mob removes its burrow mark, also a fall into the void after the mob was killed. The chain already ended that way before this PR. The mark returns when the spade shows the burrow again.
- **Kills of a cocooned mob:** if the server reports a death when it goes into the cocoon, the card says "1 dug up · 2 killed". The docs count each death, so left as is. Needs a recording.
- All cocoon times (6.4, 10 and 16 seconds) come from other mods or are ours; nothing was seen live.

## Not read

The rest of `SpadeGuesser`, `SpadeGuess`, `DianaLoot`, `DianaBurrows` (drawing and widget), `Cocoons`, `SlayerRng` and `SlayerSpawn` beyond what the changes touch.
