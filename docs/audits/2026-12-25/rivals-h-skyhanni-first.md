# SkyHanni June to November 2026: the first 45 without a verdict

[rivals-d](rivals-d-skyhanni-jun-nov.md) ends with 90 commits of [SkyHanni](https://github.com/hannibal002/SkyHanni) that were
opened but not compared with our code (#1501). These are the first 45 of that list. Each change was read and our
matching code opened. Ideas and facts only: SkyHanni is LGPL-2.1.

33 we had already, 10 do not apply, 2 are fixed here with tests that fail without the fix.

| Commit | Date | What it was | Verdict |
| --- | --- | --- | --- |
| 07716a43 | 2026-10-30 | Fix: /call Abiphone Contact Name Fallback (#6632) | had it already: `/call` completes the names that work, from a bundled list with the plain name where the list has no other (`Contacts`, `contacts.tsv`). |
| 8e205abb | 2026-10-19 | Fix: Dungeon detection not working after update (#6565) | had it already: Mort's line is read without colors (`SplitCues.START`). |
| 0b305e46 | 2026-10-19 | Fix: Tyashoi Alchemist Shop Giving Errors due to "???" not being an item (#6604) | had it already: a cost of `???` makes the trade unreadable, without an error (`ShopTrade`). |
| 629427e9 | 2026-09-12 | Fix: Zealot Highlight not working during Derpy (#6533) | had it already: Zealots are found by name, not by their base health (`ZealotMarks`). |
| e79c47ab | 2026-09-10 | Improvement + Fix: Support the Grand Bakery and fix currency plurals in NPC Trade Helper (#6524) | had it already: the Grand Bakery with "Click to bake!", the Kernels you own and the donation line (`ShopRead`, `GardenShops`). We show the unit as the heading, so there is no plural to get wrong. |
| c3330092 | 2026-09-07 | Fix: Sea Creature catch messages not using proper articles (#6507) | does not apply: we never put "a" or "an" before a sea creature (`CompactCatch`, `PartyCatches`). |
| b99a2a94 | 2026-09-07 | Fix: Pests widget blanking after plot change (#6491) | **fixed here**, a neighbor of the fault: ours did not go blank, but a plot with the same spray and time as the one before was only read when another line of the Pests widget changed. `Sprays` now reads the tab once more five seconds after the plot changed. |
| de8d111c | 2026-09-07 | Fix: Pets not resolving from display names (#6514) | had it already: a pet drop is priced by its plain name, over every rarity (`PestProfit`). The words "Pet" and the level are handled apart (`DropLine`). |
| 5cbc51b3 | 2026-09-03 | Fix: Correct distance calculation in BeachBallCatchHelper target selection (#6470) | does not apply: we follow only your own ball by its id and mark where it lands (`BeachBall`, `BeachBallFlight`), we do not choose between several. |
| a0abba44 | 2026-09-02 | Fix sell protection blocking items outside of seller inventories | had it already: a sale is only guarded in a menu whose own icon says it is an NPC shop (`GuardMenus`). |
| 384b4776 | 2026-09-01 | Fix: Recognise Rabbit Item Types (#6496) | had it already: any item type is read from the rarity line, there is no list (`MenuItemPatterns.RARITY_LINE`). |
| 852b886e | 2026-09-01 | Fix: Sun's Grasp Detection (#6489) | **fixed here**: we did not know Sun's Grasp at all. The Garden card said there was no tool, and the automatic mouse lock let go. An empty hand is now the right tool with the gloves on (`SunsGrasp`, used by `FarmingTool` and `MouseLock`). |
| 371ec48b | 2026-08-30 | Fix: Error when clicking fast in the HotM and HotF trees (#6466) | had it already: late contents of a closed menu are dropped by the container id (`MenuState`). |
| 32bf6d61 | 2026-08-25 | Fix: Error when opening the Lukas the Aquarist menu (#6454) | had it already: shop entries without a Fishy Treat cost are read as any trade, nothing is an error (`NpcShopProfit`, `ShopTrade`). |
| 29eba6de | 2026-08-25 | Fix: Custom Wardrobe Menu wrong inventory name (#6449) | does not apply: our wardrobe overview is a panel beside the real menu, there is no screen of our own with a title. |
| c8ee43de | 2026-08-25 | Fix: Slug Pet Not being detected REGEX FIX (#6429) | had it already: the pet drop of a Slug in all its forms, also amounts with a comma (`PestLootPatterns.RARE`). |
| ac18ebe9 | 2026-08-24 | Fix: BestiaryApi mob variant regex missing level group | does not apply: they need the level of a variant for nothing yet. We read the names of the variants (`BestiaryPage`). |
| cd8d7d93 | 2026-08-24 | Fix: More Perfomant Better Tree Progress feature - “This should not use onTick” said Hannibal (#6260) | had it already: tree progress comes from the shared list of name tags and picks one tree (`TreeProgress`, `TreeScan`). |
| 0d28d78c | 2026-08-24 | Fix: Update coinsChatPattern and petFishedPattern to use the new symbol for treasure chance (#6267) | had it already: coins and pets with the new treasure icon, and with the old one (`TreasurePatterns`). |
| a80d0bf7 | 2026-08-18 | Fix + Improvement: Clean Tree View hiding rune (#6385) | had it already: broken blocks and rune effects are told apart by tilt and scale, with a switch each (`TreeDebrisShape`, `CleanTreesPlan`). |
| 3ccecc65 | 2026-08-18 | Fix: Don't drain the stored shulker route (#6379) | does not apply: we have no route between Shulkers, only their colors (`ShulkerColors`). |
| 11d90117 | 2026-08-15 | Fix: Add new attribute shards to Pest Profit Tracker (#6386) | had it already: a charmed or caught shard is booked on its own pest, with the Keeled Slug as the exception (`PestProfit`). |
| 8c44bb0e | 2026-08-14 | Improvement + Fix: /wiki & /wikithis not being recognized as commands (#6340) | does not apply: we do not take over `/wiki` and `/wikithis`, ours is `/sbu wiki` and a key (`ItemWiki`). |
| da01008b | 2026-08-14 | Fix: Fishing Hook Display Stop not working sometimes (#6315) | had it already: the bite marker is searched again every tick near your own bobber and cleared with it (`FishingWatch`). |
| af4c8235 | 2026-08-13 | Fix + Backend: Multi RotatingPerk support for Hotx (#6317) | had it already: Lottery and Beekeeper have a slot each, and a tree without its current effect is no error (`Lottery`, the same for `SkyMall`). |
| e3b2b792 | 2026-08-09 | Fix: Use repo names for shards instead of attribute IDs (#6334) | had it already: shards carry the name the game shows, not the attribute's id (`ProductNames.shard`). |
| dcc1e057 | 2026-08-09 | Fix: Random GeorgeHelper bug (#6325) | had it already: a George menu without a pet gives no offer (`GeorgeOffer`). |
| fb88cdf0 | 2026-08-07 | Fix: Lottery Perk Display Colors (#6316) | does not apply: colors inside their own text. Ours is one label. |
| bf7c9833 | 2026-08-05 | Fix: Visitor tooltip showing the price of a single item (#6287) | does not apply: their second pass read a tooltip without colors. We read the offer once from the menu without colors (`VisitorOffer`). |
| 52194a94 | 2026-08-04 | Fix: Lottery Perk Fix (#6270) | had it already: +10 Sweep without a percent sign, and the old +5% (`LotteryPatterns`). |
| 5370823e | 2026-08-04 | Fix: Last minute changes (#6278) | does not apply: a renamed setting and a fishing net category. Ours reads any item type and says honeyhive (`HivePatterns`). |
| 62b2ce98 | 2026-08-03 | Fix: Sweep Lottery Perk showing +5% instead of +10 (#6259) | had it already: same as 52194a94. |
| 73786472 | 2026-08-03 | Fix: Cold not resetting outside cold areas (#6262) | had it already in the mines: cold is zero as soon as the sidebar line is gone, at the campfire and on leaving (`Cold`). On the Safari we show no cold at all, listed below. |
| 81e36296 | 2026-08-01 | Fix: Lottery Perk Item Regex detection in alpha (#6250) | had it already: the icon may stand with or without a space (`LotteryPatterns`). |
| 95fbbc0e | 2026-07-31 | Fix: Skill Progress Display adding cap XP twice when a goal is set (#6231) | had it already: a skill goal compares total XP with the total its level needs, the cap is not added (`SkillBook`, `SkillLevels`). |
| 193979cd | 2026-07-31 | Fix: Hunting Box Value Detection (#6226) | had it already: the box is read when its contents arrive, not a tick later (`HuntingBox` on `MenuChanged`). |
| faaf0d65 | 2026-07-31 | Fix: Bestiary Overlay counting glass panes as valid entries (#6209) | had it already: only an icon with progress lines counts as a family, and a locked family is known (`BestiaryPage`). |
| ffb81f91 | 2026-07-29 | Fix: Restore accidentally broken/deleted functionality (#6228) | does not apply: a merge of theirs had deleted their own hooks. |
| 8c5cda22 | 2026-07-27 | Fix + Backend: Pest Repellent Not Being Detected + EffectsApi Cleanup (#6203) | had it already: repellent as `Regular (58m)` and `MAX (12s)`, the drink with its icon, and a rounded tab time keeps the finer timer (`SprayPatterns`, `EffectPatterns`, `EffectBook`). |
| c3c5f9b4 | 2026-07-25 | Fix: Profile Join regex fix (#6181) | had it already: both lines are read without colors (`FilterPatterns.PROFILE`, `ProfileState`). |
| 971f5c15 | 2026-07-25 | Fix: Not Detecting Jacob Contests (#6191) | had it already: brackets, placement and `(1/2) Your Contests` without colors (`ContestRewardPatterns`). |
| 18e03cfc | 2026-07-24 | Fix: Features in hunting box and fusion box (#6186) | had it already: Hunting Box and Fusion Box with pages (`BoxPatterns`, `FusionPatterns`). |
| 7387a23a | 2026-07-24 | Fix: Not detecting overflow garden levels (#6190) | had it already: XP past the last Garden level (`GardenXp`, `GardenLevel`). |
| a34dfef8 | 2026-07-24 | Fix: Attribute Menu paginated regex fix (#6182) | had it already: Attribute Menu with pages (`AttributePatterns`). |
| d5b3eded | 2026-07-23 | Fix: Small sutff since last beta (#6173) | had it already: all three Sprayonators (`SprayTable`), the spray line and the Resourceful line without colors (`SprayPatterns`, `CorpseLoot`). The rest is their own code. |

## New features, not built

- Cold on the Critter Safari (73786472): SkyHanni shows it in the Icy Biome only. Our Cold card and its warnings run in the
  Dwarven Mines and Mineshafts.
  **Built (#1504):** `mining.cold`.

## Not checked

Nothing here was seen on the live server. That an empty hand with Sun's Grasp works for every crop is what its lore says
("While breaking crops with your fist", NotEnoughUpdates-REPO). The gloves are only known once Stats & Equipment was open.
The five seconds before the tab is read again are SkyHanni's former three with room for lag.
