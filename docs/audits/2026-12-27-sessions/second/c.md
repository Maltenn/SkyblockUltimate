# Round 10 study, letter c (2026-12-27)

Sessions played on paper: (1) first Catacombs runs, Entrance to F3, with strangers; (2) first F7, then first master
mode floor, dying early; (3) an evening on the Crimson Isle; (4) The End: zealots, dragons, Protector, Voidgloom I to
III; (5) first Kuudra Basic and Hot with strangers; (6) dying often.

Read: sessions a, b, c of 2026-12-27 (not repeated); guides dungeons, dungeon-runs, master-mode, kuudra, crimson-isle,
dragons-and-the-end, slayers (Voidgloom parts). skill-tests and bestiary only by their headings: nothing in this file
rests on them. Nothing was built or run; `features/dungeons/build/whole-run.txt` does not exist on this PC, so the
dungeon traces are from the code. Paths below are under
`features/<area>/src/main/java/io/github/maltenn/skyblockultimate/features/<area>/` unless they start with `docs` or `sources`.

## Worth building

Three rows. I looked for a fourth and a fifth and found none that a normal player would notice in a normal week.

### 1. Kuudra Basic and Hot: after the build we say "DPS · Shoot Kuudra" and warn about arrow poison

- **The moment.** First Basic run, mage or berserker, strangers. The Ballista reaches 100%, Elle says "Phew! The
  Ballista is finally ready!". The job now is to bring Fuel Cells to the Ballista and fire it; that ends the run, and
  there is no stun and no bow part on these tiers (docs/game/guides/kuudra.md, "Basic and Hot"; docs/game/crimson-kuudra-rift.md:129).
- **Who, how often.** Everybody's first Kuudra tier, and every Basic and Hot run after it (faction quests ask for them daily).
- **What we show today, traced for tier 1, 0 arrow poison, 640 arrows:**
  - On arrival: chat line "Kuudra check: 0 Toxic and 0 Twilight Arrow Poison, 640 arrows" (combat `KuudraPoison.java:160-163`;
    `state` is "missing" because the total is 0, `PoisonCheck.java:15`, and the check never asks for the tier) and the card
    "Arrow poison 0" in the danger colour for the whole run (`KuudraPoison.java:89-91, 177-187`). The guide wants poison
    from Burning on only (kuudra.md lines 100, 172).
  - After Elle's line: overview header "Kuudra T1 · DPS" and the line "Shoot Kuudra" (`KuudraSteps.java:30-36, 52`: for
    tiers below 3 the stage READY is the step `dps`; `KuudraOverview.java:122-134`, default branch; `KuudraOverviewCard.java:21, 31, 44-45`).
    The Next row is empty.
  - The health card says "Phase: DPS" for the phase `fuel` (`KuudraHealth.java:306-313`).
  - Right is only the Supplies card, now headed "Fuel" with a count and "Nearest crate 14.0 m", and the beams labelled
    "Fuel" (`KuudraSupplies.java:222-241`, `SupplyGuide.java:23-48`). So two cards say shoot and one says fetch.
- **What it should do.** For tiers 1 and 2: step label "Fuel", line "Bring fuel to the Ballista" until a cell is
  carried, then "Load the Ballista", with the percentage from the line we already read; "Fire the Ballista" when Elle
  says Kuudra re-emerged. The health card's phase word follows. The arrow poison check and card stay quiet on tiers 1 and 2.
- **Proof of the text.** `KuudraPatterns.READY` (used today), `KuudraPatterns.FUEL` "… recovered a Fuel Cell and charged
  the Ballista! (40%)" (OBSERVED from Athen, used only by the recap; still a row in docs/unproven-text.md:524), and
  docs/game/crimson-kuudra-rift.md:208: "We need to find the fuel for the Ballista..." and "Looks like Kuudra has
  re-emerged! It's time to shoot him with the Ballista!". The tier comes from the sidebar as today.
- **The others.** Skyblocker: `sources/skyblocker-now/.../skyblock/crimson/kuudra/Kuudra.java:142-144` sets its phase to
  `DPS` on the same Elle line for every tier, and `KuudraWaypoints.java:92-155` marks fuel cells; no text.
  `ArrowPoisonWarning.java` there warns on every tier too. SkyHanni: `features/nether/kuudra/KuudraApi.kt` has no phases
  (searched "fuel", "phase": no hit). SBO: Kuudra only in its party finder and profile viewer (searched "kuudra" in
  `sources/sbo-now/src`). Odin: no hit for "fuel" in `sources/odin-now`.
