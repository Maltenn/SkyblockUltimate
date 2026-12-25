# Sweep round 2, 13: what happens to a chat line

Lens: everything that hides, folds, shortens, rewrites, routes or copies a chat line, and the order it runs in.
Each test below failed on the old code and passes now.

| Fault | Fix | Test |
| --- | --- | --- |
| **High.** The chat tabs and the history read the line as we show it, not as the server sent it. A profile icon (on by default) or the chosen order of name and level made a guild, party or private line look like a server line: gone from its tab and from Chat. Private messages are not saved by default, but one with an icon was. | Marked and reordered lines are sorted by the server's words, also with a repeat mark and after a restart | `ChatStyleTest.aProfileIconLeavesTheLineInItsTab`, `ChatStyleTest.theChosenOrderOfNameAndLevelLeavesTheLineInItsTab`, `ChatHistoryStampTest.aMarkedLineIsSavedAndRestoredWithTheServersWords` |
| **Medium.** Players whose level emblem is a letter or an odd sign (α, Σ, ツ, ⸕ and more, listed by Skyblocker) counted as the server: gone from Chat and from their channel's tab | Any one sign behind a level or a channel is an emblem | `ChatClassifierTest.everyLevelEmblemIsPlayerChat`, `ChatSwallowTest` |
| **Medium.** Two sales or offers in the same words were merged into one line with ×2, and the first one's click was lost | Lines with different clicks are no repeat | `ChatStyleTest.twoSalesInTheSameWordsKeepBothClicks` |
| **Medium.** A shortened auction line kept the word CLICK, but it did nothing | Kept words keep their click | `ChatFilterHookTest.aShortenedLineKeepsWhatItsClickDid` |
| **Medium.** With `ads` on, the player's own message disappeared as if never sent. The tab fold for ads did the same. | Your own lines are never ads | `ChatFilterCountsTest.adsHideOtherPlayersOnly`, `ChatClassifierTest.ownMessageIsNeverAnAd` |
| **Medium.** `ads` also hid what an NPC, a boss or a talking crop said ("I sell talismans!") | They are no advertisers | `ChatFilterCountsTest.adsHideOtherPlayersOnly` |
| **Low.** Boss, mob, crop and statue lines counted as players and filled the Chat tab | They are server lines | `ChatClassifierTest.bossesAndTalkingCropsAreTheServer` |
| **Low.** Discord bridge lines in the `short` style left the Guild and Chat tabs | Replaced lines are sorted by the server's words too | `ChatStyleTest.aBridgedLineStaysGuildChat` |
| **Low.** With `blank_lines` on, Tree Gifts, reward blocks and the stash stayed in pieces: the fold never saw its separators, or missed the hidden rows | `blank_lines` is asked last (`ChatFilter.addLast`, experimental), and a fold accepts that blank and separator rows are missing | `ChatSwallowTest.laterFoldsStillSeeTheSeparators`, `ChatFilterHookTest.aBlockFoldsWithoutTheSeparatorsAnotherFilterHid`, `ChatFilterHookTest.theStashFoldsWithoutTheBlankLineAnotherFilterHid`, `ChatFilterTest.theLastFilterStaysLastWhoeverComesLater` |
| **Low.** Chat repeats took the closing edge of every block for a repeat of the opening edge and hid it. Tree Gifts then never folded. | Separators are never repeats | `RepeatWindowTest.aBlockKeepsItsClosingEdge` |

**Changed test.** `ChatCompactTest.hiddenSeparatorsDispatchedLate` used our own `blank_lines` as the filter that takes the border first.
That order no longer exists, so another filter takes it there now, with every assertion kept. The new outcome with `blank_lines` has its own test.

**Check that stays.** `ChatSwallowTest` (bench) turns every feature and every hiding switch on, and puts every chat line of the live
recordings and of our pattern examples through the real filters on six islands. Said by ten kinds of speakers, no line may be hidden,
replaced or put in the wrong channel. Invites, trades, warnings, rare drops and private messages may never be hidden.

## Read without a fault

- Hidden lines still reach features: the capture listener runs before the filter, and folds work on the display only.
- A warp ends every open fold. Bestiary gives its text back; the others never hide a row before the whole block is there.
- Reward, contest, rabbit, experiment, bestiary, stash, Double Hook, Tree Gift and Starlyn contest folds; sack lines; Arachne chatter;
  Venom, summons, daggers, trophy fish and frogs, Frozen Treasure, pest loot; the bridge; text replacements of the filter registry.

## Only live Hypixel can settle

- Private-use emblems: does a player with one still show in Chat and in Guild?
- `coins` on: click CLICK on a shortened auction line. The auction opens.
- `blank_lines` and Tree Gifts on: cut a tree on Galatea. One line appears.
- With Chat repeats on, two identical blocks within ten seconds lose their repeated rows, so the second one may stay in pieces. This is what the switch asks for.
