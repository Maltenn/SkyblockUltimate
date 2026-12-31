# What feature rounds 5 and 6 built, reviewed

Autopet rules, lost items, stat caps, the possessed wolf, the RNG meter choice, the tab Stay alive and the five advice corrections: read in code and
played on paper as a new player, on Ironman, in a co-op, after a warp and after a profile switch. Nothing here was seen on the live server.

## Fixed

Each one has a test that failed before the fix.

| Part | Who | What was wrong | Now |
| --- | --- | --- | --- |
| Lost items | everybody | An item put into the wardrobe, the Accessory Bag or a page closed fast, then a warp within three seconds: "last seen with you" | Which menus may have taken it is remembered over the warp, by profile |
| Lost items | everybody | Two such menus in a row: the item was taken to be in the second, and a full look at that one called it gone | Nobody knows which one took it, so neither look proves anything |
| Lost items | everybody | A menu opened and closed before the profile was known did not count, so what went into it was "last seen with you" | It counts |
| Lost items | sellers | Auction and NPC sale lines before the profile was known, seconds after each warp, were dropped: the item stayed "in the Auction House" | They wait for the profile |
| `/sbu damage` | everybody | A warp in farming armor emptied the armor last fought with. Came with the fix for armor worn before the profile is known | Armor counts only once it was seen |
| `/sbu damage` | several profiles | The pet named before the new profile's id was lost, so the page left pets out | Kept, as armor and weapon are |
| `/sbu damage` | new players | Without any armor the stats menu was never read: Stay alive asked for it for ever | Nothing worn is an answer |
| `/sbu damage` | several profiles | Stats, pets or essence perks read in the seconds after a switch were saved for the profile of before | Read once the new profile is known |
| `/sbu damage` | Rift | The stats menu opened in the Rift replaced the real Health and Strength | Not read there, as the stat caps already did |
| `/sbu damage` | everybody | One reforge for two pairs of pieces with different gains gave two rows with one id: the second showed the details of the first | Every row has its own |
| `/sbu damage` | everybody | The head lines of a view could come from before the last change | Worked out first |
| `/sbu damage` | everybody | An empty list said "Open your Pets menu once" although the menu was read and the pet was missing; the line above asked for something else | Both use the same words, short enough for the list |
| Stat caps | several profiles | After a profile switch the first other pet did not end the reading of the stats menu | It does |
| Autopet rules | everybody | "Not in your Pets" for up to 10 minutes about a pet bought, added and summoned since | A pet that is out is there |

## Checked and fine

| Part | What was looked at |
| --- | --- |
| Autopet rules | Rules that are off, unread lines, unknown triggers, the page of one rule, a sorted menu read half, one pet for everything, no profile yet |
| Lost items | Two of one name, a trade called off, a donation called off, an auction taken back, the Rift, a dungeon, another inventory, ten later sales |
| Stat caps | At, below and over the cap, a loss from above it, several of one step, an old reading, other gear, a Terminator |
| Possessed wolf | Clues at a wolf out of sight, a wolf behind a tree, the boss's tag gone for a moment, server and profile changes |
| RNG meter choice | A goal below the XP of one boss, a full meter, a drop of a higher tier, no prices, Ironman, a chosen drop outside the best five. Drops the page does not offer for choosing are not ranked |
| Tier estimate | Slayer level unknown, Tier V locked, Magic Find unread, too few prices, a price from one absurd listing (the usual price is taken) |
| Stay alive | Health unknown, steps that cost damage, purse, one reforge a piece, a pet that gives percent |
| Forge advice | A job seen finished first, one that ends while away, saves of the old form, a profile switch, NPC prices |
| Crops never farmed | No fortune read, no pace, one odd run, a pace from another tool |
| Minions | No chest looked into, chests that differ, a chest without a price, upgrades chosen by the player, an unknown profile |
| Slayer needs | Level unknown, too low and reached, drops of several bosses, the Rift boss |

## Left open

| What | Why |
| --- | --- |
| `/sbu minions` counts the chest your minions of a kind have as free, also when you would place one more | As documented: the page cannot tell an upgrade from one more minion. Whoever adds one has to add the price of a chest |
| Forge: a job a co-op partner took out while you were away counts as a wait until your next look | Nobody sees when it happened. The middle of 20 waits, at most a day each, hides single ones |
| Autopet: "did not swap" rests on the rules of your last look at the page | A rule changed since is only known after another look |
| Lost items: after two menus closed too fast, a real loss is never reported | In doubt the item is still there |
| Whether the sale line, auction icons and the exceptions of Autopet rules read as assumed | Needs the live server, steps are in the playtest |
