# Sweep 03-combat-c: combat, classes L to R

Every fix has a test that failed on the old code. The whole combat module passes.

| Fault | Fix | Test |
| --- | --- | --- |
| Player tags, lobby alert (off by default): after every warp the tab list shows only you for about a second. The feature had just restarted and did not know your name yet, so it took that list for the whole lobby and announced tagged players who were already there. The fix of 2026-12-22 only helped while the name was known. | One untagged name alone counts as you until the name is known. | `PlayerTagsTest.afterAWarpAFriendAlreadyThereIsNoArrival` |
| Rescue missions: at 00:00 UTC the tier was cleared in the middle of a mission. The route, its stops and the line vanished, and a learned run was not saved. | A route under way keeps its tier until the mission ends. The next mission asks for the new tier. | `RescueTest.theRouteUnderWayOutlivesTheNewDay` |
| Way to the next faction quest: its two minutes ran on while a rescue mission or the Matriarch's belly hid it. After a longer mission that failed, the way to the board did not come back. | The two minutes wait, as they do beside other guides. | `QuestLeadTest.theTwoMinutesWaitForARescueMission` |

## Read without a fault

- Matriarch (piles, clock), Magma Boss, Revenant, Ragnarock (cast, lore), MobHealth, MaxHealthBook, NormalHealth, MobHighlight, MobTypes, MobLines.
- MinibossClock, MinibossRoster, RespawnBook, QuestPlace, QuestGap, RescueBook, RescueRoutes, RescuePlaces, PlayerTagBook, command and list.
- NpcAsk, NodeWatch, NodeLoot, NodeFace, NodeCard, PoolRings, PreWatch, PearlArc, PearlCard, PitWatch, PillarWatch, LaserPhase, LaserTiming, LaserThresholds.
- ProfitBook, RngMeter, RewardBook, PhoneCooldown, PaceBook, PityCount, PoisonCheck, PerkPicks, MasteryGuide, ProfessorCue, RangeEdge, LaunchWatch, Protector classes.

## Seen, not changed

- A tag command or a sighting saves the list without lines that could not be read. `/sbu tag list` shows such lines first.

## Only live Hypixel can settle

- Heavy Pearls: our notes disagree on the reset, 20:00 New York (used by the code) or 00:00 UTC. In winter they are an hour apart. Check at both times whether the Matriarch pulls you in again.
- Rescue missions: does the tier change at 00:00 UTC? Look at the Rescue page just before and after.
- Rescue missions: does one that began before the reset still count after it? Finish one across it.
- Ragnarock: does a cancelled cast use the whole cooldown? Compare the card with the next possible cast.
