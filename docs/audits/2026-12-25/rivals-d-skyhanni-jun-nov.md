# SkyHanni from June to 20 November 2026

The fixes of [SkyHanni](https://github.com/hannibal002/SkyHanni) from 2026-06-01 to 2026-11-20 and whether our mod shares
the fault (#1501). The later ones are in [rivals-a](rivals-a-skyhanni-odin.md). Ideas and facts only: SkyHanni is LGPL-2.1.

419 commits have fix, bug, wrong or double in their title. All titles were read. 205 commits were opened and
**214 were judged by their title only.** Of the opened ones 115 have a verdict below. "Had it already" means our code was
read next to theirs, not that it was seen live.

| Commit | Date | What it was | Verdict |
| --- | --- | --- | --- |
| fd4ad9d7 | 2026-11-18 | Fix: Corpse Profit Inverted (#6692) | had it already: corpse keys and the Resourceful perk are counted. |
| a87d184f | 2026-11-17 | Fix: Deletors after size increase not showing all items (#6634) | **fixed here**: we always listed every item; the number of slots per tier we keep was the old one (now 7, 14, 21, 28). It is not shown yet. |
| 398ebe7e | 2026-11-17 | Fix: Shiny Orb Tracker not working with multiple rewards (#6579) | had it already: a Shiny Orb with several rewards. |
| 960181ec | 2026-11-06 | Fix: Slayer Ownership detection on everything but vamp (probably) (#6637) | had it already: the "X's SLAYER BOSS" owner line. |
| 557857fe | 2026-10-27 | Fix: Profit per corpse counting resourceful perk (#6621) | had it already: corpse keys and the Resourceful perk are counted. |
| 893cc826 | 2026-10-27 | Fix: Mute Powder Chest Opening (#6614) | does not apply: we do not mute the powder chest; listed below. |
| 1bb12fa7 | 2026-10-25 | Fix: New "Slayer Sword" item category, regex fix (#6617) | had it already: the SLAYER SWORD item type. |
| b562c06c | 2026-10-23 | Fix: Adapted the hoppity call regexes to the new call message and removed the coin warning (because coins get taken from bank now). (#6576) | had it already: Hoppity's call text. |
| 4c060b04 | 2026-10-23 | Fix: Broodmother spawn timings (#6586) | had it already: Broodmother times are learned from the game, not fixed. |
| 5a5849cc | 2026-10-23 | Fix: Catches without message not increasing catches count in fishing profit tracker (#6599) | had it already: fishing profit does not wait for a catch line. |
| 0922b2d9 | 2026-10-23 | Fix: Add Fiesta Flask + Scatha-in-a-Bottle (#6601) | had it already: effects are read by their form, so new names need no update. |
| 9c304945 | 2026-10-23 | Fix: Trinity Helper (#6602) | does not apply: we have no Trinity helper. |
| 6b9a14a3 | 2026-10-23 | Fix: LowHealthTeammates regex fix (#6574) | does not apply: a fault of their own code or of a part we do not have. |
| 189fe37b | 2026-10-21 | Fix + Improvement: Great Spook Notification + Math Solver (#6603) | had it already: Quick Maths, also with two digits. |
| 36ba8b28 | 2026-10-21 | Fix: Jerry Mayor detection (#6611) | had it already: Jerry and his Perkpocalypse mayors. |
| 5a623e23 | 2026-10-19 | Fix: broodmother spawn timings (#6606) | had it already: Broodmother times are learned from the game, not fixed. |
| 996de9f8 | 2026-10-12 | Fix + Remove: Fishing Bag support in Old SkyBlock Menu and Not Clickable Items (#6597) | does not apply: a fault of their own code or of a part we do not have. |
| 75ca6470 | 2026-10-10 | Fix: Bait Sack thinking you got 3000 Common Hooks (#6591) | does not apply: a fault of their own code or of a part we do not have. |
| 4ce4947b | 2026-10-10 | Fix: Phoenix Pet errors and prices after rarity change (#6575) | does not apply: a fault of their own code or of a part we do not have. |
| 88c8bf2f | 2026-10-10 | Fix: Feast Chef Ted Filter (#6546) | does not apply: a fault of their own code or of a part we do not have. |
| 45e6d0ac | 2026-10-09 | Fix: Slayer Damage Indicator (#6588) | does not apply: a fault of their own code or of a part we do not have. |
| a7528349 | 2026-10-07 | Fix: Things (#6587) | had it already: trophy fish lines without an article. |
| 96e01263 | 2026-09-18 | Fix: Shiny Orb Regex Fix (#6558) | had it already: a Shiny Orb with several rewards. |
| f840072b | 2026-09-14 | Fix: Harvest in-season crops timer not updating. (#6531) | had it already: four Harvest Feast crops and their end times. |
| cbd02418 | 2026-09-14 | Fix: Expired friend requests not being detected by FriendAPI (#6541) | does not apply: we do not read when friend requests expire. |
| 4785f3ba | 2026-09-13 | Fix: Attribute capture not working for Hideyho (#6540) | had it already: the shard lines (Hideyho, LOOT SHARE, CHARM, End Stone Protector). |
| 08dccf20 | 2026-09-13 | Fix: Mythological Event not being detected (#6452) | had it already: Jerry and his Perkpocalypse mayors. |
| 7d4b35cb | 2026-09-13 | Fix: Damage Indicator For Dummy (#6534) | does not apply: a fault of their own code or of a part we do not have. |
| 9dffed01 | 2026-09-08 | Backend: Fix off-by-one loop bound when reading item boosters in Estimated Item Value (#6469) | does not apply: a fault of their own code or of a part we do not have. |
| a2797ef6 | 2026-09-05 | Fix: Detect obtaining End Stone Protector Shard (#6505) | had it already: the shard lines (Hideyho, LOOT SHARE, CHARM, End Stone Protector). |
| 6256759f | 2026-09-05 | Fix: Wrong guesses from particle path tracking (#6504) | does not apply: a fault of their own code or of a part we do not have. |
| 07884266 | 2026-09-03 | Improvement + Fix: Disable Boost Warning Volume by default and make it only boost actual warnings (#6484) | does not apply: a fault of their own code or of a part we do not have. |
| b4074877 | 2026-09-01 | Fix: Detect Heavy Pearls via skull texture instead of mob nametags (#6493) | had it already: Heavy Pearls by their skull. |
| 01730abd | 2026-08-25 | Improvement + Fix: Carnival Tokens and cost lore reading (#6450) | had it already: Carnival Tokens as a price. |
| d9fcdaf6 | 2026-08-25 | Fix: Custom Pest Cooldown Timer showing always ready sometimes (#6428) | had it already: one pest cooldown warning, with a baseline on arrival. |
| b87cc83d | 2026-08-25 | Fix: Double Hook Leaking to next sea creature catch (#6424) | had it already: a double hook counts for one second and any other catch ends it. |
| 4efdde90 | 2026-08-24 | Fix: Pest Cooldown Wrong Icon (#6444) | had it already: pest icons and lines; every line must match whole, so a player's message cannot pass. |
| 2638bb34 | 2026-08-24 | Backend: Jerry mob detection REGEX Fix (#6447) | had it already: Green and Golden Jerry names. |
| 714fbcaa | 2026-08-24 | Fix: Add Brine Tonic Salt (#6443) | had it already: effects are read by their form, so new names need no update. |
| cf35711e | 2026-08-18 | Fix + Improvement: Safari Ticket costs in NPC trades (#6401) | does not apply: we show no Safari Ticket balance; listed below. |
| 1df284c3 | 2026-08-17 | Fix: Sprayonator Spray Duration (#6389) | **fixed here**: the 45 and 60 minute sprays were known, but the bar on the plot map stayed full until 30 minutes were left. It now runs over the whole spray, also after a warp. |
| 9696e5f5 | 2026-08-17 | Fix: Bazaar order highlighting for large orders (#6387) | had it already: orders of 1.2k and more, and a full order told by its text. |
| 2048aad5 | 2026-08-17 | Fix: Attribute Shard Overlay using stale Hunting Box data (#6392) | had it already: a shard that is gone from a read page of the Hunting Box is removed, except during a search. |
| 3b51ebd5 | 2026-08-15 | Improvement + Fix: HotF Beekeeper Perk (#6363) | had it already: the Beekeeper perk. |
| d3c236a2 | 2026-08-15 | Fix: AtmosphericFilterDisplay still using old farming fortune icon (#6369) | does not apply: a fault of their own code or of a part we do not have. |
| 689197ae | 2026-08-12 | Fix: Update charmed shard pattern (#6361) | had it already: the shard lines (Hideyho, LOOT SHARE, CHARM, End Stone Protector). |
| 8d0980a6 | 2026-08-11 | Fix: Ignore armor slot item movements in OwnInventoryData (#6330) | had it already: moving armor is no gain. |
| 3e6c6385 | 2026-08-11 | Fix + Backend: Items sharing a display name (#6352) | had it already: items that share a name. |
| 59f659cf | 2026-08-10 | Fix: Slayer Cocoon fix (#6258) | **fixed here**: the sidebar has no quest while your slayer boss is in its cocoon. The same boss coming back is no second "Boss spawned!", and the fight timer runs on. |
| a11f311d | 2026-08-09 | Fix: Cancelled Buy Order Clipboard (#6321) | had it already: the cancelled order text. |
| 3eb8d677 | 2026-08-08 | Fix: Not registering Karma books (#6331) | had it already: Karma books. |
| 7b00a99a | 2026-08-06 | Fix: Not detecting safari lootshare shards (#6311) | had it already: the shard lines (Hideyho, LOOT SHARE, CHARM, End Stone Protector). |
| 6def1cd8 | 2026-08-05 | Fix: SlayerApi Parsing Error (#6238) | had it already: the failed quest line. |
| c8143163 | 2026-08-04 | Fix: Update Foraging & Hunting level caps (#6285) | had it already: we have no fixed skill cap to go stale. |
| 74c50232 | 2026-08-02 | Fix: Traveling Zoo season error (#6255) | had it already: the Traveling Zoo pet and season. |
| d2640f1d | 2026-07-28 | Fix: Deployables not being detected sometimes cause missing cleanName (#6214) | had it already: all deployables, by name. |
| 14b9966c | 2026-07-28 | Fix: Visitor Logbook stats (#6212) | had it already: the visitors' logbook, paged. |
| bf523c78 | 2026-07-28 | Fix: Anita Extra Farming Fortune Helper (#6206) | had it already: Anita's extra fortune. |
| 737f3f11 | 2026-07-25 | Fix: Clicking a Pet in the forge gets detected as a pet change (#6179) | had it already: the forge's pet page is not the Pets menu. |
| ee65a570 | 2026-07-25 | Fix: Minion Craft Helper not detecting wrapped ingredient line (#6175) | had it already: a material name that wraps over two lines. |
| 63ed76a6 | 2026-07-24 | Fix: Croesus Inventory regex fix (#6180) | had it already: paged Croesus menus and a struck-through Kismet. |
| 4e72eb6e | 2026-07-24 | Fix: Visitor supercraft resolving pumpkin recipe to werewolf sea creature (#6178) | had it already: items that share a name. |
| 7ff41301 | 2026-07-23 | Fix: Magic (Accessory) Power patterns (#6172) | had it already: Accessory Power. |
| 52ac542e | 2026-07-23 | Fix: Not detecting 4th harvest feast crop (#6113) | had it already: four Harvest Feast crops and their end times. |
| 3df49449 | 2026-07-22 | Fix: CroesusChestTracker kismat strikethrough detection (#6164) | had it already: paged Croesus menus and a struck-through Kismet. |
| f2688f90 | 2026-07-22 | Fix: Traveling Zoo using tooltip rather then lore (#6163) | had it already: the Traveling Zoo pet and season. |
| a031d2e8 | 2026-07-22 | Fix: Overflow skill progress (#6155) | had it already: overflow XP in the action bar. |
| ec1549eb | 2026-07-21 | Fix: Livid finder sometimes not working (#6154) | had it already: Livid tags with the new icons. |
| 42c5b8c8 | 2026-07-21 | Fix: not detecting fragged ice spray wand (#6157) | does not apply: our cooldowns come from the lore, the mana line and the click, not from a list of items. |
| fb84564c | 2026-07-19 | Fix: Incorrect plot detection on edges (#5846) | had it already: plot edges. |
| ebbfc318 | 2026-07-19 | Fix: Giant's Sword item ability cooldown detection (#6116) | does not apply: our cooldowns come from the lore, the mana line and the click, not from a list of items. |
| f1b5cc9b | 2026-07-18 | Fix: Auto pet rule hider regex not detecting gdrag overflow skin (#6117) | had it already: Autopet lines with a skin counter. |
| 60f7d845 | 2026-07-17 | Fix: Widget Highlight (#6103) | had it already: paged titles. |
| 52b99ddd | 2026-07-12 | Fix: Detect non-book ultra rares at Superpairs flip time (#6071) | **fixed here**: Experiment the Fish and the Colossal Experience Bottle Upgrade are told when their card is turned, not only at the claim. They have no ULTRA-RARE line. |
| 9d009fd5 | 2026-07-12 | Fix: Update Pet Display after item removal (#6066) | **fixed here**: "Your pet is now holding ..." and "You removed ... from your pet!" now change the pet's item at once. |
| 939ca7f1 | 2026-07-12 | Fix: scoreboard cold detection (#6074) | had it already: the cold line in the sidebar. |
| dfdb72bb | 2026-07-11 | Fix: Switch to colorless match in RareCropTracker (#6057) | had it already: rare crop lines, also when donated. |
| e29a7a99 | 2026-07-11 | Fix: Bonus Pest chance display (#6056) | had it already: the Bonus Pest Chance icon. |
| a69a8363 | 2026-07-11 | Fix: Same Chat Color not working (#6052) | does not apply: a fault of their own code or of a part we do not have. |
| caf4cda2 | 2026-07-10 | Fix: Grand Feast detection v2 + rename perks to allPerks (#6040) | had it already: a minister brings only one perk. |
| e7f79f76 | 2026-07-09 | Fix: Trophy Fish Features not working (#6022) | had it already: trophy fish lines without an article. |
| d9ea62e6 | 2026-07-09 | Fix: Some pest stuff (#6021) | had it already: pest icons and lines; every line must match whole, so a player's message cannot pass. |
| 3fc55ecd | 2026-07-09 | Fix: Incorrect grand feast detection when Finnegan is minister (#6038) | had it already: a minister brings only one perk. |
| c7af006e | 2026-07-08 | Fix: Crown of Avarice multiple crown support (#6010) | had it already: several Crowns of Avarice are told apart by their id. |
| 0da3447c | 2026-07-07 | Fix: BetterContainers counting empty slots as blank (#6005) | does not apply: a fault of their own code or of a part we do not have. |
| 48c55103 | 2026-07-06 | Fix: Pest spawn chat message shown twice when using Compact chat format (#6004) | does not apply: a fault of their own code or of a part we do not have. |
| 3a34adcd | 2026-07-05 | Fix: Pet Display Autopet swaps (#5993) | had it already: Autopet lines with a skin counter. |
| 76137260 | 2026-07-05 | Fix + Improvement: Reset dry-streak on non-book Ultra Rare drops, add manual reset button (#5981) | **fixed here** with 52b99ddd; the dry streak ended at the claim already. |
| ab7de1ec | 2026-07-04 | Fix: Corrects very important typo in ultra-rare book notifier (#5986) | does not apply: a fault of their own code or of a part we do not have. |
| 34a19a2b | 2026-07-01 | Fix: /shnav not work with same locations (#5966) | does not apply: a fault of their own code or of a part we do not have. |
| 25f5bf29 | 2026-06-30 | Fix: Move existing Sea Creature Cocoon Features to Chat Message (#5737) | had it already: the cocoon chat line. |
| 3edf40a5 | 2026-06-30 | Fix: Blank Stack Detection (#5930) | does not apply: a fault of their own code or of a part we do not have. |
| 81de2acf | 2026-06-29 | Fix: In Seasoning Timer showing Long limit (#5909) | had it already: four Harvest Feast crops and their end times. |
| 3f0f0f0e | 2026-06-29 | Fix: BazaarCancelledBuyOrderClipboard regex fix (#5936) | had it already: the cancelled order text. |
| d0a31153 | 2026-06-29 | Fix: Stacking Enchant Progress always X / 0 (#5800) | had it already: the next threshold of a stacking enchant is searched in order. |
| 7267adcb | 2026-06-29 | Fix: Use skull texture from repo to detect Trevor (#5891) | does not apply: a fault of their own code or of a part we do not have. |
| 07e1232c | 2026-06-28 | Fix: Slayer Boss Warning title never showing (#5838) | had it already: quest progress written with k. |
| 2267fea5 | 2026-06-28 | Fix: isFishingDetection now uses Ownership/lootshare range (#5708) | does not apply: a fault of their own code or of a part we do not have. |
| f931a56e | 2026-06-26 | Fix: Count Obfuscated 1 & 2 as fish bait (#5833) | had it already: Obfuscated 1 and 2 as bait. |
| 074e08af | 2026-06-25 | Fix: Trapper Cooldown ready too early (#5890) | had it already: Trevor's 20 seconds. |
| ad37fbc9 | 2026-06-22 | Fix: fix enchant parsing + fix fatal tempo parsing (#5908) | had it already: enchant lines with Fatal Tempo. |
| ee0da6b3 | 2026-06-22 | Fix: Mineshaft Timer Estimate (#5907) | had it already: the time until frozen comes only from real cold readings of the last 30 seconds. |
| 71c1439e | 2026-06-21 | Fix: False pest spawn detection on player messages (#5839) | had it already: pest icons and lines; every line must match whole, so a player's message cannot pass. |
| 87c62fbd | 2026-06-21 | Fix: Crown of Avarice not working (#5899) | had it already: several Crowns of Avarice are told apart by their id. |
| 73a1c19b | 2026-06-21 | Fix: Pest Cooldown Warning triggering twice (#5879) | had it already: one pest cooldown warning, with a baseline on arrival. |
| dcc0a79b | 2026-06-21 | Fix: Croesus Chest Tracker double remove (#5884) | does not apply: a fault of their own code or of a part we do not have. |
| 8848d58f | 2026-06-18 | Fix: Pets menu detection (#5857) | had it already: paged titles. |
| 51960f77 | 2026-06-11 | Fix: Update Odger inventory title (#5861) | had it already: Odger's new menu title. |
| 7665e555 | 2026-06-05 | Fix: Lunar Moth kills not being tracked (#5837) | had it already: the three crops of a Lunar Moth are grouped as one kill. |
| ec728a42 | 2026-06-05 | Fix: Island Events not firing when equivalent islands are swapped between. (#5836) | does not apply: we listen to the area change itself. |
| e8f95dd4 | 2026-06-03 | Fix: Pest Spawn Detection on Barn Plot (#5795) | had it already: pest icons and lines; every line must match whole, so a player's message cannot pass. |
| c9c6430e | 2026-06-03 | Fix: New Fairy Soul Detection (#5805) | had it already: a found fairy soul has its own event. |
| e46d0e72 | 2026-06-03 | Fix: Update Trophy Hunter Armor check for tiered bonus (#5810) | had it already: two Hunter pieces are enough. |
| 4c2efbd9 | 2026-06-03 | Fix: Hoppity unclaimed notification never sending after game restart (#5808) | had it already: collected eggs are kept with the time of their cycle, so a restart or a new year does not mix them up. |
| 76039122 | 2026-06-02 | Fix: Don't fire ItemAddEvent for armor slots (#5819) | had it already: moving armor is no gain. |

## Verdict in two more files

These 90 got their verdict in a second pass: the first 45 in [rivals-h](rivals-h-skyhanni-first.md), the last 45 in [rivals-i](rivals-i-skyhanni-second.md).

- 07716a43 Fix: /call Abiphone Contact Name Fallback (#6632)
- 8e205abb Fix: Dungeon detection not working after update (#6565)
- 0b305e46 Fix: Tyashoi Alchemist Shop Giving Errors due to "???" not being an item (#6604)
- 629427e9 Fix: Zealot Highlight not working during Derpy (#6533)
- e79c47ab Improvement + Fix: Support the Grand Bakery and fix currency plurals in NPC Trade Helper (#6524)
- c3330092 Fix: Sea Creature catch messages not using proper articles (#6507)
- b99a2a94 Fix: Pests widget blanking after plot change (#6491)
- de8d111c Fix: Pets not resolving from display names (#6514)
- 5cbc51b3 Fix: Correct distance calculation in BeachBallCatchHelper target selection (#6470)
- a0abba44 Fix sell protection blocking items outside of seller inventories
- 384b4776 Fix: Recognise Rabbit Item Types (#6496)
- 852b886e Fix: Sun's Grasp Detection (#6489)
- 371ec48b Fix: Error when clicking fast in the HotM and HotF trees (#6466)
- 32bf6d61 Fix: Error when opening the Lukas the Aquarist menu (#6454)
- 29eba6de Fix: Custom Wardrobe Menu wrong inventory name (#6449)
- c8ee43de Fix: Slug Pet Not being detected REGEX FIX (#6429)
- ac18ebe9 Fix: BestiaryApi mob variant regex missing level group
- cd8d7d93 Fix: More Perfomant Better Tree Progress feature - “This should not use onTick” said Hannibal (#6260)
- 0d28d78c Fix: Update coinsChatPattern and petFishedPattern to use the new symbol for treasure chance (#6267)
- a80d0bf7 Fix + Improvement: Clean Tree View hiding rune (#6385)
- 3ccecc65 Fix: Don't drain the stored shulker route (#6379)
- 11d90117 Fix: Add new attribute shards to Pest Profit Tracker (#6386)
- 8c44bb0e Improvement + Fix: /wiki & /wikithis not being recognized as commands (#6340)
- da01008b Fix: Fishing Hook Display Stop not working sometimes (#6315)
- af4c8235 Fix + Backend: Multi RotatingPerk support for Hotx (#6317)
- e3b2b792 Fix: Use repo names for shards instead of attribute IDs (#6334)
- dcc1e057 Fix: Random GeorgeHelper bug (#6325)
- fb88cdf0 Fix: Lottery Perk Display Colors (#6316)
- bf7c9833 Fix: Visitor tooltip showing the price of a single item (#6287)
- 52194a94 Fix: Lottery Perk Fix (#6270)
- 5370823e Fix: Last minute changes (#6278)
- 62b2ce98 Fix: Sweep Lottery Perk showing +5% instead of +10 (#6259)
- 73786472 Fix: Cold not resetting outside cold areas (#6262)
- 81e36296 Fix: Lottery Perk Item Regex detection in alpha (#6250)
- 95fbbc0e Fix: Skill Progress Display adding cap XP twice when a goal is set (#6231)
- 193979cd Fix: Hunting Box Value Detection (#6226)
- faaf0d65 Fix: Bestiary Overlay counting glass panes as valid entries (#6209)
- ffb81f91 Fix: Restore accidentally broken/deleted functionality (#6228)
- 8c5cda22 Fix + Backend: Pest Repellent Not Being Detected + EffectsApi Cleanup (#6203)
- c3c5f9b4 Fix: Profile Join regex fix (#6181)
- 971f5c15 Fix: Not Detecting Jacob Contests (#6191)
- 18e03cfc Fix: Features in hunting box and fusion box (#6186)
- 7387a23a Fix: Not detecting overflow garden levels (#6190)
- a34dfef8 Fix: Attribute Menu paginated regex fix (#6182)
- d5b3eded Fix: Small sutff since last beta (#6173)
- 3b3e27d8 Fix: Skip bait update while in sign GUI (#6153)
- e32d7906 Fix: PestSpawnTimer Partial Pest Widget robust (#6165)
- dd6a49f9 Fix: LoadOutApi does not update MaxwellApi about powerstone & tunings (#6146)
- fa7d3c5a Fix: Inferno minion regex detection (#6129)
- f84f1f3b Fix: Jacob Contest paginated not being detected (#6128)
- 6f83e052 Fix: Colorless party finder helper (#6095)
- 4a64ac98 Fix: Equipped equipment being wrong (#6111)
- cee6d2cb Fix: HideMobNames + Composter were wrong, me sorry (#6123)
- 17f4ccb8 Fix: Minion upgrade Helper (#6110)
- c641299a Fix: Correct plural name for Praying Mantis (#6114)
- 330fe314 Fix: They added a space to the skymall perk thingy (#6108)
- 73cc34d9 Fix: Stat reading was wrong (#6088)
- 3338231a Fix: Overflow Skill Level not being correctly detected (#6082)
- e6b3014d Fix: Sack features relating to gemstones (#6079)
- 4fac7557 Fix: Fusion display only showing on galatea (#6065)
- 79c89801 Fix: Rift Stat Icons (#6062)
- ece94cd8 Fix: Update Farming Fortune icon in Personal Best regex (#6059)
- abff7033 Fix: DungeonChatFilter (#6053)
- fc264637 Fix: Mayhem perk regex (#6055)
- a80a37af Fix: skymall & lottery (#6048)
- 64a07e79 Fix: Not displaying pet names correctly in trackers (#6046)
- 2c50a309 Fix: wardrobe not working after pressing button (#6036)
- b30190e0 Fix: Ghost tracker + Pest profit tracker (#6034)
- 9762e634 Fix: PowderChestReward regex (#6030)
- 52e950b5 Fix: Update SkyblockStat to new stat icons + cleanup (#6023)
- 7b8be450 Fix: Maxwell feature with second page of power stones (#6025)
- 287d069f Fix: Fix dungeon location being broken (#6018)
- 46b41098 Fix: TunnelsMaps colorless too (#6015)
- db889043 Fix: Scoreboard area detection regex (#6016)
- 71f7362d Fix: Prepare for equipment/wardrobe update on alpha (#5933)
- dea0eead Improvement + Fix: SlayerRemainingKills Multiplicative Pet Support & Fixed decimal Combat Wisdom (#5847)
- b60ecbc7 Fix: Wrong click action message on pest fortune buff expiry (#6007)
- a38a791f Improvement: Compact Double Hook Position (#5531)
- f8d85896 Fix: Century Party Invitation highlighter not working (#5987)
- e16cba14 Fix: Use standard texture check in Fruit Digging solver (#5968)
- 574d41de Fix: Century Task Highlighter for Year 500 (#5925)
- aa0c35ac Fix: Glow not working on invisible armor stands with visible skulls (#5942)
- bb2ed311 Fix: Fix HoppityCollectionStats rabbits found regex (#5960)
- 121766ed Fix: Exception while parsing bestiary level for item overlay (#5914)
- caf76e9c Fix + Improvement: Properly update toolkit crop icon cache and color enchants (#5872)
- 8a122aa6 Fix: Wrong location for Mineshaft entrance waypoints (#5858)
- 12d862de Fix: Copy Chat sometimes copying the wrong message (#5854)
- 37368447 Fix: Mineshaft pity tab widget falsely reported as missing (#5873)
- b1ac9989 Fix: Skip bait update while in GUI (#5806)
- 1ed29c39 Backend + Fix: Use Hypixel Mod API for location info (#5762)

## New features, not built

- Mute the sounds of powder chests (893cc826).
  **We have it:** `mining.treasure_chests.quiet_discovery` and `quiet_opening`.
- Show how many Safari Tickets you hold beside a trade that costs them (cf35711e).
  **Built (#1504):** the shop line shows what you hold of any such currency.

## Not checked

Nothing here was seen on the live server. The ten seconds for a cocooned slayer boss are SkyHanni's six with room for lag. That the
board shows the two ultra-rare items by name is SkyHanni's reading too.
