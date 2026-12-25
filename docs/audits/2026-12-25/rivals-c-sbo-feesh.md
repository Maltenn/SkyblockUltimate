# SBO and Feesh commits since 2026-11-20 (#1496)

All 438 SBO commits (up to `bea53ca1`) and 53 Feesh commits (up to `f277525`), so nobody has to read them twice.
Next time start after these two.

Single rows were compared with our code. Grouped rows were judged by title and message only.

## Fixed here

- **Damage of other mods.** `✧ 3,7M ✧` and `✧3,7M✧` are read as 3.7M (`DamageSplash`).
- **Supercrafted claws.** Enchanted Ancient Claws you craft are no Diana drop (`world.diana_loot`).
- **Crown coins on Ironman.** They are never profit where prices are NPC prices (`world.diana_loot`, `world.diana_history`).
- **Chain end.** Of several found burrows near the last step only the closest gets the chain end color and step (`world.diana_burrows`).
- **Burrow message filter.** It also hides the Mythos Fragment line and mobs that went back to their burrow.

## Open

Nothing. `96c1a1be` and `1bdc38dc` were settled in [part G](rivals-g-sbo-feesh-jun-nov.md).

## New features, not built

- Portal blocker (SBO): stops you from walking into the Rift or Spider's Den portal during Diana.
  **Left out:** it interferes with walking.
- Fire Freeze countdown above Inquisitor, King Minos and Sphinx (SBO, still a test there).
  **We have it:** `world.diana_info.freeze`.
