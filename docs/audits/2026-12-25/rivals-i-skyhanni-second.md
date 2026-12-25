# SkyHanni, the last 45 left open, and other loose ends

The second half of the 90 commits that [rivals-d](rivals-d-skyhanni-jun-nov.md) lists as opened but never compared, and the
points left over in [rivals-e](rivals-e-skyblocker-odin-jun-nov.md) and [rivals-f](rivals-f-skysoft-jun-nov.md) (#1501).
Ideas and facts only: SkyHanni is LGPL-2.1, no code was taken. All 45 changes were opened. "Had it already" means our code
was read next to theirs, not that it was seen live.

| Commit | Date | What it was | Verdict |
| --- | --- | --- | --- |
| 3b3e27d8 | 2026-07-22 | Fix: Skip bait update while in sign GUI (#6153) | had it already for menus: `FishingBait.busy()` skips the slots while a container is open. A sign is not covered; reading found no wrong alert from it, because "Bait changed" needs a new bait and the low and empty alerts need a bobber out. |
| e32d7906 | 2026-07-22 | Fix: PestSpawnTimer Partial Pest Widget robust (#6165) | **fixed here**: with 8 pests and no cooldown line in the widget the clock stayed armed, so killing one could still say "Pests can spawn". `PestCooldown` now takes 8 pests as full. |
| dd6a49f9 | 2026-07-21 | Fix: LoadOutApi does not update MaxwellApi about powerstone & tunings (#6146) | **fixed here**: our Accessory Power card also kept the old power after a loadout. `MagicalPowerPatterns` now reads "Current: Hurtful" in the Loadouts menu (line from our own recording), and the tuning split then counts as old. |
| fa7d3c5a | 2026-07-19 | Fix: Inferno minion regex detection (#6129) | had it already: `MenuTypes`, the minion title needs a tier. |
| f84f1f3b | 2026-07-19 | Fix: Jacob Contest paginated not being detected (#6128) | had it already: `ContestRewardPatterns.TITLE` allows the page. |
| 6f83e052 | 2026-07-19 | Fix: Colorless party finder helper (#6095) | had it already: `PartyFinderPatterns` reads plain text, so colours do not matter. Only the patterns were read. |
| 4a64ac98 | 2026-07-19 | Fix: Equipped equipment being wrong (#6111) | had it already: `Equipment` and `WornBook` take every reading of the menu. The operator order is a fault of their own code. |
| cee6d2cb | 2026-07-19 | Fix: HideMobNames + Composter were wrong, me sorry (#6123) | composter names: had it already (`ComposterLevels`). Mob names: does not apply, a typo in their pattern. |
| 17f4ccb8 | 2026-07-17 | Fix: Minion upgrade Helper (#6110) | had it already: `MinionPatterns.NEED_MORE` has both forms. |
| c641299a | 2026-07-17 | Fix: Correct plural name for Praying Mantis (#6114) | does not apply: we never form the plural of a pest name. |
| 330fe314 | 2026-07-17 | Fix: They added a space to the skymall perk thingy (#6108) | had it already: `MiningPatterns.BULLET` and `LotteryPatterns.BULLET` allow the space. |
| 73cc34d9 | 2026-07-14 | Fix: Stat reading was wrong (#6088) | had it already for Farming Fortune (`FortunePatterns.TOTAL`), the one stat we read there. |
| 3338231a | 2026-07-14 | Fix: Overflow Skill Level not being correctly detected (#6082) | had it already: `ProfilePatterns.MAX`, `MiningWeightPatterns.MAX`. |
| e6b3014d | 2026-07-13 | Fix: Sack features relating to gemstones (#6079) | had it already: `SackContentPatterns` and `BazaarNames` ignore the gemstone icon. |
| 4fac7557 | 2026-07-11 | Fix: Fusion display only showing on galatea (#6065) | had it already: `Fusion` is not tied to an island. |
| 79c89801 | 2026-07-11 | Fix: Rift Stat Icons (#6062) | does not apply: we read neither of the two Rift stats. |
| ece94cd8 | 2026-07-11 | Fix: Update Farming Fortune icon in Personal Best regex (#6059) | had it already: `ContestRewardPatterns` takes the old and new icon. |
| abff7033 | 2026-07-11 | Fix: DungeonChatFilter (#6053) | does not apply: we have no filter for these blessing lines. |
| fc264637 | 2026-07-11 | Fix: Mayhem perk regex (#6055) | does not apply: `ScrapPatterns` reads the scrap buff only. |
| a80a37af | 2026-07-10 | Fix: skymall & lottery (#6048) | Sky Mall and lottery: had it already (`SkyMallBuff`, `LotteryPatterns`). Blue Cheese Goblin Omelette: **fixed here**, `HotmCosts` took the lent level as paid, so spent and to max were one level off and the card said "Not the price we know"; a last level that was only lent was marked as maxed. |
| 64a07e79 | 2026-07-10 | Fix: Not displaying pet names correctly in trackers (#6046) | does not apply: a placeholder in their item names. |
| 2c50a309 | 2026-07-10 | Fix: wardrobe not working after pressing button (#6036) | had it already: `MenuTypes` knows both menus; the button is their own code. |
| b30190e0 | 2026-07-09 | Fix: Ghost tracker + Pest profit tracker (#6034) | had it already: `GhostPatterns.DROP`, `PestLootPatterns.RARE` take the new icons. |
| 9762e634 | 2026-07-09 | Fix: PowderChestReward regex (#6030) | had it already: `PayoutPatterns.REWARD` takes the old and new icon. |
| 52e950b5 | 2026-07-09 | Fix: Update SkyblockStat to new stat icons + cleanup (#6023) | had it already: the glyph audit of 2026-12-21. Not every stat was compared again. |
| 7b8be450 | 2026-07-09 | Fix: Maxwell feature with second page of power stones (#6025) | had it already: the `thaumaturgy` menu type allows pages. |
| 287d069f | 2026-07-09 | Fix: Fix dungeon location being broken (#6018) | had it already: the sidebar is read as plain text. The floor line was not traced to its pattern. |
| 46b41098 | 2026-07-09 | Fix: TunnelsMaps colorless too (#6015) | had it already: `MiningPatterns.COLLECTOR`, `CallPatterns` need no colours. |
| db889043 | 2026-07-09 | Fix: Scoreboard area detection regex (#6016) | had it already: `SidebarPatterns.AREA` and `AREA_AFTER_TIME`. |
| 71f7362d | 2026-07-08 | Fix: Prepare for equipment/wardrobe update on alpha (#5933) | had it already: the new titles are in `MenuTypes`, the selector in `LoadoutPatterns`. |
| dea0eead | 2026-07-08 | Improvement + Fix: SlayerRemainingKills Multiplicative Pet Support & Fixed decimal Combat Wisdom (#5847) | had it already: `SlayerKillXp` learns the XP per kill from the sidebar, so pets and wisdom need no table. |
| b60ecbc7 | 2026-07-07 | Fix: Wrong click action message on pest fortune buff expiry (#6007) | does not apply: the text of their own message. |
| a38a791f | 2026-07-05 | Improvement: Compact Double Hook Position (#5531) | does not apply, an option of theirs; listed below. |
| f8d85896 | 2026-07-05 | Fix: Century Party Invitation highlighter not working (#5987) | had it already: `CenturyPatterns.COLOR`. |
| e16cba14 | 2026-06-30 | Fix: Use standard texture check in Fruit Digging solver (#5968) | does not apply: `FruitBoard` reads names, not head textures. |
| 574d41de | 2026-06-30 | Fix: Century Task Highlighter for Year 500 (#5925) | had it already: `RafflePatterns.TASKS_TITLE`. |
| aa0c35ac | 2026-06-29 | Fix: Glow not working on invisible armor stands with visible skulls (#5942) | does not apply: our marks are drawn outlines, not the entity glow. |
| bb2ed311 | 2026-06-29 | Fix: Fix HoppityCollectionStats rabbits found regex (#5960) | had it already: `HoppityCollectionPatterns.PROGRESS`. |
| 121766ed | 2026-06-25 | Fix: Exception while parsing bestiary level for item overlay (#5914) | had it already: `BestiaryNumber.tier` gives nothing for a name without a number. |
| caf76e9c | 2026-06-25 | Fix + Improvement: Properly update toolkit crop icon cache and color enchants (#5872) | does not apply: `CropIcons` draws on our cards, we do not replace toolkit icons. |
| 8a122aa6 | 2026-06-23 | Fix: Wrong location for Mineshaft entrance waypoints (#5858) | **shared in part, open**: `MineshaftMarks` takes the first position it sees once the island is known, so whoever walked before that gets a shifted entrance. A ladder within 3 blocks corrects it. The real fix needs the arrival position from `platform`. |
| 12d862de | 2026-06-21 | Fix: Copy Chat sometimes copying the wrong message (#5854) | had it already: `ChatCopy` asks the game which line is under the pointer. |
| 37368447 | 2026-06-18 | Fix: Mineshaft pity tab widget falsely reported as missing (#5873) | had it already: `Mineshafts` never reports the widget as missing. |
| b1ac9989 | 2026-06-02 | Fix: Skip bait update while in GUI (#5806) | had it already: see 3b3e27d8. |
| 1ed29c39 | 2026-06-02 | Backend + Fix: Use Hypixel Mod API for location info (#5762) | had it already: the place comes from the Hypixel Mod API. |

## Left over from the other files

| Mod, commit | What it was | Verdict |
| --- | --- | --- |
| Skysoft e6f56c49 | rules while the island is unknown | had it already: a missing value makes `==` false (`Expression`). `island != "x"` is true while unknown; that is on purpose and tested. |
| Skysoft 32788b0d, Skyblocker cb6fdb6b7 | RNG items without an id | had it already in Superpairs, which prices by name (`PairWorth`). The Experimentation Table RNG menu gets no price from us: listed below. |
| Skysoft c2d0623e | George prices | nothing to compare: `GeorgeSale` learns prices from George's own menu, our table is empty. Theirs comes from a wiki under a licence we cannot use. |
| Skysoft f21f1363 | item protection in the storage view | does not apply: our storage view shows items and only opens pages. |
| Skyblocker 99e4d0586 | thrown beacon | had it already: `GlyphTracker` follows it from hand to ground. |
| Odin b0bb9a1 | killed bat not detected | had it already: the bat line in `DungeonSpecial`. |

## New features, not built

- Prices for items without an id in the Experimentation Table RNG menu (cb6fdb6b7).
  **Built (#1504):** in `items.price_tooltips`.
- Choose whether "Double Hook" stands before or after the catch line (a38a791f).
  **We have it:** the catch line already merges it into "Caught 2×".

## Not checked

- Nothing here was seen on the live server.
- The omelette fix assumes that the menu asks the price of the next paid level while it shows the lent one.
- The Loadouts line was recorded, but not the moment after another loadout is put on.
- That menu says 167 tuning points where Accessory Power gives 129. We do not know why, so the number is not used.
