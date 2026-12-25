# SkyHanni and Odin since 2026-11-20

Every commit of [SkyHanni](https://github.com/hannibal002/SkyHanni) and [Odin](https://github.com/odtheking/Odin)
from 2026-11-20 to 2026-12-25 (no merges), and whether our mod shares the fault (#1496). Ideas and facts only: SkyHanni is LGPL-2.1.
Build, version and backend commits were judged by their title.

## SkyHanni

| Commit | What it was | Verdict |
| --- | --- | --- |
| bc00ee9 | Fix: Weird and Weirder Tuba cooldown tracking (#6784) | does not apply: Our cooldowns come from the lore, the mana line and the click, not from the Tuba's sound. |
| 95fdd3b | Backend + Fix: Skin Variants (#6800) | does not apply: We have no such skin or day check. |
| d7b54f3 | Improvement: General Improvements to party commands (#6797) | does not apply: We never answer party chat with a command. |
| 6b1e052 | Fix: Pets, Generally Speaking (#6789) | had it already: Hyphenated pet names and the level 200 cap. |
| f114d43 | Fix: Slayer Boss Ownership Detection (#6804) | **fixed here**: A boss keeps its owner when a read misses the owner line, and gets the line back when a player inside it stands closer. SkyHanni also takes a glowing boss as yours; we do not read glow. |
| 85ede0b | Fix: Cake Tracker Owned Cakes (#6776) | had it already: New Year Cakes list the missing years from the bags. |
| 3300a07 | Fix + Backend + Remove: A lot of stuff  (#6771) | does not apply: Their cleanup; the cases it fixes are not in ours. |
| c0f3a27 | Fix: Golemheart Lantern not showing in Deployable Display (#6772) | had it already: Golemheart Lantern. |
| 616c69d | Fix: Fishing Hook Display on quick recast (#6747) | had it already: The hook is compared as an entity, so a recast is a new hook. |
| d66e6f2 | Fix: ShinyFin Shard Catch (#6770) | **fixed here**: Hypixel writes "You caught an a Shinyfish Shard!": the treasure line now reads it as Shinyfish Shard. |
| 7bee350 | Fix: Punchcard Artifact detection (#6667) | had it already: Rift Punchcard Artifact. |
| aa3b821 | Fix + Improvement: Chest Value in storages (#6767) | had it already: Rift Storage and renamed backpacks. |
| 4a996c9 | Fix: IllegalAccessError in tracker and composter buttons (#6756) | does not apply: Their crash. |
| db8a3ae | Fix: /warp Tab Complete Not Respecting Config Option (#6768) | had it already: Warp completion has its own switch. |
| d2333cd | Backend: Pet Growth Hypixel API FIX (#6764) | had it already: Pet Growth; we do not use the API id. |
| 004df29 | Backend: Pet Growth SkyblockStat fix (#6761) | had it already: Same, see d2333cd. |
| ed6101e | Feature: Sven T5 (#6707) | had it already: Sven V fight, Alpha Chiefs and minibosses. Muting the Wolf Repellent sounds is possible as a preset; listed. |
| de67642 | Fix: ClipboardUtils (#6754) | does not apply: Their clipboard code. |
| e3873c4 | Remove: Custom Scoreboard (#6336) | does not apply: They removed their custom scoreboard. |
| 7d5b298 | Fix: Replace all namings of Copper to Brass (#6730) | had it already: Brass everywhere. |
| 5941d7f | Fix: NEU Repo changes breaking Stereo Harmony Display (#6740) | does not apply: We do not read those pest ids from NotEnoughUpdates. |
| 3c52472 | Fix: Chroma Skill Progress Bar (#6743) | does not apply: Their drawing bug. |
| 9c1fe20 | Fix: checkArachne using the wrong mob level (#6739) | had it already: Arachne levels. |
| a0e75ff | Fix: Maybe fix slayer ownership detection  (#6734) | **fixed here**: Same fault, see f114d43. |
| ba2f3b2 | Fix: /shchangelog, Changelog Viewer and Block Strength Guide (#6720) | does not apply: Their changelog viewer. |
| 87f1290 | Fix: Foraging Tracker profit with sack auto-compaction (#6703) | **fixed here**: Foraging had it. Ghosts, slayer (`all`) and dragon profit counted the raw items and what a sack compacted them into; now once. |
| 744b806 | Fix config loading for rarities saved under their alternate name | **fixed here**: Same alternate name, see d41a174. Our saved settings never held it. |
| 82df687 | Fix: Auction claim coins counted as mob kill coins (#6683) | **fixed here**: New `FoundCoins`: collected auctions, open menus and three seconds after a menu are sales. Used by Ghosts, slayer, pest and Diana profit, My profit and the pickup log. |
| c7329a5 | Fix: Colored Strings in Bazaar / Recipe Lookups (#6715) | **fixed here**: A section sign in a command disconnects the player: every command we send is now stripped of colour codes. |
| d41a174 | Backend: Divine item detection (#6657) | **fixed here**: Hypixel's item list says SUPREME for divine: `Rarity.parse` now knows it. |
| 030f3ea | Feature: Pig Pet Warning (#6701) | had it already: `world.shiny_pigs` warns without a Pig pet. |
| b7a8c99 | Improvement: Add "click to disable this feature" to Hoppity egg alert (#5912) | does not apply: Convenience in their chat alert. |
| 0480a58 | Fix: Stonks Auction Timer only updating when hovering the auction item (#6699) | had it already: Stonks bids are read from chat. |
| ee15226 | Improvement: Click to warp from the Stonks Auction One Minute Warning (#6700) | new feature, listed: We have the reminder. A key to warp from it would be a small addition. |
| a608a07 | Fix: Accessory Bag detection in new UI (#6705) | had it already: "(1/6) Accessory Bag" titles. |
| 338c021 | Fix: Misc Cleanup around nullable prices being pointlessly called (#6477) | does not apply: Their price cleanup. |
| f307082 | Fix: Catches sometimes not counting in fishing profit tracker when reeing in and re-casting in quick succession (#6624) | had it already: Fishing profit does not depend on the hook. |
| 7691804 | Fix: Stop un-randomizing Colour Particles when Fix Colored Particles is Enabled (#6553) | does not apply: Their own particle fix. |
| ab0660f | Fix: GhostTracker regex fix (#6695) | had it already: Ghost lines. |

Does not apply (build, version, refactor or their own configuration): 38124de (Improvement: IrisCompat on 26.3 (#6742)), 2f3c389 (Backend: name based destructuring in complete mode (#6811)), 5c3cc8e (version bump 9.10.0), 2540afe (Backend: Rename `Track` Commands to Record (#6802)), aae7180 (Backend + Fix: Rework Entity Transparency (#6713)), fdd254a (Backend: Vanilla Vertex Format Rendering (#6649)), b3a928a (Fix ComputerTimeOffset profile join handler not being registered), 7675446 (Group related changelog entries under one top-level entry), 071c16c (Backend: Dupe Primary Function (#6798)), 87519f7 (Backend: Remove `eventType` and `eventTypes` from `@HandleEvent` (#6750)), 598ce57 (Backend: Miscellaneous Cleanup (#6752)), bd9344a (version bump 9.9.0), 665381b (Backend: Dupe Detekt Rule (#6775)), 75306a4 (Backend: Add detekt rule for anonymous classes in inline functions (#6755)), 72aae04 (Backend: Disable Multi-Threaded Build (#6753)), 8a0153a (Fix build failure comment never showing the build log), f0eca83 (Backend: Unhook Regex-Gen from Minecraft Client (#6749)), 051dbff (Backend: 26.3 big clipboard (#6751)), 3858147 (Backend: Kotlin 2.5.0 (Core - 1/3) (#6722)), 00b611a (version bump 9.8.0), a382f87 (Move regex-publish environment to the publish-regexes job), baf38c9 (Backend: PAT Location (#6716)), 6acba9e (Backend: 2.5.0 Preventative Cleanup (#6733)), 6d6b2fc (Backend: Unused Code (#6723)), 9a97312 (Backend: Remove Custom Trust Store (#6744)), d0ddb60 (Backend: Remove unused import (#6735)), e933f6d (version bump 9.7.0), a855918 (Fix 26.2 shader include rewrite and GpuSampler mapping), ab40c45 (Feature: Support Minecraft 26.3 (#6562)), 3a167f1 (Remove: 26.1 (#6571)), 9c76e1b (Backend: Baseline Update (#6719)), d3aa64b (fix build), 94ed3d4 (Backend: Keybind Rework (#6538)), 7f58662 (Fix: Rare error when deleting old config backups or logs (#6717)), 9fc6696 (Backend: Fill Missing Props on Migration (#6672)), 49252ab (version bump 9.6.0), c5d9c3f (Harden repo path validation), 61fd78c (Migrate the Broodmother stage list to the Slain Message option), dc71dc9 (Backend: Dep Updates (#6702)), 0aa2bbb (Backend: remove unnecessary formattedtextcompat usage that is wasting performance (#6681)), ed00c21 (Improvement: Resets (§r) Over Gray (§7) in Config (#6690)), 7125ffd (Chore: Detekt Latest-Only (#6712)), 50a057d (Backend: Convert Entity Events to Typed Interface(s) (#6639)), 31f3f8b (Fix: Two  Spaces (#6698)).

## Odin

| Commit | What it was | Verdict |
| --- | --- | --- |
| 925f086 | Build cleanup | had it already: Its new room cores and beam pairs are in our data. |
| 653afaa | Fixed Beams solver still having duplicate colors Fixed missing ice fill room cores | had it already: Ice Fill cores and beam pairs; our beams use numbers. |
| 48e73e6 | thx hypixel (i forgot) | had it already: Quiz answer with 69 minions. |
| 70b8af0 | Random fixes (#177) | new feature, listed: Leap menu that only takes left clicks; no front view when changing the camera. |
| d394ebb | Readded missing P3 check in TerminalsStatus | had it already: Goldor tasks are bound to that phase. |
| 258a1ca | Fixed module setting loading and beam solutions changing | had it already: Beam pairs stay stable. Listed as new: closing a secret chest with any key. |
| 1dd7e98 | Puzzle solvers cleanup | does not apply: Cleanup. |
| 0ebcc08 | Normalized server tick handling | does not apply: Refactor. Listed as new: final click protection and a lost server ticks card. |
| 0d8c3a0 | Added hide hit tint to WitherDragons | new feature, listed: Hide the red hit tint on the M7 Wither Dragons. |
| 56629d5 | Fixed dragon health being rendered multiple times | does not apply: Their drawing bug. |

Does not apply (build, version, refactor or their own configuration): d23a3d6 (A couple wording fixes), 70b5032 (Bump version), c5b9880 (Refactor settings to use watch for state management and improve HUD element handling (i dont actually remember)), a1f22b1 (Refactor UI components and improve HUD settings for better clarity and functionality), d0c1345 (Color class cleanup), 1aa38c8 (Removed usage of unnecessary concurrent data structures), 439c429 (Instanced ClickGUI and coroutined IO).

## New features, not built

- Final click protection in F7 terminals and a card for server ticks lost (Odin 0ebcc08).
  **Left out:** the click half, because we block no vanilla clicks ([rules](../../research/hypixel-rules.md)). **Built (#1504):** the time lost to server lag stands on the run summary.
- Hide the red hit tint on the M7 Wither Dragons (Odin 0d8c3a0).
  **We have it:** `dungeons.m7_dragons.hide_tint`.
- Leap menu that only takes left clicks; skip the front view when changing the camera (Odin 70b8af0).
- Close a secret chest with any key (Odin 258a1ca).
  **Built (#1504):** `dungeons.chest_close`, off by default.
- A key that warps to the Stonks Auction from its last-minute reminder (SkyHanni ee15226).
  **Built (#1504):** on the Help key and as a chat button.
- A preset that mutes the Wolf Repellent sounds of Sven V (SkyHanni ed6101e).
  **Built (#1504):** `combat.packmaster.mute_repellent`.

## Not checked

Nothing here was seen on the live server. The three seconds after a menu are our own estimate of how late the sidebar shows a sale.
