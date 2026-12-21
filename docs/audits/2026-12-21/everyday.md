# Pattern re-audit 2026-12-21: features/everyday

Second pass after the 2026-12-17 playtest (first pass: #528/#534). Every `OBSERVED` label was
re-proved against the named reference file in `sources/`, every `UNVERIFIED` one searched for in
all reference mods, and feature code was scanned for game text read without a `TextPattern`.

## Counts

| | |
| --- | --- |
| Patterns checked | 170 (plus 2 new keys: `effects.mixin_extended`, `tab.weather.line`) |
| OBSERVED confirmed | 139 |
| Fixed (regex, examples or where the text is read) | 34 |
| Relabelled (source name corrected or widened) | 4 |
| UNVERIFIED -> OBSERVED | 6 |
| Still UNVERIFIED | 21 |
| Hidden game-text reads found / moved | 22 / 0 (all are widget or item names that match the references, our own formats, or groups of existing patterns; one real bug fixed in place: SpeedCap) |
| Island scope bugs fixed | 3 (Todos, FullInventory, NavContext player lists) |

## Fixes

| Key | What was wrong | Reference | What changed |
| --- | --- | --- | --- |
| `tab.weather.*` (new `tab.weather.line`) | Our weather grammar was made up; the feature was dead live. Real lines are `Thunderstorm: in 7m`, `Tropical Rain: for 1m 0s`, `Thunder: 2m 30s left`, in whatever widget holds them; 13 of 18 event names were unknown | Feesh WeatherTimer.kt, WeatherEventTypes.kt | New line pattern with all 18 names; Weather scans every tab widget once per tab update; "in" = upcoming, otherwise running |
| `bits.inactive`, `bits.duration` (reader) | In the Booster Cookie and Community Shop menus the buff state was looked for on the Bits stack, never found | SkyHanni BitsApi.kt | Read from the Booster Cookie stack |
| `bits.pool` | Required a space after the number | SkyHanni BitsApi.kt | Suffix may follow directly |
| `effects.repellent` | Only looked in the Active Effects widget; it is in the Garden "Pests" widget | SkyHanni EffectApi.kt | Read from Pests (repellent line only) |
| `effects.mixin_extended` (new) | Mixin extension chat not read | SkyHanni EffectApi.kt | New pattern; extends the mixin timer |
| `menu.island_beacon.power_left` | Invented `Duration:` alternative could read other lore | SkyHanni BeaconPower.kt | Removed |
| `effects.gained`, `bits.stack` | Missing reference examples | SkyHanni DungeonChatFilter.kt, BitsPerCookieVisual.kt | Examples added |
| `ElectionReadings.BORROWED` | Perkpocalypse lists lacked Diaz and Foxy | SkyHanni MayorData.kt | Added |
| `tab.skyblock_level_progress` | No padding allowed around the line | SkyHanni AdvancedPlayerList.kt, Skysoft SkyBlockLevelBar.kt | `\s*` both ends, captured examples |
| `menu.skyblock_level_bar.level`, `menu.collection.reward_chest`, `chat.diana.ritual_inactive` | Examples not captured ones | SkyHanni SkyBlockXPApi.kt, KuudraApi.kt, DianaApi.kt | Captured examples added |
| NavContext `islands`/`hideIslands` | Player's list compared to the raw mode (`dynamic`), so `private_island` never matched | api Islands.java | Both sides through `Islands.id` |
| Todos visible islands, FullInventory skip list | Same raw-mode comparison | api Islands.java | Both sides through `Islands.id` |
| SpeedCap Cactus Knife | Only `CACTUS_KNIFE`; upgraded `CACTUS_KNIFE_2`/`_3` missed | Skyblocker (prefix match) | Prefix match |
| `chat.prompt.call` | Expected "X is calling" / "☏"; the live line is `✆ RING... RING...  [PICK UP]`, so the Abiphone prompt never fired | SkyHanni AbiphoneFeatures.kt | Ring alternative added, OBSERVED |
| `chat.filter.dungeon_class` | Milestone digits were ①-⑩; live uses ❶-❿ (`Mage Milestone ❷: ...`) | SkyHanni DungeonMilestonesDisplay.kt | Both ranges, captured examples |
| `chat.filter.deaths` | Only "was killed by" / "died"; missed `fell into the void.`, `burned to death.` and others | SkyHanni PlayerDeathManager.kt | Any reason after another player's name |
| `chat.filter.watchdog` | `Staff have banned an additional 1,234 in the last 7 days.` and `Blacklisted modifications are a bannable offense!` did not match | Skyblocker ChatRulesHandlerTest.java (first line); the other two wordings have no reference | Widened, examples added |
| `chat.filter.warping` | Missed `Finding player...`, `Sending a visit request...`, `Warped to X!` | SkyHanni ChatFilter.kt | Added |
| `chat.filter.transactions` | Missed `Processing purchase...`, `Processing bid...` | SkyHanni ChatFilter.kt | Added |
| `chat.filter.announcements` | Missed `♨ Visit the Community Shop in the next ...`, `♨ And 4 more!`, `♨ Selling multiple items for a limited time!` | SkyHanni ChatFilter.kt | Added |
| `chat.filter.show_off`, `chat.filter.ads`, `chat.bridge.guild_line`, `chat.profile_icons.public/channel`, `chat.everyday.potion_splashed_by` | Level emblem allowed only `⚡ᛝ` or symbols; real emblems include letters such as α, Σ, ф | Skyblocker Constants.LEVEL_EMBLEMS | Any single non-ASCII-word code point |
| `chat.filter.profile`, `kill_combo`, `guild_exp` | Missing captured examples | SkyHanni ChatFilter.kt REGEX-TEST | Added |
| `chat.filter.logins` | Labelled no reference | Skysoft ChatTabMessageRouter.kt | OBSERVED |
| `chat.current_channel.party_joined` | Missed `You'll be partying with: X` | SkyHanni PartyApi.kt | Added |
| `chat.everyday.rare_drop` | Missing captured variants (`(+210  Magic Find)`, `PET DROP! Slug (+78)`) | SkyHanni RareDropMessages / RngDrop REGEX-TEST | Examples added (regex already matched) |
| `sign.everyday.number_prompt` | Rancher boots speed-cap sign (`Set your` / `speed cap!`) not a number sign | SkyHanni SignUtils.kt | `speed cap` added |
| `effects.cleared`, `tab.election.vote`, `chat.party.role_changed` | Labelled no reference | SkyHanni NonGodPotEffectDisplay.kt, Skyblocker ElectionWidget.java, Skysoft ChatTabMessageRouter.kt | OBSERVED |

## Still UNVERIFIED (need a playtest step)

| Key | Feature | In-game step |
| --- | --- | --- |
| `menu.magical_power.tuning_points` | everyday.magical_power | Maxwell, Accessory Bag Thaumaturgy: hover Stats Tuning, record the total line |
| `time_tower.expired` | everyday.time_tower | Let an active Time Tower run out; record the chat line |
| `menu.island_beacon.tier` | everyday.beacon | Open the island Beacon; record the item names |
| `effects.expired` | everyday.effects | Let a potion effect run out; record the chat line |
| `menu.auction.bidder` | everyday.auctions | `/ah` > View Bids with a bid placed; record the lore under Top bid |
| `menu.calendar.jerry_mayor` | everyday.mayor | During Jerry's term open the Calendar; record the Jerry head lore |
| `tab.weather.widget/current/ends/next`, `sidebar.weather.cycle` | everyday.weather | During weather on Spider's Den / Galatea / Park, record tab and sidebar; if only `tab.weather.line` matches, remove these guesses |
| `chat.diana.spade` | everyday.griffin_check | Hold each spade in the Hub during Diana; the card shows "held" |
| `chat.party.role_changed` (examples) | everyday.party | `/p promote` and `/p demote` a member; copy the lines |
| `chat.everyday.server_restart` | everyday.chat_alerts | Wait for a server restart notice and copy it. SkyHanni reads the sidebar `Server closing: 03:11 m77A` line instead, which would be a sturdier trigger |
| `chat.prompt.requeue` | everyday.chat_confirm | Finish a Kuudra or dungeon run; copy the requeue line |
| `chat.prompt.invite` | everyday.chat_confirm | Exclusion list only; receive a party invite and a trade request, check no prompt card appears |
| `chat.prompt.call` (named-caller forms) | everyday.chat_confirm | The ring line is verified; check whether a caller name line follows it |
| `chat.current_channel.already` | everyday.chat_channel | `/chat p` twice; copy the reply |
| `chat.bridge.body` | everyday.chat_bridge | Guild with a Discord bridge bot; copy several bridged lines |
| `chat.everyday.bestiary_milestone` | everyday.chat_compact | Shape proven by SkyHanni CompactBestiaryChatMessage.kt (`...N➡M`), no captured line: reach a bestiary milestone and copy the block |
| `chat.everyday.player_line` | everyday.chat_compact | Own heuristic for "a player spoke"; no step beyond normal chat |
| `tab.profile_icons.stranded_icon` | everyday.profile_icons | Stranded profile in a lobby; check the tab name suffix |
| `chat.filter.watchdog` (staff and blacklisted wordings) | everyday.chat_filter | Wait for a Watchdog announcement block; copy every line |

## Hidden reads (not moved, why)

Tab widget names (`Active Effects`, `Salts`, `Election`, `Pests`, `SB Level`, `Profile`, `Stats`,
`Party`) and menu item names (`Booster Cookie`, `SkyBlock Leveling`) match SkyHanni TabWidget.kt and
the named readers. Channel names in ChannelState are SkyHanni CurrentChatDisplay.kt's enum. PartyPanel
`startsWith` and ProfileIcons/BridgeRewrite `case` labels classify groups of already matched
patterns. DropLine strips `" DROP!"` from RARE_DROP's `kind`, which by construction always ends
with it. ServerVisit checks the sidebar line ends with the server id the domain parsed from it.
Everything else (Calculator, Todo, Timers, SoundBoard, ...) is our own commands and formats.

## Known playtest bugs

- **#506 (pickup log shows sack compaction as two opposite lines):** not a pattern mismatch. The
  sack hover really has a `-160 X` row and a `+1 Enchanted X` row for compaction, and both parse
  correctly (Skyblocker's pickup widget also keeps both). For the same item, `PickupBook` keys visible
  rows by item plus sign and cancels opposite changes only against pending inventory changes; sack
  changes are never pending, so they never net. SkyHanni ItemPickupLog.kt nets gains and losses per
  item (`compactLines`, on by default). For compaction (different items), the fix is to recognise a
  same-message `-N base` / `+M enchanted` pair (or hide sack-only conversions). Left for the fix ticket.
- **#508 (clock card 10 minutes behind the sidebar):** not a pattern mismatch. EventTimers computes
  the time from `SkyblockCalendar` (same epoch as the references) and floors minutes to tens; the
  sidebar shows the next mark. The domain already publishes the sidebar time as `SkyblockValues.TIME`
  and `DATE`; SkyHanni InGameDateDisplay.kt offers the scoreboard time for this reason. Fix: prefer
  the sidebar values when present, fall back to the calculation. Left for the fix ticket.

## Live risks unit tests cannot catch

- Chat filters match plain text with `matches()`; a line Hypixel sends with leading spaces or a trailing click label we have not seen will slip through.
- Watchdog block: SkyHanni hides it by position (blank, header, up to 10 lines); we match line by line, so an unseen wording stays visible.
- The Abiphone ring line has no caller; the prompt card will show no name.
- Weather: Feesh notes the tab timer updates every few seconds; thresholds may fire a few seconds late; Park shows `Rain: No rain!` (ignored).
- Effects: menu reads always count as partial (Filter item), so menu reads never clear stale timers; MAX repellent may show twice (tab vs menu name).
- Beacon only reads on `private_island` and the menu title must be exactly `Beacon`.
- Bobbin' Time cap: our csv says 10 (Fandom), SkyHanni and Feesh use 5. Needs a live tooltip check or a decision.
- FameRanks bit percentages are unverified (SkyHanni keeps them in its online repo).
- ServerVisit never confirms if sidebar lines keep trailing spacer characters.
- SpeedCap pet names assume the pet event gives the plain name ("Black Cat", "Snail").
- ChatFilters `onlyOn`/`notOn` sets are hard-coded raw modes (`dungeon`), correct today; any future player-typed list must go through `Islands.id`.

## Branch

`claude/audit2-everyday`. `./gradlew :features:everyday:test -PskipPlatform`: 622 tests, all pass.
