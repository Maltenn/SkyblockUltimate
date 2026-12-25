# Skysoft, June to November 2026

The fix commits of [Skysoft](https://github.com/Akinsoft/Skysoft) from 2026-06-01 to 2026-11-20 (no merges, title with fix,
bug, wrong or double), and whether our mod shares the fault (#1501). Ideas and facts only, no code taken.

262 titles were read. 136 commits were opened, most only as far as needed to see the fault. The other 126 were judged by
their title only: their position editor, item list, inventory buttons, custom bars, storage overlay, crashes and mod conflicts.
"Had it already" comes from reading our code, not from a new test or the live server.

| Commits | What it was | Verdict |
| --- | --- | --- |
| 6a9f53ee | correctly track enchantment book orders | **fixed here**: All books and all shards share one item id in the order menu, so their orders never got a price, an outbid alert or a fill estimate. They now go by their name; ids saved wrongly before are dropped. |
| 61107d72, ff9b8e3b | Fix shared Diana mob tracking after cocooning; Fix delayed and false Diana mob death messages | **fixed here**: A rare Diana mob of yours that hatches from its cocoon was shown as someone else's. It stays yours and is not counted as a second dig. Sharing its spot with the party again after it hatches is not done. |
| 29fdccdd, 18de08a6 | recognize your bosses and minibosses after Hypixel's update; Fix Slayer boss ownership and T5 detection | had it already: Miniboss line, owner forms and the tier 5 bosses are read. |
| fbb9754a | read Chronomatron tiles when the whole menu updates at once | had it already: Chronomatron compares whole menus. |
| 1bec35d3 | read each gemstone tier's own count from the Gemstone Sack | had it already: Each gemstone tier has its own count. |
| cd8d3f79 | use Roman numerals in enchantment Bazaar searches | had it already: The Bazaar key searches books with Roman numerals. |
| a289919b | keep Garden farming out of Fishing Profit | had it already: Fishing profit counts catches near a cast, not farming. |
| a3865114, ed948e47 | Fix CHARM shard drops missing from Profit Tracker; Fix Mythological Ritual Profit Tracker missing CHARM shard drops | had it already: CHARM! lines are read. |
| bdf87dad | track pest kills for shared warp and return | had it already: Pest kills: lines of one kill are grouped. The shared warp and return is a new feature, below. |
| c4e84d84 | add two missing honeyhive locations | had it already: Both hive places are in reach of ours. |
| 755f8575, 88e50362, e00e9899 | Fix pet reads from current stats menu; Fix equipment cache updates from equipment menus; Fix inventory equipment after loadout swaps | had it already: Stats & Equipment menu and equipment sets. |
| 923850da | Fix Exalted Diana mobs being hidden as glitches | had it already: Exalted and the other prefixes are known. |
| c296fc57 | Fix Slayer quest cost tracking | had it already: Slayer cost from the bank line, the learned fee and Motes. |
| 77565634, d153aa0b | Fix Bazaar Tracker retaining cleared orders; Fix Bazaar Tracker retaining claimed and cancelled orders | had it already: An empty order menu clears the book, canceled orders leave it. |
| 7fd9e81b, bd2e21eb | Fix SkyBlock Menu slot inventory tracking; Fix cursor-held item change tracking | had it already: The pickup log ignores the SkyBlock Menu slot and waits while a screen is open. |
| 3ea00a1f, d9654f2a | Fix Max Enchant Chroma for Blood-Soaked enchantments; Fix Max Enchant Chroma Efficiency caps | had it already: Caps of Life Steal, Syphon, Vampirism and Efficiency. |
| 6a8b97df, 7f364c38, 9c29cc78 | Fix T-Rex pet display parsing; Fix Pet Display With No Selected Pet; Fix pet widget warning when no pet is equipped | had it already: T-Rex names and no pet selected. |
| e7a47964, 22c2f072 | Fix some Diana burrow guesses appearing in midair; Fix false Diana guesses from ambiguous arrows | had it already: Arrow guesses are checked against the ground and against each other. |
| d1c025fd, b2470562 | Fix mounted King Minos disappearing; Fix active SkyBlock mobs being hidden as glitches | had it already: Stale models: mounted and living mobs are left alone. |
| 2e6b3a52, cf164be5 | Fix Honeybug Helper hive detection in the Forest; Stop Honeybug Helper highlighting beehives | had it already: Safari marks nests that were seen, not beehives. |
| dee7dff5 | Add Throwing Axe Ghost Fix | had it already: The Throwing Axe ghosts are in clean trees. |
| d9b7b515 | Fix Profit Tracker missing Nether Stars from Sacks | had it already: A name prefers the item the Bazaar sells. |
| 384a864d, f931d8f0 | Fix Profit Tracker item removal accounting; Fix Profit Tracker uptime pause accounting | had it already: Replenish and pauses in trackers. |
| 5a7fc3c3 | Add Held Item Update Fix | had it already: Held item updates. |
| be551bb8 | Fix Bazaar Prices for New Attribute Shards | had it already: New shards get a price by their name. |
| 32788b0d | Fix Experimentation Table Bazaar tooltips | had it already: Superpairs rewards are priced. RNG meter items without an id were not checked. |
| c2d0623e | Fix Pet NPC Sell Prices | had it already: George offers have their own features; the prices were not compared. |
| acb3d685 | keep scroll position when live data updates | had it already: A tooltip keeps its scroll place by slot and first line. |
| 251c85b7 | Fix Price Tooltips concurrent formatting crash | had it already: We use no shared `DecimalFormat`. |
| e303d28d | calculate levels for Special and Very Special pets | disputed, not changed: They start Special pets at the Epic level offset (16). NotEnoughUpdates-REPO `pets.json` says 20, as ours. |
| 35f4b6e9 | Fix !since lschim staying at zero | had it already: A loot share receipt goes to the open Diana fight, it does not need the name of the mob. |
| e6f56c49 | never match an unknown island | does not apply: Their condition editor. How `/sbu rule` treats an unknown island was not checked. |
| ca24cfd3 | Fix Chat Notify Ignore Own for All Chat emblems | had it already: Our sender patterns know the emblem. |
| 0ffca98a | highlight pest models instead of silverfish | does not apply: We do not mark silverfish. |
| 2dc95375, e5584cfa | Fix Foraging Tracker Detection in Moonglade Marsh; Fix Spider Slayer tracking in additional Crimson Isle areas | does not apply: They match area names; ours uses island ids. |
| 973584b1, 085b45ad | Fix Farming Profit Tracker Wheat Progression; Fix Spider Slayer profit tracking for Silk and mob byproducts | does not apply: Their preset item lists. |
| 949da6f7 | preserve Pest Helper return position | new feature, listed below |
| afd2a726 | Add Centered Crosshair fix | had it already: `performance.hud_fixes` centers the crosshair. |
| 56c6b835, 99c19649, 673dd7a6, f946d77a, 5cc8efd1, 73e96d90, afe50a2b, 15de3592, cfd55a41, bd23935a, 6679d867, f264c9bf, 9902aa17, d2f4eac3, e3cac131, 8bb953ce, af298d30, 355aa5b4, c3eb2729, 94097a00, e6dbf871, 3b17e581, 9b5144e4, 74d2214c, 51e6b228, e4446f86, 897882fe, 27cfa9e6, 7d00896f, cbe3f310, b87e39b8, 2c782826, f67b16c0, 675de1d7, 1d191dc0, c4cec7a0, b82c248a, 8532441c, d2d66380, a6d0a7aa, b08bf7a6, becea2da, e41828e4, 9bd3c632, b3d5b4fb, c5918953, 3e36e500, ad3b2ce1, 240ccf14, 06c50bca, 124983c6, ef04256f, e6029421, 5ccc6a5b, 412de007, 3455ea9d, d23c1bd8, 24444e65, 92660699, bae7325f, cb346f2d, e905bddb, 9d2aa2d8, 2154e5d0, e1628fcb, f3371f3b, 7ac2db95, 1d5caf11, d562cff1, 942cb9bd, 9a0ee70e, 0f3eba34, 4c974007, b2c0c1f4, 05f06cf1, d868a39b, 9b2bed1f, d703f4b0, f21f1363, fe1cb6b6, e439314a, 912eb3c9 | The rest that was opened | does not apply: Their own code, screens, caches or speed. |

## New features, not built

- A pest key that warps to the plot and later back to the saved place (949da6f7, bdf87dad). Ours only warps to the plot.
  **Built (#1504):** `garden.pest_warp_back`.

## Not checked

- `/sbu rule` conditions while the island is unknown (e6f56c49).
- RNG meter items without an id in the Superpairs prices (32788b0d) and the George prices (c2d0623e).
- Whether item protection reaches our storage view (f21f1363).