- **Clearly better.** We would be the only one that tells a first-timer what ends a Basic run, and the only one that
  does not ask a Basic player for arrow poison.
- **Effort** S. **Where:** `KuudraSteps` (a step `fuel` for tiers 1 and 2), `KuudraOverview.objective`, `KuudraHealth`, `KuudraPoison.refresh`.
- **Confidence:** sure for the wording on the cards (it is in the code); likely for the poison part.
  **Would sink it:** a recording of a Basic run where the Ballista fires by itself as cells arrive and players do shoot
  Kuudra with bows meanwhile. Then "Shoot Kuudra" is half right and only the missing fuel line remains.

### 2. A dead player in a dungeon gets nothing from the Next card

- **The moment.** F1 with strangers, Catacombs 2, dead in the third room. Or the first M1, dead before Blood. The
  player floats as a ghost and does not know: do I come back, when, can I do anything?
- **Who, how often.** Every new dungeon player, several times an evening; again on the first master mode floors.
- **What we show today.** The Next card disappears: `CopilotRules.java:150` (`if (s.dungeon() && !s.ghost())`) and
  dungeons `DungeonCopilot.java:128`. The Team card shows "Dead 14s" beside the name (`TeamCard.java`), the dungeon card
  counts the death. Searched in `features/dungeons` and its language file for fairy, wandering soul, revive stone,
  winona, haunt, ghost, come back: nothing tells a ghost how to return.
- **What it should do.** One ghost rule on the Next card (not a new card), first match wins:
  - own Revive Stones above 0: "Use your Revive Stone";
  - Fairy room open on the map: "Kill a fairy in the Fairy room to come back";
  - Entrance, F1, F2: "You come back by yourself on this floor" (no countdown: the floor pages say 50 s and 95 s, the
    Ghosts page 15, 45 and 100);
  - F3 and up, Blood not done: "A teammate's Revive Stone, a fairy or the boss door brings you back";
  - in the boss: "Only a Revive Stone brings you back now".
- **Proof.** docs/game/guides/dungeon-runs.md:322-329 (the table of ways back). The map already knows the Fairy room and
  whether it is opened (`MapColors` `Kind.FAIRY`, `DungeonMap.ROOM_STATE`); the tab line " Revive Stones: 0" is read
  (`TeamPatterns.STONES`, OBSERVED from Skyblocker); `CopilotState.ghost` and `floor` exist.
- **The others.** SkyHanni: `features/dungeon/DungeonDeathCounter.kt` counts deaths, `DungeonChatFilter.kt:137-139` hides
  the fairy and Revive Stone lines, `DungeonHideItems.kt` hides the stones. Skyblocker:
  `skyblock/dungeon/secrets/DungeonPlayerManager.java:39-170` only remembers who is a ghost. SBO and Odin: searched
  "became a ghost", "revive", "fairy", "isGhost" in `sources/sbo-now/src` and `sources/odin-now`; hits are map room types
  and Diana only. None says a word to the dead player.
- **Clearly better.** The first mod that helps in the minute a beginner feels most useless.
- **Effort** M (one rule with five texts, state for own stones and the Fairy room, `WholeRunTest` with a death).
- **Where:** `CopilotRules`, `CopilotState`.
- **Confidence:** likely. **Would sink it:** the fairy line rests on one video ([C 6:24] in the guide). If a ghost
  cannot kill a fairy, that text must go; the row then shrinks to the stone and the by-itself lines (S).

### 3. Voidgloom in the Dragon's Nest while the altar fills

- **The moment.** Tier I or II on Zealots, as our guide advises ("you collect eyes on the way"). The boss spawns in the
  Nest; somebody places the last eyes; the dragon dies two minutes later and every mob in the Nest is removed, the
  player's boss too. Quest failed, 2,000 to 7,500 coins and the kills gone, and nothing said why.
- **Who, how often.** Players on their first Enderman tiers, on any evening with dragon fights in the lobby.
- **What we show today.** Nothing joins the two. The altar count is known (combat `Altar.java`, `SuperiorDragon.java:216`),
  the Slayer card knows the quest and the boss. Searched "nest" in `Slayer*.java`, `Void*.java`, `Altar*.java`,
  `DragonFight.java`: no hit.
- **What it should do.** One line, once per quest, only in the Dragon's Nest with an Enderman quest running and 5 or
  more eyes on the altar or a dragon alive: "Dragon coming · its death removes your boss here". Through `Alerts.hold`.
