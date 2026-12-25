# Which quests the mod can prove

Issue #77, for Marc and Lucas to decide meeting item 2.3 ("progress before install"). Written
2026-12-14 from the wiki notes in [docs/game/](../game/README.md) and the readers in
[docs/game-state.md](../game-state.md). Nothing here is checked against the live server yet unless
it says "verified".

The rules this works within: the mod confirms things only from what the game shows, **never with
our own Hypixel API key** (decision 6.3), and **cosmetic progression counts only what can be
confirmed** (6.2). Everything is per profile (2.4).

## The three groups

| Group | Meaning | What it means for a quest |
| --- | --- | --- |
| **state** | The game shows the current state: the tab list or sidebar always, or a menu the player opens. | Progress made before install counts. Some need the player to open a menu once (a "sync" step). |
| **live** | The mod only sees it the moment it happens (a chat line, a kill, entering an area). | Counts from install on. A returning player has to do it again, or gets it some other way (see "Options"). |
| **self** | Nothing the game shows confirms it. | Only the player can tick it. Never counts for cosmetics. |

Every goal type in the quest sheet has one of these groups built in, so the converter stamps it on
each quest (`proof` in the data):

| Goal type | Group | Proof source |
| --- | --- | --- |
| `skyblock_level` | state | Tab list `SB Level` (always shown, verified) |
| `fairy_souls` | state | Tab list `Fairy Souls: n/267` (always shown, verified) |
| `value_at_least` | state | Sidebar or tab list (purse, bits, copper, motes, North Stars, gems, bank, reputation); Accessory Power from the Accessory Bag menu. Current value only |
| `skill_level` | state | Your Skills menu (open once), or the tab Skills widget if the player shows it |
| `collection_tier` | state | Collections menus (open each category once) |
| `catacombs_level` | state | Your Skills menu (Dungeoneering) or Mort's menus |
| `slayer_level` | state | Maddox's Slayer menu |
| `slayer_boss` | state | Beating a tier once: the task "Defeat Slayers" (`skyblock.xp_tasks`, verified). Kills per tier: no reader, needs a recording |
| `dungeon_floor` | state | Clearing it once: the task "Complete Dungeons", or a boss count above 0 (`skyblock.boss_collections`), both verified. Completions per floor: no reader, needs a recording; live from the end-of-run chat |
| `hotm_tier` | state | Heart of the Mountain menu |
| `garden_level` | state | Garden Desk menu |
| `museum_donations` | state | Your Museum menu |
| `bestiary_tier` | state | Bestiary menus |
| `minion_craft` | state | Crafted Minions menu; the total is `skyblock.crafted_minions` (verified) |
| `unlock_warp` | state | Fast Travel menu and its island pages (`skyblock.warp_access`, verified) |
| `obtain_item` | state | Inventory, armour, equipment, storage once opened, Museum. **Only while the player still has it** |
| `kill_mob` | live | Counted while playing. Use `bestiary_tier` instead when a past count should count |
| `kill_boss` | live | Boss chat while playing; first kills also show in the SkyBlock Leveling tasks (see below) |
| `visit_area` | live | Mod API location and sidebar area. Cheap to repeat |
| `talk_npc` | live | `[NPC] Name:` chat. Most NPCs can be talked to again |
| `chat_event` | live | A keyed chat pattern |
| `manual` | self | The player ticks it |

## The big shortcut: the SkyBlock Leveling menu

