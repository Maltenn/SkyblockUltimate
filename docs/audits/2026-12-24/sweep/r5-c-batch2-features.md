# Sweep r5-c: features of batch 2

Range: main code under `features/` in `git diff 09a1a2874 d82bae694`.

| Fault | Fix | Test |
| --- | --- | --- |
| Shiny Pigs (medium): a pig begun in the seconds between a warp and the profile id was forgotten when the id came. The card, the countdown and the way to the orb went away, and the loot then counted a second orb, 5,000 coins too much. | The arriving id only loads the learned time. A lost id (profile switch), another server or island still clears. | `ShinyPigsTest.aPigFromBeforeTheProfileIdStays`, seen failing on the old code |

## Found, not fixed

Read in the code only, not shown by a test. All are small and rare.

- `items.BarnSpace`: a new rabbit in the seconds before the profile id is not counted, so the barn is one off until the
  Chocolate Factory is opened.
- `items.MinionLabels` (off by default): a minion opened before the profile id gets no label until it is opened again.
- `everyday.DeathCoins`: the Phoenix comes from the active pet panel. With that feature off, a Phoenix owner can get a
  warning that does not apply. docs/everyday.md names the same kind of dependency for the Cookie Buff, not for the pet.
- `everyday.ChatAlerts`: a dye line is offered to the helmet match before its owner is known. Another player's dye could
  be matched, only with an Archfiend Helmet.
- `fishing.FishingProfit`: the arriving profile id drops an open bait or compaction match, at most one of each.

## Read without a fault

- **everyday:** bank interest and book, coins lost on death, party invites and commands, command retry, Century guests and
  goal, chat words, mute list and sounds, filter patterns and memory, dyes, drop names and card, rabbit book and places,
  changes to the Hoppity collection and collection log.
- **fishing:** profit, costs, loot, compacting, catch names, area book, trackers, treasure and trophy changes, speed cap,
  quiet common catches, ready check.
- **items:** Taming cap, Supercraft loss, sack key, minion hoppers and storage, Kat plan, pet item fit and route, craft
  value, NPC shop pricing and trades, Chocolate Factory changes.
- **garden:** the Greenhouse files (a pasted code is bounded, refused as a whole, and none of its text is shown), pest profit.
- **combat:** boss rewards, catch ready, Kuudra mana and supply times, changes to Ghosts, Zealots, special mobs, slayer
  profit, summons and Blaze daggers.
- **mining, foraging, performance:** Scatha, Safari, Sweep stats, entity fire, frost overlay, held still, own name.
- **world:** pig runs and loot, lobby hunt, book and places, party loot, egg warps, Diana sources, area signs, and the
  changed lines of Hoppity eggs, Diana gear and loot, area guide and treasure patterns.

## Only live Hypixel can settle

- Shiny Pigs, next Year of the Pig: warp to the Hub, use an orb at once, and check that the card stays past the
  "Profile ID" chat line and that one orb is counted.

## Not read

`HoppityCollectionPatterns`, `ShinyPigCard`, `LobbyCard`, `SpeedPatterns`, `PetItemPatterns`, `RecipeBookDetails`,
`RecipeBookSearch`, `FrozenTreasure`, `Issue`. Partly read: `MinionHelper`, `RecipeBookModel`, `ChatFilters` (its middle).
No existing test code (except `ShinyPigsTest`), language or data files were reviewed.