- **Proof.** docs/game/guides/dragons-and-the-end.md:247-248. Eye lines and the area line are read today.
- **The others.** SkyHanni `features/combat/end/DragonFeatures.kt` and `DragonProfitTracker.kt`, Skyblocker
  `skyblock/end/TheEnd.java`: eyes, weight and profit only. SBO: nothing for the End. Searched "summoning eye" and
  "placed a summoning" in all four; none ties it to a Slayer quest.
- **Effort** S. **Where:** `features/combat`, beside `SuperiorDragon` (it owns the altar reading).
- **Confidence:** guess. **Would sink it:** the fact comes from one wiki page; the same guide notes that Special
  Zealots have survived a dragon's death since 0.19.3 while the wiki still says they vanish. Needs one look in a live
  lobby before it is built.

## Too much at once

| Where | What speaks | File and line |
| --- | --- | --- |
| Kuudra, fuel phase, tiers 1 and 2 | Three cards name the phase and disagree: overview "DPS" and "Shoot Kuudra", health card "Phase: DPS", Supplies card "Fuel". Row 1 fixes it | combat `KuudraOverviewCard.java:21,31`, `KuudraOverview.java:133`, `KuudraHealth.java:306-313`, `KuudraSupplies.java:241` |
| Kuudra, every phase | The phase stands on two cards all run long: the overview header and the "Phase" row of the health card. With the overview on, the row adds nothing | combat `KuudraHealth.java:306-313`, `KuudraOverviewCard.java:31` |
| Kuudra arrival on Basic | Chat line "Kuudra check: 0 Toxic and 0 Twilight Arrow Poison, …" and the red card "Arrow poison 0", both for something the tier does not use | combat `KuudraPoison.java:160-163, 177-187` |
| A teammate dies in a dungeon | Urgent line "<name> died · Mage", the Team card turns to "Dead 0s", the dungeon card's Deaths row goes up, and Hypixel's own skull line is in chat: four places for one death. Fine in F7, loud on F1 where it happens every minute | dungeons `Teammates.java:271`, `TeamCard.java`, `DungeonCard.java` |

## Small

- **Zealots card, "Expected since last".** Still `streak / 420.0` eyes (combat `Zealots.java:227`). With the pity at
  400 the average is one eye per 259 kills (dragons-and-the-end.md, "For the mod"). At 300 kills the card says 0.71
  eyes; the true figure is 1.16. The row above it ("within N kills") is right. The card is hidden by default.
- **First floors and the target of 300.** After Blood on F1 a beginner party with 45% of the secrets reads "Find 9 more
  secrets", then "Kill 3 more crypts", and never "Enter the boss" while the strangers walk in
  (dungeons `CopilotRules.java:62-64, 125-131`, target `DungeonCopilot.java:27`). It is by design and has a setting, so
  no row; a target that starts at 270 below Catacombs 10 or so would fit the first evening better. Lucas may have a view.
- **Dying outside dungeons.** The cost is covered (everyday `DeathCoins.java`, the daily line from `BankInterest.java:373`,
  10% since 0.28). Nothing says afterwards what killed you or how often; I could not name a moment where a normal
  player would act on that, so it is not a row.

## Checked and fine

- Class with strangers: the Team card names missing and doubled classes before the start (`TeamCard.java:32-35`).
- Milestone at the boss door: one line, 6 s, not on the Entrance (`ClassMilestone.java`).
- What the next floor needs, +40% clears left: rows in the run summary, the Gate and Party Finder (`NextFloor.java`).
- Boss steps F1 to F7 on the Next card (`BossGuide.java`, `BossPhase.java`); class hints are left out when dead.
- Faction quests: reputation, points to the next title and to the next Kuudra tier, "Claim at the Town Board"
  (`FactionQuestCard.java:72-102`); one line when a quest gets ready (`CrimsonQuests.java:399`).
- Kuudra keys: held, can buy, coins short, material and stars, reputation gate; prices match the guide's table
  (`KeyTier.java`, `KeyCard.java`). Minibosses, Dojo points and rank, Rescue card: each speaks once.
- Dragon weight and Protector weight carry the corrected numbers (`DragonWeight.java:57-60`, `ProtectorWeight.java:29-35`).
- Death coins are free in dungeons, Kuudra, the Rift, Mineshafts and the Safari (`DeathCoins.java:26`).
