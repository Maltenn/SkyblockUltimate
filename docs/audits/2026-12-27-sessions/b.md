# Batch 9 study, part b (2026-12-26, read only)

Sessions played on paper: (1) two hours of farming in the Garden with visitors, pests and a Jacob's contest in between;
(2) an evening of mining: commissions, Glacite Tunnels and mineshafts, Crystal Hollows, Forge; (3) fishing with a party,
lava fishing, trophy fish; (4) foraging and hunting on Galatea, in Torrhus Canyon and on the Safari.

How it was checked: CLAUDE.md, the guides of these sessions (garden, jacobs-contests, commissions, glacite-tunnels, foraging,
hunting in parts; the others by their "For the mod" and trap sections), `docs/audits/options/` for the three areas, and every
feature and setting name of garden, mining, fishing and foraging (`platform/src/main/resources/assets/sbu_*/lang/en_us.json`;
the brief's path `features/*/src/main/resources/...` does not exist). Then, for each moment, the code that speaks: every
`alerts.notice/line/chat/title` call of the four modules was listed and the ones named below were read with their defaults.
Nothing was run, nothing in the repo changed. Not read: fishing.md, crystal-hollows.md, forge.md and heart-of-the-mountain.md
in full, and HUD cards were not compared one by one (113 cards in garden, everyday and items alone).

The short answer: little is left. Alerts are deduplicated with care inside each module (one catch, one notice; first reading
after a warp is a baseline). What is left sits between modules: the Earnings sum, the pet, the event reminders.

## Worth building

Three rows. Row 3 is weaker and rests on one fact nobody here has played.

| # | The moment | Who, how often | What we show today | What it should do | Proof of the data or text | Effort | Where |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **End of a foraging or hunting session, and the day after: "what did I earn?"** The Earnings card and `/sbu earned` add up the mod's money counters. | Everybody who uses Earnings and forages, hunts or opens treasure chests: every such session. Foraging is 50M to 70M an hour by the guide (foraging.md, "Coins per hour"), so it is the largest hole in the sum. The card is hidden until added, so only those players meet it. | `features/everyday/.../Earnings.java:52-71` lists 19 sources. None is wood, shards, Tree Gifts or treasure chests. A two-hour Galatea session adds 0 to today, the week and the 60 kept days. The Wood card itself shows coins (`foraging.wood_rate.coins`), so the two disagree. | Count wood, shards and treasure chest loot in Earnings, each at the price of the moment as the other sources do. Say nothing new: three more rows. | The trackers exist but count pieces, not coins: `WoodRate.java:129, 262` (`foraging_wood`, "logs"), `ShardTracker.java:115, 238` (`foraging_shards`; the worth of each gain is already worked out at line 245), `ChestLoot.java:94` (`mining_chest_loot`). Each needs one coin counter, then one `Source` line. No game text needed. | S | `features/foraging` (WoodRate, ShardTracker), `features/mining` (ChestLoot), `Earnings.java`; docs/everyday.md "Earnings" |
| 2 | **Switching activity: the pet of the last one is still out.** Mining with the Elephant from the Garden, farming with the Scatha. | Every player without Autopet rules (they cost Bits), each time they change activity: several times a week. Seen in all four sessions. Unsure how many players that is; nobody measured it. | Nothing. Only fishing has a start check, and it looks at Bait Sack, rod and armor, not the pet (`features/fishing/.../ReadyCheck.java`, searched for "pet": no hit). The Griffin check is for Diana only. Searched all setting names and descriptions for "wrong pet", "pet … fit", "autopet": only chat filters and the Griffin check. | One small line, once per activity: "Scatha is a Mining pet · you are farming", after a minute of steady XP in another gathering skill. Quiet for pets the player lists, for a pet with an Exp Share, and while the pet's kind is not known. Off for combat. | Pet in use: `pet.name` (`features/everyday/.../PetPanel.java`). Skill being trained: `skill.last` (`SkillTracker.java:62`). The pet's kind is the lore line "Mining Pet", "Foraging Pet", "Mining Mount", already read and marked VERIFIED from our Pets menu recordings (`features/items/.../ExpSharePatterns.java:30-31`): learn it per pet when the Pets menu is open. Not checked: whether a bundled table exists with a licence we can use (NotEnoughUpdates-REPO `constants/pets.json` is not in `sources/`). | S to M | `features/everyday`, beside PetPanel; one line in the fishing ready check instead of a second voice there |
| 3 | **A friend in the party opens a mineshaft.** You have about a minute to follow and should know the kind and the keys before you go. | Players who mine shafts in a party, every shaft (one every few minutes per member). Not every miner does this. | The finder's side is built: `Mineshafts.java:297` offers "Ruby Crystal mineshaft, corpses: 2 Lapis, 1 Umber" to the Share key. Nobody reads that line on the other side: no feature in `features/mining` listens to party chat (searched "Party >": one comment). The key check comes two seconds after you are inside (`ShaftSupplies.java:30, 191`). | Like Party catches in fishing: one notice "Finch · Ruby Crystal shaft · about 50s to follow · Umber Key: 0 on you, 3 in sacks", from our own line and SkyHanni's. No sound by default. | Our own format (`Mineshafts.java:297`) and SkyHanni's "Entered a {type} mineshaft!" (`sources/skyhanni-now/.../mining/glacite/MineshaftDetectionConfig.kt:38`; players can change that text). **Unsure:** how friends get in and when their minute starts. The guide only says "Party members can join during the first minute" (glacite-tunnels.md, Mineshafts). The countdown would be a guess until one shaft is played in a party. | M | `features/mining`, beside Mineshafts and ShaftSupplies |

## Too much at once

| # | Moment | What speaks | File and line | What to do |
| --- | --- | --- | --- | --- |
| 1 | **A Jacob's contest the player said not to hear about.** "Only remind me for these crops" is set (or "Remind me before it" is 0), and a contest without those crops is a minute away. | The Garden stays silent as asked. The clock then says "Jacob's Contest in 1m" with a ping, because it only keeps quiet when the Garden spoke. Two settings contradict each other. | `garden/ContestWatch.java:114` (returns before it tells `OneVoice.CONTEST_SOON`), `everyday/EventTimers.java:353-354, 360-361` | In the Garden, or once a crop list is set, the clock leaves Jacob's contest to the Garden feature. |
| 2 | **Every hour, on every island:** mining in the Hollows, fishing in lava, on the Safari. | Jacob's Contest and the Dark Auction both come every third SkyBlock day, so once a real hour each, and both are reminded by default: two notices with a ping per hour, and the clock card comes up five minutes before and stays five minutes after each. Three evenings out of four in these sessions the player cannot use either. | `everyday/EventTimers.java:59` (60 s), `:69` (5 min), `:71-74` (default list), `api/time/SkyblockEvent.java:17, 19` | Decide whether the hourly two belong on the default list outside the Garden and the Hub. A product call, not a bug. |
| 3 | **A worm comes in the Crystal Hollows.** | "Worm or Scatha coming" with a warning sound on the chat line, then "Worm" or "Scatha!" (with a sound for a Scatha) when it is in sight, a few seconds later. Two notices per worm for somebody who digs for Scathas all evening. Both are on by default. | `mining/MiningEvents.java:95, 176-178`, `mining/Scatha.java:42, 204-206` | With Worms and Scathas on, Mining events leaves the worm to it, or the first is only a sound. |
| 4 | **Arriving in the Dwarven Mines for the first time that day.** | Up to four features greet at once, none knows of the others: Fetchur's item (chat), today's King if not met (chat), Sky Mall if it is a chosen buff (line), Forge items ready (notice with bell). Chat lines are mild; it is the count that is new. | `mining/Fetchur.java:303, 312`, `mining/MiningDailies.java:299-303`, `mining/SkyMall.java:258-260`, `mining/Forge.java:225-227` | One line "Today: Fetchur 20× Wool · King Erren · Sky Mall titanium", or let the mining card carry it. Only if Marc finds it noisy in play. |
| 5 | **One caught shard that finishes a goal** (only with settings a player turned on). | "… goal reached" (on by default), "… ready to level" (off), and the value line (off, a coin limit). With all three on, one catch writes three lines. The foraging module uses no `OneVoice` at all. | `foraging/ShardGoals.java:332`, `foraging/HuntingBox.java:246`, `foraging/ShardTracker.java:254` | The goal line wins, the others stay silent for that shard. |
| 6 | **A friend's rare sea creature comes into view after the party line told of it.** | The second notice is held back, as intended, but its sound is not: the check stands before the notice only. | `fishing/RareHighlight.java:189-190` | Put the sound behind the same check. |

## Small

- **Coming back to the Garden with pests from the night.** No notice: the first reading after a warp is the baseline (`garden/Pests.java:36, 52, 62-64`). The Garden card shows "Pests 6" in amber (`GardenHud.java:145-146`), but what it costs ("−30% Fortune") is only on the Fortune card, which is hidden until added (`Fortune.java:215`, `FortuneCards.java:48-50`). Put the percentage on the Pests row; `FortuneBook.penaltyPercent` has it. S.
- **A contest starts while you farm another crop.** The reminder names the crops, not the way. `garden.farm_start_plot` knows the plot of each crop's farm and `PlotMap.java:40` has `tptoplot`: the reminder could carry the command for the chosen crop, as the Forge alert carries its warp. S.
- **Starlyn contest rewards: the two hosts keep 28, the rest is lost without a word** (foraging.md, "Starlyn Contests"; the guide's own "For the mod" asks for a hint). We count results (`foraging/ContestBlock.java`), but no text of claiming is proven, so the count could not go down. Needs one recording of a claim at Agatha first.
- **Huntraps take 8 to 24 hours** (hunting.md, "Huntraps"). We only guard the empty trap. The game's "Shard Traps" tab widget shows them, and its lines are read by no reference mod, so a timer needs a recording first.
- **Which shaft comes next.** The last block broken gives its kind about 1 chance in 3 (glacite-tunnels.md, "Mineshafts"). With pity high, a row "Next shaft: Onyx likely" from `BlockMined`. Only useful to players who want one kind.
- **Forest Temple doubling for a day** (foraging.md, "Before a long session"): no timer. Text unknown.

## Checked and fine

- Garden, contest reminder: once, with crops and what to prepare; the clock stays quiet after it (`ContestWatch.java:155-167`).
- Garden, pests reach four while farming: one notice. Visitor queue full: one notice, later one line, never repeated (`VisitorClock.java:77-84`).
- Garden, composter: low, stopped and empty-while-away are three moments, not one (`ComposterCost.java`, `Composter.java:61-64`, `ComposterAway.java:109-116`).
- Garden, next day: sprays that ended are listed once, known trap news is not repeated, the card warns of a full queue.
- Garden weather: `everyday.weather` covers rain there.
- Full inventory and full sack: both warn by default (`everyday/FullInventory.java:38-45`, `items/SackContents.java:63`).
- Mining, pickaxe ability ready: one line; the general cooldown card adds no second alert by default (`AbilityCooldowns.java:47-48`).
- Mining, drill fuel low: `items.fuel_bar.warn_percent`.
- Mining, commission done: one notice that already names the call (`Commissions.java:96-100`).
- Mining, Forge: ready alert with the warp, silent inside a shaft, one reminder for what is left (`Forge.java:224-230`).
- Mining, entering a shaft: keys and rope from the sacks, entrance countdown, share offer. Dying in a shaft: rope line at Cold 80.
- Mining, Hollows: pass, lobby age, places, what to bring to the Nucleus.
- Fishing, bait: warns at 16 left and at none, on by default (`FishingBait.java:35-39`).
- Fishing, own rare catch: one notice. A friend's catch and its body in view count once (`SameCatch.java`).
- Fishing, trophy fish: a new tier and a rank it completes are one notice (`TrophyCollectionFeature.java:371-380`).
- Fishing, start: Bait Sack, rod and liquid, armor that stops catches. Death: the killer is named, purse loss is warned once a day.
- Hunting, salts: read from the tab list and the expiry message (`everyday/ActiveEffects.java:125, 149`).
- Safari: ticket reminder, capsules left, what is missing per way out, summary after the visit.
- Foraging: Beacon ready, tree timers, wrong Sweep style, contest card with the daily bonus, weather.
- Server restart, time away, God Potion and cookie running out: each has its feature in `features/everyday`.
