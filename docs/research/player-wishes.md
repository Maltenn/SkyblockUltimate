# What players wish a mod could do

Written 2026-12-30 for Marc ("find some mod features players mention wishing they had"). Three agents read 72 threads on the
Hypixel forums and searched the descriptions of 419 small SkyBlock mods on Modrinth. **Marc picked on 2026-12-30:** build all of
them except the old item look (2); there our modpack only has to work together with the mods that do it (#1685).

**How far to trust it.** Forum demand is small: most wishes come from one to three people. Reactions belong to a whole post, not to
one wish in it. Downloads show that a mod exists for a wish and is used, but modpacks and updates inflate them. Pages were read
through a summarising tool. "We do not have it" was checked with word searches in our docs, and for most rows also in the code.

## Wishes we do not cover, strongest first

| # | Wish | Evidence | Where we stand | Suggestion |
| --- | --- | --- | --- | --- |
| 1 | Find a party for anything: Diana, fishing, mining, the Rift | [Feb 2025](https://hypixel.net/threads/5848283/): 26 upvotes, 7 of 8 repliers for it. [Apr 2026](https://hypixel.net/threads/6083917/): 2 for, 1 against. About 4 more people in [2023](https://hypixel.net/threads/5372541/) | Server side built, not deployed; screen is #100, plan #56 | Build #100 for every activity, not dungeons first |
| 2 | The old item look back, without the texture pack Hypixel forces since July 2026 | Six mods only for this; the two largest have 134,000 ([Detexturify](https://modrinth.com/mod/detexturify)) and 129,000 downloads ([PackDisabler](https://modrinth.com/mod/packdisabler-for-hypixel-skyblock)). [Thread](https://hypixel.net/threads/6121130/), 4 agree | `/sbu look` changes one item at a time. Marc left out a different wish, keeping the pack between servers (`qol-resource-pack`) | Not ours to build (Marc): keep our modpack compatible with these mods |
| 3 | Two mods should not show the same thing twice, and it should be clear which mod draws what | About 5 people in [Dec 2024](https://hypixel.net/threads/5812361/); [Oct 2026](https://hypixel.net/threads/6166799/): one player had two visitor lists and could not tell whose the second was | Not built, worked out as number 16 in [feature-candidates.md](feature-candidates.md) | When SkyHanni or Skyblocker is installed, name the features that overlap and offer to turn ours off |
| 4 | Follow a quest or an island's chapters: pick one, see the step, get led there | Three authors, little visible agreement: [Jul 2025](https://hypixel.net/threads/5945909/), [Aug 2025](https://hypixel.net/threads/5979603/), [Jun 2026](https://hypixel.net/threads/6104567/) | Only the Rift Guide, faction quests and `/sbu guides` | Fits guided progression, so it is Lucas's to design |
| 5 | NPC text and items in your own language | Two mods, [5,300](https://modrinth.com/mod/hypixel-npc-and-items-translate) and [4,300](https://modrinth.com/mod/skyblock-translator) downloads | Built, off by default: `everyday.game_language` | Short, fixed phrases only: 274 of them reach 39% of the lines in our recorded menus. Sentences stay English, the reasons are in [languages.md](../languages.md) |
| 6 | Every dye: progress and odds in one place | [DyeAddons](https://modrinth.com/mod/dyeaddons), 21,800 downloads | `/sbu dyes` lists all of them | Built |
| 7 | A collector's list for exotic and Seymour armor colors | [Seymour Analyzer](https://modrinth.com/mod/seymouranalyzer), 26,600 downloads, and two tiny mods | `/sbu colors` lists what one has and what is missing (#1720) | Built |
| 8 | A saved kit per activity ("my fishing inventory") that says what is missing and where it lies | [Feb 2026](https://hypixel.net/threads/6057871/): 2 mildly for, 1 sceptical | `/sbu kit` saves one and says what is missing and where it lies | Built |
| 9 | Swap bait quickly | [Jul 2026](https://hypixel.net/threads/6123983/): 2 repliers back it. The 36 agrees are for a post with six wishes | We warn when bait runs low | One key for one click needs a look at the menu and at our [rules](hypixel-rules.md) |

## Small and cheap, one or two askers each

- Diana arrows: say the distance in words. Players read the arrow's color as the burrow type
  ([Jul 2026](https://hypixel.net/threads/6120112/); 4 agree with changing it for color-blind players).
- Say which mobs always give their shard: "Elusive" confuses people ([Aug 2026](https://hypixel.net/threads/6138393/)). Check the fact first.
- Pet levels past the maximum ([a mod for it](https://modrinth.com/mod/overflow-pet-levels)), Bestiary past the maximum
  ([Dec 2024](https://hypixel.net/threads/5812266/)). Skills have this already.
- A flash when an F7 terminal click was wasted ([2023](https://hypixel.net/threads/5372541/)). Show only: blocking clicks is out.
- "Enough damage" cue at a boss that skips a phase ([May 2025](https://hypixel.net/threads/5905808/)).
- Compare the item under the mouse with the one you wear ([a mod for it](https://modrinth.com/mod/item-compare)).
- A question before *buying* a BIN far above the market. We ask only when listing.
- Music by location, two people ([2022](https://hypixel.net/threads/4960572/), [2025](https://hypixel.net/threads/5905808/)). Needs music we may use.

## Players ask for it and we have it

Useful for the website and Lucas's videos: finding things in storage, slot locks, terminals readable for color-blind players, dailies
list, materials with the Forge, collection progress, sack amounts on screen, hidden repeated messages, a warning about lower tiers of
an accessory, one switch for everything (`/sbu pause`), no telemetry.
Skipping NPC dialogue is asked for by four authors; our small box is as close as a mod gets.

## What players dislike in mods

- **Everything on after installing.** About ten people in three 2026 threads ([Apr](https://hypixel.net/threads/6087468/),
  [May](https://hypixel.net/threads/6101551/), [Aug](https://hypixel.net/threads/6137327/)); NoFrills is praised for the opposite. Ours stays
  quiet, but new players start on a preset called **Everything**, a name that promises what they complain about.
- **Hidden reporting of the mod list** (Firmament), and **RAM and FPS**.
- **A mod sold as made by AI** got [31 dislikes](https://hypixel.net/threads/6070136/) in March 2026.

## Asked for and against the rules

Automatic kicks, blacklists, looking up other players' secrets through the API, automatic bait swaps, blocked terminal clicks.
Macro and ESP wishes turn up in most "give me ideas" threads and were left out.

## Not read

Reddit, the mods' Discords, YouTube and CurseForge comments, and GitHub issues could not be opened from here; the mods collect many
requests there. No useful evidence was found for Slayer, Kuudra, mining, auctions, pets, events and FPS before the hourly page limit.
What the second pass read and what is left: [feature-candidates.md](feature-candidates.md), "Not checked".
