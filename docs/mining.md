# Mining (milestone 7)

Written 2026-12-14. Code: `features/mining` (module `mining`). Game knowledge: [game/mining.md](game/mining.md).
Issue #151 (part 1), roadmap area 7 (#32).

## Client cost (2026-12-21)

See the [measurements](own-cost.md#mining-results-windows-jdk-25-2026-12-21).
Cold, Goblin Raid, personal goblins and Mithril Gourmand reuse text readings across
updates. A remote pattern change invalidates the relevant readings. Commission matches
depend on the open jobs including progress, with ownership and Corleone health checked
on the live body. Positions, alert deadlines and counts still follow each update.

An empty Forge publishes its cleared values immediately and waits for the next widget
change. Chest timers share one active list until discovery, a change of state or location,
an unavailable block read or a reset. The HUD skips the chest count while the row is hidden.
Mineshaft block estimates depend on remaining pity and the ordered weights. Rate, staleness
and perk bonuses update independently. Gemstone pricing reuses labels and a formatter
while looking up fresh prices.

## Text audit (2026-12-17)

The [pattern table](game-state.md) records the source of each reader. Observed means a
reference mod reads that text. A local Hypixel recording is still needed to verify it.
The shared catalogue retains its verified widget list and adds `Pity` and `Pickaxe Ability`
from SkyHanni’s `TabWidget.kt`. Feature patterns carry their sources beside the constants.

- Both portal listeners accept `WOW! You found a Glacite Mineshaft portal!`. The Nucleus
  resets on `CRYSTAL NUCLEUS LOOT BUNDLE`. Older replay messages remain supported.
- Chest blocks start with `CHEST LOCKPICKED` or `LOOT CHEST COLLECTED`. Four-space
  reward rows can omit the count. Gem icons are stripped and `FTX 3070` stays one item.
- Sky Mall reads the square bullet under `Your Current Effect`, including a two-line
  goblin roll. HotM accepts progress after the level and a wrapped `Mountain!` requirement.
- Commission names and tags follow SkyHanni’s `HighlightMiningCommissionMobs.kt` and
  `MiningCommissionsBlocksColor.kt`. The route uses the same commission rows. Great
  Glacite Lake counts as a tunnel area, following `MiningApi.kt`.

The mining steps in `/sbu playtest` cover the remaining unsourced text. Record the
ability widget, 20-second warning, Fallen Star and Powder Ghast in `commissions`,
tier, spent tokens and upgrade prices in `hotm`, a party structure share in `hollows`
and any Pity menu title in `glacite`. The tab fraction itself is observed.

## Features

| Feature | Where | What |
| --- | --- | --- |
| `mining.monolith` | Dwarven Mines outside Glacite | Dark Monoliths learns spots on sight or confirmed collection, checks them and suggests the nearest unchecked spot |
| `mining.hud` | Dwarven Mines, Crystal Hollows, mineshafts | One card under the sidebar, cold meter when cold is above zero, then an event about to start (`Goblin Raid Soon`, amber), then each commission (`Goblin Slayer 64%`, `Done` in green); on the HUD the first two lines. With the details key (Left Alt) and in the editor: the pickaxe ability (`Ready` in green or seconds left), commissions done this session and per hour, each powder with `+46k/h`, the running event (on the sidebar too). Fades 10 s after the last commission, event or cold activity |
| `mining.metal` | Crystal Hollows | Metal Detector 3D search, next move, error radius, temporary waypoint and learned spots |
| `mining.quiet` | Crystal Hollows | Optional heat and Metal Detector sound filters |
| `mining.nucleus` | Crystal Hollows | Crystal progress, nearest missing crystal with distance, temporary structure and Nucleus waypoints |
| `mining.nucleus_profit` | Crystal Hollows | [Nucleus profit](#crystal-nucleus-profit-571), run costs, time and profile history |
| `mining.fossil_profit` | Dwarven Mines | [Fossil excavation profit](#fossil-excavation-profit-miningfossil_profit), scrap used and chisel charges |
| `mining.fossil_solver` | Dwarven Mines | [Fossil solver](#fossil-solver-miningfossil_solver), the next tile to dig and the chance to finish |
| `mining.scrap_fetch` | Dwarven Mines | [Scrap from the sacks](#scrap-from-the-sacks-miningscrap_fetch): one button beside the Fossil Excavator |
| `mining.fossil_muncher` | Glacite Tunnels, Great Glacite Lake and Dwarven Base Camp | [Fossil Muncher](#fossil-muncher-miningfossil_muncher) daily fossil, count or price and marker |
| `mining.compass` | Crystal Hollows | Wishing Compass trail solver, distance, fit error and a temporary waypoint |
| `mining.commissions` | same | Reads the `Commissions` tab widget. Pace per commission from its first reading (shown after 20 s of progress); alert `Goblin Slayer done` the moment one turns DONE. Tracker `commissions` (per profile) |
| `mining.commission_target` | Dwarven Mines, Crystal Hollows, mineshafts | Outlines matching mobs with progress labels and names the next mob or block on the Mining card |
| `mining.powder` | same | Reads `Powders`. Counts only gains, so spending powder in the Heart of the Mountain does not drop the rate and the ten seconds after a reset (refunded powder) add nothing. Tracker `powder` |
| `mining.forge` | every island | Reads `Forges`, counts each slot down between readings, alerts once per process (`Refined Diamond ready`, bell), also when the same short item starts again right away. Slots are saved per profile, so timers keep going on other islands and after a restart. Its own card under the Cookie/Bits card, no title, ready slots first; off by default (the alerts cover it), add it in the editor. While a slot is open it also names [the job that pays most](#what-a-free-forge-slot-could-earn) |
| `mining.call` | every island | [Call key](#calls-daily-bonus-and-the-commissions-menu): who is worth a call now, for one command key |
| `mining.commission_menu` | Commissions menu | Green border on what can be claimed, the percentage on the rest, grey at 0% |
| `mining.daily_commissions` | every island | Today's four bonus commissions, a row on the Mining card until they are done |
| `mining.forge_timing` | every island | [When to start long Forge jobs](#forge-under-cole-miningforge_timing) around Cole's Molten Forge |
| `mining.hotm` | every island | Perk levels, states and available tokens in `/hotm` |
| `mining.hotm_cost` | every island | Powder spent, planned upgrades, affordability and reset preview |
| `mining.sky_mall` | every island | Today's Sky Mall buff, rotation countdown and alerts for selected rolls |
| `mining.treasure_chests` | Crystal Hollows and Dwarven Mines | Personal chest countdowns, expiry warnings and powder per chest |
| `mining.chest_loot` | Crystal Hollows and Dwarven Mines | [Chest loot](#chest-loot-miningchest_loot): what treasure chests gave besides powder, in coins per chest and hour, and the robot parts still missing |
| `mining.hollows_lobby` | Crystal Hollows | [Lobby age](#lobby-age): day, join window and latest close |
| `mining.hollows_pass` | every island | [Crystal Hollows pass](#crystal-hollows-pass-mininghollows_pass): time left, a warning before it ends, the way to Gwendolyn |
| `mining.cold` | Dwarven Mines, mineshafts and the Critter Safari | Cold meter, measured time to freeze and escalating alerts |
| `mining.mineshaft` | Dwarven Mines and mineshafts | Pity, personal ETA, portal and party entrance countdowns |
| `mining.mineshaft_marks` | Glacite Mineshaft | [Mineshaft markers](#mineshaft-markers-miningmineshaft_marks), exit, ladder, places where a corpse can lie and seen corpses |
| `mining.corpse_profit` | Dwarven Mines and mineshafts | Frozen Corpse profit by type, key costs, valuable drops and a hover breakdown |
| `mining.ore_profit` | Crystal Hollows, Dwarven Mines and mineshafts | [Ore earnings](#ore-earnings) in /sbu earned |
| `mining.gem_profit` | Crystal Hollows, Dwarven Mines and mineshafts | [Gemstone profit](#gemstone-profit-348), active and live rates, Pristine share and sell tiers |
| `mining.ability` | mining islands | `You used your … Pickaxe Ability!` starts the countdown, `… is now available!` ends it and teaches the real cooldown (fuel tanks and pets included; a Sky Mall day is taken out of what is learned and put on the countdown only while it lasts); the `Pickaxe Ability` widget is read too. The card counts down and ends with Ready; `ready_alert` adds a small line without a sound (off by default) |
| `mining.events` | mining islands | `⚑ The … event starts in 20 seconds!` (alert off by default, chat and card say it), `… STARTED!` / `… ENDED!`, time left. An event that already runs when you join, or that you warp into, is read from the tab list (`Mining Event: …`, `Ends in: …`, needs the Event widget), without an alert. Rare alerts: Golden/Diamond Goblin, Fallen Star with the place, Powder Ghast with the place, mineshaft portal, Worm/Scatha |
| `mining.goblins` | mining islands | Dwarven raid panel, alerts and Superprotectrons. Personal Golden and Diamond Goblin countdown and distance on all three islands. |

Values (all in `/sbu values`, usable in rules and custom widgets): `mining.commissions`,
`mining.commissions_done`, `mining.commissions_session`, `mining.commissions_per_hour`,
`mining.commission_target`, `mining.commission_target_kind`, `mining.commission_targets`,
`mining.commission_target_near`, `mining.commission_target_unknown`,
`mining.powder_<mithril|gemstone|glacite>[_session|_per_hour]`, `mining.forge`, `mining.forge_ready`,
`mining.forge_free`, `mining.forge_next`, `mining.forge_best`, `mining.forge_best_hour`, `mining.ability`, `mining.ability_left`, `mining.event`, `mining.event_elapsed`, `mining.event_left`,
`mining.event_soon`. Triggers: `mining.commission_done` (`name`), `mining.forge_ready` (`item`),
`mining.commission_target_changed` (`target`, `kind`, `commission`),
`mining.commission_target_near` (`target`, `count`), `mining.event` (`name`, `state`), `mining.rare` (`what`).

Gemstone values under `mining.gem_` include `profit`, `profit_per_hour`, `profit_live`, `profit_total`,
`paused`, `rough`, `top`, `<type>`, `<type>_coins`, `pristine`, `pristine_per_hour`, `pristine_share`,
`missed`, `per_block`, `price_source`, `sell_advice`, `unpriced` and `partial`. Triggers with that prefix
are `pristine` (gem, count, optional value), `milestone` (coins) and `paused` (coins_per_hour, session).
Fire `mining.gem_reset` to start a fresh session.

Metal Detector values under `mining.metal_` include `state`, `distance` (metres), `readings`, `candidates`,
`x`, `y`, `z` (chest block), `error`, `hint`, `found_session` and `last_seconds`. Triggers with the same
prefix are `solved` (x, y, z, readings, error, learned), `found` (seconds, readings), `failed`
(reason `restarted`) and `all_tools`. Fire `mining.metal_reset` to clear the session.

## What a free Forge slot could earn

While a slot is empty or finished, the Forge card (`mining.forge`, off by default like before) adds `Next: Refined Umber 287k/h`:
the job with the most coins per slot hour. With the details key it lists two more, the best single run
(`Best per run: Mithril Plate 1.6M in 18h`) and the wait it counts with. Setting `advice` (default on).

- **Your rhythm (#1732):** a finished job keeps its slot until you come, so the wait is part of every job: coins ÷ (job + wait). It is the
  middle one of your last 20 waits, per profile, from the end of a job until the tab list shows its slot empty or busy again, at most a day
  each. Until three are known we take 6 hours, which is about right for two looks a day. For who stays beside the Forge short jobs
  lead again after three of them. No setting: how often minions are emptied (`items.minion_planner.empty`) is another habit.
- **Market:** material bought at once, product sold at once after your Bazaar tax. **NPC prices** (`prices.valuation`, Ironman):
  what the product sells for more than its material would. Any unknown price leaves the job out, so Perfect gems, whose crystal
  has no price, are never named.
- **Auction House:** our prices say what an item is offered for, not whether it sells. So only items that were seen selling count
  (`ForgeAdvice.AUCTIONS`, counted below), at the lowest of the current, the daily and the three-day price, after listing fee and
  claim tax. The row says `· Auction`. Each has a number of slots worth filling at a time; what is in the Forge already counts
  against it. Without a usual price, and with NPC prices, they are left out. To add one, count its sales first.

  | Item | Sold, two counts of 22 minutes | Slots at a time |
  | --- | --- | --- |
  | Gemstone Chamber | 22 and 12 | 3 |
  | Travel Scroll to the Dwarven Forge | 6 and 4 | 1 |
  | Topaz Rod | 3 and 4 | 1 |
  | Travel Scroll to the Base Camp | 4 and 3 | 1 |

  Counted in Hypixel's list of ended auctions on one evening (2026-12-31, US); other days may differ. Will-o'-wisp, drills and
  Divan pieces pay more on paper, but one or two were sold. The Spicy Goblin Omelette sold 4 and 5, but the omelette it is made
  of has no Bazaar price.
- **Left out too:** a loss, jobs under 30 minutes (nobody refills every 30 seconds), and products sold at once fewer than 500
  times a week: there the best buy order is one person's price.
- **Time** uses the same calculation as the recipe book. Your active Quick Forge level and Cole's Molten Forge multiply
  for jobs started now. Each unknown perk gives no discount. The widget value `mining.quick_forge_level` comes from
  `/hotm` on this profile. It reads zero when locked or disabled and stays available while Heart of the Mountain,
  its cost planner, Mining Weight or the Forge is on.
- **Recipe requirements** apply to both the hourly picks and the best single run. Jobs above your Heart of the Mountain
  tier or collection tier drop out. Open Mining Collections to update the picks for this profile. A collection missing
  from the full page counts as unstarted. Either the tier or the co-op amount can unlock a recipe. The card lists only
  requirements it still needs to check (`HotM 7, Tungsten VI`). It uses the recipe book's table even with the book off.
- Locked slots do not count. Empty slots are remembered per profile for the other islands.

**Not verified yet:** that instant sells a week mean what we take them for.

## Forge under Cole (`mining.forge_timing`)

Cole's **Molten Forge** takes a quarter off a Forge job that starts while the perk is active. Two lines, each once per
term, only with an open slot and only for a profile that has run a job of four hours or more:

- **Before it ends:** `Forge bonus ends in 3h 00m · 2 slots open`, on every island. Cole may be mayor, minister or
  borrowed by Jerry, then the time is that of Jerry's next step. It says `may end` while Cole leads the next vote. Setting `last_hours` (default 3, 0 = off).
- **When waiting pays:** `If Cole wins in 10h 00m, Forge jobs over 1d 16h are done sooner when you start them then`.
  A job of length T started now ends after T, started under Cole after the wait plus ¾ T. Waiting wins when the wait is
  shorter than a quarter of T, so the line needs a job that long among those you have run. It needs Cole in the lead and
  the `Forges` tab widget in view. Setting `wait` (default on).

In the recipe book, Forge recipes also show their time if started now while the perk is active.
Open slots are the `EMPTY` ones of the tab widget plus finished jobs. Locked slots do not count.
The trigger `mining.forge_bonus_ending` carries `seconds` and `slots`.
**Not verified yet:** that a running job keeps its shorter time after the term, and Quick Forge together with the perk
(both shorten by a share, so the comparison holds). No text of the Forge menu itself is read, because no mod or
recording shows it.
## Mined blocks

Mining islands break blocks on the server ([game/mining.md](game/mining.md)), so the client's own break event
(`BlockBroken`, a prediction) may never come. Mining features therefore listen to the experimental
`api.world.BlockMined`, which works either way and tells each block once (`MinedBlocks` in `domain`):

- **Predicted:** the client breaks the block itself. If the server refuses and breaks it later, or confirms it, it stays one block.
- **By the server:** the server turns a block into air or bedrock, Mithril into Titanium, stone into a treasure chest or a Living Metal
  Snake's block back into the wall (SkyHanni `LivingCaveSnakeFeatures.kt`), and you were
  digging that very block within the last 750 ms. Digging is the first hit and every tick the button is held on the block, so
  the answer still counts when a slow connection brings it after you moved on to the next block.

Blocks taken away anywhere else are another player's or Mining Spread's and are not told. A block that grew back counts again.
It comes before the `BlockChanged` of the same block. If another player finishes the very block you are digging, it counts as yours:
nothing the client receives tells the two apart.

SkyHanni (`MiningApi.kt`, `PowderChestTimer.kt`) reads the server's changes on these islands and finds the ore still in place when they
arrive, so there the second way is the expected one. SkyHanni also waits for the break sound, and its own setting warns that the sounds
may not arrive; we need none. It also shows that the spread blocks go before the player's own, which Flowstate and the spread map allow for.

Used by gemstone profit, Flowstate, the spread map, Mineshafts (`count_breaks`), Dark Monoliths, treasure chests, Glacite gem veins,
the Puzzler and Hollows veins, and outside mining by Yang Glyphs, the Frog Mask, Galatea plants, Floor Drops, Rift Timite and the
Living Metal Snake: there too the reference mods act on clicks, item gains or the server's change, never on a predicted break. **Not checked live by us:** step 9 of `/sbu playtest start quick` (mine one gem vein) shows it at once.

## Crystal Nucleus (314)

The mining card counts found and placed crystals together. It lists missing gems and routes to
the nearest known structure still needed, then to the Nucleus until the last gem is placed.
Hold the details key for each gem's status and whether a missing gem's location is known.
The `Crystals` tab widget corrects chat progress one gem at a time. Unrecognised statuses go to
the debug report and leave progress intact. A found name must follow the header within two
chat lines and one second. The loot bundle starts a fresh run and keeps the locations.

**Still to bring** appears after the first found or placed crystal. It lists supplies for missing
crystals. Hold details to see each requirement and whether it is ready. `mining.nucleus_bring`
is the row text, empty when quiet and withdrawn outside the Hollows.

- Wait for an inventory snapshot. Only an exact sack zero and no carried copy prove a shortage.
  A missing entry or estimated zero is unknown. Check all five egg colours and both Sapphire
  options. Positive sack counts work for eggs, the Apparatus and parts. Move a stored key into inventory.
- With no parts, suggest a Precursor Apparatus. With some, count distinct parts still needed,
  crediting those Professor Robot already accepted by name. All 13 IDs match the bundled
  `core/src/main/resources/skyblockultimate/recipes.json`.
- A key count drop inside the Jungle Temple counts as using it. King's Scent in Tab counts as
  giving the egg. Professor Robot's completion or acceptance of the Apparatus covers Sapphire.
  These observations survive returning to the same lobby in memory. The loot bundle clears them
  for the next run. Dropping a key in the Temple can look like a hand-in, and losing the scent
  (after 20 minutes, or in water) before the crystal is taken asks for another egg. Check both cases live.

Locations stay local to the last eight lobbies in memory. An area entry moves toward the
farthest point reached from the entrance in the first minute (lowest Y in Khazad-dûm).
A solved Wishing Compass takes priority over area entry, named party coordinates over
the compass, and a structure NPC over all three. **about** marks area and party estimates.
The compass can display its own marker. Nucleus avoids duplicating that marker.

Under `mining.nucleus`, `waypoints`, `nucleus_waypoint`, `party_coords`, `hud` and `alert_ready`
default on. Enable `chat` for a local line on first learning a structure.
Values under `mining.nucleus_` include `found`, `placed`, `missing`, `known`, `next`,
`next_distance` in blocks when available, and `runs` this session. Triggers with that prefix
include `crystal_found` (crystal, found), `crystal_placed` (crystal, placed), `ready`,
`completed` (runs) and `structure_learned` (structure, source). Fire `mining.nucleus_reset`
to forget this lobby's locations and clear progress.

### Not done yet

Record a full run with the Crystals widget enabled to confirm
its lines and status words, header and name spacing and separation, placement, keeper, NPC
and bundle wording, and the party prefix. Check each sidebar name (especially Khazad-dûm),
where the area switches between entrance and centre, and the Nucleus at (513, 106, 524).
The documented 621 × 157 × 621 map is consistent with the assumed bounds X/Z 202–823 and
Y 31–188. The endpoints need confirmation. Profit is `mining.nucleus_profit` (#571).
The [Hollows places book](#crystal-hollows-places-mininghollows_locations) also tracks King Yolkar
separately. His dialogue no longer marks the Goblin Queen's Den.

## Crystal Hollows places (`mining.hollows_locations`)

| Place | Sidebar | Local confirmation |
| --- | --- | --- |
| Jungle Temple | Yes | Kalhuiki Door Guardian or Amethyst |
| Mines of Divan | Yes | Keeper or Jade |
| Goblin Queen's Den | Yes | Amber |
| Lost Precursor City | Yes | Professor Robot or Sapphire |
| Khazad-dûm | Yes | Topaz |
| Fairy Grotto | Yes | — |
| Dragon's Lair | Yes | Golden Dragon |
| Corleone | No | Boss Corleone, once he has been in sight |
| King Yolkar | No | King Yolkar |
| Odawa | No | Odawa |
| Xalx | No | Xalx |
| Key Guardian | No | — |

The Nucleus and Hollows helpers share one in-memory book for the last eight server IDs.
An ID revisited more than 700 minutes after first sight starts fresh. Restoring a lobby is silent.
From weakest to strongest, evidence is area entry, solved compass, named party share, local
confirmation and manual edit. **about** marks area and party estimates. Walk farther
from the entrance during the first minute to refine a pin, or lower in Khazad-dûm. Crystal
names need the found header and matching area. Ambiguous compass targets are ignored.
Corleone can move the pin by more than eight blocks. The Nucleus draws missing gems when
its waypoints are on. Hollows can keep showing the other structures for return visits.

Use `/sbu hollows` to list this lobby, `add <place> [x y z]` to mark coordinates or your feet,
`remove <place>` to forget one or `reset` to clear this lobby. Use `share [place]`, bind
**Share Hollows location**, or type `!ch [place]`. Without a name, the current area wins,
then the nearest known place within 100 blocks. The first Enter fills a party draft.
Review it and press Enter yourself to send. Prefix the token with `/gc` or `/cc` for guild
or co-op. Each draft names one place because Skyblocker reads only the first coordinate
triple and can pick a label from anywhere in the line. No positions are uploaded.

Under `mining.hollows_locations.`, `enabled`, `waypoints`, `crystal_places`, `read_party`
and `incoming_line` default on. The active Nucleus's `party_coords` switch also applies
to crystal shares. `found_line` defaults off. Set `share_token` to change `!ch`.
The default `share_format` is `skyblocker` (`Fairy Grotto: 512, 70, 512`).
Choose `patcher` for `x: 512, y: 70, z: 512 | Fairy Grotto`.

Values under `mining.hollows_locations_` are `known`, `names`, `nearest`, `nearest_distance`
and `details`. Unknown values stay empty. Triggers use the same prefix with `learned`
(place, evidence, x, y, z, sender), `received` (place, sender), `filled` (place, channel)
and the command's `edit` (action, place and coordinates when adding).

### Not verified yet

- Check sidebar names, especially Khazad-dûm and Dragon's Lair, and confirm pins move inside each area.
- Record full Odawa, Xalx and Golden Dragon lines, the Boss Corleone tag and the Amethyst temple pin.
- Check ranks and emblems, one line per new party place and a named waypoint on a Skyblocker client.
- Confirm silent same-lobby returns and the 700-minute lifetime.

### Not done yet

Lobby-wide crowd data and automatic Key Guardian detection remain open.
See the [Hollows map](mining.md#crystal-hollows-map-mininghollows_map) for this lobby’s pins.

## Crystal Nucleus profit (#571)

Opening the Crystal Loot Bundle gives one local line such as **Nucleus run +1.2M in 9m 42s**.
Hover for stacks, cheaper items grouped together, charges, powder, HotM XP, time, net and
profile average. Set the hover minimum to zero to inspect every stack. A missing price shows
as **no price**. A missing cost makes the run net read **price unknown**. Numeric totals use known prices only.

The **Nucleus** card shows session net, active coins per hour, runs, average, costs, last run,
the three highest-value drops, profile best and profile average. **Loot bundle · Not opened yet** appears
more than five seconds after completion and clears when the loot banner arrives. Time runs
from the first crystal found, placement or Keeper confirmation to that banner, including any
wait to collect. Runs without a start or over two hours have no time. The per-run hourly rate
uses that duration. The card uses the tracker's active time, which excludes gaps over three
minutes and needs 20 active seconds before it shows a nonzero rate.

Bundle rewards are the indented lines in the Crystal Nucleus loot block. There are no other
bundles to unpack here. A name ending in `Bundle` is priced as its own item. Fine gems can
also appear in [Gemstone profit](#gemstone-profit-348). The trackers are separate, so adding
their profits can count gems twice.

Prices freeze when the block closes at the separator, next banner or three-second timeout.
Items use the higher of NPC and market value. For a book without an enchantment in chat,
the next matching inventory gain supplies the price key and freezes that book's value.
The summary waits up to 15 seconds. Leaving the island or switching profiles ends the wait.
Unresolved books stay visible at **no price**. History keeps per-item quantities and the number of
runs containing each drop. On Ironman, Stranded and Bingo rewards use NPC prices and the run has no costs.
**or more** marks totals that miss loot without an NPC price. Powder counts by kind and can contribute coins. HotM XP counts
separately without a coin value.

**Costs.** By default each run pays for one Jungle Key and one basic Goblin Egg. Sapphire
auto charges all six robot parts if Professor Robot named any part this run. With just the
completion or “Wait a minute” dialogue it infers one Precursor Apparatus. With no dialogue
it assumes six parts. Override this if a hand-in was missed. Buy prices estimate replacement
cost and sell prices estimate foregone proceeds. Changes affect future quotes only.

**Settings** under `mining.nucleus_profit.`

| Setting | Default | Effect |
| --- | --- | --- |
| `enabled`, `chat` | on | Feature switch and local summary |
| `hover_min` | 20,000 | Group cheaper stacks, 0–1,000,000 |
| `cost_price` | buy | `buy` or `sell` |
| `jungle_key`, `goblin_egg` | on | Charge each assumed hand-in |
| `sapphire` | auto | `auto`, `parts`, `apparatus` or `none` |
| `powder_coins` | 0 | 0–1,000 coins per powder |
| `valuable`, `valuable_alert` | 1,000,000, on | Stacks above this value trigger a rule. Optional title and sound. Range 0–1,000,000,000 |
| `only_nucleus` | off | Limit the card to the Crystal Nucleus area |

**Values.** The session net is `mining.nucleus_profit`. Append the suffixes below to that id.

| Scope | Suffixes |
| --- | --- |
| Session | `_per_hour`, `_runs`, `_per_run` after a run, `_cost` (positive), `_powder`, `_top`, `_unpriced`, `_waiting` |
| Last run | `_last` (display), `_last_coins`, and when timed `_run_seconds`, `_run_per_hour` |
| Profile | `_total`, `_runs_total`, `_average`, `_best`, `_average_seconds` over timed runs |

**Triggers.** `mining.nucleus_profit_run` carries `profit`, `loot`, `cost`, `items` (units),
`seconds` (zero if untimed), `partial` and session `runs`. `mining.nucleus_profit_valuable`
carries `item`, `count` and `value`. Fire `mining.nucleus_profit_reset` to reset the session
and keep profile history.

**Not verified yet.** Use `/sbu record` for a full parts run and ideally an apparatus run.
Check completion lines, banner spacing, REWARDS, indentation, x2 versus 2x, gem glyphs,
typed and unnamed books, powder, HotM XP and separator. Capture Professor Robot at each
hand-in to settle the “wait” and “lost count” inference. Capture King Yolkar's egg and the
Jungle Temple key use, confirm the sidebar says Crystal Nucleus and list every reward or
cost with “no price” to check `idForName` coverage.

**History.** `/sbu nucleus` lists every reward this profile has had with its odds (1 in N runs), `/sbu nucleus last`
the last ten runs. The Bal pet and the Bal Shard come from Bal, not from the bundle, so they are counted apart
and fire `mining.nucleus_profit_bal`.

**Not done yet.** No key or egg detection from inventory or chat,
per-item price source selection or hiding, RNG meter expected value, party or chat sharing,
or changes to the separate crystal progress feature.

## Commission targets

Enable the Commissions widget in `/tab`. The Mining card shows the first recognized open
target in tab order, such as **Goblin · 3 near** or **Titanium (Royal Mines)**. Its kind is
`mob` or `block`. The list value keeps one line per open commission, including entries like
`Mystery: unknown`. The unknown count helps identify gaps in the name table. Progress alone
does not fire the changed trigger. DONE and 100% remove targets immediately, even between
mob reads. Island, server and profile switches discard the old widget until a fresh reading.

Settings under `mining.commission_target` apply to all open kill commissions. With `highlight`
on (default), the feature requests mob reads only while a kill is open. It matches name parts
without regard to case. A plain Team Treasurite tag with 1,000,000 max health identifies Corleone. The nearest 30 matching bodies get outlines and the
nearest 10 get progress labels like `Goblin Slayer 64%`. Neither shows through walls.
`labels` defaults on and `color` defaults to ARGB `FFFFD54F`, also used for invalid input.

The near count covers all outlined mobs. When it rises from zero, the near trigger names
the nearest match and reports the total. `near_sound` adds a ping (off by default).
Both share `repeat_seconds`, default 30, range 5–600.

Elusive Goblin Slayer (Golden Goblin Slayer until patch 0.24.3) marks Golden and Diamond Goblins. It has no place on the
route, because those come to whoever mines. Boss Corleone Slayer is the full name of the Corleone commission.

**Blocks.** With a mining tool in hand, the nearest 12 blocks an open commission asks for get an outline: within
8 blocks, in sight, never through walls, and only in the right area (Royal Mines Titanium nowhere else). `blocks`
is `titanium` by default, since it hides among other blocks. `all` adds Mithril, gems, Glacite, Umber and Tungsten,
`none` turns it off. Which block is what follows the [block table](#block-table). The commission ends the outlines at once.

**Not verified yet.** Some aliases still need a recording. Record the Glacite Tunnels and mineshaft commissions, Goblin
and Weakling, Golden Goblin, Goblin Raid, Ice Walker versus Glacite Walker, the Treasure
Hoarder spelling, Star and Crystal Sentry, Automaton, Yog, Thyst, Sludge, Team Treasurite
and Corleone. Check that each tag gives `MobReader` a mob with a body box.

## Calls, daily bonus and the Commissions menu

**One key for every call.** `/sbu key set 1 call {mining.call}` and bind Command key 1. `mining.call` names one contact, or nothing:

1. `fred` for a minute after he answered on a bad signal, until a menu opens (`redial`).
2. `mismyla` while a commission on the tab list is DONE.
3. `fred` while something in the Forge is ready.

Each press sends one command; without a contact to call it sends nothing. `mining.call_why` gives the reason. It is empty in
mineshafts, dungeons and Kuudra. Only contacts you have count: open your Abiphone once on the page that lists Queen Mismyla or
Fred (`Left-click to call!`), and it is remembered per profile. Removing a contact later is not noticed: turn off `hint`.

With `hint` on, the notice for a finished commission adds `/call mismyla`, unless you carry a Royal Pigeon or someone who takes
commissions stands within `near` blocks (40). While that call is the quicker way, the commission route leaves out its **Hand in** stop. The
distance comes from the commission route; with that feature off the hint always shows.

**The Forge.** Items that get ready together share one notice (`2x Refined Diamond, Titanium Drill ready`). `go` chooses the
command in it: Fred if he is a contact, `/warp forge` (needs its travel scroll) or none. `/sbu key set 2 warp {mining.forge_warp}`
works only while something is ready and you are not at the Forge, in a mineshaft (no way back in), in a dungeon or in Kuudra. In those
two the notice and `mining.forge_ready` event wait until you leave. `remind_minutes` (0, off) adds one later notice for what still waits.

**Daily bonus.** The first four commissions of the day give extra HotM XP or powder ([guide](game/guides/commissions.md)). Each
`Commission Complete!` line counts one, per profile, across islands and restarts, until midnight Hypixel time. The Mining card
shows `Daily bonus 3/4 · resets in 5h 12m` beside your commissions and drops the row at 4/4. “At least 3/4” means counting began during
that day; then the row waits for the first one. Values `mining.daily_commissions`, `_left`, `_reset` (seconds), `_partial`; event `mining.daily_commissions_full`.

Not proven live: whether the bonus counts at completion or at the hand-in, the lore of started commissions (only `0%` has a
reference), whether an Abiphone must be in the inventory, the words of a bad signal
from Queen Mismyla, and whether the scrambled letters in one from Fred are the real ones (the wiki has his four sentences). Her call stays on the key
anyway until the commission is handed in.

## Commission route (#362)

Enable the Commissions widget in `/tab`. In the Dwarven Mines, Glacite Tunnels and Crystal
Hollows, `mining.commission_route` numbers open destinations from your feet. Each leg goes to
the nearest remaining place, breaking ties by name. Two jobs at Lava Springs share a label.
For a group of veins only the nearest one on that leg appears. The first stop is the shortest walk where ways are known
([how](combat-fishing.md#the-ground-itself-1612)); the later legs and all distances are straight lines.
The route updates on widget, area and spot changes and after moving over 16 blocks. Position
and arrival checks run every 10 ticks. Reaching a stop leaves it visible until completion.

A line leads to the first stop around walls, filled dots over ground you have walked and hollow ones over ready-made paths
([walked paths](combat-fishing.md#walked-paths-worldwalked_paths)). Without an open commission there is none. In the Tunnels a line to your
[chosen gem](#glacite-gem-veins-miningtunnel_gems) goes first. It hides on arrival, with `markers` off and while [another guide](combat-fishing.md#one-line-at-a-time) leads.
A stop is left only 10 blocks outside `arrive_radius`, so running through one draws no line back to it, and the last way stays for 2 seconds in the air after a teleport (Marc's recordings, 2026-12-30).

### The next commission at once

The tab list only changes every three seconds (measured in our recordings). So `CommissionBoard` lets two quicker sources go
before it, for the route, the targets, the gem veins, the Mining card and the calls:

- **Done:** the line `… Commission Complete!` ends a commission in that tick, and its stop goes.
- **Next:** the Commissions menu (King, emissary, Royal Pigeon or Queen Mismyla) shows the new one in place of the one you
  claimed. The route leads there while the menu is still open; you need not point at the book.
- **Backup:** what the two say holds until the tab list says the same, for 6 seconds at most. Then the tab list counts.

A menu page without one name in common with your commissions is another island's page and changes nothing, and neither does one with
a book we do not understand or with one missing. The Commissions widget still has to be on in `/tab`.

The lore of a book is known from other mods and the wiki, not from a recording of ours: intro, name, task, `Rewards`, `Progress`
and the percent. Not checked live: whether the menu fills the claimed place in the same menu or opens a new one (both work).

### Veins that run out

In the Glacite Tunnels the route only leads to veins that still have something (`VeinStock`, shared with
[gem veins](#glacite-gem-veins-miningtunnel_gems)). There is no setting for it.

- **The pocket you mine:** when the blocks left in view last about 8 more seconds at your own pace (3 to 12 blocks), the
  route goes on to the next place, so the line is there before the last block is gone. If more ore comes into view, it stays.
- **A place somebody emptied:** within 10 blocks and with a clear line to it, fewer than 4 blocks in view in three looks
  (1.5 seconds) mean it is empty, and the next one takes over.
- **Coming back:** an emptied place counts again after 2 minutes for Umber and Tungsten and 3 for gems and Glacite, or as soon as you see ore
  there again. One that is back does not turn you round on your way to another. If all are empty, the route leads to the one that is back first.
- **Which is next:** the shortest walk among the five nearest, over the ground your game has loaded and known paths, not the straight line: the nearest is often a level above
  or below. Another place has to be 30% shorter to replace the one you are walking to.
- **A vein no list knows:** while you mine there, it is the stop.

Only ore with a clear line from your eyes counts (api `VisibleBlocks.inSight`). Nothing behind a wall is
read, also not that it came back. Not checked live yet: the block ids of Umber and Tungsten against decoration, the
distances above, and what the server puts in place of a mined block.

DONE removes the job immediately. With `hand_in` on, one green **Hand in** stop, without a list of what is done, points to
the closest known King or emissary. In Dwarven Base Camp or Glacite Tunnels, or for a completed
Glacite collector, it uses Lissandra. A Royal Pigeon in your inventory is noticed by itself and replaces
the stop. Set `pigeon` if you keep it elsewhere. Save only unlocked NPCs.

The five Hollows zones start with approximate centres derived from the island bounds. The Mines and
Tunnels places in `data/mining/commission_places.csv` come from the island graphs of
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (MIT, notice beside the file), built by
`tools/mining/build_places.py`. The graph's points are where the mapper's eyes were, so our heights are one lower: the feet
(#1300; five of the six emissaries then stand at the height Skyblocker has for them, Ceanna one above it). **Not verified yet** in the game by us:

- **Areas:** one ore spot inside the area with the shortest average walk to the rest of it (a Glacite Walker
  or Goblin spot for those slayer jobs). Large areas have more ore elsewhere. Skyblocker marks other points for
  the same jobs, 28 to 66 blocks from ours.
- **King, six emissaries, Lissandra:** within two blocks of the wiki's coordinates
  ([commissions](game/guides/commissions.md#where-to-claim)) and three of Skyblocker's marks.
- **Tunnels veins:** 6 Aquamarine, 8 Citrine, 4 Onyx, 8 Peridot, 43 Tungsten and 56 Umber spots, of which the
  nearest is the stop. Nine of the gem spots are from [Skyblocker](https://github.com/SkyblockerMod/Skyblocker)'s list
  (LGPL-3.0-or-later), those further than 16 blocks from every known one of that gem; closer ones are the same vein. Its Onyx marks are
  the same as ours within 4 blocks. The 14 spots of [Coleweight](https://github.com/Ninjune/coleweight) (MIT) add none:
  9 are ours already, and 5 name another gem than the newer lists do for the same place. If you have seen a vein yourself and there is no known way to the
  bundled one, the line leads to yours. The file's other six gems are for [gem veins](#glacite-gem-veins-miningtunnel_gems) only.
- **Empty:** Glacite (not in the source), Royal Palace and Dwarven Base Camp (no job leads there).

Emissaries only take commissions from Milestone I on (5 commissions). Bundled emissaries are therefore used
once `mining.commissions` has counted five finished and handed in on this profile, or once Heart of the Mountain 3
was read, which nobody has with fewer. Until then the stop is the King.

Your own places win over bundled ones. After three seconds inside
a recognized sidebar area, the mod averages up to 200 position samples and saves them across
restarts. Turning off `learn` keeps existing averages. Use `/sbu waypoint` on that island to
override a point by name, ignoring case, e.g. `cr Lava Springs`, `Glacite Onyx`, `King`,
`Emissary Carlton` or `Lissandra`. Learning a general area does not locate a specific NPC or vein.

Settings under `mining.commission_route` include `markers`, `labels`, `max` (first 3 markers,
1–6), `arrive_radius` (12 blocks, 4–48), `color` and `color_hand_in`. Rules and widgets can
read the multiline `mining.commission_route` even with markers off. Its suffixes are
`_next`, `_next_distance` (whole blocks), `_stops`, `_unknown` (places listed with ? and no
marker), `_placeless` (jobs without a fixed destination) and `_hand_in`. Triggers use
`_changed` (next, stops), `_arrived` (place, commission) and `_learned` (place, source; the first place of your own).

### Not done yet

- Run `/sbu record` through Cliffside Veins, Lava Springs, Rampart's Quarry, Royal Mines,
  Upper Mines, Great Ice Wall, Goblin Burrows, Royal Palace and the King, every unlocked
  emissary, Base Camp and Lissandra, several veins of each Glacite material and all five
  Hollows zones. Check exact sidebar names at commission spots, tab area prefixes, Glacite
  names, learned centres against actual mining zones and derived centres against Hollows zones.
- Moving waypoint sets to the data repo needs a core loader change.
- No paths between the Mines and Base Camp, milestone unlock detection, Fallen Star,
  Raid or Raffle locations, mineshaft commissions or dedicated HUD card. A later Mining
  card line could use the next-stop values.

## Metal Detector (#264)

Stand still with the detector for ten ticks. The mining card counts matching spots and reads.
Follow the suggested eight-block step and pause again. The solver compares six directions,
including up and down, choosing the one that produces the most distinct predicted tenths of
a metre. A missing position hook shows “Position unavailable”.

The first reading within 150 m seeds a hollow sphere of integer corners at Y 31–188.
Each additional reading narrows it with 0.3 m slack. From four readings, one miss up to
1.5 m is allowed, including an earlier miss. Lowest RMS distance error wins when the whole
group is within 1.5 blocks of that point. The displayed radius is the farthest remaining
alternative. A distant contradiction (all misses over 3 m) starts a fresh search.

The settings under `mining.metal` default on, except `chat` (off since #1118) and `stop_with_tools`. `candidates` outlines 2–12 alternatives,
`waypoint` marks the answer temporarily, `beam` adds a distance label and beam, and `chat`
announces the place and, once dug up, how many seconds it took. `all_tools_alert` announces the complete set of four Dwarven tools,
rearming when a reading sees one missing. `stop_with_tools` ends the search while you carry all four. With `learn`, opening a solved chest within eight
blocks saves its offset from the nearest seen Keeper in the profile's `mining_metal` tracker
(up to 200 spots). A unique match with a known place can solve in one read.

Known places are your own and 42 bundled ones (`data/mining/metal_chests.csv`). They count from the centre of the
Mines, which follows from any Keeper's name tag in view. Keepers that disagree give no centre. Centre offsets and
places come from Skyblocker's MetalDetector.java (LGPL-3.0-or-later). SkyHanni-REPO's `MetalDetectorChests.json` (MIT) has
39 of the same 42, counted from another corner 5, 17, 5 away. SkyHanni finds that corner by looking for
barrier blocks, which the player cannot see, so we do not. **Not verified yet**, and a chest elsewhere is still found
by the ordinary search: the next read takes a wrong mark away.
Finding treasure clears markers and keeps session statistics. Changing servers, leaving the
island or changing to a known non-Divan area clears the session.

Record the observed action bar (`TREASURE: 79.2m`, including glyphs and spacing), the
`You found … with your Metal Detector!` line, the exact area and Keeper of Diamond, Lapis,
Emerald and Gold names in `Mobs`. Check feet versus eyes, corner versus centre, the assumed
one-block offset above the chest and whether 0.2 blocks over ten ticks covers server lag.

## Wishing Compass (#251)

Use a Wishing Compass, move at least eight blocks sideways and use it again. The mining card
shows the destination, distance from the latest observed eye position and ± RMS ray distance in
blocks. This measures agreement between trails, not a guaranteed search radius. Further uses
refit the answer, including the third charge. Compasses with a UUID contribute at most three
good rays each. Other compasses can contribute in the same lobby. Use `/sbu compass reset`
before changing targets. Leaving the Hollows, an area or server change or the failure line also resets it.

The observer watches `minecraft:happy_villager` for three seconds or two seconds of silence.
The first point must be within four blocks of your eye. At least eight points within 2.5 blocks
of a forward ray are needed for a principal-axis fit. A pair must differ by at least three
degrees from parallel in either direction. The least-squares intersection uses all good rays.
Coordinates are limited to x/z 202–823 and y 31–188. The solved zone determines the name,
even when starting in the Nucleus. A Jungle Key in inventory selects the Temple door and
King's Scent in tab selects the Queen. A point in the middle is the Crystal Nucleus, where the
compass leads once all five crystals are found. Missing evidence leaves both possibilities visible.

When the particle hook is unavailable, aim along the trail and use the compass again within
five seconds to correct the original look direction. Clicks always pass through to the game.
The first solve produces one local chat line. Refinements replace the temporary waypoint
and world shapes without touching saved markers. Under `mining.compass`, `enabled`, `waypoint`,
`beam`, `chat` and `aim_fallback` default on. `max_error` defaults to 12 blocks.

Values under `mining.compass_` are `state`, `hint`, `target`, `x`, `y`, `z`, `error`, `rays` and
`distance`. Triggers use the same prefix with `solved` (name, x, y, z, error), `refined`
(error, rays) and `failed` (reason). Skyblocker uses two observations. This solver also
handles skew trails, refines the fit and provides aim mode. SkyHanni and SBO have no equivalent.

**Unverified** until a live capture confirms particle identity, spacing and timing, the failure
line, tab hints, zone boundaries and the Jungle Temple door offset. Record the visible trail
and actual destination coordinates alongside chat. Ordinary fact replay lacks particle positions.

## Mineshaft pity and cave-in (#334)

On `mining_3`, turn on **Pity** in `/tab`. The mining card shows progress, a meter,
estimated odds per block and time to the guarantee in the Glacite Tunnels and Dwarven Base Camp.
Hold the details key for blocks left by class, session and lifetime shafts and average progress
at spawn. A saved reading shows its age until the next observation. After ten seconds in either
area without the widget, the setup hint takes priority. Opening a menu with “Pity” in its title
also updates the counter from matching lore. Neither source needs client block breaks.

The maximum comes from the fraction. In `auto`, the first change at least ten seconds from the
baseline determines the direction per profile. Until then the numerator is treated as progress.
Pace uses changes over ten minutes, skipping gaps over three minutes. ETA needs at least one
minute of active observations. Island, server and profile changes clear the pace window.
Each block estimate rounds remaining points divided by weight up. The default weights are
`tunnel gemstone=10, titanium=8, gemstone=8, tungsten=4, umber=4, glacite=4, mithril=2`, the values
since 0.23.5. Tunnel gemstones are Aquamarine, Citrine, Onyx and Peridot; a list without them counts every
gemstone alike. Invalid entries are ignored, with defaults if none survive.

The estimate is 1 in N, with N equal to remaining points divided by
`1 + 0.0075 × Surveyor level + 0.10 if Core of the Mountain is at least 9` (minimum N of 1).
Missing HotM ranks contribute zero and add **or better**. Tunnel Vision gets a label for
30 seconds after use. Its uncertain bonus is excluded from the number.

The existing portal chat match starts a countdown and resets progress. Mining Events still owns
the spawn alert and Hypixel's message stays intact. Tracker `mining_mineshaft` saves the last
progress, maximum, reading time, learned direction and last spawn per profile. Only fresh
measurements contribute to the average. On island `mineshaft`, the entrance clock starts on
first detection, keeps running through repeated observations of the same server and warns
while friends can still warp in. Cold supplies the freeze estimate. Leaving, including death,
records `mineshaft_seconds` and `mineshafts_entered`.

Settings under `mining.mineshaft` include `pity` (card), `pity_alert`, `pity_steps` (90),
`direction` (auto, progress or remaining), `weights`, `stale_minutes` (30, range 1–1440),
`portal_seconds` (30, range 10–120), `portal_alert` (off), `cave_in`,
`cave_in_seconds` (60, range 10–300), `cave_in_warn` (15, range 0–55, zero disables),
`cave_in_alert` (off), `cave_in_chat` (off) and `count_breaks` (off). Other switches default on.

| Values under `mining.` | Meaning |
| --- | --- |
| `mineshaft_pity`, `mineshaft_pity_max`, `mineshaft_pity_left`, `mineshaft_pity_percent` | Progress, maximum, remaining points and percent |
| `mineshaft_pity_state`, `mineshaft_pity_direction`, `mineshaft_pity_age` | live/stale/no_widget, up/down/unknown, age in seconds when stale |
| `mineshaft_pity_per_minute`, `mineshaft_pity_eta`, `mineshaft_blocks_left` | Points/min, ETA in seconds when available and one line per class |
| `mineshaft_chance`, `mineshaft_chance_partial`, `mineshaft_tunnel_vision` | N to one decimal, missing rank flag and boost label flag |
| `mineshaft_portal_seconds`, `mineshafts_session`, `mineshafts_total`, `mineshaft_average_at_spawn`, `mineshaft_since_last` | Active countdown, counts, known average and seconds since last spawn when known |
| `mineshaft_cave_in`, `mineshaft_elapsed`, `mineshaft_time_left` | Seconds until closure (zero when closed), time inside and optional Cold estimate |
| `mineshaft_breaks_seen`, `mineshaft_show_pity`, `mineshaft_warn_seconds` | Debug breaks, card visibility and warning threshold |

| Trigger under `mining.` | When and fields |
| --- | --- |
| `mineshaft_pity` | Highest new step per jump, rearmed on spawn or when the progress falls (`progress`, `max`, `percent`) |
| `mineshaft_spawned` | Portal chat in the Dwarven Mines (`progress`, `known`, `session`, `total`). Ignore progress when known is false |
| `mineshaft_portal_closing` | Ten seconds left (`seconds`) |
| `mineshaft_cave_in` | Entrance warning or closure (`state` of warn or closed, `seconds`) |
| `mineshaft_left` | Exit (`seconds`) |
| `mineshaft_reset` | Fire to reset session counts only |

**Kind of shaft.** The sidebar names each mineshaft with a short code. The card's **Shaft** row gives the name for
all 34 kinds and how many shafts ago you had one. `/sbu shafts [name]` lists the kinds this profile has entered with
their share and age. Write names in `mining.mineshaft.kind_alert` ("vanguard, ruby crystal") for a notice and a sound
on arrival. It is empty by default. Values are `mining.mineshaft_kind` and `mining.mineshaft_kind_since` (absent on the first of a
kind). `mining.mineshaft_entered` fires once per shaft with `kind`, `since` and `seconds` (-1 when unknown).
The kind ends with its server, so a new shaft never shows the last one's. Counts are per profile and wait up to five seconds for
the profile after a warp. The same server and kind within an hour is the same shaft: a relog says and counts nothing.
A kind added later goes by its code. In a party, `kind_share` (on) offers one line such as "Ruby Crystal mineshaft, corpses:
2 Lapis, 1 Umber" to the [Share key](everyday.md#share-key-everydayshare) until the entrance closes. Only your press sends it.
Places you save in a shaft [come back with that kind](combat-fishing.md#how-it-advances).
Coming back to the same shaft after a warp or restart is one visit. Nothing is sent to your party.

**Unverified until recorded.** Capture the Pity header, fraction, direction, island availability,
`/pity` title and lore, spawn chat and widget reset order, sidebar area names, weights, perk
bonuses, portal lifetime and entrance closure timing. Check whether a lobby swap preserves
the shaft server ID. Look for a closure title or chat line to key later and learn the duration.
Record with `count_breaks` on to see whether mined blocks count in the Tunnels ([mined blocks](#mined-blocks)).

Outside #334 are [Mineshaft markers](#mineshaft-markers-miningmineshaft_marks) and independent block counting (needs a
server-side block signal in platform).

## Mineshaft markers (`mining.mineshaft_marks`)

Exit uses the feet and cardinal facing from the first fully absolute server position
in this client level. Walking, turning or teleporting before the island is known
leaves both marks in place. A saved exit for the same server wins on reconnect.
Without a fresh arrival, the first available live feet and look within five seconds
of activation or transfer still work.

Vanilla 26.4 sends an absolute teleport after login and respawn. Login creates a
level and a dimension change replaces it, while a same-dimension respawn can reuse
it. The client handles those packets in order. We read the packet itself after
vanilla handles it. SkyHanni accepts replacements until the first chunk, but vanilla
shows no separate correction step and an early warp could replace the entrance.
We keep the first absolute packet even before chunks arrive. A second shaft rejects
the previous shaft's snapshot if the level persists. **Not checked on live Hypixel.**
The proxy's level changes and any pre-chunk position corrections still need a recording.

Ladder starts seven blocks forward, two right and fifteen down, following SkyHanni's
MineshaftWaypointManager. A placed `minecraft:ladder` within three horizontal blocks
confirms the column. The check follows the lowest block seen there as you descend.
Both markers show distance and hide within eight blocks.

An unnamed, visible stand must wear a known helmet and be in sight in two reads in a row before its corpse gets a marker.
In sight means that a part of its body has nothing solid between it and your eyes. Ice, glass and the two blocks the stand is
sunk into do not count (`StandSight`, also behind `WornItem.inSight`). Until 2026-12-29 this was the game's own line of sight, which goes to the eyes
alone and stops at ice: most corpses lie in ice or in the ground, so they were marked late or never. The box is the block the corpse
lies in, one above its stand, at the exact position. It used to be rounded, half a block off to two sides.
A right click on a corpse finds it at once, and the loot that follows is counted for the clicked corpse, not the nearest one.
Looting also establishes discovery. Only then can a marker show through walls. Blue Lapis is free. Gold Umber, gray Tungsten and
aqua Vanguard carry a key hint. The loot header selects the nearest matching type within six blocks.
If Frozen Corpses shows more looted for that type, only a single remaining seen candidate
can inherit the check. Tab rows alone never reveal positions.

**Where a corpse can lie** (`places`, on). A corpse always lies in one of up to seven fixed places of its layout. On arrival each
gets a gray **Corpse?**, from `corpse_places.csv`: 129 places in 29 of the 34 layouts, from SkyHanni-REPO's open pull request 759 and
meowdding-repo (both MIT, `tools/mining/build_corpses.py`). 139 of 144 corpses another player's log named lay on one to the block, the
other five one block higher or lower (a stand can stand at part of a block). The two corpses of one of our own shafts lay on places too. Topaz 2, Sapphire 2, Amethyst 2, Amber 2 and Jade 2 have none yet. A corpse you see anywhere
else is remembered for that layout (`learned`). A place goes when

- a corpse you have seen lies there,
- you looked at it from within 32 blocks for a second and nobody lay there (`VisibleBlocks.figureInSight`, the same test as above),
- the Organ Donor accessories were silent for 2.5 seconds while you stayed within 16 blocks, after they were heard in this shaft,
- as many corpses are found as the tab list names. One more in the list (Dead Man's Chest) brings the empty ones back.

A corpse behind a wall never changes these labels: the mod knows of its stand but does not use it, because Hypixel forbids showing
what the game hides. The list of places is the same for everybody.

**The Organ Donor ding** is `block.note_block.harp` at the player, higher the closer the nearest unlooted corpse is:
20 × √(2 − pitch) − 0.4 blocks. ShaftUtils (CC0) measured it over 1,143 dings, half within 0.4 blocks, 90% within 1.4. Two notes from
different spots that fit one place, and no other as well, mark it **Corpse here**. A corpse you have seen already explains
the notes first. Where no place fits, six notes from different spots give **Corpse, about here**, unless two places would do (`CorpseDing`). The ding itself is muted by default (Marc, 2026-12-29) and heard by the mod all the
same: `ding` turns the sound on. Only a harp note within 8 blocks of you with a pitch of 0.9 to 2 is muted.

Each matching widget row counts toward the total, including unfamiliar types. A positive
count of corpses not found appears above the distant Exit while corpse markers are enabled. The last
live sighting can show one four-second line with the remaining loot count. The hidden
`state` setting keeps the exit, ladder, up to eight discoveries, loot checks and completion
flag for the latest sidebar server ID. Restoring that ID is silent, including after a restart.
Without a server ID, discoveries stay in memory until identification.

Under `mining.mineshaft_marks.`, `enabled`, `corpses`, `places`, `exit`, `ladder` and
`all_found_line` default on, `ding` off. Set `looted` to `dim` (gray check with normal occlusion),
`show` (full marker with check) or `hide`. No card and no chat posts.

In a party, a corpse you just found waits 30 seconds on the **Share key** as
`x: 1, y: 81, z: 0 | (Tungsten Corpse)`, the form SkyHanni and Skyblocker read. Only your key press sends it, and
nothing shows while no Share key is bound (`share`, on).

Values under `mining.mineshaft_` include `corpses_found`, `corpses_looted`, `corpses_total`
(widget required), `corpses_left` (zero when all found, absent for unknown or inconsistent totals), `corpse_next` and `corpse_distance`
(nearest seen unlooted), `corpse_places` (not looked at yet), `ding_distance` (blocks, only while it dings), `exit_distance` and `ladder_confirmed`. Triggers are
`mining.mineshaft_corpse_found` (type, x, y, z, found, total with zero for unknown)
and `mining.mineshaft_corpses_complete` (total, unlooted).

Only shafts request the four helmets and a 16-block horizontal, 12-block vertical ladder scan.
Sight checks run only for those helmets. One retained group refreshes on change or every ten
reads. Widget changes and one anchored chat listener handle loot.

**Not verified yet** — Record the ladder block ID and bottom offset for each facing, stand
visibility, base plate, name, equipped item IDs and changes after loot. Check tab spacing and
one row per corpse, whether a teleport follows the first feet read, and whether `ServerChanged`
fires between the Tunnels and shaft.

**Not done yet** — The keys have their [own section](#corpse-keys-and-rope-miningshaft_supplies), Received
waypoints stay with `world.coord_share` and `world.chat_coords`, and do not empty or confirm a place.

## Corpse keys and rope (`mining.shaft_supplies`)

Two seconds after you enter, one line says which corpses you cannot open with what you carry, and where the keys
are: **2 Umber corpses · keys: 1 in your sacks**. It looks in the inventory, sacks, Ender Chest and Backpacks, and says
how old a sighting is once it is over a day. Enough keys on you means no line. `no_key` also tells you when you own none.
It needs the Frozen Corpses widget in `/tab`.

When Cold rises to `rope_cold` (80, below the last cold warning) in a mineshaft, one line says **use your Ascension
Rope** if it is on you, or that it is in your sacks. Without a rope it says nothing. Cold you brought along counts only
once it rises further. A drop below the level arms it again. It reads `mining.cold`, so that feature must be on.

`mining.shaft_fetch` holds what to take out of the sacks now, first the rope once it is due, then the keys. One command key
fetches it, one item type per press: `/sbu key set 1 gfs {mining.shaft_fetch}`. The value is absent when there is nothing to fetch.
`mining.shaft_keys_missing` counts keys not on you. Events: `mining.shaft_keys_needed` (`missing`, `text`) and `mining.shaft_rope`
(`cold`, `where`).

**Not verified yet:** that `/gfs` takes these ids with an amount.

## Glacite and Safari cold (#214, `mining.cold`)

The panel shows `mining.cold` (0–100) above zero. After two increasing readings,
`mining.cold_seconds_left` counts down from the measured rate over the last 30 seconds
(for example, `~1m 40s to freeze`). Cooling clears the estimate, as does a 15-second
stall or passing the projected freeze time without another rise.

Set `mining.cold.thresholds` to comma-separated levels from 1 to 100 (default `50, 75, 90`).
Invalid entries are skipped and an empty result restores the defaults. Each upward crossing
fires `mining.cold_warning` with `level` and `threshold`. Falling below a threshold arms it
again. A jump gives one warning for the highest crossing. Earlier levels are a small line
and a ping. Only the last level is a banner with a warning sound, and it suggests leaving if you're in a mineshaft.

With that last warning, `rope` (on) offers an **Ascension Rope** when your sacks have one and your inventory does not: a
button in chat, or the Help key. It takes one out of the sacks. Using it, back to the warm Dwarven Base Camp, is yours.

On the Critter Safari the same card and warnings run in the Icy Biome (#1504), and the Mining panel shows nothing else there.
The sidebar can keep its last Cold line after you leave the biome, so in the four other biomes it is ignored at once. The
biome is the one F3 shows. If it cannot be read, the sidebar decides. No rope is offered there. Not checked live.

A missing cold line, zero, campfire or freezing chat, entering Dwarven Base Camp or leaving
the island clears cold. Returning from positive cold to zero fires
`mining.cold_reset`. For one second after a reset the tracker ignores old sidebar readings.
The [three patterns](game-state.md) need a live Tunnels and mineshaft recording.

## Corpse profit (#295)

Loot a Frozen Corpse to start the Corpses card. It shows session net and coins per active
hour. Hold the details key to compare Lapis, Umber, Tungsten and Vanguard side by side,
see key spending, powder and the three highest-value items, and check each type's average
net per corpse across this profile. The card follows you into the Glacite Tunnels unless
you turn on `only_mineshaft`. Hover the local chat summary for individual rewards in
value order, the key, Glacite Powder, HotM XP and net.

Each block closes at the separator, the next header or after three seconds. Prices freeze
when it closes. Rewards use the higher of NPC and Bazaar sell, falling back from Bazaar
to one-day median, three-day median and lowest BIN. Books use their enchantment and level.
Missing quotes show **no price** and leave the other rewards intact. An unknown corpse type gets
its own bucket without a key charge.

Where only NPC prices count (Ironman, Stranded, Bingo, or [Item values](prices.md#item-values-pricesvaluation)
set to NPC) rewards use the NPC price and keys cost nothing, whatever `key_price` says. **or more** marks a session,
type or average that misses loot without an NPC price, and **price unknown** one where nothing has a price.

Lapis is free. Umber and Tungsten use their own keys and Vanguard uses a Skeleton Key.
Resourceful saves the next key within ten seconds on the same island and profile.
Under `mining.corpse_profit`, set `key_price` to `buy` (default replacement cost) or
`sell` (foregone proceeds). Missing quotes fall back to the opposite side, one-day
median and lowest BIN. An unpriced key makes chat net **price unknown**. Numeric totals, averages and
rules include only known amounts, so they can overstate profit until prices are available
for future drops. Set `powder_coins` from 0 to 1,000 to include powder in loot value
(default 0). Corpse powder and HotM XP have separate counters and never change tab powder.

**Values** include `mining.corpse_profit`, `mining.corpse_profit_per_hour`,
`mining.corpse_profit_total` (profile), `mining.corpses`, `mining.corpse_last`,
`mining.corpse_last_profit`, `mining.corpse_keys`, `mining.corpse_powder` and
`mining.corpse_top`. Each type has `mining.corpse_<type>_count` and
`mining.corpse_<type>_profit` for this session and `mining.corpse_<type>_average`
after its first drop on the profile. Use `lapis`, `umber`, `tungsten`, `vanguard` or `unknown`.

**Triggers** fire once per block for `mining.corpse_looted` (`type`, `profit`, `loot`,
`key_cost`, `key_saved`, `powder`, `items` summed across stacks) and once per reward line
above `valuable` (default 1,000,000 coins) for `mining.corpse_valuable` (`item`, `count`,
`value`, `type`). Turn off `chat` or `valuable_alert` to mute the summary or the rare
sound and title independently. Fire `mining.corpse_reset` to clear this session and
keep profile totals.

**History.** `/sbu corpses` compares the types by count and average, `/sbu corpses vanguard` lists each reward of
that type with its odds (1 in N) and `/sbu corpses last` the last ten corpses.

Record several shafts to check header spacing on both ends, separator
character and length, reward indentation, gemstone glyphs, `x2` vs `x 2`, powder and
HotM XP formats, and Resourceful wording and position before or after the header.
List unresolved names from the **no price** entries to check `idForName` and confirm Bazaar
coverage for all three keys.

## Ore earnings

**Ore earnings** feeds [Earnings](everyday.md#earnings) quietly. The `mining_ore` tracker counts
raw units per ore, total `units` and `coins`. Widgets and rules can read `mining.ore_coins`,
`mining.ore_coins_per_hour` and `mining.ore_top` (the ore worth the most this session).

Mithril, Titanium, Glacite, Tungsten, Umber, Hard Stone, gold, iron, coal, cobblestone, emerald,
ice, diamond, lapis, redstone, quartz and obsidian count. Gemstones keep their own counter.
An enchanted item represents 160 units, or 576 for Hard Stone. The next craft uses the same
factor again, including 576 enchanted Hard Stone for Concentrated Stone. Forge results are claims.
Ratios follow the bundled recipes. The main sack names come from the January 1 recording notes, and every
name of Hypixel's own item list is known too (Redstone Dust, Enchanted Lapis Lazuli Block).

**Ore price source** defaults to Automatic. NPC profiles use the raw NPC price. Otherwise it takes
the best of NPC, instant sell and the enchanted instant sell price per raw unit. Sell order uses
enchanted offers when available, with the NPC floor. A missing price leaves the units in place.
A later price change affects only new gains.

- A matching block break opens a two-second inventory window. The first inventory after travel is
  the baseline. Items that leave and come back or move to sacks can be matched for 65 seconds.
- The sack summary's time window must fit this visit. Deposits, withdrawals and compacted items
  in one summary are netted in raw units. An exact inventory pickup later identified as a withdrawal
  is corrected at its original price.
- Corpse, chest, excavation and Nucleus rewards stay with their own trackers. Summaries spanning
  a menu or the five seconds after it are skipped to avoid purchases and claims. This can miss
  real mining beside a claim. Mining Spread into another ore and truncated hovers can also leave
  the estimate low.

## Gemstone profit (#348)

The Gemstones card estimates what your mined gems would sell for now. It starts with the first
detected gain in the Crystal Hollows, Dwarven Mines (including Glacite Tunnels) or a mineshaft.
Hold a pickaxe, drill or gauntlet. A stained glass break, Pristine or credited gain also opens
the guard for 15 seconds plus 30 seconds for delayed sack summaries. Set `guard_seconds` to zero
or turn off `tool_guard` to count throughout these islands.

Both `count_sacks` and `count_inventory` start on. The first inventory reading sets a baseline.
Each type uses Rough equivalents (1 Rough, 80 per Flawed, 6,400 per Fine, 512,000 per Flawless),
so moving stacks or crafting leaves income unchanged. A sack withdrawal offsets inventory income
in either order within 60 seconds. Deposits cancel against recent inventory losses. Selling alone
never reduces earnings. Matching uses quantities by gem, so unrelated movements of the same gem
inside that minute can look like transfers. Gems that come out of a menu (Bazaar, Ender Chest, backpack, sack)
are never counted: what is new in the first inventory reading after one was bought or taken out, not mined. Travel keeps session counts and clears local history.

Under `mining.gem_profit`, `price_source` defaults to `auto`: Bazaar instant sell, or NPC where only
[NPC prices count](prices.md#item-values-pricesvaluation). Choose `insta_sell`, `sell_order` (instant buy
quote), `npc` or `best` (higher of NPC and instant sell) to fix it. `mining.gem_price_source` holds the one
in use. With `sell_tier=auto` each
gem uses the highest coins per Rough, preferring the lower tier on ties. A fixed tier falls back
through lower tiers. These are unit estimates even for incomplete crafts. Price updates and settings
revalue session and profile counts. Optional `powder_coins` adds value from the powder tracker to
session, active hourly and profile figures. It defaults to zero. Live rates cover gems only.

### Values and rules

The card shows session coins, coins per active hour after one minute, up to `hud_rows` leading gems
(default three) and Pristine share. Hold details for the rolling rate, Rough count, optional powder
and sell advice. `mining.gem_top` lists the three highest earners. Use lower-case gem names in rules,
for example `mining.gem_aquamarine` for units and `mining.gem_aquamarine_coins` for value.
`mining.gem_per_block` gives units per observed glass break when available.

Pristine chat fires `mining.gem_pristine` with the gem, Flawed count and estimated value if priced.
Only arriving items earn coins. Unmatched Flawed after 60 seconds increase `mining.gem_missed`.
Missing or truncated hover data, misses and missing quotes show **Some gems not counted**. `mining.gem_unpriced`
lists omissions including “Perfect skipped”, or `?` when empty. Enable `pristine_alert` to ping at
`pristine_min` Flawed, or write the sizes you want in `pristine_sizes` ("20, 24"). A list wins: only
those exact sizes ping and `pristine_min` is ignored. Parts that are not a number are skipped; with no
readable size the lower limit counts again. A Mining Fiesta no longer changes the sizes: since patch
0.27.2 (2026-10-06) it lasts the mayor's whole term and gives +25% Mining Fortune instead of double drops.
For the same reason it fires the trigger `mining.event` but is not shown as the running event.
Hits within two seconds of a ping stay silent. Set `milestone_every` above zero for coin crossings and enable `milestone_chat`
for a chat alert. After a minute of activity, `mining.gem_paused` fires once per pause. The live
rate covers `live_seconds` (60) and disappears after `pause_seconds` (30) without mining activity.
Reset keeps profile totals and leaves the powder tracker intact.

Gems named in the reward text of a treasure chest, corpse, fossil dig or Crystal Loot Bundle are not counted as mined,
whether they arrive before or after the text. Turn on `loot_gems` to count them. [Chest loot](#chest-loot-miningchest_loot)
and Nucleus profit show them apart. Perfect forging, expected Fortune and Pristine yields, fuel costs and subarea breakdowns
are outside this feature. Use `items.sack_changes` for chat summaries per batch.

### Not verified yet

Use `/sbu record` in the Crystal Hollows. Mine with a Gemstone Sack for three minutes, hover two
summaries including a long one with “and N other items”, then mine without the sack for one minute.
Withdraw 64 Rough of one gem with `/gfs`, craft a Flawed with enough Rough, deposit manually and
stop. Capture inventory changes, a Pristine line (wording, glyph and count format), the drill type
and whether the block count rises with every glass block or pane. Repeat in the Glacite Tunnels
or a gemstone mineshaft to check Onyx, Aquamarine, Citrine and Peridot names. The patterns are observed.
Conversion assumptions and transfer timing await this recording.

## Mining weight (mining.weight)

This SAFE feature is on by default. It works offline, with no API key or server.
Open Your Skills and Collections on any island. The card starts hidden in the HUD editor
(#1118). Once added, it appears on mining islands
once XP and at least one other group have readings. Hold the details key for group
scores, the last reading of each input, age at refresh, missing menu instructions,
HotM tier and seven recent daily closes. An ≈ means at least one enabled input is
estimated or missing. Missing parts add nothing.

### Calculation

For each row, discard fractional units, multiply by 100 and divide by cost, rounding
up to a whole hundredth. Add those hundredths. For example, 29,600,000 Hard Stone
gives exactly 14.80. The sample with 79,313,598 XP, three powders and three
collections in WeightMathTest scores 111.30, or 163.80 with its miscellaneous inputs.

Constants from [Coleweight cwinfo.json](https://github.com/Ninjune/coleweight-recreation/blob/main/csvs/cwinfo.json)
(Ninjune/coleweight-recreation, MIT). Game math only. The bundled copy is
`data/mining/weight_costs.csv`.

| Group | Override id | Input | Units per point |
| --- | --- | --- | ---: |
| experience | `xp` | Mining XP | 2,400,000 |
| powder | `mithril` | Mithril powder | 700,000 |
| powder | `gemstone` | Gemstone powder | 700,000 |
| powder | `glacite` | Glacite powder | 700,000 |
| collection | `MITHRIL_ORE` | Mithril | 350,000 |
| collection | `GEMSTONE_COLLECTION` | Gemstone | 1,450,000 |
| collection | `GOLD_INGOT` | Gold | 1,450,000 |
| collection | `NETHERRACK` | Netherrack | 1,500,000 |
| collection | `DIAMOND` | Diamond | 500,000 |
| collection | `ICE` | Ice | 1,000,000 |
| collection | `REDSTONE` | Redstone | 1,000,000 |
| collection | `INK_SACK:4` | Lapis | 1,000,000 |
| collection | `SULPHUR` | Gunpowder | 9,999,999,999 |
| collection | `COAL` | Coal | 850,000 |
| collection | `EMERALD` | Emerald | 600,000 |
| collection | `ENDER_STONE` | End Stone | 2,000,000 |
| collection | `GLOWSTONE_DUST` | Glowstone | 400,000 |
| collection | `GRAVEL` | Gravel | 425,000 |
| collection | `IRON_INGOT` | Iron | 500,000 |
| collection | `MYCEL` | Mycelium | 600,000 |
| collection | `QUARTZ` | Quartz | 600,000 |
| collection | `OBSIDIAN` | Obsidian | 400,000 |
| collection | `SAND:1` | Red Sand | 600,000 |
| collection | `SAND` | Sand | 800,000 |
| collection | `COBBLESTONE` | Cobblestone | 2,000,000 |
| collection | `HARD_STONE` | Hard Stone | 2,000,000 |
| collection | `METAL_HEART` | Living Metal Heart | 40 |
| collection | `GLACITE` | Glacite | 80,000 |
| collection | `TUNGSTEN` | Tungsten | 67,000 |
| collection | `UMBER` | Umber | 65,000 |
| collection | `TIMITE` | Timite | 350 |
| collection | `COPPER_INGOT` | Copper | 850,000 |
| misc | `scatha` | Scatha | 8 |
| misc | `worm` | Worm | 12 |
| misc | `nucleus` | Nucleus runs | 4 |

### Sources and estimates

- **Mining XP** comes from the level and counter on Your Skills or the action bar.
  The target identifies the next level. The event expands suffixes, so the reader
  allows half a tenth of a million for rounded million targets. A percentage needs
  a menu level and gives an estimate. At max, Your Skills shows the
  whole XP alone under `Max Skill level reached!`, and on the action bar only a /0 total of
  at least 111,672,425 counts.
- **Powder** combines the last Powders tab balance with the HotM planner's spent
  amount. Open every page of HotM. Held alone contributes nothing. A Heart reset forgets the spent
  amount until HotM is read again, so refunded powder never counts twice. The tier is informational.
- **Collections** use SkyBlock ids. A category counter or page total gives the profile amount.
  With co-op contributions, the local player's line gives the own amount. Abbreviations
  are approximate (2.6M has about ±50,000 uncertainty). If everyone else shows zero,
  the exact total can stand in for the player's share. A missing name leaves the share
  unknown. Without a total the profile estimate sums contribution lines.
  Gunpowder in Combat Collections is `SULPHUR`. Mining Sulphur (`SULPHUR_ORE`) is excluded.
- **Miscellaneous** uses the kills of the Bestiary family **Stoneworm** (Crystal Hollows), which holds both worms with one
  count (#1454; name and family from NotEnoughUpdates-REPO's `bestiary.json` and Skysoft). A fifth of them counts as Scathas, or
  as many as are already known, so both stay estimates. Subsequent increases
  in the mining session spawn counters estimate kills until the next reading.
  Nucleus runs count only increases seen by SBU. They remain approximate, so an exact
  score currently requires disabling misc and reading every other input.

### Settings and history

Under `mining.weight.`, `card` and `misc` default on. Choose `collections` = `own`
(default) or `profile`. The default `islands` are `gold_mine,deep_caverns,dwarven_mines,crystal_hollows,glacite_mineshafts`.
`bestiary_names` is the family of both worms (`Stoneworm`), or two names in Scatha,Worm order. Leave `costs` blank for bundled costs or
give positive integer overrides such as `xp=2400000,INK_SACK:4=1000000`, one per line
or comma separated. Invalid overrides show the offending id in details and use defaults.

Session and local-day gains compare with the first usable score. A menu or a first reading
that corrects the score moves both baselines along, so it is neither a gain nor a milestone.
Warps preserve the session. Only positive live XP and tab powder changes feed the hourly
rate. The first powder balance after a warp is a baseline. Each profile keeps
`history_days` daily closes (30 by default, 7–90). Changing scoring settings can
change the comparison with earlier scores.

[Values and triggers](customization.md#mining-weight) expose `mining.weight`, the
four subtotals, session, today, hourly rate, missing inputs and exact completion.
`mining.weight_milestone` tracks multiples of `milestone_step` (10 by default,
0 disables it, maximum 100). `mining.weight_complete` fires once per profile.
Baselines are silent. Neither trigger creates an alert by itself.

### Not verified yet

Record solo collection lore, Rift ids TIMITE and METAL_HEART, whether COPPER_INGOT exists,
numeric Mining levels, the max-level menu and /0 meaning, and the Bestiary family names.
Check whether switching HotM slots splits spent powder by tree, which would make
the open-tree value an underestimate. Compare held plus spent with a Discord bot score.
Leaderboard, rank, percentile, time to pass, other players and lifetime Nucleus totals
are outside this client feature.


## Heart of the Mountain (#221)

Open `/hotm` on any island. Yellow numbers show levels between zero and the cap.
Green marks maxed perks, red takes priority for disabled perks (toggle
`mining.hotm.disabled_highlight`). The Heart shows available tokens in aqua.
Only explicit lore marks a perk enabled, disabled (including `Click to select!`) or
locked. A missing status stays unknown. A bare `Level N` means maxed.

The side panel groups visible upgrades by currency. **Next** comes from the Cost
line or the line immediately below it. **To max** includes that price once
and estimates later steps through the displayed cap.
An unknown formula or unavailable balance leaves its number out. Powder comes from
`mining.powder_<type>`, so balances require the Powders widget on a mining island.

The `mining.hotm` tracker remembers pages per profile, including readings before
the profile ID arrives. Values are `mining.hotm_perks` (one line per perk),
`mining.hotm_disabled` (count), `mining.hotm_tier`, `mining.hotm_tokens`,
`mining.hotm_tokens_spent` and `mining.hotm_ability`. A new SELECTED reading
fires `mining.hotm_ability_changed` with `ability`. The ability panel uses it
until tab or chat supplies a reading. Reset chat clears memory and fires
`mining.hotm_reset`. With `mining.hotm` off only the marks on the page go: the cost planner and the
block breaking card still read it. Record the Heart and Reset items, a perk with Blue Cheese,
an ability switch and reset chat to verify the patterns. No bonus is inferred from colour.

## Sky Mall (#450)

Sky Mall costs one token at Heart of the Mountain tier 4. Every SkyBlock day
(20 minutes), it rolls a mining bonus. The mining card shows the game's numbers
and time left. If the day changes without a new reading, **New buff · open /hotm**
replaces yesterday's bonus. Open `/hotm` to refresh it. Only the effect under
the current-effect heading counts, even if the item lists every possible roll.
The tracker remembers the reading and perk state per profile across restarts.

The listener works on every island, even with the chat lines hidden. The header
identifies Sky Mall or Lottery for the next buff line within three seconds.
Without a matching header, only recognizable mining bonuses count. A Sky Mall
header lets us display unfamiliar wording and report it locally for review.
Rolls up to 90 seconds early count toward the coming day to allow for clock
drift. The SkyBlock calendar supplies the countdown even before the first roll.

### Settings

Edit these under `mining.sky_mall` in `/sbu settings`. Changes apply immediately.

| Setting | Default | Effect |
| --- | --- | --- |
| `hud` | on | Show the row on the mining card. Selected rolls use the success tone. |
| `alert` | `goblins,titanium` | Choose keys separated by spaces or commas. The two rare rolls are selected by default. Clear the list to silence alerts. |
| `remind` | on | If a selected roll arrived elsewhere, show one line on reaching a mining island that day. |
| `ending` | 60 | Warn once with this many seconds left (0–600, 0 disables it). |

A selected new roll gives a title and ping in the Dwarven Mines, Crystal Hollows
or Glacite Mineshafts. Reminders and ending warnings also require a mining island.
All alerts are local. Nothing is sent to the server.

### Values and triggers

- `mining.sky_mall` gives the active label (up to 32 characters) and
  `mining.sky_mall_buff` gives its key, one of `speed`, `fortune`, `powder`,
  `cooldown`, `goblins`, `titanium` or `unknown`. Both clear when inactive.
- `mining.sky_mall_state` is `active`, `stale`, `off`, `locked` or `unknown`.
  Switching off the perk in `/hotm` disables the bonus too.
- `mining.sky_mall_left` gives seconds to rotation. `mining.sky_mall_wanted`
  means the active roll is selected. `mining.sky_mall_show` requires the HUD
  setting and an active or stale reading.
- `mining.sky_mall_changed` fires on a different kind or day with `buff`, `text`,
  `wanted` and `source` (`chat` or `menu`). `mining.sky_mall_ending` carries
  `buff` and `seconds` when the ending warning appears.

Rules and custom widgets can use these values anywhere. This release adds no
stand-alone widget, Lottery tracker or `/sbu playtest` step. It leaves the
everyday chat filter and domain fold unchanged. Powder rates are measured, so a
powder day is in them already. The pickaxe ability countdown takes off a cooldown
day's 20% and drops it when the day ends.

### Not verified yet

Record all six buff lines, especially the exact Goblin and Titanium wording.
Check whether all three lines arrive in order on every island, the gap between
header and buff, and the roll time against the computed day boundary. Capture
the `/hotm` marker, bullet, wrapped lines, disabled and locked forms. Verify
where the bonus applies, especially in Glacite Tunnels and Mineshafts.

## Treasure chests (#458)

The Mining card shows **Treasure chests 2 open · 41s left** when two treasure chests are still locked
and the first is due to disappear in 41 seconds. Each timer starts at your discovery
message. A chest block alone never starts a timer, even if other players are mining
beside you. The feature is rated SAFE and enabled by default.

For three seconds after a find, the placed-block scan looks for a chest where you
just mined. An exact match wins, then a block within one block of the newest matching
break. The history holds up to 64 breaks from the last ten seconds. With no match,
a single candidate within six blocks gets a guessed marker. That guess can be wrong
in a busy lobby. Ambiguous finds and failed block reads keep their timers without
markers. This feature releases the scan as soon as the last timer ends.

If a block disappears within 11 blocks, the tracker waits three seconds for an
opening header. Without one, a disappearance before 25 seconds counts as an opening
with unknown rewards. Later disappearances count as expiries and teach the tracker
the age at disappearance, excluding the chat wait. Out of range, a missing chest
is lost until seen again. Lost and unlocated timers expire on the estimate and
never teach the tracker. Changing worlds clears active timers.

Reward chat ends at a separator, the next header or a three-second deadline. Only
treasure rewards contribute to powder per chest. Structure loot has its own count.
The Powders tab tracker continues to measure overall gains independently.

Compact chat can show **Chest · 537 Gemstone Powder · Fine Amber · 4 more**.
Hover for the full block. Rough and Flawed gems, essence, plain Goblin Eggs, ropes,
compasses, oil, Sludge Juice and Yoggie can count toward the extra items. Turn off
`everyday.chat_compact.chests` to keep the original rows. Chest notices and Breaking
Power warnings have separate optional filters. These display settings leave discovery
timers, sounds, loot counts and powder totals alone.

### Settings

Under `mining.treasure_chests` in `/sbu settings`:

| Setting | Default | Effect |
| --- | --- | --- |
| `hud` | on | Show the Chests row while a timer is running |
| `mark` | in sight, with its name | [Look](marks.md): blue outline and seconds above each visible chest, amber at half time and red near expiry |
| `lead` | on | A line from the crosshair to the one of your own chests that ends first, while two or more are in view. Blocks hide it |
| `outline` | on | Turn the outlines off. Only marks matched to your own breaks ever show through walls |
| `max_marked` | 6 | Nearest markers first, from 1 to 20 |
| `lifetime` | 60 | Fallback seconds, 20 to 180. The [mining notes](game/mining.md) estimate about a minute |
| `learn` | on | Use the median of the last ten observed expiries on this profile once at least three are available |
| `ending` | 10 | Warn once per chest with a local line at 0 to 30 seconds remaining. Zero disables warnings |
| `alert_range` | 24 | Warning radius from 4 to 64 blocks. Lost and unlocated chests always qualify |
| `sound` | on | Ping with the expiry warning |
| `quiet_discovery` | off | In the Crystal Hollows, quiet one volume-1, pitch-1 level-up sound within three blocks and 300 ms of your discovery |
| `quiet_opening` | off | Quiet the chest and four orb notes for 750 ms after the opening header for a tracked Hollows chest within six blocks |
| `found_alert` | off | Add a local line with the estimated lifetime on discovery |
| `count_loot` | on | Count structure loot separately |

Opening requires a discovery in the last minute. Only volume 1 qualifies.
The chest plays at pitch 1 and the orb pitches are 1.4920635, 0, 0.4920635
and 1 (SkyHanni `PowderChestTimer.onPlaySound`). Each note can be muted once
near the player or the tracked block. Relative sounds always play. The
experimental `Sounds.quietCurrent` affects only the exact play being observed.
The message is not needed first. A chest block that appears where you just mined counts as
your discovery, and the lid sound at a timed chest of yours counts as the opening. Only a sound that comes
before all of these still plays. Confirm packet order and positions in the optional Hollows sound check.

### Values and triggers

All values use the prefix `mining.chests_`.

- `open` includes lost timers. `next` is seconds to the earliest expiry and
  `nearest` is distance in metres to one decimal. Each clears without a candidate.
  `ending` marks the warning threshold and `show` controls the card row.
- `lifetime` gives seconds in use and `lifetime_learned` says whether the median applies.
- `found_session`, `session`, `expired_session` and `loot_session` count finds,
  openings, expiries and structure loot respectively. `per_hour` uses tracker active time.
- `powder_session` adds all treasure powder kinds. `powder_per_chest` divides by
  openings with reward blocks and stays absent until the first one.

Rules can listen for `mining.chest_found` with `guessed`, `lifetime` and optional
`x`, `y`, `z` once matching finishes. `mining.chest_lost` gives `seconds_left`.
`mining.chest_ending` gives `seconds` and `distance` (−1 if unknown).
`mining.chest_expired` gives `age` and `learned` (whether this supplied a sample).
`mining.chest_opened` gives `seconds_left`, `powder` and comma-separated `kinds`
after rewards. `mining.chest_loot` gives `powder` separately. Fire
`mining.chests_reset` to clear session counters while keeping lifetime samples.

Everything stays local. There is no lock-spot highlight, lock counter, aiming,
clicking, pricing (that is [Chest loot](#chest-loot-miningchest_loot)), Great Explorer chance
estimate, structure waypoint or separate widget. `mining.gem_profit` and the
everyday chat filter are unchanged. The manager handles the `/sbu playtest` step.

### Not verified yet

Use `/sbu record` in the Crystal Hollows. Mine until two chests spawn, open one
and stand nearby while the other expires. Walk away from a third and collect a
structure loot chest. Capture the discovery line, both headers, reward formats
and closing separator. Check whether hard stone and gemstone breaks are
seen ([mined blocks](#mined-blocks)), whether the chest appears at that block or one away, and whether
its id is `minecraft:chest` or a trapped chest. Check how quickly opening removes
the block and whether chat arrives first. Repeat nearby expiries to measure the
median. Treasure spawns in the Dwarven Mines and Glacite Tunnels remain unconfirmed.

## Chest loot (`mining.chest_loot`)

Counts what treasure chests give besides powder. The card **Chest loot** is hidden until you add it in the HUD editor:
loot in coins and per hour, chests and chests per hour, coins per chest and the three best kinds. The details key lists up
to twelve kinds and the profile's total. It shows for three minutes after a chest, so it is not there on arrival.

- **Only counts are saved, never coins.** The worth follows the prices of now and `prices.valuation`: NPC prices on
  Ironman, Stranded and Bingo. `~` marks a sum that misses items without a price, `?` one with no price at all.
- **Enchanted Hard Stone** from the compactor of your tool (`COMPACT!`) counts within three minutes of a chest. It is in
  the loot and its rate, not in the coins per chest.
- **Gems from chests are in [Gemstone profit](#gemstone-profit-348) too.** Those are two views of the same gems. Never add them.
- Paused trackers (`/sbu tracker pause`) count no chest. Parts found are remembered all the same.
- Powder stays with the Powders tracker. A chest whose rewards never came through is not counted.
- **Robot parts**, `4/6`, once a chest gave one this session: found in chests, carried or in the sacks, minus what Professor
  Robot took. An exact sack count wins over what was found earlier. From four of six on, the missing ones are named. A part
  sold from a chest or traded away cannot be seen until the sacks say so.
- The coins also go to [Earnings](everyday.md#earnings), at the price of the moment. Gems are left out there while
  `mining.gem_profit.loot_gems` counts them.
- `mining.chest_loot.structure_chests` (off) also counts `LOOT CHEST COLLECTED`, the chests inside structures.

Values start with `mining.chest_loot_`: `coins`, `per_hour`, `per_chest`, `chests`, `chests_per_hour`, `total`, `chests_total`,
`parts` and `parts_missing`. Fire `mining.chests_reset` to begin a new session here and in Treasure chests.

Not verified yet: real reward blocks (the texts are SkyHanni's and Skyblocker's), and whether robot parts go into a sack.

## Lobby age

The Mining card puts **Lobby day 12** beside the pass because it matters to both Scatha hunters
and Nucleus runners, even with the map off. On day 18 the line adds how much longer players can
join. From day 19 **Locked · ~50m max** means the lobby can close earlier if fewer than four
players remain. Day 35 reads **Closing**. See [Lobby life](game/guides/crystal-hollows.md).

The optional [dimension clock](game-state.md) supplies `mining.hollows_day` (ticks divided by
24,000, rounded down) and `mining.hollows_closes_minutes` (ticks left to day 35 divided by
1,200, rounded up, minimum zero). Every sample corrects the estimate. Lag stretches real minutes.
No reading, a negative clock or a day above 60 hides the row and withdraws both values.

The first locked reading before shutdown fires `mining.hollows_lobby_old` with `day` once per
server. **Warn in old lobbies** gives one silent line on arrival if already locked, then one
when crossing into the final ten minutes. Arriving in those ten gives just one. Warping back
does not repeat either. A lower day on return or more than 700 minutes since first sight
starts new warning memory. A clock correction during a visit never resets it. Map and tunnel
storage keep their existing expiry because a delayed correction could otherwise erase a run.
Live check pending against F3.

## Crystal Hollows pass (`mining.hollows_pass`)

A pass lasts six hours of real time, also while you are elsewhere. The clock starts at Gwendolyn's line after a purchase and
is saved per profile. **Hollows pass** stands on the Mining card during the last 30 minutes (as a warning in the last ten), and always
with the details key.
In the Crystal Hollows one line warns once per pass, `warn_minutes` (10, 0 is off) before the end.

- When Hypixel says there is no active pass, a marker and a ground line lead to Gwendolyn for five minutes (`lead`). Elsewhere one
  line says `Buy a pass from Gwendolyn · /warp mines`, and the marker waits there. It ends with a purchase or on entering the Hollows.
- Who has the **free pass** (Heart of the Mountain 7 and Dulin's quest) never sees any of this: Hypixel does not refuse entry. Opening
  Fast Travel, whose lore names the free pass, also ends a clock that still ran.
- The mod never buys a pass. Coleweight's command for it is from Minecraft 1.8.9 and unchecked, so it is not shown.

Values: `mining.hollows_pass_minutes`, `mining.hollows_pass_low`. Triggers: `mining.hollows_pass_bought`, `mining.hollows_pass_low`
(`minutes`).

Not verified yet: Hypixel's own line one minute before the end (Coleweight, 1.8.9), whether buying again adds to a running pass (we
start again at six hours), and whether Fast Travel shows the time left of a bought pass. A pass bought before the mod was
installed has no clock.

## Tick breakpoints (`mining.breakpoints`, #467)

Hold a pickaxe, drill or gauntlet and aim at a block. **Mining speed** shows the expected
ticks and seconds before the first swing. The next line gives the extra Mining Speed for
one tick less. At four ticks the goal switches to instant mining. For example, Jade at
16,000 effective speed takes six ticks (0.30 s). Another 364 speed brings it to five.

The feature is SAFE and on by default. It reads the vanilla crosshair every two ticks
in the Gold Mine, Deep Caverns, Dwarven Mines (including Glacite Tunnels), Crystal
Hollows, Glacite Mineshafts, The End and Crimson Isle. Looking away keeps the last
reading for three seconds. Hold Left Alt for applied bonuses and the optional ping estimate. An unknown block shows its vanilla id for recording.
On ores, Mithril, Titanium, Umber and Tungsten, while the game shows a Precision Mining spot, **On the precision
spot** gives the ticks with its +30% Mining Speed (`mining.break_precision_ticks`). It appears only when it saves a tick.
No scan, chat or server command is sent. Add Mining Speed to Stats in `/tab` yourself.
Open `/hotm` once for perk levels. Missing relevant perks leave a partial estimate.
A low Breaking Power line replaces ticks with the required BP. Without readable BP,
the estimate assumes the block can be broken and leaves the shortfall unknown.

### Smooth cracks (`mining.breakpoints.smooth_cracks`, off)

The server sends the cracks of the block you mine in jumps and late. With this on, they grow evenly over the ticks worked
out above. Only the picture changes: nothing is sent, and the block goes when the server says so.

- Only the block you are breaking right now, and only kinds the table has from block data, not estimates.
- Never behind the server's own cracks. At the last one ours waits for the block to go.
- The ticks leave out `ping_ticks`. An ability that changes your Mining Speed changes the pace without starting over.
- Drawn through the experimental `BreakCracks` api. Without its hook (`/sbu diagnostics`, "Block cracks") the game's own
  cracks stay. **Not checked live:** how well the end meets the real break with a high ping.

### Thick outline once a block is broken (`mining.breakpoints.ping_cue`, off)

With a high ping the server breaks a block before you see it go. With this on, the outline of the block you mine turns
thick, green and lightly filled once the server has most likely broken it. The idea is from ping-offset-miner (CC0); no code is.

- **When:** half your ping after you began (the server hears of it that late), plus the ticks worked out above at the server's
  speed. The block vanishes for you another half a ping later, so with a low ping there is next to nothing to see.
- **Ping** is the measured `connection.ping`. Hypixel lists no real ping, so open the F3 network chart once. Else
  `ping_ticks` above 0 stands in for it. With neither there is no cue. With **Ping and server speed** (`everyday.connection`) off,
  `ping_ticks` alone is enough: nobody measures the server then, so 20 TPS are assumed and on a slow server the cue comes early.
- **No cue at all** for a block without a sure hardness (estimates and unknown blocks), without a Mining Speed in the tab list (a typed
  one does not count), with a tool too weak or unreadable, for a gem or Glacite metal before `/hotm` was opened, and for instant blocks.
- **Another block or tool** starts over, and so does a drill whose lore changes (fuel): the game begins the block again then. A speed that changes halfway counts from then on.
- **Mining Speed Boost and other abilities:** the tab list follows late, so the cue rests from the use and from
  "has expired!" until a new Mining Speed is read, 5 s at most. **Pickobulus** may take the block itself: 3 s of rest.
- **Lag:** no cue while the server is silent, for the ten seconds after a freeze, below 10 TPS, or for the block during which the
  game itself froze. If the block still stands half a second after it should be gone, the cue goes: our time was wrong.
- On a Precision Mining spot the block breaks earlier than the plain ticks, so the cue comes late there, never early.
- Color-blind safe colors turn it light blue; the thickness says the same without color. Without the fill when flashes are off.
- `mining.break_done` is true meanwhile, for a rule with a sound of your own.

**Hypixel's rules** ([research](research/hypixel-rules.md)): it only draws. Nothing is pressed, sent, held back or removed from the
world, and it says nothing a player could not work out from ping and Mining Speed. It is still timing help beyond the strict
"cosmetic HUD", which is why it is off by default (design rule 4).

The start of a dig comes from the experimental `PlayerPosition.digging()`. **Not checked live:** whether the cue meets the real break.

### Block table

[Mining snapshot](game/mining.md) (Fandom, 2026-12-14). For strength S and positive
speed v, round 30S/v to the nearest tick with ties up and clamp to at least four,
except at instant speed where the result is one. The minimum for n ≥ 4 ticks is
`floor(60S / (2n + 1)) + 1`. For a pure ore, 4,000 gives five ticks and 4,001 gives
four. Each tick is 50 ms. The server controls the break and ping may add 1–2 ticks.

Ids omit `minecraft:`. Mines means the five mining locations above, deep means the
Dwarven Mines, Hollows and mineshafts. Glacite areas mean
“Glacite Tunnels”, “Great Glacite Lake” or any mineshaft. The card says Estimate on unverified mappings. Data means
the block data of NotEnoughUpdates-REPO (MIT) names that block on that island; the rest is still ours to check. Instant is a speed
multiplier on strength. Derived entries extrapolate the ore rule.

| Block | Appearance and location | Strength | BP | Instant | Mapping |
| --- | --- | ---: | ---: | --- | --- |
| Netherrack | `netherrack` in Crimson Isle | 8 | 1 | 30× | unverified |
| Stone | `stone` in Gold Mine or Deep Caverns | 15 | 1 | 30× | unverified |
| Hard Stone | `stone`, `light_gray_wool` and black, gray or light gray terracotta in the Hollows and mineshafts; brown terracotta and `gray_wool` in the Hollows only | 50 | 4 | 30× | data |
| Hard Stone | `cyan_terracotta` in the Hollows: the dark tunnel walls | 100 | 4 | 30× | data |
| Hard Stone | `stone` in the Dwarven Mines | 50 | 4 | 30× | unverified |
| Cobblestone | `cobblestone` in mines outside Glacite areas | 20 | 1 | 30× | unverified |
| End Stone | `end_stone` in The End | 30 | 1 | 60× | unverified |
| Ender Node | `purple_terracotta` in The End | 500 | 5 | 60× | data |
| Sulphur | `sponge` in Crimson Isle | 500 | 8 | 60× | data |
| Obsidian | `obsidian` in mines or The End | 500 | 4 | 60× | unverified |
| Ores | Coal and nether quartz / copper, iron and lapis / gold, diamond, emerald and redstone `*_ore` anywhere in scope | 30 | 1 / 2 / 3 | 60× | unverified |
| Pure ores | Full `*_block` forms of those eight minerals in Dwarven Mines; all but iron and quartz also in the Hollows, gold in mineshafts too | 600 | 3 | 60× | data |
| Pure Copper, Iron, Gold | `raw_copper_block`, `raw_iron_block`, `raw_gold_block` in Gold Mine, Deep Caverns or Dwarven Mines (blocks: Skyblocker; strength and power estimated) | 600 | 2 / 3 / 3 | 60× | unverified |
| Gray Mithril | `gray_wool`, `cyan_terracotta` in Dwarven Mines or mineshafts (rock in the Hollows) | 500 | 4 | 60× derived | data |
| Green Mithril | `prismarine`, `prismarine_bricks`, `dark_prismarine` in deep mines | 800 | 4 | 60× derived | data |
| Blue Mithril | `light_blue_wool` in deep mines | 1,500 | 4 | 60× derived | data |
| Titanium | `polished_diorite` in Dwarven Mines or mineshafts | 2,000 | 5 | 60× derived | data |
| Tungsten | `clay` in Dwarven Mines or mineshafts, also `cobblestone` in Glacite areas | 5,600 | 9 | 60× derived | data |
| Umber | `terracotta`, `brown_terracotta`, `red_sandstone`, `smooth_red_sandstone` in Glacite areas | 5,600 | 9 | 60× derived | data |
| Glacite | `packed_ice` in Dwarven Mines or mineshafts | 6,000 | 9 | 60× derived | data |
| Ruby | Red | 2,500 | 6 | 60× derived | data |
| Amber, Jade, Sapphire, Amethyst, Opal | Orange, lime, light blue, purple, white respectively | 3,000 | 7 | 60× derived | data |
| Topaz | Yellow | 3,500 | 8 | 60× derived | data |
| Jasper | Magenta | 4,000 | 9 | 60× derived | data |
| Onyx, Aquamarine, Citrine, Peridot | Black, blue, brown, green respectively | 4,000 | 9 | 60× derived | data |

Gem colours apply to both stained glass and stained glass panes. The data names Ruby to
Topaz in all deep mines, Jasper in the Hollows and mineshafts, Opal in mineshafts and
Crimson Isle and the last four in the Dwarven Mines and mineshafts. The same colour
anywhere else in scope is still recognised, marked as an estimate.

### Settings

Under `mining.breakpoints.`, `hud` and `tool_only` default on. Turn off the latter
to preview blocks without a mining tool. `speed_override` (0–100,000, default 0 for
off) supplies a fallback only when Stats has no usable speed. Without either source
the card prompts for Stats and withdraws all numeric outputs.

Three switches default on. `professional` adds 50 plus five per positive perk level
on gems, including level 141 if reported. `lapidary` adds 20 per held enchantment
level on gems. `strong_arm` adds five per level on Tungsten and Umber. Disabled or
locked perks add zero. `ping_ticks` (0–4, default 0) adds a display-only estimate.
`alert_breakpoint` defaults off and enables a two-second local line on improvement.

### Values and triggers

All values below use the `mining.` prefix and clear when the retained target expires.
`break_block` gives the name or unknown id. `break_speed` includes applied bonuses.
`break_power_missing` gives the BP deficit (zero when sufficient). `break_partial`
flags a missing relevant perk. `break_ticks`, `break_millis` and `break_softcap`
(exactly four ticks) describe a breakable target. `break_next_ticks` and
`break_next_missing` give the goal and gap (`break_done` is described above), with one for instant and both absent
once instant. `mining.breakpoint_reached` carries `block`, `ticks`, `previous` and
`speed` when rising effective speed reduces ticks on the same block type.

`/sbu ticks` lists every block of the island you are on with its ticks, the speed missing for the next step and the
Breaking Power it needs. `/sbu ticks 6000` answers for a speed you do not have yet. Rows marked unverified
are left out.

Unlike SkyHanni's command grid, the card follows the target without running
`/stats`. It handles exact half-tick ties. Skyblocker's crack prediction skips
integer rounding and the gem and metal bonuses. Here the BP warning, gap to the
next threshold and rule values are available before mining. SBO has no equivalent.

### Not verified yet

Record Stats wording and glyph, Breaking Power lore, all unverified rows above,
the wiki's uncertain high-end metal and gem strengths and vanilla crosshair reach
against the server's mining range. Compare tab speed with and without Professional,
Lapidary, Strong Arm, Eager Adventurer, Mining Speed Boost, Sky Mall and Cold to
check for omitted or double-counted modifiers. Strong Arm counts for all four Dwarven metals
(Mithril, Titanium, Tungsten, Umber); its extra +2,500 on Hard Stone is not counted.

Outside #467 are the crack animation and break sound, Precision
Mining's particle bonus, Gone with the Wind direction, a separate Cold penalty,
manual Eager Adventurer and gemstone drill speed (needs a tooltip recording).
Chloronite and other unknown appearances stay unmapped.
Learning from measured breaks is open; `PlayerPosition.digging()` now gives the start.

## Powder planner (#237)

### Pin the next level

Open Heart of the Mountain, close it and type `/sbu perk Mole`. Suggestions come
from the profile's tree. A new choice replaces that powder's goal. Use
`/sbu perk clear gemstone` to remove it. Pinning is local and never buys a level.

With the Powders tab widget visible, each gain shows the shortfall for ten seconds
on the mining panel. The time estimate uses the measured session rate. Spending
hides the row. Crossing the price from below produces a single quiet line.
An affordable pin or first reading after a warp shows Ready beside the tree
without an alert. The next observed rank updates the goal and the maximum
clears it. Core follows changes in powder type unless that slot already has a
goal, in which case the existing choice wins.

### The tree for a job

Click **Plan for a job** on the panel beside `/hotm` (or set `mining.hotm_cost.job`): Mithril Powder, Hollows chests,
Gemstones, Glacite Tunnels or Mineshafts; the last click turns it off again. Nothing is planned before that. The panel then shows:

- **Unlock next:** up to three perks a token opens now, in an order that can be clicked. They have a green outline in the menu.
- **After a free reset:** how many perks of the plan do not fit, because tokens sit in perks the job does not need (purple outline).
- **Level next:** three levels for the job instead of the cheapest ones: every perk of the job to 10, then to 20, then on.

`HotmTree` holds the grid and the wish list of each job, most wanted first; the lists follow the
[guide](game/guides/heart-of-the-mountain.md). A plan takes the fewest perks that lead to each wish, heads for the Core first
(it costs no token and pays some back), and uses spare tokens as the first steps to the next wish. It is a good order, not a proven best
one. Until the tier, the tokens and every perk up to that tier were seen, the panel asks you to scroll the tree once.
`HotmTreeTest` clicks through every plan for every tier.

**The tier** comes from the names of the `Tier n` icons, as 61 recorded menus show (2026-12-30): a reached one ends with UNLOCKED, the
one in progress and those above with LOCKED. On a page with reached tiers only, the tokens and the Core's level tell it. Before 2027-01-01
it was looked for in the Heart's lore, where it never stands, so it was always empty on Hypixel.
Not recorded yet: a perk turned off, one a spare token could unlock, an ability that is unlocked but not chosen, the Core at 10.

### Prices and totals

`mining.hotm_cost` uses the per-profile ranks and last observed Cost lines from
`mining.hotm`. The panel beside the menu stays short: pinned goals, the balance of
each powder, the five cheapest next levels over all pages you opened (green: you can
pay it) and what a reset gives back. The Core stays invested. Rows of a page you
have not opened yet are left out with a hint.

Rest the pointer on a perk for its card: next level, the next N levels, to the
maximum, spent with the share of the total powder, and how many levels you can
afford. Turn it off with `mining.hotm_cost.tooltip` (default on). `mining.hotm_cost.levels`
(default 10, range 1–200) sets N, which stops at the cap. A level that costs a token
shows it. Affording spends the current balances on that perk alone, including
currency changes for Core, and does not check prerequisites. A perk that is still locked says nothing about it. When the menu asks for
another price than our table the card says so and counts the later levels as an estimate.
A Blue Cheese Goblin Omelette shows every perk one level higher: when the price is that of the level shown, the
level below it counts as the paid one, and a perk that still has a price is not marked as maxed (not seen live).

- `mining.hotm_spent_<type>` and `mining.hotm_to_max_<type>` include Core for
  `mithril`, `gemstone` and `glacite`. Visit every page. Numeric totals stay unset
  until every contributing rank is known. Refund can be known without seeing Core.
- `mining.hotm_refund` shows unknown components as `?`. `mining.hotm_cheapest`
  ranks observed powder upgrades by next cost, then name, across pages.
- `mining.hotm_cost_mismatch` lists conflicting next prices by perk and rank.
  The displayed price replaces that single step in all projections. Other steps
  use the [formula table](game/mining.md). Mole and Mining Master are unverified.

Record locked and unlocked ranks, the same perk with and without Blue Cheese,
Mole, Mining Master, Core currency changes and the Reset item to verify these assumptions.

## Fetchur (#582, `mining.fetchur`)

Before talking to Fetchur, look for `3/20 Yellow Stained Glass?` in the
Dwarven Mines panel. The question mark means a forecast. The row turns green
when you carry enough and disappears after his thanks or his come-back line.
The daily state follows your profile across islands and restarts. A new day
starts at midnight US Eastern, including daylight saving changes.

1. **Asked** means Fetchur gave a riddle today. It overrides the forecast and
   teaches this profile the item for that day of the month. An unknown clue
   clears the guess and reports that the data needs an update.
2. **Learned** uses a previous answer on the same calendar day number. Learning
   the 1st leaves the 13th alone even though they share a seed.
3. **Predicted** repeats a 12-item order starting on the 1st of each month.
   The [table](../features/mining/src/main/resources/data/mining/fetchur.csv)
   covers all 13 riddles. The older SkyblockAddons order is unverified. We
   substituted Emerald for the retired Nether Quartz Ore in slot 11. Ender
   Pearl can be asked and learned but has no known slot.

The row and daily entry reminder wait for the first inventory snapshot. Counts
include the hotbar and main inventory, matching accepted ids or exact clean
names. Coffee accepts Cheap, Decent or Black, and doors include wood and iron.
The separate chat answer after a riddle can read
`Fetchur: 20× Yellow Stained Glass · you have 3 · 17 more ≈ 1,234 coins`.
For each accepted id we use Bazaar instant buy, falling back to lowest BIN.
The cheapest available unit price times the shortfall gives the estimate.
No quote means `no price` and an absent cost. Coffee has no NPC buy estimate.

Forecasts and the reminder start once Fetchur has asked this profile for something (#1118).
All switches default on under `mining.fetchur`. Use `.enabled` for the feature,
`.hud` for the row, `.chat` for the riddle answer and `.remind` for the first
entry each day while unfinished. Turn off `.predict` to withhold both forecasts
and all values until today's riddle. Fetchur's own chat stays intact.

Rules use the `mining.fetchur_` prefix. Values are `item`, `key`, `amount`,
`have`, `missing`, `cost`, `source`, `done`, `riddle`, `reset_seconds`, `reward`
and `show`. The countdown updates every second. The reward is descriptive
text only (Mithril Powder and 10 base Bits).

With the same prefix, `request(item, amount, source)` fires on a new day and
each solved riddle. `ready(item)` fires once when stocked and unfinished,
`done(item)` once on completion and `reset(item)` at rollover. `unknown(riddle)`
reports a new clue and `mismatch(predicted, asked, day)` flags the first
disagreement each day.

### Not verified yet

Use `/sbu record` at Fetchur. Capture the exact `its`/`theyre` riddle, his
response when short, hand-in, reward lines (Mithril Powder amount and Bits)
and already-completed reply. Check vanilla ids and names for `STAINED_GLASS:4`,
`WOOL:14`, doors and `FIREWORK`, and whether he accepts items from sacks.
Record several dates to check the order and locate Ender Pearl.

### Not done yet

No craft-helper or Bazaar-buy link, sack or external storage count, NPC buy
prices, chat hiding or rewriting, or waypoint. A craft link needs a craft
helper first. The inventory snapshot has no per-item sack totals. Puzzler
is its own feature (`mining.puzzler`). This feature is display only.

## Fossil Muncher (`mining.fossil_muncher`)

Talk to the Muncher once to start the [eight-fossil cycle](../features/mining/src/main/resources/data/mining/fossil_muncher.csv)
on this profile. His chat stays visible. Our answer gives the name and your count or the
estimated price of one missing fossil. In the Tunnels, Lake and Base Camp, the Mining row
shows e.g. `Claw Fossil? · 412k coins`. A question mark means a forecast. We prefer Bazaar
instant buy, then lowest BIN, and omit the price without a quote and on Ironman.

The first inventory reading enables the row. A green count includes hotbar, inventory
and any exact sack amount. An unknown sack entry contributes no information. If you
arrive with the fossil, a quiet line reminds you once a day. The distance label near
the Onyx disappears within five blocks or if you saved a waypoint within three.
Feeding him or hearing he is full hides both. A new riddle reopens the day.

Each known riddle replaces the starting point. Two consecutive misses suspend forecasts
until two subsequent observations on distinct days fit the order. An unknown clue
withdraws the guess for today and asks for a data update. No date is bundled.
All switches default on under `mining.fossil_muncher`. Use `.hud`, `.chat`, `.remind`,
`.marker` and `.predict` independently. Turning prediction off also removes tomorrow's
answer and forecast fields from rules. See [customization](customization.md).

### Not verified yet

**Needs recording.** Run the optional Fossil Muncher step. Check the stripped clue,
area at the Onyx, sack eligibility, and whether eating, rewards and already-full
replies arrive as separate messages. Only a reward within five seconds of eating
adds powder and essence. Compare profiles and several days to check the order,
one step per day and the assumed midnight US Eastern reset.

## Worms and Scatha

`mining.scatha` (#593, SAFE, on by default) runs only in the Crystal Hollows. The approaching
sound message starts the countdown with a warning sound. For three seconds the nearest new visible Worm or Scatha
gives the one notice, **Worm** or **Scatha!**. If none comes into sight, it says **Worm or Scatha coming**. With `type_alert`
off that notice comes at once. Only Scatha adds a second sound. The panel counts identified
spawns in this session. Your own kills are counted separately, also with a bow or an ability once
Combat XP shows (#1360).

Under `mining.scatha.`, `enabled`, `type_alert`, and `count_kills` default on.
`pet_title` (chat alerts already shows the pet) and `ready_alert` default off. Set `range` to 4–32 blocks (default 12) and `cooldown_seconds`
to 10–120 (default 30). With both type alerts and kill counting off, this feature releases
its mob subscription. Changing server, island or profile clears pending alerts and last readings.
Streaks and lifetime counts belong to the profile.

`edge` (8 blocks, 0 is off) says **Edge in 8 blocks** before you run into the bedrock around the island. One small
line per approach, only while you mine and have come at least three blocks straight ahead in the last four seconds.
It is worked out from the island's fixed size (blocks 202 to 823) and your own position. No block is read. Go six blocks
further back than the warning and the next approach counts again.

All values and triggers below use the `mining.` prefix.

- Values include `worm_cooldown` (seconds, absent until a spawn), `worm_last`, `worms_session`,
  `scathas_session`, `scathas_total`, `worms_since_scatha`, `scathas_since_pet`,
  `scatha_pets_total` and `scatha_last_pet` (lowercase rarity).
- Triggers are `worm_spawned(kind)` (initially unknown), `worm_type(kind, streak)`,
  `worm_killed(kind)`, `worm_ready()` and `scatha_pet(rarity, magic_find, scathas_before)`.
  Missing Magic Find gives -1. An unresolved type or rarity gives `unknown`.

The spawn message (`chat.mining.worm`, SBO PartyEventHints.kt) and pet message
(`chat.mining.pet_drop`, SkyHanni RareDropMessages.kt) are OBSERVED. A Scatha drop resets
the pet streak immediately. The next Scatha pet item within five seconds supplies the rarity
word, otherwise the title reads “Scatha Pet!”. Record `mob.mining.worm` (UNVERIFIED, no
reference), body association, cooldown timing and inventory keys including a full inventory.

## Suspicious Scrap (#601, `mining.scrap`)

The timer starts when the Mod API reports your own `mineshaft` arrival, even if a friend
opened the shaft earlier. The location can lag the warp slightly. Every visit uses the same
starting signal. Only the `EXCAVATOR!` mining line counts. Corpse drops and sack transfers
never count. The chance halves after each find, so best and average compare first drops only.

The panel shows elapsed time until the first find, then the count and first time. Expand it
for rates, the percentage of completed shafts with a find and Mayhem versus plain averages.
Rates include the current visit and appear after 60 seconds of shaft time. Tracker active time
would lose gaps over three minutes between drops. Trips to Base Camp add no time.

Under `mining.scrap.`, `enabled`, `split_mayhem` for the comparison and chat suffix and `show_hud`
for panel rows default on. `chat_line` for each find and `best_alert` for a title and ping on
beating an existing record default off (#1118).

Values under `mining.` use seconds for times.

- Visit — `scrap_in_shaft`, `scrap_this_shaft`, `scrap_first_seconds`, `scrap_mayhem`.
- Session and profile — `scraps_session`, `scraps_total`, `scrap_per_hour`, `scrap_per_hour_total`.
- Profile — `scrap_best_first`, `scrap_avg_first`, `scrap_buffed_avg_first`, `scrap_plain_avg_first`, `scrap_shaft_share`.
- Panel — `scrap_last_shaft` in the Dwarven Mines until a profile change, `scrap_show`, `scrap_split_mayhem`.

Triggers are `mining.scrap_found` (index, seconds, first, best, buffed), `mining.scrap_mayhem`
(no fields) and `mining.scrap_shaft_left` (seconds, scraps, first_seconds, buffed). Unknown
find times use -1. Fire `mining.scrap_reset` to reset the session while retaining profile history.

**Not verified yet**

- Exact 26.x EXCAVATOR! wording, including any leading symbol or count.
- Mayhem scrap wording and whether it follows the location signal.
- Delay between warp and the Mod API location.

## Carpet colours

Turn on `mining.carpets` to tell carpets apart from mithril wool and tungsten in the
Dwarven Mines, including the Glacite Tunnels. It starts **off**. Only the drawn carpet
model and its particles change. The block, hitbox, mining actions and Pickobulus counts
stay the same. A coloured carpet may still be mineable.

| Setting under `mining.carpets.` | Default | Effect |
| --- | --- | --- |
| `color` | `red` | Any of the 16 dye names, including `light_blue` and `light_gray`. |
| `gray` | on | Recolour grey carpets. |
| `light_blue` | on | Recolour light blue carpets. |
| `light_gray` | on | Recolour light grey carpets. |

Carpets matching the target keep their model. The swap covers the whole view distance,
including decorations. Skyblocker checks for a sea lantern underneath. Our model lookup
has no position to make that check.

`mining.carpets_active` means at least one rule applies here. `mining.carpets_available`
reports model hook health every 20 ticks, publishing only changes. A missing hook leaves
vanilla colours. There is no card, alert or trigger.

**Cost.** No block scan or per-frame overlay. Model lookups read one volatile reference
and return immediately when idle. Active lookups check an immutable identity map.
Changes share Lava view's section rebuild, at most once every two seconds. The last
colour chosen during that interval takes effect on the next rebuild.

### Not verified yet

Try mining light grey carpets in the Glacite Tunnels. Pickobulus counts them as Hard
Stone. If they can be mined, reconsider the default for `light_gray`. Check Royal Palace
decorations, rebuild time at high render distance and compatibility with Sodium on 26.4.

## Dark Monoliths (`mining.monolith`)

The mod knows 14 places where an egg can be (`data/mining/monolith_spots.csv`): the Dark Monolith set in Skyblocker's
WaypointsTest.java (LGPL-3.0-or-later), named after the area in SkyHanni-REPO's `DWARVEN_MINES.json` (MIT). That
graph has a node within 2.2 blocks of each. Built by `tools/mining/build_places.py`. **Not verified yet** in the game by
us, and there may be more places. A mark says **Check** and the area: it is a place to look, not an egg.

Your own finds are added: an egg in clear sight, or one you use or break with the reward within three
seconds. A find within four blocks of a bundled spot takes its place and name. Other spots more than two blocks
away on any axis from every entry get the current area name and a number for repeats. Up to 40 finds
persist in `learned`.

Only a sight-tested read can outline an egg. The outline disappears on the next
sample without sight. A quiet notice appears once per cell per server, even across
warps. Sound defaults off. Known spot labels skip your waypoints within three blocks.
An egg in view gets its outline and one card row while you see it, in the top right corner. The ability cooldown goes first there. The nearest three unchecked spots and
the count appear for ten minutes after you collect one, not when you only walk past. Set `show` to `always` to go
round the spots from the start. Distance is a
straight line, not a route. The place on the card stays until it is checked or another is less than half as far (live capture
2026-12-31: with teleports it changed 213 times in 22 minutes). If all spots are checked the oldest check comes up first.
Hold the details key for session finds, coins and powder.

An empty check needs a loaded read with no visible egg. Six of nine floor cells
must be visible with eyes at least a block above the spot. Since only feet are
available we use feet height as a conservative lower bound. Alternatively, within
four blocks horizontally and three vertically, any visible block in the cube suffices.
Checks expire after five minutes because another player may have collected an egg.
Your reward clears checks and the nearest egg. A server change resets the hunt.

**Still to record:** each bundled spot (is an egg ever there, how far off), the exact reward line and glyph, whether use or break
collects it, each cell and spread (including offsets above one block), simultaneous
egg count and floor coverage at the pot, crane and platforms. Rock the Fish wording
is UNVERIFIED (no reference). Other rewards retain their text without a price.

## Puzzler (#607, `mining.puzzler`)

In the Dwarven Mines, the helper reads exactly ten arrows after `[NPC] Puzzler: `.
Skyblocker's Puzzler.java places the start at (181, 195, 135) facing south.
Each ▲ moves south (+z), ▼ north (−z), ◀ east (+x) and ▶ west (−x).
For `◀▲◀▲▲▶▶◀▲▼`, mine (182, 195, 138), one east and three south.
The blue outline marks the real block. The helper never edits the world.

The feature, `.chat` answer and `.waypoint` with distance label default on.
Enable `.beam` or `.path` for a beacon or the ten floor steps. A return to
the start shows only the outline. Set `.timeout_minutes` to 0–60 (default 10,
0 disables expiry). A repeat refreshes the timer silently. A new clue replaces
the marker. Mining the block, leaving, or switching server or profile clears it.

Under `mining.puzzler_`, values are `x`, `y`, `z`, `offset`, `arrows`, `active`
and `distance` (feet to block centre, rounded to the nearest block when available).
The `clue` trigger carries arrows, coordinates and signed east and south offsets.
`mined` carries coordinates, block ID and elapsed seconds. It reports a local
break without confirming a reward. Listen for `expired` or fire `reset` to clear.

**Not verified yet**

- Record the exact 26.x prefix, glyphs, count and spacing after formatting is stripped.
- Mine the marked block to check the start, floor height and direction map.
- Capture the reward and already-done replies for future success and daily tracking.
- Check that mining the marked block clears the mark ([mined blocks](#mined-blocks)).

## Dwarven dailies (#617, `mining.dailies`)

Safe and on by default. Four rows share the mining panel in the Dwarven Mines.
The clock runs everywhere. Visits, reward totals and reminder stamps survive restarts per profile.

- **King.** Each reign lasts one SkyBlock day (20 minutes). SkyHanni's KingTalismanHelper
  uses the zero-based index `(day of month + 5) % 7` into Brammor, Emkam, Redros, Erren,
  Thormyr, Emmor, Grandan. Day 31 is Emkam and day 1 is Grandan. We recalculate each
  future date so the next missing King accounts for that jump. Once per day, chat
  gives the time left if you still need today's King. Opening Commissions counts when
  the known area is Royal Palace and the known position is within 10 blocks of
  (129.6, 196.5, 194.1). At least one check must be available. Holding a Royal Pigeon
  excludes the visit. The talisman message completes all seven and hides the row.
- **Star Cult.** Meetings run from midnight to 06:00 (five real minutes) on days
  7, 14, 21 and 28 each month. The row counts down to the start, then to the end.
  Wearing the Fallen Star Hat shows the countdown throughout the month. Dalir's
  reward supplies the game's attendance total. This timer is separate from star crashes.
- **Don Expresso.** The row shows during the ten-minute Mithril Gourmand event, also with
  `mining.events` off. The sidebar gives the remaining pool and personal deliveries.
  Deliver at least 10 for rewards. Filling him doubles rewards; how much that takes depends on the lobby (100 to 200). The panel shows
  how many of those 10 you gave and any Tasty Mithril you carry. If Don announces he is full
  while you still carry some, chat includes the count and `/tptodonexpresso` as plain text.
- **Raffle.** The event pays nothing below 10 tickets, and the game does not say so ([guide](game/guides/commissions.md)).
  The event's row on the mining card becomes `Raffle 7/10 tickets · 1m 20s left`, green from 10 on. With `mining.events` off the row shows without the time. With 30 seconds left one notice says how many
  are missing, once per Raffle and only if you handed in at least one. `mining.raffle_ending` (`seconds`, `tickets`) fires with it.
  The line `Tickets: 8 (17.4%)` is read by SkyHanni and Custom Scoreboard; we have no recording of it.

Under `mining.dailies.`, `enabled` switches the feature and `hud` controls all rows.
The King row and reminder start once you have met a King (#1118).
`king_remind`, `don` and `raffle` default on, `sound` defaults off. `cult_remind_seconds` defaults to 0,
no reminder (maximum 600). `cult_anywhere` extends the warning beyond the mines
(default off). `cult_hud_minutes` defaults to 0, only a running meeting (0–60).

Values under `mining.` include `king_today`, `king_met_today`, `king_left_seconds`,
`king_next_missing`, `king_next_missing_seconds`, `kings_met`, `king_talisman`, `king_show`,
`cult_active`, `cult_seconds`, `cult_meetings`, `cult_show`, `gourmand_left`,
`gourmand_yours`, `gourmand_carried`, `gourmand_show`, `raffle_tickets` and `raffle_show`. The next King is absent
when all are met. Attendance is absent until Dalir confirms it. Gourmand values
clear when the event ends or you leave.

Rules can listen for `mining.king_met` (king, met count), `mining.king_new_day`
(king, met flag), `mining.king_talisman`, `mining.cult_soon` (seconds),
`mining.cult_started`, `mining.cult_attended` (count) and `mining.don_full` (carried).
Fire `mining.kings_reset` to clear visits and the talisman flag on this profile.

### Not verified yet

Record the King across several days and a month change, the palace position, area,
menu, repeat visits, Pigeon use and talisman message. Check the Cult boundaries,
any start or end lines and Dalir's punctuation. Capture the Gourmand sidebar including
the bonus suffix, Don's full line, the `MITHRIL_GOURMAND` item ID and what happens to leftovers.

### Not done yet

No click-to-teleport, Cult start or end chat detection, or King name tag check.
Puzzler and Fetchur are unchanged.

## Goblin Raid and Golden Goblin (#634, `mining.goblins`)

In the Dwarven Mines the start message, `mining.event`, the sidebar event or
`Kill goblins!`, and the Mining Event tab widget can each identify a raid.
Joining halfway works. The end message, another tab event, “Not announced”
or thirty seconds without a fresh raid signal ends it. Leaving is silent.

- **Raid** shows the sidebar zone. “Go there” appears only when your known
  area differs. Time left comes from the tab widget, including a separate
  “Ends in” header immediately after it. Otherwise the card uses elapsed
  minutes from `mining.event_elapsed` when available.
- **Kills** shows your sidebar count, kills per minute since detection and
  the shortfall or check mark. Joining late can inflate the initial rate.
- **Left** shows the remaining goblins. The meter measures the fraction
  cleared since the highest count seen during this raid.

The start line waits up to ten seconds for a zone and includes known time
left on a late join. A bell marks the goal. A warning gives the missing
kills near the end, only with tab time and a kill reading. Each fires once.
The local end summary uses the last observed kill count and pace and is
silent without a count. Superprotectrons get up to 20 outlines and the
nearest five get “10 kills” labels.

In the Mines, Crystal Hollows and Mineshafts, `mining.events` still owns
the spawn notification. For ten seconds after your spawn message, the
first scan with a new matching Golden or Diamond Goblin ID wins, nearest
first. At timeout the nearest matching goblin within 12 blocks can qualify.
This is an estimate, especially without a previous scan. The card shows
distance and seconds left from chat. The label counts down too. Outlines,
labels and the optional eye line all respect walls. Two missed scans mean
`killed` within six blocks of the last position or `lost` farther away.
Expiry means `despawned`. These outcomes are estimates.

### Settings

Under `mining.goblins.`, `enabled`, `hud`, `alerts` (titles and sounds),
`superprotectron` and `own_goblin` default on.
`summary` (local chat) and `line` default off. `goal_kills` defaults to 25 (0–500), `ending_seconds`
to 30 (0–120). Zero disables the corresponding goal or warning.
`despawn_seconds` defaults to 30 (10–120). ARGB defaults are
`superprotectron_color` FFFFD54F, `goblin_color` FF4CAF50 and
`diamond_color` FF4DD0E1.

### Values and triggers

Raid readings use `mining.raid_active`, `mining.raid_show`, `mining.raid_zone`, `mining.raid_in_zone`, `mining.raid_left_seconds`, `mining.raid_remaining`, `mining.raid_progress`, `mining.raid_kills`, `mining.raid_kills_per_minute`, `mining.raid_goal_left`, `mining.raid_superprotectrons`.
Session totals and last result use `mining.raids_session`, `mining.raid_last_kills`.
Personal spawn use `mining.goblin_own`, `mining.goblin_own_seconds`, `mining.goblin_own_distance`, `mining.goblin_own_show`.
Unknown area and missing tab time leave their values absent. Raid readings
clear on end. Rules can listen for `mining.raid` (state started or ended,
zone, kills), `mining.raid_goal` (kills), `mining.raid_ending` (seconds,
kills), `mining.goblin_own` (kind, distance, −1 if unknown) and
`mining.goblin_own_gone` (kind, reason).

### Not verified yet

Record the sidebar event, zone, remaining, kill hint and kill count with
(+N) and commas past 999. Capture the tab timer indentation. Check raid
length (SkyHanni uses five minutes, the wiki says ten), the 25-kill goal
and ten kills per Superprotectron. Confirm all three mob names as parsed,
delay after the spawn message and the assumed 30-second lifetime.

### Not done yet

Boss bar timing, server reward lines, per-profile raid history and
tracking other players’ goblins remain outside this feature.

## Fossil excavation profit (`mining.fossil_profit`)

Each finished dig costs one Suspicious Scrap, including an empty result. The Excavator card appears
after the first dig. It compares scrap spent with finds from `mining.scrap`, tracks fossils and Fossil Essence,
and shows session net, active-hour rate, average per dig, last result and profile best.
A missing area name never prevents counting. Profile totals survive a session reset.

The first chisel reading minus the lowest gives charges spent. If the first reading already shows
progress without a start button, usage is unknown (“not seen”) and excluded from the average. Live charges
and progress clear on menu close. The completion header preserves usage while rewards arrive.
The bar, another header or a three-second timeout ends collection.

**Settings** under `mining.fossil_profit.`

- `scrap_price` defaults to buy. Sell uses sale proceeds and free waives the cost.
  `dust_value` defaults to scrap at 1/100 per Fossil Essence (Fossil Dust until 0.24.4), using sell for free scrap.
  Researcher Beryl asks 100 for one. Choose none for zero.
  `powder_coins` values each Glacite Powder at 0 to 1,000 coins, initially zero.
- `chat` shows one local line per dig. `hover_min` hides priced rewards below 20,000 coins by default.
  Fossils use market prices. Typed books use enchant prices. Missing prices show **no price** and the
  net shows `, some unknown`. Only known amounts enter the ledger, with no later repricing.
  On Ironman, Stranded and Bingo rewards use NPC prices, and scrap and essence count on neither side.
- `fossil_alert` and `valuable_alert` give titles and sounds. A reward must exceed `valuable`
  (1,000,000 coins by default). `valuable_alert`, chat and `hud` start on, `fossil_alert` off (#1118). `only_center` starts off
  and restricts the card to the Fossil Research Center.

Under `mining.fossil_`, use `profit`, `profit_per_hour`, `profit_per_dig`, `digs`, `empty_digs`, `finds`, `dust`, `powder`, `charges_used`, `charges_avg`, `charges_left`, `progress`, `scrap_used`, `scrap_found`, `last`, `last_profit`, `top`, `unpriced`, `total`, `digs_total`, `best`, `hidden` and `show`.
The card also uses `cost`, `dust_coins`, `charges` and `names`. The last two describe the latest usage and fossil types.
The per-dig average needs one dig. Found scrap appears after the first find.

**Rules** can listen for `mining.fossil_profit_dig` with `profit`, `loot`, `cost`, `charges`
(-1 if unknown), `fossils`, `empty` and `partial`. The same prefix with `_fossil` carries
`fossil` and `count`, and `_valuable` carries `item`, `count` and `value`.
Fire `mining.fossil_profit_reset` to clear the session.

`/sbu fossils` lists each reward with its odds (1 in N digs), `/sbu fossils last` the last ten digs.

### Not verified yet

- Capture header spacing, four-space rewards, the closing bar and essence/powder amounts including any symbols, plus signs or x suffixes.
- Check empty message variants and whether an empty result stands alone or follows a header.
- Check the chisel and progress lore, their slots and update order on 26.x, and whether Start Excavator appears only before digging.
- Check when scrap leaves the inventory and what chat shows on abandonment.
- Record fossil names, typed and bare book lines, and Bazaar/BIN availability for fossils and Suspicious Scrap.
- Confirm the Mod API island and the exact Fossil Research Center area text.

### Not done yet

Abandoned digs incur no tracked cost. Bare books stay unpriced. The [Fossil solver](#fossil-solver-miningfossil_solver)
is a feature of its own. No donation valuation, sidebar essence check, tooltip changes or powder stack overlays.
The [Fossil Muncher](#fossil-muncher-miningfossil_muncher) has a separate daily tracker.


## Fossil solver (`mining.fossil_solver`)

During a dig in the Fossil Excavator one tile is marked bright blue, the next to dig. Other tiles that must be fossil are green. The
card beside the menu lists at most three possible fossils with their odds and price, the charges left with the
fewest digs still needed, and the chance to finish. `Not possible` replaces that chance when the charges can no
longer do it, and the marks go away. Nothing shows before `Start Excavator` or after the last tile. It reads and
marks only, every click is yours.

**Avoid the fossil** (`avoid`, off) is for those who dig for the treasures between and for Fossil Essence. The blue tile is then the
least likely to be fossil, and the card shows that chance as `Fossil here` instead of the digs needed and the chance to finish.
Worked through for all 204 ways with 18 charges: 84 digs never touch the fossil, the other 120 touch one tile of it.

**Settings** under `mining.fossil_solver.`: `avoid` as above, `panel` (on) for the card, `shade` (off) for a faint tint on other
tiles at least three quarters as likely as the marked one, or as safe as it when avoiding. `hide_dirt` (off) removes the tooltip of undug tiles
during a dig, `hide_tiles` (off) that of every tile: dirt, fossil and empty. The card then also shows the progress,
so nothing the tooltip told is lost. With the card off, or while it says `No known fossil fits`, the tooltips stay,
because only they tell the charges then. `tile_chance` (on) adds the chance of fossil to the tooltip of each undug tile. The start screen, the finished board and your own inventory keep theirs.

**What it knows.** Six fossils can lie in the ground in 204 ways: Tusk (8 tiles), Webbed (10), Clubbed (11),
Spine (12), Footprint (13) and Ugly (16). Shapes and allowed turns are data from Skyblocker 6.12.0-beta.3
(LGPL-3.0-or-later) in `fossil_shapes.csv`, and loading fails when a tile count does not match. A white pane is fossil,
a brown one is undug, anything else was empty. From the first white tile on, progress is found tiles over all tiles
(12.5% can only be a Tusk), cut off or rounded at the last digit shown.
If a late progress line disagrees after the fossil was settled, the settled fossil stays. When no known shape
fits, the marks stop and the card says `No known fossil fits`.

**Assumption.** Each fossil is equally likely, and so is each way that fossil can lie. Nobody has published
counts. The order barely depends on it: the table gives both readings.

**How it picks.** A fossil tile has to be dug anyway, so only misses cost spare charges: 11 charges for a Tusk
allow 3 misses. Once the fossil is known, an exact search over the ways it can still lie finds the order that wins
the most of them with the misses left, the likeliest tile first among equals. Before the first white tile every dig
missed, so the plan is one fixed list per charge count. Those lists come from a wide search
(`fossil_openings.csv`). They aim at finishing, so with 9 charges they look only for a Tusk, the one fossil that
fits. Off the list it takes the tile that wins the most if it hits, step by step. That part is a heuristic, not a
proof. The plain rule, always dig the likeliest tile, finishes fewer fossils (the `Likeliest tile` columns).
If the percentage cannot be read, several fossils may stay possible after a white tile. Then the plan uses an
upper bound and the card leaves the chance out.

`FossilPlanTest` digs all 204 ways out with both rules:

| Charges | Finished | Likeliest tile | Every way equally likely | Likeliest tile |
| ---: | ---: | ---: | ---: | ---: |
| 8 | 0.4% | 0.4% | 0.5% | 0.5% |
| 9 | 2.9% | 2.9% | 3.4% | 3.4% |
| 10 | 8.8% | 8.0% | 9.8% | 8.8% |
| 11 | 19.2% | 16.7% | 18.6% | 15.7% |
| 12 | 33.1% | 27.9% | 28.4% | 24.0% |
| 13 | 46.4% | 39.0% | 40.2% | 34.3% |
| 14 | 61.8% | 60.5% | 57.4% | 57.4% |
| 15 | 77.0% | 76.0% | 75.0% | 74.5% |
| 16 | 83.4% | 82.1% | 82.4% | 81.4% |
| 17 | 89.8% | 89.8% | 89.2% | 89.2% |
| 18 | 100.0% | 99.1% | 100.0% | 99.0% |

Without a limit both need about 14 digs (13.96 and 13.98). The gain is in finishing, not in speed.

Under `mining.fossil_solver_` use `slot` (0 to 53), `chance` and `finish` in percent, `places` (ways left), `needed`
(fewest digs) and `fossil` once it is known. **Rules** can listen for `mining.fossil_solver_found` (`fossil`,
`charges`) and `mining.fossil_solver_lost` (`charges`, `needed`).

### Not verified yet

- Record a whole dig: pane colours, the order of the slot and lore updates, and whether progress counts up per tile.
- Check whether the menu reopens between digs and what it shows after the last charge.
- Check which panes empty tiles use. `hide_tiles` covers every colour of stained glass pane.
- In a window too small for any card beside the menu, the tooltips hide although the card has no room.
- Count which fossils turn up, to replace the equal odds.


## Scrap from the sacks (`mining.scrap_fetch`)

One button beside the Fossil Excavator, only before a dig (while it offers Start Excavator) and only while you carry fewer than
`below` (3) Suspicious Scrap. **Get 62 of 1.2k** runs `/gfs SUSPICIOUS_SCRAP 62` on your click and fills you up to `amount` (64).
It hides until the scrap arrives, for five seconds at most, so a second click takes nothing twice. The count is read from your
inventory while the menu is open, so it also comes back when a row of digs used the scrap up.

With no scrap in the sacks it says **Buy scrap** and opens the Bazaar page, but only when the sack count is exact and the profile can
trade. Sacks nobody has opened yet show no button. The client game test covers the click (`SlotMarksGameTest`).

Not verified yet: that the excavator stays open after `/gfs`, as SkyHanni's panel expects.

## Flowstate (`mining.flowstate`)

Hold a Flowstate pickaxe, drill or gauntlet in the Dwarven Mines, Crystal Hollows,
Mineshafts, the End or the Crimson Isle. The card counts [your own breaks](#mined-blocks) of known
mining blocks and shows the time left. Estimated Mining Speed is the enchantment
level times the first 200 blocks. The estimate stays separate from Breakpoints
because Tab may already include it. Expand the card for progress and your best.

Only your own breaks and Pickobulus results restart the ten seconds. Putting the
tool away pauses counting while the timer continues. Another Flowstate tool
updates the estimate. Changing island, sidebar server, profile or counting mode
ends the streak. Each profile keeps separate live records for the two modes.

With `count_spread` on, matching material within three blocks on each axis and
500 ms of your break, or up to 250 ms before it, can count as spread: when the server
breaks the blocks, it takes the spread ones first. Pickobulus suppresses these changes
until the result arrives or five seconds pass. Turn this setting off to count
only direct breaks. Without the block change feed, Pickobulus chat still works.

Under `mining.flowstate.`, `hud`, `count_spread`, `warn` and `best_alert` start on.
The warning fires once per pause at `warn_seconds` (3) from `warn_from` (50)
blocks. Enable `sound` for a cue. A streak beating an earlier record gets a
message when it ends if it reached `best_from` (200).

Values under `mining.flowstate_` are `streak`, `bonus`, `left_tenths`, `maxed`,
`level` (held tool) and `best`. Rules can listen for `maxed` (seconds, level),
`ending` (blocks, seconds_left, even with alerts off) and `ended` (blocks,
seconds, maxed, best) with the same prefix.

### Not verified yet

Record the optional Flowstate step with Tab Stats open. Check whether
every custom mining break counts, whether spread and Pickobulus
count, the bonus per level and the ten-second deadline. Test tool swaps, warps
and changes of block type. Check the 500 ms and three-block limits at high ping
and watch for a nearby miner's breaks counted as spread. Note any direct streak
text in chat, action bar or Tab. No reference reads such a line.

### Not in this run

Spider's Den, Gold Mine, Deep Caverns, a luck score, correcting Breakpoints,
mining blocks per second, sharing bests and a reset command.

## Against the other mods

- Puzzler keeps the real block visible and clears the marker after mining.
  Skyblocker substitutes Crimson Planks locally. We add coordinates, an offset,
  distance, optional beam and floor path, plus rule triggers. SkyHanni and SBO
  have no equivalent helper.

- Fetchur forecasts before the conversation, learns corrections and shows the
  shortfall and cost. Skyblocker replaces the clue with one of 12 answers.
  SkyOcean answers 13 with amounts and a craft link after the riddle.
  SkyHanni and SBO have no Fetchur helper.

- **Ahead:** time left per commission from your pace (nobody shows it); Forge timers that survive
  islands and restarts with one alert per process; ability cooldown learned from your own cycle
  instead of a fixed table; powder rate that ignores spending; one card instead of four text
  blocks. Cold warnings escalate and re-arm after cooling. SkyHanni warns once per world,
  Skyblocker shows an overlay and SBO has no equivalent. HotM reads caps and next
  prices directly and preserves unknown states. SkyHanni has fixed caps, Skyblocker
  shows levels without profile memory and SBO has no HotM equivalent.
- **Behind:** Crystal Hollows locations and event times shared by everyone in a lobby
  (Skyblocker, SkyHanni), and a mining weight rank. Both need the online backend.

## Glacite gem veins (`mining.tunnel_gems`)

Gem veins knows 55 places for ten gems from the first visit: 4 Onyx, 6 Aquamarine, 8 Citrine, 8 Peridot, 2 Ruby,
6 Amethyst, 6 Jade, 7 Sapphire, 6 Amber and 2 Topaz. They are in the commission route's file (`commission_places.csv`,
SkyHanni-REPO, MIT, and nine from Skyblocker, LGPL-3.0-or-later). Each is where the mapper stood, not the vein itself, and there are more veins than these. So a
place is drawn as a faint disc to go to, labelled “Onyx spot”, and its row on the card ends in “not seen yet”. It is
never saved, shared or counted as seen.

To add your own in Glacite Tunnels and Great Glacite Lake, aim at three different glass blocks or panes
of one gem, or mine one. Your vein replaces the nearest place of that gem within eight blocks. Only the reachable crosshair target and your own
breaks count. The feature never scans behind stone or sends input.
It groups observations within five blocks on each axis and merges neighbouring
groups up to 24 blocks per side. Unconfirmed groups stay out of the saved list.

The two-line card puts open gem collectors from Tab first. Use details for up
to six gems and how many veins you have seen. Gems nobody asked for only show your own veins. Each row gives distance and, when facing is
available, direction to the best vein for that gem. Without a commission, a chosen gem or a vein of
your own there is no card. After five breaks and walking over eight blocks away,
that vein ranks last within its priority group, the one mined longest ago first. A vein that is nearly mined out or was
emptied by others does so at once and loses its mark ([veins that run out](#veins-that-run-out)). A bundled place where you found
nothing also comes last, until you change servers. “Mined” gives elapsed time
since the last break. Changing servers clears that history. A waypoint within
eight blocks suppresses the duplicate mark while keeping the row.

**Farm one gem:** set `gem` to one of the ten. Card, marks and line lead to
the nearest vein of it on foot, then on to the next when you have mined one and walked away. The next one is
marked at any distance, and the way does not turn back when the first vein's time is over.

When a commission asks for the nearest marked vein, a line leads there over ground you have walked or ready-made paths
([walked paths](combat-fishing.md#walked-paths-worldwalked_paths)), unless the commission route already leads
somewhere. A bundled vein without a known way does not count: the line then goes to the nearest one you saw.
A ready-made path is not checked for dangers. While [another guide](combat-fishing.md#one-line-at-a-time) leads, this one is hidden, and
a bundled place you pass does not count as visited.

The chosen gem goes before every commission, on the card, in the marks and for the line. While a way to it is known, the
commission route draws no line and keeps its marks. The route has its line back outside the Tunnels, with
Gem veins or its `markers` off, and after two seconds without a known way to the chosen gem.

Settings under `mining.tunnel_gems.` apply immediately.

- `markers`, `hud` and `learn` start on. Turning learning off keeps
  the list. `mark` ([marks](marks.md)) starts as an outline
  in sight and can show remembered places through stone.
- `gem` defaults to `none` (only commissions).
- `show` defaults to `commission`, only wanted gems (#1118). Choose `all` to mark every gem.
  `max` defaults to 6 marks (1–20), `range` to 96 blocks (16–256).
  The card can still guide you to distant veins. `recent_seconds` defaults
  to 180, the 3 minutes a Tunnel gem takes to come back (0–600, zero disables the penalty).
- At 150 veins the hint says “List full”. To replace the list, clear or paste
  `learned`. Share that text with a friend to pass on recorded spots. It
  stores gem, inclusive bounds, anchor and count. Revisited blocks inside
  restored bounds count as already seen.

Values under `mining.tunnel_gems_` are `known`, `next`, `next_distance` in
whole blocks, `wanted` and `missing` (comma-separated gem names). `known` counts your own veins, `wanted` includes the
chosen gem, and `missing` is a wanted gem without any place. They clear
outside the area. Local triggers are `mining.tunnel_gem_learned` (gem, x, y,
z, known) and `mining.tunnel_gem_arrived` (gem, wanted) within six blocks of
the first pick, rearmed beyond twelve.

### Not verified yet

No bundled place was checked in the game by us, nor how far the glass is from it (we assume eight blocks).
Record a walk through every tunnel. Check each glass colour against drops,
positions on two servers, the five-block gap and 24-block limit, decorative
glass false positives, side tunnel sidebar names, crosshair reach versus drill
reach and how long mined veins stay empty. Keep that session’s `learned` text
as the source for future data repository rows.

### Not in this run

See the
[Tunnels map](#glacite-tunnels-map-miningtunnels_map) for your walk.
Glacite, Umber, Tungsten, Mithril and Titanium spots,
mineshafts, Crystal Hollows (`mine-hollows-spots`), sharing learned spots with
`mining.commission_route`, regrowth timers, hotkeys, commands, individual
deletion and imports from other mods are outside this feature.

## Glacite Tunnels map (`mining.tunnels_map`)

Walk out of your first cell to see a north-up map. From the first visit it shows the known ways through the tunnels as
a faint grey, so you see where the tunnels go before you have been there. Ground you walk takes the colour of its area over it.
The ways are the ready-made ones of the guide line (SkyHanni-REPO, MIT, [walked paths](combat-fishing.md#walked-paths-worldwalked_paths)):
they show while that feature and its `mapped` setting are on, are never saved or counted as walked, and nobody checked
them in the game. `ground` switches them off here. It follows you and fades
while you mine. A new portal or reaching the first Cold warning with a known
way home also wakes it. Arrival alone stays quiet. Hold details for a fitted
view, heading, nearby level, wanted gems, nearest landmark and walked count.

Every four ticks the map
records only the 6 × 6 block cell under your feet. A warp leaves a gap.
Transparent space means unknown. Icy blue marks Glacite Tunnels, deep blue
Great Glacite Lake, amber Dwarven Base Camp and violet Fossil Research Center.
A cell is bright when its recorded height range overlaps your height ±12
blocks. Other levels dim. Upper and lower compare your height with the
midpoint of the range within two cells when it spans at least 12 blocks.
Overlapping floors in one cell share a range.

The bright player dot takes priority over the warning-coloured portal.
The portal mark estimates your position at the first open sample and clears
with the timer. Pale gold marks [wiki landmarks](game/guides/glacite-tunnels.md).
Wanted veins use solid gem colours, other veins are faint. Bundled places you have not seen a vein at are half as
strong, and left out within eight blocks of a commission place. Accent marks show
known commission places, including saved player overrides. The caption points to the nearest wanted vein.
In the Tunnels or Lake at the first `mining.cold.thresholds` step (normally
50), it points instead to the nearest walked camp cell at its midpoint
height. Distances are straight lines. Frozen Corpses only exist in separate
mineshaft instances. See [Mineshaft markers](#mineshaft-markers-miningmineshaft_marks).

Under `mining.tunnels_map.`, `enabled` defaults on. Set `show` to `moving` or
`always`, `size` to `small`, `normal` (default) or `large`, and `cell` to 2–5 gp
(default 3). Switch off `learn` to keep the map without recording. Toggle
`ground`, `veins`, `landmarks`, `portal` and `camp` separately. Changes save every 30
seconds and on deactivation. Copy `learned` to share, paste to replace, or
clear to start over. At 4,000 cells or 65,536 encoded bytes, “Map · Full, no new ground”
means learning stopped. Old cells stay. Oversized imports keep complete
entries that fit.

Values under `mining.tunnels_map_` are `cell` after moving, `known`, `level`,
`camp_distance`, `camp_direction` and `portal`. The HUD uses `card` and
`pinned` internally. Existing triggers are `mining.mineshaft_portal_closing`,
`mining.cold_warning` and `mining.tunnel_gem_arrived`.

### Not verified yet

No recording includes a Tunnels walk with positions. Use `/sbu record` during
the `tunnels-map` step and keep raw recordings out of git. Check yaw arrows,
6-block cells at 3 gp on GUI scales 2 and 3, the ±12 split, side tunnel
sidebar names, wiki coordinates, portal estimate, camp distance against the
campfire and save size after a full walk.

### Not in this run

Warp keys, reading the Commissions menu, the width of the tunnels (we know the ways, not the walls), corpses, a full-screen map
and click-to-waypoint are outside this run.

## Spread map (`mining.spread_map`)

Quiet until your Heart of the Mountain has the Efficient Miner perk (#1118). The card starts
hidden in the HUD editor.

Look at or break Umber or Tungsten in a Glacite area or mineshaft. The map
tints visible blocks of that metal. Green marks at least 90% of the highest
neighbour count, blue at least 60%, grey the rest. A uniform view is blue
with no pick. The outline favours the most useful neighbours for the saved
Efficient Miner level, then the densest cluster. At level L we estimate
`ceil((3 + 3L) / 100)` possible extras, zero at level zero. With no saved
level we use the full count. Ties favour the crosshair, then the nearest
block. A visible pick in the top set stays until beaten by two.

Only a clear ray to an open face qualifies. Neighbour totals include unseen
blocks. Their positions stay private. Movement checks use whole blocks and
five-degree steps every ten ticks. Metal changes request a scan next tick,
with at least four ticks between scans. Standing still costs no repeat scan.
The map never aims, clicks or mines.

Settings under `mining.spread_map.` apply immediately.

- `show` defaults to `umber_tungsten`, with `umber` and `tungsten` filters.
  `count` defaults to `touching` (26 neighbours). Choose `faces` for six.
- `radius` defaults to 6 blocks (3–8), `max` to 40 blocks (5–120) and
  `opacity` to 30% (10–80%). `show_rest` starts off. `pick` and `hud` start on.
- `linger_seconds` keeps the last metal active for 10 seconds (2–60).

The card compares your target with the highest score. After five samples it
shows average extra blocks over up to 50 breaks of this metal on this server.
Each direct break opens a 250 ms window for distinct other blocks of the same
metal cleared within two blocks. A clear beyond two and within five spoils
the sample unless another overlapping break can account for it. Each extra
goes to the closest eligible break, newest on ties. The meter also counts
samples where all extras shared a face, including breaks with no extras.

Values `mining.spread_target`, `mining.spread_best`, `mining.spread_metal` and
`mining.spread_average_hundredths` clear when inactive. No trigger.

### Not verified yet

Record both metals. Check block ids, face versus diagonal spread, chains,
spread across variants such as clay and cobblestone, and interference from
nearby miners. Check that inset tints show on opaque surfaces, disappear
behind walls and keep frame times steady with 120 boxes.

## Pickobulus preview (`mining.pickobulus`)

Hold a tool with Pickobulus and aim at a block. The card predicts the number
of visible blocks the throw could break. Counts and outlines require a clear
line from your eyes to an open face. Buried blocks and ore behind walls
never contribute. The actual blast can break more than you can see.
Hold HUD details for the three most common materials and the last comparison.
`Mithril Powder ~N` estimates the powder of the visible Mithril, 1, 3 or 5 per gray, green or blue block (Skyblocker's figures).
Powder bonuses are left out.
`Last 38/41 blocks` means chat reported 38 against a prediction of 41. We keep
up to 20 pairs in memory per server, matching a previewed throw with its
result within five seconds, including a miss. The preview never aims or throws.

Gold Mine, Deep Caverns and Dwarven Mines count known mining materials with
air on a face. In the Glacite Tunnels and Great Glacite Lake we also accept
infested cobblestone as Tungsten and infested stone or light grey carpet as
Hard Stone. Pity uses `mining.mineshaft.weights` across all visible materials,
halved because blocks from a blast count half.
Crystal Hollows and Mineshafts count visible unknown blocks as Other.
Air and bedrock never count.

Settings under `mining.pickobulus.` apply immediately. `outline`, `hud` and
`materials` start on. `opacity` defaults to 80% (20–100), `max_boxes` to 120
(20–216), nearest first. `on_cooldown` defaults to `dim` with grey outlines at
half opacity and seconds left. Choose `hide` or `show` to change this.
Without a matching ability timer the preview assumes ready.

Values under `mining.pickobulus_` are `blocks`, `ready` and `top` while
shown, plus `last_predicted` and `last_actual` for the last pair. No trigger.

One aim ray per tick while holding the tool. Only a changed target triggers
a scan, at least two ticks apart. The 6³ cube plus border costs 512 lookups
(the API allows 1,331) and at most 400 visibility rays. The scan checks
nearer blocks first and may miss farther ones at that limit. Moving around or
mining nearby with the same target may leave totals and visibility stale.

### Not verified yet

Skyblocker assumes a straight 20-block throw from 0.53625 blocks above the
eyes and a cube spanning −3 to +2 on each axis. Record near and far throws
to check origin, reach, blast shape, centring, buried blocks and survivors
per area. Check pickaxe, drill and gauntlet lore, tunnel block ids and
frame time with 120 outlines and the powder per block. No coin estimate.


## Precision Mining target (`mining.precision_target`)

Precision Mining gives +30% Mining Speed while you aim at the spot. A filled
box follows the newest particle. The box and optional face outline turn green
on `minecraft:happy_villager` and return to the accent colour on `minecraft:crit`.
A crit at the same point within 150 ms of the green signal keeps it green.
Both marks respect walls. Particle creation reaches the hook before local
render limits, so hiding the particles should leave the marker visible.

The feature starts on. In place of reading the attack key, it checks for a
pickaxe, drill or gauntlet and a particle within 0.15 blocks on each axis of
the crosshair block. Looking at air, a mob or another block clears the spot.
An unrelated particle in that same space can still count. The scope covers
the Gold Mine, Deep Caverns, Dwarven Mines, Crystal Hollows, Mineshafts,
Spider's Den, the End and Crimson Isle.

### Values and triggers

Under `mining.precision_`, a live spot supplies `live`, `on_target`, `face` and
`perk` (enabled, off or unknown). The HotM reading never gates the marker.
`block_uptime` and `uptime` give whole percentages of live time on target
after one second of samples. Changing blocks resets the block reading.
Session uptime survives gaps and clears on island, server or world changes
and deactivation.

`mining.precision_on_target` fires once on first aim per spot with `block`
(the registry id). When a previously aimed spot times out,
`mining.precision_lost` supplies `block` and accumulated `seconds_on`.

### Settings

Under `mining.precision_target.`, `tool_only` and `face` start on. The box
width `size` is 30 hundredths of a block (10–80), `opacity` is 70% (20–100)
and `hold_ms` bridges particle gaps for 400 ms (100–1500). Turn on `hud`
and add Precision in the HUD editor for aim status and both percentages
while live. Use `reset_uptime` to restart the session counter.

### Not verified yet

Record 26.4 ores, Mithril, gemstones and Glacite metals to confirm both
particle ids and face offsets. Check whether 0.15 misses spots or admits
neighbouring blocks. Measure particle gaps, spot movement and aim lag to
check the 400 ms hold. Confirm coverage in the Gold Mine, Deep Caverns,
End, Crimson Isle and Spider's Den. Check packet particles still reach the
hook with `performance.particles` hiding them.

### Not in this run

Breakpoints shows the ticks on the spot beside the plain ones. No aim
line, crosshair movement, sound, chat or input. A future packet-only hook
could exclude locally created particles.

## Crystal Hollows zone borders (`mining.area_walls`)

In the Crystal Hollows, approach a border to see a small grid in the colour of the
zone across it. Stone hides the grid and its label. The Zone borders card gives
the name, distance and direction even in a narrow tunnel. Commission targets
take priority over the Magma Fields heat warning colour. Hold HUD details to
see the current zone, remaining borders in distance order and Nucleus sides learned.

The provisional map covers x/z 202–824 and y 31–189 (`StructureLocations.inside`
and [mining notes](game/mining.md)). The midpoint and `commission_places.csv`
give x and z 513. Above the Magma Fields (initially y < 64), the quadrants are
Jungle NW, Mithril Deposits NE, Goblin Holdout SW and Precursor Remnants SE,
following `CompassSolver.ZONES` and the commission table.

Every four ticks we sample feet and sidebar. A position counts only after two
more seconds with the same zone. A changed name or server, missing position or
jump over eight blocks discards pending evidence. Special rooms use geometry
alone. Three contradictory samples a second apart can shift a seam, starting
with the least extreme reading. Errors over eight blocks are ignored. Close
bounds give their midpoint and crossed bounds reset the seam.

Until you have crossed a side of the Nucleus its border is an estimate, 40 blocks from the middle. The label says
“about here” and the card puts a ~ before the distance. The number comes from the area points in the Crystal Hollows graph of
[SkyHanni-REPO](https://github.com/SkyHanniStudios/SkyHanni-REPO) (MIT, commit `cf1cf3a7`): inside at 476 and 550, outside at
469 and 556, on all four corners. If the Nucleus has equal sides around the middle, the true border is at most three blocks away.
SkyHanni’s own walls, Skyblocker and SkyOcean draw it 47 to 53 blocks out instead (460 to 565), so only the crossing settles it.
Standing in a named zone inside the estimate pushes the line back at once.
Walk across each side and pause on both sides to replace it.
The map pairs the furthest inside point with a quadrant observation within four
blocks, at least two blocks clear of a corner along the other axis. Each side
is corrected independently. Learned coordinates carry across lobbies because only rooms move.

The feature defaults on. Under `mining.area_walls.`, `lines` controls the grid,
`fill` (off) adds a soft plane in the zone's colour behind it, seen from both sides and hidden by stone,
`labels` its names, `names` (off) the four zones in the corners of the Nucleus while you stand in it, `floor` the Magma boundary, `nucleus` guidance inside the
Nucleus and `hud` the card. The card starts hidden in the HUD editor (#1118). Range (`range`) defaults to 8 blocks, adjustable
from 4 to 48 with a 12-block floor display cap. Turn off `learn` to freeze
the map. Share the `learned` text, paste a friend's or clear it to reset.

Rules can read `mining.hollows_zone`, `mining.hollows_next`,
`mining.hollows_next_distance` (whole blocks down), `mining.hollows_next_side`
and `mining.hollows_wanted` (comma-separated commission zones).
`mining.hollows_zone_entered` supplies `zone` and `from` one block inside
(empty origin on arrival). `mining.hollows_border_near` supplies `zone`,
`side` and `blocks`, rearming after two extra blocks or a zone change.
Both work with lines off.

### Not verified yet

Record all three seams to the block, their straightness, quadrant assignments
and the zone at y 64.0. Check each Nucleus side and whether the box holds at
all heights. Capture the six full sidebar names, names in tunnels beside special
rooms and sidebar lag at high ping to check the two-second delay. Check grid
readability at four-block spacing in narrow tunnels. Keep the session's
`learned` text as the source for confirmed coordinates.

### Not in this run

No exact Nucleus dimensions, through-wall rendering, special
room borders, Heat meter or alert, Dwarven
Mines or Glacite borders. Reconcile the one-block disagreement between
`CompassSolver` and `commission_places.csv` separately after recording.
See the [Hollows map](mining.md#crystal-hollows-map-mininghollows_map) for the learned boundaries.

## Hollows gemstone veins

Enable `mining.hollows_veins` to remember your own gemstone breaks. Your list starts empty, so until it fills
there are places to look at: 5,345 blocks where a natural vein can be, from [Coleweight](https://github.com/Ninjune/coleweight)
(MIT, commit `c5ed23d0`, notice beside `natural_veins.csv`, built by `tools/mining/build_places.py`). All but eight lie in the
Precursor Remnants, so the other zones still start empty. The list has no gems, and a lobby has a vein at only some.
Within 24 blocks the nearest get a faint white frame, never through walls. They only fill the marks your own veins leave
free (`max`), one per vein, and none where you have a vein within eight blocks. Seen in clear view without any gem, one is
gone for that lobby. Under the `commission` filter they show while a gem is wanted. They are never saved, counted or
copied. `places` switches them off.

By default a vein needs breaks in two different lobbies before it gets a label. Turn on
**Show single finds** for a question mark after the first visit. Returning to the same
server, even after a warp, contributes only once. The five nearest matching veins within
48 blocks get coloured labels that fade with distance. Walls hide them by default.

The book groups same-gem breaks within three blocks, including bridges across groups,
up to a 9 × 9 × 9 box. It saves the distinct mined cells (observed size), their bounds
for the centre, server IDs and last break time. It uses the local Minecraft account name
across SkyBlock profiles. A rename starts a separate book. Changed books go to the
background settings writer every ten seconds and on leaving. At 1,000 veins the oldest
single find goes first. A damaged book starts empty.

Only the five ordinary Hollows zones qualify. So the gem filter offers no Jasper: it lies only in Fairy Grottos, which are no zone and stand elsewhere in every lobby. The Nucleus, structure areas, unknown
areas and breaks within 16 blocks of a known structure location are excluded. The seven
Hollows glass and pane colours come from BlockTable. Only [blocks you mined](#mined-blocks) count,
not those of Mining Spread or of other players.
Stained-glass use on a support excludes adjacent cells in that lobby because the client
doesn't confirm placement or the clicked face. Identical decorative glass outside known
structures can still produce a single find.

Within 12 blocks, one nearby vein at a time gets a line-of-sight check and a complete
loaded block read. An empty vein in clear view hides for that lobby. Missing reads leave
the mark alone. The wall option shows remembered positions only. No scan adds a vein.

Use `/sbu veins count`, `forget nearest` (within range, regardless of filters), or
`clear` followed by `/sbu veins clear confirm`. `/sbu veins share` copies all centres
and gem names, including single finds. Import the text with `/sbu waypoint import`
in the Crystal Hollows. Nothing is sent automatically.

## Crystal Hollows map (`mining.hollows_map`)

North is up, or your heading with `rotate`. The summary shows your zone, facing and a missing crystal when known.
Closed LINE shows only that summary. The map wakes after a cell crossing or a new
place and fades after 10 idle seconds. Hold Left Alt for the search hint and
nearest pins with metres and north-up arrows. Walked coverage appears when
positive and space permits within the four-row limit.

The text-coloured dot marks you. A warning-coloured dot marks a solved Wishing
Compass target until its place is known. Solid pins come from NPCs, compass
solutions or manual edits. Faded pins with “about” in details come from area entry
or party chat. Large areas cover four cells. Open commissions brighten their
zone. The grid uses the stored [zone borders](#crystal-hollows-zone-borders-miningarea_walls)
even with walls off. The centre shows the Nucleus,
at its estimated size until you have crossed its sides. Below the floor, zone and place colours dim and
the summary reads Magma Fields. The two theme markers keep their normal opacity.

**Caves you have seen.** With `terrain` on, the map draws the shape of the caves at three times the detail
of a cell, in the zone's colour: brighter lies higher, in three steps. The Magma Fields are their own layer,
drawn in their own colour only while you are below. Every four ticks the feature takes the square
underfoot and the open space along your crosshair, up to the block it ends at or 32 blocks. That is one ray
and at most eleven squares. No block type is read, so an ore, chest or structure can never show, and nothing behind a
wall is learned. The picture is renewed at most once a second, kept with the lobby (1 to 2 KB of text) and saved
once a minute and when you leave. `rotate` keeps whole cells.

Why not the colour of the blocks: a simulated Hollows (noise caves, a quarter of an hour of walking, rays
in view) was drawn both ways at HUD size on 2026-12-23. Block colours came out as grey speckles, since most
surfaces are stone, and hid which zone a cave is in. The same squares in zone colours read clearly as tunnels
and halls. A quarter of an hour's caves are about 1,100 flat squares, built and laid out in 0.2 ms, at most once a
second.

A sample every four ticks brightens just the occupied cell. Teleports leave
no connecting trail. The [places book](#crystal-hollows-places-mininghollows_locations)
keeps up to eight lobbies for 700 minutes from first sight, also across a game restart
(hidden setting `mining.hollows_map.lobbies`, written at most every 10 s). A lobby ends long before
that, so an old one never returns. Names of players who shared a place are not saved: after a
restart the card says "shared in chat". A blank server ID records nothing. `/sbu hollows reset` forgets that lobby.
Search chooses the least walked zone of a missing crystal without a known
structure. Ties follow crystal order. Topaz counts the entire grid because
the Magma Fields share the same columns.

| Setting under `mining.hollows_map.` | Default | Effect |
| --- | --- | --- |
| `enabled` | on | Enable the map |
| `show` | moving | Choose moving or always in the Hollows |
| `cell` | 3 | 2–5 gp per cell, 64–160 gp across |
| `rotate` | off | Turn the map with your heading in 24 steps, with N on the summary |
| `places` | on | Show pins and names |
| `explored` | on | Track and show walked cells and percentages |
| `terrain` | on | Draw the caves you have seen. Needs `explored`, and a map that does not turn |
| `compass` | on | Show the solved target |
| `search` | on | Enable search, its values and trigger |

`mining.hollows_map_cell` gives zero-based col,row after moving.
`mining.hollows_map_explored` gives whole percent above zero.
`mining.hollows_map_search`, `mining.hollows_map_search_crystal` and
`mining.hollows_map_search_explored` give the zone, crystal and walked
percentage when available. `mining.hollows_map_card` holds the internal frame.
`mining.hollows_map_search_changed` carries zone, crystal and explored after
discovery or placement changes the target, using the previous target when
the search ends. Restores are silent. For entry and discovery use
`mining.hollows_zone_entered` and `mining.hollows_locations_learned`.

### Not verified yet

- Check Minecraft yaw 0 south, 180 north and −90 east against live facing.
- The 202–824 square divided into 32 cells per side gives 19.4375 blocks
  per cell. Check structure visibility and 3 gp readability at GUI scales 2 and 3.
- Record area walls first. Compare sidebar changes with learned seams and
  Nucleus sides. Cell centres determine colours, so small shifts can stay
  within the same cell.
- Check that caves look like the real ones, the three height steps (105 and 147), and that a mined tunnel shows.
- Check same-lobby returns, 700-minute expiry and the idle fade while mining.
- No committed fixture or December 14 or 17 raw recording covers a visit.
  Only the Crystal Hollows Sack appears. Use `/sbu record` with the Hollows map step.

### Not in this run

Block colours (see above), caves on a turning map, full-screen view,
lobby-wide sharing, waypoint packs (`mine-hollows-spots`)
and click-to-waypoint remain open.

## Quieter mining sounds (`mining.quiet`)

Off by default. Each choice accepts `keep` or `mute`. Heat also offers `thin`. The controls affect local playback only, with no card or alert.

- **Heat** defaults to `thin`. At Y ≤ 65 in the Crystal Hollows with at least 90 sidebar heat, the first wolf pant plays and the next can play ten seconds later. Only raw pitch 0 and volume 1 qualify. Immunity, a missing line or unknown height leaves the warning audible.
- **Metal Detector** defaults to `mute`. In the Mines of Divan, harp notes stop while holding the detector and for one second after putting it away. The solver still reads TREASURE from the action bar.
- The **Organ Donor** ding belongs to [Mineshaft markers](#mineshaft-markers-miningmineshaft_marks) since 2026-12-29.

The harp rule can silence unrelated positional harp notes during that window. Today's pitches and volumes of both sounds remain **UNVERIFIED**. Use the optional Quieter mining sounds playtest.