Hypixel's own **SkyBlock Leveling** menu (`menu.skyblock_leveling`, verified) has a "Ways to Level
Up" section that lists every task that gives SkyBlock XP, with the player's progress per task
([skills-collections-progression.md](../game/skills-collections-progression.md#skyblock-level)).
Many one-off "firsts" that would otherwise be **live** are SkyBlock XP tasks, so the menu proves
them after the fact: first dragon kills per type, Kuudra tiers, Arachne, slayer boss tiers,
dungeon floors and Master Mode floors, Harp songs, bank upgrades, Fast Travel scrolls, Jacob gold
medals per crop, event perk shops, Hoppity and Spooky brackets, HotM and HotF tiers, Essence shop
perks.

**What the lore shows** (verified, live tour of 2026-12-14): every task with a maximum shows its
XP (`255/255 XP`); a task made of steps also lists them with ✔ or ✖, some with a count
(`✔ Defeat Revenant Horror (5/5)`). The list stops after 14 steps (`And 13 more...`); the task's
own page holds the rest. The mod reads all of it as `skyblock.xp_tasks`: see
[game-state.md](../game-state.md#what-the-profile-did-before-the-mod).

## Milestones by area

"Sync" means the player opens that menu once after installing; the mod could list them like
`/sbu guide` does for recordings.

| Area | Milestone | Group | How |
| --- | --- | --- | --- |
| Start | Leave the island, reach the Hub | live | Location. Trivial to redo |
| Start | Talk to an NPC (Bramass, Carpenter, Tia, Elle...) | live | `[NPC]` chat; mostly repeatable. A later quest often implies it (Bestiary progress implies Bramass) |
| Start | Unlock an island (Gold Mine, Deep Caverns, Park...) | state | Fast Travel menu shows unlocked warps (sync). Islands without a warp: live on first visit |
| Start | Buy or craft a first item (Rookie Hoe, Grappling Hook) | state while owned | Item in inventory or storage; not if sold or salvaged |
| Skills | Skill level N, skill average | state | Your Skills menu (sync); level-ups live in chat |
| Skills | Carpentry unlocked | state | Skills menu shows "Not unlocked!" until done |
| SkyBlock level | Level N, emblems, prefix colour | state | Tab list, always |
| Collections | Collection tier N, collection maxed | state | Collections menus (sync per category) |
| Fairy Souls | N souls found | state | Tab list, always |
| Fairy Souls | N souls exchanged at Tia | state | SkyBlock Leveling task (10 XP per 5 exchanged) |
| Fairy Souls | A specific soul | not provable | The game only says "already found" when you click it again; a mod cannot list which ones were found before install |
| Bestiary | Family tier, milestone N | state | Bestiary menus (sync per area) |
| Combat | Kill N of a mob | live | Prefer a Bestiary tier |
| Slayers | Slayer level N | state | Maddox's menu (sync) |
| Slayers | Kill a tier N boss | state | SkyBlock Leveling task "Defeat Slayers" (verified, tiers beaten in order); live from `SLAYER QUEST COMPLETE` |
| Slayers | Spend RNG meter, get a specific drop | live | `RARE DROP` chat; the drop itself is state while owned |
| The End | First kill of each dragon type | state | SkyBlock Leveling task "Slay Dragons", one step per type (verified) |
| The End | Place Summoning Eyes, kill N Zealots | live | Chat; Zealots also via Bestiary (state) |
| Dungeons | Catacombs level, class levels | state | Skills menu, Mort's class menus |
| Dungeons | Clear floor N (normal or Master) | state | SkyBlock Leveling task "Complete Dungeons" (verified, floors cleared in order) |
| Dungeons | S or S+ rank on a floor | state, probably | Best score per floor may show in Mort's Catacombs Profile (no reader, needs a recording); live from the end-of-run score |
| Dungeons | Solve a puzzle, find N secrets | live | Dungeon chat and tab list during the run; total secrets found may show in the profile menu (unverified) |
| Mining | HotM tier N, perk levels | state | Heart of the Mountain menu (sync) |
| Mining | Reach Dwarven Mines, Crystal Hollows, Glacite | state / live | Fast Travel for warps; otherwise location |
| Mining | Commissions completed (total) | state | SkyBlock Leveling task "Commission Milestones" gives the XP earned (verified); the menu itself has no reader yet; individual completions live |
| Mining | Place all crystals in the Nucleus | live | Tab list during the run; first time is a SkyBlock Leveling task |
| Mining | Forge an item (Mithril Drill...) | state while owned | Item; Forge recipe book shows recipes unlocked |
| Mining | Fossils, corpses, scatha kills | live / state | Fossil collection menu, Bestiary for scatha |
| Foraging | Heart of the Forest tier | state | Heart of the Forest menu |
| Farming | Garden level, crop milestones, crop upgrades | state | Desk menus (sync) |
| Farming | Visitors served (unique, total) | state | Visitor milestones in Desk menus (unverified layout) |
| Farming | Jacob medals, contest brackets | state | Jacob's "Claim your rewards" menu shows medal totals; SkyBlock Leveling has gold medals per crop |
| Farming | Kill N pests | live / state | Live from chat; Bestiary has pest families |
| Fishing | Fishing level, sea creature kills | state | Skills menu, Bestiary (sea creatures are families) |
| Fishing | Trophy fish caught (each fish and tier) | state | Odger's Trophy Fishing menu (`fishing.trophy_collection`; wording from SkyHanni) |
| Fishing | Catch a specific rare creature for the first time | state | Bestiary family tier 1 |
| Hunting | Hunting level, shards in the Hunting Box, attribute levels | state | Hunting Skill menu, Hunting Box, Attribute Menu |
| Museum | N items donated, milestone N, specific item donated | state | Your Museum menu (sync); not on Stranded or Bingo |
| Minions | Craft minion X tier N, unique minions, minion slots | state | Crafted Minions menu; slots in the SkyBlock Leveling and Community Shop |
| Economy | Have N coins (purse, bank), bank account tier | state | Sidebar and tab list (current value only); bank tier in the bank menu |
| Economy | Earn N coins in total, coins spent, items sold on the AH or Bazaar | not provable | No lifetime totals are shown; live counting from install is possible but would be partial |
| Economy | First Bazaar order, first auction | live | Chat when the order or auction is created |
| Economy | Booster Cookie active | state | Tab list footer shows the cookie buff (unverified) |
| Pets | Own pet X, pet level N, pet score | state | Pets menu (sync); pet score in SkyBlock Leveling |
| Accessories | Accessory Power N, accessory X | state | Accessory Bag menu; item while owned |
| Gear | Reforge, enchant, recombobulate, star an item | state while owned | Item custom data |
| Crimson Isle | Faction chosen, reputation N, title | state | Tab list reputation widget (verified on the isle), faction icon |
| Crimson Isle | Elle's main questline steps | live | NPC chat; the later steps (reaching Kuudra) imply the earlier ones |
| Crimson Isle | Faction quests, minibosses | live | Town Board chat; daily, so they repeat anyway |
| Crimson Isle | Dojo belts and test ranks | state | Master Tao's Challenges menu shows rank per test |
| Kuudra | Clear tier N | state | Kuudra tier completions are a SkyBlock Leveling task; Kuudra collection in Collections |
| Rift | Enigma Souls found (N/52) | live, then state | Chat while finding; the Rift Guide pages list each soul (`world.enigma_souls`, wording from SkyHanni) |
| Rift | Rift areas reached, Mirrorverse done, Timecharms | live / state | Location live; Timecharms are items (state while owned); Mirrorverse reward claimed shows in its menu |
| Rift | Vampire slayer level | state | Rift slayer menu |
| Events | Mythological kills (Diana), Spooky candy, Jerry, Hoppity rabbits | state | SkyBlock Leveling tasks, Bestiary (Mythological), Hoppity's collection menu |
| Events | Win a Dark Auction item, Mayor vote | live | Chat |
| Misc | Harp songs mastered | state | Melody's menu shows best score per song |
| Misc | Join a co-op, a guild, a party | state / live | Co-op shows in the profile menu and tab list; guild and party live |
| Misc | Profile mode (Ironman, Stranded, Bingo) | state | Sidebar (`sidebar.profile_mode`) |
| Not visible | Time played, deaths, distance walked, blocks broken outside collections | not provable | No menu shows them |
| Not visible | "Did it without help", "solo", "no deaths" | not provable before install, live after | Only while the mod watches the whole attempt |

## Options for progress made before install

For Marc and Lucas to choose (2.3). They combine.

1. **Sync from menus.** On a new profile the quest menu shows a short "sync" list of menus to open
   once (Skills, Collections, Slayer, Bestiary, HotM, Garden Desk, Museum, Pets, Crafted Minions,
   Fast Travel, SkyBlock Leveling). Every **state** quest then completes on its own. Honest and
   cheap; it covers most of the list above.
2. **Credit by implication.** A quest also counts as done when a quest that requires it is proven
   (Floor 1 cleared proves "talk to Mort"; Catacombs 5 proves Floor 1). Lucas's chains already say
   what leads to what, so **live** quests early in a chain are credited for experienced players
   with no extra data. Implied quests could give XP but a smaller or no cosmetic credit, if wanted.
3. **Redo cheap ones.** Live quests that are trivial (visit an area, talk to an NPC) just stay
   open; doing them again takes seconds.
4. **Self-report as a last resort.** For the rest, a "mark as done" button that gives mod XP but
   **never** counts toward cosmetics or leaderboards (6.2). Or no XP at all, if that feels fairer.

Recommendation: **1 + 2 + 3**, and 4 only for `manual` quests. With those, a veteran player who
installs the mod lands on roughly their real progress after one sync, and nothing unconfirmed can
earn a cosmetic.

For Lucas while writing quests: prefer **state** goals for anything a veteran has probably done
(levels, tiers, Bestiary, Collections), and keep **live** goals for things that are fun to do
(visiting, meeting NPCs, events) or that sit early in a chain where credit by implication covers
them.

## Open points

- Still without a reader, because neither a reference mod nor our recordings hold the lore: Slayer
  kills per tier at Maddox, completions and best scores in the Catacombs Profile, and the
  Commission Milestones menu. The guided playtest asks for each (`slayer_start`, the Dungeon Hub
  step, `commissions`).
- The `skyblock.*` readings above are kept per profile until the game closes, not saved. A quest
  that needs them after a restart has to store its own result, or ask for a sync again.
- A boss collection is a count of collection progress, not of runs: a Master Mode kill counts twice.
- Co-op: collections and some unlocks are shared by the co-op; a quest for "your" Wheat collection
  completes from the co-op total. Probably fine; say so in quest text where it matters.
- `obtain_item` only proves what the player still has. For "craft X once" goals, a collection or
  SkyBlock Leveling task is usually the better proof.
