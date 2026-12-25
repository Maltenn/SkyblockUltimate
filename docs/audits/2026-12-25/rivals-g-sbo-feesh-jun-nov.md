# SBO and Feesh fixes, June to 20 November 2026 (#1501)

Part C ([rivals-c-sbo-feesh.md](rivals-c-sbo-feesh.md)) holds what came later. This list is only the commits whose title says
fix, bug, wrong, double, no longer or count: 242 of SBO and 59 of Feesh.

132 commits were opened and are in the tables, the two open ones of part C among them. The other 156 of SBO and 15 of Feesh were judged by title only.

"Had it already" means that our code in that place was read and handles the case. Nothing here was checked on the live server.

## Fixed here

- **Dug up is yours.** Treasure from a burrow is never a loot share (`world.diana_loot`, `everyday.chat_alerts`).
- **Charmed shards** of your own sea creature count in the fishing profit (`fishing.tracker`).
- **Charged bottles** count in the fishing profit, for the full bottle less the empty one. It needs `fishing.charge_bottle` on.
- **Shared shards** in the inventory are no catch (`fishing.tracker`).
- **Burrow after a death.** The mark goes when its mob killed you within 5 minutes (`world.diana_burrows`).
- **Chain end.** A found burrow is not the end while an arrow guess is closer to that step (`world.diana_burrows`).
- **Bobbin' Time** leaves out bobbers held by mobs. The change is in the platform layer and has no test of its own.

All others have a regression test.

## New features, not built