- Archfiend Helmet card: what was doubled and deleted per year, with prices (SBO).
  **Built (#1504):** `everyday.helmet_ledger`.
- Players near a rare mob fade instead of hiding (SBO). Ours hides them.
  **Built (#1504):** `world.diana_rare.players_look`.
- Hide the Sphinx question block after the answer (SBO).
  **Built (#1504):** `world.diana_sphinx.tidy`.
- Show only the Hub island, and keep Hub chunks cached (SBO).
- Box and tracer for every Diana mob (SBO Extra Highlight). Ours marks rare mobs.
  **Built (#1504):** `world.diana_rare.common`, an outline in plain sight without a line.
- Settings presets with a list of changes before loading (SBO).
  **We have it:** `/sbu pack` lists every change before Add.
- Party finder with requeue (SBO). It needs a server.

Left out on purpose: party commands that answer by themselves, resending refused messages, automatic damage and kill messages, and Fast AOTV, which SBO itself marks as "use at your own risk".

## SBO

| Commit | What | Verdict | Ours |
| --- | --- | --- | --- |
| `7759044a` | Lootshare: read damage splashes shortened by other mods | **fixed here** | `DamageSplash` rejected `✧ 3,7M ✧` and `✧3,7M✧`. It reads both now, so Lootshare damage and damage numbers work beside other mods |
| `c4450fb4` | Fix PortalBlocker typo, !pb alias, and minor PR #390 follow-ups | new feature, listed | Portal blocker |
| `603b1070` | Fixed failed build & removed debugging tools for the portal blocker | new feature, listed | Portal blocker |
| `12e321f1` | Extended the portal blocker to also include the portal to the Spider's den | new feature, listed | Portal blocker |
| `979f31cd` | Changed the cooldown on ChatMessageQueue to avoid forcing a 1.1s cooldown on every message | does not apply | No message queue |
| `400929d2` | Fixed the 'Woah slow down' when sending multiple messages like drop message, mob kill time, dealt damage | does not apply | We send one message per key press |
| `eb7d2950` | Persist Diana chains per profile and recover unassigned progress explicitly | had it already | Chains per profile |
| `a8e93e11` | Track lootshare by encounter and notify when the whole party qualifies | had it already | `PartyLoot` |
| `31fdc787` | Validate shared coordinates and limit damage reports to confirmed party shares | does not apply | Automatic party message |
| `c2371ec4` | Match critical splashes to melee attempts and trace damage diagnostics | had it already | `DamageShareBook` pairs one splash with one hit |
| `0c18f7c1` | Match Diana models to nametags and add optional remnant filters and box highlights | had it already | Dying mobs can be hidden (`performance.dead`) |
| `6db7a6aa` | Count rare mob streaks with unknown pets and include observed spawns | had it already | An unknown pet counts every mob |
| `82931aec` | Count Crown of Avarice gains with its HUD disabled and respect NPC-only prices | **fixed here** | Same fix as c851bb23. Crown gains with the card off: had it, the tracker runs without the HUD |
| `3b0787d6` | Keep nested local chat messages out of SBO server handlers | had it already | Our own lines never pass the server chat reader |
| `0f304cbf` | Use locale-independent formatting for party messages, profile stats and backup timestamps | had it already | Numbers do not follow the system language |
| `41f154c9` | The party finder accepts invites again after a join request. The invite is one message with a line break after the dash line, the ... | had it already | Multi-line party invite |
| `8875a8e2` | feat: fade players near rare mobs | had it already | Players near a rare mob can be hidden. Fading them: listed below |
| `81f3cad3` | Made !pb have an avg kill time too | had it already | Average kill time |
| `1db1cb41` | feat: keep burrow waypoints over restarts | had it already | Burrows and chains stay over a restart |
| `c851bb23` | Fixed CoA coins profit showing while on 'NPC only (Ironman)' | **fixed here** | `crown_coins_profit` no longer counts on a profile priced at the NPC (loot card and past events) |
| `a19f8f3f` | Made party commands work in the co-op chat too | does not apply | Party command |
| `8ce28c21` | SkyBlock check: use Hypixel's location packet instead of the scoreboard title | had it already | Location comes from the Mod API packet |
| `2462efb0` | Fixed hiding mobs tp message exclusive to mythic lynx and not all diana mobs | **fixed here** | Same line for every Diana mob, not only the lynx |
| `b2b83510` | Diana tracker: supercrafting Enchanted Ancient Claws no longer doubles the claw profit. "You Supercrafted Enchanted Ancient Claw ... | **fixed here** | `DianaLoot` counted supercrafted claws as drops. The craft now turns the counted claws over and the line that shows them is skipped |
| `b18df180` | Diana Stats: only a Griffin below the needed rarity skips the rare mob counters. Any other pet counts like an unknown one. ... | had it already | Only a known low Griffin skips a mob |
| `7257490c` | Fixed NumberUtil#formatNumber not using Locale#ROOT and resulting in '1 234' being used instead of '1,234' in some localization | had it already | Numbers do not follow the system language |
| `b653a8ff` | Fixed a disconnection due to trying to sending a message too big in chat, the message alrd appears client-side anyways | does not apply | Automatic party message |
| `ea595889` | Increased the timer for sending damage dealt to rare to avoid the 'wow slow down' | does not apply | No message queue |
| `f9753e7d` | Hides the lynx tp message | **fixed here** | The burrow filter also hides "strayed too far from it's burrow and has returned..." |
| `ce64ec7b` | Added a setting to prevent the user from accidently entering the rift during diana | new feature, listed | Portal blocker |
| `35e1cb00` | Rare Drops: a custom drop message that starts with RARE DROP! no longer counts as a new drop. SBO's own local messages go through ... | had it already | Our own lines never pass the server chat reader |
| `f6896cb4` | Archfiend helmet support and tracker | had it already | Helmet drops are counted by `HelmetDrops`. A separate tracker card: listed below |
| `12bc05a0` | cat highlight | had it already | `LynxMark` |
| `5457b301` | Diana Stats: the tab list pet is only read from a line with a pet level or No pet selected. When the pet widget ended a column ... | had it already | Unknown pet |
| `af74fbe8` | Diana Stats: the rare mob counters only trust a live pet read. Without Autopet, a summon line, the tab Pet widget or /pets the ... | had it already | Unknown pet |
| `6ce8d329` | Diana Stats: mobs since counts again with Autopet. A held item line like the Four-Eyed Fish made the profile pets newer than the ... | had it already | Unknown pet |
| `ecd37ec6` | Bestiary: no +0 rows for leveled mobs like [Lv315] Exalted Sphinx. The page of one mob also matched the Mythological Creatures ... | had it already | `BestiaryPatterns` reads leveled rows |
| `b2efa18f` | New Hub: the Hub bounds, burrow spots, surface and island chunks of the Hub after the Hypixel update, version 0.8.1-beta.6 | had it already | `HubBounds` holds the December Hub |
| `7869f29d` | Rare mobs: unknown pet handled in canSpawnWith so countMob keeps a nullable pet without the detekt CanBeNonNullable warning | had it already | Unknown pet |
| `1e22fc36` | Rare mobs and chat: Fire Freeze Timer (wip), Kill Timer Overlay, kill time split, mob died message, resend refused messages ... | had it already | SBO share and "died to party" formats and the `~tag` are read. Fire Freeze over Diana mobs: listed below. Resending: we never send by ourselves |
| `6dab7c6f` | Hide Messages: Diana spam split into Spade, Warping, Burrows and Burrow loot, each with its own messages to pick, since ... | new feature, listed | Finer hide list. Hiding the Sphinx question block: listed below |
| `9572c0ad` | Warp By Travel Time: Group Nearby Burrows uses travel times only when it is on, since 0.8.1-beta.5 | had it already | Learned travel times |
| `33179af9` | Add the Four-leaf Clover to the Diana guide Magic Find sources | had it already | Four-leaf Clover is in `diana_sources.csv` |
| `1bdc38dc` | Hide ambiguous own rare mob waypoints | does not apply | Part of their option to hide own marks, which we do not have |
| `86b308b3` | A party chat line sets isInParty, so a wrong not in a party state no longer drops party messages until the next party packet. It ... | does not apply | Automatic party message |
| `f3fa688e` | Correct Divine Gift in the Diana Guide | had it already | Divine Gift is in `diana_sources.csv` |
| `2897779b` | Track Crown of Greed and Hilt of Revelations with a full inventory | had it already | Crown of Greed and Hilt are counted from chat |
| `7256895a` | Keep Start burrows out of chain ends and speed up burrow guesses | **fixed here** | Same as aeea5387 |
| `7c757128` | Fix rare mob waypoints being removed by Hub bounds checks | had it already | Rare mob marks do not use the Hub bounds |
| `378028e7` | Only send queued party chat to the original party | does not apply | Automatic party message |
| `8057b620` | The Lootshare Damage Message is off by default and only goes to party chat while you are in a party. Reset in the presets only ... | does not apply | Automatic party message |
| `35644555` | Fix: Added a small delay to avoid spam message | does not apply | No message queue |
| `f2651f5b` | Fix: Damage sent in chat not always sending on mob's death | does not apply | Automatic party message |
| `3fbd361b` | Added rare mob damage dealt message in chat on mob's death | does not apply | Automatic party message |
| `d574eb92` | Warp By Travel Time: trips that come within 20 blocks of a rare mob aren't learned from | had it already | A trip near a rare mob is dropped, also on the way (tested) |
| `68488bee` | Made it more obvious that the CoA maxed out message can be clicked | does not apply | No clickable line |
| `402b6f04` | Past events count the CoA profit: Total Profit, Profit/h, the sorting and the details include it and the profit split chart has ... | had it already | Past events count crown coins when the setting asks for it |
| `2f0b260c` | The Diana tracker counts Ancient Claws right with auto compact in the sacks. Sack messages with removed items were skipped ... | had it already | Sack lines with removed items and auto compact |
| `96c1a1be` | A burrow isn't the chain end while an arrow guess is closer to the step | **fixed in part G** | A found burrow is not the end while an arrow guess is closer |
| `bc9542d4` | Warp By Travel Time: Don't Warp If Burrow Close also skips warps that land within 60 blocks | had it already | A warp needs a minimum gain |
| `8c3755b7` | Warp By Travel Time: the warp key warps when that is faster than flying, learned from your trips | had it already | Learned travel times |
| `b8654000` | CoA tracker counts maxed CoAs per tracker and shows them as CoAs maxed. The 1B message comes once when the tracked CoA reaches 1B ... | had it already | Maxed crowns per term, told once |
| `b45b344b` | Exclude Coins from Profit is removed. While a CoA that is not maxed is worn, dug, Four-Eyed Fish and Scavenger coins are not ... | had it already | Coins that go into a filling crown are kept apart |
| `2b12c071` | Loot tracker: the CoA line is called CoA Coins and its hover shows the coins leveled, the CoA profit and profit/h, in the new and ... | had it already | Crown coins row |
| `a4ba80d4` | Loot tracker: Crown of Avarice line with the coins leveled and the CoA profit. New setting Exclude CoA from Profit. The profit ... | had it already | Crown coins row |
| `4b89e463` | Mythological Dye: a lootshared dye (SUPER WOW! ... lootshared a Mythological Dye!) is tracked too, the prefix before WOW! and the ... | had it already | Lootshared dye in `DyePatterns` |
| `b01fc1bf` | Message Hider: the Follow the arrows rule matches the new text again. Diana spam also hides no burrow found, burrow defenders, ... | **fixed here** | The burrow filter missed "You dug out a Mythos Fragment!". Spade lines, Kill Combo and the `+1 item` sack line: had it |
| `9aa41df9` | Loot overlay: the CoA profit of the same tracker now counts in the profit, profit/h and profit/burrow come from that profit. Fast ... | had it already | Crown coins in profit are a setting |
| `aeea5387` | A start burrow never shows the chain end color | **fixed here** | A start burrow never takes the chain end: had it. New here: of several found burrows near the step only the closest is the end |
| `e4b952aa` | Arrow guess: no guess is dropped while the last arrow came 0.3 to 3 s after its dig, the burrow particles are late too | had it already | Same three seconds, counted from the arrow and not from the dig |
| `c75f6cfc` | Arrow guess: only burrow particles seen since the arrow can drop its guess, the next burrow is not there before the dig | had it already | Each arrow candidate gets its own three seconds of silence |
| `832eb8e7` | Achievements: the CoA coin achievements read the reworked Magic Find line (+8✯ Magic Find), 8/9/10 Magic Find for 10m/100m/1b ... | had it already | The new Magic Find line on the crown |
| `61ecd950` | Spade guess: hide the fake guesses of chains that ran out | had it already | `BurrowChains.ranOut` |
| `272c7868` | Alpha Network data stays out of the BPH report, Cloud Sync and the main backups, Reset Data on Alpha only resets the alpha ... | had it already | Alpha data has its own profile keys |
| `1439f413` | Arrow guess: no guesses in chunks outside the Hub island | had it already | No guess outside the Hub |
| `30141367` | Avoid Dead Mob Hitbox: since 0.8.1-beta.2 | had it already | "Behind a dying mob" |
| `45993328` | Group Nearby Burrows and Chain Ends Last | had it already | Route order with chain ends last |
| `b1d42cb8` | Remove rare mob waypoints when their spawner dies | had it already | A death removes the mark |
| `b46856e1` | Restrict lootshare display to the Hub | had it already | Hub only |
| `3fd59fe3` | Add rare mob kill time personal bests | had it already | Kill time bests in `DianaTimes` |
| `50e9c950` | Add loot playtime in hours option | does not apply | Label choice |
| `b36a146b` | Avoid Dead Mob Hitbox: no README row | had it already | "Behind a dying mob" |
| `ca09712b` | Avoid Dead Mob Hitbox: only the parts of a burrow a click can reach past a dying mob are highlighted | had it already | "Behind a dying mob" in Diana burrows |
| `ea836d68` | Achievements: Looting VII on the Daedalus Blade counts after Hypixel moved Looting to looting_new, old Looting V still counts | had it already | Looting VII under `looting_new` |
| `4bd78e27` | Looting 7 price: bazaar ENCHANTMENT_LOOTING_NEW_7 with the old id as fallback, follows the bazaar setting | had it already | Looting VII under `looting_new` |
| `4cc12813` | Arrow guesses: live Hub bounds on live, the wider alpha bounds only on alpha | had it already | Hub bounds |

### SBO, grouped

| Group | Verdict | Commits |
| --- | --- | --- |
| Customizer, player size, supporters (left to others) | does not apply | `bea53ca1` `692e2ce3` `5892bae9` `7dea051c` `adab89a8` `4e5684a1` `eaabbcec` `3fe19f36` `8b7e3716` `8f08b2e7` `97654602` `b4deb8e3` `4a8cabd0` |
| OBS and clips (left to others) | does not apply | `703f3212` `49a72744` `666c2044` `e328aa51` `e82d5dbb` `599a28c4` `a8d2fcae` `4c231648` `3297f7a9` |
| Archfiend Helmet tracker card | new feature, listed | `856a1d8d` `0b1339c1` `3665c5c5` `62daf7fe` `a307ce04` `b0f7dcbb` `696934a5` `3312deaa` `08254cdf` `a19432b4` `514d3a46` `88505bfb` `677d8319` `bf9fe63d` |
| Diana Guide window (ours is `world.diana_gear`) | does not apply | `3cffaf8a` `b3b37283` `4d505362` `2af67a55` `55e814b1` `fd8f88ce` `2ee4594d` `ee4406a9` `7ef20c00` `4ad12edd` `95e61120` `9cf74632` `94ecd42e` `09c6da13` `f5ecc3ef` `04551e1c` `660f2c52` `0f2e8b7c` `0cfd1f3e` `cd315fc8` `719344a6` `32246477` `3f13f073` `aa9cc2d2` `9a46e0ba` `d7a022dc` `345d2c6b` `baff5ae5` `ac22f533` `c906a09a` `e6afc158` `c638e90b` `3b0f6ce1` `48c9c99a` `b48fe162` `a571c073` `e8cd6a17` `1f99c591` `8aeffdd0` `3115fe8d` `91783c8a` |
| Party finder, requeue, burrow map and reports to the SBO server | does not apply | `064e7ccc` `76b5f594` `88317523` `476ffe14` `d02dd782` `b298b7c8` `63117800` `f165f543` `4f69406d` `e32b8caa` `53bd2edf` `719057fd` `7672de8b` `fbd784c0` `1cfd6358` `3b66b72d` `bba9a973` `c7ac99da` `af607811` `504c78c6` `06a2923d` `52d19b44` `01589ef9` `5bd82663` `571e6f58` `e6006117` |
| Profile viewer | does not apply | `a9debd48` `3101a3ad` `8d6b472f` `d9912f3f` |
| Cloud sync, accounts, profiles and saved files (ours are per profile and crash-safe) | does not apply | `cd0a68a5` `4012f3c3` `ad1793e4` `f7b1bc83` `3cf2cfb2` `50811b5c` `edf29da0` `4a6a5d6f` `d93933cf` `8d38e9a2` `c2ec296d` `8e54b51a` `71c481d0` `99a0fdea` `052eff06` `fa853f8c` `7f2aca52` `e263e4fb` `c56a08f7` `be8af97f` `fae46a7e` |
| Achievements | does not apply | `ac47bf3e` `122f5f43` `1d6d9cdf` `f0a4038a` `657ab4c1` `be73a5b2` |
| Party and chat commands | does not apply | `0cfd7665` `816178a6` `e680566c` `23a5da8e` `0437ad40` `18f083cc` `5a028821` `4b6d61fa` `39192a09` `fda0582a` `6c219c4a` |
| Century Cake reminders (ours keeps the dates already) | had it already | `65674c0d` `aaa4c536` `bc471223` `2a6888d3` `c5fa3bd0` `d70e902d` `5edbdd4c` |
| Extra Highlight | new feature, listed | `656a0da4` `ec000a18` `55b0147c` `8948389b` `af35c934` |
| Hub island only, chunk cache, fast AOTV | new feature, listed | `dc2e8fd1` `0ae1a56f` `c41d1cca` `eab50002` `b3298a44` |
| Spade Guess Optimizer, "Look For Max Chains" and Hub spot scan (ours advises where to cast) | does not apply | `1584e50d` `c575ddf4` `d9b72cec` `75a89a05` `d4b8028e` `3cd1e72d` `a4c01be3` `097ce958` `d6f515c2` `38e7fe22` `aee487e1` `04345a6d` `ac8405e2` `81255d3d` `da5e993a` `a98de3fc` `f1e3f289` `8f5e4755` `1649279e` |
| Arrow and spade guess internals (our solver is separate and has its own tests) | does not apply | `11d3740e` `1453377c` `1a18cf6f` `172d294f` `9c08063f` `9a0ac525` `838ffd0e` `aaa5a2ec` `7a00c0bc` `e2a2810d` `e47a3f59` `d48d2e79` `09618c07` `4fd00d91` |
| Rare mob and lootshare review follow-ups, no other fault found in ours | had it already | `4c094f6a` `eb7b217a` `7c11c970` `b05ac68d` `34551510` `dadc2db6` `c7eb09b3` `39b8bb2a` `b24b8039` `a94d4a41` `93ef3d99` `6a49e603` `c5d171b9` `0252898e` `f4d186c8` |
| Settings, presets, themes, HUD editor and window looks | does not apply | `77da75df` `e29a2b4e` `84a1ebba` `ce89bbf7` `f499b1ba` `e98a7f2f` `9261594d` `f3ff5bef` `ee49b061` `64a4d44b` `c51cac90` `e5a9cb79` `ac16f3ba` `157d9869` `74a423ae` `5e13f440` `90bc3581` `6fdc5741` `979147e0` `d5961990` `ecb916f5` `b3124689` `0f3a203b` `ef627d6c` `5c55d3a0` `8732bec5` `e70ab1c0` `3c2313dd` `5e3d2119` `823cc947` `2cf4e897` `bf7490a0` `28c48cfc` `b2552d3b` `2f663a3e` `9274e0c6` `a4bcf49c` `0d6be5c4` `bcd099dc` `39084297` `24c4ab80` `4a026641` |
| Build, CI, versions, refactors, docs, speed of their own code | does not apply | `c75cb709` `3b309313` `9460e09c` `9513c27f` `66aa446e` `b2daba8d` `d90edee7` `abcea41e` `e5331302` `19ea25f3` `7d764ddc` `37b23fae` `38c6733b` `20bd6c14` `df05960f` `5cd8f4e5` `25151bd0` `bab2d852` `199a465d` `d8579a25` `42bbebd9` `e3e80f40` `bb163f32` `706e30e1` `c7bb156c` `05ae5cbd` `5431fecd` `e9749223` `be07ebc9` `89cd7cb6` `1b0dda4b` `87d2e254` `cea4b573` `6dc501eb` `6a76d61e` `8f6b0b79` `c6bf804f` `4e5a9875` `6c87f1df` `3f2be996` `fdf64000` `b0de74a1` `ca1ec0cf` `cb398ff5` `42e9b81c` `42e035e8` `ef564b80` `47f0300b` `ff3ad876` `9b554622` `f3e9ea41` `9f648db9` `d5aa1dd4` `09198d50` `3d9b15ea` `b35e2185` `9be3642c` `ea3d6e23` `99f4fa8a` `8fd3433d` `6bce4f78` `8c2c59b4` `15a15cfa` `aa88cbac` `ec3621c5` `c14573af` `9ac9a2b0` `b857f27c` `eda2d992` `b4b82063` `1acdc56e` `4675f301` `60689a79` `65f5b572` `99ed3639` `8d9017bc` `9dcba869` `f29c657e` `8150877c` `6b05e6b1` `9e1430c3` `da868a1a` `283a1926` `c0c4ba97` `d1ee46e7` `5c11aa29` `08c2a2a9` `c52c194f` `5dfff58a` `730c19e5` `c1506847` `279ea61f` `4d44cacf` `63b59a75` `9b445bbd` `1bd24bcf` `3eca23af` `f8fe718b` `66fc416b` `c145581c` |

## Feesh

| Commit | What | Verdict | Ours |
| --- | --- | --- | --- |
| `f277525` | refactor: Two-step mod files saving (#435) | had it already | Crash-safe files |
| `e5dc189` | avoid generating random letters sequence that contains "prohibited" word (#434) | does not apply | We send no random letters |
| `0a97866` | feat: Added `!feesh dhc` party chat command (#433) | does not apply | Party command that answers by itself |
| `8ef5b76` | Added "Include max level pets" toggle to Fishing profit tracker (#432) | does not apply | Fishing profit never counts leveled pets. Any item can be left out by name or kind |
| `9a217b9` | feat: Added integration with RFU pchat sea creature messages - they also trigger rare catch alert (#431) | had it already | `PartyCatchPatterns` |
| `d5c5ab7` | feat: High Class Archfiend helmet alerts (#430) | had it already | `HelmetDrops` |
| `3227138` | Added `Mute Dolphin's stunned sound` setting (#429) | had it already | `FishMute` |
| `e642dbd` | Hub tracker (#428) | had it already | Counts per fishing area |
| `60f28c2` | Added Frog Prince to "Share rare sea creatures location to the ALL chat" setting dropdown (#427) | had it already | Frog Prince is in the rare catch share |
| `dd4f06a` | Added toggle to disable sound played when new sea creature appears in the HP tracker (#426) | does not apply | Ours plays no sound there by default |
| `15f975b` | feat: Added `!f` as an alias to `!feesh` party chat command (#425) | does not apply | Party command |
| `150275f` | feat: Added option to filter out useless hotspots by perk for "Hotspot spawned" alert/waypoint (#424) | had it already | `fishing.hotspots.wanted` |
| `f81cf22` | Migrated sounds into the config folder (#423) | does not apply | Their files |
| `58c9101` | Fixed NPC prices for new common pets. (#422) | does not apply | Ours reads NPC prices from the item list |
| `59065b2` | Ignore last bazaar order sent to sacks from counting in the Fishing profit tracker (#421) | had it already | Items after a Bazaar menu are no catch |
| `b7ee49e` | NPC prices etc (#420) | does not apply | Same |
| `1290742` | Added Golemheart Lantern to the deployables tracker/alert (#419) | had it already | Golemheart Lantern |
| `91efdfd` | Baits migration (#418) | had it already | New bait names |
| `de153dc` | New worlds (#417) | had it already | New fishing places |
| `5423cb7` | Removed "Wrong pets offered to Kat" because of pet changes. (#416) | does not apply | We have no such warning |
| `3dae58a` | feat: Fishing outpost post-update changes (#415) | had it already | Outpost creatures and drops compared by script with ours |
| `767bea5` | Added `{scRarityName}` variable for custom Sea creature alert templates (#414) | had it already | Rarity in templates |
| `1510744` | Fixed Dyes being counted in the profit tracker when clicking them in Vincent menu. (#413) | had it already | A click in a menu is no gain |
| `4c5f9d5` | feat: Added an alert when trying to fish with a rod-like tool (Grappling Hook, Zombie Commander Whip) (#412) | had it already | `ReadyCheck` wrong tool |
| `22b0b9c` | New pet drop format (#408) | had it already | New pet drop line |
| `7062e87` | Slightly changed default format | does not apply | Same |
| `4d40808` | Added new sea creatures and drops for upcoming Fishing Outpost update. (#407) | had it already | Same |
| `552f1e1` | Adjusted default templates (#406) | does not apply | Their default texts |
| `82abf14` | Empty template support (#405) | does not apply | Their templates. Ours are rules |
| `05174ce` | Empty template support | does not apply | Same |
| `0ad0078` | feat: Added settings to customize rare drop alert titles/subtitles (own/party) (#404) | does not apply | Same |
| `4506eb3` | Fixed parsing of player name shown in the alerts when conflicting with "New SB Level Colours" from NopoMod (#403) | does not apply | We read plain text without colors |
| `603c6b6` | Made Reindrake alert respect templates (#402) | does not apply | Same |
| `1c13b5b` | fix: Fixed Dye-related features not working for lootshared Dyes (#401) | had it already | Lootshared dyes |
| `14b0ff6` | feat: Custom sea creature alert templates (#400) | does not apply | Same |
| `5776eb2` | Fixed setting toggle not being respected for Personal cap alert (#395) | had it already | The cap alert follows its switch |
| `abc613f` | fix: Fixed drops counted twice in Fishing profit tracker because of Compactor changing item type (#394) | had it already | `Compacting` |
| `75e9c60` | Fixed double whitespace in Obfuscated trophies for Fishing profit tracker. (#393) | does not apply | Their text |
| `5cd5645` | Removed "Rare drop" chat message for Torn Cloth, as there is one from Hypixel now. (#392) | does not apply | We add no chat line |
| `edc56bf` `9a38efb` `04e7e34` `8660011` `e18ee24` `a18852c` `d26e6d9` `3a70901` `9ca468a` `669cb6c` `6af1896` `989958f` `a925d97` `1f2a94f` | Build, versions, changelog, refactors, a removed feature | does not apply | |
