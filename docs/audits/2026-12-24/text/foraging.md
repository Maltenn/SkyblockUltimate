# Game text: foraging (features/foraging)

Checked against our recordings of 2026-12-14 and 2026-12-17 and the reference mods, for text merged since 2026-12-21.

| | Count |
| --- | --- |
| Patterns checked | 64, plus the hidden reads (menu slots, shard names and product ids, name tags, quest givers, island scopes, sounds, coordinates) |
| Confirmed | 62 |
| Read or match changed | 3, all in hidden reads |
| Relabelled to VERIFIED | 15 |
| Source note made honest | 4 |
| Still UNVERIFIED | 2 of the 64 (coupon cost and material), and the parts listed below |

The recorded Hunting Box (3 pages, 68 kinds) and Attribute Menu (12 pages) were replayed through the module: every shard
and level is read, nothing is skipped.

## Fixes

| Key or file | What was wrong | Proof | Change |
| --- | --- | --- | --- |
| `ShardIds` | Seven shards got a product id that does not exist, so they never had a price: Bogged, Inkling, Field Mouse, Earthworm, Beetle, Packrat, Inferno Demonlord. Shards, Hunting Box, Attributes, Fusion and Coupons all use it. | The names are in our recorded Attribute Menu; the products are in SkyHanni-REPO constants/Items.json (`shard_name_overrides`). The ten names we had agree with that list. | Seven names added |
| `FusionRead`, Confirm Fusion | The input shard came from the icon's name. The shard's name is the first lore line. | SkyHanni ItemResolutionQuery.kt, FusionData.kt | First lore line, then the icon's name; the output is the icon in slot 31 when one is there |
| `FusionRead`, Fusion Box | The menu buttons (search, sort, page arrows) counted as shards. | The buttons sit in the top and bottom rows in the recorded Hunting Box; SkyHanni skips those rows there. That the Fusion Box has the same rows is our inference. | Only slots 9 to 44 of a 54-slot page |

A saved Hunting Box or attribute entry of the seven shards is dropped on load and read again the next time the menu opens.

## Labels

- VERIFIED now: `menu.hunting_box.title`, `.owned`, `.owned_prefix`, `.attribute`, `.rarity`, `.name`, `.maxed`,
  `menu.bazaar_shards.title`, `chat.foraging.daily_perk_new_day`, `chat.foraging.daily_perk_buff`, the Lottery kinds,
  `foraging.quest.task_done`, `foraging.quest.task_open`, the Throwing Axe ability line, `menu.foraging.coupon_bound`.
- `foraging.safari.captured` and `foraging.quest.objective_progress` name SkyHanni ScoreboardPattern.kt. SkyHanni has
  removed that file, so neither could be checked again.
- `menu.hunting_box.requires` and `.search`: only "Requires ..." as the last line and "Query: ..." are proven.

## Not proven

| Text | What depends on it |
| --- | --- |
| Cost lines of Agatha's and Miria's shops | Coins per coupon |
| Quest name "Mole Problems", an open Park quest line, `(n/m)` under the objective, the amounts asked for | Park quest card |
| `Captured Mobs: N` in the sidebar | Safari count |
| Layout of Fusion Box, Shard Fusion and Confirm Fusion; anything after "PURE REPTILE" | Fusion panel and log |
| Lottery and Beekeeper item in `/hotf` | Today's roll before the first new day |
| Locked shard and "Syphon N more" in the Hunting Box | Ready and locked marks |
| Chat of a Masterful capsule | Capsule card |
| Fig, Mangrove and Helix sack rows, `/hotf` prices and tier line, the Hunting Toolkit's name, the beacon's pause item | Wood rate, HotF costs, lasso, beacon |

## For others

- `Flatten Stats Menu is now enabled!` (recorded) also matches `chat.attribute.enabled`. It does nothing: the name is no
  known attribute.
- Finished Park quests also stand in the Quest Log as item names with step lines. We do not read them.
- `api` `EssencePatterns.LABEL` has no form for a cost on the label's own line (`Cost: 5,000 Bits`), which SkyHanni
  LoreCostUtils.kt reads. Whether a Starlyn shop uses it is not known.
