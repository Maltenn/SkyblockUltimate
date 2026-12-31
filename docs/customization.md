# Customization and milestone A ("Everyday HUD")

What milestone A built (docs/roadmap.md), how players use it, and how features plug into it.
Code: `core/custom`, `core/track`, `core/alert`, `core/trigger`, `core/StandardServices`,
`domain/actionbar`, `api/time`, and the first feature module `features/everyday`.

## Enchanted Clock rules

`everyday.enchanted_clock` has `card`, `alert`, `sound` and switches named for the
activities below. Sound starts off. The layout hides the card by default.

| Value | Meaning |
| --- | --- |
| `everyday.clock_ready` | Number of enabled known activities ready, absent before any reading |
| `everyday.clock_next` | Name of the next charging activity with a time |
| `everyday.clock_next_at`, `everyday.clock_next_left` | Unix time and remaining time in seconds, absent without a next charge |
| `everyday.clock_<id>_left` | Seconds remaining, zero for ready, absent for disabled, problem or unknown |

The IDs are `minions`, `chocolate_factory`, `forge`, `aging`, `pet_training` (Fann),
`pet_sitter` (Kat) and `greenhouse`. The triggers `everyday.clock_used` and
`everyday.clock_ready` provide the activity name as `boost`. Use the remaining
seconds in a rule for repeat reminders.

## For players

Everything here prints only to your own screen; nothing is sent to the server.

### Commands

`/sbu` alone lists every command by what you want to do. Hover for what one does, click to fill it in.

| Type | What you get |
| --- | --- |
| `/sbu help <command>` | Everything that can follow a command, such as `/sbu help waypoint` |
| `/sbu help <group>` | `looks`, `search`, `track`, `lists`, `play`, `trouble` or `developer`, one line per command |
| `/sbu help <word>` | The commands that fit, such as `/sbu help fps` |

A mistyped word names the nearest one, a half typed command shows one example, and a command whose feature is off or
does not work here says so; click the answer to fill in the right command. Tab completes every fixed word.

The same verbs work everywhere: `add`, `remove`, `list`, `edit`, `clear`, `share` (copies a code) and `import` (reads the
clipboard). Older words, such as `/sbu profit delete`, `/sbu room copy`, `/sbu veins forget`, `/sbu paths forget`,
`/sbu highlight off` and `/sbu tag <player> off`, keep working.

**For developers:** every word stands in `CommandTable` (core) with its forms, its feature and the words a player may try
instead. Help, wrong input and completion come from it, and `CommandTableTest` fails when it does not match the commands,
a word that a feature adds included.

### Give one item a local look

Hold a SkyBlock item with a UUID. Use `/sbu look` and Tab to see the choices.

| Command | Effect |
| --- | --- |
| `/sbu look name My &bBlade` | Keep the rarity colour until an explicit colour. Use &0 through &f, `&#FF8800`, a fade such as `&#FF5555-#5555FFMy Blade` and &r to reset. |
| `/sbu look glint on`, `off` or `normal` | Force the shine, hide it or follow the real item. |
| `/sbu look model minecraft:diamond` | Show a vanilla item or a drawable SkyBlock catalogue ID. |
| `/sbu look dye #55AAFF` | Dye leather armor. |
| `/sbu look chestplate dye #FF5500 #3366FF #FFFFFF 3 bounce` | Animate the worn chestplate through three colours and back in three seconds. |
| `/sbu look leggings trim gold spire` | Set material and pattern on trimmable leggings. Tab lists the current registry choices. |
| `/sbu look helmet head BONZO_MASK` | Display a helmet as a head. Tab lists SkyBlock IDs with textures. |
| `/sbu look` | Open a screen for all of this, by mouse. |
| `/sbu look list` | Read the held item's choices. |
| `/sbu look reset` | Restore the held item's original appearance. |
| `/sbu look undo` | Take back this item's last change of the session, up to twenty. |

For a worn item, put `helmet`, `chestplate`, `leggings` or `boots` after `look`, including
for list, reset and undo. Each item needs a UUID. Use `name off`, `model off`, `dye off`, `trim off` or `head off`
to clear just that choice. A head covers helmet dye and trim until you turn it off.
A separate model takes priority in hand and in slots.

Use 2 to 6 #RRGGBB colours and 0.1 to 3600 seconds per cycle. The default `loop`
blends the last colour back to the first. With `bounce` the colours retrace their steps.
Matching durations stay together through warps. Reduce motion holds the first colour.

