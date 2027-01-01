# Game texts nobody could prove

The mod waits for 392 texts that no recording and no other mod has shown us. Where our guess is wrong, a feature
stays silent or shows something wrong. One walk with the recorder on settles the most important ones.

<!-- Built by tools/playtest/unproven.py from docs/audits/2026-12-24/text/unproven.tsv. Do not edit by hand. -->

## The walk

14 stops, about 67 minutes. It can settle 95 texts, 50 of them among the 75 that most players meet.

1. Type `/sbu record start`.
2. Do the stops, in any order. Leave out what you cannot do, and stop whenever you like.
3. Leave each menu open for a second. Write nothing down: the recorder sees it all.
4. Type `/sbu record stop` and [send the file](guides/recording.md#3-send-it-back).

### Your island

**Stop 1** (2 min)

- /pets: hover a favourite pet, then open Exp Sharing
- Let Autopet equip that pet
- /cf: hover an employee, then open Hoppity's Collection

**Stop 2** (2 min)

- /wardrobe, /boostercookie and /viewstash
- Open a recipe you cannot craft and hover Supercraft
- Open a backpack with a star in its title
- Press Tab, best with a God Potion on
- Open /mobtypes (after talking to Ike in the Spider's Den) and hover an open, a claimed and a waiting type

**Stop 3** (5 min)

- Open a minion and hover its icon in the menu, then open the chest beside it
- Hover the middle of a Brewing Stand, before and during a brew
- Open your Beacon
- Hover an Aspect of the Void

### Hub

**Stop 4** (4 min)

- Hub Selector: hover your own hub
- Click a Fairy Soul you miss and one you have
- Compare the Harvest Feast timer with the calendar
- Type a warp you have not unlocked
- Type /atoll, /torrhus, /springs and /warp safari
- Type /warp with trees, foraging, canyon, spring, deeper, mound, dragon and sepulture

**Stop 5** (4 min)

- Auctions Browser: search for bow
- Show Auctions Only and hover one with bids
- Click a Buy It Now item, open Confirm Purchase and cancel
- Create a BIN auction for any item at a price of 1 coin, up to the button
- In Create BIN Auction set 1 day, 3 days and 7 days
- Submit nothing

**Stop 6** (5 min)

- Bazaar: put up a cheap sell offer at your own price
- Claim it when it fills
- Sell one Cobblestone to an NPC
- Set up a buy order at ten times the price up to its confirm page, then go back

**Stop 7** (3 min)

- Museum: open every category, one second page and Armor Sets
- Click a search sign

**Stop 8** (4 min)

- Elizabeth: open the City Project and the Bits page
- Maxwell: hover a power you can pick and one you cannot
- Stats Tuning: hover a Load button
- Blacksmith: put a sword in and hover the button

**Stop 9** (6 min)

- Maddox: open a boss with a locked tier, then Boss Leveling Rewards
- Kill one slayer boss
- Take the call if Maddox rings

### Mines

**Stop 10** (5 min)

- Walk through the Gold Mine and down the Deep Caverns
- Talk to the Lift Operator

**Stop 11** (5 min)

- Heart of the Mountain: open every page
- Turn on Pickaxe Ability in /tab and use yours once
- Hand Fetchur his item, then talk to him again
- Stay for a mining event if one is close

### Garden

**Stop 12** (4 min)

- SkyBlock Menu: hover the Garden icon
- Desk: open a SkyMart page, then Configure Plots
- Jacob: hover a past contest
- Bestiary: open The Garden
- Open a visitor whose items you lack

### Galatea

**Stop 13** (6 min)

- Cut a big tree and hover the sack line
- /hotf: hover every button, Lottery too
- Hunting Box: search once, then syphon a shard
- /attributemenu: switch one attribute off and on

### Dungeon Hub

**Stop 14** (12 min)

- Party Finder: hover a party above your level
- Croesus: open a run
- Play one floor, best with a Healer
- Open a chest at the end

## Everything

For looking things up; the walk needs none of it. Most players first, then what is on by default. The name in
brackets is the playtest step for it: `/sbu playtest start <area> full` leads through all steps of an area.

### Every player, in the first hours (14, 1 off by default)

| Feature | Text we expect | How to check | If it is wrong |
| --- | --- | --- | --- |
| Bazaar flips | [Bazaar] Claimed 150 coins from selling 5x Clay at 30 each! | Claim the coins of a filled sell offer (`hub.bazaar`) | No realised profit for a sell offer |
| Canceled Bazaar orders | The words on the sign when you set your own price: price, coins or pay | Set a custom price for a Bazaar order (`hub.bazaar`) | No price suggestion on the sign |
| Daily NPC sales | A sale for exactly 1 coin, or for part of a coin | Sell one Cobblestone to an NPC (`hub.npc_limit`) | That one sale is left out of the daily limit (a tiny amount) |
| platform.capture | Hypixel ends a menu it sends slot by slot with a slot behind the menu's own | Open Your Skills, Museum and Gifts: the cards appear at once (`hub.menus`) | Cards beside a menu come up to 4 ticks late |
| Minion storage | Time Between Actions: 14s / Max Storage: 64 | Open any minion and hover it in its menu (`hub.minion_text`) | No production estimate, and the storage size is guessed from the slots |
| Minion storage | Fuel, the name of an empty fuel slot (slot 19) | Hover the fuel slot of a minion without fuel (`hub.minion_text`) | No row that says what a Lava Bucket would add |
| Minion storage | Minion Chest, or how the title of such a chest reads | Open a storage chest beside a minion (`hub.minion_text`) | The chest's contents are not added to the minion's storage |
| Supercraft maximum | ✖ in front of an ingredient you lack | Open a recipe you cannot craft and hover Supercraft (`hub.supercraft`) | The card does not name the missing ingredient |
| Players in each hub | Already connected! | Open the Hub Selector in a hub and hover your own hub (`hub.hub_occupancy`) | The hub you stand in is not marked |
| Shop history | Whether the line names an item just as its slot does | Buy one thing from an NPC, then run /sbu shops (`hub.npc_shop`) | The list says cost not read for that item |
| Fairy Souls | SOUL! You found a Fairy Soul! / You have already found that Fairy Soul! | Click one new and one old Fairy Soul (`world.fairy_souls`) | A found soul stays marked |
| Area guide | Copper Mine, Golemheart Mine, Iron Mine, Piglin's Den, Redstone Caverns, Southern Reaches | Walk through the Gold Mine and the Deep Caverns (`mining.deep_caverns`) | The way there does not end when you arrive |
| Races and parkours | [NPC] Lift Operator: Venture down into the Lapis Quarry to unlock my Lift Menu! / the title Lift / areas Lapis Quarry, Redstone Caverns, Slimehill, Diamond Reserve | Go down the Deep Caverns and talk to the Lift Operator, best on a profile without the lift (`mining.deep_caverns`) | The descent guide does not start or stays on a layer |
| Chat name style (off) | A server line of one word and a colon, such as Word: text | With Chat format on, look for a server line that starts with one word and a colon (`hub.chat_format`) | The line is styled as a public chat message of a player called Word |

### Most active players, every week (61, 1 off by default)

| Feature | Text we expect | How to check | If it is wrong |
| --- | --- | --- | --- |
| City Project | Cost lines such as 1.5k Coal or 8x Enchanted Pork | Open the current City Project at Elizabeth and compare every cost with the panel (`hub.city_project`) | Panel says a cost could not be read and leaves items out of the list |
| Museum donations | Museum ➜ Weapons, and (2/5) in front on later pages | Open each category of Your Museum, one second page and one search sign (`hub.museum`) | No missing donations beside the page, no suggestions on its search sign |
| Museum donations | Names and lore of armor sets, donated and not | Open Armor Sets in the Museum (`hub.museum`) | Sets are left out of or wrong in the missing list |
| Profile viewer | You currently own 1,234 <type> Essence in the essence menus, never recorded | Open a menu that lists your essence, then look at the net worth rows (`hub.profile_networth`) | Essence is missing from your net worth |
| Bits and Booster Cookie | 23 hours, 59 minutes, then 59 minutes, under Cookie Buff in the tab footer (recorded only with days) | Press Tab on the last day of a Booster Cookie and compare the time left (`hub.hud`) | The reminder a day or an hour before the Booster Cookie ends is missing or early |
| Clock and events | Harvest Feast runs Early Autumn 1 to Late Autumn 31 | Compare the Harvest Feast timer with the in-game calendar (`hub.hud`) | The event timer counts to the wrong day |
| Active pet and level | Autopet and summon messages with the star of a favourite pet | Make a pet a favourite, then let Autopet equip it and read the chat (`hub.hud`) | The pet card keeps the old pet until the tab list updates |
| Spooky Festival | 1 Green, 0 Purple (1 pts.) after Your Candy: (the start is proven) | Pick up candy in the festival, then press Tab (`hub.spooky`) | No candy count or points during the festival |
| Clock and events | All day: Traveling Zoo (04h 36m 05s) in the month page less than some hours ahead (form of the festival lines) | Open Early Summer or Early Winter less than five hours before the zoo and hover day 1 (`hub.calendar_notes`) | No Legendary pet under day 1 shortly before a zoo |
| Auction price check | Cost: 9,000 coins on Confirm Purchase | Click a Buy It Now item, open Confirm Purchase and cancel (`hub.auction`) | No price comparison on the confirm screen |
| Auction listing price | Duration clock beyond 6 Hours, singular, mixed days and hours, comma fees and classic auctions | Open Create BIN Auction, set 1 day, 3 days and 7 days. Check a custom time and Create Auction too. Submit nothing (`hub.auction`) | Time fee missing from listing proceeds and sign |
| Auction deals | Bids: 1 bid | Set the filter to Auctions Only and hover one with bids (`hub.ah_browser`) | No bid count on the row |
| Auction deals | Filtered: and what you searched for | Search for bow in the Auctions Browser (`hub.ah_browser`) | The page does not show or restore the typed search |
| Island chests | SKYBLOCK GUEST | Visit another player's island (`hub.island_chests`) | A visited island counts as your own |
| Lost items | Icons in Create BIN Auction and Manage Auctions carry the id of the item itself | Put an item in Create BIN Auction, close it and run /sbu find with its name (`hub.lost_items`) | A listed item says last seen with you |
| Lost items | The sale line names an item just as its tooltip does, with reforge and stars | Sell one reforged item to an NPC, run /sbu find with its name, buy it back (`hub.lost_items`) | The item says last seen, not sold to an NPC |
| Wardrobe | Slot 9: Empty / Slot 14: Locked | Open /wardrobe with an empty and a locked slot (`hub.wardrobe`) | The dye colour decides instead, so little breaks |
| Sack key | Materials of a recipe page as F7 takes them (no recipe page is recorded) | In a recipe page, hover a material and press F7 (`hub.sack_craft`) | F7 on a material asks for the wrong amount or does nothing |
| Supercraft loss guard | The Supercraft button of a recipe page and its amount (reference mods only, no recipe page with it is recorded) | Open a recipe page with a Supercraft button and hover it while recording (`hub.sack_craft`) | No loss line and no stopped click on a losing craft |
| Command and warp shortcuts | The server has no command of its own named /b or /e (then ours stays out) | Type /b 1 and /e 1 (`hub.chat`) | /b 3 or /e 2 does something else than open the page |
| Rare drops and restarts | [Important] This server will restart soon: Scheduled Reboot | Stay on a server until it announces its restart (`hub.chat`) | No alert before a server restarts |
| Quests and chapters | The page of one chapter (its tasks, and how a done one is marked) and the page Completed Quests | Type /chapters bayou, click a chapter with some tasks done, then /quests and Completed Quests (`hub.quests`) | The step keeps asking to open the chapter, or a done task stays open until /sbu quests next |
| Chat filter | Your inventory is full! / [VIP] Player1 has sent you a trade request. | Fill your inventory, and let somebody ask you for a trade (`hub.trade`) | A warning could be filtered away |
| Shopping list | Supercraft in slot 32 of a recipe page, with the ingredient lines | Open a recipe with Supercraft and set an amount (`hub.supercraft_plan`) | Craft goals and the most you can craft are missing |
| Exp Sharing | No pet in slot, the name of a locked slot, and the star of a favourite pet: ⭐ [Lvl 100] Mosquito | Open Pets, then Exp Sharing, with a favourite pet in one slot and one slot empty (`hub.exp_share`) | The panel says Unreadable slot |
| Wrong pet still out | Every Autopet trigger but a fishing hook, an area entered, a slayer quest and a slayer boss (skill XP, combat, a kill, a dungeon floor) | Hover every rule on the Autopet page while recording (`hub.autopet`) | Two rules with the same such trigger are not named |
| Shorter chat messages | View Stash as a menu title | Type /viewstash with something in your stash (`hub.stash_summary`) | The stash reminder does not clear |
| Reforge advice | 5,000 Coins on the reforge button | Put a sword into the Blacksmith and hover the button (`hub.reforge`) | No reforge cost |
| Reforge advice | Stats of the 32 new reforges | Hover an item with one of them and compare the numbers (`hub.reforge`) | Wrong advice between two reforges |
| Fame rank | Bits Shop as a menu title | Open the Bits page of the Community Shop (`hub.fame`) | No fame lines in Elizabeth's Bits menu |
| Fame rank | 12,000/20k and 900,000/1.5M | Open /boostercookie at a low Fame Rank (`hub.fame`) | The bundled rank ladder is used instead |
| Etherwarp preview, Hand and item size | Ability: Ether Transmission SNEAK RIGHT CLICK on a held Aspect of the Void | Hold an Aspect of the Void with Etherwarp and hover it, then spend your mana and aim (`hub.etherwarp`) | No Mana warning on the landing mark, no hand movement for sneak abilities |
| Fairy Souls | +10 SkyBlock XP (Fairy Souls) in the action bar when Tia takes five | Hand five souls to Tia and read the action bar (`world.fairy_souls`) | Ready for Tia keeps counting the souls she took until the Fairy Souls task is looked at again |
| Slayer reminders | Menu 'Zombie Slayer LVL Rewards' with 'Click to claim rewards!' | Open Boss Leveling Rewards with a reward unclaimed (`combat.slayer_start`) | Unclaimed slayer rewards are not marked |
| Slayer level | Lock line in a tier's lore, 'Requires ...' or 'Slay Sven Packmaster IV!' | Open a boss at Maddox that still has a locked tier (`combat.slayer_start`) | The panel recommends a tier the player has not unlocked |
| Boss highlight | [Lv393] Voidgloom Seraph II 12M/12M❤ over Player1's SLAYER BOSS | Fight your own slayer boss and check that its health shows on the slayer card (`combat.slayer_fight`) | No boss card, box, health or time to kill |
| Guides for new players | [NPC] Ike: when he talks, and his two lines before he takes you on: You heard what Michael said about Mob Types? / Then go talk to him, bro. | Talk to Ike in the Spider's Den (`combat.new_mob_types`) | The guide step Talk to Ike waits for /sbu guides next, or is ticked by his question before the talk with Michael |
| New mob types | The /mobtypes menu: its title, the 25 names, gray dye for an open type, Click to claim on a waiting one | After talking to Ike open /mobtypes and hover an open, a claimed and a waiting type (`combat.new_mob_types`) | No panel, no (new) on mobs and no row for rewards to claim. Should gray dye mean claimed, the count in SkyBlock Leveling does not fit and it stays silent |
| Mining events | The event's name and time in the boss bar | Stand in the Dwarven Mines during an event (`mining.commissions`) | The styled boss bar shows no separate time or value |
| Mining events | ⚑ The 2X Powder event starts in 20 seconds! | Be in the Dwarven Mines when an event starts (`mining.commissions`) | No notice 20 seconds before a mining event |
| Mining events | ✯ A Fallen Star has crashed at Royal Mines! ... / Find the Powder Ghast near the Forge Basin! | Stay in the Dwarven Mines until one appears (`mining.commissions`) | No alert for a Fallen Star or a Powder Ghast |
| Pickaxe ability | Pickobulus: Available, 45s, or a cooldown over a minute | Turn on the Pickaxe Ability tab widget and use the ability once (`mining.commissions`) | The ability card falls back to our own timer |
| HotM perks | Tokens Spent: 9 / Tier 7 / 1,234 Mithril Powder | Open every page of the Heart of the Mountain (`mining.hotm`) | Spent tokens, tier or a perk price are missing |
| Daily commission bonus | The bonus is for the first 4 commissions of a day and starts again at midnight New York time | Finish five commissions in a day and compare the HotM XP or powder of each (`mining.commission_calls`) | A wrong Daily bonus row on the Mining card |
| Commissions menu | The last lore line of a started commission ends with its percent, 45% (a reference reads only 0%) | Open the Commissions menu with a half finished commission (`mining.commission_calls`) | No progress on the books in the Commissions menu |
| Hunting Box | Syphon 2 more to level up! | Open the Hunting Box with a shard that is not maxed (`foraging.hunting`) | Ready mark and shards to the next level are missing |
| Attribute levels | +1 Arthropod Ruler Attribute (Level 1) - 2 more to upgrade! | Syphon one shard (`foraging.attributes`) | Levels stay old until the menu is opened again |
| Park quests | How many logs each quest asks for | Read each quest giver's chat and compare with the card (`foraging.park_quests`) | Card counts to a wrong number of logs |
| Park quests | Mole Problems | Talk to Molbert in the Park (`foraging.park_quests`) | Last quest of the Park is never recognised |
| Park quests | ✖ Into the Woods | On a profile without the Park, open SkyBlock Leveling, Tasks, Story (`foraging.park_quests`) | Quest card does not know the Park quest is still open |
| Visitor shopping list | Wheat x2 (Missing) in the offer lore | Open a visitor whose items you lack (`garden.visitors`) | Single missing items are not marked, own stock is still compared |
| Garden level | Earn Garden experience by as the first lore line of the Garden icon in the SkyBlock Menu | Open the SkyBlock Menu in the Garden and hover the Garden icon (`garden.level_stereo`) | Garden XP is not read from that one menu (Desk and Garden Levels are proven) |
| Chat | 10 and one icon glyph above the hotbar | Fight with stacking armor and look above the hotbar: no small box with a number (`crimson.armor_stacks`) | A small stat still pops up above the hotbar, or something that matters is hidden there |
| Rabbit collection | COMMON RABBIT to SPECIAL RABBIT in the lore of a rabbit | Open a page of Hoppity's Collection in /cf (`events.hoppity_collection`) | Opening the collection does not store rabbits by rarity |
| Hoppity eggs | The Egglocator's first particle is within 5 blocks of the eyes, and the trail is 6 or more long | Use the Egglocator in spring while recording and see one Egg mark (`events.hoppity_locator`) | No Egg mark after using the Egglocator |
| Chocolate Factory upgrades | The next level's rate in an employee's lore, such as +10 Chocolate per second | Open /cf and hover an employee that is not maxed (`events.chocolate_factory`) | The gain of an upgrade is estimated from fixed numbers |
| everyday.bank | A profile without a co-op opens the same bank menus and lines under one title (only a co-op is recorded) | Open the bank, Deposit Coins and Bank Upgrades on a solo profile while recording (`events.bank_interest`) | No reminder before interest and no lines in the bank menu |
| Potion timers | Currently Active: 35 (on the /effects filter icon) | Open /effects with a God Potion on: one God Potion row, not 35 (`events.effects`) | Ended effects stay until their time is up |
| Potion timers | You have a God Potion active! 1 Day, 3 Hours (only 4 days was seen, one number) | Press Tab with a God Potion on, best on its last two days (`events.effects`) | The God Potion shows too little time, or Off |
| Off and done marks | Click to enable! and Click to disable! on the effects in Toggle Potion Effects (recorded on other switches) | Open /effects, then Toggle Potion Effects, with one effect switched off (`events.effects`) | Effects that are off get no red background |
| Accessory Power (off) | Your Tuning Points: 126 | Talk to Maxwell and open Stats Tuning (`hub.tuning`) | The number of tuning points stays unknown |

### Regulars of one activity (232, 10 off by default)

| Feature | Text we expect | How to check | If it is wrong |
| --- | --- | --- | --- |
| Shiny Pigs | A Shiny Pig lives 90 seconds (wiki) | Let one pig run out alone and compare the countdown (`hub.shiny_pigs`) | The countdown is off for your first pig |
| Enchanted Clock | Greenhouse, and the longer names (Fann, Kat, The Forge) | Open the Enchanted Clock with the Greenhouse unlocked (`hub.enchanted_clock`) | The Greenhouse boost gets no own name on the card |
| Your drop chances | The name a mob dies with is its name in the drop table, such as Ghost | Kill ten Ghosts and hover Sorrow in /sbu log (`hub.drop_odds`) | The collection log says nothing about your kills |
| Tia's 9f relays | 9f Network Relay / [NPC] Tia the Fairy: ✆ The next relay is in the castle ruins! / Hear! / Done! | Do one relay job for Tia (`hub.tia_relays`) | No relay card and no chip order |
| Profile viewer | Fishing Bag as the menu title, and page numbers such as (1/2) on Fishing and Potion Bag | Open the Fishing Bag and every page of the Potion Bag, then compare the net worth (`hub.profile_networth`) | The items of that bag are missing from your net worth |
| Clock and events | Year of the Seal in year 534, Year of the Witch in year 536, each again after 12 years | Compare with the in-game calendar in those years (`hub.hud`) | The year event is announced in the wrong year |
| Weather | Ends In: 4m 12s / Next: Blizzard III in 22m | Turn on the Weather widget in /tab, if there is one, and read it (`hub.tab_widgets`) | No countdown and no next weather |
| Great Spook helper | Fear: 50 below Stats in the tab list | During the Great Spook, turn on Stats in /tab and look at the tab list (`hub.great_spook`) | Your Fear is missing on the Great Spook card |
| Carnival helper | Catch a Fish, centred, when the round ends | Finish one round of Catch a Fish (`hub.carnival`) | A fishing round ends late on the card |
| Carnival helper | Zombie Shootout game complete / CARNIVAL GOALS COMPLETE | Finish a Carnival goal (`hub.carnival`) | Finished goals are only noticed in the goals menu |
| Answer NPCs with a key | Select an option: then one choice a line, each behind an arrow | Talk to a Carnival game's NPC while it is open (`hub.carnival`) | No prompt card or yes key at the Carnival |
| Carnival perk planner | Costs per tier from the NotEnoughUpdates data; names and tier counts are proven | Compare the costs of a few tiers in two shops (`hub.carnival_perks`) | Tokens left are wrong until the shop's own price is read |
| Carnival perk planner | UNLOCKED in the lore of a finished Carnival perk (read so in essence shops) | Hover a finished perk in a Carnival perk shop (`hub.carnival_perks`) | A finished perk still asks for its last tier |
| Carnival perk planner | 150 Carnival Tokens, alone or after Cost:, in the lore of a perk with tiers left | Open one of the six Carnival perk shops and hover a perk with tiers left (`hub.carnival_perks`) | The next tier's price falls back to the bundled list, a perk that is not in it stays out |
| Clock and events | What Oringo asks for each Legendary pet, from the wiki; the order is also SkyHanni's | Compare Oringo's shop with the calendar note during a zoo (`hub.calendar_notes`) | A wrong price under the calendar icon |
| Auction alerts | Bid of 1,000,000 coins placed for Hyperion! / then Bidder: [VIP+] Player1 in its lore | Bid on an auction, then open it again (`hub.auction`) | Your bid is not noted, or does not count as leading |
| Auction alerts | You have been outbid! or Status: Ended! on an auction in Your Bids | Open Your Bids while somebody has outbid you (`hub.auction`) | No orange mark on an auction somebody outbid you on, no green one on an ended auction |
| Coins per hour | You purchased <item> for <n> coins! at the Auction House | Buy any Buy It Now item with the Purse card on (`hub.ah_browser`) | A purchase there still lowers the Purse card |
| Auction deals | Can buy in: 5s | Hover a listing that is a few seconds old (`hub.ah_browser`) | A new listing shows as ready to buy |
| Bazaar order check | The sell side only: title Confirm Sell Offer, button Sell Offer, line Selling: 64x Coal (BtrBz; the buy side is recorded) | Set up a sell offer at a tenth of the price, up to its confirm page (`hub.order_guard`) | No question before a mistyped sell offer (never a wrong one) |
| Cheaper enchanted books | The first lore line of Buy Instantly on a book page is its name and level, "Legion V" (only seen on other products) | Open an ultimate book in the Bazaar and hover Buy Instantly while recording (`hub.bulk_sell`) | No "Combine books" card beside a book |
| Lost items | Confirm Donation and Salvage Items show the item itself, which is then gone from the inventory | Donate or salvage one item, then run /sbu find with its name (`hub.lost_items`) | The item says last seen, not donated or salvaged |
| Storage search | Small Backpack ✦ (Slot #9) | Open a backpack whose title has a star, then search in /sbu storage (`hub.storage-search`) | A starred backpack is missing from the storage browser |
| Storage search | Personal Vault with nothing in it stays without any item for a second | Empty the vault, close it, then search its last item (`hub.storage-search`) | An emptied vault keeps its old items in storage search |
| Storage search | Title of the Huntaxe's own menu; only the word Huntaxe is known, from SkyOcean | Open your Huntaxe's own menu while recording, then search for the absorbed weapon (`hub.hunting-tools`) | The weapon absorbed by the Huntaxe is not found in /sbu storage |
| Compactors and Deletors | (1/2) Personal Farming Compactor and the line ENABLED under an item | Open the compactor of one skill, look at every page, then hover it (`hub.compactor`) | The compactor of a skill keeps saying Open it once, or No enabled items seen |
| Bazaar price graph | Titles of stat pages other than Flat Bonuses and Additive Buffs | Open /stats, click a stat and open every page behind it (`hub.menus`) | Bazaar cards open beside a stats page |
| Enchantment tooltips | Hover of an item in chat (/show): first line is the item's name | Hover an item that somebody shows in chat with /show (`hub.tooltips`) | The tooltip of an item shown in chat stays unchanged |
| Slot labels | Click to enable! as the last lore line of a line that is off in a tab widget's settings | Open the settings of one tab widget with /tab and switch a line off (`hub.tooltips`) | Lines that are off get no cross in the widget settings, lines that are on keep their tick |
| Ability cooldowns | Item lore in a dungeon shows the full cooldown, not the one already shortened for a Mage | As Mage compare an ability's Cooldown line in the run with the one in the Hub (`hub.abilities`) | A Mage's ability timers end too early |
| Command and warp shortcuts | /warp trees, foraging, canyon, spring, deeper, mound, dragon and sepulture | Type each /warp once (`hub.chat`) | A completed or short command answers with an unknown destination |
| Area guide | Launch pads, portals and people that lead to each island, and what they ask for | Type a warp to an island you lack and follow the line (`hub.chat`) | The line ends beside the pad, or names a wrong condition |
| Command and warp shortcuts | /atoll, /torrhus and /springs warp there | Type /atoll, /torrhus and /springs once each (`hub.chat`) | Short commands for the newest islands fail |
| Command and warp shortcuts | Where each Travel Scroll comes from, and which warps need none | Type a warp you have not unlocked and compare with the Fast Travel menu (`hub.chat`) | A refused warp sends the player to the wrong quest, NPC or recipe |
| Command suggestions | Friend request from [VIP] Name | Get a friend request, then type /f accept and a space (`hub.party_commands`) | The name of a new request is missing after /f accept |
| Command suggestions | Rows of /g list, names split at a dot (our examples are put together) | Type /g list, then a guild command and a space (`hub.party_commands`) | Guild names are missing after /g kick and the like |
| Warp suggestions | You haven't unlocked this fast travel destination! | Type a warp you have not unlocked (`hub.warp_lore`) | A locked warp keeps being suggested |
| Area guide | /warp safari works | Type /warp safari (`hub.areas`) | /sbu area names a warp that does not exist |
| Trade value | 1.5M coins or 250,000 coins as the name of a coin item | Put coins into a trade, then cancel it (`hub.trade`) | Coins are missing from the value of a trade |
| Minion planner | What a harvest brings: Sven and Copper (no source, not ranked), Cod, Salmon, Tropical Fish, Pufferfish, Squid, Sponge, Sunflower, Slime and Magma Cube | Empty one, come back after a day and compare with /sbu minions (`hub.minion_planner`) | Wrong coins a day for these minions |
| Buy Alchemy and Carpentry | Crafting a Flawless gemstone gives Carpentry XP by the common rule, 3% of what an NPC pays for its ingredients | Craft one Flawless gemstone at a Crafting Table and look at the XP (`hub.skill_buyer`) | The crafts under Craft one first give no XP, or stand there although they do |
| Buy Alchemy and Carpentry | Enchanted Cookie is not ranked: no usable source for its Alchemy XP and what an NPC pays for Adrenaline VI. Absorption VI, Rabbit III and Healing III have one source for the price | Brew three with an Enchanted Cookie and Glowstone Dust while recording, take them out and sell them to an NPC (`hub.skill_buyer`) | A brew that may be the cheapest is missing |
| Inferno Minion | Rates of Chili, Vertex, Reaper Pepper and Apex, taken from the wiki | Collect a minion with Hypergolic fuel after a day and compare (`hub.inferno_minion`) | Wrong estimate |
| Experiment profit | Superpairs (...), Chronomatron (...), Experimentation Table, You claimed the ... rewards! | Play one round of each experiment (`hub.experiment_profit`) | No experiment profit and no board marks |
| Exp Sharing | Exp Sharing pet menu and its slots | Open Exp Sharing in the Pets menu with a pet in a slot (`hub.exp_share`) | The shared XP line is missing |
| Wrong pet still out | You are not in the Garden. (the wiki names the exceptions, nobody has shown a line of them in the menu) | Give an Autopet rule two exceptions, not in two different islands, and hover it on the Autopet page (`hub.autopet`) | A rule whose exceptions cancel each other out is not named |
| Wasted pet items | All Skills Growth Boost, All Skills Growth Super-Boost, Cretan Urn or Hephaestus Urn behind "Held Item:" | Hover a level 100 pet that holds an All Skills boost or an urn in /pets (`hub.kat_upgrade`) | No note that the item does nothing on a maxed pet |
| Pet leveling profit | EXP Per Day, Will take, coins and bits on the confirm button | Open Fann's Training Slot menu (`hub.fann`) | No Fann card |
| Stats Tuning | Strength: 34 in a template's lore (another menu writes +334 Intelligence) | Open Stats Tuning and hover a Load button (`hub.tuning`) | Templates show no points |
| Accessory helper | Which accessories take an enrichment (Spider Artifact, Tarantula Talisman, Red Claw Artifact) | Try an enrichment on one the card names (`hub.accessories`) | The enrichment advice names an accessory that takes none |
| Power Stones | Click to select power! / Combat level required: XXV | Open Accessory Bag Thaumaturgy and hover a power you can pick and one you cannot (`hub.power_stones`) | A power that can be chosen reads as not chosen; a missing level goes unnoticed |
| NPC shop profit | Premium Safari Tickets: 0, - Basic: 1, Pelts: 815, Your Tokens: 2,136 on an icon of the open shop | Open the Safari Manager's Ticket Exchange and Tony's shop and hover a trade (`hub.npc_shop`) | No count beside the trade |
| Stonks Auction | Stonks Auction page and its bid lines | Open the Stonks Auction and compare rank and bid (`hub.stonks`) | The rank and bid estimate are missing |
| Fame rank | Fame ranks above the one we recorded | Open the Community Shop on a profile with a high rank (`hub.fame`) | Wrong fame to the next rank |
| Your XP beside level costs | A price such as 45 Exp Levels in the Enchanting Table and the Anvil (only Apply Cost was recorded) | Hover an enchantment in the Enchanting Table (`hub.anvil`) | Your own level is not shown under the price |
| Slot labels | The name of the middle slot of an idle Brewing Stand | Open an idle Brewing Stand and hover its middle slot (`hub.brewing`) | An idle stand may show the brewing panel |
| Slot labels | A time in the name of the Brewing Stand's progress slot, such as 12s | Hover the middle slot of a Brewing Stand while it brews (`hub.brewing`) | No time on the slot and no brewing panel |
| Slayer reminders | There is no reception in here! / Seems like it's not picking up! | Call Maddox somewhere without reception (`combat.slayer_start`) | A failed call to Maddox is not noticed |
| Slayer level | LVL MAXED OUT / Max level reached in Boss Leveling Rewards | Open Boss Leveling Rewards of a slayer at its highest level (`combat.slayer_start`) | Nothing much: 'Current LVL: 9' is the fallback |
| Slayer tracker | Selected Drop, then None, on the RNG Meter button | Reset an RNG drop and look at the RNG Meter button at Maddox (`combat.slayer_start`) | The empty meter is only noticed once its own page is opened |
| Answer NPCs with a key | ✆ Maddox ✆ (any caller other than Hoppity) | Let any contact call you on the Abiphone, such as Maddox after a boss (`combat.slayer_fight`) | The key prompt for a call does not name the caller (contacts other than Hoppity) |
| Zealot tracker | RARE DROP! Summoning Eye (+208 Magic Find) | Get a Summoning Eye from a special Zealot (`combat.zealots`) | Eyes are not counted |
| Superior Dragon | ☬ Player1 placed a Summoning Eye! (6/8) | Stand at the altar while others place eyes (`combat.dragon`) | Other players' eyes are not named |
| Dragon profit | Under Area: The End: Dragon: (Wise), Dragon spawned!, Egg respawning! | Stay for one dragon in The End with the Area widget on (`combat.dragon`) | Someone who joins late gets no dragon name or fight card |
| Draconic Altar | 25/40/35/20 essence per dragon piece, double for Superior, +10 for Holy, 60 for Aspect of the Dragons; bonus odds 45% | Sacrifice one dragon piece and compare the essence with the tooltip (`combat.combat_sacrifice`) | Card and tooltip promise the wrong essence or profit until the first own sacrifice |
| Dragon profit | 10 or 5 Dragon Essence for a dragon | Fight one dragon and note the essence in the sack message (`combat.dragon_profit`) | Profit is a little wrong |
| Area bosses | Protector: Resting, Dormant, Awakening, Imminent or Summoned (Agitated and Disturbed are proven) | Keep the tab list's Area widget on in The End until a Protector rises (`combat.protector`) | Wrong or missing stage on the Bosses card |
| Arachne fight | [BOSS] Arachne: With your sacrifice. / A befitting welcome! | Stand at the altar from placement until Arachne appears, for a Crystal and a Calling (`combat.arachne`) | The countdown runs out and the fight clock starts from her body instead |
| Lobby presents | You found a present! (3/40), the words between a and present are not known | Click a present in a Hypixel lobby in December (`combat.lobby_presents`) | Nothing appears after a find |
| Lobby presents | Places from SkyHanni-REPO are the ones of December 2026 in all 18 lobbies | Find one present in a lobby and follow the marks to the next two (`combat.lobby_presents`) | Marks stand where no present is |
| Blaze daggers | ⓆⓊⒶⓏⒾⒾ 10M❤ with CRYSTAL ♨8 under it, exact form of the demon tags | Fight an Inferno Demonlord until it splits (`combat.blaze`) | No box and no dagger advice while the demons fight |
| Blaze daggers | Burning Vengeance strikes six seconds after the first fire hit | Hit a fire shield of the Inferno Demonlord with the fire dagger, swap shields and watch for the second strike (`combat.blaze`) | The countdown ends too early or too late |
| Fire pillars | 3s 2 hits, counting down to 1s 1 hit (only 8 hits is known) | Hit a fire pillar until it breaks (`combat.blaze`) | A pillar that is nearly destroyed loses its warning |
| Riftstalker Bloodfiend | Bloodfiend III 312/1,800❤ under or over Player1's SLAYER BOSS | Fight a Riftstalker Bloodfiend (`combat.vampire`) | Vampire fight shows no boss health |
| Sven pups | Alpha Chief Pup (before 0.28: Sven Pup) on the pup's name tag | Fight a tier III or IV Sven to half health and note a pup's name tag (`combat.sven`) | No Pups row and no line when the last pup dies |
| Bestiary | Ghost 21: 29,614/40,000 in the tab list, with other mobs | Turn on the Bestiary tab widget and kill one mob type (`combat.bestiary`) | The Bestiary card stays empty until the menu is opened |
| Trevor's hunt | Time Left: 4m 12s | Take a hunt with the Trapper tab widget on (`combat.trevor`) | The hunt card has no time left |
| Barn clues | Places of the 23 treasures (his words are proven) | Do one Treasure Hunter round (`combat.barn_clues`) | Mark at the wrong place |
| Fishing bait | Selected Bait: Fish Bait in rod lore | Hover your rod with bait selected (`fishing.cast`) | Falls back to the bait shown in hotbar slot 9 |
| Fishing card | From stash: Wheat x64 (an amount behind the name is a guess) | Pick up several of one fishing item from the stash while fishing (`fishing.fish_profit`) | Items picked up from the stash count as a catch |
| Fishing card | Clay or Clay Ball in the hover of a [Sacks] message | Fish up clay with a Fishing Sack and hover the sack message (`fishing.fish_profit`) | Clay that goes into a sack is missing from the profit |
| Ready to fish check | Fishing Speed in the Stats widget keeps rising above the island cap | Show Fishing Speed in the Stats widget and cast in the Hub with 170 or more (`fishing.ready_gear`) | No tip about wasted Fishing Speed from the tab list |
| Fishing notices | Automatically picked up the Chumcap Bucket you left back there! | Place a Chumcap Bucket and walk away until it returns (`fishing.chumcap`) | No notice that the bucket came back |
| Catches per area | Drop chances, taken from the wiki | Not shown in the game: compare many catches (`fishing.treasure`) | Wrong odds on the card |
| Barn fishing timer | You have reached your Sea Creature limit! (the exact words are unknown) | Let sea creatures pile up until the game says no (`fishing.festival`) | The own cap is not learned, the default stays |
| Trophy Fish | Novice Trophy Fisher / Caught 0 / 15 / Fillet Trophy Fish | Talk to Odger and open his menus (`fishing.trophy`) | No rank progress beside Odger's menu |
| Rare creature highlights | 14 sea creatures take no damage in their first five seconds (Feesh calls its number not fully exact) | Hit a fresh Thunder and note when the first damage lands (`fishing.fishing_cues`) | A wrong immune countdown |
| Slugfish timer | A Slugfish needs the bobber 20 s in lava, 10 s with a level 100 Slug | Reel bites just after 20 s and note the first Slugfish (`fishing.fishing_cues`) | The timer says a bite counts too early or too late |
| Trophy Frogs | Ribery gives 8, 16, 32 and 64 Lotus for a Common Frog, and so on | Compare the Lotus on a frog with Ribery's trade (`fishing.trophy_frogs`) | A wrong Lotus number on the tooltip |
| Fishing hotspots | Chance of <name> Shard, Trophy Chance or Trophy Fish Chance | Stand at a shard hotspot and at a Crimson Isle hotspot (`fishing.hotspots`) | The hotspot is marked without its bonus |
| Crystal Nucleus | ✖ Not Placed for a crystal that is held | Find one crystal in the Crystal Hollows, do not place it, and press Tab (`mining.hollows`) | The crystal counts as missing until placed |
| Mining speed goals | Gem strengths since 0.27.3: Ruby 2,500, Topaz 3,500, Jasper, Onyx, Aquamarine, Citrine and Peridot 4,000 | Compare the shown ticks with the time a gem block takes (`mining.mine-breakpoints`) | Mining ticks and next breakpoint are wrong for these gems |
| Mining speed goals | The Precision Mining spot is worth 1.3 times Mining Speed, and not yet in the tab list | With the perk, compare the break time on the spot with the card (`mining.mine-precision`) | The ticks on the precision spot are wrong |
| Mineshaft pity | A menu title with Pity in it | Type /pity in the Glacite Tunnels (`mining.glacite`) | The pity menu is not read, only the tab line |
| Glacite Tunnels map | Places of Dulin, Lissandra, Dr. Stone and the Fossil Excavator | Walk to the four in the Glacite Tunnels and compare with the map (`mining.tunnels-map`) | Marks stand in the wrong place |
| Fetchur | [NPC] Fetchur: come back another time, maybe tmrw | Talk to Fetchur again after handing in the item (`mining.fetchur`) | The item stays open after it was handed in before the start |
| Fossil Muncher | The order of the fossils he wants | Ask the Fossil Muncher on two days in a row (`mining.fossil_muncher`) | Wrong next fossil |
| Mining weight | Mining LX / Max Skill level reached! / then the whole XP alone | Open Your Skills with Mining at 60 (`mining.mining_weight`) | A maxed miner gets no XP part in the Mining weight |
| Mining weight | Copper Ingot, Timite and Metal Heart in the collection menus | Open Mining and Rift Collections with these found (`mining.mining_weight`) | Three collections never count |
| Worms and Scathas | Name tag [Lv5] Stoneworm or [Lv10] Scatha | Mine in the Crystal Hollows until a worm spawns (`mining.scatha`) | No alert when a worm or Scatha appears |
| Call key | Fred stands in the Abiphone as Fred, with Left-click to call! (only Queen Mismyla is recorded) | Open the Abiphone page that lists Fred while recording (`mining.commission_calls`) | The key and the Forge notice never name Fred |
| Call key | [NPC] Fred: ✆ All I hear is crackling, the signal is really bad down here. (scrambled letters are the real letters) | Call Fred deep in the mines until the signal is bad and record the chat (`mining.commission_calls`) | No redial after a bad signal |
| Fishing card | Coupons and Forest Essence of each contest bracket | Fish through one contest, claim it and count the coupons (`foraging.starlyn_contest`) | The fishing profit counts a contest too high or too low |
| Tree gifts | Desert Whispers x75 | Cut a tree in Torrhus Canyon (`foraging.foraging_tree_gifts`) | Desert Whispers are not counted |
| Tree gifts | You helped cut 100% of the Helix Tree. | Cut a Helix Tree in Torrhus Canyon (`foraging.foraging_tree_gifts`) | Helix Trees are not counted |
| Tree gifts | BONUS GIFT (2) | Cut trees on Galatea until one gives more than one bonus gift (`foraging.foraging_tree_gifts`) | Several bonus gifts count as one or the block is misread |
| Tree gifts | (0.1% - 0.4%) or (2) after a drop | Cut trees on Galatea until a gift shows a range or an amount (`foraging.foraging_tree_gifts`) | A drop with a range or an amount behind it is not counted |
| Tree timers and next tree | Tree Protection Order | Look at a tree with an order on Galatea (`foraging.foraging_tree_regrow`) | A tree with a new order can be the next one, and cutting it costs a fine |
| Coupon shops | Titles Agatha's Shop and Miria's Shop, Agatha's Coupon x20, 50 Safari Essence | Open Agatha's or Miria's shop and hover five offers, one with essence (`foraging.coupon_shop`) | No coins per coupon, wrong for offers with extra materials, or two cards at once |
| Clean tree cutting | Size and count of the flying blocks and axe sparks | Cut a tree on Galatea (`foraging.trees`) | Tree debris or axe sparks stay |
| Wood tracker | Fig Log, Mangrove Log and Helix Log in the sack hover | Cut Fig, Mangrove and Helix with sacks and hover the sack line (`foraging.trees`) | Wood per hour stays at zero on Galatea and Torrhus |
| Forest perks | 1,331 Forest Whispers or Desert Whispers / Tokens Spent: 9 / Tier 7 / a perk's Disabled line / the names of the other buttons | Open /hotf, hover the Heart, every button, a perk to level and a disabled one (`foraging.hotf`) | Costs, tokens or tier are missing, or a button counts as a perk |
| Moonglade Beacon | Name of the pause item in the beacon menu | Open the beacon, press pause and hover the item in both states (`foraging.beacon`) | Paused state of the beacon is wrong |
| Lasso timing | Hunting Toolkit as an item name | Hold the Hunting Toolkit (`foraging.hunting`) | Little: the item id is checked first |
| Hunting Box | Requires Hunting Level 15! | Open the Hunting Box with a shard you cannot syphon yet and hover it (`foraging.hunting`) | A locked shard counts as ready |
| Hunting Box | Query: hey | Search in the Hunting Box and hover the search button (`foraging.hunting`) | A search looks like a whole box and other shards are forgotten |
| Shard fusion | Where the Fusion Box puts its shards | Open the Fusion Box (`foraging.fusion`) | Shards in other slots get no count |
| Shard fusion | Confirm Fusion: the shard in the first lore line, the result in the middle, Required to fuse: 5 | Pick two shards in the Fusion Machine and hover all three icons in Confirm Fusion (`foraging.fusion`) | Profit, repeats and the fusion log are missing or name the wrong shard |
| Shard goals | Mobs and islands that drop a shard, from NotEnoughUpdates-REPO, not compared in play | Open the goal list, catch one shard it names and compare the mob and island (`foraging.shard-goals`) | A goal sends you to a mob that does not drop the shard |
| Daily Forest Lottery | Your Current Effect / ■ Gain +50 ☘ Mangrove Fortune. | Open /hotf and hover Lottery and Beekeeper (`foraging.lottery`) | Today's roll is unknown until the next new day |
| Honeyhives | Click to loot! and Refill in: 23m 10s over a hive | Loot a hive and compare the text over it with our label (`foraging.honeyhive`) | A hive whose block always looks empty follows our own estimate of 60 minutes |
| Glacite and Safari cold | The Cold line stands on the sidebar in the Icy Biome of the Safari | Stay in the Icy Biome for a minute, then leave it (`foraging.safari`) | No Cold on the Safari |
| Critter Safari | The start of the Safari has the biome hypixel:torrhus, and no critter lives there | Look at the Safari card at the start (`foraging.safari`) | The card names no biome beside critters near the start |
| Critter Safari | Hunter Luigi stands beside a Scrappy that eats Flavor-packed Fish, Jasper: Lush Lily Pad, Reeves: Wholesale Wheat | Feed each Scrappy the food named over it (`foraging.safari`) | The wrong food is named over a Scrappy |
| Critter Safari | The Sparkling icon before a name: SPARKLING Gimmiegold | Look at critters, also a Sparkling one (`foraging.safari`) | Critters are not marked, or Sparkling ones are missed |
| Visitor log | Slots of the last row are filled in an offer of a visitor who is not charmed | Open the offer of a charmed and of another visitor, then the Logbook (`garden.charmed`) | A visitor whose charm ended stays marked as charmed |
| Plot costs | Click to unlock! / ✖ Garden Level 7 | Open Configure Plots with enough Compost for a plot (`garden.arrive`) | A plot is marked locked instead of ready |
| Farming weight | Bestiary ➜ The Garden / Beetle VII | Open the Bestiary and click The Garden (`garden.farm`) | Pest kills stay missing in the farming weight |
| Menu focus | Composter menu titled Composter takes the 492 listed items (part of them derived from recipes, no page recorded) | Open the Composter and compare the bright items with the ones it accepts (`garden.composter`) | An item the Composter takes is dimmed, or one it refuses stays bright |
| Greenhouse layouts | Head names and places of the stands of 2 x 2 and 3 x 3 crops, also while they grow | Paste a layout with a Noctilume, Glasscorn or Snoozling, plant it and look whether its mark goes (`garden.greenhouse_layout`) | A planted crop stays marked as missing or gets a red box |
| Garden shops | SkyMart Farming Essentials, or any title that starts with SkyMart | Open one SkyMart category at the Garden Desk (`garden.garden_shops`) | No coins per Brass in SkyMart |
| Harvest Feast | Steps of the stew at 5, 25, 75, 150 and 250 Seasoning (wiki) | Compare the Seasoning row with Feast Chef Ted's menu during a feast (`garden.farm_events`) | The step alert and the 34/75 row name the wrong goal |
| Rare crop drops | Tiered Bonus: Feast (4/4) with a new chance on worn pieces (only 0/4 recorded) | Wear two to four farming pieces, farm, compare the row with the chance on the helmet (`garden.rare_crops`) | Armor drops/h is missing or too low |
| Contest rewards, Contest medal pace | Your score: 1,240,000 / GOLD (Top 5%): 123,000 | Open Your Contests at Jacob and hover a past contest (`garden.contest_rewards`) | No scores and medal limits from past contests |
| Garden shops | 25 Kernels as a price line in the Grand Bakery | Open the Grand Bakery of Feast Baker Scott during a Grand Feast (`garden.contest_planning`) | No card beside the Grand Bakery |
| Contest medal pace | Collected 8,264 / GOLD with 1,240,000 / ○ Wheat ◆ Top 1.5% | Farm in a Jacob's contest until the sidebar names a bracket, then press Tab (`garden.contest_medals`) | The medal card shows no pace, bracket or percentage |
| Next dungeon floor | +30,000 Catacombs Experience in the summary of a run | Finish a floor and read the summary card (`dungeons.next_floor`) | No clears left to the next floor |
| Next dungeon floor | Convert to Dungeon Item, Malik's menu title | Put a dragon armor piece in Malik's menu, do not convert (`dungeons.next_floor`) | No level check at Malik |
| Next dungeon floor | Skills: Catacombs 42: 12.3% in the dungeon tab list | Press Tab in a run and note the Skills line (`dungeons.next_floor`) | The level is known only after opening Dungeoneering |
| Catacombs RNG meter | Titles Catacombs (F1) RNG Meter or M7 RNG Meter, Selected Drop with the drop on the next line, 12,345/75,000, Stored Score: 1,234 | Open the Catacombs RNG Meter, then one floor with a selected drop and one without (`dungeons.dungeon_meter`) | The overview does not know the drop, its percent or the stored score |
| Catacombs RNG meter | Queued: MM The Catacombs, or how Master Mode is written there | Queue for a Master Mode floor with no RNG drop selected (`dungeons.dungeon_meter`) | No reminder while queueing for Master Mode |
| Spirit Bear | Sea Lantern lamps of the F4 arena on a ring of radius 28.5 to 29.8 | Kill Spirit mobs on F4 and compare the count with the lamps (`dungeons.spirit_bear`) | No kill count towards the Spirit Bear |
| Boss phases | Machine Gun Bow or Rapid Fire is ready to use! Press DROP to activate it! | Play a floor as Archer and note the ready line (`dungeons.one-card`) | No hint to use the Archer's ultimate |
| Rare dungeon rewards | A rare reward line: your own, and one of your party | Open a dungeon chest with a rare item (`dungeons.hub`) | No alert when a rare item drops from a chest |
| Croesus chests | Chests expire in 1d 4h | Open Croesus with an unopened run and look at its lore (`dungeons.hub`) | The expiry countdown starts when the run was first seen, so it is too late |
| Dungeon Party Finder | a requirement that ends in the needed class or dungeon level | Open the dungeon Party Finder with a group above your level (`dungeons.party_finder`) | Groups you cannot join are not dimmed |
| Dungeon Party Finder | The red line of a party above your Catacombs level, 'Requires ...' without the word Class | Open the dungeon Party Finder with a party above your Catacombs level and hover it (`dungeons.party_finder`) | Your Catacombs level is not learned from the list |
| Dungeon score | Each player's Bat gives a point, up to five; a first death costs 2 (Odin: always 1) | Compare the card's last score with Team Score after a run with a death or a Bat (`dungeons.run`) | The live score is one to four points off |
| Dungeon score | Speed points after the floor's time limit: one per 12 s (wiki); Skyblocker counts by share of the limit | Finish a run two minutes over the limit and compare the card's last score with Team Score (`dungeons.run`) | The live score is a few points off in slow runs, so S+ is called early or late |
| Blood room | You have failed to prove yourself... / You'll do. / Go, fight! | Clear a Blood room (`dungeons.run`) | Later Blood room waves start no timer |
| Mimic, Prince and Bat | Mimic Killed! / Mimic on the name tag | Kill the Mimic on Floor 6 or 7 without a party message (`dungeons.run`) | The Mimic bonus shows only after a party message |
| Dungeon teammates | Player1 was revived by Player2! | Revive a teammate in a dungeon (`dungeons.run`) | A revived teammate stays marked as a ghost |
| Personal secrets | Bat or Secret Bat on the name tag | Kill a secret bat and look at your own secret count (`dungeons.run`) | Bats are missing from your own secret count |
| Dungeon teammates | Ultimate: 17s or Ultimate: READY under a teammate in the tab list (only N/A was captured) | Open the tab list in a party run after a teammate used the ultimate (`dungeons.run`) | Ult ready and the seconds never show on the team card |
| Blood room | ﴾ <icon> The Watcher ﴿ on his name tag | Compare Mobs left with the mobs in the Blood room (`dungeons.blood_camp`) | Mobs left counts him as one more mob to kill |
| Crypts left | Crypts per room from Odin's list, such as 34 in Admin | Count the crypts in one room and compare with the card (`dungeons.blood_camp`) | The number of crypts left in a room is wrong |
| Boss phases | Wish is ready to use! Press DROP to activate it! | Play Healer and record the line when Wish is ready (`dungeons.boss_phases`) | A Healer gets no reminder that Wish is ready at the boss |
| Livid finder | [BOSS] Azure Livid: Wrong one! / [BOSS] Livid: Oh my shadows! / the health sign after Livid 7M | Fight Livid on Floor 5 and hit a wrong one once (`dungeons.livid`) | Little: the wool still decides and other lines start the fight |
| Dungeon map | The colour of a Fairy door on the map | Open the map in a run with a Fairy room and compare the doors (`dungeons.map`) | The Fairy door is drawn as a normal door |
| Dungeon map | White or green check drawn in the middle of the red Blood room on the map | Clear Blood and look at its square on the map (`dungeons.map`) | The Blood room never shows as cleared on the map |
| Dungeon map | 3/7 Secrets on the action bar: where it stands and what it shows in a room without secrets | Walk through three dungeon rooms, find one secret and compare the count on the map (`dungeons.map`) | The map and the room marks do not count what teammates found |
| Clean dungeon view | The item id JOURNAL_ENTRY on a dropped page | Walk past a Journal Entry page in a dungeon (`dungeons.cleanup`) | Journal pages on the floor stay visible |
| Clean dungeon view | What follows DAMAGE, ABILITY DAMAGE or DEFENSE on a healer orb | Play a run with a Healer who drops orbs (`dungeons.cleanup`) | Healer orbs stay visible |
| Dungeon room name | Blue terracotta in a roof corner of 1x2, 1x3, 1x4 and 2x2 rooms (Odin takes one fixed way without looking) | Enter a long room and a 2x2 and check that the marks sit on real secrets (`dungeons.room-marks`) | Secret marks and lines in long and square rooms stand mirrored or are missing |
| Class milestone | Healer Milestone ❶: You have healed ..., the ending "this run!", and a time such as 1m 7s after "so far!" | Play Healer until the first milestone (`dungeons.class_milestone`) | A Healer sees no step, or the time is missing |
| Class milestone | Damage and healing needed per step and floor | Compare the next target on the card with the next milestone line (`dungeons.class_milestone`) | The next target on the card is wrong |
| Dungeon quiz | The real spiders and dragons in the two "which is not" questions | Meet a "does not spawn" or "not a dragon" question in Quiz (`dungeons.puzzles`) | The question stays unsure instead of answered |
| Blaze puzzle | Player1 killed a Blaze in the wrong order! | Fail the Blaze puzzle once (`dungeons.puzzles`) | The Blaze puzzle is not marked as failed from chat |
| Three Weirdos | It isn't in my chest / Mira is truthful / Evan lies and similar (18 are known) | Do a Three Weirdos room and talk to all three (`dungeons.puzzles`) | Only sentences outside the 18 known ones stay unsolved |
| F7 boss timers | [BOSS] Necron: I'm afraid, your journey ends now. | Stay until Necron drops and see if the timer ends then (`dungeons.terminals`) | No countdown to Necron's drop |
| F7 boss timers | [BOSS] Necron: Finally, I heard so much about you. / [BOSS] Storm: At least my son died by your hands. | Kill Storm and reach Necron on Floor 7 (`dungeons.terminals`) | The Necron start timer does not begin |
| Starts With terminal | What starts with: 'A'? with nothing in front of the item names | Open a Starts With terminal on Floor 7 (`dungeons.terminals`) | The Starts With terminal is not solved |
| Target and lights devices | Emerald and blue terracotta plates of Target Practice, levers of Lights On | Do both devices on Floor 7 (`dungeons.devices`) | No target or lever is marked |
| Fire Freeze Staff | 3 seconds from [BOSS] The Professor: Oh? You found my Guardians' one weakness? to the cast (the two sources disagree: 3 or 5.7 s) | Play F3 or M3 with a Fire Freeze Staff and cast on the cue (`dungeons.professor`) | The cue comes seconds too early and the Professor is not frozen |
| F3 Guardians | Healthy, Reinforced, Laser or Chaos before Guardian 1.2M❤ on the name tag | Fight the four Guardians on Floor 3 (`dungeons.professor`) | The whole Guardian card and its Hold and Kill calls stay empty |
| Volcano and Gusher | ERUPTING in the Volcano tab line | Be on the Crimson Isle during an eruption (`crimson.volcano`) | An eruption is not called |
| Crimson minibosses | The area name in the sidebar at each miniboss | Stand at each Crimson miniboss and read the sidebar zone (`crimson.minibosses`) | The timer names or marks the wrong boss spot |
| Ability areas | Active pet Frost, Glacial or Subzero Wisp | Summon a Wisp pet and fight (`crimson.healing_pool`) | No ring around the healing pool |
| Matriarch pearls | The cubs line in plural, and Heavy Pearl heads by skin | Look at every pearl pile in the Belly and leave through the Lair (`crimson.matriarch`) | No pearl marks or no count in the Belly |
| Rescue missions | A circled S, B or D before Rescue Mission (A and C are known) | Open the Rescue page with an S, B or D mission (`crimson.rescue`) | The card misses the tier and its route |
| Faction quests | Sidebar area 'Community Center' or 'Dragontail' at the Town Board | Stand at your faction's Town Board (`crimson.crimson-quests`) | The guide to the Town Board does not notice the arrival |
| Dojo tests | As you leave the Dojo, Master Tao's protection dissipates. | Walk out of the Dojo during a test (`crimson.dojo`) | A run left early stays on the card |
| Dojo tests | Dojo or Dojo Arena as the area name | Look at the sidebar during a Dojo test (`crimson.dojo`) | Card and guides stop while in the arena |
| Dojo tests | Points: -10 (below zero) and Time: 1m 30s (over a minute) | Play the Test of Force and one long test (`crimson.dojo`) | Dojo card shows no points or time in that moment |
| Kuudra keys | Key cost lore: Enchanted Mycelium x2 / Nether Star x2 | Open your Emissary and hover every Kuudra key (`crimson.kuudra_keys`) | The key card shows no material or the wrong cost |
| Kuudra supplies | Place a supply chest here! / COMPLETE! | Carry two supplies and finish one build pile in Kuudra (`crimson.kuudra`) | Open drop spots and finished piles are not noticed |
| Kuudra profit | Titles Vesuvius and Kuudra - Infernal, the tier in the run list, the coloured stars on a chest item | Open Vesuvius and two paid chests (`crimson.kuudra_profit`) | No profit, a wrong tier or no salvage hint |
| Rift time | THE RIFT IS COLLAPSING! | Let the Rift time run out once (`rift.time`) | No alert at the end of a visit |
| Volt strikes | Three Volt head skins, name tag Volt, 12 s charge | Hit a Volt in the Dreadfarm and watch the ring and countdown (`rift.crux_tags`) | No warning before a lightning strike |
| Shy warning | Shy as a name, and I'm ugly! :( / Eek! / Don't look at me! / Look away! | Look at a Shy (`rift.shy`) | No mark on a Shy and no warning when it steals time |
| Enigma Souls | You have found 31/52 Souls in the Rift Dimension! | Collect an Enigma Soul (`rift.guide`) | The soul count comes only from the menu |
| Rift Guide | ✔ Visit the Wizard / 3/4 (75%) / the chapter names | Open the Rift Guide and every chapter (`rift.guide`) | The guide card is empty or leads nowhere |
| Rift Guide | Rift Guide task lore such as 'Talk to <name>' or 'Visit the <place>' | Open an unfinished Rift Guide chapter (`rift.guide`) | A Rift Guide task gets no place to lead to |
| Rift time | Minimum Rift Time: Black Lagoon 4:00, West Village and Mirrorverse 3:00, Village Plaza 8:00, Living Cave 5:00, Mountaintop 9:00 | Walk into a zone with little time left and compare the number (`rift.rift_buttons`) | A wrong hint about how much time a zone needs |
| McGrubber burgers | An orb with Rift Time gives 25 Motes and 40 more for each burger | Pick up an orb and compare with Consumable Items (`rift.vermin`) | A wrong burger count until the menu or a Grubber Stacks line was read |
| Larvas and Odonatas | The heads of the larva and the Odonata | Hold a Larva Hook, then an Empty Odonata Bottle in the Wyld Woods (`rift.creatures`) | No marks with the hook or bottle in hand |
| Bacte fight | ﴾ [Lv10] Bacte 800/1,000 ﴿, and the growth and kill zone lines | Fight Bacte (`rift.bacte`) | No phase or health on the Bacte card |
| Dance room | It's happening! | Start the Dance Room (`rift.dance`) | The first step may start late |
| Kloon hacking | Hacking / Hacked Terminal Color Picker / the colour word in its lore / You've set the color of this terminal to RED! | Hack one Kloon terminal (`rift.kloon`) | Hacking help or terminal marks do not appear |
| Timite mining | Purple panes mean Obsolite; Highlite recipe costs | Let one Timite evolve and open the Highlite recipe (`rift.timite`) | Wrong evolve time or craftable count |
| Motes orbs | The particles of a flying Motes orb: how many, and how high | Watch a Motes orb fly in the Rift with the box on (`rift.motes_orbs`) | Orbs are not marked or the box sits at the wrong height |
| Ubik's Cube | The Split or Steal menu and its wait line | Play Ubik's Cube once and click it again (`rift.ubik`) | The two hour timer does not start |
| Gift tracker | The green sign over a player you have not gifted; SkyHanni names it but only uses the red one | Hold a gift in a crowd and look for signs over players (`events.gifts`) | A wrong tick stays on a player |
| Share rare Diana mobs | [SBO] Took 12s to kill the Minos Inquisitor! and other mods' lines | Stay in a party with an SBO or SkyHanni user during Diana (`events.diana`) | A shared mob's mark stays until it runs out |
| Diana's burrows | Ancestral Spade and Archaic Spade (Deific is proven) | Hold each spade (`events.diana`) | The spade is not recognised by name |
| Diana's burrows | A spade cast shows no particles at all at a low /pq setting | Turn the particle setting down with /pq, cast the spade a few times far from any burrow, then set /pq extreme and cast again (`events.diana_spade`) | The hint to raise the particle setting does not come, or comes without a reason |
| Diana's burrows | You dug out a Griffin Burrow! (1/4), Poof! You have cleared your griffin burrows!, ☠ You were killed by Minos Hunter. | Dig one chain, clear the burrows and die once (`events.diana_chains`) | Burrow marks and chains stay or vanish wrongly |
| Diana odds | Chances of the creatures, taken from the wiki | Not shown in the game: compare many burrows (`events.diana_rates`) | Wrong odds |
| Diana odds | Magic Find and Tracking in the stats widget of the tab list | Turn Magic Find and Tracking on in the tab list (`events.diana_rates`) | Diana odds and your drop chances ask for the stats menu |
| Diana gear advice | Equip: [Lvl 100] Griffin, Held Item: Four-Eyed Fish, a rule with Griffin Burrow or Mythological Mob | Open the Autopet menu with a Griffin rule (`events.diana_gear`) | The Griffin rule is reported as missing |
| Diana gear advice | Names on the Tracking page: Brain Food, Voidgloom Seraph, Beastslayer's Codex, Future Calories Talisman, Diana's Bookshelf; on Magic Find: Four-leaf Clover, Necron's Ladder, Diana's Bookshelf | Open Tracking, Flat Bonuses in your stats and compare the card (`events.diana_sources`) | A source you have is listed as still missing |
| Diana profit | Wow! You dug out 1,000 coins! | Dig treasure burrows (`events.diana_loot`) | Coins are missing in Diana profit |
| Time Tower | Your Time Tower has deactivated! | Let a Time Tower charge run out (`events.hoppity`) | The end of a charge is not noticed until the menu is read |
| Hoppity eggs | Island names in Find 15 unique egg locations in ...: only the Deep Caverns are seen, Galatea may be Moonglade Marsh | Open Hoppity's Collection on each page, then Fast Travel (`events.hoppity_warps`) | No egg count on that island's warp |
| Chocolate Factory upgrades | +2.2x (Time Tower) in Chocolate Production while the tower runs | Start the Time Tower and reopen /cf (`events.chocolate_factory`) | The tower's boost is counted into the normal rate |
| everyday.bank | Which islands take no purse coins on a death, and that a cookie or a Piggy Bank saves them (guides only) | Die with some coins in the purse, without a cookie, and read the chat line (`events.bank_interest`) | A warning about lost coins where none are lost, or none where they are |
| Jerry's Workshop | Island closes in: 1h | Press Tab in Jerry's Workshop (`events.winter`) | No closing reminder |
| Island Beacon | The beacon's tier line in the Beacon menu | Open the Beacon on your island (`events.beacon`) | The beacon tier is not shown |
| Potion timers | Your Pest Repellent effect has expired! | Let an effect run out (`events.effects`) | The end comes from the timer only |
| Before Derpy | Manage Auctions pages with "Ends in: 4d" on running auctions (reference mods only) | Open every page of Manage Auctions with a running auction while recording (`events.derpy_ready`) | The line before Derpy leaves out or miscounts your open auctions |
| Century party and cake | The colour leaves the invitation's lore as soon as the player was clicked (SkyHanni also reads the PARTY! chat line) | Click a marked player with the invitation and look at the card (`events.century_guests`) | A colour you already have stays on the card and its players stay marked |
| RNG meter drop choice | Click to select! and the selected padded pair on non-slayer meters | Open a floor, Nucleus, corpse and experiment meter with a selection (`items.meter_choice`) | A choice or the whole ranking is missing |
| Thin whip trails (off) | The dust a Soul Whip sends | Turn it on and use a Soul Whip (`hub.fish_flay_effects`) | Whip trails stay as thick as before |
| Player list cards (off) | Dungeon Player1: ... in the tab list | Open the tab list in a dungeon (`hub.tab_widgets`) | The Dungeon party group card never appears; the Party card does |
| Fire Sale (off) | Starts in: 12m 30s / 2d 4h | Look at the Fire Sales tab section in the hour before a sale (`hub.fire_sale`) | The start time of a Fire Sale is missing in the last hour |
| Chat filter (off) | The same lines for Pickobulus, Maniac Miner and the other pickaxe abilities (only Mining Speed Boost is known) | Turn on the pickaxe ability category and use Pickobulus (`hub.chat`) | Those lines stay in chat with the category on |
| Player tags (off) | [179] [MVP+] Name <badge>: hi, what stands between the name and the colon | Tag an Ironman player and read their next public message (`hub.player_tags`) | A tagged player has no tag in chat |
| Minion storage (off) | A placed minion is an armor stand with a head at the place that was clicked | Turn labels on, open a minion, close it, then pick it up (`hub.minion_labels`) | The label goes away or stays after the minion was picked up |
| Arachne fight (off) | ... placed an Arachne's Calling! (1/4) to (3/4) | Watch four Callings being placed (`combat.arachne_chat`) | Other players' first three Callings are not hidden (quiet_outside) |
| Treasure chests (off) | minecraft:block.chest.open, pitch 1, at the middle of the chest | Mute both chest sounds and open three powder chests (`mining.hollows-chest-sounds`) | The opening chord starts before it is muted |
| Hollows gem veins (off) | 5,338 vein blocks from an old list | Mine for a while in the Precursor Remnants and compare (`mining.hollows-veins`) | Marks on places without a vein |
| Chat filter (off) | Follow the arrows! and Follow the arrows to find the treasure! (do both exist?) | Dig a treasure burrow with Diana (`events.diana_loot`) | One spade line stays in chat |

### Rare or end-game (85, 6 off by default)

| Feature | Text we expect | How to check | If it is wrong |
| --- | --- | --- | --- |
| Witches Stew | Witches Stew menu title | Open the Witches Stew menu (`hub.witch_stew`) | No stew help |
| Potion timers | A name with Jyrre in it in /effects and the tab list | Drink a Refined Bottle of Jyrre and open /effects (`hub.calendar_notes`) | The bottle's hour stands there twice |
| Island NPCs | the location line with a negative coordinate | Hover an NPC in the menu whose location has a negative number (`hub.island_npcs`) | That NPC gets no mark on Stranded |
| George or auction | Sell for 2,000 coins | Show George a pet at Pet Care (`hub.menus`) | No advice beside George's offer |
| Item details | Price paid: 100,000,000 Coins on a Midas' Sword or Staff | Hover a Midas' Sword or Staff (`hub.item_details`) | No line about the way to the full bonus |
| Wiki lookup | Wheat (1/10) | Press the wiki key on an item with a counter in its name (`hub.search`) | A wrong wiki page name |
| Ability cooldowns | Gravity Storm plays entity.enderman.teleport, pitch 0.619, volume 1 | Cast Gravity Storm once and look at the cooldown card and the ring (`hub.abilities`) | No timer, and the Gyro area never turns grey |
| Fire Freeze Staff | -500 Mana (Freeze) in the action bar | Use the Fire Freeze Staff (`hub.abilities`) | The cast is not confirmed, the item use still starts it |
| Ability cooldowns, Etherwarp preview | Mana Cost: 50% of max | Click an ability that costs half your mana without enough mana (`hub.abilities`) | The cost counts as zero: a click starts the timer even when the ability did not fire |
| Ragnarock Axe | +100 Strength in the ability lore | Hover a Ragnarock Axe (`hub.abilities`) | The gained Strength is not shown |
| Answer NPCs with a key | [Accept], [Confirm], [Answer] / [Decline], [Cancel] | Answer a chat prompt with buttons other than YES and NO (`hub.chat`) | The yes and no keys do not know these buttons; clicking still works |
| Answer NPCs with a key | Words such as coins, buy or sell near a prompt | Meet a chat prompt that costs coins (`hub.chat`) | A paid prompt is accepted with one key press instead of two |
| Command and warp shortcuts, Warp suggestions | /warp wasteland, /warp scarleton and /warp dragontail | Type /wasteland, /scarleton and /dragontail (`hub.chat`) | The short command or the suggested warp answers with an error |
| Warp suggestions | Scroll crafted from ..., Scrolls drops from ..., Scroll found on ..., Island is closed until Winter | Open the island pages of Fast Travel without all scrolls (`hub.warp_lore`) | A locked warp counts as unlocked |
| Inferno Minion | Inferno Minion Fuel / Speed multiplier: 10x / Specialty: Blaze Rod | Open a fuelled Inferno Minion (`hub.inferno_minion`) | The fuel is not recognised |
| Stonks Auction | ▶ EVERYONE ELSE - Stock of Stonks x1 | Open the Stonks Auction while it runs and hover the bid item (`hub.stonks`) | The reward for everyone outside the brackets is not shown |
| Stonks Auction | Your current position: None | Open the Stonks Auction before bidding (`hub.stonks`) | Having no bid is not told apart from an unreadable position |
| Ironman and Bingo icons | A sun icon after a Stranded player's name | Look at the tab list with a Stranded player in it (`hub.profile_icons`) | No icon for Stranded |
| Slayer minibosses | Follower Soul and Primal Soul from Tier IV on | Do a Tier IV or V Wolf quest and see whether every miniboss gets an outline (`combat.slayer_fight`) | No alert and no outline for these two |
| Boss highlight | Conjoined Brood V 2.4M❤ on the name tag of the Tier V spider boss | Fight a Tarantula Broodfather Tier V (`combat.slayer_fight`) | The Tier V spider is not known as a slayer boss |
| Boss highlight | Vulnerable (2s) 1 03:18 above Packmaster Soul | Fight a Tier V Wolf boss and see whether Time left stays on the card (`combat.slayer_fight`) | No time left on the slayer card in a Tier V Wolf fight |
| Wrong Slayer quest | Restless Cave as an area name | Start a wolf quest and stand in the Restless Cave on Galatea (`combat.slayer_wrong`) | A wolf quest there is called the wrong area |
| Arachne fight | Arachne is bored with your feeble attempt! | Let an Arachne fight run past ten minutes (`combat.arachne`) | The fight card stays until the time limit |
| Healing Melon reminder | Healing, Juicy and Luscious Healing Melon heal 7, 9 and 12 hearts | Eat one melon of each kind in the Rift and note the hearts (`combat.vampire`) | The heal hint comes at the wrong health |
| Shuriken markers | Star glyph on the name tag of a mob hit by a shuriken | Hit a slayer boss with an Extremely Real Shuriken (`combat.shuriken`) | The mob keeps saying No shuriken after the hit |
| Summons | Player1's Tank Zombie 2.1M | Summon a necromancy mob (`combat.summons`) | Summons are not counted |
| Barn clues | '[NPC] Treasure Hunter: ✆ ...' and '[NPC] Hungry Hiker: ✆ ...' when called by phone | Call the Treasure Hunter or Hungry Hiker with an Abiphone (`combat.barn_clues`) | No clue from a phone call; talking to the NPC still works |
| Sea creature collection | The Sea Emperor arises from the depths. (caught in the Hub) | Catch a Sea Emperor in the Hub, if it still exists (`fishing.rare`) | That catch is not counted |
| Rare creature highlights, Sea creature fights | Lord Jawbus takes no damage at 60, 40 and 20 percent until his followers, first seen within 8 blocks, are dead | Bring Lord Jawbus below 60% health and kill his followers (`fishing.fishing_cues`) | The shield is announced at the wrong health, or its end is wrong |
| Slugfish timer | The quest line keeps its cross until the reward is claimed | Take the Slugfish quest, catch it and look at the tab list before handing it in (`fishing.fishing_cues`) | The timer stays or leaves too early during the quest |
| Nessie and Puddle Jumper | RIBBIT / COME AND GET ME! / Wow! You caught me! / Wow! You're a master jumper! Here's a bonus; on me! | Catch a Puddle Jumper on the Lotus Atoll and finish the ride (`fishing.creature_routes`) | No hop or wait call, and the route does not end by itself |
| Short catch messages | Woah! A Double Hook! | Fish until a double hook (`fishing.compact_catch`) | This wording is not counted as a double hook |
| Charge bottles | Charge: 18,500/50,000 | Hover a Thunder in a Bottle that is charging (`fishing.charge_bottle`) | Falls back to the item's own data |
| Crystal Hollows pass | A bought pass lasts 6 hours of real time (wiki only) | Buy a pass, note the time and see when the game ends it (`mining.hollows-pass`) | The time left is wrong and the reminder comes too early or too late |
| Crystal Hollows pass | Your pass to the Crystal Hollows will expire in 1 minute (Coleweight, Minecraft 1.8.9) | Stay in the Crystal Hollows until a bought pass runs out and record the last minute (`mining.hollows-pass`) | The pass countdown is not corrected by the game's own warning |
| Fossil Muncher | [NPC] Fossil Muncher: mmm quite tasty. / You received +25,000 Glacite Powder and +100 Fossil Essence! | Hand a fossil to the Fossil Muncher (`mining.fossil_muncher`) | The day is not ticked off as done |
| Dark Monoliths | MONOLITH! line with the powder symbol of today, and the Rock the Fish wording | Right-click a Dark Monolith (`mining.monolith`) | The reward is shown as unknown text instead of counted |
| Tree gifts | ◆ Fading White Rune I | Cut trees until a gift holds a rune (`foraging.foraging_tree_gifts`) | A rune from a Tree Gift is not counted |
| Shard fusion | PURE REPTILE and what follows it | Fuse reptile shards until the line shows (`foraging.fusion`) | Pure Reptile count stays at zero |
| Attribute levels | Nature Elemental is now enabled! | Switch one attribute off and on in /attributemenu (`foraging.attributes`) | Switched-off state stays old until the menu is opened |
| Daily Forest Lottery | Honeyhives refill 20% faster. | Have the Beekeeper perk and wait for a new SkyBlock day (`foraging.lottery`) | Beekeeper row stays empty |
| Critter Capsules | Catch line of a Masterful capsule | Catch a critter with a Masterful Critter Capsule (`foraging.capsule`) | Capsule card does not count the catch |
| Critter Safari | A capsule can hit the Doomspiral 6.7 seconds after it appears, and about 5 seconds after it got enraged | Summon the Doomspiral and throw when it says Catch now (`foraging.safari`) | Catch now shows too early or too late |
| Voter's Badge progress | Mayor entries with Times Visited and Offers Accepted in the Visitor's Logbook | Open every Logbook page after serving a mayor (`garden.visitors`) | Badge history may need offers or acceptance chat to fill in |
| DNA Analyzer solver | Phantomleaf DNA, DNA Strand | Open the DNA Analyzer for a crop (`garden.dna_analyzer`) | No swap hints in the DNA Analyzer |
| Garden shops | InfiniVacuum™ as a cost | Open Pesthunter's Wares and hover the vacuums (`garden.garden_shops`) | A Pesthunter trade that costs a vacuum has no value |
| Races and parkours | PRECURSOR RUINS RACE 00:05.443, and the item that cancels a race | Run one Dungeon Hub race (`dungeons.races`) | The race and its time are not seen |
| Blessings | [NPC] Wizard: Granted your team a Blessing of Wisdom I | Get a blessing from the Wizard in a dungeon (`dungeons.run`) | One blessing is missing until the tab list shows it |
| Secret found sound | This chest is locked! | Click a locked chest in a dungeon (`dungeons.secret-chime`) | Nothing if the line is always 'That chest is locked!' |
| Dungeon quiz | The puzzle's tab mark goes from ✖ back to ✦ after Architect's First Draft | Fail a puzzle, use Architect's First Draft and watch the tab list (`dungeons.puzzles`) | The solver stays off when the room is opened again |
| Dungeon quiz | The Gold Mine soul question, and whether 61 minions, 273 souls, Hub 80 and Deep Caverns 21 are still answers | Meet the Gold Mine question in a Quiz room (`dungeons.puzzles`) | No answer is marked for that question |
| Dungeon quiz | How a vote is written, other than "Player1 thinks the answer is ⓐ" | Vote in a Quiz room with a teammate (`dungeons.puzzles`) | A wrong vote by a teammate gets no warning |
| M7 relics | Ids ending in _KING_RELIC and the cauldron or anvil each goes to | Carry one relic to its cauldron on M7 (`dungeons.relics`) | No beam on the cauldron and no time |
| M7 dragons | Flame particles and statue places before each dragon | Watch two dragons spawn on M7 (`dungeons.m7_dragons`) | No timer or box before a dragon appears |
| M7 relics | Where each relic appears | Look at the relic marks after Necron in M7 (`dungeons.m7_dragons`) | Marks stay on a relic that is gone or stand in the wrong place |
| M7 dragons | [BOSS] Wither King: Oh, this one hurts! / I have more of those. / My soul is disposable. | Kill a dragon at its statue in M7 (`dungeons.m7_dragons`) | A counted kill may be called missed |
| Ashfang fight | ☠ You were killed by Ashfang. (the form is known, not with this name) | Die to Ashfang once (`crimson.ashfang`) | A lost fight is not closed at once |
| Ability areas | Casting Spell: Ichor Pool! | Cast Ichor Pool with a Hollow Wand while looking away from your feet (`crimson.ichor_pool`) | No ring, or a ring beside the pool |
| Dojo tests | -10 pts on a zombie that costs points | Play the Test of Force and look at a zombie that costs points (`crimson.dojo`) | Force guide marks zombies that cost points as good ones |
| Kuudra overview | Crates 178 ticks after the start line, building 102 after the thanks, swallowed 35 ticks after the title 1 | Watch the short waits on the card in one Kuudra run, best as the stunner (`crimson.kuudra_stunner`) | A countdown on the Kuudra card ends too early or too late |
| Kuudra overview | You purchased Human Cannonball! and the titles 3, 2, 1; the three pods | Buy Human Cannonball in a tier 3 or higher Kuudra run and break a pod (`crimson.kuudra_stunner`) | No swallow countdown for the stunner, or a mark beside the pod |
| Kuudra overview | Looks like Kuudra has re-emerged! It's time to shoot him with the Ballista! | Play Kuudra Basic or Hot to the end (`crimson.kuudra-overview`) | Fire the Ballista then comes only from the 100% line |
| Answer NPCs with a key | Queue again for Kuudra? [Requeue] | Finish a Kuudra run (`crimson.kuudra`) | No key prompt for a requeue |
| Kuudra pearl throws | Standing places from Skyblocker | Stand on each spot in one Kuudra run (`crimson.kuudra`) | Marks off by a few blocks |
| Kuudra danger | Name tag Dropship | Look at a dropship in a tier 3 or higher Kuudra run (`crimson.kuudra`) | No dropship warning |
| Share mana used | Used Extreme Focus! (1200 Mana), maybe with a comma or an icon | Use an End Stone Sword beside a teammate in Kuudra (`crimson.kuudra_supply_times`) | No party line on the Share key |
| Rift Guide | The combo in the Rift's action bar | Build a combo on Rift mobs (`rift.guide`) | The Rift combo is not read |
| Kloon hacking | Places of the terminals (none known yet) | Hack each terminal once (`rift.kloon`) | No marks for terminals until the player finds them |
| Sun Gecko | The chat line and the sidebar line around a modifier name | Fight the Sun Gecko with one modifier on (`rift.gecko`) | No modifiers or damage timer on the card |
| Gift tracker | 2x Cryopowder Shard / Cryopowder Shard x2 inside a gift line | Open gifts until a reward shows an amount (`events.gifts`) | A stacked reward is valued as one item |
| Diana gear advice | Grants +15 Tracking on Griffin Burrows. | Hover a Golden Fleece (`events.diana_gear`) | Tracking of the cloak is missing |
| Diana gear advice | You enter combat. | Open Autopet with a Griffin rule for entering combat (`events.diana_gear`) | The hint for a second Griffin stays although the rule exists |
| Diana gear advice | Flat Bonuses with Group By Category on: one item per category with lines like +19 Combat Skill | Turn Group By Category on in Magic Find, Flat Bonuses and compare the card (`events.diana_sources`) | Everything is listed as still missing |
| Diana profit | WOW! Player1 found a Mythological Dye #7! | See a Mythological Dye drop (`events.diana_loot`) | The dye is missing in Diana loot |
| Diana profit | WOW! You just dug out Myth the Fish! | Dig until Myth the Fish drops (`events.diana_loot`) | The drop is missing in Diana loot |
| Rabbit collection | HOPPITY'S HUNT You found a rabbit (SPECIAL)! | Find a Special rabbit in Hoppity's Hunt (`events.hoppity_collection`) | A Special rabbit is not counted |
| NPC shop profit | You can't afford this upgrade! at Lukas the Aquarist | Open Lukas the Aquarist's shop with few Fishy Treats (`events.fishy_treats`) | Items you cannot pay for are missing on the card |
| Bingo Card | "Reach 500 Health.", "Obtain 50 Fairy Souls.", "Obtain 25 unique Minions." (public resource and wiki) | On a Bingo profile open /bingo and hover such a goal while recording (`events.bingo`) | No progress such as 342/500 beside these goals |
| Bingo Card | Panes "Column #2" and "Diagonal", INCOMPLETE, "5 Bingo Points", "Progress to Goblin Slayer V: 45.2%" (wiki only) | On a Bingo profile open /bingo and hover a row, a column, the diagonal and a community goal, also one you never helped with, while recording (`events.bingo`) | No nearest bonus on the Bingo card |
| Keep dye out of my eyes (off) | The particle that Sludge, Spirit and Spooky dye give off | Turn it on and wear one of the three dyes in first person (`hub.own_view`) | The particles stay in front of your eyes |
| Fire Sale (off) | A stock without k, such as 1,234/2000 | Look at the tab list during a sale of fewer than 1,000 items (`hub.fire_sale`) | A small sale shows no stock |
| Carries (off) |  - 500k coins | Give a customer coins in a trade (`combat.carry_tracker`) | Coins you give back in a trade stay counted as paid |
| Quiet Slayer fights (off) | The game's own wolf sounds in a Wolf fight | Mute wolf sounds and fight a Wolf boss (`combat.slayer_cleanup`) | Wolf sounds stay loud |
| Hide far Sludges (off) | The name Sludge and the commission Sludge Slayer: 12% | Turn it on in the Jungle with and without the commission (`mining.sludge_crowd`) | Sludges are not thinned out, or also during the commission |
| Kuudra overview (off) | Alex recovered a Fuel Cell and charged the Ballista! (40%) | Turn on Who did what and finish one Kuudra run (`crimson.kuudra_stunner`) | Fuel is missing after the run |

## When something is settled

Fix or relabel the pattern, then drop its key: `python tools/playtest/unproven.py --settle <key>`. The keys are in
[unproven.tsv](audits/2026-12-24/text/unproven.tsv). A later audit adds its rows with `--add` and drops proven ones with `--settled`.
