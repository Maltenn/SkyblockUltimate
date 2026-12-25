# Sweep 01: combat, classes A to D

Read against a whole evening of play, other features and the reference mods. Each new test failed on the old code.

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. Bosses card: when Arachne left without a defeat, the card said Alive for the rest of the lobby, and the next summoning had no countdown and no alert. Her bored line could even count as a spawn. | The bored line, the next summoning or eleven minutes end it (`BossClock`, `AreaBosses`). | `BossClockTest.arachneWithoutADefeatLineEndsAtTheDespawnLimit`, `BossClockTest.aNewSummonReplacesAnArachneWhoLeftUnseen`, `AreaBossesTest.boredArachneLeavesTheCard` |
| Medium. Arachne: walking in mid-fight, her next taunt started a known clock, so a few seconds could be saved as the best time for good. | Without a summoning before it, such a line gives a lower bound only and saves no record (`Arachne`). | `ArachneTest.aTauntHeardMidFightSetsNoBestTime` |
| Medium. Blaze daggers: demons name no owner, so beside another player's Inferno Demonlord every shield change pinged, also without a quest or a dagger. | Unowned demons count only with your own Blaze quest, or with a dagger held now or in the last ten seconds (`BlazeDaggers`). | `BlazeDaggersTest.strangersDemonsStayQuietWithoutAQuestOrADagger`, `BlazeDaggersTest.aHelperKeepsTheCardThroughAShortItemSwap` |

False best times saved before this fix stay in the profile: nothing marks them as wrong.

## Read without a fault

Ability areas, Altar, armor stacks, Ashfang, atoms, Bestiary, Blaze fire, Bloodfiend, Kuudra boom and build, boss
highlight, Broodmother, Cells Alignment, cocoons, crate priority, Crimson minibosses, damage numbers and rate, danger floor,
deployables, Dojo, dragon fight, loot, profit and weight.

## Seen and left alone

- Crimson quests: what you carried is forgotten when the profile id arrives late. Only on a first join straight onto the Isle.
- Bestiary: its hint to add the tab widget can stay after a late profile id until the widget changes.
- Cocoons: another player's cocoon first seen halfway can shift the learned hatch time a little.

## Only live Hypixel can settle

| Question | Check |
| --- | --- |
| The wording of Arachne's bored line (`ArachnePatterns.BORED`, no reference) | Summon her, do not fight for ten minutes, and see whether both cards clear at that line. |
| Whether a demon's tag really names no owner | Stand beside another player's Blaze boss with no quest and no dagger: no card and no ping. |
| Dragon weight for places 1 to 3 (ours 300, 250, 200; SkyHanni 200, 175, 150) | After a dragon with a top three place, compare the loot with the weight on the card. |