Names allow 48 characters plus formatting. Obfuscated text is disabled. Streamer mode
hides custom names. Only you see the changes. The real name stays under a rename and
server menus always show the original item. See [item looks](prices.md#custom-item-looks-itemscustom_look).

### Scoreboard lines

`/sbu scoreboard` hides, moves and adds lines on the scoreboard. Pick a ready-made one such as Bank, Party or Mithril Powder,
or write your own with the same text and values as a widget: `/sbu scoreboard add Bank: {skyblock.bank:short}`. See
[Scoreboard lines](everyday.md#scoreboard-lines-everydayscoreboard_lines).

### Text replacements

Use `/sbu replace` on SkyBlock. These rules are private to your Minecraft account.

| After `/sbu replace` | What happens |
| --- | --- |
| `edit` | Open your rules in the [editor](ui-toolkit.md#editor-for-the-players-own-lists). |
| `add red apple => &aPear` | Match a whole phrase in any case in all five places. |
| `add --case --anywhere XP => &bExperience&r points` | Match uppercase XP even inside a word. Either flag works alone. |
| `list` or `list 2` | Show five numbered rules per page and their options. |
| `where 1 chat,sidebar,tab,tooltip,nametag` | Choose any subset for rule 1. Use `all` to restore all five. |
| `off 1` or `on 1` | Pause or resume a rule without moving it. |
| `test red apple` | Preview literal changes by place, showing colour codes for editing. |
| `remove 1` | Delete a rule. Later rules move up a number. |

Up to 100 rules. Find text is literal, up to 64 UTF-16 units. Replacement text allows
128, including `&0`–`&f` colours, `&#FF8800` for any colour, `&l &o &n &m` for bold, italic, underlined
and struck text, and `&r` to return to the starting style. Several colours fade over the text that
follows: `add YourName => &#FF5555-#5555FFYourName` gives your own name a fade that only you see.
Obfuscation is blocked. See [display protections](everyday.md#text-replacements-everydaytext_replace).

### Profile viewer

| Value | Type | Meaning |
| --- | --- | --- |
| `profile.sections_known` | Long | Populated data tabs on the active profile |
| `profile.skill_average` | Double | Average once all ten counted levels are known |
| `profile.known_worth` | Long | Positive value of known items in coins, absent at zero |
| `profile.profiles_known` | Long | Retained profiles including alpha |
| `profile.open` | Boolean | The local viewer is open |
| `profile.networth` | Long | Active profile estimate after exclusions |
| `profile.networth_sellable` | Long | Estimated sellable portion including coins |
| `profile.networth_soulbound` | Long | Bound portion even if excluded by the soulbound setting |
| `profile.networth_coins` | Long | Purse plus approximate bank |
| `profile.networth_categories` | Long | Known sources including separately shown museum |
| `profile.networth_oldest_hours` | Double | Age of oldest source at computation |
| `profile.networth_top` | String | Most valuable priced stack name when available |

Net worth keys appear with local readings and reset on profile switches.
`profile.networth_crossed` supplies `total` and the highest crossed `threshold` in coins.
Set `everyday.profile.networth_step` above zero to choose the interval. The first reading
after activation, join, transfer or profile change is silent. Price refreshes and settings
changes do not fire it. A step already reached does not fire again when the total dips and
returns, such as when you take armor off and on. There is no built-in alert.

### Item values

`prices.valuation` is a string with the effective value `market` or `npc`, even in Automatic mode.
`prices.valuation_changed` fires once when that value changes. Its fields are `valuation` (the new
value) and `reason` (`profile` or `setting`). See [Item values](prices.md#item-values-pricesvaluation).

### Pause everything

Open `/sbu settings` and choose **Mod** or search for **pause**. Switch **Pause everything**
on to stop features, your own widgets and rules. A small **Paused** chip stays at the top left.
Switch it off or restart the game to resume. **Resume after, minutes** remembers your preferred
timer from 0 to 240 minutes. Zero means no timer. Changing it during a pause restarts the
countdown. The chip rounds remaining minutes up.

`/sbu pause` switches it from chat or a command key, `/sbu pause 15` pauses for 15 minutes and
`/sbu pause off` resumes. `/sbu status` says when a pause is on. A typed number is remembered like the setting.

Your switches stay as you set them. Edits you make while paused are saved and apply when
you resume. Features start fresh for your current island. Saved data stays intact, but trackers
miss events during the pause. Capture, game-state readers, `/sbu record`, notices, the kill
switch, Appearance and a running playtest's card keep working. Existing alerts expire normally.

The kill switch takes priority over pause, then playtest overrides, then your switches.
If the kill switch disables `sbu.pause`, the pause ends and follows the session switch again
when the kill is withdrawn. The value `sbu.paused` is true only during a pause and
`sbu.pause_minutes_left` is available only during a countdown.

### Not verified yet

- Check the chip's size and position beside the vanilla HUD and notice panel at 854 Ã— 480 and 1920 Ã— 1080.
- Check the two rows under Mod and confirm menus, tooltips and the world lose all feature overlays.
- Change servers while paused and check the right features return on resume.

### Not in this run

- A pause line in `/sbu status`, a warning at playtest start, dimmed or marked settings rows
  and an explanation in the empty HUD editor.
- Per-area pauses. Add-ons can introduce new areas, and a free-text selector needs input tests.
  `PauseGate.holds` identifies the affected features.
- Pausing Appearance or saving a pause across restarts. A future persistent option would
  need explicit opt-in and a startup reminder.
- A new API type or `FeatureState.PAUSED`. The gate uses existing lifecycle, kill switch,
  settings catalogue, settings screen and playtest code unchanged.

### Built-in widgets (move them with `/sbu hud`)

| Widget | Shows | Settings |
| --- | --- | --- |
| [Compactor and Deletor](prices.md#compactor-and-deletor-642-itemscompactor) | Contents, marks, warnings and a hidden HUD card | `items.compactor.enabled` with `tooltip`, `slot_mark`, `warn_listed`, `rows` |
| [Tuning](prices.md#tuning-overview-587-itemstuning) | Stat bonus per tuned stat and unspent points | `items.tuning` (hidden by default) with `panel`, `hover`, `highlight_template`, `button_text`, `loadouts` |
| [Craft cost](prices.md#craft-cost-932-itemscraft_cost) | Last hovered quote in coins. `items.craft_cost_item` is the price key, `items.craft_cost_last` the cost, `items.craft_cost_saving` and `items.craft_cost_profit` positive differences only. Unknown values clear. Trigger `items.craft_cost_profitable` carries `item`, `cost`, `profit` on crossing the return threshold. | `items.craft_cost` with `buy`, `profit`, `min_saving`, `depth`, `forge` |
| [Accessory helper](prices.md#accessory-helper-926-itemsaccessories) | Bag ranking and purse plan. Values under `accessory.` include `missing`, `upgradable`, `duplicates`, `free_slots`, `pages_unread`, `best`, `best_mp`, `best_cost`, `best_coins_per_mp`, `plan_mp`, `plan_cost` | `items.accessories` with `enabled`, `panel`, `tooltip`, `marks`, `rows`, `budget`, `include_recomb`, `alert_per_mp` |
| [Power Stones](prices.md#power-stones-626-itemspower_stones) | Compare powers against the selected one, favourites, missing stone costs | `items.power_stones.enabled` with panel, hover, highlight_favorites, guide_prices, bazaar_click, focus, favorites |
| [Reforge advice](prices.md#reforge-advice-631-itemsreforge) | Ranked tooltip, menu prices, targets, roll count and overwrite warning | `items.reforge.enabled` with tooltip, panel, highlight, focus, target, rows, stones_at_blacksmith, warn_stone_overwrite |
| [Blocks/s](garden.md#blocks-per-second-352-gardenbps) | Current and sustained crop breaks, peak, missed hits, drops per block and profile best | `garden.bps` with `enabled`, `window`, `run_gap`, `best_seconds`, `low_alert`, `low_title` |
| [Visitor markers](garden.md#visitor-markers-635-gardenvisitor_world) | Visitor status and rare reward warnings | `garden.visitor_world` with `enabled`, `labels`, `outline`, `hide_click`, `rewards`, `use_value`, `alert`, `refuse_tint`, `panel`, `first_offer` |
| [Visitor guard](garden.md#visitor-guard-gardenvisitor_guard) | Stops the first click that refuses a rare visitor or accepts a loss, off by default | `garden.visitor_guard` with `enabled`, `refuse`, `new_visitors`, `loss`, `loss_from`. Trigger `garden.visitor_stopped` (`name`, `button`) |
| [Shopping list](garden.md#visitor-stock-gardenvisitor_stock) | Missing visitor items and Bazaar cost | `garden.visitor_stock` with `enabled`, `panel`, `hud`, `where`, `rows`, `cost`, `count_inventory`, `stale_hours`, `skip`, `covered_alert`, `sound` |
| [Contest rewards](garden.md#contest-rewards-gardencontest_rewards) | Waiting rewards, estimated medals and crop history | `garden.contest_rewards` with `enabled`, `panel`, `hover`, `tint`, `slot_text`, `rows`, `guess` |
| [Contest medal pace](garden.md#contest-medal-pace-gardencontest_medals) | Live placement, projected bracket, required pace and saved targets | `garden.contest_medals` with `enabled`, `card`, `target`, `reached_line`, `panel`, `history` |
| [Voter's Badge progress](garden.md#voters-badge-progress-gardenmayor_badge) | Mayor visitors served, next badge and rose invitations | `garden.mayor_badge.enabled` |
| [Visitor log](garden.md#visitor-log-gardenvisitor_log) | Confirmed profit, visitor history and logbook totals | `garden.visitor_log` with `enabled`, `panel`, `hover`, `mark_never`, `scope` |
| [Composter upgrades](garden.md#composter-upgrades-gardencomposter_upgrade) | Next tier by payback, optional HUD and purchase trigger | `garden.composter_upgrade` with `enabled`, `refill_hours`, `count_brass`, `panel`, `hover`, `tooltip`, `slot_text`, `tint` |
| [Garden shops](garden.md#garden-shops-gardenshops) | Best trades per currency and wallet worth, optional HUD | `garden.shops` with `enabled`, `panel`, `rows`, `others`, `price`, `stale_days` |
| [Trap bait](garden.md#trap-bait-602-gardenpest_bait) | Bait to pest panel, target tint and tooltip in trap menus | `garden.pest_bait` with `enabled`, `panel`, `slot_tint`, `tooltip`, `prices`. Shares `garden.sprays.aim` |
| [Pests in Configure Plots](garden.md#pests-in-configure-plots-606-gardendesk_pests) | Pest counts, tab discrepancies and the next plot | `garden.desk_pests` with `enabled`, `tint`, `count`, `panel`, `tab_check`, `sprays`, `here` |
| [Pest profit](garden.md#pest-profit-618-gardenpest_profit) | Priced loot, kills and net return | `garden.pest_profit` with `enabled`, `chat`, `alert_value`, `bits_value`, `sprays`, `pest`, `skip`. Shares `garden.farming.price_source` |
| [Farming Fortune](garden.md#farming-fortune-gardenfortune) | `garden.fortune`, `garden.fortune.<crop>` and `garden.fortune_` values `crop`, `source`, `age`, `universal`, `pest_penalty`, `other`, `next`, `next_coins_per` | `garden.fortune` with `enabled`, `hud`, `menu_panel`, `advice`, `prefer`, `change_step` |
| [Garden level](garden.md#garden-level-and-stereo-harmony) | `garden.level`, `garden.xp_total`, `garden.xp_left`, `garden.xp_past_max` and `garden.xp_session` are whole numbers when known. Tab alone supplies only level. | `garden.level.enabled` |
| [Mutation recipes](garden.md#mutation-recipes-gardenmutations) | Recipe lines on Greenhouse mutations, `/sbu mutation` | `garden.mutations` with `enabled`, `tooltip` |
| [Garden Chip prices](garden.md#garden-chip-prices-gardenchips) | `garden.chip_next` and `garden.chip_next_cost` while Manage Chips is open | `garden.chips` with `enabled`, `panel`, `hover` |
| [Stereo Harmony](garden.md#garden-level-and-stereo-harmony) | `garden.disc` (including None), `garden.disc_pest`, `garden.disc_crop`, and Boolean `garden.disc_fits` when comparable. `garden.disc_changed` fires after the baseline with `disc`, `pest` and `crop` (empty strings for missing details). | `garden.stereo.enabled` and the shared `garden.sprays.aim` |
| [Vacuum bag](garden.md#vacuum-bag-gardenvacuum) | Bag progress, Phillip’s bonus and hand-in notice | `garden.vacuum` with `enabled`, `hud`, `goal`, `alert`, `sound` |
| [Crop Fever effects](garden.md#crop-fever-effects-gardenfever_fx) | Edge glow, falling crops and a start sound. Needs Crop Fever. | `garden.fever_fx` with `enabled` (off), `glow`, `strength`, `crops`, `amount`, `sound`. Boolean values `garden.fever_fx_active` and `garden.fever_fx_available` |
| [Crop Fever](garden.md#crop-fever-and-harvest-feast-farm-events) | Countdown, breaks, tiers and profit | `garden.crop_fever` with `enabled`, `alert`, `end_alert`, `always`. Shares `garden.farming.price_source` |
| [Rare crop drops](garden.md#rare-crop-drops-gardenrare_crops) | Session and profile counts, dry spells and bonus tiers | `garden.rare_crops` with `enabled`, `alert`, `always`, `rows`, `tiers`, `hide_chat` |
| [Harvest Feast](garden.md#crop-fever-and-harvest-feast-farm-events) | Current and upcoming crops from Ted | `garden.harvest_feast` with `enabled`, `anywhere`, `rows` |
| [Lane](garden.md#lane-end-reminders-gardenlane_alerts) | Blocks and seconds to the lane end, heading | `garden.lane_alerts` (hidden by default) with `enabled`, `seconds_before`, `line`, `title`, `sound`, `marker`, `through_walls`, `hud`, `min_pass`, `forget` |
| [Farm guide](garden.md#farming-speed-and-angles-360-gardenfarm_guide) | Compare live speed and angles with lane targets and tune speed from measured breaks | `garden.farm_guide` with `enabled`, `layout_<crop>`, `speed_tolerance`, `yaw_tolerance`, `pitch_tolerance`, `speed_title`, `look_title`, `save_look`, `reset_look`, `sign_suggest` |
| [Look](garden.md#yaw-and-pitch-624-gardenlook) | Live yaw, pitch, facing and axis offset | `garden.look` (hidden by default) with `enabled`, `decimals`, `idle_seconds`, `tool_only`, `outside_garden` |
| [Mouse lock](garden.md#mouse-lock-gardenmouse_lock) | Hold yaw, pitch or both on the Garden | `garden.mouse_lock` (GREY, off) with `enabled`, `axes`, `auto`, `tool_release`, `teleport_blocks`, `menu_release`, `movement_left`, `ground_only`, `pest_tools`, `mousemat`, `indicator` |
| [Farming keys](garden.md#farming-keys-gardenfarm_keys) | Own keys for walking and breaking while a farming tool is held | `garden.farm_keys.enabled` (GREY, off until the first farming key is set in Controls). |
| [Straight crops](garden.md#straight-crops-gardensteady_crops) | Centre tall flowers and keep pack variants uniform in the Garden | `garden.steady_crops` (SAFE, off) with `center` and `variants` (both on) and `everywhere` (off). Boolean values `garden.steady_crops_active` and `garden.steady_crops_available`. No triggers. |
| [Farm start](garden.md#farm-start-and-last-stop-gardenfarm_start) | Last stop and farm start per crop and plot, distance and age | `garden.farm_start` (hidden by default) with `enabled`, `show`, `beam`, `mark`, `hud`, `all_plots`, `min_blocks`, `near_blocks`, `keep_hours`, `pin_start`, `unpin`, `forget` |
| [Less clutter while fishing](combat-fishing.md#fishing-clutter-fishingclutter-312) | Hidden and nearby hooks, particle rate, sounds and optional FPS comparison | `fishing.clutter` (card hidden by default, id `performance.fishing`) with `when`, `crowd`, `crowd_fishing`, `linger_seconds`, `other_bobbers`, `chum`, `keep_players`, `hook_particle_radius`, `particle_ids`, `measure` |
| [Particles](performance.md#particle-filter-457-performanceparticles) | Profile, storm state, drops/s and share, block effects/s, protected types and hook warnings | `performance.particles` (hidden by default) with `preset`, nine category shares, `keep_near`, `far_distance`, `far_where`, `block_bursts`, `cracks`, `never_hide`, `protect_watched`, `storm`, `storm_rate`, `storm_linger` |
| [Sky](performance.md#sky) | Clouds and Night Vision in air fog by island | `performance.sky` (off by default) with `cloud_islands`, `night_islands` and `night_brightness` (0 to 100) |
| [Less fog](performance.md#less-fog-performanceair_fog) | Air haze farther away by island | `performance.air_fog` (off by default) with `islands` (`crimson_isle`) and `distance` (256 blocks, 96 to 512) |
| [Head icon size](prices.md#head-icon-size-itemshead_size) | Player heads in slots, 50 to 200% | `items.head_size` (off by default), `size` starts at 115%, `menus` and `hotbar` independently enabled |
| [Clear shortbows](prices.md#clear-shortbows-itemsshortbow_overlay) | No white cooldown shade on shortbows | `items.shortbow_overlay` (on by default), no settings, values or triggers |
| [Vanilla HUD fixes](performance.md#vanilla-hud-fixes-performancehud_fixes) | Crosshair and vanilla hearts in any world | `performance.hud_fixes` (off by default) with `center`, `back`, `steady` and `compact` |
| [Held item](performance.md#held-item-performanceheld_item) | First-person size, position and swing | `performance.held_item` (off by default) with `size`, `sideways`, `height`, `depth`, `speed`, `ability` and `steady` |
| [Still hand on updates](performance.md#still-hand-on-updates-performanceheld_still) | No dip when only the lore or counters of the held item change | `performance.held_still` (on by default), no settings, values or triggers |
| [Smooth tab out](performance.md#smooth-tab-out-performancetab_out) | Borderless full screen and a frame limit while another window is in front | `performance.tab_out` (on by default) with `borderless` (on) and `fps` (30, 10 to 240) |
| [Smooth teleport](performance.md#smooth-teleport-performancesmooth_teleport) | First-person glide after a confirmed jump. Reduce motion keeps jumps instant. | `performance.smooth_teleport` (off), `duration` (40–200 ms, default 80), `etherwarp` (on) |
| [Dropped item size](performance.md#dropped-item-size-performancedrop_size) | Ground models by rarity, 50 to 300% | `performance.drop_size` (off by default) with `common`, `uncommon`, `rare`, `epic`, `legendary`, `mythic`, `divine`, `special` (includes Very Special) and `ultimate` (includes Admin) |
| [Dropped item outlines](performance.md#dropped-item-outlines-performancedrop_outline) | Visible ground loot in rarity colours | `performance.drop_outline` (off by default), `min_rarity` (Rare), `range` (24 blocks, 8–48), `max_items` (40 nearest, 1–64) |
| [Night Vision](performance.md#night-vision-performancenight_vision) | Brightness of an existing effect and how it ends | `performance.night_vision` (off by default) with `strength`, `dark_strength`, `dark_islands`, `fade`, `fade_seconds` |
| [Smart skip](performance.md#smart-skip-performancesmart_skip) | Skips work for armor stands, item faces, hidden sides of models and blocks that cannot be seen, hides nothing | `performance.smart_skip` (on by default) |
| [Sludge crowds](performance.md#sludge-crowds-performancesludge) | Hide distant Sludges and their tags in Crystal Hollows crowds | `performance.sludge` (off by default) |
| [Fire on mobs, own name](performance.md#fire-on-mobs-performanceentity_fire-and-your-own-name-performanceown_name) | No flames on burning mobs. Your name above your head in third person | `performance.entity_fire` and `performance.own_name` (both off by default) |
| [Horsezooka](performance.md#horsezooka-performancehorsezooka) | Hide nearby horses nobody rides while the Horsezooka is in your hand, Rift only | `performance.horsezooka` (off by default) with `distance` (16 blocks, 4–48) |
| [Stale entities](performance.md#stale-entities-performancestale) | Hide frozen mob tags, tagless models and brief bare stands | `performance.stale` (off by default) with `tags`, `models`, `flash_stands`, `grace` |
| [Kuudra supplies](combat-fishing.md#kuudra-supplies-373-combatkuudra_supplies) | Phase, supply progress or fuel count, carrying and nearest target | `combat.kuudra_supplies` with `markers`, `show`, `drop_spots`, `fuel`, `line`, `hud`, `alert_done`, `times`, `color_pile`, `color_target`, `color_drop` |
| [Boss Collection rewards](combat-fishing.md#boss-collection-rewards-combatboss_rewards) | Marks in the menus and one reminder per game start | `combat.boss_rewards` with `marks`, `reminder` |
| [New mob types](combat-fishing.md#new-mob-types-1573-combatnew_mob_types) | Which types Ike still pays for, on mobs and beside `/mobtypes`, and what to claim | `combat.new_mob_types` with `marks`, `reminder` |
| [Share mana used](combat-fishing.md#share-mana-used-combatkuudra_mana) | One party line on the Share key after an End Stone Sword use | `combat.kuudra_mana` |
| [Kuudra health](combat-fishing.md#kuudra-health-448-combatkuudra_health) | Health meter, DPS, time left, phase and tier | `combat.kuudra_health` with `box`, `label`, `hud`, `style`, `alert_percent`, `color` |
| [Kuudra danger](combat-fishing.md#kuudra-danger-468-combatkuudra_danger) | Floor level, overhead Dropship distance and Kuudra gap | `combat.kuudra_danger` with `floor`, `min_level`, `tiles`, `tile_range`, `floor_scan`, `dropship`, `dropship_range`, `title_dropship`, `kuudra_close`, `kuudra_range`, `sound`, `hud`, `color_low`, `color_high`, `color_dropship` |
| [Cells Alignment](combat-fishing.md#cells-alignment-combatcells_alignment) | Alignment meter, caster timers and players aligned | `combat.cells_alignment` with `hud`, `casters`, `only_kuudra`, `duration_seconds`, `cooldown_seconds`, `warn`, `warn_seconds`, `title`, `sound` |
| [Kuudra perk dimming](combat-fishing.md#kuudra-perk-dimming-combatkuudra_perks) | Dim selected perks in the Perk Menu | `combat.kuudra_perks.enabled` off, `supplies`, `stun` and `extras` on, `keep` and `also_dim` empty (32 names each, keep wins), `strength` 55 (20–85) |
| [Kuudra Fresh Tools](combat-fishing.md#kuudra-fresh-tools-combatkuudra_fresh) | Fresh row in Ballista and personal ×2 indicator | `combat.kuudra_fresh.enabled`, `row` and `party` on, `duration_seconds` 10 (3–30), `alert_self` off |
| [Ballista build](combat-fishing.md#kuudra-build-477-combatkuudra_build) | Ballista progress, piles left, helpers, rate, ETA, nearest pile, stun countdown and Fresh timers | `combat.kuudra_build` with `markers`, `marker_range`, `beam`, `tags`, `stun_percent`, `drop_alert`, `done_alert`, `sound`, `hud`, `color_low`, `color_high` |
| [Kuudra pearl](combat-fishing.md#kuudra-spots-and-pearls-combatkuudra_spots) | Pile distance, pitch, turn, flight time, landing countdown and miss | `combat.kuudra_spots` with `hud`, `arc`, `target`, `min_distance`, `supplies_only`, `safe_spots`, `stand_spots`, `pitch_offset`, `tolerance_degrees`, `tolerance` |
| [Kuudra crate priority](combat-fishing.md#kuudra-crate-priority-combatkuudra_priority) | Which supply crate to take next from your pre spot and the missing crate | `combat.kuudra_priority` with `hud`, `title`, `sound`, `markers`, `advanced`, `pre`, `use_calls`, `infer` |
| [Kuudra keys](combat-fishing.md#kuudra-keys-768-combatkuudra_keys) | Held keys, short resources, reputation and cost to buy the rest | `combat.kuudra_keys` with `hud`, `panel`, `tier`, `keep`, `count_sacks`, `cost`, `run_warning`, `sound` |
| [Kuudra chest profit](combat-fishing.md#kuudra-chest-profit-combatkuudra_profit) | Compare Free and Paid after the key and track confirmed profit | `combat.kuudra_profit` with `card`, `panel`, `slot_marks`, `essence`, `salvage`, `pet_bonus`, `extra_essence_percent`, `key_cost`, `result_seconds` |
| [Low enough to catch](combat-fishing.md#low-enough-to-catch-combatcatch_ready) | Outlines mobs under 10% health while you hold a huntaxe or Pocket Black Hole | `combat.catch_ready` with `sound`, `range`, `color` |
| [Target](combat-fishing.md#mob-health-bars-347-combathealth) | Mob health meter, DPS and time left | `combat.health` with `labels`, `style`, `number`, `full`, `range`, `max`, `target_range`, `own_boss`, `others`, `low_percent`, `color_high`, `color_mid`, `color_low` |
| [Fire](combat-fishing.md#fire-pillars-and-pits-363-combatblaze_fire) | Demonlord pillar countdown, hits left and pit warnings | `combat.blaze_fire` with `title`, `sound`, `urgent`, `warn_at`, `pace_hits`, `others`, `link_range`, `marker`, `marker_color`, `urgent_color`, `pits`, `pit_percents`, `pit_lead`, `pit_blocks` |
| [Bloodfiend](combat-fishing.md#riftstalker-bloodfiend-597-combatvampire) | Twinclaws, Mania, Steak and head effects on the Slayer card | `combat.vampire` with `enabled`, `twinclaws_title`, `mania_title`, `ring_check`, `ring_alert`, `steak_title`, `steak_soon_hp`, `mania_ride_seconds`, `effect_alert`, `effect_guess`, `ichor_textures`, `spring_textures`, `outline`, `outline_color`, `steak_color`, `effect_color` |
| [Healing Melon](combat-fishing.md#healing-melon-combatmelon) | Low hearts, best heal and total melons | `combat.melon` with `enabled`, `hearts`, `where`, `title`, `sound`, `without_melon`, `repeat_seconds` |
| [Atoned Horror explosion](combat-fishing.md#atoned-horror-explosion-combatrevenant) | Charge countdown, blast ring and back-off warning | `combat.revenant` with `enabled`, `title`, `sound`, `back_off`, `label`, `ring`, `radius`, `boom_tenths`, `learn`, `color_danger`, `color_safe` |
| [Packmaster Soul](combat-fishing.md#packmaster-soul-combatpackmaster) | The possessed wolf, when to hit and Bloodfrenzy | `combat.packmaster` with `enabled`, `mark`, `color`, `vulnerable_alert`, `frenzy_alert`, `mute_repellent` |
| [Tarantula](combat-fishing.md#tarantula-broodfather-combattarantula) | Invulnerable phase, your Egg Sacs and the tier V phase | `combat.tarantula` with `enabled`, `title`, `sound`, `outline`, `egg_sacs`, `sac_alert`, `sac_range` |
| [Sven's pups](combat-fishing.md#svens-pups-combatsven_pups) | Living pups and the damage your boss resists, on the Slayer card | `combat.sven_pups` with `enabled`, `alert` |
| [Damage](combat-fishing.md#damage-numbers-355-combatdamage) | Nearby splash DPS, crit share, biggest and profile best; your last ability hit with its average and best | `combat.damage` with `compact`, `digits`, `min`, `crit_style`, `merge`, `dps_range`, `big_hit` |
| [Ragnarock](combat-fishing.md#ragnarock-491-combatragnarock) | Channel meter, Strength gain, buff and cooldown countdowns, session casts and cancels | `combat.ragnarock` with `show`, `cast_alert`, `cancel_alert`, `end_alert`, `title`, `sound`, `channel_seconds`, `buff_seconds`, `cooldown_seconds`, `fallback_percent` |
| [Special mobs](combat-fishing.md#runic-and-corrupted-mobs-583-combatspecial_mobs) | Runic and corrupted mobs near, nearest, session kills and runes | `combat.special_mobs` (hidden by default) with `box`, `mark`, `alert_runic`, `alert_corrupted`, `range`, `runic_color`, `corrupted_color`, `both_color` |
| [Mob highlight](combat-fishing.md#for-players) | `/sbu highlight add <mob>`, `remove <mob>`, `list` or `clear` | `combat.mob_highlight` with `names`, `color` |
| [Carries](combat-fishing.md#carries-combatcarry) | `/sbu carry add Steve eman4 5` counts what you carry others through. Sends nothing. | `combat.carry` (off by default) with `lines`, `payments` |
| [Player tags](combat-fishing.md#player-tags-combatplayer_tags) | `/sbu tag Friend carry` adds a private note. `/sbu tag` lists tags. | `combat.player_tags` (off by default) with `entries`, `highlight`, `lobby_alert` |
| [Mob types](combat-fishing.md#mob-type-names-588-combatmob_types) | Types of your target and the damage enchant for them | `combat.mob_types` (hidden by default) with `tags`, `names`, `keep_icon`, `colors`, `dungeons`, `values`, `range` |
| [Ghosts](combat-fishing.md#ghosts-619-combatghosts) | Ghost kills, drops, coins, profit and XP per hour in The Mist | `combat.ghosts` with `kill_source`, `coins`, `coins_cap`, `sack_loot`, `alert_value`, `bag_alert` |
| [Bestiary](combat-fishing.md#bestiary-654-combatbestiary) | Family tier, remaining kills, pace and ETA | `combat.bestiary` with `hud`, `panel`, `rows`, `sort`, `hide_locked`, `near`, `tier_line`, `highlight_button`, `highlight_marks`. `/sbu bestiary <mob>` highlights a mob |
| [Summons](combat-fishing.md#summons-632-combatsummons) | Health, warnings, death notices and soul labels | `combat.summons` with `hud`, `outline`, `warn_percent`, `valuable_health`, `valuable_names`, `warn_title`, `warn_sound`, `death_alert`, `range`, `soul_labels`, `soul_textures`, `soul_guess`, `compact_chat`, `short_tags` |
| [Cocoons](combat-fishing.md#cocoons-combatcocoon) | Local warnings, mob names and measured hatch timers | `combat.cocoon` with `hud`, `labels`, `own_title`, `own_sound`, `slayer_title`, `slayer_sound`, `warn_names`, `others`, `guess`, `warp_guard`, `cocoon_textures`, `default_hatch` |
| [Fire Freeze](combat-fishing.md#fire-freeze-516-combatfire_freeze) | Circle count, impact, freeze and cooldown timers, miss feedback and Professor cue | `combat.fire_freeze` with `show`, `ring`, `labels`, `hub_labels`, `delay_seconds`, `freeze_seconds`, `radius`, `height`, `cooldown_seconds`, `confirm_ms`, `again_seconds`, `again_alert`, `immune`, `professor`, `professor_seconds`, `professor_alert`, `title`, `sound` |
| [Etherwarp](combat-fishing.md#etherwarp-combatetherwarp) | Landing state and distance | `combat.etherwarp` with `enabled`, `label`, `show_fails`, `distance` and the Helpers marker look |
| [Ability areas](combat-fishing.md#ability-areas-combatability_areas) | Fire Veil time, confirmation and separate mob counts for both rings | `combat.ability_areas` with `veil`, `veil_radius`, `veil_seconds`, `confirm_ms`, `gyro`, `gyro_radius`, `gyro_reach`, `height`, `count`, `card`, `hide_flames`, `veil_style`, `gyro_style`, `veil_color`, `veil_ending_color`, `gyro_color` |
| [Ability areas · Wisp pools](combat-fishing.md#ability-areas-combatability_areas) | Nearby count, nearest distance, inside status and one trigger each for discovery and entry | `combat.ability_areas` with `pool`, `pool_range`, `pool_low`, `pool_any_pet`, `pool_color`, `pool_low_color` |
| [Ability areas · Ichor Pool](combat-fishing.md#ability-areas-combatability_areas) | Seconds left and whether you stand in one | `combat.ability_areas` with `ichor`, `ichor_color` |
| [Armor stacks and Ferocity](combat-fishing.md#armor-stacks-and-ferocity-629-combatstacks) | Set meter, next loss, peak, time at max and temporary Ferocity | `combat.stacks` with `stacks`, `ferocity`, `full_alert`, `dropping_alert`, `lost_alert`, `sound`, `warn_seconds` and `baseline_seconds` |
| [Slayer profit](combat-fishing.md#slayer-profit-338) | Pin in the editor for five tiers by net, kills, coins per boss, session total and fight rate | `combat.slayer_profit` (hidden by default), `.breakdown` controls details on the main slayer card |
| Clock and events | The next two events with countdowns (Dark Auction, Jacob's Contest, Traveling Zoo, Spooky Festival, Fishing Festival when the mayor holds it, Season of Jerry, New Year, elections, Hoppity's Hunt, Harvest Feast, Year of the Seal, Witch and Pig); more, then the SkyBlock date and time (also on the sidebar), while the HUD details key (Left Alt) is held. Reminders are off until you pick events. Shown from 5 minutes before to 5 minutes after an event you are reminded of; pin it in the editor to keep it | `everyday.event_timers.shown` (how many), `.remind` (title and ping a minute before), `.remind_seconds`, `.remind.<event>` per event, `.soon_minutes` (how long around an event, 0 to show it only when pinned) |
| [My profit](everyday.md#my-profit) | Chosen pickups and sacks, value before tax and active hourly rate. Click to cycle matching lists | `everyday.custom_profit` with `trackers` and `period`, hidden by default |
| [Earnings](everyday.md#earnings) | Coins from slayer, fishing, visitors and more today, this week, month, mayor or in all. Click to change the time | `everyday.earnings` with `period`, hidden by default; `/sbu earned` for coins an hour and your goal, `/sbu earned [period]` in chat |
| [Pickups](everyday.md#pickup-log-358) | Recent inventory and sack quantities, values, item rates and session coins per hour | `everyday.pickup_log` with `lifetime`, `rows`, `sacks`, `shards`, `removed`, `session`, `price`, `min_value`, `alert_value`, `ignore` |
| Coins per hour | Coins per hour of active play, then the purse change this session, per profile. Off by default: add it in the editor | reset with `/sbu tracker reset coins`. Bank transfers and what you buy at the Bazaar or Auction House do not count |
| [Skill XP per hour](everyday.md#skill-goals) | Hidden by default. One line: the skill trained last and its XP per hour, or the time left to the goal set with `/sbu skill farming 60`; time to the next level and XP this session with the details key. Fades 10 s after the last XP gain | reset with `/sbu tracker reset skills` |
| [Collection progress](everyday.md#collection-progress-everydaycollections) | Left, time, rate and reward of the next tier while a chosen collection grows | `everyday.collections` with `which`, `panel`; `/sbu collection` |
| [Bank interest](everyday.md#bank-interest-everydaybank_interest) | Time to the next interest, the expected amount, what a deposit from the purse adds, what was paid, coins lost on death. Comes up before a payout when a deposit helps | `everyday.bank_interest` with `.remind` (on), `.remind_minutes` 60, `.min_gain` 10000, `.min_purse` 1000000, `.death` (on), `.min_loss` 500000, `.menu_lines` (on) |
| Skill XP per hour | Hidden by default. One line: the skill trained last and its XP per hour; time, XP and actions left to the next level and XP this session with the details key. Fades 10 s after the last XP gain | reset with `/sbu tracker reset skills` |
| [Sea creature species](combat-fishing.md#sea-creature-species-276) | Session leaders and categories, rare drought and profile collection | `/sbu tracker reset sea_creature_species` clears session counts and rates, keeping profile totals |
| [Sea creature fights](combat-fishing.md#sea-creature-fights-449-fishingfights) | Live health, fight timers, session kills and profile averages and bests | `/sbu tracker reset sea_creature_fights` clears session counts and rates, keeping profile totals and times |
| [Item details](prices.md#item-details-itemsdetails) | On by default | `items.details.enabled`, `obtained` (shift, always, off), `drill`, `midas`, `pet_candy`, `egg` |
| [Item comparison](prices.md#item-comparison-itemscompare) | On by default, while V is held | `items.compare.enabled`, `price` (on); the key is in Controls. No values or triggers. |
| [Armour colours](prices.md#armour-colours-itemsarmor_color) | On by default | `items.armor_color.enabled`, `unusual` (on), `hex` (shift, always, off). Hover, and `/sbu colors`: what you have and what you miss. No values or triggers. |
| `items.held_age_days` | Long | Calendar days since acquisition when the date is available and enabled |
| `items.held_egg_blocks` | Long | Recorded blocks walked with the held Prehistoric Egg, including zero |
| `items.held_egg_to_next` | Long | Blocks to the next listed step, absent after the last one |
| [Hide duplicate enchants](prices.md#hide-duplicate-enchants) | Hide vanilla copies with the same name and level in lore, on by default | `items.enchant_duplicates.enabled` |
| [Enchantment lore](prices.md#enchantment-lore-345) | Level colours, compact gear lore, stacking progress and Shift upgrade cost | `items.enchant_lore.enabled` |
| [Wardrobe](prices.md#wardrobe-overview-itemswardrobe) | Armor and equipment lists, comparison and page controls | `items.wardrobe.` settings include `panel`, `panel_rows`, `hide_empty`, `hide_locked`, `favourites_first`, `hover`, `model`, `stats`, `values`, `page_buttons`, `worn_check` |
| `wardrobe.sets` | Long | Known non-empty unlocked armor sets |
| `wardrobe.value` | Long | Equipped armor estimate with four known prices |
| `wardrobe.worn` | Long | Lowest matching stored armor number |
| `wardrobe.worn_label` | String | Matched set name |
| `wardrobe.worn_mixed` | Boolean | True only on partial matches |
| `wardrobe.worn_changed` | Trigger | `from`, `to`, `label` between known worn sets after baseline |
| [Armor set and loadout](prices.md#wardrobe-and-loadouts-337) | Last equipped armor set and loadout by profile. Hidden by default. Appears after changes and on the HUD details key | `items.wardrobe.favourites.*`, `items.loadouts.favourites.loadouts` |
| [Trophy fish collection](combat-fishing.md#trophy-fish-collection-340-fishingtrophy_collection) | Odger ranks, missing tiers, pity and fillet advice | `/sbu tracker reset trophy_collection` clears session counts only, keeping the profile collection and sync time |
| [Trophy frogs](combat-fishing.md#trophy-frogs-640-fishingtrophy_frogs) | `fishing.trophy_frogs` settings include hud, rows, new_frog_alert, new_tier_alert, item_fallback, menu_panel and catch_line | `trophy_frog.` values include cells, found, total, session_new, last_new, missing, tier_masks, synced, synced_minutes, recent and hud_enabled. Triggers include new_tier, duplicate, complete and synced. |
| [Blaze order](dungeons.md#blaze-order-dungeonsblaze-issue) | Dungeon panel order and count, next two marks and multi-arrow warning | `dungeons.blaze.enabled`, `.hud`, `.order`, `.mark_next`, `.numbers`, `.warn_bow`, `.chat` |
| [Personal secrets](dungeons.md#personal-secrets-dungeonssecrets-353) | Mine row with team share, local run summary and floor records | `dungeons.secrets.enabled`, `.hud`, `.summary_chat`, `.count_levers`, `.pb_alert` |
| [Close chests by key](dungeons.md#close-chests-by-key-dungeonschest_close) | One key press closes a secret chest. Off by default. Value `dungeon.chest_close_keys` | `dungeons.chest_close` · `enabled`, `keys` (`movement` or `any`) |
| [Secret chime](dungeons.md#secret-chime-dungeonssecret_chime) | Sound for local secret finds and nearby bat deaths | `dungeons.secret_chime.enabled`, `.sound`, `.item_sound`, `.bat_sound`, `.chests`, `.essence`, `.items`, `.bats`, `.levers`, `.in_boss`, `.mute_chest`, `.mute_lever`, `.line` |
| [Teammates](dungeons.md#teammates-dungeonsteammates-392) | Class, level, health, deaths, revives and metres in sight per teammate; class outline; missing classes before the start | `dungeons.teammates.enabled`, `.hud`, `.outline`, `.distance`, `.low_alert`, `.low_percent` |
| Alerts | Big text for alerts and rules | |
| Alert line (`sbu.alert.line`) | Short message above the action bar with a repeat count | |
| Toasts (`sbu.alert.toast`) | Up to three cards, newest first | |
| [Chat history](everyday.md#chat-history-604-chathistory) | Scrollback and local restore | `chat.history.enabled`, `chat.history.limit`, `chat.history.save` |
| [Chat words](everyday.md#chat-words-everydaychat_words) | Colour and sound for your name and your own words. Off by default. Trigger `chat.word_seen` with `word`, `sender`, `channel`, `message` | `everyday.chat_words` · `enabled`, `words`, `sound`, `cooldown` |
| [Chat channel](everyday.md#chat-channel) | Outgoing destination, DM time and warnings | `everyday.chat_channel.enabled`, `everyday.chat_channel.show` |
| [Connection](everyday.md#connection-346) | TPS, ping and likely cause of stalls on Hypixel | `everyday.connection.hud`, `.stall_ms`, `.lag_tps` |
| [Recent servers](everyday.md#recent-servers-everydayserver_history) | Time here and recent public servers. Expand for stay lengths. Hidden by default | `everyday.server_history.show_id`, `.card_rows` |
| [Streamer mode](everyday.md#streamer-mode-everydaystreamer_mode) | Streamer chip and display privacy on Hypixel. Off by default | `everyday.streamer_mode` with `lobby`, `tab`, `debug`, `chat_coords`, `boss_bar` |
| Alpha notice | Small line once per launch on the Alpha Network | `everyday.alpha_notice.enabled`, `everyday.alpha_notice.line` |
| [Move the game's HUD](ui-toolkit.md#the-games-own-parts-everydayvanilla_hud-1452) | `/sbu hud`, Tab, Game HUD: switch on the hotbar, XP bar, health and mana, action bar, item name or scoreboard and drag it. A place per island | `everyday.vanilla_hud` · `enabled` |
| [Held HUD layer](everyday.md#held-hud-layer-everydayhud_layer) | Bind HUD cards on a key in Controls. Hold or toggle a second layout | `everyday.hud_layer` · `enabled`, `key`, `mode` |
| [Camera zoom](everyday.md#camera-zoom-everydayzoom) | Bind Zoom in Controls or toggle with `/sbu zoom`. Wheel adjusts magnification | `everyday.zoom` · `enabled`, `mode`, `level`, `scroll`, `step`, `transition_ms`, `mouse`, `remember` |
| [Sprint key](everyday.md#sprint-key-everydaysprint) | Press sprint once and W keeps sprinting, with a tiny icon beside the hotbar | `everyday.sprint` · `enabled`, `key` (`toggle` or `hold`), `icon` (`always` or `on`), `color` |
| [Camera views](everyday.md#camera-views-everydaycamera_views) | Skip one third-person view with the perspective key on SkyBlock | `everyday.camera_views` · `enabled` (off), `skip` (`front` by default or `back`) |
| [Copy screenshots](everyday.md#copy-screenshots-everydayscreenshots) | Copy the saved image locally with the normal screenshot key. Boolean `everyday.screenshots_available` reports hook and clipboard support while active. | `everyday.screenshots` · `enabled` (off) |
| [Chat peek](everyday.md#chat-peek-everydaychat_peek) | Bind Peek at chat in Controls. Hold or toggle to read history while moving | `everyday.chat_peek` · `enabled`, `mode`, `scroll` |
| [Chat motion](everyday.md#chat-motion-everydaychat_motion) | New lines and input opening default on. Both use 120 ms (60–250 ms) and respect Reduce motion | `everyday.chat_motion` · `enabled`, `messages`, `opening`, `duration` |
| [Quiver](everyday.md#quiver) | Selected arrow count, fill meter and minutes left while shooting | `everyday.quiver.enabled`, `everyday.quiver.show` |
| [Active pet](everyday.md) | Level, rarity, XP meter, XP/h and ETA. Hold Left Alt for the held item | `everyday.pet.enabled` |
| [Fire Sale](everyday.md#fire-sale-everydayfire_sale) | Last tab countdown and stock across islands, optional watched items | `everyday.fire_sale.enabled` |
| [In water](everyday.md#in-water-everydayin_water) | Chip while in water on a Stranded profile. Hidden by default | `everyday.in_water.enabled` |
| [Mayor and election](everyday.md#mayor-and-election) | Perks, vote leaders, special elections and Jerry's rotation | `everyday.mayor.enabled` |
| [Gemstone profit](mining.md#gemstone-profit-348) | Gem income, live rates, Pristine share and sell advice | `mining.gem_profit.enabled` |
| [Nucleus profit](mining.md#crystal-nucleus-profit-571) | Profit per Crystal Nucleus run with real costs, run time and history | `mining.nucleus_profit.enabled` with `.chat`, `.hover_min`, `.cost_price`, `.jungle_key`, `.goblin_egg`, `.sapphire`, `.powder_coins`, `.valuable`, `.valuable_alert`, `.only_nucleus` |
| [Fossil excavation profit](mining.md#fossil-excavation-profit-miningfossil_profit) | Excavator net, scrap spent and charges | `mining.fossil_profit.enabled` with `.chat`, `.hover_min`, `.scrap_price`, `.dust_value`, `.powder_coins`, `.valuable`, `.valuable_alert`, `.fossil_alert`, `.only_center`, `.hud` |
| [Fossil solver](mining.md#fossil-solver-miningfossil_solver) | Next tile to dig, possible fossils, chance to finish and per tile | `mining.fossil_solver.enabled` with `.panel`, `.shade`, `.hide_dirt`, `.hide_tiles`, `.tile_chance` |
| [Fetchur](mining.md#fetchur-582-miningfetchur) | Fetchur's item of the day, amount, carried count, cost and completion | `mining.fetchur.enabled` with `.hud`, `.chat`, `.remind`, `.predict` |
| [Fossil Muncher](mining.md#fossil-muncher-miningfossil_muncher) | Daily fossil, count or price, completion and distance label | `mining.fossil_muncher.enabled` with `.hud`, `.chat`, `.remind`, `.predict`, `.marker` |
| [Puzzler](mining.md#puzzler-607-miningpuzzler) | Dwarven Mines answer block, distance and floor path | `mining.puzzler.enabled` with `.chat`, `.waypoint`, `.beam`, `.path`, `.timeout_minutes` |
| [Dwarven dailies](mining.md#dwarven-dailies-617-miningdailies) | King visits, Star Cult meetings, Don Expresso deliveries and Raffle tickets | `mining.dailies.enabled` with `.hud`, `.king_remind`, `.cult_remind_seconds`, `.cult_anywhere`, `.cult_hud_minutes`, `.don`, `.raffle`, `.sound` |
| [Goblin Raid and Golden Goblin](mining.md#goblin-raid-and-golden-goblin-634-mininggoblins) | Raid panel and alerts, Superprotectrons and personal goblin tracking | `mining.goblins.enabled`, `.alerts`, `.summary`, `.goal_kills`, `.ending_seconds`, `.superprotectron`, `.superprotectron_color`, `.own_goblin`, `.goblin_color`, `.diamond_color`, `.line`, `.despawn_seconds`, `.hud` |
| [Commission route](mining.md#commission-route-362) | numbered route to open commissions, hand-in stop | `mining.commission_route.enabled` (and its settings) |
| [Commission targets](mining.md#commission-targets) | Outlined mobs and blocks of open commissions | `mining.commission_target.enabled` with `.highlight`, `.labels`, `.color`, `.blocks` (`titanium`, `all`, `none`), `.near_sound`, `.repeat_seconds` |
| [Dark Monoliths](mining.md#dark-monoliths-miningmonolith) | Visible egg or next spot, checks and session rewards | `mining.monolith.hud` |
| [Gem veins](mining.md#glacite-gem-veins-miningtunnel_gems) | Distance and direction to tunnel veins, collector and chosen gems first | `mining.tunnel_gems.hud`, `.gem` |
| [Tunnels map](mining.md#glacite-tunnels-map-miningtunnels_map) | Walked levels, wanted veins, portal and Cold distance home | `mining.tunnels_map.show`, `.size`, `.cell`, `.learn`, `.ground`, `.veins`, `.landmarks`, `.portal`, `.camp`, `.learned` |
| [Pickobulus](mining.md#pickobulus-preview-miningpickobulus) | Visible blocks, materials, tunnel pity and last throw | `mining.pickobulus.hud` |
| [Spread map](mining.md#spread-map-miningspread_map) | Target and best neighbour counts, measured extra blocks per break | `mining.spread_map.hud` |
| [Zone borders](mining.md#crystal-hollows-zone-borders-miningarea_walls) | Nearest Crystal Hollows zone, distance and direction, highlighted for open commissions | `mining.area_walls.hud` |
| [Hollows map](mining.md#crystal-hollows-map-mininghollows_map) | North-up zones, lobby pins, walked cells and crystal search | `mining.hollows_map.show`, `.cell`, `.places`, `.explored`, `.compass`, `.search` |
| [Discord status](social.md#discord-status-socialdiscord) | Two lines on your Discord profile | `social.discord.details`, `social.discord.state`, `social.discord.privacy`, `social.discord.timer` |
| [Real players only](social.md#real-players-only-socialreal_players) | Filter Social Interactions on SkyBlock (default on) | `social.real_players.enabled`, hook health value `social.real_players_available` |
| [Heart of the Forest](foraging.md#heart-of-the-forest-341) | Perk levels, upgrade costs and affordability | `foraging.hotf.enabled` |
| [Lottery](foraging.md#lottery) | Daily Lottery and Beekeeper rolls | `foraging.lottery.enabled` with hud, beekeeper and arrival_line |
| [Sweep](foraging.md#sweep-349) | Expected logs, next log, style cues and swing statistics | `foraging.sweep.enabled` |
| [Throwing Axe](foraging.md#throwing-axe-foragingthrowing_axe) | Where a throw lands, the logs it cuts, logs a recent throw is cutting | `foraging.throwing_axe.enabled` |
| [Moonglade Beacon](foraging.md#moonglade-beacon-361) | Dial steps, cooldown and ready cue | `foraging.beacon.enabled` |
| [Lasso](foraging.md#lasso-374) | Target, progress to REEL, time left and catches | `foraging.lasso.enabled` |
| [Shards](foraging.md#shards-384) | Shards by source, rates, value and lifetime counts | `foraging.shards.enabled` |
| [Critters · Lotum](foraging.md#lotum-frogs) | `foraging.critters.lotum` enables frog marks. `range`, `mark` and `color` (`lotum=55D6A0`) apply. | `foraging.critters.lotum_line` defaults to `clicked`, also `nearest` or `off` |
| [Critters](foraging.md#critters-395) | Nearby critters, next learned spot and catches | `foraging.critters.enabled` |
| [Local species](foraging.md#local-species) | Under `foraging.critters.`, `shellwise`, `coralot` and `blue_jay` start on. Set `color` with e.g. `blue_jay=56B6FF`. | Share range, look, optional alerts and learned spots |
| [Shulker colours](foraging.md#shulker-colours-foragingshulker_colors) | Boolean `foraging.shulker_colors_active` (rule applies here) and `foraging.shulker_colors_available` (renderer support) | `foraging.shulker_colors.enabled` defaults off. Under the same prefix, `hideonleaf` and `hideonsun` each take `off` or any vanilla dye and default to `magenta`. |
| [Honeyhives](foraging.md#honeyhives-589) | Ready hives, nearest, next and all-ready times | `foraging.honeyhive.enabled` with labels, beam, show_unknown, range, remind, remind_elsewhere, queen_alert, refill_minutes, ready_color, waiting_color |
| [Queen Ant](foraging.md#queen-ant-611-foragingqueen_ant) | Spawn alert, direction and visible mob markers | `foraging.queen_ant.enabled` with title, sound, direction, missed_line, outline, label, line, search_seconds, range |
| [Fishing notices](combat-fishing.md#fishing-notices-fishingnotices) | Returned bucket, day and night | `fishing.notices.bucket` (on), `.light` (off, always), `.sound` (off) |
| Banshee scream | Keep or mute while fishing in Backwater Bayou | `fishing.mute.banshee` (mute when Quieter fishing is enabled) |
| [Quiet fishing sounds](combat-fishing.md#quiet-fishing-sounds-fishingmute) | Keep, thin or mute each sound group | `fishing.mute.enabled` (off), `.jade`, `.gifts`, `.dolphin`, `.gap_seconds`, `.zones` |
| [Phantom sounds](foraging.md#phantom-sounds-621-foragingphantoms) | Mute or thin phantom flaps, cries and hits on Galatea and in the Critter Safari | `foraging.phantoms.enabled` with flaps, cries, hits, gap_seconds, galatea, safari |
| [Floor Drops](foraging.md#floor-drops-foragingfloor_drops) | Mark Floor Drops on Galatea, Torrhus Canyon and the Critter Safari, visible blocks only | `foraging.floor_drops.enabled` with range, linger_seconds, min_particles, confirm, places, label, color |
| [Critter Capsules](foraging.md#critter-capsules-foragingcapsule) | Track Safari throws, return spots, timing and catches | `foraging.capsule.enabled` with marker, label, color, skip_sure, result_card, low_capsules, timeout_seconds |
| [Plants](foraging.md#plants-638-foragingplants) | Mark Lushlilac, Sea Lumies and Ruby Veilshroom | `foraging.plants.enabled` with lushlilac, sea_lumies, sea_lumies_min, veilshroom, range, memory_range, labels, beam, card, lushlilac_color, sea_lumies_color, veilshroom_color |
| [Desert Temple](foraging.md#desert-temple-foragingdesert_temple) | Button order and the next button in the Desert Temple, plus statue directions | `foraging.desert_temple.enabled` with floor, progress, statues, range |
| [Forest Temple terracotta](foraging.md#forest-temple-terracotta-foragingterracotta) | Click directions on wrong floor blocks | `foraging.terracotta.enabled` with labels, reverse |
| [Park access quests](foraging.md#park-access-quests-foragingquests) | Quest, NPC, logs and objective | `foraging.quests.enabled` with card, marker, ready_line, count_sacks |
| [Critter Safari](foraging.md#critter-safari-foragingsafari) | Hideyho search, new and Sparkling critters in sight, captures this run | `foraging.safari.enabled` with mark, range, max_marks, sparkling, sound, hideyho, spot_markers, spots_through_walls, search_minutes, hud, checklist, encounters, scrappy_food, trades, ticket |
| [Frozen Treasure](everyday.md#frozen-treasure-820-everydayfrozen_treasure) | Treasures dug in the Glacial Cave with measured amounts, coin value and rare-find notice. Hidden by default | `everyday.frozen_treasure` with `.hud`, `.cave_only`, `.rows`, `.rare_title`, `.rare_items` and `.chat` |
| [Archfiend Dice](everyday.md#archfiend-dice-everydaydice_ledger) | Rolls, sixes, sevens and net coins of both dice. Hidden by default | `everyday.dice_ledger.enabled` |
| [Buying skill levels](prices.md#buying-skill-levels-sbu-skill-alchemy-50) | `/sbu skill alchemy 50`, `/sbu skill carpentry 30`: brews or crafts by coins for each XP, with materials, sales and level coins. No card | `items.skill_buyer.enabled`, `.buy`, `.wisdom` |
| [Minion planner](prices.md#minion-planner-sbu-minions) | `/sbu minions`: every minion by coins a day, payback, skill XP or next slot, with the best tier, fuel and upgrades. No card | `items.minion_planner.enabled`, `.empty`, `.budget`, `.fuel`, `.upgrades`, `.patience_days` |
| [Dyes](dyes.md) | `/sbu dyes`: every dye with its odds for you, what is left on average and its price. No card | `everyday.dyes.enabled` |
| [Your drop chances](drop-chances.md) | Recipe book and collection log with your Magic Find, in kills and time. No card. Publishes `magic_find.total` | `everyday.drop_odds.enabled`, `everyday.drop_odds.magic_find` |
| [Archfiend Helmet](everyday.md#archfiend-helmet-everydayhelmet_ledger) | Drops doubled and deleted, the coins and the biggest items. Hidden by default | `everyday.helmet_ledger` with `.enabled` and `.period` |
| [Hidden Jerries](everyday.md#hidden-jerries-332) | Spawn countdown, Golden alerts and session rate | `everyday.jerry.enabled` |
| [Jerry marker](everyday.md#jerry-marker-everydayjerry_marker) | Your nearest Jerry's direction, distance and hits | `everyday.jerry_marker` with `.enabled`, `.outline`, `.line`, `.label`, `.golden_beam`, `.hud` and `.others` |
| [Great Spook Primal Fears](everyday.md#great-spook-primal-fears-everydaygreat_spook) | Math answer, speaking hint, Fear, cooldown and counts | `everyday.great_spook.enabled` |
| [Spooky Festival chests](everyday.md#spooky-festival-chests-754-everydayspooky) | Chest alerts, festival countdown, candy and final rank | `everyday.spooky.enabled` |
| [Before Derpy](everyday.md#before-derpy-everydayderpy_ready) | A line before taxes may go up 4x | `everyday.derpy_ready` with `.enabled`, `.hours` and `.last_call` |
| [Advent Calendar](everyday.md#advent-calendar-everydayadvent) | Tint days to open and remind once a day | `everyday.advent` with `.enabled`, `.mark` and `.reminder` |
| [Forge under Cole](mining.md#forge-under-cole-miningforge_timing) | When to start long Forge jobs | `mining.forge_timing` with `.enabled`, `.last_hours` and `.wait` |
| [Century Raffle](everyday.md#century-raffle-everydayraffle) | Tint unfinished tasks and unrevealed prizes, with an optional count | `everyday.raffle.enabled` |
| [New Year Cakes](everyday.md#new-year-cakes-everydaycakes) | Track years, mark missing auctions and remind collectors about the Baker | `everyday.cakes.enabled` |
| [Beach ball](everyday.md#beach-ball-everydaybeach_ball) | Bounces, where to stand and Fishy Treats in the Year of the Seal | `everyday.beach_ball` with `.enabled`, `.landing`, `.full_line` |
| [Gifts](everyday.md#gifts-812-everydaygifts) | Automatic gift costs, rewards, net and unique players (card hidden by default), and a tick on players you gifted | `everyday.gifts.enabled`, `.players` |
| [Jerry's Workshop](everyday.md#jerrys-workshop-856-everydaywinter) | Closing warning, Reindrake titles, defense and locked-season countdown | `everyday.winter.enabled`, `everyday.season_locked.enabled` |
| Quick navigation tabs beside menus | [Menu shortcuts and confirmed warps](#quick-navigation) | `everyday.quicknav.enabled`, `.buttons`, `.confirm_warps`, `.hide_current_island`, `.mark_current`, `.inventory`, `.max_buttons`, `.layout` |
| Shortcut wheel | [Bind in Controls and edit with `/sbu radial`](everyday.md#shortcut-wheel-everydayradial) | `everyday.radial.enabled`, `.slices`, `.click_select` |
| Warp screen | [The islands as a picture with their warps](everyday.md#warp-screen-everydaywarp_screen): `/sbu warps` | `everyday.warp_screen.enabled`, `.menu_button` (off), `.favorites` |
| Short commands | [Short commands](#short-commands) | `everyday.warp_alias.enabled`, `.built_in`, `.custom`, `.off`, `.hint`, `.locked` |
| To-do list | [Your own checklist with resets and templates](everyday.md#to-do-list-627-everydaytodos) | `everyday.todos.enabled`, `.tasks`, `.zone`, `.show_done`, `.max_rows`, `.alert`, `.all_done_alert`, `.sound` |
| [Bids](everyday.md#auctions) | Top bids and time left, outbid, sale, own auctions that ran out and leading reminders | `everyday.auctions.outbid`, `.sold` (includes auctions that ran out), `.ending_soon` all on. `.outbid_cooldown` defaults to 30 seconds, `.ending_warn` to 60 seconds |
| [Minibosses](combat-fishing.md#crimson-miniboss-timers-381-combatcrimson_minibosses) | Crimson Isle boss status and learned respawn windows per server | `combat.crimson_minibosses.enabled`, per-boss switches, `alert_scope`, `remind_seconds`, `learn`, `respawn_seconds`, `forget_minutes`, `show_unknown`, `title`, `sound`, `chat` |
| [Matriarch](combat-fishing.md#matriarch-combatmatriarch) | Heavy Pearl piles and route in the Belly, when pearls are ready again | `combat.matriarch.enabled`, `.outline`, `.route`, `.near`, `.done_title`, `.sound`, `.lair_line`, `.ready_line`, `.death_cooldown_minutes`, `.pearl_textures` |
| [Atoms](combat-fishing.md#atoms-combatatoms) | Mystic Marsh outlines, harvest labels and merge guide | `combat.atoms.enabled`, `.tool_only`, `.exe`, `.wai`, `.zee`, `.labels`, `.labels_gives`, `.pair`, `.color_exe`, `.color_wai`, `.color_zee` |
| [Dojo](combat-fishing.md#dojo-combatdojo) | Live rank, test guides and Challenges summary | `combat.dojo.enabled`, `.card`, `.menu_panel`, `.rank_line`, `.sound`, `.force`, `.stamina`, `.mastery`, `.discipline`, `.swiftness`, `.control`, `.tenacity`, `.mastery_arrow_speed`, `.force_life_tenths`, `.mastery_life_tenths`, `.result_seconds` |
| [Enigma Souls](combat-fishing.md#enigma-souls-382) | Rift count, zone progress and nearest missing soul with distance | `world.enigma_souls` with `.hud`, `.hunting_only`, `.markers`, `.max_markers`, `.zone_only`, `.range`, `.beam`, `.show_found`, `.menu_marks`, `.alert`, `.sound`, `.color` and `.import` |
| [Presents in the lobbies](combat-fishing.md#presents-in-the-lobbies-worldlobby_hunt) | December presents left in this lobby and the way to the next | `world.lobby_hunt` with `.markers`, `.max_markers`, `.beam` and `.line` |
| [Guides for new players](guides-menu.md) | The step to do now, how far its place is | `world.guides` with `.way` and `.auto` |
| [Quests and chapters](quests.md) | Next step of a quest or island chapter, how far its place is | `world.quests` with `.way` and `.auto` |
| [Spider's Den relics](combat-fishing.md#spiders-den-relics-worldrelics) | Relic count, nearest missing relic and finds without a place | `world.relics` with `.markers`, `.max_markers`, `.beam`, `.show_found`, `.find_line` and `.sound` |
| [Sack contents](prices.md#sack-contents-394) | Known sack value, fill, full items and a filtered item list, per profile | `items.sack_contents` with `hud`, `rows`, `sort`, `filter`, `price`, `near_full_percent` |
| [Pinned sacks](prices.md#pinned-sack-items-490-itemssack_pins) | Chosen sack counts, changes, rates, goals, low stock and value | `items.sack_pins` with `hud`, `items`, `fill`, `rows`, `detail`, `price`, `window_minutes`, `flash_seconds`, `goal_alert`, `low_alert`, `sound` |
| [Sack watch](prices.md#sack-watch-538-itemssack_watch) | Alerts when chosen sack items are gained, every N, a stored total or a stall | `items.sack_watch` with `items`, `alert`, `sound`, `cooldown_seconds`, `min_gain`, `window_minutes` |
| [Dungeon quality](prices.md#dungeon-item-quality-541-itemsdungeon_quality) | Quality and floor tier on dungeon drops, quality on slots | `items.dungeon_quality` with `tooltip`, `tier`, `slot`, `slot_min` |
| [Dungeon salvage](prices.md#dungeon-salvage-546-itemsdungeon_salvage) | Marks dungeon drops safe to salvage or sell, guards good ones | `items.dungeon_salvage` with `marks`, `tooltip`, `guard`, `safe_value`, `keep_quality`, `keep_starred`, `keep_shiny`, `keep_museum` |
| [Minions](prices.md#minion-helper-481-itemsminion_helper) | Placed minions, available slots and statuses needing attention on your private island | `items.minion_helper` with `hud`, `ok_statuses`, `status_alert`, `sound` |
| [Minion storage XP and production](prices.md#minion-storage-xp-and-production-514-itemsminion_storage) | Storage and stack XP (yours, or base XP before the first collection), actions, items, coins and XP per hour, time until full | `items.minion_storage` with `panel`, `hover`, `xp_rate`, `items_per_action`, `price`, `window_ms`, `full_alert`, `labels`, `label_name`, `label_range` |
| [Minions](prices.md#minion-helper-481-itemsminion_helper) | Placed minions, available slots and statuses needing attention on your private island | `items.minion_helper` with `hud`, `ok_statuses`, `status_alert`, `sound`, `hopper` |
| [Minion storage XP and production](prices.md#minion-storage-xp-and-production-514-itemsminion_storage) | Storage and stack XP (yours, or base XP before the first collection), actions, items, coins and XP per hour, time until full | `items.minion_storage` with `panel`, `hover`, `xp_rate`, `items_per_action`, `price`, `window_ms`, `full_alert` |
| [Inferno minion](prices.md#inferno-minion) | Fuel cost, daily range, profit and a brief collection card | `items.inferno_minion` with `panel`, `expected`, `rare`, `after_collect`, `guard`, `guard_grade` |
| [Starred mobs](dungeons.md#starred-mobs-dungeonsstarred-399) | Nearby stars, last star hint, closest miniboss with health and run kills | `dungeons.starred.enabled`, `.hud`, `.range`, `.last_hint`, `.minibosses` |
| [Quiz](dungeons.md#quiz-dungeonsquiz-404) | Round, question label and answer or uncertainty | `dungeons.quiz.enabled`, `.hud`, `.unknown_line`, `.wrong_options`, `.button`, `.vote_check`, `.hide_chatter`, `.sound` |
| [Griffin pet check](everyday.md#griffin-pet-check-400) | Hub burrow readiness, summoned pet, rarity and minimum | `everyday.griffin_check` with `.hud`, `.hud_always`, `.min_rarity`, `.extra_spades`, `.warn_on_ready`, `.grace`, `.cooldown`, `.title` and `.sound` |
| [Rift Guide](combat-fishing.md#rift-guide-401) | Rift objectives done, chapters left, current zone and next objective | `world.rift_guide` with `.menu_marks`, `.hud`, `.hud_rows`, `.alert`, `.sound` and `.color` |
| [Crux](combat-fishing.md#crux-talisman-and-volts-447) | Per-profile tiers, local kills left and estimated progress | `world.rift_crux` with `.hud`, `.hud_rows`, `.estimate`, `.alert` and `.sound` |
| [Volt](combat-fishing.md#crux-talisman-and-volts-447) | Nearest mood, distance, strike timer and count | `world.rift_volt` with `.hud`, `.names`, `.radius`, `.charge_seconds`, `.textures`, `.strike_sounds`, `.learn`, `.guess`, `.title`, `.sound`, `.ring`, `.outline` and `.countdown` |
| [Shy](combat-fishing.md#shy-look-away-worldrift_shy) | Look-away warning while you face a Shy, time taken and dodged this session | `world.rift_shy` with `.range`, `.facing_only`, `.facing_degrees`, `.title`, `.sound`, `.outline` and `.track_loss` |
| [Blood Effigies](combat-fishing.md#blood-effigies-483) | Six last-seen states and respawn countdowns | `world.rift_effigies` with `.hud`, `.markers`, `.alert`, `.sound`, `.soon_seconds`, `.respawn_minutes`, `.beam`, `.hide_broken`, `.color_standing`, `.color_broken`, `.color_due`, `.color_unknown` and `.forget` |
| [Dance Room](combat-fishing.md#dance-room-548) | Current prompt, beat countdown, next steps | `world.rift_dance.enabled`, `.hud`, `.ahead`, `.countdown`, `.sounds`, `.learn`, `.alert_fail`, `.hide_title`, `.hide_players` |
| [Mirrorverse parkour](combat-fishing.md#mirrorverse-parkour-561) | Next platforms, falls, time, learned routes | `world.mirror_routes.enabled`, `.hud`, `.ahead`, `.line`, `.radius`, `.learn`, `.bundled`, `.own`, `.shortcuts`, `.record`, `.hide_players`, `.color_target`, `.color_ahead` |
| [Kloon terminals](combat-fishing.md#kloon-terminals-worldrift_kloon) | Hacking marks, colour hints, profile count and visor markers | `world.rift_kloon.enabled`, `.solver`, `.color_guide`, `.markers`, `.hud`, `.done_alert` |
| [Agaricus Cap timer](combat-fishing.md#agaricus-cap-timer-worldrift_agaricus) | Mushroom timers and an optional sound on red | `world.rift_agaricus.enabled`, `.ping` |
| [Wooden buttons](combat-fishing.md#wooden-buttons-worldrift_buttons) | Buttons hit and left, the next house and its distance | `world.rift_buttons` with `.markers`, `.beam`, `.hud`, `.alert` |
| [Montezuma's soul](combat-fishing.md#montezumas-soul-worldmontezuma) | Pieces found, the next place, its distance and what it takes | `world.montezuma` with `.markers`, `.beam`, `.alert` |
| [Wilted Berberis](combat-fishing.md#wilted-berberis-worldrift_berberis) | Bush marks, learned routes, session rate and donkey sounds | `world.rift_berberis.enabled`, `.marker`, `.order`, `.order_alert`, `.mute_sounds`, `.hide_particles`, `.hud`, `.tracker` |
| [Timite mining](combat-fishing.md#timite-mining-worldrift_timite) | Time Gun cues, expiry and mining totals | `world.rift_timite.enabled`, `.hud`, `.countdown`, `.target`, `.expiry`, `.warn`, `.range`, `.own_tool`, `.highlite_line`, `.forget` |
| [Punchcard and Craft Room](combat-fishing.md#punchcard-and-craft-room-worldrift_crafting) | Punches, time gained, names left and mirrored hit spots | `world.rift_crafting.enabled`, `.card`, `.left_here`, `.full_line`, `.craft_room`, `.craft_names`, `.craft_health`, `.hide_players` |
| [Splatter hearts](combat-fishing.md#splatter-hearts-worldrift_hearts) | Hearts in Stillgore Château, in clear sight | `world.rift_hearts.enabled` (on), `.range` (24 blocks, 8–32) |
| [Motes orbs](combat-fishing.md#motes-orbs-worldrift_orbs) | Flying orbs in clear sight | `world.rift_orbs.enabled` (on), `.range` (32 blocks, 8–48), `.size` (1 block, 0.5–2), `.label` (on), `.filled` (off), `.hide_particles` (off, marked orbs only) |
| [Motes](combat-fishing.md#rift-motes-474) | Balance, visit earnings and rate, spending, sources, inventory and sell bonus | `world.rift_motes` with `.tooltip`, `.stack_total`, `.menu_panel`, `.menu_rows`, `.hud`, `.summary`, `.learn_bonus` and `.bonus_percent` |
| [Beacon](everyday.md#island-beacon-408) | Island power remaining, boosted stat and empty status | `everyday.beacon` with `hud`, `show_stat`, `warn_hours`, `low_alert`, `empty_alert`, `empty_remind`, `title`, `sound`, `chat` |
| [Weather](everyday.md#weather-478) | Island weather, time left and next forecast with source. Click to cycle islands | `everyday.weather` with `hud`, `types`, `start_alert`, `start_minutes`, `alert_learned`, `started_alert`, `end_alert`, `end_minutes`, `ended_alert`, `title`, `sound`, `chat`, `warp_hint`, `warp_minutes` |
| [Timer A, Timer B, Timer C](everyday.md#timers-497) | Movable stopwatches or countdowns with bests and warnings. Click in chat to start, pause or resume. Double-click to reset | `everyday.timers` with `title`, `sound`, `tenths`, `zero_alert`, `best_alert` and per-slot `a`, `b`, `c` settings for names, modes, lengths, automatic starts and stops, and actions |
| [Nukekubi heads](combat-fishing.md#nukekubi-heads-407-combatvoid_heads) | Live count, estimated damage per second and health share, turn cue, gaze meter, oldest head and last/best clear | `combat.void_heads` with `.hud`, `.warn_count`, `.warn_percent`, `.sound`, `.labels`, `.line`, `.gaze_tenths`, `.aim_tolerance_tenths`, `.color` and `.aim_color` |
| [Shard goals](foraging.md#shard-goals-foragingshard_goals) | The goal that just moved and the closest ones, after a shard came in | `foraging.shard_goals.enabled`, `.panel`, `.rows`, `.stay`, `.reached` |
| [Hunting Box](foraging.md#hunting-box-406) | Whole-box value, surplus value, ready attributes and oldest page age per profile | `foraging.hunting_box.enabled`, `.price_source`, `.keep_extra`, `.keep_names`, `.sell_maxed`, `.include_sent`, `.stale_hours` |
| [Shard fusion](foraging.md#shard-fusion-foragingfusion) | No widget. Under `foraging.` use `fusion_open`, `fusion_output`, `fusion_new`, `fusion_profit`, `fusion_repeats`, `fusion_ready_to_level`, `fusions_session`, `fusions_total`, `fusion_shards_session`, `fusion_profit_session`, `fusion_unpriced_session`, `fusion_reptiles_session`, `fusion_learned`. Triggers are `fusion_read`, `fusion_done`, `fusion_pure_reptile` and `fusion_reset`. | `foraging.fusion.enabled`, `.panel`, `.hover`, `.require_shift`, `.slot_text`, `.known`, `.listed`, `.rows`, `.price_source`, `.log` |
| [Attribute levels](foraging.md#attribute-levels-foragingattributes) | No widget. Under `foraging.` use `attr_found`, `attr_maxed`, `attr_total`, `attr_levels`, `attr_levels_max`, `attr_ready`, `attr_shards_to_max`, `attr_cost_to_max`, `attr_unpriced`, `attr_cheapest`, `attr_cheapest_cost`, `attr_pages_unread`, `attr_read_age_minutes`, `attr_stale`, `attr_open`, `cloak_target`, `cloak_buy`, `cloak_coins`, `cloak_sweep`. Triggers are `attr_read`, `attr_levelled`, `attr_maxed` and `attr_forget`. | `foraging.attributes.enabled`, `.panel`, `.cloak`, `.hover`, `.require_shift`, `.slot_text`, `.bazaar_panel`, `.rows`, `.sort`, `.price_source`, `.use_box`, `.hide_maxed`, `.stale_hours` |
| [Orders](prices.md#bazaar-order-watch-403-itemsbazaar_watch) | Claimable and beaten Bazaar orders, fill progress, locked coins and offer value per profile | `items.bazaar_watch` with `.hud`, `.rows`, `.stale_hours` and `.expire_warn_hours` |
| [Fill](prices.md#bazaar-order-fill-estimate-498-itemsbazaar_fill) | Bazaar fill ranges, price and reading ages and time left per order | `items.bazaar_fill` (hidden by default) with `.rows`, `.fresh_seconds`, `.rate_low_percent`, `.rate_high_percent` and `.depth_max_hours` |
| [Canceled Bazaar orders](prices.md#canceled-bazaar-orders-itemsbazaar_reorder) | Search and restore the amount and unit price on Tab | `items.bazaar_reorder` with `panel`, `button`, `sign_amount`, `sign_price` and `keep_minutes` |
| [Guardian reminder](prices.md#guardian-reminder-itemsguardian_check) | While suggesting a Guardian, `items.guardian_check_pet` names the active pet. `items.guardian_needed` fires once per hinted opening with `pet` | `items.guardian_check` requires `everyday.pet` |
| [Daily NPC sales](prices.md#daily-npc-sales-itemsnpc_limit) | With positive net sales, `items.npc_limit_used`, `items.npc_limit_left` and `items.npc_limit_percent` give coins used, coins left and percent. `items.npc_limit_since` gives HH:MM UTC for partial days. `items.npc_limit_near` carries `used`, `left` and `percent` once per profile per UTC day | `items.npc_limit.warn_percent` defaults to 90, 0 disables the line and trigger |
| [Daily Bazaar limit](prices.md#daily-bazaar-limit-itemsbazaar_limit) | Share used, coins left and reset time. Hold details for buys, sales and excess | `items.bazaar_limit` (hidden by default) with `panel`, `panel_from`, `limit_billions`, `warn_percent` and `sound` |
| [Dark Auction](prices.md#dark-auction-itemsdark_auction) | Current item and prices. Hold details for results and spending | `items.dark_auction` with `enabled`, `hud`, `chat_item`, `usual`, `value`, `win_line`, `sound` and `reset_history` |
| [Stonks Auction](prices.md#stonks-auction-itemsstonks) | Rank prices and profit, timer, bid and position | `items.stonks` with `enabled`, `panel`, `hud` and `result_line` on, `sound` off and `remind_minutes` 5 (0–30, 0 mutes) |
| [Bazaar flips](prices.md#bazaar-flips-itemsbazaar_flip) | Invested coins and session profit. Hold details for the split. The Bazaar panel adds total profit, offers, tax, hourly rate and top items | `items.bazaar_flip` (hidden by default) with `panel`, `rows`, `crafts`, `instant_sales`, `instant_buys`, `stock_days`, `sale_line`, `sound`, `reset_session` and `reset_all` |
| [Bazaar market panel](prices.md#bazaar-market-panel-itemsbazaar_graph) | Instant prices, download age and refresh, local chart, live depth, trade volume, hover details and a Shift line | `items.bazaar_graph` with `enabled`, `panel`, `refresh`, `history`, `own_orders`, `volume` and `tooltip` on, `window` (6h, default 24h, 7d, 30d), `series` (default sell, buy), `depth_rows` (5, 0–10), `fresh_minutes` (15, 1–60) |
| [Builder's Wand preview](prices.md#builders-wand-preview-itemswand_preview) | Boxes where the wand would place blocks, with a count | `items.wand_preview` with `boxes`, `count` and `opacity` |
| [Menu focus](prices.md#menu-focus-itemsmenu_focus) | Dims your items a menu can't take, with the reason | `items.menu_focus` with `auction`, `bazaar`, `trade`, `accessory_bag`, `sack_of_sacks`, `reason` and `strength` |
| [Tidy inventory](prices.md#tidy-inventory-itemsinventory_tidy) | Boolean `items.inventory_tidy_active` (hiding requested) and `items.inventory_tidy_available` (hook working) | `items.inventory_tidy.enabled` defaults off. `items.inventory_tidy.recipe_book` defaults on and hides the vanilla book and button in your SkyBlock inventory. `items.inventory_tidy.crafting_grid` defaults off and hides the 2×2 crafting grid while it is empty. |
| [Most used pets](prices.md#most-used-pets-itemsfrequent_pets) | None | `items.frequent_pets.enabled` (GREY) defaults on, the only one of its kind. `items.frequent_pets.rows` is 5 (1–14). |
| [Turn pages by key](prices.md#turn-pages-by-key-itemspage_keys) | None | `items.page_keys.enabled` (GREY) defaults off. The two keys are in Controls, left and right arrow. |
| [Smooth swap](prices.md#smooth-swap-itemssmooth_swap) | Boolean `items.smooth_swap_available` reports drawing and prediction hooks after use | `items.smooth_swap.enabled` defaults off. `items.smooth_swap.duration` ranges from 60 to 720 ms and defaults to 120 ms. `items.smooth_swap.curve` is `glide`, `soft`, `even` or `spring`. Reduce motion takes priority. |
| [Tooltip scroll](prices.md#tooltip-scroll-itemstooltip_scroll) | Tall tooltips start at the top and move with the wheel and Page Up / Page Down | `items.tooltip_scroll` with `step`, `in_chat` and `reversed` |
| [George](prices.md#george-pet-sale-552-itemsgeorge) | George's pet price against the Auction House | `items.george.enabled`, `.tooltip`, `.panel`, `.rows`, `.min_gain_percent`, `.show_unknown`, `.extras`, `.levelled`, `.taming` |
| [Superpairs memory](prices.md#superpairs-memory-559-itemssuperpairs) | Remembered cards and pair letters in Superpairs | `items.superpairs.enabled`, `.marks`, `.letters`, `.match_hint`, `.dim_collected`, `.panel`, `.hover`, `.advice` |
| [Chronomatron](prices.md#chronomatron-itemschronomatron) | Colour sequence, progress and bonus goal | `items.chronomatron.enabled`, `.panel`, `.mark_next`, `.look_ahead`, `.follow`, `.goal_line` |
| [Ultrasequencer](prices.md#ultrasequencer-itemsultrasequencer) | Number positions, next two slots and bonus goal | `items.ultrasequencer.enabled`, `.numbers`, `.mark_next`, `.look_ahead`, `.follow`, `.panel`, `.goal_line` |
| [Experiment profit and dry streaks](prices.md#experiment-profit-and-dry-streaks-566-itemsexperiment_profit) | Preview rewards, track claims, costs and rare wins | `items.experiment_profit.enabled`, `.panel`, `.hover`, `.claim_summary`, `.addon_summary`, `.rare_alert`, `.price`, `.count_bottles_bought`, `.count_bottles_used`, `.count_serum`, `.bits_as_coins`, `.alert_value` |
| [Museum](prices.md#museum-itemsmuseum) | Long values under `items.museum_` are `donated`, `total`, `xp`, `xp_total`, `special`, `milestone` and known `missing`. Double values are `percent` and positive donated `value`. `cheapest` is text. Unknown values stay absent. | `items.museum.` settings include `tooltip`, `tooltip_special`, `panel`, `panel_rows`, `sort`, `owned_first`, `hide_soulbound` |
| Museum triggers | `items.museum_donated` supplies `id`, `name`, `xp`, `category`. `items.museum_category_complete` supplies `category`. | Require a prior missing or incomplete reading on this island |
| [Island NPCs](prices.md#island-npcs-itemsisland_npcs) | NPCs still to place on a Stranded island, marked and counted | `items.island_npcs.enabled`, `.count` |
| [Coral's fish](prices.md#corals-fish-itemscoral_fish) | Fish Coral still wants, beside her menu, cheapest first | `items.coral_fish.enabled`, `.rows` |
| [Shop upgrades](prices.md#shop-upgrades-itemsshop_upgrades) | Tells you when an account or profile upgrade is done. Card off by default | `items.shop_upgrades` with `.alert` (on), `.panel` (on), `.repeat_hours` 12 (0 tells once) |
| [City Project](prices.md#city-project-itemscity_project) | Missing materials, prices, slot checks and one ready line | `items.city_project.enabled`, `.price`, `.reminder` |
| [Fame rank](prices.md#fame-rank-874-itemsfame) | Next goal, cookie rates and votes on hover, later ranks with Shift | `items.fame.enabled`, `.tooltip`, `.ladder`, `.track_spending`, `.rank_up_line` |
| [Supercraft max](prices.md#supercraft-max-574-itemssupercraft_max) | Maximum crafts, limiting ingredient and cost of missing materials for one more craft | `items.supercraft_max.enabled`, `.tooltip`, `.panel`, `.shift_details`, `.sacks`, `.cost` |
| [Shopping list](prices.md#shopping-list-itemsshopping_list) | What to craft first, what is missing, its cost, unlocks, checked craft amounts, Bazaar prices and Tab amount | `items.shopping_list.items`, `.make`, `.price`, `.depth`, `.rows`, `.menu_panel`, `.menu_multiplier`, `.amounts`, `.bazaar_click`, `.bazaar_panel`, `.sign`, `.done_line`, `.tooltip`, `.cost`, `.lore_minutes`, `.remember`, `.islands` |
| [Anvil helper](prices.md#anvil-helper-610-itemsanvil) | Inventory tints, outcome card, cost and value in the Anvil | `items.anvil.enabled`, `.tint`, `.tooltip`, `.panel`, `.value` |
| [Evolving and stacking progress](prices.md#evolving-items-and-stacking-progress-615-itemsevolving) | Evolving item percent, bar and time left, stacking enchant remaining actions and ETA | `items.evolving.enabled`, `.slot`, `.bar`, `.tooltip`, `.stacking`, `.rate_minutes`, `.ready_alert` |
| [Pet leveling](prices.md#pet-leveling-profit-580-itemspet_leveling) | Leveling profit per pet, Pets menu ranking, maxed line | `items.pet_leveling.enabled`, `.tooltip`, `.panel`, `.picks`, `.rows`, `.maxed_chat`, `.maxed_title`, `.levels`, `.levels_from` |
| [Fann pet training](prices.md#fann-pet-training) | Training card and comparison of viewed types | `items.pet_leveling.fann`, `items.pet_leveling.fann_compare` |
| [NPC shop resale](prices.md#npc-shop-resale-603-itemsnpc_shop) | Net profit per trade and coins per material | `items.npc_shop.enabled`, `.tooltip`, `.slot_text`, `.panel`, `.rows`, `.price_mode`, `.min_profit` |
| [Chocolate Shop](prices.md#chocolate-shop-itemschocolate_shop) | Chocolate balance, production, best return and worth (HUD hidden by default) | `items.chocolate_shop.enabled`, `.panel`, `.rows`, `.slot_text`, `.tooltip`, `.warn_percent`, `.guard`, `.guard_percent`, `.estimate_minutes` |
| [Stray rabbits and Hitman](prices.md#stray-rabbits-and-hitman-itemshoppity_rabbits) | One cue per stray, Hitman slots and chocolate milestones | `items.hoppity_rabbits.enabled`, `stray_alert`, `stray_sound`, `golden_sound`, `highlight`, `slot_text`, `panel`, `hitman_line`, `milestone_line` |
| [Chocolate Factory](prices.md#chocolate-factory-upgrades-itemschocolate_factory) | Upgrade payback, buy and save choices, prestige and capacity | `items.chocolate_factory.enabled`, `panel`, `rows`, `slot_marks`, `tooltip`, `rank_tower`, `tower_hours`, `estimate_minutes`, `notify`, `barn`, `barn_low` |
| [Diana burrow faces](combat-fishing.md#behind-a-dying-mob) | `diana.burrow_covered` (Boolean, true) and `diana.burrow_open_percent` (Long, 0 to 100) for the nearest covered burrow only | `world.diana_burrows.open_faces` (on) marks reachable patches while holding a spade |
| [Diana burrows](combat-fishing.md#diana-burrows-405) | Next burrow, distance, counts by kind and [route](combat-fishing.md#route) with `diana.route_stops`, `diana.route_length`, `diana.route_seconds`, `diana.route_warp`, `diana.route_saving`, `diana.route_saving_seconds`, `diana.fly_speed` and `diana.travel_trips` | `world.diana_burrows` with `.route`, `.route_cost`, `.learn_travel`, `.route_age`, `.route_age_free`, `.route_age_double`, `.route_warps`, `.hud`, `.max_markers`, `.line`, `.beams`, `.beam_distance`, `.alert` and `.sound` |
| [Spade music](combat-fishing.md#spade-music-worlddiana_spade_sound) | `diana.spade_music_available` (Boolean, hook works), `diana.spade_music_active` (Boolean, working rule), `diana.spade_music_muted` (Long, stopped plays since game start, absent at zero). No trigger. | `world.diana_spade_sound.enabled` on, `world.diana_spade_sound.discs` off |
| [Diana chains](combat-fishing.md#chains) | `diana.chains_active` (Long above zero), `diana.chain_next_step`, `diana.chain_next_length` (Long) and `diana.chain_next_end` (Boolean) only for a known first stop | `world.diana_burrows.chain_step`, `.chain_end`, `.color_chain_end` |
| [Diana arrow guess](combat-fishing.md#arrow-guess) | `diana.guess_source` (String, `arrow`, `spade` or `both` while shown), `diana.guess_candidates` (Long, only above one) | `world.diana_burrows.arrow`, `.guess` and `.guess_color` |
| [Diana spade guess](combat-fishing.md#spade-guess) | `diana.guess_distance` (whole blocks), `diana.guess_exact` (boolean), `diana.guess_radius` (whole blocks, zero for exact), absent without a guess | `world.diana_burrows.guess` and `.guess_color` |
| [SkyBlock XP](everyday.md#skyblock-xp-415) | Level progress, session XP, top two sources, XP/hour, time to level and next unlock | `everyday.skyblock_xp` with `.hud`, `.next_unlock`, `.chat`, `.group_seconds`, `.min_xp`, `.hover`, `.level_title` and `.sound` |
| [SkyBlock Level](everyday.md#skyblock-level-bar-492) | Level and progress beside or inside vanilla XP, with XP remaining, next unlock and saved status in details | `everyday.skyblock_level_bar` with `.hud`, `.in_xp_bar`, `.saved`, `.menu`, `.next_unlock` and `.hide_rift_dungeons` |
| [Extra stats](everyday.md#extra-stats-637-everydayextra_stats) | Speed, air seconds, Vitality and estimated absorption beside the hotbar | `everyday.extra_stats` with `.speed`, `.speed_always`, `.oxygen`, `.vitality`, `.absorption`, `.speed_cap`, `.air_alert`, `.air_alert_seconds`, `.air_sound`, `.vitality_alert_percent` |
| [Diana rare mobs](combat-fishing.md#diana-rare-mobs-417) | Nearest rare creature, ownership, health, distance, estimated melee share, outcome and session totals | `world.diana_rare` with `.hud`, `.others`, `.range`, `.outline`, `.labels`, `.alert_own`, `.alert_other`, `.alert_end`, `.lootshare`, `.lootshare_alert`, `.lootshare_percent`, `.lootshare_party` and `.lootshare_report` |
| [Diana creature counts](combat-fishing.md#diana-creature-counts-429) | Creatures by species, shares, session rate and eligible rare streaks | `world.diana_mobs` with `.hud`, `.hud_always`, `.scope`, `.rows`, `.percent`, `.since_time`, `.warn_factor` and `.gate_by_griffin` |
| [Rare mob timer](combat-fishing.md#diana-fight-timers-653) | Fight time against best, average and kill count | `world.diana_times` with `.hud`, `.line`, `.record_alert`, `.others`, `.scope` |
| [Diana Magic Find](combat-fishing.md#diana-magic-find) | Last, best, average, trend and drop counts by reward | `world.diana_magic_find` with `.hud`, `.scope`, `.rows`, `.show_missing`, `.record_line` and `.sound` |
| [Crown of Avarice](combat-fishing.md#crown-of-avarice-worlddiana_crown) | Coins your Crown of Avarice consumed this session, this term and on the profile, with time to the next digit and to 1B | `world.diana_crown` with `.hud`, `.maxed_line`, `.sound` |
| [Diana odds](combat-fishing.md#diana-odds-worlddiana_rates) | Creature, dry-streak, kill and loot-share chances while hunting | `world.diana_rates` with `.hud`, `.tracking`, `.burrow_tracking`, `.magic_find`, `.griffin`, `.streak` |
| [Diana loot](combat-fishing.md#diana-loot-worlddiana_loot) | Drops and profit per burrow and active hour after the first dig | `world.diana_loot` with `.hud`, `.scope`, `.rows`, `.loot_share`, `.burrow_coins`, `.scavenger`, `.crown_coins_profit`, `.pause_after`, `.extra_items`, `.drop_line`, `.line_min`, `.goal` |
| [Shiny Pigs](combat-fishing.md#shiny-pigs-worldshiny_pigs) | Your pigs in the Year of the Pig: time, way to the orb, profit | `world.shiny_pigs` with `.line`, `.side`, `.warn_at`, `.pet_line`, `.stats` (off), `.pigs_before` |
| [Diana history](combat-fishing.md#diana-history-worlddiana_history) | `/sbu diana` compares saved terms on any island | `world.diana_history` with `.metric`, `.prices`, `.events`, `.seconds`, `.min_minutes` |
| [Diana lobby](combat-fishing.md#diana-lobby) | Players, party members present and recent strangers | `world.diana_lobby` with `.hud` (off), `.strangers`, `.window_seconds`, `.cooldown_seconds`, `.title`, `.sound`, `.names`, `.always` |
| [Diana mob info](combat-fishing.md#diana-mob-info-440) | Nearest rare or common fight, health or hit progress, phase and warnings | `world.diana_info` with `.hud`, `.labels`, `.range`, `.phases`, `.shuriken`, `.low_percent`, `.low_health` and `.freeze` |
| [Diana sharing](combat-fishing.md#diana-sharing-542) | Your rare mob to share, received shares with sender, distance and time left | `world.diana_share` with `.hud`, `.share`, `.token`, `.receive`, `.title`, `.seconds` |
| [Sphinx](combat-fishing.md#diana-sphinx-questions-779-worlddiana_sphinx) | Topic and answer while a Sphinx question is open | `world.diana_sphinx` with `.mark`, `.hud`, `.unknown_line`, `.line`, `.sound` |
| [Sharing coordinates](combat-fishing.md#sharing-coordinates-556) | Send your block or a saved waypoint to chat yourself; keep shares you receive | `world.coord_share.enabled`, `.here_token`, `.waypoint_token`, `.area_note`, `.card`, `.rows`, `.keep`, `.refused_line` |
| [Fight](combat-fishing.md#fight-timer-and-records-416-combatslayer_best) | Live Slayer fight time, pace against your best, last result and per-tier records | `combat.slayer_best` with `.hud`, `.pace`, `.popup`, `.menu`, `.announce`, `.announce_first` and `.sound` |
| [Confirmation prompts](everyday.md#confirmation-prompts-422) | No card: the answers stand in the NPC box, each with a number key. | `everyday.chat_confirm` with `.hud`, `.numbers`, `.sound`, `.window_seconds`, `.remind_seconds`, `.yes_no`, `.options`, `.calls`, `.requeue` and `.ignore` |
| [Water Board](dungeons.md#water-board-dungeonswater_board) | `dungeon.water_board_` values `state`, `next`, `next_in`, `steps_left`, `finish`, `gates` | `dungeons.water_board.enabled`, `.marks`, `.path`, `.preview`, `.hud`, `.color_next`, `.color_later` |
| [Ice Fill](dungeons.md#ice-fill-dungeonsice_fill-issue) | Board, cells left, route status and unread obstacles | `dungeons.ice_fill.enabled`, `.hud`, `.route`, `.ahead`, `.full_route`, `.turn_marks`, `.color_route`, `.color_next` |
| [Simon Says](dungeons.md#simon-says-dungeonssimon_says-446) | Stage, sequence, next press, repair and uncertainty | `dungeons.simon_says.enabled`, `.hud`, `.marks`, `.ahead`, `.numbers`, `.fill`, `.alert_wrong`, `.sound`, `.color_next`, `.color_later` |
| [Dungeonbreaker](dungeons.md#dungeonbreaker-dungeonsbreaker) | Charges and refill estimate | `dungeons.breaker.enabled`, `.card`, `.slot`, `.slot_everywhere`, `.show_full`, `.empty_line`, `.hide_lines` |
| [Blessings](dungeons.md#blessings-dungeonsblessings) | Team levels, recent gains and finder | `dungeons.blessings.enabled`, `.hud`, `.finder`, `.flash_seconds`, `.show_life`, `.show_stone`, `.show_wisdom`, `.alert_time` |
| [Room marks](#room-marks) | Your marks, the secrets of the current room and the way to the next | `dungeons.room_marks` |
| [Dungeon rooms](#dungeon-rooms) | Entered room names and optional line | `dungeons.rooms.enabled` and `.map_names` on, `.hud` off |
| [Dungeon map](#dungeon-map-954) | Magical Map grid and legend | `dungeons.map.enabled`, `.hud`, `.cell` (6–16, default 10), `.team`, `.legend` (off), `.players`, `.heads`, `.leap_names`, `.secrets`, `.own_arrow`, `.checkmarks`, `.unopened`, `.puzzle_names`, `.hide_in_boss` (switches default on), `.color_<kind>` for eight kinds of room |
| [Room done](#dungeon-map-954) | Personal map checks | `dungeons.map.room_done` (`off`, `cleared`, `both`, default `secrets`), `.room_done_line` (on), `.room_done_sound` (SoundChoice, default `none`, invalid entries are silent) |
| [Dungeon copilot](dungeons.md#dungeon-copilot-dungeonscopilot) | One next action | `dungeons.copilot.enabled`, `.style`, `.hud`, `.alert`, `.ready_up`, `.keys_and_doors`, `.puzzles`, `.blood_everyone`, `.score_check`, `.target_score`, `.boss`, `.chests`, `.distances` |
| [Speedrun roles](dungeons.md#speedrun-roles-dungeonsroles) | Your job and the way to it | `dungeons.roles.enabled`, `.role`, `.line`, `.map_mark`, `.boss_jobs` |
| [Boss phases](dungeons.md#boss-phases-dungeonsboss_guide) | What to do in a boss phase | `dungeons.boss_guide.enabled`, `.phases`, `.countdown`, `.class_jobs`, `.ultimate` |
| [Finished runs](dungeons.md#croesus-dungeonscroesus-216) | `dungeon.croesus_finished` counts exhausted Catacombs runs on the current Croesus page and clears on close | `dungeons.croesus.finished` defaults to `dim`, or choose `keep` |
| [Architect's First Draft](dungeons.md#puzzle-status-dungeonspuzzle_status) | `dungeon.drafts_owned` gives the known count at the preferred location (inventory first, then sacks). `dungeons.draft_available` carries `puzzle`, `player`, `where` (`inventory` or `sacks`) | `dungeons.puzzle_status.draft` defaults on |
| [Puzzles](dungeons.md#puzzle-status-dungeonspuzzle_status) | Puzzle states and who solved them | `dungeons.puzzle_status.enabled`, `.hud`, `.who`, `.hide_done`, `.before_run` |
| [Rare rooms](dungeons.md#rare-rooms-dungeonsrare_room) | Early hint for a possible Trinity room, and the rare room once you enter it | `dungeons.rare_room.enabled`, `.alert`, `.rooms`, `.share` |
| [Arrow Align](dungeons.md#arrow-align-dungeonsarrow_align-545) | Clicks per frame, clicks left | `dungeons.arrow_align.enabled`, `.hud`, `.marks`, `.show_done`, `.learn`, `.color_next`, `.color_unsure` |
| [Boulder](dungeons.md#boulder-dungeonsboulder-512) | Next press, presses left, open path | `dungeons.boulder.enabled`, `.hud`, `.marks`, `.ahead`, `.path`, `.color_next`, `.color_later` |
| [Creeper Beams](dungeons.md#creeper-beams-dungeonscreeper-539) | Beam pairs, next beam, beams done | `dungeons.creeper.enabled`, `.hud`, `.marks`, `.show_done`, `.color_next`, `.color_later` |
| [Ice Path](dungeons.md#ice-path-dungeonssilverfish-540) | Next push, where to hit, pushes left | `dungeons.silverfish.enabled`, `.hud`, `.marks`, `.full_path`, `.hit_marks`, `.color_next`, `.color_later` |
| [Teleport Maze](dungeons.md#teleport-maze-dungeonsteleport_maze-550) | Correct pad, used pads, pads left | `dungeons.teleport_maze.enabled`, `.hud`, `.marks`, `.show_used`, `.look_hint`, `.show_centre`, `.color_good`, `.color_used` |
| [Livid](dungeons.md#livid-dungeonslivid-473) | Ceiling colour, time until he can be hit, distance, match state, wrong kills and Master changes | `dungeons.livid.enabled`, `.hud`, `.outline`, `.label`, `.mark_tag`, `.hide_wrong`, `.hit_timer`, `.hide_wrong_tags`, `.alert`, `.sound`, `.hold_seconds`, `.color` |
| [Guardians](dungeons.md#guardians-dungeonsguardians-770) | Total and call above H/R/L/C, then Professor health. Details show spread, revives and sidebar source or individual health. | `dungeons.guardians.enabled`, `.hud`, `.numbers`, `.labels`, `.professor`, `.alert_ready`, `.alert_ahead`, `.sound`, `.ready_percent`, `.ahead_gap`, `.window_seconds`, `.window_seconds_master` |
| [Class milestones](dungeons.md#class-milestones-dungeonsclass_milestone-782) | Step on the score card or a separate card with the next known target. Details show the last amount and team share. | `dungeons.class_milestone.enabled`, `.hud`, `.boss_warn`, `.sound`, `.summary_line`, `.show_after` |
| [Save animation](dungeons.md#save-animation-dungeonssave_animation) | Local totem effect anywhere on SkyBlock. Boolean `dungeon.save_animation_available` reports hook health. Trigger `dungeon.save_animation` supplies `saver` (`bonzo`, `spirit`, `phoenix` or `remnant`) | `dungeons.save_animation.enabled` off by default. `.bonzo`, `.spirit`, `.phoenix`, `.remnant`, `.item`, `.particles` on. `.sound` defaults to `game:minecraft:item.totem.use 50%` and accepts a custom file or `none` |
| [Invincibility](dungeons.md#invincibility-dungeonsinvincibility-488) | Save window, mask and Phoenix cooldowns, inferred worn mask and swap hint | `dungeons.invincibility.enabled`, `.hud`, `.title`, `.sound`, `.ready_alert`, `.swap_hint`, `.item_bar`, `.item_text`, `.tooltip`, `.bonzo_cooldown`, `.spirit_cooldown`, `.phoenix_cooldown`, `.bonzo_invincible`, `.spirit_invincible`, `.phoenix_invincible`, `.mage_reduction`, `.learn`, `.phoenix` |
| [Tick timers](dungeons.md#tick-timers-dungeonstick_timers-issue) | F7 and M7 Storm pads, lightning and purple pillar, Goldor ticks, start countdowns and phase and run lag | `dungeons.tick_timers.enabled`, `.hud`, `.storm`, `.lightning`, `.pillar`, `.pillar_alert`, `.crushes`, `.goldor`, `.necron`, `.unit`, `.start_alert`, `.title`, `.sound`, `.cycle_sound`, `.goldor_warn_sound`, `.warn_ticks`, `.storm_cycle_ticks`, `.lightning_ticks`, `.pillar_ticks`, `.goldor_start_ticks`, `.goldor_cycle_ticks`, `.necron_start_ticks` |
| [Spring Boots](dungeons.md#spring-boots-dungeonsspring_boots) | Charge steps and your measured jump height while charging. Ready call during Maxor | `dungeons.spring_boots.enabled`, `.hud`, `.alert_where`, `.ready_steps`, `.ready_height`, `.title`, `.sound`, `.gap_ms`, `.forget` |
| [Kuudra splits](dungeons.md#kuudra-splits-dungeonskuudra_splits) | Phase and run times against your bests per tier, pace, server ticks and lag | `dungeons.kuudra_splits` with `enabled`, `hud`, `lines`, `summary`, `ticks`, `best_sound`, `result_seconds` |
| [Kuudra history](dungeons.md#kuudra-history-dungeonskuudra_records) | Runs, times, trend, unfinished attempts and paid chest offers per tier | `dungeons.kuudra_records` with `enabled`, `hud`, `on_isle`, `result_seconds`, `chest` |
| [Terminal sounds](dungeons.md#terminal-sounds-dungeonsterm_sounds) | Live and practice feedback. Try `game:block.note_block.chime 80% 1.6`, `file:finish.ogg` or `none` for either cue. | `dungeons.term_sounds.enabled` off, `.click` ping, `.done` level_up, `.volume` 0–100% (100), `.keep_server` off |
| [Wasted clicks](dungeons.md#wasted-clicks-dungeonswasted_clicks-1685) | A slot flashes red when your click did nothing. | `dungeons.wasted_clicks.enabled` on |
| [Terminal times](dungeons.md#terminal-times-dungeonsterm_times) | F7/M7 personal times, median and section bests | `dungeons.term_times.enabled`, `.hud`, `.line`, `.sections`, `.ticks`, `.best_sound` |
| [Terminal practice](dungeons.md#terminal-practice-dungeonsterm_practice) | `/sbu practice` opens six local boards or a four-board section | `dungeons.term_practice.enabled`, `.ping`, `.jitter`, `.melody_speed`, `.best_line` |
| [Goldor tasks](dungeons.md#goldor-tasks-dungeonsterminal_hud-758) | Section, counter, device, gate, nearest open task and player tally | `dungeons.terminal_hud.enabled`, `.hud`, `.compact`, `.tally`, `.nearest`, `.marks`, `.mark_terminals`, `.mark_levers`, `.mark_devices`, `.max_marks`, `.alert_last`, `.sound` |
| [Target Practice and Lights On](dungeons.md#devices-dungeonsdevices-870) | Live target, hits and off levers at the device | `dungeons.devices.enabled`, `.hud`, `.targets`, `.lights`, `.marks_hit`, `.color_target`, `.color_hit`, `.color_lever` |
| [King relics](dungeons.md#king-relics-dungeonsrelics) | Marks the cauldron for the relic you carry in M7 and times its placement | `dungeons.relics.enabled`, `.spots`, `.spawn_ticks`, `.beam`, `.outline`, `.timer`, `.guide_line`, `.line`, `.best_sound` |
| [M7 dragons](dungeons.md#m7-dragons-dungeonsm7_dragons) | Shows spawn times, your split target, health and fifth-dragon warnings | `dungeons.m7_dragons.enabled`, `.hud`, `.boxes`, `.timers`, `.health_labels`, `.guide_line`, `.title`, `.danger`, `.sound`, `.kill_line`, `.unit`, `.order`, `.together`, `.side`, `.healer_side`, `.split_ticks`, `.split_power`, `.split_power_purple`, `.missed_line`, `.spray`, `.hide_tint` |
| [Totem of Corruption](combat-fishing.md#totem-of-corruption-fishingtotem-424) | Remaining time and meter, owner, distance, range, catches and nearby count | `fishing.totem` with `.hide_particles`, `.hud`, `.own_only`, `.range`, `.ring`, `.label`, `.ring_color`, `.warn_seconds`, `.warn_sound` and `.range_warning` |
| [Maddox](combat-fishing.md#slayer-rewards-and-maddox-430-combatslayer_rewards) | Unclaimed Slayer levels by line, seconds without a quest and phone cooldown | `combat.slayer_rewards` with `.hud`, `.menu_marks`, `.color`, `.claim_reminder`, `.quest_reminder`, `.on_kill`, `.on_fail`, `.delay_seconds` and `.sound` |
| [Wrong quest](combat-fishing.md#wrong-quest-warnings-570-combatslayer_wrong) | Wrong area, wrong target, kills not counting and no-quest warnings, Maddox menu marks | `combat.slayer_wrong` with `.title`, `.sound`, `.chat`, `.arrival`, `.row`, `.wrong_target`, `.uncounted`, `.no_quest`, `.menu_marks`, `.kills`, `.uncounted_kills`, `.cooldown_seconds`, `.grace_seconds`, `.learned` |
| [Blood](dungeons.md#blood-room-dungeonsblood-438) | Watcher phase, summons, move delay, lag, kill countdown, mobs left and typical clear time | `dungeons.blood` with `.hud`, `.marks`, `.announce`, `.alert_kill`, `.sound`, `.lead_ms`, `.radius`, `.color_stop`, `.learn` and `.reset_floor` |
| [Vanquisher](combat-fishing.md#vanquisher-439-combatvanquisher) | Owner, health, range, recent share, estimated kills and session spawns | `combat.vanquisher.hud`, `.kills_since` |
| [Trevor hunts](combat-fishing.md#trevor-hunts-combattrevor) | Hunt card, zone pointer, Theodolite estimate, animal outline and pelts | `combat.trevor.enabled`, `.hud`, `.outline`, `.zone`, `.rings`, `.spot`, `.seen_line`, `.ready_line`, `.cooldown`, `.learn`, `.bundled`, `.forget`, `.color` |
| [Barn clues](combat-fishing.md#treasure-hunter-and-hungry-hiker-worldbarn_clues) | Treasure location and Hiker food with inventory check | `world.barn_clues.enabled`, `.card`, `.treasure`, `.marker`, `.arrive_line`, `.hiker` |
| [Rescue missions](combat-fishing.md#rescue-missions-combatrescue) | Agent beam, ready-made or learned hostage route, tier, stop and capture count | `combat.rescue.enabled`, `.hud`, `.agent`, `.route`, `.ahead`, `.radius`, `.learn`, `.bundled`, `.layout`, `.record`, `.forget`, `.color` |
| [Crimson errands](combat-fishing.md#pablo-sirih-and-avorius-776-combatcrimson_npcs) | Newest requested item, readiness, sack count or buy price, other requests in details |
| [Superior Dragon](combat-fishing.md#superior-dragon-558-combatsuperior_dragon) | Superior Dragon alert and dragon history | `combat.superior_dragon.enabled`, `.title`, `.sound`, `.chat`, `.title_seconds`, `.late_join`, `.every_kind` |
| [Draconic Altar](combat-fishing.md#draconic-altar-combatsacrifice) | Last result, session and all-time gear and bonus totals | `combat.sacrifice.enabled`, `.card`, `.show_net` |
| [Dragon profit](combat-fishing.md#dragon-profit-combatdragon_profit) | Damage, weight, eye costs and measured loot | `combat.dragon_profit.enabled`, `.card`, `.chat`, `.eye_cost`, `.count_no_eyes`, `.essence`, `.loot_seconds` |
| [End Stone Protector](combat-fishing.md#end-stone-protector-562-combatend_protector) | End Stone Protector stage, location and contribution | `combat.end_protector.enabled`, `.rise_alert`, `.waypoint`, `.result`, `.location` |
| [Ender Nodes](combat-fishing.md#ender-nodes-786-combatender_nodes) | Visible node outlines and profile loot | `combat.ender_nodes.enabled`, `.outline`, `.filled`, `.color`, `.range`, `.hold`, `.tracker`, `.hud` |
| [Broodmother](combat-fishing.md#broodmother-567-combatbroodmother) | Broodmother measured spawn window, lobby memory and history | `combat.broodmother.enabled`, `.arrival`, `.slain_line`, `.nest_quiet`, `.learn`, `.forget_minutes`, `.mob` |
| [Arachne](combat-fishing.md#arachne-639-combatarachne) | Altar timer, fight, Keepers and venom | `combat.arachne.enabled`, `.hud`, `.altar_label`, `.particle_refine`, `.dust_threshold`, `.learn`, `.recap`, `.phase_alert`, `.venom_alert`, `.compact_venom`, `.quiet_outside`, `.keepers`, `.outline_arachne`, `.outline_brood`, `.hide_brood_tags` (off, keeps nearest health), `.outline_keepers`, `.arachne_color`, `.brood_color`, `.keeper_color`, `.range`, `.tracer` |
| [Lootshare range](combat-fishing.md#lootshare-range-465-fishinglootshare) | Target distance, blocks to spare or over, health percent, nearby count, session shares, misses and farthest share beyond range | `fishing.lootshare.hud`, `.radius`, `.min_rarity`, `.helper`, `.ring`, `.rings`, `.edge_label` and `/sbu tracker reset fishing_lootshare` |
| [Fishing areas](combat-fishing.md#fishing-areas-475-fishingareas) | Area rares, averages, drop rates, catches/h and coins/h | `fishing.areas.hud`, `.show`, `.hotspot_minutes`, `.drops`, `.coins`, `.warn_factor`, `.dry_alert` and `/sbu tracker reset fishing_area_<key>` for the session only |
| [Fishing hotspots](combat-fishing.md#fishing-hotspots-fishinghotspots) | Bonus labels, measured rings, bobber position and radar estimates | `fishing.hotspots.enabled`, `.hide_particles`, `.markers`, `.ring`, `.card`, `.radar`, `.learn`, `.gone_line`, `.spawn_line`, `.wanted` |
| [Fishing wormholes](combat-fishing.md#fishing-wormholes-fishingwormholes) | Measured edge, bobber position, personal closure and local sightings | `fishing.wormholes.enabled`, `.hide_particles`, `.fill`, `.ring`, `.label`, `.card`, `.closed_line`, `.learn`, `.seen_spots` |
| [Treasure fishing](combat-fishing.md#treasure-fishing-557-fishingtreasure) | Treasure by grade, streaks, dry spells, Treasure Dye and value | `fishing.treasure.hud`, `.show`, `.alert_outstanding`, `.alert_dye`, `.streak_alert`, `.dry_alert`, `.value` |
| [Ready to fish](combat-fishing.md#ready-to-fish-568-fishingready_check) | Ready to fish check: Bait Sack, bait, armor, rod, gear that stops trophies, Fishing Speed over the cap | `fishing.ready_check.enabled`, `.bait_sack`, `.bait`, `.armor`, `.armor_pieces`, `.armor_extra`, `.rod_liquid`, `.trophy`, `.wasted_speed`, `.wrong_tool`, `.tool_tenths`, `.idle_minutes`, `.chat`, `.sound` |
| [Moby-Duck and Salts](combat-fishing.md#moby-duck-and-salts-573-fishingmoby_duck) | Moby-Duck evolution in the slot, bar and tooltip, plus an evolved alert | `fishing.moby_duck.enabled`, `.slot`, `.bar`, `.tooltip`, `.evolved_alert` |
| [Charge bottles](combat-fishing.md#charge-bottles-600-fishingcharge_bottle) | Thunder, Storm and Hurricane charge, full alert and fishing reminder | `fishing.charge_bottle.enabled`, `.slot`, `.bar`, `.tooltip`, `.full_alert`, `.reminder`, `.reminder_minutes` |
| [Rod parts](combat-fishing.md#rod-parts-612-fishingrod_parts) | Rod labels, compact part lore and Expertise kills | `fishing.rod_parts.enabled`, `.slot`, `.compact`, `.expertise` |
| [Junk books](combat-fishing.md#junk-books-616-fishingjunk_books) | Mark listed or cheap books and explain the price | `fishing.junk_books.enabled`, `.while_fishing` (off), `.names`, `.keep`, `.max_value`, `.menus`, `.inventory`, `.hotbar`, `.level`, `.tooltip` |
| [Thunder Sparks](combat-fishing.md#thunder-sparks-633-fishingthunder_sparks) | Highlight sparks and estimate pickups on Crimson Isle | `fishing.thunder_sparks.enabled`, `.color`, `.labels`, `.label_range`, `.pickup_range`, `.alert`, `.sound`, `.textures` |
| [Short catch lines with Double Hook merged](combat-fishing.md#short-catch-lines-578-fishingcompact_catch) | Rarity colours, optional rare sentences and originals on hover | `fishing.compact_catch.enabled`, `.double_hook`, `.shorten`, `.keep_rare`, `.hover` |
| [Fishing records](combat-fishing.md#fishing-records-581-fishingrecords) | Double Hook, treasure, Great+ and Outstanding streaks, sharks per Fishing Festival | `fishing.records.enabled`, `.hud`, `.alert`, `.sound`, `.chat`, `.min_alert`, `.festival_summary` |
| [Share key](everyday.md#share-key-everydayshare) | The line your Share key sends, its channel and the key | `everyday.share.enabled`, and per feature `combat.vanquisher.share_channel`, `world.diana_share.channel`, `world.diana_times.share`, `world.diana_times.share_channel`, `world.diana_rare.lootshare_report`, `fishing.share_key.channel`, `world.coord_share.key`, `world.coord_share.key_what`, `world.coord_share.key_channel`, `world.coord_share.key_at_once` |
| [Fishing shares](combat-fishing.md#sharing-catches-and-spots-630-fishingshare_key) | One press shares a fresh catch, or review a catch or waypoint draft | `fishing.share_key.enabled`, `.catch_token`, `.spot_token`, `.catch_template`, `.spot_template`, `.channel`, `.min_catch`, `.catch_minutes`, `.gap_seconds` |
| [Creature routes](combat-fishing.md#creature-routes-fishingcreature_routes) | Nessie's entrance, ready line and party offer, Puddle Jumper loot warning | `fishing.creature_routes.enabled`, `.nessie`, `.nessie_marker`, `.nessie_ready`, `.puddle`, `.puddle_seconds` (40, 30–50), `.sound`, `.share` |
| [Barn fishing timer](combat-fishing.md#barn-fishing-timer-480-fishingbarn_timer) | Pile age, own cap meter, nearby total, despawn estimate and clear history | `fishing.barn_timer.show`, `.show_from`, `.alert_seconds`, `.own_cap`, `.total_cap`, `.learn_cap`, `.forget_minutes` and `.despawn_warn_seconds` |
| [Golden Fish timer](combat-fishing.md#golden-fish-timer-fishinggolden_fish-517) | Lava clock, spawn window, recast deadline, hooks, reel cue, despawn and wait history | `fishing.golden_fish.hud`, `.earliest_minutes`, `.latest_minutes`, `.gold_bait_level`, `.bait_step_seconds`, `.recast_limit_seconds`, `.recast_warn_seconds`, `.despawn_seconds`, `.despawn_warn_seconds`, `.spawn_alert`, `.weak_alert`, `.window_alert`, `.title`, `.sound`, `.stranded` and `.keep_on_server` |
| [Volcano](combat-fishing.md#volcano-fishingvolcano) | Crimson Isle status, age, previous status and estimated Gusher window | `fishing.volcano.hud`, `.show`, `.change_alert`, `.gusher`, `.gusher_alert`, `.sound` |
| [Trophy Fish spots](combat-fishing.md#trophy-fish-spots-fishingtrophy_spots) | While lava fishing with a spot, `fishing.sulphur_in_range` and `fishing.sulphur_distance` give feet status and gap (one decimal, zero inside). `fishing.geyser_distance` gives whole blocks to the nearest disc and `fishing.geyser_in` requires your bobber. `fishing.sulphur_entered` and `fishing.geyser_entered` carry `distance` from player to spot, at most once each per ten seconds after a quiet first reading. | `fishing.trophy_spots.enabled`, `.sulphur`, `.sulphur_box`, `.geyser`, `.labels` (all on) |
| [Warp suggestions](combat-fishing.md#warp-suggestions-worldwarp_suggest-464) | Suggested warp, blocks saved, target and distance | `world.warp_suggest` with `.hud`, `.hud_learning`, `.target`, `.use_markers`, `.on_foot`, `.min_saving`, `.warp_cost` and `.chat_hint` |
| [Ordered route](combat-fishing.md#ordered-routes-worldordered_route-513) | Next stop, distance, lap, best time, pace and skipped stops | `world.ordered_route` with `.hud`, `.route`, `.start`, `.jump`, `.reverse`, `.loop` and `.radius` |
| [Races and Deep Caverns](combat-fishing.md#races-and-the-deep-caverns-descent-worldraces) | Dungeon Hub and Gunther timers, best splits, recorded routes and the way down the Deep Caverns | `world.races` with `.hide_players` (Gunther only, on), `.enabled`, `.hud`, `.guide`, `.ahead`, `.radius`, `.finish_radius`, `.spacing`, `.learn`, `.record`, `.result_line`, `.descent`, `.color_target`, `.color_ahead` |
| [Walked paths](combat-fishing.md#walked-paths-worldwalked_paths) | Guide lines, the commission route and gem veins follow ground you have walked, else ready-made paths. `/sbu paths` tells how much is known here, `/sbu paths clear` deletes this island's | `world.walked_paths.enabled` (one switch for all), `.mapped` (ready-made paths) |
| [Block outline](combat-fishing.md#block-outline-worldblock_outline) | Style the selected block on SkyBlock, off by default | `world.block_outline` with `.color`, `.fill_color`, `.strength`, `.fill_strength`, `.width`, `.smooth`, `.when`, `.ids` and `.not_ids` |
| [Waypoint look](combat-fishing.md#waypoint-look-worldwaypoint_style) | Opacity, fade, distance, beam, box and labels for waypoints, per category | `world.waypoint_style` with `.opacity`, `.fade_near`, `.fade_far`, `.max_distance`, `.beam`, `.beam_height`, `.beam_hide_near`, `.box`, `.labels`, `.distance_text`, `.label_size`, `.label_far`, `.label_hide_near`, `.label_opacity`, `.label_shadow`, `.line_width`, `.through_walls` and one override per category (`.personal`, `.route`, `.race`, `.diana`, `.shared`, `.helpers`) |
| [Breakpoints](mining.md#tick-breakpoints-miningbreakpoints-467) | Target ticks, seconds, speed gap, bonuses and BP warning | `mining.breakpoints` with `.hud`, `.tool_only`, `.speed_override`, `.professional`, `.lapidary`, `.strong_arm`, `.ping_ticks` and `.alert_breakpoint` |
| [Flowstate](mining.md#flowstate-miningflowstate) | Streak, estimated Mining Speed, countdown and best per mode | `mining.flowstate` with `.hud`, `.count_spread`, `.warn`, `.warn_seconds`, `.warn_from`, `.sound`, `.best_alert` and `.best_from` |
| [Inventory HUD](everyday.md#inventory-hud) | Three movable cards for main storage, armor and last-seen equipment | `everyday.inventory_hud` (off) with `.mode` (always, low, details), `.threshold`, `.look` (slots, card, count), `.background`, `.items`, `.shape`, `.hotbar`, `.rarity`, `.free_slots`, `.armor` and `.equipment` (quiet or always) |
| [Inventory space](everyday.md#full-inventory-515) | Free storage slots while low, with a stronger warning at zero | `everyday.full_inventory` with `.threshold`, `.rearm`, `.settle_ticks`, `.cooldown`, `.full_alert`, `.title`, `.sound`, `.hud` and `.skip_islands` |
| [Legion and Bobbin' Time](everyday.md#legion-and-bobbin-time-560-everydaydistance_enchants) | Nearby players and bobbers, worn bonuses and cap meters | `everyday.distance_enchants` with `.always`, `.legion`, `.bobbin`, `.own_bobber`, `.meter`, `.cap_alert` |
| [Party invites](everyday.md#party-invites-everydayparty_invite) | Who invited you, the seconds left and your key | `everyday.party_invite` with `.sound` |
| [Command too early](everyday.md#command-too-early-everydaycommand_retry) | The refused command, when it is allowed and your key | `everyday.command_retry` |
| [Party roster](everyday.md#party-roster-565-everydayparty) | Who in the party needs help: offline, not in the run, too far for a boss's loot. On Always the whole party with distances | `everyday.party` with `.lootshare`, `.radius`, `.show_self`, `.in_dungeons`, `.max_rows`, `.range_alert` |
| [Vermin](combat-fishing.md#rift-vermin-and-mcgrubber) | Lifetime and session counts by kind, bin, goal remaining and recent rate | `world.rift_vermin` with `.hud`, `.show_everywhere`, `.goal`, `.recent_minutes`, `.alert`, `.sound`, `.outline` |
| [Larvas and Odonatas](combat-fishing.md#larvas-and-odonatas-worldrift_creatures) | Marks Larvas and Odonatas while you hold the hook or bottle, and times the bottle hold | `world.rift_creatures` with `.larva`, `.odonata`, `.range`, `.max_marks`, `.outline`, `.hold_timer`, `.bottle_range`, `.facing_degrees`, `.learn`, `.larva_textures` and `.odonata_textures` |
| [Living Metal and defense blocks](combat-fishing.md#living-metal-and-defense-blocks-worldrift_metal) | Shows where a struck Living Metal block went and marks defense blocks to break | `world.rift_metal` with `.metal`, `.defense`, `.owner_line`, `.hide_particles`, `.range`, `.max_marks` and `.show_seconds` |
| [Temporal Pillar](combat-fishing.md#temporal-pillar-worldrift_pillar) | Guide lines lead around it, a line when it is close | `world.rift_pillar` with `.avoid` and `.warn` |
| [Living Metal suit](combat-fishing.md#living-metal-suit-worldrift_suit) | How far your worn armor has turned into Living Metal, gone once full | `world.rift_suit` with `.hud` and `.full_line` |
| [Blobbercysts](combat-fishing.md#blobbercysts-worldrift_blobbercysts) | Marks the Blobbercysts of the Bacte fight and counts what is left | `world.rift_blobbercysts` with `.label` and `.range` |
| [Sun Gecko](combat-fishing.md#sun-gecko) | Keep a combo and distinguish fakes | `world.rift_gecko` with `.enabled`, `.card`, `.combo_cue`, `.sound`, `.deadline` and `.mark_fakes` on, `.mark_real` off and `.warn_at` 3 green squares (1–6) |
| [Bacte](combat-fishing.md#bacte) | Follow the fight and find your way back | `world.rift_bacte` with `.enabled`, `.card`, `.tentacles`, `.hits`, `.kill_zone`, `.sound`, `.way_back` and `.kill_line` on, `.phase_line` off and `.max_marks` 6 (1–12) |
| [Living Metal Snake](combat-fishing.md#living-metal-snake-worldrift_snake) | Aim at the head and break the calm tail | `world.rift_snake` with `.marks`, `.card`, `.solo`, `.range`, `.max_snakes`, `.cleared_line` and `.moving_line` |
| [McGrubber](combat-fishing.md#rift-vermin-and-mcgrubber) | Burgers eaten, remaining Rift Time and Motes bonuses, source | `world.mcgrubber` with `.hud`, `.override`, `.alert` |

Built-in chat alerts: rare drops (`everyday.chat_alerts.drops`: off, rare, very_rare (default),
crazy_rare) and "server will restart soon" (`everyday.chat_alerts.restart`).
[Personal drop alerts](everyday.md#rare-drops-576-everydaychat_alerts) also use
`pets`, `always`, `never`, `title_text`, `line`, `line_text`, `share`, `share_token`,
`share_minutes`, `share_text`, `animation` and `card_rows` under `everyday.chat_alerts.`.
Type `!drop` and press Enter to fill a party draft. Review before sending.

Drop values are `drop.session_count`, `drop.session_value`, `drop.total_count`,
`drop.last_item` and `drop.last_value` (when priced).

Times count active play only: a gap of more than three minutes between gains pauses the clock, so
a break does not lower your rate.

### Tab sections

Use [Tab widgets](everyday.md#tab-widgets-everydaytab_widgets) for line selection.
Counts are whole numbers and absent when zero or unknown.

| Value or trigger | Meaning |
| --- | --- |
| `everyday.tab_widgets_shown` | Visible tab cards, including groups and the active held layer |
| `everyday.tab_sections` | Current sections before adding groups, excluding advertisements and attached timers |
| `everyday.tab_unknown` | Current sections outside the known header list |
| `everyday.tab_section_new` | First discovery of a card after the initial tab on each island. Fields are `key` and `title`. Remembered keys stay quiet across sessions. |

Per-line template access in `/sbu widget` remains a follow-up.

### Fire Sale

| Value or trigger | Meaning |
| --- | --- |
| `fire_sale.active`, `fire_sale.count` | Running (boolean) and header count (whole number) when known |
| `fire_sale.starts_seconds` | Estimated seconds remaining while positive |
| `fire_sale.item`, `fire_sale.left`, `fire_sale.total` | First watched match or first item and known stock numbers |
| `fire_sale.unread` | Number of unknown rows when positive |
| `fire_sale.started` | Once when stock replaces a countdown, with `count` when known |
| `fire_sale.watched`, `fire_sale.low` | First match and low threshold per watched item per sale, with `item`, `total` and known `left` |

### Build your own widgets and rules

`/sbu widget edit`, `/sbu rule edit` or **Widgets & rules** in the settings (under Everyday) opens one screen for
both. Nothing in it needs a command or a code word.

- **Start.** While you have none, and under **New**, there are eight ready-made widgets and eight rules. Choosing one
  makes your own copy to change. A rule marked *Not tested live* reads a line or event we know from other mods and
  have not seen in our own recordings yet.
- **Widget.** Write text and press **Value** to put in something that changes, such as your purse. The list shows plain
  names by area and feature with what each says now. **Search** takes any word of the name, the feature or the id, and
  what players say for it: "money" finds your purse. Facts about how the mod itself works are not in the list, only in
  the search. Under the list you choose how a number is written. The card above shows what you get. *Example values* names each value that
  has nothing now and is made up in that picture. **Show: Only when** compares one value with something.
- **Rule.** **When** is a part of a chat line, an event from a list, or a pattern (a regular expression). **Runs: Only
  when** adds a condition. A time is compared as `90s`, `5m` or `1h 30m`; a number alone is seconds. A pattern that
  could hold up the game is refused. Below it is what to do: big text, a small line, a card, a note in chat, a sound, or hide or
  change the chat line. **Wait** is the time between two runs.
- **Try it** clears the screen for three seconds and shows the texts and plays the sound with example data. It changes
  nothing and the wait time does not start. A click or a key ends it.
- **Saving** happens when you leave a field. What cannot be saved yet says why in one line, is marked *Not saved* in
  the list and waits for you until you close the game.
- **Names.** A renamed widget stays where it is in the HUD. Its id for the commands stays too (`/sbu widget list` shows
  both, and the commands take either).

- **Share.** **Copy code** puts the chosen widget or rule on your clipboard as one line for a friend. To add one, copy it
  and press **New**, then **Paste code**. The commands are `/sbu widget share <name>`, `/sbu rule share <name>` and
  `/sbu widget import` or `/sbu rule import`, which read your clipboard. You see first what it is: a widget as the card it
  makes, a rule in plain words. A line in the warning color says that a rule hides or changes chat lines, or that this
  mod does not know a value or event in it. Only **Add** adds it, beside what you have, with a name of its own.

**What a code can do.** A widget shows text. A rule shows text, plays a sound, or hides or changes how a chat line looks
to you. No code can send a command or a message, or open a link. A code is refused with the reason when it is damaged, too long,
from a newer version, or holds a pattern that could freeze the game (`core.custom.ShareCode` and `ForeignPattern`). A
sound file is shared by its name only.

What you made with commands opens as it is. Only what you change is written, and entries or fields in `custom.json`
that the mod cannot read stay in the file. A `custom.json` that is damaged, or that was changed outside the game while it
ran, is kept beside the new one as `custom.damaged.json` or `custom.changed.json` (then `-2`, `-3` ...), and the last good
version comes back from `custom.json.bak`. A save that fails is tried again every 30 seconds and when the game closes.
A condition has up to four comparisons. **Add another** adds one, and you choose whether all of them or any one
must be true. What mixes `and` with `or`, or uses `not` or brackets, is shown as text. A widget has up
to 20 lines, and there is room for 100 widgets and 200 rules. Rules only show things to you and never send anything.

The names come from the features: the build lists every value and event with its feature
(`platform/studio-names.gradle`), and `core.studio.NameWords` makes a plain name from the id. A new value or event
usually needs nothing for this. When the made name is not clear, add a line to
`core/src/main/resources/skyblockultimate/studio/names.tsv`: the id, a tab, the name. An event has a `!` before its id.
A value reads like a label with its unit ("Seconds until the next egg"), an event reads on from **When** ("An egg
appears"). A `~` before the name keeps a value out of the list, for facts about the mod itself. `StudioNamesTest` fails
with the line to add when a name has code words, says something twice or is taken in its group.

### Your whole setup as one pack

`/sbu pack` puts your setup in one code or one file for a friend. Left you pick the parts, right you see what is in them:

| Part | What goes along | At your friend's |
| --- | --- | --- |
| Settings | Feature switches and settings you changed, also colours | Only these change, all others stay |
| Look | The style, as in `/sbu style` | Replaces the look. The old one stays in `/sbu style` as **Last mix** if it was not saved |
| HUD places | Where every card is, also per island | Replaces the places. Their own widgets stay where they are |
| Widgets, Rules | All of yours | One with the same name is replaced, the others are added |
| Waypoints | All islands except your private island | One with the same name is replaced, a route as a whole |

- **Give one:** **Copy code**, or **Save file** (it opens `.minecraft/skyblockultimate/packs`). A long code is easier to send as the file.
- **Take one:** copy the code and press **Paste code** (or type `/sbu pack import`), or drop the file on the screen. You see every
  change first, with the names of your own waypoints that get replaced or go. Nothing happens until you press **Add**, and you can switch parts off before that.
- **Undo last** puts back what the last pack replaced, also after a restart. Waypoints and widgets you made since stay. The backups are in
  `.minecraft/config/skyblockultimate/pack-backups` (the newest five). When no backup can be written, nothing is added.
  A damaged one is put aside there as `kept-before-*.json` and nothing is undone; press again for the pack before.

**Featured setups:** `/sbu pack featured` shows setups to try as pictures, `/sbu pack <name>` opens one. Until creators have sent
theirs, these are samples of ours. You see every change first, as with a friend's code.

- **Try it** puts it on in the running game. **Hold to see yours** shows your own setup as long as you hold it. **Keep it** or **Go back** when you
  know; Escape lets you play with it first. `/sbu pack` brings the question back, also after a restart or a crash. Works for a friend's code too.
- **Exactly like theirs** also sets back to default what you changed and the pack does not name, so it looks as in the video. On for
  featured setups, off for a friend's code. What a pack never changes (below) stays also then, and so do your own widgets.
- A setup never updates itself. When its maker changed it, its picture says **Updated**.

**A pack never holds** anything you wrote outside widgets, rules and waypoints: player tags, notes, to-dos, short commands, the
command wheel, item names, command keys. It never holds or changes online, Discord or streamer mode settings, item protection, the
checks before a bad sale, order or craft, who a message goes to, the salvage rules, or a switch that deletes something, and it never turns off a feature whose click guard you have on. A code made by hand cannot change these either: they are shown as **Left
out**. Read your own rules before you share them: a chat text you look for can hold a friend's name.

For developers: `core/pack`; featured packs are the data set [`packs`](data-repo.md#packs). `PackPolicy` decides which settings travel. `PackPolicyTest` stops on a new setting whose name sounds
private, online or deleting until somebody decided. A setting that holds text never travels unless it is a colour.

### Your own widgets

`everyday.radial_count` gives the number of shortcuts offered on this island, even with the wheel
closed. `everyday.radial_used` carries `id` and `command` after a successful send. Rules can
observe a selection but cannot open the wheel or send a shortcut.

In `/sbu hud`, choose everywhere or this island with **E**, then press **G**. Use **H** to
show a hidden card, or drag and scale an existing one. Bind the layer in Controls or put
`/sbu hud held` on a command key. The value `everyday.hud_layer_shown` tracks visibility.
The `everyday.hud_layer` trigger carries `shown` on each change. For a sound when it appears,
try `/sbu rule add held trigger everyday.hud_layer if shown == true do sound bell`.

Camera zoom publishes `everyday.zoomed` and `everyday.zoom_available`. While zoomed,
`everyday.zoom_level` gives the target rounded to tenths. Try `/sbu widget add Zoom {everyday.zoom_level}x`.

Camera views publishes `everyday.camera_views_available` (Boolean) while active. True means
the perspective key hook is available. Pressing the key does not fire a rule trigger.

Chat peek publishes `everyday.chat_peek_open` and `everyday.chat_peek_available` for rules and widgets.

[Tia’s 9f relays](combat-fishing.md#tias-9f-relays) defaults on. Set
`world.tia_relays.mute` to quiet nearby whines during an assignment (off by default).
`world.relay_number` (1–9) and `world.relay_island` (island id) exist only during the job.
`world.relay_finished` fires once with `number` and `island` when maintenance succeeds.

[Areas](combat-fishing.md#areas) defaults to `world.areas.enabled` and `world.areas.learn` on,
`world.areas.enter_line`, `signs` and `signs_small` off. Turning learning off keeps the shared `world.areas.learned` atlas.
Use `/sbu area` for a list to click (also a key), `/sbu area <name>`, `/sbu area near`, `/sbu area forget <name>` or `/sbu area off` (also `stop`), and `/sbu area skip` or `back` in a round.
`world.areas_known` counts places you visited here. `world.area_target` names an active destination.
During [a round](combat-fishing.md#rounds) `world.guide_line_reached` fires for each place the line leads to.
`world.area_nearest` and `world.area_nearest_distance` give the closest other area and whole blocks.
`world.area_learned` supplies `island`, `area`, `x`, `y`, `z`, `entrance`.
`world.area_guide` supplies `area`, `distance`, `source` (`command`, `list`, `arrived_by_warp` or the feature that asked).

[Guide line](combat-fishing.md#guide-line-worldguide_line) exposes `world.guide_line_active`,
`world.guide_line_target` (coordinates), optional `world.guide_line_name`,
`world.guide_line_distance` (blocks), `world.guide_line_bearing` (eight compass directions)
and `world.guide_line_eta` (seconds when closing fast enough). Only the active flag remains when idle.

Garden shops exposes rates, best items, balance values and affordability under `garden.shop_`, medal counts under `garden.medals_` and the triggers `garden.shop_read` and `garden.shop_best_changed`.

[Contest rewards](garden.md#contest-rewards-gardencontest_rewards) publishes `garden.contest_unclaimed`, waiting medals, likely entries, history and claimed totals, with triggers `garden.contest_rewards_waiting`, `garden.contest_claimed`, `garden.contest_personal_best` and `garden.contest_likely`.

[Contest medal pace](garden.md#contest-medal-pace-gardencontest_medals) publishes `garden.contest_now_` values `crop`, `seconds_left`, `collected`, `placement`, `top_percent`, `pace`, `projected`, `projected_bracket`, `target`, `target_score`, `to_target`, `need_per_min`, `card` and fires `garden.contest_bracket_reached`.

For the Shopping list, `garden.visitor_stock_missing` counts kinds, `garden.visitor_stock_items` counts units
and `garden.visitor_stock_cost` appears only for complete totals. `garden.visitors_covered`
and `garden.visitor_stock_unread` count visitors. `garden.visitor_stock_text` lists
purchases and `garden.visitor_stock_next` names the first item.

Triggers include `garden.visitor_covered` (`name`), `garden.visitors_all_covered` (no fields)
and `garden.visitor_stock_changed` (`missing`, `items`, `cost` or -1).

Visitor markers expose counts `garden.visitors_new`, `garden.visitors_ready` and
`garden.visitor_unmarked`, plus `garden.visitor_rare` as a list of visitors and rewards.
`garden.visitor_rare_found` fires once per visitor and item per Garden session with
`name`, `item`, `reason` (list or value) and `value` in coins (−1 if unknown).

Open Garden traps expose `garden.trap_menu`, `garden.trap_bait`, `garden.trap_bait_pests`,
`garden.trap_bait_match` (`ok`, `wrong`, `none`, `unknown`) and `garden.trap_bait_advice`.

Configure Plots exposes `garden.desk_pest_total` (menu count), `garden.desk_infested` (plot count),
`garden.desk_top_plot` (label, absent at zero) and `garden.desk_pest_mismatch` (false if tab data is unknown).

Pest profit exposes `garden.pest_profit_session`, `garden.pest_profit_per_hour`, `garden.pest_profit_total`, `garden.pest_profit_per_kill`, `garden.pest_kills_session`, `garden.pest_loot_value`, `garden.pest_bits_session`, `garden.pest_spray_cost`, `garden.pest_last_drop`, `garden.pest_last_kill`, `garden.pest_top_drop`, `garden.pest_profit_by_pest`, `garden.pest_profit_unpriced`. Spray cost is positive. Per-kill profit appears after the first kill.

Farm start exposes `garden.farm_start_*`, `garden.farm_stop_*` and `garden.farm_runs_session`, fires `garden.farm_run_start`, `garden.farm_run_end`, `garden.farm_start_moved` and `garden.farm_start_pinned`, and listens for `garden.farm_start_reset`.

Mouse lock exposes `garden.mouse_locked`, `garden.mouse_lock_axes` and `garden.mouse_lock_left` (percent) while locked and `garden.mouse_lock_available`. Use `garden.mouse_lock_on` with `axes` and `source` or `garden.mouse_lock_off` with `reason`. For a teleport notice, try `/sbu rule add freecam trigger garden.mouse_lock_off if reason == "teleport" do chat "Mouse unlocked after teleport"`.

Lane exposes `garden.lane_heading`, `garden.lane_blocks_left`, `garden.lane_seconds_left`, `garden.lane_length`, `garden.lane_passes` and `garden.lane_state`, fires `garden.lane_end_soon`, `garden.lane_switched` and `garden.lane_learned`, and listens for `garden.lane_reset`.

Look works anywhere in SkyBlock, even with the card hidden. `look.yaw` and `look.pitch` give
full-precision degrees. `look.yaw_text` and `look.pitch_text` use your chosen decimals.
`look.facing` names the nearest compass direction and `look.axis_offset` gives the signed
degrees from it. `look.still_seconds` counts whole seconds since turning, changing islands
or taking out a farming tool. `look.shown` reports whether the place, tool and idle checks pass.

```
/sbu widget add Yaw {look.yaw_text} | Pitch {look.pitch_text}
```

```
/sbu widget add Purse: {skyblock.purse:short} | Bank: {skyblock.bank}
/sbu widget set widget1 Coins: {coins.per_hour:short}/h
/sbu widget if widget1 skyblock.area == "Hub"
/sbu widget if widget1 always
/sbu widget list
/sbu widget remove widget1
/sbu values            (every value you can use, with its current value)
/sbu values event      (only names containing "event")
/sbu diagnostics       (show mod health and copy a scrubbed report)
/sbu privacy           (your online data: what is sent; agree, export, delete, leaderboard on|off)
```

` | ` separates lines. A placeholder is `{name}` or `{name:format}`; formats: `short` (1.2M),
`comma` (1,234,567), `int`, `1dp`, `2dp`, `time` (seconds as 12m 40s), `percent`, `upper`,
`lower`, `yesno` (Yes or No). A missing value shows as `-`.

Useful values: `skyblock.purse`, `skyblock.bits`, `skyblock.bank`, `skyblock.personal_bank`, `skyblock.area`,
`skyblock.health`, `skyblock.mana`, `skyblock.overflow_mana`, `skyblock.defense`, `clock.date`,
`clock.time`, `event.traveling_zoo.pet`, `event.dark_auction.seconds`, `event.jacobs_contest.active`, `coins.per_hour`,
`coins.session`, `skill.last`, `skill.xp_per_hour`, `skill.next_level_seconds`, `skill.xp_left`, `skill.actions_left`,
`skill.goal_seconds`, `earned.today`, `earned.week`.

[Local time](everyday.md#local-time) publishes `clock.local` (String) and `clock.local_hour`
(Long, 0–23) each second even with the card hidden, also outside SkyBlock. Set `everyday.local_time.format`
to `24h` (default) or `12h` and `everyday.local_time.seconds` to show seconds (default off).
For a late-night reminder, try
`/sbu rule add late trigger event.started if clock.local_hour >= 23 do chat "Late start for {name}"`.

[Bits](everyday.md#bits) publishes `bits.last_gain` (Long, absent until a gain after startup)
and `bits.earned_session` (Long, active buff only, absent at zero). Each gain fires
`bits.gained` with `amount` and, if known, `available` after the gain. The silent line uses
`everyday.bits.gain_line` (on) and `everyday.bits.gain_min` (100, range 0–5,000).
Zero shows each gain. Neither setting filters triggers. `everyday.bits.shop_value` (on) is the line with the coins per Bit.

[Held item cooldowns](prices.md#ability-cooldowns-on-slots-365) give rules
`items.held_cooldown_left` in seconds and `items.held_cooldown_ready` during recovery and the ready flash.

[Consumable use protection](prices.md#consumable-use-guard-371) provides `items.protect_use_blocked`
(stopped uses), `items.protect_use_last` (last item name) and `items.protect_use_kept_value`
(estimated coins kept after confirmations).

[Slot locks](prices.md#slot-locks-436-itemsslot_lock) provide `items.slot_lock_count` (locked slots)
and `items.slot_lock_blocked` (stopped inputs this session). `items.slot_lock_toggled` fires with
`slot`, `locked` and `item`. `items.slot_lock_stopped` fires with `slot`, `action` and `item`.

[Storage previews](prices.md#backpack-and-ender-chest-previews-379) publish
`items.storage_pages_known`, `items.storage_free_slots` and `items.storage_base_value` across
cached pages on the current profile. `items.storage_page_saved` fires for each changed snapshot
with `kind` (`ender_chest`, `backpack` or `rift_storage`), `page`, `used`, `free` and `full`.
Add-ons read the items themselves from the experimental `StorageStock.STOCK`.

[Sack contents](prices.md#sack-contents-394) publishes `items.sacks_value`, `items.sacks_items`,
`items.sacks_kinds`, `items.sacks_unpriced`, `items.sacks_full`, `items.sacks_near_full`,
`items.sacks_known`, `items.sacks_oldest_hours`, `items.sacks_unaccounted`, `items.sacks_top`
and `items.sacks_filtered_value`. Rules receive `items.sack_read` with `sack`, `items`, `value`
and `full`, and `items.sack_full` with `item`, `item_id`, `sack`, `amount` and `capacity`.

[Pinned sacks](prices.md#pinned-sack-items-490-itemssack_pins) publishes `items.sack_pins_value`,
`items.sack_pins_count`, `items.sack_pins_unresolved`, `items.sack_pins_low`, `items.sack_pins_goals_done`,
`items.sack_pins_text` and `items.sack_pins_last_change`. Rules receive `items.sack_pin_changed`,
`items.sack_pin_goal` and `items.sack_pin_low` on summary changes and threshold crossings.

[Sack watch](prices.md#sack-watch-538-itemssack_watch) publishes `items.sack_watch_last`,
`items.sack_watch_session`, `items.sack_watch_text`, `items.sack_watch_count`, `items.sack_watch_errors`
and `items.sack_watch_unseen`. Rules receive `items.sack_watch_gain` on every watched net gain,
even during cooldown or with alerts off. Threshold events are `items.sack_watch_every`,
`items.sack_watch_total` and `items.sack_watch_stall`.

[Fill](prices.md#bazaar-order-fill-estimate-498-itemsbazaar_fill) publishes `items.bazaar_fill_estimated`,
`items.bazaar_fill_likely_filled`, `items.bazaar_fill_filling`, `items.bazaar_fill_queued`, `items.bazaar_fill_ahead`,
`items.bazaar_fill_price_age_minutes`, `items.bazaar_fill_next_eta_minutes` and `items.bazaar_fill_text`.
Rules receive `items.bazaar_fill_likely_filled` and `items.bazaar_fill_status` on state changes.

[Dark Auction](prices.md#dark-auction-itemsdark_auction) publishes strings `items.dark_auction_item`
and `items.dark_auction_last_item`. Whole numbers under the same `items.dark_auction_` prefix
are `start`, `usual`, `value`, `last_bid`, `sold` this auction, and profile totals `spent_total`
and `wins_total`. Unknown values are absent. Rules receive `items.dark_auction_lot` (item,
start when announced), `items.dark_auction_result` (item, sold, bid on sales and previous
usual when known) and `items.dark_auction_won` (item, bid). No bidder names are included.

Stonks Auction publishes whole numbers `items.stonks_seconds` (read timer only),
`items.stonks_bid`, `items.stonks_position` and `items.stonks_best_profit`
(last menu, before tax). Unknown values are absent and all clear at round end.
`items.stonks_ending` (seconds) fires once for a visit without a bid, at the
chosen reminder time or five minutes when muted. `items.stonks_over` (bid)
fires once for a bidder at the claim reminder, even with the line off.
`items.stonks_started` (seconds) fires as a round starts, for who looked at the
auction on this profile or turned `new_round` on.

[Bazaar flips](prices.md#bazaar-flips-itemsbazaar_flip) publishes `items.bazaar_flip_invested`,
`items.bazaar_flip_locked`, `items.bazaar_flip_stock`, `items.bazaar_flip_expected`, `items.bazaar_flip_stock_now`,
`items.bazaar_flip_profit_session`, `items.bazaar_flip_profit_total`, `items.bazaar_flip_tax_session`,
`items.bazaar_flip_tax_total`, `items.bazaar_flip_per_hour`, `items.bazaar_flip_return_percent`,
`items.bazaar_flip_tax_percent`, `items.bazaar_flip_sales` and `items.bazaar_flip_best_item`.
Rules receive `items.bazaar_flip_bought` and `items.bazaar_flip_sold`.

The market panel publishes `items.bazaar_graph_product`, `items.bazaar_graph_change_percent`,
`items.bazaar_graph_spread_percent`, `items.bazaar_graph_buy_depth` and `items.bazaar_graph_sell_depth`
while a product is open. Change needs three samples. Depth totals use the full downloaded book.
Even with the panel hidden, `items.bazaar_graph_price_age` counts whole minutes since the last
good download and `items.bazaar_graph_refresh_in` counts down in seconds to the next attempt.
Both are Long values, unset when unknown and cleared on close. The countdown is zero when due
and unset during a download. Turning off `refresh` hides only the row. Neither value fires an alert.

Builder's Wand preview publishes `items.wand_preview_blocks`, `items.wand_preview_block` and `items.wand_preview_partial`; rules can use `items.wand_used`.

[Inventory HUD](everyday.md#inventory-hud) supplies `inventory.main_free` (0 to 27, excluding
the hotbar) and `inventory.helmet_id`, `inventory.chestplate_id`, `inventory.leggings_id`,
`inventory.boots_id` even when the cards are quiet. Empty slots have no ID.
Use `items.equipment_necklace_id` and
`items.equipment_necklace_seen_ms` for the last menu ID and observation time in Unix
milliseconds. Replace `necklace` with `cloak`, `belt` or `gloves` (includes bracelets).
An empty slot keeps its observation time. An unknown slot has neither value.

[Equipment beside the inventory](prices.md#equipment-beside-the-inventory-445-itemsequipment)
publishes `items.equipment_necklace`, `items.equipment_cloak`, `items.equipment_belt`,
`items.equipment_gloves` (name or `Empty`, absent while unknown) and `items.equipment_known`
(0–4) for the current context. Rules receive `items.equipment_changed` with `slot`, `from`,
`to`, `item_id`, `source` and `context` when a known slot changes.

Use `chat.history_limit` for the effective message cap and `chat.history_restored` for the count
at the last restore (absent until then). Both are whole numbers. The `chat.history_restored`
trigger sends `count` and `age_minutes` for the newest message once per nonempty restore.

Use `chat_channel.current` (`all`, `party`, `guild`, `officer`, `coop`, `private` or `unknown`),
`chat_channel.label`, `chat_channel.confirmed` and `chat_channel.risky` in rules and widgets.
`chat_channel.private_with` is empty outside DMs. `chat_channel.private_seconds_left` exists
only during a DM and stops at zero. `chat_channel.party_size` requires a readable tab count.
`chat_channel.changed` sends `channel`, `previous` and `reason` (`switched`, `moved_all`,
`private`, `expired` or `remembered`). `chat_channel.private_expiring` sends `player` and
`seconds` once per conversation at 30 seconds remaining.

[Accessory Power](everyday.md#accessory-power) publishes `accessory.magical_power`, `accessory.power`,
`accessory.power_multiplier`, `accessory.mp_to_next_point`, `accessory.read_age_hours`,
`accessory.tuning_points`, `accessory.tuning`, `accessory.tuning_unassigned`, `accessory.tuning_exact`
and `accessory.tuning_stale`. Rules can use `accessory.magical_power_changed`, `accessory.power_changed`,
`accessory.tuning_point_gained` and `accessory.tuning_unassigned`.

`items.compactor` publishes `compactor.carried`, `compactor.active`, `compactor.listed_items` and `compactor.deletor_on` and fires `compactor.changed` for rules.

[Tuning](prices.md#tuning-overview-587-itemstuning) publishes `items.tuning_assigned`,
`items.tuning_unspent`, `items.tuning_unspent_exact`, `items.tuning_bonus`, `items.tuning_top_stat`,
`items.tuning_templates`, `items.tuning_selected_template` and `items.tuning_stale`. Rules can use
`items.tuning_changed` and `items.tuning_template_selected`.

[Power Stones](prices.md#power-stones-626-itemspower_stones) publishes `power_stones.learned`,
`power_stones.total`, `power_stones.missing`, `power_stones.missing_cost`,
`power_stones.cheapest_missing`, `power_stones.focus`, `power_stones.best`,
`power_stones.best_lead` and `power_stones.favorites`. Rules can use
`power_stones.learned_new` with `name` when a missing power becomes learned.

[Reforge advice](prices.md#reforge-advice-631-itemsreforge) publishes `reforge.item`,
`reforge.current`, `reforge.best`, `reforge.best_gain`, `reforge.best_cost`, `reforge.focus`,
`reforge.rolls`, `reforge.coins_spent` and `reforge.rolls_expected`.
Rules can use `reforge.rolled`, `reforge.target_reached` and `reforge.stone_overwrite`.

[Auctions Browser](prices.md#auctions-browser-itemsah_browser) publishes `items.ah_browser_open`,
`_dim` (slot list), `_page`, `_pages`, `_sort`, `_seen`, `_dimmed`, `_best` and `_best_percent`
(positive saving). All clear on close. A positive minimum discount enables
`items.ah_browser_match` once per matching listing per browse after the world-change baseline,
with `item`, `item_id`, `price`, `typical`, `percent` (negative saving), `page`, `seller` and `kind`.

[Auction comparison](prices.md#auction-comparison-413-itemsah_compare) publishes
`items.ah_compare_cheap`, `items.ah_compare_over`, `items.ah_compare_best`,
`items.ah_compare_best_percent` (positive discount), `items.ah_compare_view` and
`items.ah_compare_view_percent` (signed). They clear on close. Rules can use
`items.ah_deal` for steals and `items.ah_overpriced` for BIN warnings at view and confirmation.

Superpairs rules can use `items.superpairs_started`, `items.superpairs_match_ready`, `items.superpairs_powerup` and `items.superpairs_finished`.
Experiment rules can use `items.experiment_claimed`, `items.experiment_rare_seen`, `items.experiment_dry_ended`, `items.experiment_valuable` and `items.experiment_bonus_charge`.
Island NPCs widgets and rules can read `items.island_npcs_left` (NPCs left to place, only while the menu is open, absent at none).
Coral's fish widgets and rules can read `coral.missing` (fish still to show), `coral.cost` (known lowest BINs of those you do not own), `coral.cheapest` (name) and `coral.cheapest_price`. All only while her menu is open; the last three are absent without a quote.
City Project widgets and rules can read `items.city_project_missing` (total units short while the menu is open, zero when supplied, absent when uncertain) and `items.city_project_seconds` (seconds left on this profile's earliest known future contribution, absent after expiry).

Fame rules can use `items.fame_rank_up` on rank-up chat with `rank` and the known fields `next_rank`, `to_next` and `multiplier`. See [Fame rank](prices.md#fame-rank-874-itemsfame) for widget values.

| Shopping list under `items.shopping_list_` | Meaning |
| --- | --- |
| Values `targets`, `ready`, `items`, `units` (Long) | Resolved goals, ready goals, distinct missing items and missing units |
| Values `cost`, `progress` (Double), `next` (String) | Complete market cost, positive reserved share up to 1, most expensive missing item |
| Trigger `ready` | `item`, `amount` when stock makes a goal ready |
| Trigger `done` | `item` when all goals become ready |

Supercraft rules can use `items.supercraft_read` and the values `items.supercraft_max`, `_max_items`, `_item`, `_limit`, `_short`, `_next_cost`, `_estimate` and `_locked`.
Rules about crafting from the list use the prefix `items.supercraft_` for values `targets`, `targets_ready`, `targets_done`, `next_target`, `missing_items`, `missing_cost`, `locked_targets`, `saved_recipes`, `crafted_session` and triggers `recipe_saved`, `plan_ready`, `target_done`, `crafted`.
Anvil rules can use `items.anvil_ready` and `items.anvil_wasted` with the values `items.anvil_left`, `_right`, `_result`, `_useful`, `_warning`, `_cost_levels`, `_value_change` and `_preview`.
Progress rules can use `items.stacking_level_reached` and `items.evolving_ready` with `items.held_stacking_enchant`, `items.held_stacking_count`, `items.held_stacking_left`, `items.held_stacking_per_hour`, `items.held_stacking_eta_seconds`, `items.evolving_items`, `items.evolving_best`, `items.evolving_best_percent` and `items.evolving_best_seconds_left`.
[Pet Exp Sharing](prices.md#pet-exp-sharing) has `items.exp_share.panel`, `.marks` and `.chat`
on by default. The card starts hidden. Rules can use `items.exp_share_earning` and
`items.exp_share_off` (counts), `items.exp_share_pets` (filled names in order),
`items.exp_share_rate` (slot one in percent when complete), `items.exp_share_diana`
(absent when unknown) and `items.exp_share_taming` (the Taming level last seen in Your Skills). The trigger `items.exp_share_changed` supplies `active` and `pets`
even with chat disabled.

Pet leveling rules can use `items.pet_maxed` and the values `items.pet_leveling_active_gain`, `_active_per_xp`, `_active_xp_left`, `_best` and `_best_per_xp`.
Fann publishes `items.fann_xp` (useful XP), `items.fann_level` (level after), `items.fann_net` (resale gain less coins), all Long, and `items.fann_coins_per_xp` and `items.fann_xp_per_bit` (Double). Values clear on close. `items.fann_offer` fires once per distinct offer per opening with `type`, `pet` (type ID), `xp`, `coins`, `bits` and `level`. Unknown fields are empty or zero.
NPC shop rules can use `items.npc_shop_profit` once per opening and the values `items.npc_shop_name`, `_best`, `_best_profit`, `_profitable`, `_priced` and `_trades`.
Chocolate Shop rules can use `items.chocolate_shop_read`, `items.chocolate_guard_stopped` and `items.chocolate_guard_confirmed` with `items.chocolate_balance`, `_per_second`, `_best`, `_best_rate`, `_worth`, `_spent`, `_guard_blocked`, `_shop_open`, `_affordable` and `items.hoppity_to_buy`.

Factory values use the `items.chocolate_` prefix. `upgrade_best`, `upgrade_best_cost`,
`upgrade_best_gain` (per second), `upgrade_best_payback`, `upgrade_best_in`,
`upgrade_buy_now`, `upgrade_buy_now_payback`, `upgrade_affordable` (count),
`multiplier`, `base`, `prestige_in`, `prestige_ready`, `full_in`, `upgrade_checked`
and `factory_card` omit unknowns. Times are seconds. A zero wait means ready.

Triggers use the same prefix. `upgrade_affordable` supplies upgrade, cost, gain and payback
once per best target level. `upgrade_bought` supplies upgrade, level, cost and gain on a level
rise since the previous reading, using the previous single-step quote. `prestige_ready`
supplies level once per prestige. Initial readings after login, island or profile changes are silent.
Stray and Hitman rules can use `items.strays_session`, `items.strays_total`, `items.strays_golden_session`, `items.strays_escaped_session`, `items.stray_chocolate_session`, `items.stray_seconds_session`, `items.stray_last`, `items.hitman_eggs`, `items.hitman_slots`, `items.hitman_slots_max`, `items.hitman_open_slots`, `items.hitman_taken_since`, `items.hitman_full_since`, `items.hitman_about`, `items.hitman_next_slot_seconds`, `items.hitman_all_slots_seconds`, `items.hitman_cost_left`, `items.hitman_next_cost`, `items.chocolate_all_time`, `items.chocolate_milestones_claimable`, `items.chocolate_next_milestone`, `items.chocolate_next_milestone_seconds`, `items.shop_next_milestone_left` and the triggers `items.stray_seen`, `items.stray_caught`, `items.stray_escaped`, `items.hitman_ready`, `items.hitman_full` (`eggs`, `sure`), `items.hitman_claimed` and `items.chocolate_milestone_ready`.

[Auction search](prices.md#auction-search-472-itemsah_search) publishes
`items.ah_search_last` (last remembered query) and `items.ah_search_count` (session total).
Rules can use `items.ah_search_done` with `query`, `source` and, when known, `item_id` and
`lowest_bin`. There is no HUD widget.

Trade values include `trade.open`, `trade.partner`, `trade.give_value`, `trade.get_value` (both
include coins), `trade.give_coins`, `trade.get_coins`, `trade.net`, `trade.net_percent` when giving
something, `trade.unpriced` and `trade.changed_seconds` since their last change. Only
`trade.session_count` and `trade.session_net` remain after close. Both reset on profile change.

Auction values include `auctions.leading` (count), `auctions.next_end_seconds` (nearest known
active bid end), `auctions.last_outbid_item` and `auctions.last_outbid_by` (coin increase).
`auctions.outbid` counts distinct outbid notices this session and `auctions.sold_coins` adds
gross sales once, even if you collect the coins later. `auctions.listings` counts your running auctions
as of the last look at Manage Auctions.

[Low air](combat-fishing.md#low-air) publishes `fishing.air_seconds` (whole seconds while
measurable) and `fishing.low_air` (boolean). Its `fishing.low_air` trigger carries `seconds`
once per dive. Set `fishing.air.seconds` from 1 to 15 (default 4). Extra Stats uses the
estimate when available unless `everyday.extra_stats.measured_air` is off. Its
`extra_stats.low_air` trigger (3 seconds left) only runs when Low air is disabled.

`player.fight` is `dungeon run`, `Kuudra run` or `slayer boss`, and absent otherwise ([what waits for its end](settings-search.md#news-that-can-wait)).

[In water](everyday.md#in-water-everydayin_water) publishes `player.in_water` (boolean) on every SkyBlock island and
profile type while `everyday.in_water.enabled` is on. It changes when you step in or out. Use it as a condition,
for example `/sbu rule add wet chat "RARE DROP" if player.in_water do title "{message}"`.

Fishing values include `fishing.bobber_tenths` (elapsed), `fishing.bobber_liquid`,
`fishing.bite_countdown_tenths` (remaining), `fishing.bite` (boolean),
`fishing.bite_wait_tenths`, `fishing.bite_wait_avg_tenths`, `fishing.reaction_ms`,
`fishing.reaction_avg_ms`, `fishing.reaction_best_ms` (profile), `fishing.bites_session`,
`fishing.bites_missed` and `fishing.show_reaction` (card preference).
The triggers are `fishing.bite` (`liquid`, `wait_tenths`), `fishing.reeled`
(`liquid`, `reaction_ms`) and `fishing.bite_missed` (`liquid`). An early alert leaves
the bite trigger and its clock tied to the actual marker.

[Sea creature fights](combat-fishing.md#sea-creature-fights-449-fishingfights) publish
`fishing.fights_own`, `fishing.fights_nearby`, `fishing.fights_pool_health`, `fishing.fight_target`,
`fishing.fight_health`, `fishing.fight_max_health`, `fishing.fight_percent`, `fishing.fight_seconds`,
`fishing.kill_last`, `fishing.kill_last_tenths`, `fishing.kill_avg_tenths`, `fishing.kill_best_tenths`,
`fishing.kills_session`, `fishing.kills_per_hour` and `fishing.fights_unsure`. Rules can use
`fishing.creature_killed` (filter on `own` and `clean` for your timed kills) and `fishing.creature_lost`.

[Lootshare range](combat-fishing.md#lootshare-range-465-fishinglootshare) publishes
`fishing.lootshare_target`, `fishing.lootshare_distance`, `fishing.lootshare_margin`,
`fishing.lootshare_in`, `fishing.lootshare_visible`, `fishing.lootshare_inside`,
`fishing.lootshares_session`, `fishing.lootshare_missed_session` and `fishing.lootshare_farthest`.
Rules can use `fishing.lootshare_left`, `fishing.lootshare_result`, `fishing.lootshare_received`
and `fishing.lootshare_called`.

[Diagnostics](guides/diagnostics.md) publishes `sbu.failed_features` (Long), the number of
failed features this session. The `sbu.feature_failed` trigger supplies `feature` (the ID)
and `during` (the operation that failed).

[Mod updates](data-repo.md#mod-updates) publish `sbu.update_state`, `sbu.update_running`,
`sbu.update_channel`, `sbu.update_latest` (when offered) and `sbu.update_important` (compatible
updates only). `sbu.update_found` fires once per version per session even with chat off,
with `version`, `running`, `channel`, `important`, `minecraft` and `same_minecraft`.

[Kuudra Fresh Tools](combat-fishing.md#kuudra-fresh-tools-combatkuudra_fresh) publishes
`combat.kuudra_fresh_count` (active players including you), `combat.kuudra_fresh_seconds`
(yours), `combat.kuudra_fresh_party_seconds` (longest other timer) and
`combat.kuudra_fresh_list` (row text). Numbers are whole and values disappear when
their timers end. Rules can use `combat.kuudra_fresh_started` (self, seconds) and
`combat.kuudra_fresh_ended` (self) without player names.

`combat.kuudra_perks_dimmed` counts dimmed slots (whole number, including zero)
only while Kuudra perk dimming is enabled and the Perk Menu is open in Kuudra.

[Cells Alignment](combat-fishing.md#cells-alignment-combatcells_alignment) publishes
`combat.alignment_active` (boolean), `combat.alignment_tenths`, `combat.alignment_by` (name),
`combat.alignment_casters` and `combat.alignment_aligned_others`. Rules can use
`combat.alignment_started` (self, seconds), `combat.alignment_ending` (seconds) and
`combat.alignment_ended` (no fields). Triggers omit names.

[Kuudra spots and pearls](combat-fishing.md#kuudra-spots-and-pearls-combatkuudra_spots) publishes
`combat.kuudra_pearl_distance`, `combat.kuudra_pearl_pitch`, `combat.kuudra_pearl_flight_tenths`,
`combat.kuudra_pearl_aligned` (boolean), `combat.kuudra_pearl_landing_tenths` and
`combat.kuudra_spots_known`. Rules can use `combat.kuudra_pearl_thrown` (distance, flight_seconds,
miss, on_target) and `combat.kuudra_spot_learned` (known). Triggers omit names.

[Kuudra crate priority](combat-fishing.md#kuudra-crate-priority-combatkuudra_priority) publishes
`combat.kuudra_pre`, `combat.kuudra_missing`, `combat.kuudra_priority`,
`combat.kuudra_priority_pickup` and `combat.kuudra_priority_drop`. Rules can use
`combat.kuudra_pre_set` (spot, late, manual), `combat.kuudra_crate_missing` (spot, source),
`combat.kuudra_priority_advice` (pickup, drop, text, step) and
`combat.kuudra_priority_done` (pickup, how). Triggers omit names.

[Kuudra keys](combat-fishing.md#kuudra-keys-768-combatkuudra_keys) publishes `combat.kuudra_keys_faction`,
`combat.kuudra_keys_reputation`, `combat.kuudra_keys_tier`, `combat.kuudra_keys_held`,
`combat.kuudra_keys_held_total`, `combat.kuudra_keys_affordable`, `combat.kuudra_keys_best_tier`
(0 for none), `combat.kuudra_keys_missing`, `combat.kuudra_keys_missing_cost`,
`combat.kuudra_keys_key_cost` and `combat.kuudra_keys_rep_short`. Rules can use
`combat.kuudra_keys_ready` (tier, count), `combat.kuudra_key_missing` (tier, tier_name)
and `combat.kuudra_key_price` (tier, coins, previous, with -1 on first reading).

[Kuudra chest profit](combat-fishing.md#kuudra-chest-profit-combatkuudra_profit) publishes
`combat.kuudra_profit_chest` (net), `combat.kuudra_profit_chest_value` (gross),
`combat.kuudra_profit_key_cost`, `combat.kuudra_profit_incomplete`, `combat.kuudra_profit_last_run`,
`combat.kuudra_profit_session`, `combat.kuudra_profit_session_runs`, `combat.kuudra_profit_per_run`,
`combat.kuudra_profit_per_hour` (after two claims or ten minutes) and `combat.kuudra_profit_total`.
Rules can use `combat.kuudra_chest_value` (tier, kind, value, key_cost, profit, complete)
and `combat.kuudra_run_profit` (tier, profit, session, runs). Unknown amounts are omitted.
Set `combat.kuudra_profit.salvage` to `compare` (default) or `off`. An improvement
publishes `combat.kuudra_profit_salvage_net` and `combat.kuudra_profit_salvage_gain`
and adds `salvage_profit` to the chest trigger only. Direct essence uses the larger
of `extra_essence_percent` and the enabled Lava Leech level (up to 10%).

[Ragnarock](combat-fishing.md#ragnarock-491-combatragnarock) publishes `combat.ragnarock_phase`,
`combat.ragnarock_strength`, `combat.ragnarock_seconds_left`, `combat.ragnarock_ready_seconds`,
`combat.ragnarock_casts` and `combat.ragnarock_cancels`. Rules can use `combat.ragnarock_cast`,
`combat.ragnarock_active`, `combat.ragnarock_cancelled` and `combat.ragnarock_ended`.

[Fire Freeze](combat-fishing.md#fire-freeze-516-combatfire_freeze) publishes `combat.fire_freeze_phase`,
`combat.fire_freeze_lands_tenths`, `combat.fire_freeze_in_circle`, `combat.fire_freeze_frozen`,
`combat.fire_freeze_frozen_tenths`, `combat.fire_freeze_ready_seconds`, `combat.fire_freeze_confirmed`,
`combat.fire_freeze_casts` and `combat.fire_freeze_professor_tenths`. Rules can use
`combat.fire_freeze_cast`, `combat.fire_freeze_landed`, `combat.fire_freeze_ending`
and `combat.fire_freeze_professor_now` even with alerts muted.

Etherwarp publishes `combat.etherwarp_state` as Ready, No room, Mana or Too far.
`combat.etherwarp_distance` is the positive distance in blocks from the eyes to
the first target cell. A miss clears distance. Swapping away, releasing sneak
on an Aspect or reaching unloaded terrain clears both values. Hiding failed
marks leaves these values available to widgets and rules.

Ability areas publishes `combat.fire_veil_tenths`, `combat.fire_veil_confirmed`,
`combat.fire_veil_mobs`, `combat.gyro_mobs` and `combat.gyro_distance` (blocks).
Rules can use `combat.fire_veil_cast` (`confirmed`, `island`) and
`combat.fire_veil_ended` (`seconds`, natural expiry only).

The armor card publishes `combat.stacks`, `combat.stacks_max`, `combat.stacks_set`,
`combat.stacks_symbol`, `combat.stacks_decay_tenths`, `combat.stacks_peak`,
`combat.stacks_full_seconds`, `combat.ferocity`, `combat.ferocity_base` and
`combat.ferocity_bonus`. Rules can use `combat.stacks_full` (`set`, `max`),
`combat.stacks_dropping` (`set`, `seconds`) and `combat.stacks_lost` (`set`, `from`)
even when local alerts are off.

[Special mobs](combat-fishing.md#runic-and-corrupted-mobs-583-combatspecial_mobs) publishes
`combat.runic_near`, `combat.corrupted_near`, `combat.special_nearest`, `combat.special_distance`,
`combat.runic_kills`, `combat.corrupted_kills` and `combat.runes_dropped`. Rules can use
`combat.special_spotted`, `combat.special_killed` and `combat.rune_drop`.

Carries publish `carry.open` (orders not finished) and `carry.left` (carries left), absent without an open order.
The triggers `carry.counted` (`type`, `done`, `wanted`) and `carry.finished` (`type`, `wanted`) never name a customer.

Player tags publish `combat.player_tags_count` for saved entries and `combat.player_tags_nearby`
for the nearest 30 tagged players in view. Use `/sbu widget add Tagged {combat.player_tags_names}`
for their comma-separated names, nearest first. Empty values disappear.

[Shuriken marks](combat-fishing.md#shuriken-marks) publishes `combat.shurikens` while carrying
any and `combat.shuriken_tagged` for the nearest listed mob within 12 blocks. The trigger
`combat.shuriken_applied` (`name`) fires once on a newly observed change within 12 blocks.
It cannot tell who threw the shuriken. Set `combat.shuriken.names` to a comma-separated list.

[Mob types](combat-fishing.md#mob-type-names-588-combatmob_types) publishes `combat.target_types`,
`combat.target_type_ids` and `combat.target_enchant` for the current target. Use
`combat.mob_types_unknown` to check unmapped glyphs and `combat.mob_types_bad_colors` to count invalid overrides.

[Ender Nodes](combat-fishing.md#ender-nodes-786-combatender_nodes) publishes `ender_nodes.near`,
`ender_nodes.nearest`, `ender_nodes.mined`, `ender_nodes.mined_total`, `ender_nodes.per_hour`,
`ender_nodes.nests`, `ender_nodes.drops`, `ender_nodes.profit`, `ender_nodes.profit_per_hour`,
`ender_nodes.unpriced` and `ender_nodes.npc`. Rules receive `ender_nodes.found` (`x`, `y`, `z`, `distance`),
`ender_nodes.mined` (`item`, `amount`, `value` or −1 if unknown, `session`) and `ender_nodes.nest` (`session`).

[Ghosts](combat-fishing.md#ghosts-619-combatghosts) publishes `ghosts.in_mist`, `ghosts.kill_source`,
`ghosts.bestiary_kills`, `ghosts.bestiary_level`, `ghosts.kills`, `ghosts.kills_total`, `ghosts.since_sorrow`,
`ghosts.sorrows`, `ghosts.drops`, `ghosts.coins`, `ghosts.profit`, `ghosts.profit_unpriced`,
`ghosts.average_magic_find`, `ghosts.best_kill_combo`, `ghosts.kills_per_hour`, `ghosts.coins_per_hour`,
`ghosts.profit_per_hour` and `ghosts.combat_xp_per_hour`. Rules receive `ghosts.drop` (`item`,
`kills_since_sorrow`, optional `value` and `mf`), `ghosts.sorrow` (`kills_since_previous`),
`ghosts.bag_of_cash` (no fields) and `ghosts.kill_combo_ended` (`combo`, `best`).

[Bestiary](combat-fishing.md#bestiary-654-combatbestiary) publishes focus, pace, closest tier, family totals and milestone under `bestiary.*` and fires `bestiary.tier_up` and `bestiary.near`.

[Summons](combat-fishing.md#summons-632-combatsummons) publishes `summons.count`,
`summons.lowest_percent`, `summons.lowest` (for example “Tank Zombie 18%”),
`summons.total_health`, `summons.souls`, `summons.deaths` this session and `summons.mana`
for the last spawn. Rules receive `summons.low` (`name`, `percent`, `max_health`),
`summons.died` (`name`, `max_health`, `valuable`), `summons.spawned` (`name`, `mana`)
and `summons.gone` (`name`, `reason` of `despawned`, `recalled` or `lost`).

[Cocoons](combat-fishing.md#cocoons-combatcocoon) publishes `cocoon.count`, `cocoon.last_name`,
`cocoon.session`, `cocoon.hatch_seconds`, `cocoon.texture`, `cocoon.rare` and the six-second `cocoon.slayer`
flag. Rules receive `cocoon.caught` (`name`), `cocoon.slayer` and `cocoon.hatched` (`name`, `seconds`).

[Barn fishing timer](combat-fishing.md#barn-fishing-timer-480-fishingbarn_timer) publishes
`fishing.barn_own`, `fishing.barn_nearby`, `fishing.barn_cap`, `fishing.barn_at_cap`,
`fishing.barn_seconds`, `fishing.barn_despawn_seconds`, `fishing.barn_last_cycle_seconds`,
`fishing.barn_last_cleared` and `fishing.barn_cycles`. Rules can use `fishing.barn_alarm`
and `fishing.barn_cleared`.

[Lava view](combat-fishing.md#lava-view-fishinglava_view) publishes `fishing.lava_view_active`,
`fishing.lava_view_available` (liquid hook) and `fishing.lava_view_fog_available` (fog hook).

[Golden Fish timer](combat-fishing.md#golden-fish-timer-fishinggolden_fish-517) publishes
`fishing.golden_state`, `fishing.golden_seconds`, `fishing.golden_earliest_in`, `fishing.golden_latest_in`,
`fishing.golden_window_share`, `fishing.golden_cast_left`, `fishing.golden_hooks`, `fishing.golden_despawn_in`,
`fishing.golden_eligible`, `fishing.golden_problem`, `fishing.golden_caught`, `fishing.golden_last_wait`
and `fishing.golden_average_wait`. Rules can use `fishing.golden_window`, `fishing.golden_spawned`,
`fishing.golden_weak`, `fishing.golden_ended` and `fishing.golden_lost`.

[Arachne (#639)](combat-fishing.md#arachne-639-combatarachne)

Under `arachne.`, widgets can read `state` (summoning, alive, brood, down or bored, absent at idle),
`kind` (calling or crystal when known), `runic`, `countdown_seconds` (upper bound),
`countdown_min_seconds`, `hp`, `max_hp`, `percent`, `brood_left`, `fight_seconds`, `despawn_seconds`,
`last_seconds`, `best_seconds`, `damage`, `position`, `venom`, `keepers_near`, `keeper_distance`
(rounded blocks) and `keeper_kills` (session).

Rules receive `arachne.summoning` (`kind`, `seconds`, `exact`), `arachne.started` (`kind`, `runic`),
`arachne.brood` (`threshold`), `arachne.returned`, `arachne.down` (`kind`, `seconds`, `best`, `new_best`,
`start_known`), `arachne.bored` (`kind`), `arachne.venom` (`source`, `damage`) and `arachne.keeper_killed`.
A trigger can report `unknown` before a kind is available. A later tag can reveal Runic after the start trigger.

[Treasure fishing](combat-fishing.md#treasure-fishing-557-fishingtreasure) publishes
`fishing.treasure_session`, `fishing.treasure_good`, `fishing.treasure_great`,
`fishing.treasure_outstanding`, `fishing.treasure_total`, `fishing.treasure_per_hour`,
`fishing.treasure_value`, `fishing.treasure_streak`, `fishing.treasure_best_streak`,
`fishing.treasure_dry`, `fishing.treasure_dry_great`, `fishing.treasure_dry_outstanding`,
`fishing.treasure_dyes`, `fishing.treasure_dry_dye`, `fishing.treasure_share` and
`fishing.treasure_last`, with triggers `fishing.treasure_catch`, `fishing.treasure_dye`,
`fishing.treasure_streak` and `fishing.treasure_dry`.

[Ready to fish](combat-fishing.md#ready-to-fish-568-fishingready_check) publishes `fishing.ready`, `fishing.ready_issues`, `fishing.bait_sack_on`, `fishing.armor_pieces` and `fishing.rod_kind`, with triggers `fishing.not_ready`, `fishing.wrong_tool` and `fishing.bait_sack_changed`.
[Moby-Duck and Salts](combat-fishing.md#moby-duck-and-salts-573-fishingmoby_duck) publishes `fishing.moby_duck_percent`, `fishing.moby_duck_seconds_left` and `fishing.moby_ducks` with trigger `fishing.moby_duck_evolved`. Moby-Duck and salt timers use the `effects.*` values and triggers.
[Charge bottles](combat-fishing.md#charge-bottles-600-fishingcharge_bottle) publishes `fishing.bottle_percent` and `fishing.bottle_kind` for the most charged empty bottle, `fishing.bottles_full` and `fishing.bottles_charging` for inventory totals, with triggers `fishing.bottle_charged` (`kind`) and `fishing.bottle_full_reminder` (`kinds`).
[Rod parts](combat-fishing.md#rod-parts-612-fishingrod_parts) publishes `fishing.rod_hook`, `fishing.rod_line`, `fishing.rod_sinker` and `fishing.rod_expertise_kills` for the held rod, with trigger `fishing.expertise_maxed` (`rod`, `kills`).
[Junk books](combat-fishing.md#junk-books-616-fishingjunk_books) publishes `fishing.junk_books` and `fishing.junk_books_value` for the inventory, with trigger `fishing.junk_book_added` (`name`, `count`, `coins` when priced).
[Thunder Sparks](combat-fishing.md#thunder-sparks-633-fishingthunder_sparks) publishes `fishing.thunder_sparks_nearby`, `fishing.thunder_spark_nearest`, `fishing.thunder_spark_oldest`, `fishing.thunder_sparks_collected`, `fishing.thunder_sparks_missed` and `fishing.thunder_spark_candidate`. Listen for `fishing.thunder_sparks_appeared` (`count`, `x`, `y`, `z`) and `fishing.thunder_spark_collected` (`total`).
[Fishing records](combat-fishing.md#fishing-records-581-fishingrecords) publishes `fishing.double_hook_streak`, `fishing.double_hook_best`, `fishing.treasure_catch_streak`, `fishing.treasure_catch_best`, `fishing.great_streak`, `fishing.great_best`, `fishing.outstanding_streak`, `fishing.outstanding_best`, `fishing.festival_sharks`, `fishing.festival_sharks_best`, `fishing.festival_great_whites`, `fishing.festival_great_whites_best`, `fishing.festival_active`, `fishing.festival_sharks_detail` with triggers `fishing.record`, `fishing.streak_ended` and `fishing.festival_ended`.

[Fishing hotspots](combat-fishing.md#fishing-hotspots-fishinghotspots) publishes `fishing.hotspot_count`, `fishing.hotspot_in`, `fishing.hotspot_bonus`, `fishing.hotspot_stat`, `fishing.hotspot_nearest_bonus`, `fishing.hotspot_nearest_distance`, `fishing.hotspot_guess_distance`, `fishing.hotspot_guess_source` and `fishing.hotspot_card`. Listen for `fishing.hotspot_seen`, `fishing.hotspot_entered` and `fishing.hotspot_gone`.

[Fishing wormholes](combat-fishing.md#fishing-wormholes-fishingwormholes) publishes `fishing.wormhole_count`, `fishing.wormhole_in`, `fishing.wormhole_distance` (metres) and `fishing.wormhole_card`. Listen for `fishing.wormhole_seen` (x, y, z, distance), `fishing.wormhole_entered` (distance) and `fishing.wormhole_closed` (no fields).
[Share key](everyday.md#share-key-everydayshare) publishes `share.label` and `share.channel` while something is waiting. Listen for `share.sent` with `owner`, `label` and `channel`.
[Party invites](everyday.md#party-invites-everydayparty_invite) publishes `party_invite.from`, `party_invite.names` and `party_invite.seconds_left`. Listen for `party_invite.received` with `player` and `again`. [Command too early](everyday.md#command-too-early-everydaycommand_retry) publishes `command_retry.command` and `command_retry.seconds_left`. [Short party commands](everyday.md#short-party-commands-everydayparty_commands) publish `party.previous_leader`.
[Fishing shares](combat-fishing.md#sharing-catches-and-spots-630-fishingshare_key) publishes `fishing.share_last` and `fishing.share_fills`. Listen for `fishing.share_filled` with `kind`, `channel` and `name`.

[Fossil Muncher](mining.md#fossil-muncher-miningfossil_muncher) uses the prefix `mining.muncher_`.
Values are `fossil`, `key` (item id), `have`, `cost`, `source` (asked or predicted), `done`,
`next` (tomorrow), `reset_seconds`, `show` and `fed_total` (days marked fed on this profile).
Unknown values are absent. Triggers use the same prefix. Listen for `request(fossil, source)`,
`ready(fossil)` once a day, `done(fossil, powder, essence)` with known fields only,
`unknown(riddle)`, `mismatch(predicted, asked)` and `reset(fossil)`. Eating hides the row
immediately and allows five seconds for the reward before firing one completion.

[Fetchur](mining.md#fetchur-582-miningfetchur) publishes `mining.fetchur_item`, `mining.fetchur_key`, `mining.fetchur_amount`, `mining.fetchur_have`, `mining.fetchur_missing`, `mining.fetchur_cost`, `mining.fetchur_source`, `mining.fetchur_done`, `mining.fetchur_riddle`, `mining.fetchur_reset_seconds`, `mining.fetchur_reward` and `mining.fetchur_show`. Triggers are `mining.fetchur_request`, `mining.fetchur_ready`, `mining.fetchur_done`, `mining.fetchur_reset`, `mining.fetchur_unknown` and `mining.fetchur_mismatch`.

[Carpet colours](mining.md#carpet-colours) starts off. Under `mining.carpets.`,
`color` accepts any dye name (default `red`). The `gray`, `light_blue` and `light_gray`
switches start on. Boolean values `mining.carpets_active` (a rule applies) and
`mining.carpets_available` (model hook working) exist while the feature runs. No triggers.

[Dark Monoliths](mining.md#dark-monoliths-miningmonolith) publishes `mining.monolith_`
values `next`, `next_distance` (straight-line metres), `checked`, `spots`, `visible`,
`hunting`, `available` and, above zero, `found_session`, `found_total`, `coins_session`
and `powder_session`. Listen for `mining.monolith_seen` (place, x, y, z),
`mining.monolith_found` (place if known, coins, powder, other) and
`mining.monolith_learned` (x, y, z). Tracker `mining_monolith` counts finds, coins,
powder and others. Under `mining.monolith.`, enabled, markers, alert and hud default
on, sound off. Set show to hunting or always, hunt_minutes to 1–60, recheck to
1–30 minutes and max to 1–14 markers. Learned spots start empty.

[Powder goals](mining.md#pin-the-next-level) use `mining.hotm` and
`mining.hotm_cost`. After visiting the tree, type `/sbu perk Mining Speed` or
`/sbu perk clear mithril`. Each profile can pin one upgrade per powder.
Keep `mining.powder` on for balance alerts and `mining.hud` for progress.

Under `mining.treasure_chests`, `quiet_discovery` and `quiet_opening` independently
mute Crystal Hollows chest cues. Both start off. The expiry ping has its own
`sound` switch.

`/sbu corpses [type]`, `/sbu fossils` and `/sbu nucleus` list your own loot with its odds, and with
`last` the last ten. `/sbu shafts [name]` lists the kinds of mineshaft you had, `/sbu ticks [speed]` the ticks for
every block of the island.

[Kind of mineshaft](mining.md#mineshaft-pity-and-cave-in-334): `mining.mineshaft_kind` and
`mining.mineshaft_kind_since`. `skyblock.mineshaft_layout` is the code itself. Listen for `mining.mineshaft_entered` (kind, since, seconds), or write names in
`mining.mineshaft.kind_alert`. `mining.nucleus_profit_bal` fires when Bal drops its pet or shard. Gems from chests and
other loot count as mined only with `mining.gem_profit.loot_gems`.

[Hollows gemstone veins](mining.md#hollows-gemstone-veins) is off by default.
Under `mining.hollows_veins`, choose `gem` (all, commission or one gem),
`range` (8–128 blocks, default 48) and `max` (1–15 labels, default 5).
`singles` starts off, `mark` as an outline in sight, `places` (faint frames where a vein can be) on. Commission mode follows open tab-list
jobs and hides labels when no gem is wanted. Filters leave learning on.

[Gem veins](mining.md#glacite-gem-veins-miningtunnel_gems) publishes `mining.tunnel_gems_known`, `mining.tunnel_gems_next`, `mining.tunnel_gems_next_distance`, `mining.tunnel_gems_wanted` and `mining.tunnel_gems_missing`. Listen for `mining.tunnel_gem_learned` and `mining.tunnel_gem_arrived`.

[Tunnels map](mining.md#glacite-tunnels-map-miningtunnels_map) publishes `mining.tunnels_map_cell`, `mining.tunnels_map_known`, `mining.tunnels_map_level`, `mining.tunnels_map_camp_distance`, `mining.tunnels_map_camp_direction` and `mining.tunnels_map_portal`.

[Pickobulus](mining.md#pickobulus-preview-miningpickobulus) publishes `mining.pickobulus_blocks` (visible count), `mining.pickobulus_ready` (boolean) and `mining.pickobulus_top` (material) while shown. `mining.pickobulus_last_predicted` and `mining.pickobulus_last_actual` keep the last matched counts on this server.

[Spread map](mining.md#spread-map-miningspread_map) publishes `mining.spread_metal` (text), `mining.spread_target` and `mining.spread_best` (counts) and `mining.spread_average_hundredths` (extra blocks per break Ã— 100 after five samples) while active.

[Zone borders](mining.md#crystal-hollows-zone-borders-miningarea_walls) publishes `mining.hollows_zone`, `mining.hollows_next`, `mining.hollows_next_distance`, `mining.hollows_next_side` and `mining.hollows_wanted`. Listen for `mining.hollows_zone_entered` and `mining.hollows_border_near`.

[Hollows map](mining.md#crystal-hollows-map-mininghollows_map) publishes `mining.hollows_map_cell`, `mining.hollows_map_explored`, `mining.hollows_map_search`, `mining.hollows_map_search_crystal` and `mining.hollows_map_search_explored`. Listen for `mining.hollows_map_search_changed` (zone, crystal, explored).

[Puzzler](mining.md#puzzler-607-miningpuzzler) publishes `mining.puzzler_x`, `mining.puzzler_y`, `mining.puzzler_z`, `mining.puzzler_offset`, `mining.puzzler_arrows`, `mining.puzzler_distance` and `mining.puzzler_active`. Listen for `mining.puzzler_clue`, `mining.puzzler_mined` and `mining.puzzler_expired`. Fire `mining.puzzler_reset` to clear the marker.

[Dwarven dailies](mining.md#dwarven-dailies-617-miningdailies) publishes `mining.king_today`, `mining.king_met_today`, `mining.king_left_seconds`, `mining.king_next_missing`, `mining.king_next_missing_seconds`, `mining.kings_met`, `mining.king_talisman`, `mining.king_show`, `mining.cult_active`, `mining.cult_seconds`, `mining.cult_meetings`, `mining.cult_show`, `mining.gourmand_left`, `mining.gourmand_yours`, `mining.gourmand_carried`, `mining.gourmand_show`, `mining.raffle_tickets`, `mining.raffle_show`. Listen for `mining.king_met`, `mining.king_new_day`, `mining.king_talisman`, `mining.cult_soon`, `mining.cult_started`, `mining.cult_attended`, `mining.don_full` and `mining.raffle_ending`. Fire `mining.kings_reset` to clear this profile's visits and talisman flag.

[Goblin Raid and Golden Goblin](mining.md#goblin-raid-and-golden-goblin-634-mininggoblins) publishes `mining.raid_active`, `mining.raid_show`, `mining.raid_zone`, `mining.raid_in_zone`, `mining.raid_left_seconds`, `mining.raid_remaining`, `mining.raid_progress`, `mining.raid_kills`, `mining.raid_kills_per_minute`, `mining.raid_goal_left`, `mining.raid_superprotectrons`, `mining.raids_session`, `mining.raid_last_kills`, `mining.goblin_own`, `mining.goblin_own_seconds`, `mining.goblin_own_distance`, `mining.goblin_own_show`. Listen for `mining.raid`, `mining.raid_goal`, `mining.raid_ending`, `mining.goblin_own` and `mining.goblin_own_gone`.

[Mineshaft markers](mining.md#mineshaft-markers-miningmineshaft_marks) publishes `mining.mineshaft_corpses_found`, `mining.mineshaft_corpses_looted`, `mining.mineshaft_corpses_total`, `mining.mineshaft_corpses_left`, `mining.mineshaft_corpse_next`, `mining.mineshaft_corpse_distance`, `mining.mineshaft_corpse_places`, `mining.mineshaft_ding_distance`, `mining.mineshaft_exit_distance` and `mining.mineshaft_ladder_confirmed`. Listen for `mining.mineshaft_corpse_found` and `mining.mineshaft_corpses_complete`.

[Corpse keys and rope](mining.md#corpse-keys-and-rope-miningshaft_supplies) publishes `mining.shaft_fetch` and `mining.shaft_keys_missing`. Listen for `mining.shaft_keys_needed` and `mining.shaft_rope`.

[Suspicious Scrap](mining.md#suspicious-scrap-601-miningscrap) publishes `mining.scrap_in_shaft`, `mining.scrap_this_shaft`, `mining.scrap_first_seconds`, `mining.scrap_mayhem`, `mining.scraps_session`, `mining.scraps_total`, `mining.scrap_per_hour`, `mining.scrap_per_hour_total`, `mining.scrap_best_first`, `mining.scrap_avg_first`, `mining.scrap_buffed_avg_first`, `mining.scrap_plain_avg_first`, `mining.scrap_shaft_share`, `mining.scrap_last_shaft`, `mining.scrap_show`, `mining.scrap_split_mayhem`. Listen for `mining.scrap_found`, `mining.scrap_mayhem` and `mining.scrap_shaft_left`. Fire `mining.scrap_reset` to clear session counters.

[Fossil excavation profit](mining.md#fossil-excavation-profit-miningfossil_profit) tracks completed digs. Under `mining.fossil_`, use `profit`, `profit_per_hour`, `profit_per_dig`, `digs`, `empty_digs`, `finds`, `dust`, `powder`, `charges_used`, `charges_avg`, `charges_left`, `progress`, `scrap_used`, `scrap_found`, `last`, `last_profit`, `top`, `unpriced`, `total`, `digs_total`, `best`, `hidden` and `show`. Listen for `mining.fossil_profit_dig`, `mining.fossil_profit_fossil` and `mining.fossil_profit_valuable`. Fire `mining.fossil_profit_reset` for a fresh session.

[Fossil solver](mining.md#fossil-solver-miningfossil_solver) publishes `mining.fossil_solver_slot`, `mining.fossil_solver_chance`, `mining.fossil_solver_finish`, `mining.fossil_solver_places`, `mining.fossil_solver_needed` and `mining.fossil_solver_fossil` during a dig. Listen for `mining.fossil_solver_found` and `mining.fossil_solver_lost`.

[Timers](everyday.md#timers-497) publish `timers.a_state`, `timers.a_name`, `timers.a_seconds`,
`timers.a_last_tenths`, `timers.a_best_tenths` and `timers.a_runs` for A, with matching keys
for B and C. Rules can use `timers.started`, `timers.paused`, `timers.finished`, `timers.warning`,
`timers.zero` and `timers.reset`. Each carries the slot and name.

[Dungeon doors and keys](dungeons.md#doors-and-keys-dungeonsdoor_keys-372) supply
`dungeon.wither_keys`, `dungeon.blood_key`, `dungeon.key_step`, `dungeon.doors_known`,
`dungeon.nearest_door`, `dungeon.nearest_door_distance` and `dungeon.nearest_door_map`. Rules can use
`dungeon.door_opened` (`door`, `player`) and `dungeon.door_near` (`door`, `has_key`).

[Chest profit](dungeons.md#chest-profit-dungeonschest_profit) publishes `dungeon.chest_best`
and `dungeon.chest_best_profit` for a positive winner, `dungeon.chest_second` for a recommended
second tier, `dungeon.chest_open_profit` while the open cost is known, and the flags
`dungeon.chest_incomplete` and `dungeon.chest_rerolled`. `dungeon.croesus_expiring` (`count`, `seconds`) fires
once before unopened Croesus runs are lost. A minimum can include partial loot.
`dungeon.chest_profit_ready` fires once when the run icons are read (`best`, `profit`, `chests`,
`floor`). Without a winner the name is empty and profit is zero. `dungeon.chest_valuable`
fires once per qualifying drop per run (`name`, `value`) when the alert threshold is positive.

[Chest reveal](dungeons.md#chest-reveal-dungeonschest_reveal) publishes
`dungeon.chest_reveal_active` (Boolean) only while revealing loot. On completion
or a manual skip, `dungeon.chest_revealed` fires once with `tier`, `best` (last
planned drop name), `value` (whole coins, zero if unknown) and `skipped` (text
`true` or `false`). Closing the menu or warping cancels the reveal silently.

[Rare rooms](dungeons.md#rare-rooms-dungeonsrare_room) publishes `dungeon.puzzles_declared`
(Long) and, after the hint, `dungeon.rare_room_possible` (String, `Trinity`).
The `dungeon.rare_room_possible` trigger carries `room`, `puzzles`, `floor` and
`seconds` even when the line is muted. `dungeon.rare_room` and the trigger
`dungeon.rare_room_found` (`room`, `type`, `floor`, `seconds`, `expected`) name the room once you are in it.

[Rare rewards](dungeons.md#rare-rewards-dungeonsrare_rewards) publishes your
`dungeon.rare_rewards_session`, `dungeon.rare_reward_last` and `dungeon.rare_reward_value_session`.
`dungeon.rare_reward` fires even when silent (`item`, `item_id`, `tier`, `floor`, `player`,
`own`, `flagged`, `value`, `count_session`). Party finds leave your per-item count unchanged.

[Spirit Leap](dungeons.md#spirit-leap-dungeonsleap-380) supplies `dungeon.leap_targets`
(ready count while open) and `dungeon.last_leap` (last target this run). Rules can use
`dungeon.leap_menu_opened` (`ready`, `dead`, `offline`) and `dungeon.leaped` (`player`,
`class`, `seconds`).

[Teammates](dungeons.md#teammates-dungeonsteammates-392) supplies `dungeon.team_size`,
`dungeon.team_alive`, `dungeon.team_dead`, `dungeon.team_low`, `dungeon.team_lowest`,
`dungeon.team_lowest_percent`, `dungeon.team_deaths`, `dungeon.team_missing_classes`,
`dungeon.team_my_class`, `dungeon.team_mage_reduction` (percent off a Mage's cooldowns, for you as Mage) and the HUD view `dungeon.team_card`. Rules can use
`dungeon.teammate_low` (`player`, `class`, `health`, `percent`), `dungeon.teammate_died`
(`player`, `class`, `deaths`, `seconds`, `self`) and `dungeon.teammate_revived`
(`player`, `class`, `by`, `dead_seconds`, `self`).

[Kuudra splits](dungeons.md#kuudra-splits-dungeonskuudra_splits) publishes `kuudra.split`, `kuudra.split_seconds`, `kuudra.split_delta`,
`kuudra.run_seconds`, `kuudra.run_pace`, `kuudra.run_lag`, `kuudra.run_best`, `kuudra.sum_of_best` and
`kuudra.last_run_seconds`, and fires `kuudra.split` and `kuudra.run_done`.

[Kuudra history](dungeons.md#kuudra-history-dungeonskuudra_records) publishes `kuudra.records_tier`,
`kuudra.records_runs`, `kuudra.records_today`, `kuudra.records_best`, `kuudra.records_typical`,
`kuudra.records_last`, `kuudra.records_unfinished` and `kuudra.records_chest`. It fires
`kuudra.run_recorded`, `kuudra.run_unfinished` and `kuudra.paid_chest`.

[Tick timers](dungeons.md#tick-timers-dungeonstick_timers-issue) supplies `dungeon.tick_phase`,
`dungeon.tick_next`, `dungeon.tick_count`, `dungeon.tick_cycles`, `dungeon.tick_lightning`,
`dungeon.tick_pillar`, `dungeon.tick_crushes`, `dungeon.tick_lag`,
`dungeon.tick_lag_run` and `dungeon.tick_source`. Rules can use `dungeon.tick_phase_start`,
`dungeon.tick_countdown_done`, `dungeon.tick_cycle`, `dungeon.tick_storm` and `dungeon.tick_phase_end`.

[Spring Boots](dungeons.md#spring-boots-dungeonsspring_boots) supplies `dungeon.spring_charging`,
`dungeon.spring_steps`, `dungeon.spring_height`, `dungeon.spring_ready`, `dungeon.spring_last_jump`
and `dungeon.spring_window`. Rules can use `dungeon.spring_ready`, `dungeon.spring_jump`
and `dungeon.spring_record`.

[Next dungeon](dungeons.md#next-dungeon) publishes `dungeon.next_run_seconds` (Long)
while waiting anywhere on SkyBlock. `dungeon.entered` carries `own` and `master` (Boolean)
and `floor` (text such as `Floor I`). `dungeon.next_run_ready` fires once on active expiry.

[Spirit Bear](dungeons.md#spirit-bear) publishes `dungeon.bear_state` (`kills`, `spawning`,
`up`), `dungeon.bear_kills` and, with a known floor, `dungeon.bear_needed` (both Long)
during the fight. `dungeon.bear_seconds` (Double) exists only while spawning.
`dungeon.bear_called` carries `seconds` and `count`. `dungeon.bear_spawned` carries
`count`. Both count bears from one in the current fight.

[Terracotta timer](dungeons.md#terracotta-timer) supplies `dungeon.terracotta_seconds`,
`dungeon.terracotta_left` (estimated), `dungeon.terracotta_waiting` and `dungeon.terracotta_next`
(seconds until the next return). Rules can use `dungeon.terracotta_start` (`floor`),
`dungeon.terracotta_respawn` (`waiting`) and `dungeon.terracotta_end`
(`floor`, `seconds`, `ticks`, `respawns`, `source`).

[Guardians](dungeons.md#guardians-dungeonsguardians-770) puts the four percentages or short
health readings on one row because HUD cards hold two lines. Custom widgets can use full
`dungeon.guardian_<kind>_health` and `dungeon.guardian_<kind>_percent` for `healthy`,
`reinforced`, `laser` and `chaos`. Under `dungeon.guardians_` use `health`, `max`, `percent`,
`known`, `alive`, `lowest`, `highest`, `spread`, `ready`, `window_tenths` and `revives`.
`dungeon.professor_health` and `dungeon.professor_percent` follow. Rules can use
`dungeon.guardians_start`, `dungeon.guardian_down`, `dungeon.guardian_revived`,
`dungeon.guardian_ahead`, `dungeon.guardians_ready` and `dungeon.guardians_done`.

[Class milestones](dungeons.md#class-milestones-dungeonsclass_milestone-782) supplies
`dungeon.milestone`, `dungeon.milestone_class`, `dungeon.milestone_next`,
`dungeon.milestone_amount`, `dungeon.milestone_chest`, `dungeon.milestone_full_xp`,
`dungeon.team_damage`, `dungeon.team_healing`, `dungeon.my_damage`, `dungeon.my_healing`
and `dungeon.my_share` (percent). Rules can use `dungeon.milestone_reached`,
`dungeon.milestone_short` and `dungeon.milestone_summary`.

Terminal times supplies `dungeon.term_last`, `dungeon.term_seconds`, `dungeon.term_ticks`, `dungeon.term_best`, `dungeon.term_delta`, `dungeon.term_mine`, `dungeon.term_section` and `dungeon.term_section_seconds`. Rules can use `dungeon.term_done` and `dungeon.term_section_done`.

Terminal practice supplies `dungeon.practice_open`, `dungeon.practice_last`, `dungeon.practice_seconds`, `dungeon.practice_misses` and `dungeon.practice_best_` followed by `order`, `panes`, `starts_with`, `color`, `same_color`, `melody` or `section`. Triggers are `dungeons.term_practice_open`, `dungeon.practice_done` and `dungeon.practice_best` (improvements only).

Goldor tasks supplies `dungeon.p3_section`, `dungeon.p3_done`, `dungeon.p3_total`, `dungeon.p3_left`, `dungeon.p3_terminals_left`, `dungeon.p3_levers_left`, `dungeon.p3_device_done`, `dungeon.p3_gate`, `dungeon.p3_state`, `dungeon.p3_nearest`, `dungeon.p3_nearest_name` and `dungeon.p3_nearest_distance`. Rules can use `dungeon.p3_task_done`, `dungeon.p3_last_task`, `dungeon.p3_gate_destroyed`, `dungeon.p3_section_done` and `dungeon.p3_phase_done`.

Devices supplies `dungeon.device_at`, `dungeon.device_state`, `dungeon.target_hits`, `dungeon.target_up` and `dungeon.lights_left`. Rules can use `dungeon.target_hit` (hits, seconds), `dungeon.device_done` (device, by_you, how, seconds, hits for Target Practice) and `dungeon.device_reset` (device, hits).
King relics supplies `dungeon.relic_spawn_ticks`, `dungeon.relic_current`, `dungeon.relic_seconds`, `dungeon.relic_last`, `dungeon.relic_last_seconds`, `dungeon.relic_last_ticks`, `dungeon.relic_best` and `dungeon.relic_delta`. Rules can use `dungeon.relic_picked`, `dungeon.relic_placed` and `dungeon.relic_lost`.

[Clean dungeon view](dungeons.md#clean-dungeon-view-dungeonscleanup) publishes `dungeons.cleanup_active` (Boolean, any limit requested), `dungeons.cleanup_hidden` (Long, props and splashes hidden since startup), `dungeons.cleanup_end` (Boolean, clean end running) and `dungeons.cleanup_available` (Boolean, entity hook working). These refresh every second. `dungeons.boss_defeated` (Boolean) turns true at the floor’s death cue or run summary even with clean end off and resets on transfer. All clear on stop.

[Blessings](dungeons.md#blessings-dungeonsblessings) supplies `dungeon.blessing_power`, `dungeon.blessing_time`, `dungeon.blessing_life`, `dungeon.blessing_stone`, `dungeon.blessing_wisdom`, `dungeon.blessings` and `dungeon.blessings_estimate`. Rules can use `dungeon.blessing_gained` (`type`, `level`, `total`, `player`, `source`).

[Lottery](foraging.md#lottery) publishes these values under `foraging.`.
`lottery_state` and `beekeeper_state` are active, stale, off, locked or unknown.
While active, read `lottery` and `beekeeper` for display text, `lottery_left` for seconds,
`lottery_kind` for sweep, fig, mangrove, helix or unknown and `beekeeper_kind` for refill,
critter_speed, honeycomb, second_critter or unknown. `lottery_here` marks a useful roll.
`lottery_show` marks an active or stale row enabled on a foraging island.
`foraging.lottery_changed` fires on a new day or kind with `kind`, `text`, `here`
and `source` (chat or menu).

[Honeyhives](foraging.md#honeyhives-589) publishes these values under `foraging.`
for widgets and rules — `honeyhives_known`, `honeyhives_ready`, `honeyhives_unknown`,
`honeyhive_next_ready`, `honeyhive_all_ready`, `honeyhive_nearest_ready`,
`honeyhive_refill`, `beekeeper_refill_fast`, `honeyhives_looted`, `queen_bee_procs`
and `honeyhive_scan`. Triggers use the same prefix with `honeyhive_looted`,
`honeyhive_ready`, `queen_bee` and `beekeeper_buff`.

[Queen Ant](foraging.md#queen-ant-611-foragingqueen_ant) publishes `queen_ant_active`,
`queen_ant_distance`, `queen_ant_direction`, `queen_ant_health`, `anthills_session`
and `queen_ants_session` under `foraging.`. Triggers use the same prefix with
`anthill_destroyed`, `queen_ant_found` (distance, seconds_after, health when shown),
`queen_ant_missed`, `queen_ant_killed` (seconds) and `queen_ant_lost`.

Fishing notices publish `fishing.night` only with a readable sidebar clock.
`fishing.bucket_returned` supplies `bucket` on every matching pickup, even after a warp.
`fishing.light_changed` supplies `phase` (Day or Night) only while fishing. Turning off
the individual reminders leaves both triggers available.
`fishing.killed` supplies `name`, `creature`, `species` and `rarity` when a sea creature killed you, and
`fishing.worm_the_fish` fires once per Worm the Fish near you while you hold a Dirt Rod.

[Quiet fishing sounds](combat-fishing.md#quiet-fishing-sounds-fishingmute) supplies these widget and rule values while enabled on SkyBlock.

| Value | Meaning |
| --- | --- |
| `fishing.mute_available` | Playback hook works |
| `fishing.mute_active` | Hook works and at least one filter applies |
| `fishing.muted` | Plays stopped this session, including repeats removed by thinning |
| `fishing.muted_total` | Plays stopped across sessions on this profile |

[Phantom sounds](foraging.md#phantom-sounds-621-foragingphantoms) publishes
`phantoms.active` (rules in force), `phantoms.available` (working playback hook),
`phantoms.quieted` (plays stopped this session) and `phantoms.quieted_total`
(profile total) for widgets and rules.

[Floor Drops](foraging.md#floor-drops-foragingfloor_drops) publishes `floor_drops_nearby`,
`floor_drop_distance` (nearest), `floor_drops_found_session` and `floor_drops_available`
under `foraging.`. Triggers use the same prefix with `floor_drop_seen` (x, y, z and
distance when known) and `floor_drop_found` (shard).

[Critter Capsules](foraging.md#critter-capsules-foragingcapsule) publishes `capsule_target`,
`capsule_seconds_left`, `capsule_throw`, `capsule_state`, `capsule_marked`, `capsules_left`,
`capsules_masterful_left`, `capsule_thrown_session`, `capsule_caught_session`,
`capsule_escaped_session` and `capsule_catch_rate` under `foraging.` and fires
`capsule_thrown`, `capsule_caught`, `capsule_escaped` and `capsules_low` under the same prefix.

[Clean tree view](foraging.md#clean-tree-view-foragingclean_trees) publishes
`foraging.clean_trees_active` (Boolean, a switch applies here), `foraging.clean_trees_hidden`
(Long, displays hidden since startup, including ghosts), `foraging.clean_trees_trail_hidden`
(Long, spark packets hidden since startup) and `foraging.clean_trees_available` (Boolean, entity hook working).
The independent `ghost_logs` and `axe_trail` switches default on. Only `axe_trail` applies in The Park.

[Plants](foraging.md#plants-638-foragingplants) publishes `plants_nearby`, `lushlilacs_nearby`,
`sea_lumies_nearby` and `veilshrooms_nearby` under `foraging.` for the marks shown.
`plant_distance` is the nearest distance to one decimal and absent with no marks.
`plants_picked_session` counts confirmed picks since activation. `plants_available` reports
placed scan support and `plant_counts_available` reports count support, false with unknown
Sea Lumies counts. `plant_seen` fires once per position per island visit (kind, x, y, z,
count when known). `plant_picked` carries kind and amount when the count drop is known.

[Desert Temple](foraging.md#desert-temple-foragingdesert_temple) publishes `temple_order`,
`temple_next`, `temple_pressed`, `temple_ties`, `temple_other_glass` and `temple_open` under
`foraging.`. Its triggers are `temple_wrong` (expected, pressed), `temple_done` (presses)
and `temple_open` (seconds when known) under the same prefix.

Park access quests publish `foraging.quest_` values name, index, npc, area, item, have, need, ready, objective, done_count and card. Rules can use `foraging.quest_gate`, `foraging.quest_ready` and `foraging.quest_done`.

[Forest Temple terracotta](foraging.md#forest-temple-terracotta-foragingterracotta)
publishes `foraging.terracotta_available` (Boolean) in reach. Complete boards also publish
`foraging.terracotta_left` (wrong blocks, Long), `foraging.terracotta_clicks` (Long) and
`foraging.terracotta_solved` (Boolean). `foraging.terracotta_done` fires on a new match
with `seconds` since the first complete unsolved read of that run.

[Dying mobs](performance.md#dying-mobs-performancedead) publishes `performance.dead_active`
(area rule applies) and `performance.dead_available` (render hooks available) as Booleans.
`performance.dead_hidden` counts deaths skipped since startup and `performance.dead_kept`
counts nearby protected IDs. Both counts are Long values.

[Stale entities](performance.md#stale-entities-performancestale) publishes Booleans
`performance.stale_active` (any check selected) and `performance.stale_available` (hook ready).
The Long values `performance.stale_hidden` and `performance.stale_now` count entities hidden
since startup and tags and models hidden at the last scan respectively. The latter is absent
at zero. Try `/sbu widget add Stale {performance.stale_hidden}`.

[World clutter](performance.md#world-clutter-performanceclutter) publishes three Booleans.
`performance.clutter_active` means a switch applies here, `performance.clutter_available`
reports the shared render hooks and `performance.clutter_flash_available` reports the
sky flash hook. `performance.clutter_hidden` (Long) counts skipped entities and flashes
since startup.

`items.head_size_available` is true once both slot icon hooks have fired successfully.

`performance.hud_fixes_available` (Boolean) reports both vanilla HUD mixins while enabled. No trigger.
`performance.held_item_available` (Boolean) reports both first-person drawing hooks while enabled. Hold a tool first. No trigger.

`performance.smooth_teleport_available` (Boolean) reports whether the packet and camera
hooks are working while Smooth teleport is enabled on SkyBlock.

[Dropped item size](performance.md#dropped-item-size-performancedrop_size) publishes
two Booleans. `performance.drop_size_active` means some size differs from 100%.
`performance.drop_size_available` reports hook health. There is no trigger.

[Fire overlay](performance.md#fire-overlay-performancefire) publishes three Booleans.
`performance.fire_active` means the settings apply here, `performance.fire_available`
reports the overlay hook and `performance.fire_burning` tracks whether you are on fire.
To keep a warning when hiding the flames, use
`/sbu widget add Burning {performance.fire_burning}`.

[Full bright](performance.md#full-bright-performancefull_bright) starts off and has a key in Controls.
`performance.full_bright.strength` (10 to 100, default 100) is the least light anywhere.

[Frost overlay](performance.md#frost-overlay-performancefrost) starts off. `performance.frost.opacity` (0 to 100,
default 0) is what stays of the ice on the screen, `performance.frost.where` is `everywhere` or `safari`.

[Smart skip](performance.md#smart-skip-performancesmart_skip) publishes
`performance.smart_skip_available` (Boolean, hook health) and `performance.smart_skip_entities`
(Long, armor stands skipped per frame).

[Sludge crowds](performance.md#sludge-crowds-performancesludge) publishes
`performance.sludge_active` (Boolean, crowd gate open), `performance.sludge_available`
(Boolean, render hook working), `performance.sludge_near` (Long, confirmed bodies counted)
and `performance.sludge_hidden` (Long, bodies hidden by this feature, absent at zero).
No built-in card, triggers, alerts or sounds.

[Sky](performance.md#sky) publishes three Booleans. `performance.sky_clouds_hidden` and
`performance.sky_darkened` indicate the rules selected here. `performance.sky_available`
means both hooks report healthy.

[Night Vision](performance.md#night-vision-performancenight_vision) publishes
`performance.night_vision_active` (rule applies here) and `performance.night_vision_available`
(hook health) as Booleans. The Long `performance.night_vision_strength` gives the drawn
percentage and disappears when the effect or rule ends. Try
`/sbu widget add NV {performance.night_vision_strength}%`.

[Player armor](performance.md#player-armor-performancearmor) publishes two Booleans
and a Long. `performance.armor_active` means the rule applies here,
`performance.armor_available` reports the armor layer hook and
`performance.armor_players` counts loaded players covered last tick, including self when selected.

[Thin whip trails](performance.md#thin-whip-trails-performancewhip_trails) starts off.
Set `performance.whip_trails.weapon` to `both` (default), `flay` or `whip` and
`performance.whip_trails.distance` to 1–64 blocks (default 16). Changes reset the
line history immediately. Includes your own trails. Check `/sbu diagnostics` for the count.

[Stereo Pants](performance.md#stereo-pants-performancestereo) publishes hook health
`performance.stereo_available` (Boolean) and stopped plays `performance.stereo_muted`
(session) and `performance.stereo_muted_total` (profile), both Long. Values refresh
every 20 ticks. No triggers or wearer details. Configure `who`, `range` and `glass`
under `performance.stereo.`.

[Status icons](performance.md#status-icons-performancestatus_icons) publishes
`performance.status_icons_active` and `performance.status_icons_available` (Boolean)
for the configured filter and HUD hook. `performance.status_icons_shown` and
`performance.status_icons_hidden` (Long) count HUD icons kept and filtered.
Both read zero with Tooltip, tab, scoreboard → Potion effects off.
Try `/sbu widget add Icons {performance.status_icons_shown}`.

[Kloon terminals](combat-fishing.md#kloon-terminals-worldrift_kloon) supplies
`world.kloon_rows_aligned` (Long during hacking), `world.kloon_done` (positive Long)
and `world.kloon_visor` (Boolean). With the visor, `world.kloon_left` counts remaining
terminals (Long). A known destination adds `world.kloon_next` (String) and
`world.kloon_next_distance` (Double, metres).

Agaricus Cap supplies `rift.agaricus_ready` (Long, number of red caps while tracking)
and `rift.agaricus_next_seconds` (Long, earliest positive estimate rounded up, absent
while learning or when no countdown remains).

Wilted Berberis supplies `world.berberis_active` (Boolean), `world.berberis_gathered`
(positive Long), `world.berberis_per_hour` (measured Double), `world.berberis_target`
(one-based Long), `world.berberis_spots` (Long) and `world.berberis_distance`
(Double, metres, updates on changes of at least 0.5 m).

Splatter hearts supplies `world.rift_hearts_visible`, cleared when none is in sight.

The Motes orbs feature supplies `world.rift_orbs_visible` (whole count) and
`world.rift_orb_nearest` (decimal blocks). Both clear when none are in sight.

Timite mining supplies `world.timite_` values `active`, `evolving`, `at_target` (Boolean),
`youngite`, `timite`, `obsolite`, `motes`, `highlite`, `motes_per_hour`, `ores_per_hour`,
`evolve_left_tenths`, `expiring`, `next_expiry` (seconds), `timite_ms` and `obsolite_ms`
(Long). Zero totals and unmeasured rates are absent.

Punchcard and Craft Room supply `world.punch_count`, `world.punch_max`, `world.punch_seconds`, `world.punch_left_here` and `world.craft_mobs` (Long), `world.punch_full` (Boolean) and `world.punch_card` (HUD record).

### Rules

```
/sbu rule add chim trigger drop.rare if item contains "Chimera" do title "{item} #{total} after {since_seconds:time}" sound rare
/sbu rule add drop chat "RARE DROP" do title "{message}" sound bell
/sbu rule add fish matches "^You caught a (?<fish>.+)!$" if skyblock.area == "Crimson Isle" do chat "Fish: {fish}"
/sbu rule add jacob trigger event.starting_soon if event == "jacobs_contest" do title "Jacob in {seconds:time}" cooldown 60
/sbu rule add pet matches "^Autopet equipped your (?<pet>.+)!" do hide bar "{pet}"
/sbu rule add loot chat "RARE DROP" do toast "{message}" cooldown 5
/sbu rule add quiet chat "has joined your party" do hide
/sbu rule add short matches "^You caught a (?<fish>.+)!$" do replace "Fish: {fish}"
/sbu rule list | remove <name> | on <name> | off <name>
```

The `garden.trap_bait_wrong` trigger supplies `bait`, `target_pest` and `advice` once per trap opening if the loaded bait misses your target.

The `garden.desk_pests_seen` trigger supplies `pests`, `plots`, `top` (empty if none) and `mismatch`
once per Configure Plots opening when pests appear or the tab and menu disagree.

`garden.pest_kill` supplies `pest` and loot `value` so far. `garden.pest_drop` supplies `pest`, `item`, `count`, `value` and `rare`. `garden.pest_valuable_drop` supplies the same fields except `rare`. Fire `garden.pest_profit_reset` to clear the session and retain the profile total.

Use [Garden event values](garden.md#crop-fever-and-harvest-feast-farm-events) such as `garden.fever_seconds_left` and `garden.feast_next` in widgets and `garden.fever_start`, `garden.fever_end`, `garden.fever_drop` and `garden.feast_read` as rule triggers.

The `calculator.applied` trigger supplies `where` (`chat` or `sign`), `expression` without the prefix and numeric `result`.

Vanquisher rules receive `vanquisher.spawned` (`owner`, `distance`, `approximate`, `kills_since`), `vanquisher.killed` (`owner`, `seconds_alive`), `vanquisher.gone` (`owner`, `seconds_seen`), `vanquisher.share_filled` (`owner`, `channel`) and `vanquisher.share_received` (`sender`, `channel`, `distance`), all without coordinates.

Crimson errands publish `combat.crimson_npcs_` values `open`, `list`, `npc`, `item`, `item_id`, `held`, `sacks`, `phase` and `cost` when known. Rules receive `combat.crimson_npc_asked` (`npc`, `item`, `held`, `sacks` with −1 for unknown, `phone`), `combat.crimson_npc_ready` and `combat.crimson_npc_given` (both `npc`, `item`). Given is inferred from item loss on the isle.

Rescue missions fire `combat.rescue_start` (faction, tier, source), `combat.rescue_caught`
(stop, caught), `combat.rescue_failed` (reason), `combat.rescue_done` (faction, tier, seconds,
caught) and `combat.rescue_learned` (faction, tier, stops, how).

Under `combat.matriarch_`, Matriarch publishes `in_belly`, `piles`, `pile_source`, `belly_seconds`, `state`, `ready_in`, `pearls_today`, `pearls_session` and `value_session` when known and fires `entered`, `pearl`, `bonus`, `done`, `died` and `ready`.

`combat.atom_nearest` (String, e.g. `Exe`) and `combat.atom_distance` (Double, blocks to one decimal) are absent beyond six blocks. Head reads lack a line-of-sight check, so there are no counts or triggers.

Dojo values use the prefix `combat.dojo_`. Numeric zero and unknown readings are absent.

| Value suffix | Type and availability |
| --- | --- |
| `test`, `rank` | String during the current test |
| `points`, `to_next_rank`, `time_seconds`, `quest_goal`, `best` | Long during the current test. Goal and best are points. |
| `total`, `to_next_belt`, `belt` | Long, Long, String from the profile's last complete Challenges menu in the Dojo |
| `card`, `recent` | Element while visible, Boolean true during the result window |

| Trigger | Fields |
| --- | --- |
| `combat.dojo_test_started` | test, difficulty (empty until known) |
| `combat.dojo_test_ended` | test, result (completed/failed/abandoned), points, rank, best (Boolean) |
| `combat.dojo_rank_up` | test, rank, points, quest (Boolean) |
| `combat.dojo_belt_changed` | belt, total (menu increase after a test, first reading silent) |

Trevor fires `combat.trevor_start` (rarity, zone), `combat.trevor_seen` (rarity, animal, distance),
`combat.trevor_end` (rarity, zone, how, pelts, seconds) and `combat.trevor_ready`.
A hunt recovered from the tab or sidebar skips start and ready notifications.

**Glowing Mushrooms** uses `world.glowing_mushrooms.enabled` (on), `.range` (24 blocks, 8–32)
and `.filled` (off). Only while outlines are visible, widgets can read `world.mushrooms_visible`
(count) and `world.mushrooms_nearest` (blocks). `world.mushroom_found` supplies `x`, `y`, `z`
and `distance` once per candidate, even when it briefly goes behind a rock.

**Ubik's Cube** uses `world.rift_ubik.enabled`, `.row` and `.ready_line` (all on).
The row uses the existing Rift card. After first use, widgets anywhere can read
`world.ubik_ready`, `world.ubik_exact` and `world.ubik_left_seconds` (minute updates,
then seconds in the final minute, zero when ready). Rules can listen for
`world.ubik_started` with `seconds` and `exact`, or `world.ubik_ready` at expiry.

Barn clues publishes `world.treasure_place`, `world.treasure_target`, `world.treasure_distance`, `world.hiker_food`, `world.hiker_carried` and `world.barn_card`, and fires `world.treasure_hint` (place, known), `world.treasure_arrived` (place) and `world.hiker_wants` (food, reminder, carried).

Dragon rules receive `dragon.spawned` (`kind`, `my_eyes`, `eyes_total`, `late`), `dragon.superior` (`my_eyes`, `since_last`, `late`), `dragon.eye_placed` (`player`, `eyes`, `mine`) and `dragon.down` (`kind`, `seconds_alive`).
Draconic Altar publishes session `combat.sacrifice_count`, `combat.sacrifice_essence` and
`combat.sacrifice_net`, plus `combat.sacrifice_last_net` for the latest result. Unknown nets
are absent. `combat.sacrifice` fires once with `item`, `essence` and, when priced, `net` before
bonus loot. `combat.sacrifice_bonus` fires with `item` and `amount`. Linked bonuses update the
values without repeating the sacrifice trigger. Show net affects the card only.

Dragon profit publishes [fight, last result, profit and record values](combat-fishing.md#dragon-profit-combatdragon_profit) under `dragon.` and fires `dragon.result`, `dragon.loot` and `dragon.profit`.
Protector rules receive `protector.stage` (`stage`, `location`, `source`), `protector.rising` (`location`, `x`, `z`, `distance` when known), `protector.spawned` (`location`) and `protector.down` (`place`, `damage`, `zealots`, `weight`, `seconds_alive`).
Broodmother rules receive `broodmother.stage` (`stage`, `previous`, `exact`, `source`), `broodmother.soon` (`earliest`, `latest`, `precise`), `broodmother.slain` (`seconds_alive`, `near`) and `broodmother.arrived` (`stage`, `earliest`, `latest`, `restored`).

- **When**: `chat "text"` (contains, any case), `matches "regex"` (named and numbered groups
  become `{name}`, `{1}`), or `trigger <name>`. In chat rules `{message}` is the whole line.
  A pattern that takes too long on a line (such as `(.*)(.*)(.*)(.*)x`) rests until it is changed or the game
  restarts, and one chat line says so; the rule stays saved.
- **If** (optional): a condition over values and the trigger's fields: `== != < <= > >=`,
  `contains`, `and`, `or`, `not`, brackets, numbers, `"text"`, `true`, `false`.
- **Do**: `title "text"`, `chat "text"`, `sound <cue>|game:<id>|file:<name>|none [volume] [pitch]`, `cooldown <seconds>`,
  `bar "text"` (three seconds above the action bar), `toast "text"` (five seconds with the
  rule name as heading), `heading "text"` and `icon <item id>` for that card, `for <seconds>` (1 to 30, how
  long the texts stay),
  and for chat rules `hide` (the line is not shown) or `replace "text"` (shown as this text
  instead). Hidden and replaced lines still reach every feature and the other rules; only what you
  see changes. A rule can hide a line and still play a sound for it.

For example, use `sound file:"rare drop.ogg" 70%` after `do`.

### Sounds

See [Sounds](everyday.md#sounds-551-everydaysounds) for files, previews and routing. `/sbu sound` opens the picker.
Use `everyday.sounds.enabled`, `.mode`, `.volume`, `.ping`, `.level_up`, `.bell`, `.rare`,
`.huge`, `.mob`, `.coins`, `.warning`, `.routes` and `.warn_missing` under the same prefix.

### Command keys

For Diana, bind Command key 1 in Controls and use
`/sbu key set 1 warp {diana.route_warp}` on a key without other conditions.
One press sends at most one warp. The value clears on landing and a missing
value sends nothing. No repeats or retries.

The [Share key](everyday.md#share-key-everydayshare) sends the line on its card. The two fishing share keys open chat for a local fill and never send. Review the draft before pressing Enter again.

Bind Command key 1 through 10 in Options → Controls → Skyblock Ultimate. Each press
checks up to eight conditions in order and sends only the first match. If none matches,
the command saved by `set` runs instead. Existing keys keep that command as their
**otherwise** without any setup. A leading slash is optional.

```
/sbu key
/sbu key list
/sbu key set <n> <command>
/sbu key when <n> <condition> do <command>
/sbu key remove <n> <i>
/sbu key move <n> <position> <new position>
/sbu key test <n>
/sbu key combo <n> <keys|off>
/sbu key edit
/sbu key clear <n>
/sbu key share [n ...]
/sbu key import            (the keys you copied)
/sbu key import <string>
/sbu key import confirm
/sbu key import cancel
```

**The editor.** `/sbu key edit`, or **Keys** in the settings, opens all ten keys on one page: the
command, a combination and up to eight conditions, each checked as you type. The Controls screen
still owns the plain key.

**Combinations and sequences.** `/sbu key combo 1 ctrl+g` or `/sbu key combo 2 shift+r t` works beside
the plain key. A combination has one to three presses, each with Ctrl, Shift or Alt if you like. One
key without a modifier belongs in Controls and is refused, like Escape and the left and right mouse
buttons. In the editor, click **Press keys** and press the keys.

- The whole combination counts as one press and sends at most one command, through the same gap.
- The combination with the most modifiers wins, then the lowest key. When one is the start of
  another, the shorter runs at once and the editor names the key that blocks the longer.
- The next press of a sequence must follow within `keybinds.sequence_ms` (800, 200 to 3000).
- The press that completes it does not reach the game, so `alt+e` leaves the inventory closed. The
  earlier presses of a sequence do reach it.
- Nothing runs with a screen open, on a held key or by waiting. Shares leave combinations out.

Put a value or alias in braces after the command name, such as `plottp {plot}`.
The key fills it at press time. Both `list` and `test` preview the result.
A missing or unsafe argument stops the chosen command without trying another.
Shared keys may fill values only for `plottp`, `warp` and `viewrecipe`.
Local keys can use them with any command.

To warp to Workshop spawn when you press a free key during a Reindrake alert, use
`/sbu key when 1 winter.reindrake_active do warp winter`.

On a free key, go to pests when a target exists and, once they are gone, [back to your farm](garden.md#pest-warp-key-gardenpest_warp).

```
/sbu key set 1 warp {garden.pest_warp_back}
/sbu key when 1 garden.pest_warp_pests > 0 do plottp {garden.pest_warp}
```

For example, go to the Hub from Garden plot 3, open the wardrobe when holding Shift
elsewhere, and warp to the Garden by default.

```
/sbu key set 1 warp garden
/sbu key when 1 island == "garden" and plot == "3" do warp hub
/sbu key when 1 shift do wardrobe
/sbu key test 1
/sbu key when 2 class == "mage" or mayor == "Diana" do pv
/sbu key when 3 held == "RAGNAROCK_AXE" and not ctrl do sbmenu
/sbu key share 1 3
```

`when` appends a variant. `list` marks the current choice with a star. `test` shows
every match, the winning command and current alias values without sending anything.
Use the numbers from 1 in the list to move or remove a variant. `clear` removes both
the variants and the otherwise command.

Use the same expressions as rules and conditional widgets, including parentheses,
`and`, `or`, `not`, `contains` and comparisons. Any published name from `/sbu values`
works directly, including `skyblock.profile_mode` and `mayor.perk.<key>.active`.
Text comparisons ignore case. Missing values are false on their own. Use `==` for
a positive match because `!=` also matches when only one side is missing.

| Alias | Value |
| --- | --- |
| `island` | `skyblock.island` |
| `area` | `skyblock.area` |
| `server` | `skyblock.server` |
| `class` | `dungeon.team_my_class` |
| `floor` | `dungeon.floor` |
| `mayor` | `mayor.name` |
| `minister` | `minister.name` |
| `plot` | `garden.plot` |
| `held` | Item ID from `skyblock.held_item` |
| `shift`, `ctrl`, `alt` | Modifier held at the press |

Only a deliberate press can send a command. Holding a key, opening a screen or
changing a value cannot trigger another send. If several keys register in one tick,
only the lowest number gets a turn. No presses queue up. `keybinds.min_gap_ms`
sets the global gap between sends (default 300 ms, range 0–2000). Even at zero,
only one command can go out per tick. With `keybinds.feedback` on (default), a key
with no match or fallback shows a local message. Commands are logged and must be
one line of at most 256 characters without controls or `§`.

**Sharing.** Click the local `SBU-KEYS1:` line to copy the selected keys, or all
non-empty keys if you omit the numbers. For strings that exceed the 256-character
chat limit, copy the string and use `/sbu key import` to preview it locally.
Review the contents before sharing because
the string includes your command arguments. Settings presets never change keys.
The separate key import previews replacements, skipped commands and errors. Check
every command before confirming within 60 seconds. Cancel to discard it. Only keys
with usable entries replace their whole plan, including the fallback. Bindings stay
local. Importing never runs a command.

Imports skip co-op invitations, trades and gifts, party or guild transfers, kicks
and disbands, guild leave and chat-sending commands. These can give things away,
change groups or speak for you. Typing one yourself saves it with a warning.
Damaged entries are reported and extra variants after eight are dropped.

**Not verified yet**

- On Hypixel with 26.4, clear key 1, set `warp garden` and add
  `island == "garden" do warp hub`. Check one send each way on the Hub and Garden,
  none while held or in chat or inventory, and one total for simultaneous keys.
- Check island IDs, plot text (including whether it says “Plot”), dungeon class IDs
  and mayor spelling with `/sbu values` before treating the examples as confirmed.
- Check that clicking copies the full share string.

**Not in this run**

There are ten keys, no community gallery or online sharing,
no typed chat aliases and no menu conditions. Keys do nothing with a screen open.
Rules, timers and game events must never send commands.

### Quick navigation

Use `/sbu nav list` to see the order. After `/sbu nav`, use `add <id> <icon> <command> [label...]`,
`remove <id>`, `move <id> <position>` (starting at 1), `label <id> <text>`, `icon <id> <item id>`,
`confirm <id> on|off`, `only <id> <islands...>`, `hide <id> <islands...>` or `reset`.
An empty island list clears that filter. Try `/sbu nav add equipment minecraft:iron_chestplate equipment Equipment`
and raise `max_buttons` to 15. Use a SkyBlock item ID or `minecraft:` ID. Commands take one word
or `warp <destination>` here. For other arguments use the JSON setting.
`/sbu nav share` gives a clickable copy link. Use `/sbu nav import` or
`/sbu nav import <string>` to replace the list. Commands that give items away, write in chat or change a party, guild or
co-op are left out and named, as with command keys. Still review the commands
with `list` before clicking. The `sbu-nav1:` string contains Base64 of compact JSON.

Rules can read `everyday.quicknav_current` (tab id, absent when none) and `everyday.quicknav_count`
(number shown, zero when closed). `everyday.quicknav_used` carries `id` and `command` after a successful send.

### Short commands

Use `/sbu alias list` to see destinations and conflicts. Try `/sbu alias add zz warp garden`
and type `/zz`. After `/sbu alias`, use `off <name>`, `on <name>`, `remove <name>` or `reset`.
A `{number}` or `{text}` in the command is what you type behind the short word: `/sbu alias add v visit {text}`.
Rules can read `everyday.warp_alias_count` and `everyday.warp_alias_last`.
The trigger `everyday.warp_alias_used` carries `alias` and `command`.

### Extra stats

Use `extra_stats.speed`, `extra_stats.speed_cap`, `extra_stats.air_tenths`, `extra_stats.air_percent`,
`extra_stats.vitality_percent` and `extra_stats.absorption`. Listen for `extra_stats.low_air` (`tenths`),
`extra_stats.vitality_low` (`percent`, `vitality`, `max`) and `extra_stats.absorption_gained` (`amount`).
See [Extra stats](everyday.md#extra-stats-637-everydayextra_stats) for thresholds and availability.

### To-do list

Use `/sbu todo list`, then `add`, `label`, `move`, `remove` or `clear`. Set `reset` (once,
daily or hours), `count` and `only` (islands). Tick with `done` or `undo`, automate with
`on <id> <trigger> [field=value]` or `chat <id> <text>`, and clear matching with `off`.
Use `template`, `share` and `import clipboard` to reuse lists. Values are `todos.open`,
`todos.done`, `todos.total`, `todos.next` and `todos.next_reset_seconds`. Listen for
`todos.done`, `todos.undone`, `todos.reopened` and `todos.all_done`. Manual marks use
`everyday.todo_mark`. See [commands and fields](everyday.md#to-do-list-627-everydaytodos).

### Chat filter

In `/sbu settings chat`, [Chat filter](everyday.md#chat-filter-339) (`everyday.chat_filter`)
has 50 category switches, all off by default, and is the only place in the chat settings that hides lines. The `quiet` preset adds warping, profile and welcome,
lobby joins, kill combos, transaction progress, teleport pads, guild and event EXP,
promotions, Watchdog and dungeon class messages. Turn it off to restore your selection.
You can also hide ability damage, cooldowns and blocked abilities, friend and guild logins,
Autopet swaps, heals, `/show`, Sky Mall, other players’ deaths outside dungeons, minor
dungeon messages, achievements, blank lines and separators, public chat ads, drops below a price and
more. `/sbu chat hidden` shows what was hidden.
The optional HUD shows the total and last category. Rules can read `chat_filter.hidden_<id>`.
`/sbu status` counts all filters, including other features using `ChatFilter`.
`ChatFilter.Decision.styled` adds coloured spans, bold text and optional hover text, with the joined plain text as the fallback if styling is unavailable.
`ChatFilter.Decision.insert` adds spans at plain text offsets while preserving original styles and interactions, leaving the line unchanged if the platform cannot split it safely.

Each switch has a Route choice. Keep `hide` for silence, pick `action_bar` for the HUD line
or `toast` for a card. For example, enable Lobby joins and set Route lobby joins to Toast.
The quiet preset also uses these choices. Adjust both durations under Chat filter or move and
scale either widget in `/sbu hud`. See [Destinations](everyday.md#destinations-366).
Rules can read `chat_filter.routed` and `chat_filter.last_route` or listen for
`chat_filter.routed` with `category`, `destination` and `line`.

| Feature | Effect | Settings |
| --- | --- | --- |
| [Chat repeats](everyday.md#chat-repeats-547-everydaychat_filterrepeats) | Hides repeats that come back between other lines, blank lines optional | `everyday.chat_filter` · `repeats` (off), `repeats_window`, `repeats_adjacent`, `repeats_blank_lines`, `repeats_keep_hover`, `repeats_min_length`, `repeats_burst` |
| [System tab only](everyday.md#the-one-place-that-hides-lines) | Kinds that only the System tab shows | `everyday.chat_filter` · `tab_separators`, `tab_lobby`, `tab_ability`, `tab_ads`, `tab_sky_mall`, `tab_sacks`, `tab_travel`, `tab_presence` (all on) |
| [Guild bridge](everyday.md#guild-bridge-553-everydaychat_bridge) | Discord bridge lines shown with the real author | `everyday.chat_bridge` · `enabled`, `bots`, `officer`, `style`, `label`, `colour`, `name_colours` |
| [Profile icons](everyday.md#profile-icons-609-everydayprofile_icons) | Tab profile icons beside chat names | `everyday.profile_icons` · `enabled`, `ironman`, `bingo`, `stranded`, `public`, `party`, `guild` (includes Officer), `coop`, `private`, `hover`, `remember_minutes` |
| [Chat Markdown](everyday.md#chat-markdown-everydaychat_markdown) | Bold, italic and strike in player messages only | `everyday.chat_markdown` · `enabled`, `underscore`, `underline`, `spoilers` (all off) |
| [Chat format](everyday.md#chat-format-everydaychat_format) | Reorder chat, choose name colour, channel icons and times | `everyday.chat_format` · `enabled`, `order`, `level_brackets`, `name_colour`, `keep_youtube`, `public`, `party`, `guild` (includes Officer), `coop`, `private`, `prefix` (full, short, hidden, icon), `friend`, `npc` (icon only), `time` (off, 24h, 24h_seconds, 12h, 12h_seconds), `preview` |
| [Stash reminders](everyday.md#stash-reminders-and-hub-selector) | Complete reminders and inventory overflow have separate switches | `everyday.chat_compact` · `stash`, `stash_added` (both on); `everyday.chat_filter` · `stash_repeats` (hide those without news, on), `stash_min` (0) |
| [Hub occupancy](everyday.md#stash-reminders-and-hub-selector) | Player count, current hub and tints at inclusive occupancy limits | `everyday.hub_selector` · `quiet` (20%), `busy` (90%) |
| [Witches Stew](everyday.md#witches-stew-everydaywitch_stew) | Ingredients the stews not eaten still need, ticks on eaten and gold on ready stews. While the menu is open: `stew.eaten`, `stew.ready` (stews you can hand in) and `stew.missing` (ingredients you are short of, absent while any amount is unknown) | `everyday.witch_stew` · `panel` (on), `marks` (on), `rows` (8) |
| [Century party and cake](everyday.md#century-party-and-cake-everydaycentury_guests) | Players in view the held Century Party Invitation or cake slice still works on. `everyday.century_colors_left` counts the missing level colours, `everyday.century_players_nearby` the players, both absent without the item | `everyday.century_guests` · `party`, `cake`, `outline` (on) |
| [Bingo Card](everyday.md#bingo-card-everydaybingo) | Open goals of the Bingo Card on a Bingo profile. `everyday.bingo_goals_done`, `everyday.bingo_goals_left`, trigger `everyday.bingo_goal_done` (`goal`) | `everyday.bingo` · `pinned` (off), `marks`, `tips`, `panel` (on) |
| [Bingo minion crafts](prices.md#bingo-minion-crafts-itemsbingo_minions) | New minion tiers to craft now, on a Bingo profile: `items.bingo_minion`, `items.bingo_minion_crafts`, absent when there is none | `items.bingo_minions` · `sacks` (on) |
| [Fruit Bowl](everyday.md#fruit-bowl-everydayfruit_bowl) | Missing profile names while held, a tick on players already asked. `everyday.fruit_bowl_left` counts the names, absent without a bowl in the hand or when complete | `everyday.fruit_bowl` · `mark` (on) |
| Contest and Nucleus | Hover a claim, crystal, run or component summary for the originals | `everyday.chat_compact` · `contest`, `nucleus` (on) |
| Blazetekk radio | Hide or route signal lines. The first line after a change to weak or lost stays in chat. Rules read `chat_filter.hidden_radio` | `everyday.chat_filter` · `radio` (off, outside quiet), `route_radio` |
| Quieter areas | Tree warnings, hunting chatter, Safari captures, loot shares, new Hoppity eggs, factory upgrades, sacrifices of others, parkour checkpoints, event levels, tournaments and tips, repeated reminders, visitor talk. Rules read `chat_filter.hidden_<id>` | `everyday.chat_filter` · `trees`, `hunting`, `captures`, `loot_share`, `hoppity`, `factory`, `sacrifices`, `parkour`, `event_level`, `network`, `reminders`, `visitors` (all off), `route_<id>` |
| Daily buffs | Hide Sky Mall, Lottery and Beekeeper lines, everywhere or only where the buff does nothing | `everyday.chat_filter` · `sky_mall`, `lottery`, `keep_useful` (all off) |
| [Mute game sounds](everyday.md#mute-game-sounds-everydaymute_sounds) | `/sbu mute` lists the sounds just heard, each to turn down by pitch and island | `everyday.mute_sounds` · `rules` |
| Detector and spade | Hide or route separately. Rules read `chat_filter.hidden_metal` and `chat_filter.hidden_spade` | `everyday.chat_filter` · `metal`, `spade` (off), `route_metal`, `route_spade` |
| Reward summaries | Full originals always available on hover | `everyday.chat_compact` · `chests`, `rabbits`, `experiments` (on) |
| Mining notices | Hide or route chest notices and Breaking Power warnings independently | `everyday.chat_filter` · `chest_notices`, `tool_warnings` (both off, outside quiet), `route_chest_notices`, `route_tool_warnings` |
| [Compact chat](everyday.md#compact-chat-594-everydaychat_compact) | Short potion and bestiary lines, shortened coin amounts, originals on hover | `everyday.chat_compact` · `enabled`, `potions`, `potion_by`, `bestiary`, `coins` (off), `coins_min`, `hover` |

Network values include `skyblock.alpha` (true on Alpha) and `skyblock.environment`
(the reported `production`, `beta` or `test`). They work in lobbies too.

Profile icons publish lobby counts `chat.profile_icons_ironman`, `chat.profile_icons_bingo`,
`chat.profile_icons_stranded` and session insert count `chat.profile_icons_decorated`.
The first sighting per name fires `chat.profile_mode_seen` with `name` and `mode`.

Chat format publishes `chat.format_preview` with local time when selected and a second Party
sample for non-full prefixes. `chat.format_changed` counts requests on arrival only.

Triggers so far: `everyday.alpha_entered` (`environment`, or `sidebar` without a hello),
`event.starting_soon` and `event.started` (`event`, `name`, `seconds`),
`chat_compact.bestiary` (`line`, `from`, `to`, `closed_by`),
`skill.xp_gained` (`skill`, `gained`), `skill.goal_reached` (`skill`, `level`), `drop.rare` (`kind`, clean `item`, `magic_find`, `rarity`,
`count`, `bonus`, `item_id`, `price`, `value`, `total`, `ls_total`, `session`, `lootshare`, `first`,
`since_seconds`, `drops_since`, `best_magic_find`, `average_magic_find`, `line`),
`drop.share_filled` (`item`, local draft filled),
`server.restarting` (`reason`), `pet.changed` (`name`, `previous`), `pet.level_up` and
`pet.max_level` (`name`, `level`, `previous`).

Use `/sbu profit list` to find the id for `/sbu widget add Mine {profit.gems.coins:short}`.
For each saved list, `profit.<id>.coins`, `.per_hour`, `.items` and `.total` give session
coins before tax, coins per active hour, session item count and lifetime coins on this profile.
`.today`, `.week` and `.month` give the coins of the running day, week and month.
Unpriced items contribute to counts only. Deleting the list withdraws its values.
The local `everyday.custom_profit_gain` trigger supplies `tracker` (id), `item`, `item_id`,
`count` and `value` (coins or `?`). A later transfer can correct a gain. For an optional notice,
try `/sbu rule add gems trigger everyday.custom_profit_gain if tracker == "gems" do chat "{count} × {item} worth {value}"`.

Pickup rules can listen for `pickup.item`, `pickup.lost` (with `removed` on) and
`pickup.valuable` (one gain reaching a positive `alert_value`). Use `item_id`, `item`,
signed `count` and `value`, or `source` (`inventory` or `sacks`). For a Recombobulator
alert, filter `pickup.item` with `item_id == "RECOMBOBULATOR_3000"`. A later sack
transfer or re-pick can correct totals after a rule has fired.

Wrong quest triggers are `slayer.wrong_area`, `slayer.wrong_target`, `slayer.kills_not_counting` and `slayer.need_quest`.

Slayer profit triggers include `slayer.drop` (`item`, `count`, `value`), `slayer.sack_loot`
(`item`, `count`, `value`, `family`, `tier`), `slayer.quest_profit` (`family`, `tier`, `profit`,
`fee`, `seconds`) after settlement and `slayer.profit_goal` (`profit`) once per session.

Voidgloom lasers publish `slayer.void_laser_state`, `slayer.void_laser_seconds`, `slayer.void_laser_next_health` and `slayer.void_fight_phase`, and fire `slayer.void_laser_start`, `slayer.void_laser_soon` and `slayer.void_laser_end` ([details](combat-fishing.md#voidgloom-laser-393-combatvoid_laser)).

Nukekubi heads publish `slayer.void_heads_dps`, `slayer.void_heads_dps_percent`, `slayer.void_heads_oldest`, `slayer.void_heads_aim`, `slayer.void_heads_gaze`, `slayer.void_heads_wave_seconds`, `slayer.void_heads_waves`, `slayer.void_heads_broken`, `slayer.void_heads_best_clear` and `slayer.void_heads_last_clear`, and fire `slayer.void_heads_wave`, `slayer.void_heads_danger`, `slayer.void_head_broken` and `slayer.void_heads_cleared` ([details](combat-fishing.md#nukekubi-heads-407-combatvoid_heads)).

Trade triggers all supply `partner`. Use `trade.opened` once per menu, `trade.changed` for
`side` (`you` or `them`), `added`, `removed`, `value_change` and `coins_change`, `trade.bad_deal`
for `net` and `percent` on entering a large loss, and `trade.completed` for `give`, `get`,
`net` and `unpriced` when chat confirms the trade within five seconds of close.

Chat coordinates supply `world.chat_marker_added` (`sender`, `channel`, `x`, `y`, `z`, `note`, `merged`, `distance` with -1 for unknown) and `world.chat_marker_reached` (`sender`, `x`, `y`, `z`).

### Hoppity egg rules

`world.hoppity_eggs.jingle` accepts `keep` (default), `soft` or `mute`.
`world.hoppity_eggs.warp_count` (on) shows the egg places left per island on the Fast Travel menu.
`world.hoppity_eggs.pet_line` opts into a quiet Egglocator reminder.
`world.hoppity_eggs.locator` (on) marks where the Egglocator points and leads there.
`items.hoppity_rabbits.stray_wait` starts on and works independently of the statistics panel.

| Value | Meaning |
| --- | --- |
| `world.hoppity_call_seconds` | Remaining seconds in the configured window, only while ringing |
| `items.stray_wait_seconds` | Whole seconds left (30 to 1) while waiting in the open factory, otherwise absent |
| `world.hoppity_eggs_ready` | Known ready meals |
| `world.hoppity_next_egg_seconds` | Seconds until the next spawn |
| `world.hoppity_next_meal` | Next meal name |
| `world.hoppity_wasted_soon_seconds` | Seconds to the earliest uncovered replacement of a ready egg |
| `world.hoppity_found_hunt` | Finds recorded this Hunt, excluding repeat clicks |
| `world.hoppity_spots_found_here` | Visited spots here |
| `world.hoppity_spots_known_here` | Known spots here, built in or found on any profile |
| `world.hoppity_hunt_active` | True during the Hunt |

Zero and unknown values are absent. Counts and seconds are Long.

| Trigger | Fields |
| --- | --- |
| `world.hoppity_call` | None, once per call |
| `world.hoppity_call_answered` | None, on Hoppity's greeting |
| `world.hoppity_call_missed` | None, on timeout only |
| `world.hoppity_fish_seen` | `meal`, once per opened egg |
| `world.hoppity_fish_left` | `meal`, closed with the fish inside |
| `world.hoppity_egg_spawned` | `meal` |
| `world.hoppity_egg_found` | `meal`, `note`, `island`, `new_spot` (first visit on this profile) |
| `world.hoppity_egg_wasting` | `meal`, `seconds` |
| `world.hoppity_spot_learned` | `island`, `x`, `y`, `z` |

### Great Spook

Zero and unknown values are absent. Use the ready flag once the countdown ends.

| Value | Type | Meaning |
| --- | --- | --- |
| `everyday.great_spook_card` | Element | Visible card |
| `great_spook.active` | Boolean | Took part this session |
| `great_spook.fear` | Long | Fear in tab Stats |
| `great_spook.next_fear_seconds` | Long | Estimated seconds remaining |
| `great_spook.fear_ready` | Boolean | Cooldown finished after a summon |
| `great_spook.fears` | Long | Summons this session |
| `great_spook.fears_total` | Long | Summons on this profile |
| `great_spook.math_answered` | Long | Questions solved locally this session |
| `great_spook.math_answer` | String | Last displayed answer |

`everyday.great_spook_fear` supplies `fear` if known. `everyday.great_spook_ready` fires
once per spawn when the countdown ends, with no fields. `everyday.great_spook_math`
supplies `expression` and `answer`.

### Other feature triggers

Inferno menus publish `items.inferno_fuel` (String ID), `items.inferno_fuel_count` (Long), `items.inferno_fuel_cost` (Double per unit), `items.inferno_expected_low` and `items.inferno_expected_high` (Double net coins/day). These clear on close or when unknown. Session values `items.inferno_profit` (Double) and `items.inferno_fuels_used` (Long) start after activity. Triggers are `items.inferno_collected` (`items`, `value`), `items.inferno_fuel_added` (`fuel`, `count`, `cost`) and `items.inferno_guarded` (`what` is `fuel`, `minion` or `replace`). Unknown amounts in coins are omitted.

Enigma Souls supply `world.enigma_soul_found` (`name`, `zone`, `found`, `total`, optional `x`, `y`, `z`, and `learned`) and `world.enigma_all_found` (`total`).
Presents in the lobbies supply `world.lobby_present_found` (`lobby`, `found`, `total`, `left`, optional `x`, `y`, `z`).
Wooden buttons supply `world.button_hit` (`index`, 0 when unknown, `house`, `hit`, `total`) and `world.buttons_all_hit` (`total`).
Montezuma's soul supplies `world.montezuma_piece` (`index`, 0 without a place, `zone`, `found`, `left`) and `world.montezuma_all` (`total`).
[Guides](guides-menu.md) supply `world.guides_step_began` (`guide`, `step`, `number`) and `world.guides_finished` (`guide`).
[Quests and chapters](quests.md) supply `world.quests_step_began` (`quest`, `step`) and `world.quests_finished` (`quest`).
Spider's Den relics supply `world.relic_found` (`index`, `found`, `total`, `left`, optional `x`, `y`, `z`) and `world.relics_all_found` (`total`).
Rift Guide supplies `world.rift_guide_objective_done` (`category`, `name`, `zone`, `done`, `total`) and `world.rift_guide_complete` (`total`).
Warp suggestions supply `world.warp_suggested` (`warp`, `target`, `saving`, `distance`) `world.warp_learned` (`warp`, `island`, `x`, `y`, `z`, `replaced`) and `world.warp_refused` (`warp`, `island`).
Private Island teleport pads supply `world.pad_warped` (`from`, `to`) and `world.pad_unset` (no fields).
Ordered routes supply `world.ordered_route_reached` (`route`, `stop`, `stops`, `lap`, `skipped`, `how`), `world.ordered_route_lap` (`route`, `lap`, `seconds`, `best`) and `world.ordered_route_finished` (`route`, `seconds`).

Set `world.ordered_route.height_weight` (0–10, default 1) to scale vertical travel in
`/sbu route optimize <name>`. Walking still uses `ignore_height`. To make a smaller
check route in the original order, use `/sbu route structure <name> <stops>`.
Races publish `world.race_name`, `world.race_millis`, `world.race_stop`, `world.race_stops`, `world.race_delta_millis`, `world.race_best_millis`, `world.descent_layer`, `world.descent_area` and `world.races_card`. Triggers are `world.race_started`, `world.race_finished`, `world.race_ended`, `world.race_learned` and `world.descent_done`.
Guide lines supply `world.guide_line_set` (`x`, `y`, `z`, `has_y`, `name`, `distance`, `source`), `world.guide_line_reached` (`x`, `y`, `z`, `name`, `seconds`) and `world.guide_line_cleared` (`reason`).

Mirrorverse parkour supplies `world.mirror_start` (room, source), `world.mirror_fall` (room, stop, falls), `world.mirror_done` (room, seconds, falls, best) and `world.mirror_learned` (room, stops, how).
Kloon terminals supply `world.kloon_aligned` (`row` from 1 to 5), `world.kloon_terminal` (`color`, `done`, `left`) and `world.kloon_all_done` (no fields).
Wilted Berberis supplies `world.berberis_order_learned` (`spots`, `confirmed`) and `world.berberis_gathered` (`count`, `session`).
`world.rift_orb_seen` fires once per tracked orb on first sight with `x`, `y`, `z`
and `distance` in blocks. Use a rule for an optional sound.

Timite mining supplies `world.timite_evolved` (`to`, `ms`, `learned`), `world.timite_mined` (`ore`, `count`, `session`) and `world.timite_highlite` (`craftable`).
Punchcard supplies `world.punched` (`name`, `count`, `max`, `seconds`), `world.punch_full` (`count`, `seconds`) and `world.punch_repeat` (`count`).
Crux and Volt supply `world.crux_tier_up` (`kind`, `tier`, `left_next`), `world.crux_tier_likely` (`kind`, `tier`), `world.crux_maxed` (`kinds`), `world.volt_charging` (`distance`, `seconds`, `guessed`), `world.volt_state` (`from`, `to`, `distance`), `world.volt_strike` (`distance`, `inside`) and `world.volt_learned` (`texture`, `votes`).
Shy supplies `world.shy_warning` (`distance`, `cues`), `world.shy_stole` (`seconds`) and `world.shy_dodged` (no fields).
Larva and Odonata marks supply `world.creature_learned` (`kind`, `texture`) and `world.odonata_held` (`seconds`).
Living Metal and defense blocks supply `world.metal_moved` (`distance`) and `world.defense_block` (`count`).
Sun Gecko publishes `world.gecko_combo`, `world.gecko_hits_left`, `world.gecko_combo_left` (percent), `world.gecko_health`, `world.gecko_health_max`, `world.gecko_modifiers` (count) and `world.gecko_deadline` (seconds) while fighting. Triggers are `world.gecko_combo_low` and `world.gecko_combo_up` (current `combo`), `world.gecko_combo_lost` (previous `combo`) and `world.gecko_revived`.

Living Metal suit supplies the values `world.suit_percent` and `world.suit_full` (Long) and the trigger `world.suit_piece_full` (`item`, `full`).
Blobbercysts supply the values `world.blobbercysts` (Long) and `world.blobbercyst_distance` (Double) and the triggers `world.blobbercysts_appeared` and `world.blobbercysts_cleared` (`count`).
Bacte publishes `world.bacte_phase`, `world.bacte_health`, `world.bacte_health_max`, `world.bacte_tentacles`, `world.bacte_tentacle_distance` (nearest in metres), `world.bacte_seconds`, `world.bacte_arena_seconds` (remaining), `world.bacte_kills` and `world.bacte_best_seconds`. Triggers are `world.bacte_phase_up` (phase), `world.bacte_tentacle` (count), `world.bacte_kill_zone` (seconds once per episode) and `world.bacte_killed` (seconds if timed).

Living Metal Snake supplies values under `world.snake_` (`count`, `state`, `blocks`, `distance`, `calm_ms`, `body`, `card`) and triggers `world.snake_calmed` (blocks, distance), `world.snake_moving` (blocks, calm_ms) and `world.snake_cleared` (blocks, by_you).
Rift Motes supplies `world.motes_visit_end` (`earned`, `spent`, `per_hour`, `minutes`, `orbs`, `sold`) and `world.motes_bonus_learned` (`percent`). Fire `world.motes_reset_learned` in the Rift to clear this profile’s learned prices and bonus.
Diana burrows supplies `diana.burrow_found` (`kind`, `x`, `y`, `z`, `distance`, optional `from` and `step`) and `diana.burrow_cleared` (`kind`, `x`, `y`, `z`, `reason`).
`diana.route_warp_suggested` (`warp`, `kind`, `saving`, `distance`) fires once per stop and warp with two or more stops. The first route after activation or a server or island change stays silent.
Diana chains supply `diana.chain_dug` (`index`, `length`, `active`, Boolean `started`), `diana.chain_finished` (`length`, `minutes` since first seen, `active`) and `diana.chain_failed` (`reason` of `death` or `expired`, `index`, `length`, `active`).
`world.diana_spade_due` fires once with the [spade reminder](combat-fishing.md#spade-reminder). Its `length` is the chain total when shown in chat and omitted for a counterless completion. `diana.spade_due` is true from that line until the next cast, dig or session reset.
Diana guesses supply `diana.burrow_guessed` (`x`, `y`, `z`, `exact`, `radius`, `distance`, `points`, `source`, `candidate` starting at 1) and `diana.guess_cleared` (`x`, `y`, `z`, `reason` of `found`, `dug`, `disproven`, `invalid`, `replaced` or `expired`). Resets are silent.
Diana rare mobs supplies `diana.rare_dug` (`kind`), `diana.rare_seen` (`kind`, `owner`, `distance`, optional `health`), `diana.rare_owner` (`kind`, `owner`) and `diana.rare_ended` (`kind`, `owner`, `outcome`, `seconds`).
Under `world.diana_rare.`, `lootshare` and `lootshare_alert` default on. `lootshare_percent` sets the target percentage of maximum health (1.0, range 0.1–10, SBO and Skysoft, unverified).
Melee hits only. Ability and arrow damage is not counted.
`lootshare_party` (on) counts the party's reports on the card. `lootshare_report` chooses the line your Share key offers: `plain` (default), `sbo` or `off`.
The shown assisted encounter supplies `diana.lootshare_damage` (Long) and `diana.lootshare_contested` (Boolean) after matched damage. Known maximum health adds `diana.lootshare_progress` (Long, 0–100 toward the target) and `diana.lootshare_secured` (Boolean).
The `diana.lootshare_secured` trigger carries `kind`, `damage` and `percent` of maximum health. With `fishing.lootshare.enabled`, `diana.lootshare_result` adds `secured`, `contested` and `received` for each such kill. Unknown percent is -1. One LOOT SHARE message pairs with one kill within five seconds either way, oldest first. Neither trigger includes names.

Diana creature counts supplies `diana.creature_dug` for each dig and `diana.rare_streak` for each rare, with the same `kind` as `diana.rare_dug`.
Diana sharing supplies `diana.share_ready` (`kind`, `own`, `approximate`), `diana.share_filled` (`kind`, `channel`), `diana.share_sent` (`kind`, `channel`), `diana.share_received` (`kind`, `sender`, `channel`, `distance`) and `diana.share_cleared` (`kind`, `sender`, `reason`).
Diana Sphinx supplies values `diana.sphinx_question`, `diana.sphinx_answer`, `diana.sphinx_state`, `diana.sphinx_right` and `diana.sphinx_wrong` and triggers `diana.sphinx_question` (`question`, `known`), `diana.sphinx_answer` (`question`, `letter`, `text`), `diana.sphinx_unknown` (`question`), `diana.sphinx_mismatch` (`question`, `answer`) and `diana.sphinx_result` (`right`, `question`).
Diana odds publishes `diana.rate_tracking`, `diana.rate_magic_find`, `diana.rate_griffin` and, in the Hub, `diana.chance_<kind>`, `diana.dry_<kind>`, `diana.drop_chance_<reward>` (percentages), `diana.expected_<kind>_per_hour` and `diana.rates_card`.
Diana fight timers supply `diana.time_started` (kind and owner) and `diana.time_ended` (also fight and alive tenths, quality flags, cocoon, outcome, record, best, average and kills).
Diana Magic Find publishes `diana.magic_find_last`, `diana.magic_find_last_reward` (key), `diana.magic_find_best` and `diana.magic_find_average` (one decimal) across all own readings in the chosen scope. All four are absent until a reading exists.
Crown of Avarice publishes `diana.crown_coins`, `diana.crown_percent`, `diana.crown_magic_find`, `diana.crown_session`, `diana.crown_per_hour`, `diana.crown_term`, `diana.crown_total`, `diana.crown_maxed`, `diana.crown_next_digit_seconds` and `diana.crown_maxed_seconds`, and fires `diana.crown_gain` (`coins`, `crown`, `session`, `term`), `diana.crown_digit` (`digits`, `crown`) and `diana.crown_maxed` (`maxed`).
`diana.magic_find_drop` fires once per matching line with `reward` (key), `name`, `magic_find` (line reading), `best`, `average`, `drops` (own quantity for this reward in scope), `lootshare` and `record` (improved an existing profile best). Missing readings, bests and averages use -1.
Diana lobby publishes `diana.lobby_players` (present), `diana.lobby_strangers` (present outside your party, excluding you) and `diana.lobby_new` (strangers arriving within the window) while active. Its `diana.lobby_filling` trigger supplies `new`, `seconds` (actual arrival span), `players` and `strangers`, without names.
Diana mob info supplies `diana.phase_started` (`kind`, `name`, `phase`, `hits`, `number`), `diana.phase_ended` (`kind`, `phase`, `seconds`), `diana.low_health` (`kind`, `health`, `max`, `percent`), `diana.no_shuriken` (`kind`, `distance`) and `diana.freeze_ending` (`kind`, `seconds_left`).

Jerry marker publishes `jerry.marker_armed`, `jerry.visible` (your count), `jerry.nearest_colour`,
`jerry.nearest_distance` (metres), `jerry.nearest_direction` and `jerry.nearest_hits`.
Use `jerry.spotted` (`colour`, `distance` in whole metres) and `jerry.killed` (`colour`)
for your own Jerries first seen after the initial scan.

Century Raffle publishes positive counts in `everyday.raffle_tasks_left`,
`everyday.raffle_tasks_done` and `everyday.raffle_prizes_waiting`. Use
`everyday.raffle_task_done` (`task`) and `everyday.raffle_prize_revealed` (`raffle`)
for changes seen between reads of the same menu without travel or a profile switch.

New Year Cakes publishes Long values `everyday.cakes_owned` (positive only),
`everyday.cakes_missing`, `everyday.cakes_newest` and `everyday.cakes_in_bag` (lore bonus).
Boolean `everyday.cake_claimed` is available during the celebration. Rules can use
`everyday.cake_added` (`year`, `place`) after each place's initial read and
`everyday.cake_claimed` (`year`) on the first claim that year.

Jerry's Workshop fires `winter.closing` (`seconds`) at the warning time, also with the warning off,
`winter.reindrake` (`player`, `double`, `own`) even for muted catches and
`winter.wave` (`wave`) on a wave increase while participating.

Auction triggers work even with individual notices muted. They are `auction.outbid`
(`item`, `bidder`, `by`, `top_bid` with 0 for unknown), `auction.ending_soon` (`item`,
`seconds`, `leading`), `auction.sold` (`item`, `buyer`, `coins`), `auction.listing_ended` (`item`, `price`)
and `auction.collected` (`item`, `coins`). Names omit ranks.

Sack triggers (#260) work in all chat modes and below the chat threshold.
- `sacks.changed` fires once per summary or merged batch with whole counts `added`, `removed`,
  `unpriced` (rows), decimal `added_value`, `removed_value`, `net_value` and `items` (top three changes).
- `sacks.item_changed` fires immediately per hover row with `item_id` (empty if unknown), `item`,
  signed whole `delta`, signed decimal `value` and `sacks`. Unpriced rows contribute zero.
  Slayer tokens (#118), mining and Diana profit trackers can reuse these events without parsing chat.

Inventory triggers are `inventory.low` (`empty`, `threshold`), `inventory.full` (`empty` = 0) and `inventory.cleared` (`empty`).
Legion fires `legion.cap_reached`, `legion.cap_lost` and `legion.changed` (`players`, `bonus`). Bobbin' Time fires `bobbin.cap_reached` (`bobbers`, `bonus`).

Nearby also offers `everyday.distance_enchants.chumcap` (off by default) with the shared meter. While buckets are near, use `chumcap.buckets` (up to 4), `chumcap.buckets_seen` (uncapped), `chumcap.speed` (up to 16) and `chumcap.own` (Boolean). Both `chumcap.cap_reached` and `chumcap.cap_lost` provide `buckets` and `speed`. The first reading after a warp or pause sets the baseline.
Party fires `party.joined`, `party.left`, `party.ended`, `party.leader_changed`, `party.member_out_of_range` and `party.all_in_range`.

Widgets and rules are saved in `.minecraft/config/skyblockultimate/custom.json`; trackers in
`config/skyblockultimate/trackers/<profile id>.json`.

**Two Minecraft accounts in one co-op** share the profile id but not their numbers. The first account that joins the
profile keeps the plain file; `<profile id>.owner` beside it holds its uuid. Any other account gets
`<profile id>_<start of its uuid>.json`, and its pets, quivers and everything else kept per profile go by that key too. An
account that is unknown or offline uses the plain file and never becomes its owner. When a second account comes for the
first time, a chat line offers **Copy theirs** (`/sbu tracker copy`): its next game start begins with a copy of the first
one's numbers, and its own file stays beside it as `….before-<time>.json`. `/sbu tracker copy no` takes that back.
The first account's file is only read.
While the `.owner` note cannot be read (another program holds it), the profile counts as unknown and is asked for again every
second. After half a minute a player without any trace of a second account on this PC gets the plain file as usual. With a
second account nothing is counted until the note can be read, and one chat line names the file.

### Bloodfiend rules

Prefix each value and trigger with `slayer.vampire_`. For example, `slayer.vampire_steak`
is both a readiness flag and a trigger when the glyph appears.

| Values | Meaning |
| --- | --- |
| `phase`, `tier`, `health`, `max_health` | Phase in priority order (`mania`, `twinclaws`, `steak`, `damage`), quest tier and boss HP |
| `twinclaws_seconds`, `mania_seconds` | Seconds left when the tag or ride provides a timer |
| `mania_safe`, `mania_length` | On green when the floor is readable, and meter duration in seconds (ride setting minus two) |
| `steak_hp`, `steak` | HP to 20% within the configured window, and the separate ready glyph flag |
| `springs`, `ichors`, `effects_guessed` | Spring count including tier III–IV guesses, confirmed Ichor count and ambiguous tier V count |
| `effect_distance`, `spring_guessed` | Nearest effect in blocks to one decimal place, and whether the label is tentative |
| `last_head_texture` | Newest guessed head’s bare hash, retained after combat until the profile changes or the feature deactivates |

For `combat.vampire.ichor_textures` and `combat.vampire.spring_textures`, paste the bare
hash shown by `slayer.vampire_last_head_texture` exactly, without `texture:`. Separate hashes
with commas. Leave both lists empty to allow guesses.

| Trigger | Fields |
| --- | --- |
| `twinclaws` | `seconds` (−1 if unknown), `ice` (Holy Ice in inventory) |
| `mania`, `mania_end` | Start gives `seconds` (−1 if unknown), end gives `lasted` in seconds |
| `left_ring` | No fields. Fires when the floor changes from safe to unsafe during Mania |
| `steak` | `health`, `max` (−1 if unknown) |
| `effect` | First appearance in a group, with nearest `kind` (`spring`, `ichor` or `effect`), total `count` and `guessed` |

Under `slayer.revenant_`, read `state`, `booms`, `boom_seconds`, `boom_length`, `boom_learned`, `boom_distance`, `boom_inside`, `boom_last` and `boom_gap`. Triggers are `boom` (`seconds`, `distance`, `inside`, `index`) and `boom_end` (`lasted`, `measured`, `inside`).
Under `slayer.packmaster_`, read `phase` (1 to 3), `state` (`seen`, `possessing` or `vulnerable`), `wolf`, `vulnerable_seconds`, `protected` (percent) and `bloodfrenzy`. Triggers are `possessed` (`wolf`), `vulnerable` (`seconds`, `protected`) and `bloodfrenzy` (`stacks`, at your warning limit and back at 0).
Under `slayer.tarantula_`, read `tier`, `phase`, `invulnerable`, `invulnerable_seconds`, `last_invulnerable`, `egg_sacs` and `egg_sac_seconds`. Triggers are `invulnerable` (`tier`), `vulnerable` (`lasted`, `reason`), `egg_sac` (`count`, `total`, `seconds`) and `conjoined` (`tier`).

### Healing Melon rules

In scope, read `rift.hearts`, `rift.max_hearts` and `rift.hearts_low`. The first dip
populates `rift.melons` (total) and `rift.melon_heal` (best heal, absent with none).
These keep the last count and heal between dips and refresh once a second while low.

`rift.hearts_low` fires once per dip with `hearts`, `max`, `melons`, `heal` (0 with none)
and `where`. Above the threshold plus half a heart, `rift.hearts_safe` fires with `hearts`.
Alert settings and repeats don’t change these events.

### Discord status

Discord status accepts the `/sbu widget` template syntax in `social.discord.custom_details` and
`social.discord.custom_state`. Select `custom` for that line and try `{skyblock.purse:short} coins`.
Widgets can read `social.discord_status` and `social.discord_connected`.

### Mining weight

Enable `mining.weight` and open [the source menus](mining.md#mining-weight-miningweight) on any island.

| Value | Type | When available |
| --- | --- | --- |
| `mining.weight` | Double | Sum of the observed parts in hundredths of a point, displayed as points |
| `mining.weight_experience`, `mining.weight_powder`, `mining.weight_collection`, `mining.weight_misc` | Double | At least one input known or estimated in that group |
| `mining.weight_session`, `mining.weight_today` | Double | Positive gain in points |
| `mining.weight_per_hour` | Double | Live rate measured and positive |
| `mining.weight_missing` | String | Names of missing inputs while a partial score exists |
| `mining.weight_complete` | Boolean | True only when every enabled part is exact |

| Trigger | Fields |
| --- | --- |
| `mining.weight_milestone` | `weight`, `step` (highest multiple reached) |
| `mining.weight_complete` | `weight` on the first exact score for this profile |


## Fairy Souls

[World settings and imports](combat-fishing.md#fairy-souls-worldfairy_souls) follow the current profile.

| Value or trigger | Type or fields | Meaning |
| --- | --- | --- |
| `world.fairy_souls_island_found` | Long | Larger of located and reported progress including new finds |
| `world.fairy_souls_island_total` | Long | Guide total, or how many places the bundled list has there (it is not complete) |
| `world.fairy_souls_island_missing` | Long | Remaining count |
| `world.fairy_souls_found` | Long | Larger of tab count and island sum |
| `world.fairy_souls_left` | String | Places of the missing souls here, `x,y,z` with a space between two; empty when none is left |
| `world.fairy_souls_next_distance` | Double | Blocks to next destination, absent without one or while nobody hunts |
| `world.fairy_souls_next` | String | Next x, y, z, absent without a destination or while nobody hunts |
| `world.fairy_souls_status` | String | Data revision, skipped rows or import result |
| `world.fairy_soul_found` | island, found, total, new | Live find at a place on the list. Filter on new = true to exclude rediscoveries |
| `world.fairy_souls_island_complete` | island, total | New find finishes the island |


## For developers

While streamer mode runs, `privacy.streamer` is true and `privacy.masked` counts masked lines on cache misses since activation. Both values clear on stop.

Use `SoundChoice.parse` for a sound spec and `Alerts.play` for local playback through the shared routes.


- Experimental `SkyblockValues` keys `skyblock.armor_helmet`, `skyblock.armor_chestplate`, `skyblock.armor_leggings` and `skyblock.armor_boots` expose worn `SkyblockItem` values and are absent for empty or vanilla slots.
- Experimental `ClipboardText` gives a running player command `read()` and `write(text)`. Outside the client command, including suggestions, reads return empty and writes return false. Reads over 64 KiB return empty.
- Experimental `ModCommands` gives a feature its own `/sbu <word>`: `add(featureId, "route", command)` returns the one line to show, throws `IllegalArgumentException` for wrong input and offers whole lines while typing. It lives as long as the feature, works on command keys and never sends anything. The words in `SbuCommands` win.
- Experimental `CommandOffers` offers a party invite to accept, or the refused command to send again, to the player's own key ([how](everyday.md#for-add-on-authors-commandoffers)). A feature never supplies a command.
- Experimental `ShareOffers` prepares one chat line for the player's Share key ([how](everyday.md#for-add-on-authors-shareoffers)). A feature can offer, update and withdraw, never send.
- Experimental `Party` queues official requests and looks up lobby names, UUIDs and visible positions. `SkyblockState.party()` returns the latest `PartyInfo` with `PartyMember` and `PartyRole` entries. Listen for `PartyChanged` to receive answers.
- **Services** (`core/StandardServices`, built by the platform and by
  `ReplayHarness.withServices`): `InstantSource` (real time; tests pass a fixed clock),
  `Triggers`, `Alerts`, `Trackers`, besides `Values`, `Settings`, `Hud`, `ChatPatterns` and
  `SkyblockState`.
- **Publish values for everything a feature shows**, so players can rebuild it in a widget or use
  it in a rule. Fire a trigger for every moment a player might want an alert or a quest step.
- **Trackers** (`Trackers.tracker(id)`): per-profile counters with session and saved totals, and
  rates over active time. The handle follows profile switches.
- **Alerts**: `title` (a HUD widget, movable), `chat` (prefixed `[SBU] `), `sound`. No other
  actions exist on purpose: rules can never send anything to the server.
- **Calendar** (`api/time`): `SkyblockCalendar.at(instant)`, `SkyblockEvent.X.current(now)`.
- **Values by name**: `ValueReader.get(Id)` and `Values.observe(Id, ...)` read a value whatever
  its type; the HUD tracks these reads like typed ones.
- **Tests**: `ReplayHarness.withServices(folder, clock, modules...)` runs feature modules through
  the real wiring; `harness.alerts()` lists titles, chat lines and sounds shown.
- **TextInputs** offers live chat and sign hints with optional local edits on Enter, and rows beside a sign that fill it on a click (`Provider.choices`).

## Not done yet

- Resyncing the clock with the sidebar date (the computed clock matched the wiki's worked example).
- The skill XP action-bar wording is unverified; record a session while training a skill.

## Carnival

Settings under `everyday.carnival` are `card`, `goals`, `goal_line`, `tickets`, `sound`,
`fruit_solver`, `fruit_labels`, `fish`, `shootout`, `result_seconds` and `solver_boards`.
See [Carnival](everyday.md#carnival-everydaycarnival) for limits. `everyday.carnival_perks` has only its switch.

| Value | Type | When present |
| --- | --- | --- |
| `carnival.active` | Boolean | Perk active in Hub |
| `carnival.game` | String | Running game title |
| `carnival.score` | Long | Score during game or result |
| `carnival.tokens_earned` | Long | Whole tokens earned |
| `carnival.time_left` | Long | Sidebar seconds during game |
| `carnival.tokens` | Long | Sidebar token balance |
| `carnival.tokens_per_game` | Long | Perk active in Hub, after a finished game; average of about ten |
| `carnival.perk_tokens_left` | Long | Tokens for all remaining perks, once all six shops were opened |
| `carnival.tickets_claimed_today` | Boolean | Known profile in Carnival, true after claim |
| `carnival.goals_left` | Long | Unfinished yearly goals after menu reading |
| `carnival.best` | Long | Best in current or completed game |
| `carnival.card` | Element | Visible game or result |
| `carnival.recent` | Boolean | Result window |
| `carnival.details` | Element | Expanded version of visible card |

Zero numbers and unavailable readings are absent. No trigger fires on baseline.

| Trigger | Fields |
| --- | --- |
| `carnival.game_started` | game |
| `carnival.game_ended` | game, score, tokens, best (Boolean) |
| `carnival.goal_done` | goal, game |
| `carnival.tickets_ready` | None, fires once a day, also with the reminder off |

## Catacombs RNG meter

`dungeons.rng_meter` publishes `dungeon.rng.floor` (such as M7), `dungeon.rng.drop` (selected
reward name) and `dungeon.rng.percent` (0–100) for the queue, run or individual meter.
Unknown values are absent. `dungeon.rng.alert` carries `floor` and `reason` (`missing` or
`full`) when the corresponding local line appears.

## Room marks

[Room marks](dungeons.md#room-marks-dungeonsroom_marks) requires room identification.
Under `dungeons.room_marks`, `enabled`, `placed` (own and imported), `secrets` (learned),
`learn`, `hide_taken`, `built_in` (secrets from the first visit) and `route` (lead to the next) default on.
`range` is 32 blocks (8–64). `routes` holds the ways kept per room, `saved` holds the internal account-wide book.

| Value or trigger | Meaning |
| --- | --- |
| `dungeon.room_marks` | Placed and imported here, in packs that are on |
| `dungeon.room_known_secrets` | Learned here with enough finds to show, without levers |
| `dungeon.room_known_left` | Known or built in and still untaken this run, without levers; never more than the action bar leaves, zero in a green room |
| `dungeon.room_route_secrets` | Secrets of this room that your own ways lead to |
| `dungeon.tracked_secret` | Blocks to where the Secret Tracker pointed (`dungeons.secret_tracker`) |
| `dungeons.room_secret_learned` | New spot, with `room`, `kind`, `known` |
| `dungeons.room_secret_taken` | Repeat find on a later run, with `room`, `kind`, `left` |

Values clear outside an identified room. Loading, entering and importing fire no triggers.

## Dungeon rooms

| Value or trigger | Meaning |
| --- | --- |
| `dungeon.room`, `dungeon.room_shape` | Current identified name and shape (1x1 through 1x4, L or 2x2) |
| `dungeon.room_type` | entrance, normal, rare, puzzle, trap, miniboss, fairy or blood |
| `dungeon.room_rotation` | Degrees clockwise from northwest, absent until known |
| `dungeon.room_secrets`, `dungeon.room_crypts` | Positive catalogue totals only, UNVERIFIED |
| `dungeon.room_core` | Signed hash of the confirmed current cell, including unknown names |
| `dungeon.rooms_identified` | Distinct names this run, absent at zero |
| `dungeon.room_info` | Name, type, shape, confirmed cells and nullable frame |
| `dungeon.rooms_table` | Internal cell names for discovered map labels when enabled |
| `dungeons.rooms_card` | Optional HUD element, hidden in entrance and unknown rooms |
| `dungeons.room_entered` | Once per new name per run, excluding the initial room after activation or reset. Fields are `room`, `type`, `rotation` (−1 until known) and `previous` (empty if unknown) |

## Dungeon map (#954)

| Value or trigger | Meaning |
| --- | --- |
| `dungeons.map_card` | HUD element with the live grid |
| `dungeon.map_rooms` | Discovered rooms after merging |
| `dungeon.map_cleared` | White plus green rooms |
| `dungeon.map_green` | All secrets found |
| `dungeon.map_unopened` | Question-mark tiles |
| `dungeon.map_failed` | Failed rooms |
| `dungeon.map_room` | Current room type in lowercase |
| `dungeon.map_room_state` | Current discovered room state, `discovered`, `white`, `green` or `failed` |
| `dungeon.map_marks_unsure` | True on a marker count mismatch |
| `dungeon.map_blood_open` | True after Blood appears |
| `skyblock.room_secrets_found`, `skyblock.room_secrets_total` | Secrets of the room you are in, from the action bar, absent in rooms without a count |
| `dungeons.map_room_state` | Trigger on changed checks of known rooms, with `type`, `state`, zero-based `tile` (x,y) and optional `puzzle` |
| `dungeons.room_done` | Once per new check in your room or the one left within two seconds, even with `room_done` off. Fields are `state` (`white` or `green`), `type` as in `dungeon.map_room`, and `room` only when known. Requires the map feature. |

Zero counts, false flags and unknown values are absent. The initial picture fires nothing.

## Farming weight

| Value | Type | Availability |
| --- | --- | --- |
| `garden.dna_swaps_left` | Long | Valid open DNA board, including zero when solved |
| `garden.greenhouse_layout_left` | Long | By the beds of a layout that is not finished |
| `garden.phantomleaf_spots` | Long | Active hunt after a reading |
| `garden.phantomleaf_spot` | String | Unique candidate block as x,y,z |
| `garden.weight` | Double | Total with any crop or bonus input |
| `garden.weight_crops` | Double | Crop subtotal once observed |
| `garden.weight_bonus` | Double | Bonus subtotal once observed |
| `garden.weight_session` | Double | Positive gain this session |
| `garden.weight_today` | Double | Positive gain since the first local reading today |
| `garden.weight_per_hour` | Double | Measured live tool gain per hour |
| `garden.weight_top_crop` | String | Highest weighted crop name |
| `garden.weight_missing` | String | Instructions for outstanding inputs |
| `garden.weight_complete` | Boolean | True only when all required readings are exact |
| `garden.contest_won_diamond` | Long | Claimed diamond contests after a complete visit, including zero |
| `garden.contest_won_platinum` | Long | Claimed platinum contests after a complete visit, including zero |
| `garden.contest_won_gold` | Long | Claimed gold contests after a complete visit, including zero |

| Trigger | Fields | When |
| --- | --- | --- |
| `garden.dna_solved` | `swaps` | First solve of an initially unsolved board, with its opening swap count |
| `garden.greenhouse_layout_done` | None | The last crop of a layout is planted while you are there |
| `garden.phantomleaf_located` | `x`, `y`, `z` | First unique candidate per hunt |
| `garden.phantomleaf_found` | None | Success line during a hunt |
| `garden.weight_milestone` | `weight`, `step` | Crosses a new configured multiple |
| `garden.weight_complete` | `weight` | First complete score on this profile after baseline |

### Dungeonbreaker

| Value | Type | Available when |
| --- | --- | --- |
| `dungeons.breaker_charges` | Long | Known count in a dungeon, including zero from chat |
| `dungeons.breaker_max` | Long | Capacity known from lore |
| `dungeons.breaker_full_seconds` | Long | Below full with at least two measured increases |

| Trigger | Fields | When |
| --- | --- | --- |
| `dungeons.breaker_empty` | `max`, `source` (lore or chat) | Positive count falls to zero, never on a baseline |

## Dungeon copilot

| Value or trigger | Meaning |
| --- | --- |
| `dungeon.copilot_step` | Current action id (string). Those that begin with `back_` are for a dead player |
| `dungeon.copilot_text` | Current instruction (string) |
| `dungeons.copilot_card` | HUD element while visible |
| `dungeons.copilot_step` | New action trigger with `step`, `text` and `previous`. Silent on distance updates and a restored action. |

## Speedrun roles

| Value | Meaning |
| --- | --- |
| `dungeon.role` | `camp`, `rush`, `door`, `big`, `small` or `near`. Absent without a role and in the boss fight |

`/sbu role [auto\|camp\|rush\|door\|big\|small\|near]` shows or picks the role and can sit on a command key.

## Time away

[Time away](everyday.md#time-away) publishes `away.kind` (`limbo` or `kicked`) and
`away.seconds` while away. A kick takes priority. `away.last_seconds` keeps the last
completed duration across warps. With a profile, `away.limbo_count`, `away.limbo_seconds`,
`away.kick_count`, `away.kick_seconds` and `away.longest_limbo` (seconds) show saved totals.

Each confirmed stay fires `everyday.away_started` with `kind` and `everyday.away_ended`
with `kind`, `seconds` and `count` (this session for that kind). A warp never repeats them.

## Server queue

[Server queue](everyday.md#server-queue) uses `everyday.queue.` settings. The feature,
`card`, `ready_line` and `ready_sound` default on. The line and bell work independently.
`min_wait` sets the minimum wait for either alert in seconds (default 30, range 0–600).
Switching the feature off forgets the wait.

While queued, `queue.position` and `queue.waited_seconds` are whole numbers (Long).
`queue.per_minute` is the recent net speed (Double, one decimal).
`queue.eta_seconds` (Long) appears only with a usable estimate, even with the card off.
`everyday.queue_started` gives `position`. On arrival, `everyday.queue_done` gives
`waited` in seconds and `first_position`, even for short waits. A timeout fires no arrival.

## Shiny Pigs

`world.shiny_pigs_running` (Long) and `world.shiny_pig_seconds` (Long, the uncharged pig with the least time) exist while
your pigs are out, `world.shiny_pig_profit` (Long) in the Hub after your first orb of the session. Triggers:
`world.shiny_pig_started`, `world.shiny_pig_charged`, `world.shiny_pig_expired` and `world.shiny_pig_looted` with
`coins`, `xp`, `items` and `value`.

## Rabbit collection

| Value | Type | Meaning |
| --- | --- | --- |
| `everyday.rabbits_found` | Long | Last menu found count plus live additions |
| `everyday.rabbits_total` | Long | Collection size from menu |
| `everyday.rabbits_found_percent` | Double | Percent collected |
| `everyday.rabbit_boost_per_second` | Long | Collection chocolate per second |
| `everyday.rabbit_boost_multiplier` | Double | Collection multiplier |
| `everyday.hunt_rabbits_new` | Long | New this Hunt, positive only |
| `everyday.hunt_rabbits_duplicate` | Long | Duplicates this Hunt, positive only |
| `everyday.hunt_duplicate_chocolate` | Long | Duplicate payouts this Hunt, positive only |
| `everyday.rabbits_capped` | Long | At or above cap when counts are known |
| `everyday.rabbit_last` | String | Name · Rarity · outcome |
| `everyday.hunt_year` | Long | SkyBlock year during the Hunt |

| Trigger | Fields | When |
| --- | --- | --- |
| `everyday.rabbit_found` | `name`, `rarity`, `source`, `outcome`, `chocolate`, `multiplier`, `duplicate_number`, `capped` | One live result, including crushed and unknown |
| `everyday.rabbit_new` | `name`, `rarity` | Confirmed new rabbit |
| `everyday.rabbit_collection_complete` | None | First live completion per profile. A complete menu baseline stays silent |

### Frog Mask

`foraging.frog_mask` runs in The Park. Its `alert` line and expanded Wood `row` start on,
`sound` starts off. Set `repeat_minutes` to 1–20 to allow another reminder while chopping,
or leave it at 0 for once per area per SkyBlock day.

With readable worn lore, `foraging.frog_mask_region` names today's region,
`foraging.frog_mask_active` says whether it matches the sidebar and
`foraging.frog_mask_left` counts seconds to midnight. Region and match are absent while
waiting for fresh lore. All three disappear outside The Park or without the mask.
`foraging.frog_mask_wrong` sends `region` and `area` on the same schedule even with the line off.

### Tree gifts

`foraging.tree_gifts` and `foraging.tree_gifts.compact` start on. Session values follow
the current profile on Galatea and Torrhus Canyon.

| Value | Type | Meaning |
| --- | --- | --- |
| `foraging.gifts_session` | Long | Gifts with a known share |
| `foraging.gifts_whole_trees` | Double | Sum of percentages divided by 100 |
| `foraging.gift_share_average` | Double | Mean percentage per gift |
| `foraging.gift_whispers_session` | Long | Forest and Desert Whispers from gifts |
| `foraging.gift_hotf_xp_session` | Long | Heart of the Forest XP from gifts |
| `foraging.gift_whispers_per_hour` | Long | Whispers from gifts per active hour, after 20 seconds of activity |
| `foraging.gift_coins_per_hour` | Long | Priced loot per active hour, excluding logs |
| `foraging.gift_last_bonus` | String | Bonus names from the latest gift, absent without a bonus |

`foraging.tree_gift` fires once per gift with `type` (lowercase with underscores),
`share` (percentage), `rewards` (announced count, zero if missing), `bonus` (comma-separated
names or empty) and `value` (known coins at close). Later gains can update Tree gifts without
firing again. Tree timing and `foraging.tree_felled` remain independent.

### Tree timers

[Tree timers](foraging.md#tree-timers-and-next-tree-foragingtree_regrow) publishes `foraging.tree_regrow_left` (Long, seconds until the
first cut tree nearby is back, at most, until you saw one come back), `foraging.trees_growing` (Long) and `foraging.tree_next_distance` (Double, blocks). They are
absent until you cut down a tree and again two minutes after you stop.

### Starlyn contests and sounds

`foraging.contest` and its `compact` setting start on. The values below follow the current
sister and profile. Scores come from complete results only.

| Value | Type | Meaning |
| --- | --- | --- |
| `foraging.contest_sister` | String | Agatha or Miria |
| `foraging.contest_seconds` | Long | Time left while participating |
| `foraging.contest_points` | Long | Latest points |
| `foraging.contest_bracket` | String | Latest bracket in capitals |
| `foraging.contest_personal_best` | Boolean | Server called the latest result a personal best |
| `foraging.contest_best` | Long | Highest observed points |
| `foraging.contest_history` | String | Last five scores and brackets, newest first, PB for new records |

`foraging.contest_result` fires on a complete result with `sister`, `points`, `bracket` and
`personal_best`. Restoring history fires nothing.

`foraging.fusion_quiet` and `foraging.tree_quiet` start off. Tree volume settings
`foraging.tree_quiet.custom` (Galatea and Torrhus Canyon) and `foraging.tree_quiet.volume`
(other islands) each accept 0 to 100 percent and default to 25.

### Starlyn coupon shops

[Coupons](foraging.md#starlyn-coupon-shops) publishes these while the matching shop is open.
Unknown values are absent. The panel and baseline switches affect display only.

| Value | Type | Meaning |
| --- | --- | --- |
| `foraging.coupon_shop` | String | `agatha` or `miria` |
| `foraging.coupon_best` | String | Highest priced return per coupon among rewards |
| `foraging.coupon_best_rate` | Double | Coins per coupon for that reward |
| `foraging.coupon_sell_rate` | Double | Bazaar proceeds per coupon after tax, market only |
| `foraging.coupon_owned` | Long | Inventory plus exact sack count |
| `foraging.coupon_affordable` | Long | Positive trades with a purchase prompt and enough coupons |

`foraging.coupon_shop_read` fires once per opening when a reward first has a rate. Fields are
`shop`, `best`, `rate`, `sell_rate` (−1 if unknown) and `affordable` (0 before inventory arrives).

### Diana history

Finished events only. These Long values follow the chosen price basis and crown setting.
Unknown values are absent. Compare `world.diana_loot_per_hour` with
`diana.history_average_per_hour` in a rule. No new triggers.

| Value | Meaning |
| --- | --- |
| `diana.history_events` | Recorded finished events, including creature-only years |
| `diana.history_best_profit`, `diana.history_best_year` | Highest eligible profit and its year |
| `diana.history_average_profit`, `diana.history_average_per_hour` | Mean eligible profit and mean of available hourly rates |
| `diana.history_last_profit`, `diana.history_last_per_hour` | Most recent finished event's profit and hourly rate when recorded |

### Crafting helper

Toggle `items.crafting_helper.enabled` to enable manual grid hints. Bind **Show hovered item
recipes** in Controls for empty-slot search in Craft Item. The recipe book offers **Pin recipe**
and **Guide at crafting table**. The chest button also picks up buy-list targets and followed
Supercraft plans. **Clear guide** returns to recognition. Turning the helper off forgets the
session picks. The guide uses the profile valuation and Craft cost purchase settings.

### Diana gear

| Value | Meaning |
| --- | --- |
| `diana.gear_next` | First available upgrade name (String) |
| `diana.gear_next_gain` | Estimated relative gain in percent (Double), absent for the Griffin unlock |
| `diana.gear_next_cost` | Quoted coins (Long), absent without a market quote or in NPC mode |
| `diana.gear_missing`, `diana.gear_unknown` | Known upgrade rows after filters and unread parts (Long) |
| `diana.gear_mythos` | Worn Mythos count (Long) only after reading all eight slots |
| `diana.gear_card` | Optional first upgrade for the Hub HUD |
| `foraging.attr_table` | API `AttributeLevels` snapshot by shard product ID, completeness and read time in milliseconds |
| `items.bazaar_buy_orders` | API `BuyOrders`: the player's own buy orders with items still to come or collect; absent after a cancelled order that could not be told apart |

`diana.gear_upgraded` supplies `slot` and `item` for an observed improvement
within a session. The first reading after a warp or profile switch stays silent.

## Island chest search

`items.island_chests` adds `/sbu find <words>`, `/sbu find clear` for marks and
`/sbu find forget all`, typed twice, for this profile's saved island chests. `items.island_chests.stale_days`
defaults to 7 and dims only the age. `items.island_chests_known` counts remembered chests
(a double counts once) and `items.island_chests_free` sums their empty slots. Both clear
while the profile is unknown. A saved observation fires `items.island_chest_saved` with
numeric `used` and `free` slot counts and boolean `double`. The experimental
`IslandChestStock.STOCK` publishes the contents separately from `StorageStock.STOCK`.
There is no HUD card or alert. `items.island_chests.changes` (on) shows what changed in a co-op chest
[since your last look](prices.md#since-your-last-look); `changes_worth` is the least worth of what is gone (100,000).

`items.lost_items` adds [what is no longer there](prices.md#lost-items-itemslost_items) below the answer of `/sbu find`;
`/sbu find forget gone` clears it. `min_worth` (100,000) is the least worth of an item to remember, `buy_back` (on) the line after
a dear sale to an NPC and `buy_back_loss` (1,000,000) the least loss for it. It publishes no values and has no card.

[Farming alerts](garden.md#farming-alerts-gardenpest_cooldown-gardenmilestone_alert-gardensowdust-gardenseason_perk)
lists the values and triggers for the pest cooldown, milestone goal, Sowdust and season.

## Garden mayor visitors

`garden.mayors_served` counts distinct mayors served on this profile. `garden.mayors_missing`
lists only names with zero accepted offers, separated by commas. An empty list can mean
some names are still unread. `garden.mayor_served` fires once for a new chat-confirmed
acceptance with `name` (without Mayor) and `count` (new total). Reading history stays silent.

## Garden tool values

[Mantid and quiet tools](garden.md#mantid-and-quiet-tools) start off. `garden.mantid_stacks`
counts active stacks. `garden.mantid_next_seconds` (rounded up) and `garden.mantid_next_count`
describe the earliest group and clear at zero stacks. `garden.mantid_ending` supplies `count`
ending within 30 seconds and `stacks` in total. It follows the farming, armor, threshold and
five-minute checks even if the built-in line is switched off.

`garden.quiet_available` reports hook health. `garden.quiet_active` means at least one filter
currently applies. `garden.quiet_muted` and `garden.quiet_muted_total` count suppressed plays
for this session and across sessions on this profile.

[Farming tool level](garden.md#farming-tool-level-gardentool_level), for the held levelled tool:

| Value | Type | Meaning |
| --- | --- | --- |
| `garden.tool_level` | Long | Level |
| `garden.tool_xp`, `garden.tool_xp_needed` | Long | XP into the level, and what the level or capsule takes |
| `garden.tool_percent` | Long | Whole percent, 100 only when the amount is there |
| `garden.tool_seconds_left` | Long | To the next level or capsule, only while measured |
| `garden.tool_stuck` | String | `upgrade` or `overclock`, only while stuck |
| `garden.tool_capsules` | Long | Capsules seen from this tool, from the first one on |

| Trigger | Fields | When |
| --- | --- | --- |
| `garden.tool_level_up` | `tool`, `level` | The held tool's level rises |
| `garden.tool_stopped` | `tool`, `level`, `needs` | The tool becomes stuck while you hold it, also with the line off |
| `garden.tool_capsule` | `tool`, `count` | A capsule drops (`count` 0 when the tool is not known) |

## Garden income

Use `garden.income_per_hour` for the Garden card's total priced coins per hour.
`garden.coins_per_hour` is the primary crop alone after planting. Four optional parts default on.

| Setting | Coins per hour |
| --- | --- |
| `garden.farming.bountiful` | `garden.income_bountiful` |
| `garden.farming.mooshroom` | `garden.income_mooshroom` |
| `garden.farming.seeds` | `garden.income_seeds` |
| `garden.farming.rare_crops` | `garden.income_rare_crops` |

`garden.income_replanting` is the positive cost per hour already deducted from the crop
or estimated Wheat seeds. It is zero when no deduction applies. Avoid subtracting it again.
`garden.income_estimated` is true for a planting deduction or another estimated part.
All income values clear after 20 seconds without farming. No new alert or trigger.
See [what counts](garden.md#farming-income) for limits and unpriced items.

### Gummy reminder

Use `effects.smoldering_seconds_left` for the known countdown. `slayer.no_smoldering` carries `quest` (boss and tier) and `reason` (`blaze` or `habanero`). The chat, title and sound settings belong to Wrong Slayer quest.

### Enderman audio

`enderman_sounds.available` reports playback filter support and `enderman_sounds.active` reports a supported filter in force in the End.

### Magma Boss phases

`combat.magma_boss_phase` reads `boss`, `soaked`, `magmas`, `forming` or `last`. The trigger
of the same name supplies `previous` and `phase` once per change after the first reading.
`combat.magma_boss_percent`, `combat.magma_boss_soaked` and `combat.magma_boss_magmas`
are whole percentages from 0 to 100, absent when their readings disappear. The optional
line uses `combat.magma_boss.return_line`.

### Party outlines

`combat.party_nearby` counts visible roster matches outside Dungeons, including tagged members. It disappears at zero. Party membership alone never changes the three saved tag values.

### Pet slots and local calendar times

All four controls start on. In Slot text, open More for Held pet item
(`items.slot_text.pet_item`) and Pocket Sacks (`items.slot_text.pocket_sacks`).
Mark my pet in the menu (`items.pet_active`) controls the Pets menu outline. Local calendar times
(`items.calendar_time`) uses the computer's time zone and regional clock format.
These controls add no HUD cards, alerts or input actions.

Brewing Stand (`items.slot_text.brewing`, on) shows the time left on the progress slot and a narrow
panel with the ingredient and the right bottle, only while the stand brews. See
[Brewing Stand](prices.md#brewing-stand).

### Piggy Bank and opened minions

`items.piggy_bank.enabled` starts on for one delayed repair line. Under `items.minion_helper`,
`mark_opened` starts off, `mark_seconds` defaults to 60 (10–600), and `mark_color` takes six
hex digits (default `55BBFF`). `items.minions_opened` counts distinct places still marked.
It is absent when no marks remain.

### Quieter mining sounds

Enable `mining.quiet` for `mining.heat` (zero for IMMUNE, absent without the line), `mining.quiet_available` (playback support) and `mining.quiet_active` (a filter is armed). `mining.muted` counts suppressed plays this session and `mining.muted_total` keeps the profile total. `mining.mineshaft_corpses_left` now reports zero on confirmed completion and disappears when the count is unknown.

### Harp lane numbers

`items.harp` (on) numbers Melody's seven buttons during a song. `items.harp.quiet`
(Hide note tooltips, off) keeps notes and buttons from showing tooltips. Song
information and your inventory keep theirs. No values, triggers or keys.