- Miria's contest rewards (coupons) in the fishing profit (Feesh).
  **Built (#1504):** also those of Agatha.

## SBO

| Commit | What | Verdict | Ours |
| --- | --- | --- | --- |
| `96c1a1be` | A burrow isn't the chain end while an arrow guess is closer to the step | **fixed here** | A found burrow took the end color and step while the arrow guess still pointed beside it. Settles the open item of part C |
| `153489e6` | Fix mob burrow waypoint removal on death | **fixed here** | The mark of a burrow stayed after its mob killed you. It goes now, with the reason `died` |
| `6ad47821` | Fix lootsharing impossible items | **fixed here** | Treasure dug up within seconds of a loot share counted as shared, and was lost with loot share off |
| `1bdc38dc` | Hide ambiguous own rare mob waypoints | does not apply | It belongs to their option to hide your own marks. We have no such option: a mob that could be either is labelled "maybe yours". Settles the open item of part C |
| `6ee7e925` | Accept SBO prefix in coords and stats; add SBO prefix to cocoon message | had it already | Coordinates and stats of other SBO players are read |
| `19c234c9` | Fix behavioural change of rounding into truncating from String#format avoidance optimization | had it already | Rounding, not cutting off |
| `7d87c0bc` | Mayor tracker reset fix: the mayor year is plain day counting from the SkyBlock epoch (Calendar gave Buddhist years on th_TH an... | had it already | Years come from the SkyBlock calendar |
| `e112cc1a` | Chains: drop all steps on every dig (only one chain runs at a time), so an untracked dig or an abandoned chain no longer leaves... | had it already | Chains are kept apart and a dig only moves its own |
| `76a2c128` | Burrow detection: count first digs whose chat message the Diana message hider hides | had it already | Hiding a message never hides it from the features |
| `8879af91` | Shuriken tracking: a shuriken counts once it leaves the inventory shortly after a left or right click with one in hand, so clic... | had it already | A Shuriken costs only when it was thrown and left the inventory |
| `1a4ee235` | Fixed shuriken counting as used when on cooldown | had it already | A Shuriken costs only when it was thrown and left the inventory |
| `640b94e0` | Fix lootshare never detecting rare mobs | had it already | Rare mobs, their calls and loot shares are matched by the encounter |
| `4a4a4c63` | Fix Rare Mob notification and waypoint shenanigans | had it already | Rare mobs, their calls and loot shares are matched by the encounter |
| `b6500954` | Lootshare: the party message text can be changed, "Lootshare Secured" by default; it ends in [SBO-LS] so the party overlay stil... | had it already | Rare mobs, their calls and loot shares are matched by the encounter |
| `d25f5a9f` | Fix regex | had it already | Rare mobs, their calls and loot shares are matched by the encounter |
| `47a35cb2` | Fix King Minos Overlay appearing on jerry mobs (https://medal.tv/games/minecraft/clips/nLKdJYSSseLQtSCBa?invite=cr-MSx4MkgsNDM3... | had it already | A king needs the King name or an unnamed tag beside a king |
| `d9fd2ed9` | Fixed jerry counting as kings and kings no longer counting as king in the health hud, added maxed in ... hours to the COA Tracker | had it already | A king needs the King name or an unnamed tag beside a king |
| `340902f2` | Fixed COA Overlay appearing without spade & made COA check depend on the skyblock id | had it already | Items are known by their id, so a renamed or customized one still counts |
| `593790d4` | Fix customized spade detection in one more place | had it already | Items are known by their id, so a renamed or customized one still counts |
| `4c38c268` | Fix customized spade detection in one more place | had it already | Items are known by their id, so a renamed or customized one still counts |
| `f425350b` | Fix persistent Use Spade if player customizes name of their spade | had it already | Items are known by their id, so a renamed or customized one still counts |
| `d98c91ef` | Fixed fish coins always giving 4k | had it already | Coins are the amount the chat or the purse says |
| `e8f7e534` | Fixed fish coins giving 4k coins only if it was on the 2nd or 3rd burrow instead of only if the burrow isn't the start | had it already | Coins are the amount the chat or the purse says |
| `673f5d29` | Fix Rare Mob Kill Time showing 0.0s for Cocooned mobs and not showing kill time after cocooned mob is dead | had it already | The timer knows cocoons |
| `6e7de971` | Fix burrow waypoints reappearing after dig due to lingering particles | had it already | Particles are ignored for 2 seconds after a dig |
| `6fdee942` | Revamp Stale Rare Mob Waypoint Removal to Fix Bugs | had it already | A rare mob that is gone loses its mark after 5 seconds |
| `7ec180dc` | Fix Shard tracking Regex | had it already | `ShardLines` reads the charm and loot share lines |
| `c9a93769` | Try to fix shard tracking from charm and loot share messages | had it already | `ShardLines` reads the charm and loot share lines |
| `133dfd90` | Fix not tracking EClaw/EGold correctly | had it already | Sack lines count for 30 seconds after a kill |
| `57ea7362` | Revamp Hub Wizard double warp fix to be better and not be biased to Hub | had it already | Warps are compared by the way that is left; one warp per key press |
| `1e032e80` | Fix Hub warp never being preferred with Bad Warp Distance > 0 | had it already | Warps are compared by the way that is left; one warp per key press |
| `af1620c9` | Fix rare mob warps behaviour | had it already | Warps are compared by the way that is left; one warp per key press |
| `cff840b3` | Fix Use Spade showing more often than necessary | had it already | The spade reminder and the guesses have their own rules for when they end |
| `2b6245c9` | Fix weird guesses | had it already | The spade reminder and the guesses have their own rules for when they end |
| `575db4d8` | Fix crash and bugs | had it already | The spade reminder and the guesses have their own rules for when they end |
| `91e06d19` | Fix smoke particle on subguess removing arrow guess | had it already | The spade reminder and the guesses have their own rules for when they end |
| `9d818ac0` | Fix spade and subguess waypoints not getting removed sometimes | had it already | The spade reminder and the guesses have their own rules for when they end |
| `49e2b60e` | Possible fix for spade guess/subguess removal | had it already | The spade reminder and the guesses have their own rules for when they end |
| `4528f767` | Fix more things + add chains display | had it already | The dye line is read |
| `26417dd0` | Fixed low hp sound looping | had it already | Sounds play once, for the state that started |
| `1d84530c` | Fixed low hp sound not triggering when it should | had it already | Sounds play once, for the state that started |
| `451ab3bf` | Fixed spawn sound playing twice for own mobs | had it already | Sounds play once, for the state that started |
| `2030710b` | Possibly fix rare mob spawn sounds playing more than intended for some people | had it already | Sounds play once, for the state that started |
| `bb0d6ad5` | Fixed own name showing on own rare mobs | had it already | Own rare mobs are told apart from those of others |
| `f9f1ac5c` | Fix non-ranked players messages being ignored for waypoints in public chat | had it already | Chat is read without colours, so a missing rank changes nothing |
| `e21b5c37` | Fixed phoenix pet title & message appearing even when it's not your own | had it already | Only your own Phoenix line counts |
| `95b2c7bb` | Fix Reset Session on Game Close not working | had it already | A session is reset by our tracker |
| `4b7f3e25` | Fix lootshare display missing in parties, skip mobs not shared or received, count one splash per melee hit | had it already | One splash per melee hit |
| `dde2e5fb` | Hub island bounds and chunk list, waypoint line jitter fix, Magic Find on alpha | had it already | Alpha data is kept apart |
| `309fbe6e` | attem to Fix magic find missing from drop messages, keep repeated chat format codes while caching them | does not apply | Their own drop message, party command or statistics screen |
| `b201c450` | Fixed {since} for drops throwing a casting error | does not apply | Their own drop message, party command or statistics screen |
| `a97fba10` | Fixed odds for /sbosc being 10 times what it should | does not apply | Their own drop message, party command or statistics screen |
| `4e1dd72b` | Fix custom drop message not having correct amount | does not apply | Their own drop message, party command or statistics screen |
| `08ec4a99` | Fix showing lootshared items without _LS tracker as zero amount on first drop | does not apply | Their own drop message, party command or statistics screen |
| `473dd35f` | Fix total amount | does not apply | Their own drop message, party command or statistics screen |
| `4de0b58c` | Fix dropping LS chimera giving First Relic achievement | does not apply | Their own drop message, party command or statistics screen |
| `17dbacc2` | Fix Chim LS to Inquisitor LS ratio in party command | does not apply | Their own drop message, party command or statistics screen |
| `3cf54376` | Fix crown of greed party announcing bugs | does not apply | Their own drop message, party command or statistics screen |
| `7183bfc0` | Fix Loot announcing and SPR sound | does not apply | Their own drop message, party command or statistics screen |
| `e1fdf93c` | Fix zero percentage for very rare drops | does not apply | Their own drop message, party command or statistics screen |
| `7f58c956` | Fix Pickuplog showing persistent entries after switching worlds before entries expire in the display | does not apply | How their pickup log keeps its state |
| `eb1a5728` | Fix stale oldInventory when early returning for Pickuplog | does not apply | How their pickup log keeps its state |
| `772a21b5` | Attemp to fix wrong condition for 1B CoA reached | does not apply | How their crown overlay finds the crown and its price |
| `e4a676b2` | Fixed 1b crown reached message appearing when it the coa eqquiped isn't the main one | does not apply | How their crown overlay finds the crown and its price |
| `90694914` | Fixed COA prices unupdated the first 30 mins, added coa profit to !profit and DianaLoot's profit & profit/hr tooltip | does not apply | How their crown overlay finds the crown and its price |
| `0bf7fe60` | Fixed spade requirement not there for GuiLibOverlay & requirement for having a CoA detected if we've alrd wore one | does not apply | How their crown overlay finds the crown and its price |
| `c57f7cca` | Fix Use Spade sticking on screen if you have Spade Guess disabled | does not apply | How their spade reminder and waypoint list keep their state |
| `13fe4f81` | Fix Use Spade appearing outside Hub | does not apply | How their spade reminder and waypoint list keep their state |
| `a1ea74f3` | Fix CMEs due to removeFromInternalState calling removeWaypoint mid-iteration | does not apply | How their spade reminder and waypoint list keep their state |
| `dcad086e` | Fix a small issue and add regression test for it | does not apply | How their spade reminder and waypoint list keep their state |
| `5216dceb` | Fix xyz waypoints | does not apply | How their spade reminder and waypoint list keep their state |
| `5c051682` | Fix Y pos change for lookAlike false case | does not apply | How their spade reminder and waypoint list keep their state |
| `a8ace876` | Possibly fix the last internal state desync remaining | does not apply | How their spade reminder and waypoint list keep their state |
| `4ec6f88e` | Fix Internal Known (Debug) burrows not having visible user-facing Waypoint | does not apply | How their spade reminder and waypoint list keep their state |
| `35d16431` | Spade guess: sum each particle once per step count, no Pair per step count; only remove guess waypoints this spade use made | does not apply | How their spade reminder and waypoint list keep their state |
| `c67f06ac` | Fix missing config check for known burrow from chat | does not apply | How their spade reminder and waypoint list keep their state |
| `2ae9a188` | Add Dynamic Opacity setting & Chat-burrow detection + Ignore-Y Level fixes | does not apply | How their spade reminder and waypoint list keep their state |
| `305afa9d` | Fix possible memory leak paths in DianaMobDetect code | does not apply | How their spade reminder and waypoint list keep their state |
| `f96c2724` | Fix Spade Guess reappear this time hopefully + overlay fix | does not apply | How their spade reminder and waypoint list keep their state |
| `75378322` | Fix subguess removal, bump line opacity | does not apply | How their spade reminder and waypoint list keep their state |
| `b74344dd` | Count mobs to the LS tracker if lootshare is confirmed from the new feature | does not apply | Several small changes to their own overlays, alerts and warps |
| `1930771a` | Bug fixes and enhancements | does not apply | Several small changes to their own overlays, alerts and warps |
| `2b418dca` | More fixes | does not apply | Several small changes to their own overlays, alerts and warps |
| `3b275b55` | More fixes and enhancements | does not apply | Several small changes to their own overlays, alerts and warps |
| `0d910e2f` | Fix Warp title on Rare Mobs | does not apply | Several small changes to their own overlays, alerts and warps |
| `bff930a0` | Fixed wrong shouldAlertForMob | does not apply | Several small changes to their own overlays, alerts and warps |
| `e17f0807` | Modify lines and warp behaviour per user feedback, try to fix king hit phase detection | does not apply | Several small changes to their own overlays, alerts and warps |
| `916d6f9e` | fix mayor year | does not apply | Several small changes to their own overlays, alerts and warps |

## Feesh

| Commit | What | Verdict | Ours |
| --- | --- | --- | --- |
| `ffda0d0` | Fixed charmed shards not being counted in Fishing profit tracker (#288) | **fixed here** | Shards from a Charm on your own sea creature were missing from the fishing profit |
| `aef380c` | Thunder bottle fixes (#381) | **fixed here** | Charged Thunder, Storm and Hurricane Bottles were missing. They count for the full bottle less the empty one |
| `9a5c695` | Fixed lootshared shards to not appear in Fishing profit tracker. (#388) | **fixed here** | A shared shard that landed in the inventory just after the reel counted as a catch |
| `bdedf4c` | Fixed Martin NPC's bobber counted in Bobbin' Time overlay. (#272) | **fixed here** | Players that are NPCs were left out already (Martin and Hunter Jean by their account id, not seen live). Bobbers held by mobs, such as an Allay, were counted |
| `ea9ce87` | fix: Forcefully count Singed Powder in Fishing profit tracked based on RARE DROP message (#389) | had it already | Singed Powder counts from its RARE DROP line |
| `2d93fd1` | Fixed sacks drops counted in the profit tracker after enabling compactor (#387) | had it already | The compactor menu blocks sack loot |
| `8d91ae9` | Fixed outdated sea creature rarities for Moonglade Marsh (#384) | had it already | The same rarities |
| `fe5c9d2` | Fixed features not working with new rare drop chat message format. (#379) | had it already | The new Magic Find format is read |
| `bbce79f` | Fixed "Hide Trophy Frog/Trophy Fish catch messages" feature not working after Hypixel changed chat message format. (#371) | had it already | The Trophy line is read with a count and without an article |
| `b056ae3` | Fixed hatched Dragon pet eggs (level 100) being added to the Profit tracker (#365) | had it already | Leveled pets are no catch, and the T-Rex has its own id |
| `90cc4ee` | Fixed maxed T-Rex pet not triggering alert and not going into Fishing profit tracker. (#337) | had it already | Leveled pets are no catch, and the T-Rex has its own id |
| `ae2bae6` | Fixed broken Deployables tracker/alerts for Umberella that has a skin (#364) | had it already | Deployables are known by item id |
| `1092b25` | Fixed "supercraft" chat button not working when Raw Cod overflows into the inventory. (#362) | had it already | Raw fish go by both names |
| `c9e3329` | Fixed double counting of Treasure shards that go to the inventory instead of hunting box (e.g. Salmon Shard). (#356) | had it already | Catch lines give shards, counts and coins, matched with the pickup, so nothing counts twice |
| `a22a001` | Fixed coins caught as a Treasure not going into Fishing profit tracker. (#348) | had it already | Catch lines give shards, counts and coins, matched with the pickup, so nothing counts twice |
| `98ec82a` | Fixed shards caught as a Treasure not going into Fishing profit tracker. (#347) | had it already | Catch lines give shards, counts and coins, matched with the pickup, so nothing counts twice |
| `5a14011` | fix: Adapted to new format of shards treasure messages so they are counted in profit tracker (#281) | had it already | Catch lines give shards, counts and coins, matched with the pickup, so nothing counts twice |
| `9a4e551` | Fixed sacks items counting in the Fishing profit tracker after sending stash to sacks. (#324) | had it already | What comes out of the stash is no catch |
| `0e74b9e` | Fixed Tadgang's tadpoles nametags not being hidden after changing their mob level. (#310) | had it already | Tadgang tadpoles are known at level 1 |
| `4824e69` | Made "Equip fishing armor" alert no longer repeat while the same armor is equipped (#301) | had it already | One reminder per armor set; armor without text is unknown, not missing |
| `662da31` | Fixed "Equip fishing armor" alert showing when Hypixel does not return armor piece name / NBT data every few seconds. (#279) | had it already | One reminder per armor set; armor without text is unknown, not missing |
| `9e58514` | Fixed Miria's contests above Legendary not being tracked in the profit tracker. (#285) | new feature, listed | The brackets are read. The coupons are not part of the fishing profit |
| `e3e9afd` | Fixed Sprawl and Silkbreeze sea creature catches not being tracked (SB changed catch message) (#280) | had it already | Both catch lines are read |
| `9ae69f2` | fix: Fixed features not working after renaming Galatea to Moonglade Marsh (#278) | had it already | Islands are compared by id |
| `124938c` | Made PBs not counted on Alpha (#255) | had it already | Alpha data is kept apart |
| `c835392` | fix: Adapted to new Gemstone icons for Fishing profit tracker (#252) | had it already | The new icons are read |
| `66656ef` | Fixed functionalities being broken in the mod due to Hypixel changing various text symbols. (#251) | had it already | The new icons are read |
| `db31ad6` | Fixed alerts not working for Pyroclasm VI book (SB renamed Magmarizer VI). (#250) | had it already | Pyroclasm is known |
| `a63bdb2` | fix: Fixed numbers rounding issue showing "1000k" instead of "1M" sometimes (#289) | had it already | 1M, never 1000k |
| `259c9b7` | Fixed Shuriken not showing in "Sea creatures HP" tracker (#378) | does not apply | Their own list, price table, text or colour |
| `fba2792` | Fixed color for exp boost (#385) | does not apply | Their own list, price table, text or colour |
| `2a93cf9` | Moved frogs info & Fixed amount of lotus obtained when calculating profit for some trophy frogs (#322) | does not apply | Their own list, price table, text or colour |
| `02328c3` | Fixed NPC price for Foraging Exp Boost profit tracker drop. (#317) | does not apply | Their own list, price table, text or colour |
| `43d9c8e` | Fixed NPC price for new Torrhus Canyon drops in profit tracker. (#282) | does not apply | Their own list, price table, text or colour |
| `7464bbc` | Fixed rare mobs highlight colors not matching new SB color schema (#258) | does not apply | Their own list, price table, text or colour |
| `dcaa633` | Fixed text of negative pet level up profit in /feeshPetLevelUpProfit. (#248) | does not apply | Their own list, price table, text or colour |
| `22d4e14` | Fixed various crashes and bugs appearing in lore-related functionalities (#239) | does not apply | Their own list, price table, text or colour |
| `20cc6de` | fix: Show warp chat message for own Reindrake (#375) | does not apply | Their wording and sounds for the Reindrake. Not compared closely |
| `e3762f9` | Fixed double alert played for own Reindrake, when both "Alert on any Reindrake" and "Rare catch alert" enabled (#374) | does not apply | Their wording and sounds for the Reindrake. Not compared closely |
| `d536f9e` | fix: Fixed "Mute Reindrake gifts" not working when killing other player's dragon (#304) | does not apply | Their wording and sounds for the Reindrake. Not compared closely |
| `bbc01ac` | fix: Fixed "Mute Reindrake gifts" to work when killing other player's dragon (#294) | does not apply | Their wording and sounds for the Reindrake. Not compared closely |
| `c7aa81a` | Bugfixes for alpha (#269) | does not apply | Changes for the Alpha server at that time |
| `a89ee8d` | Fixed Magma Pillar highlighting. (#293) | does not apply | The place of their highlight box. Not compared closely |
| `1f99b2d` | Fixed Werewolf not being highlighted when selected in settings. (#245) | does not apply | The place of their highlight box. Not compared closely |
