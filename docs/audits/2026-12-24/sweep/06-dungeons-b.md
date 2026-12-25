# Sweep 06-dungeons-b: dungeons, classes L to R

Read whole: every class of `features/dungeons` whose name starts with L to R, and the features that use them (Spirit Leap, starred
mobs, class milestone, dungeon map, RNG meter, speedrun roles, dungeon rooms, terminal practice, chest reveal, Dungeonbreaker, devices).

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Personal secrets: after a disconnect and rejoin your count started at zero again, and that low number went into last, average and best. A summary line read after rejoining a finished run saved it a second time | The count and "already saved" are kept for the run (`KeptRun`) | `RejoinTest.yourSecretsGoOn` |
| Spirit Leap: a Wither key stayed on a teammate's row when somebody else opened the door with it, while the door guide already said the key was gone | A door takes the opener's key, else one whose finder no line named, else the oldest. Any teammate can use any key ([dungeons.md](../../../game/dungeons.md)) | `SpiritLeapTest.aDoorTakesTheKeyOfWhoeverHasOne`, `aKeyWithoutANameIsUsedBeforeSomeoneElses` |
| Rare rewards: an announcement with your own name counted as a teammate's: "You: item" as a small line, not in your session, and doubled when your own line followed | Your name means it is yours. The second line of the pair is an echo | `RareRewardsTest.theAnnouncementOfYourOwnRewardIsYours` |
| Puzzle status: the first profile line of a server comes after the tab list and wiped the board until the tab list changed again | Only a real profile switch clears it | `PuzzleStatusTest.theFirstProfileLineKeepsTheBoard` |

Each test was seen failing on the old code.

## Read without a fault

Livid finder, M7 dragons and relics, map decoding and marks, milestones, RNG meter, next run, party finder, terminal boards and practice,
Quiz, puzzle naming, rare rooms, Dungeonbreaker recharge, role planner, room scan, room marks and their codes, reveal plan.

## Not changed

- The five second wait for the personal summary: a click on EXTRA STATS later than that does not correct a saved estimate. The docs
  describe the wait, so it stays.
- Party Finder learns your selected class only from the Catacombs Gate. A class changed inside a dungeon is not noticed until then.

## Only live Hypixel can settle

- Rare reward: does the announcement also reach the player who opened the chest, and before or after the personal line? Open a chest
  with a rare reward in a party: one notice, session count one higher.
- Keys: do the named and the unnamed pickup line come together? Let a teammate pick up a key, open the door yourself, then open the
  Spirit Leap menu: no Wither key on any row.
- Personal secrets: disconnect in the middle of a run and rejoin. Your count goes on where it was.
