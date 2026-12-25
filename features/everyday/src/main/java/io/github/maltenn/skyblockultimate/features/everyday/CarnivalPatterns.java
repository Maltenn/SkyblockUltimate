package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CarnivalPatterns {
    private CarnivalPatterns() {}

    /** Source: Skyblocker Area.java Hub.CARNIVAL; OBSERVED */
    static final TextPattern AREA = TextPattern.of("sidebar.everyday.carnival_area",
            "^(?:⏣ *)?Carnival$",
            "⏣ Carnival", "Carnival");
    /** Source: older SkyHanni, ScoreboardPattern.kt (file since removed, not seen live) carnival.tasks; OBSERVED */
    static final TextPattern GAME = TextPattern.of("sidebar.everyday.carnival_game",
            "^(?<game>Fruit Digging|Catch a Fish|Zombie Shootout)$",
            "Fruit Digging",
            "Catch a Fish",
            "Zombie Shootout");
    /** Source: older SkyHanni, ScoreboardPattern.kt (file since removed, not seen live) carnival.tokens; OBSERVED */
    static final TextPattern TOKENS = TextPattern.of("sidebar.everyday.carnival_tokens",
            "^Carnival Tokens: (?<tokens>[0-9][0-9,]*)$",
            "Carnival Tokens: 129",
            "Carnival Tokens: 1,031");
    /** Source: older SkyHanni, ScoreboardPattern.kt (file since removed, not seen live) carnival.score; OBSERVED */
    static final TextPattern SCORE = TextPattern.of("sidebar.everyday.carnival_score",
            "^Score: (?<score>[0-9][0-9,]*)(?: [(][+](?<gain>[0-9][0-9,]*)[)])?$",
            "Score: 600",
            "Score: 600 (+300)",
            "Score: 2,300 (+120)");
    /** Source: older SkyHanni, ScoreboardPattern.kt (file since removed, not seen live) carnival.fruits; OBSERVED */
    static final TextPattern FRUITS = TextPattern.of("sidebar.everyday.carnival_fruits",
            "^Fruits: (?<found>[0-9][0-9,]*)/(?<of>[0-9][0-9,]*)$",
            "Fruits: 2/10");
    /** Source: older SkyHanni, ScoreboardPattern.kt (file since removed, not seen live) carnival.catchstreak; OBSERVED */
    static final TextPattern STREAK = TextPattern.of("sidebar.everyday.carnival_streak",
            "^Catch Streak: (?<streak>[0-9][0-9,]*)$",
            "Catch Streak: 0",
            "Catch Streak: 5");
    /** Source: older SkyHanni, ScoreboardPattern.kt (file since removed, not seen live) carnival.accuracy; OBSERVED */
    static final TextPattern ACCURACY = TextPattern.of("sidebar.everyday.carnival_accuracy",
            "^Accuracy: (?<accuracy>[0-9]+(?:[.][0-9]+)?)%$",
            "Accuracy: 81.82%",
            "Accuracy: 81%");
    /** Source: older SkyHanni, ScoreboardPattern.kt (file since removed, not seen live) carnival.kills; OBSERVED */
    static final TextPattern KILLS = TextPattern.of("sidebar.everyday.carnival_kills",
            "^Kills: (?<kills>[0-9][0-9,]*)$",
            "Kills: 8",
            "Kills: 60");
    /** Source: older SkyHanni, ScoreboardPattern.kt (file since removed, not seen live) timeleft; OBSERVED */
    static final TextPattern TIME_LEFT = TextPattern.of("sidebar.everyday.carnival_time_left",
            "^Time Left: (?<time>[0-9][0-9a-zA-Z:, ]*)$",
            "Time Left: 11",
            "Time Left: 1:05",
            "Time Left: 45s");
    /** Source: SkyHanni CarnivalFruitDigging.kt fruitdigging.started; OBSERVED */
    static final TextPattern FRUIT_START = TextPattern.anchored("chat.everyday.carnival_fruit_start", "Carnival",
            "^\\[NPC\\] Carnival Pirateman: Good luck, matey!$",
            "[NPC] Carnival Pirateman: Good luck, matey!");
    /** Source: SkyHanni CarnivalZombieShootout.kt shootout.start; OBSERVED */
    static final TextPattern SHOOTOUT_START = TextPattern.anchored("chat.everyday.carnival_shootout_start", "Carnival",
            "^\\[NPC\\] Carnival Cowboy: Good luck, pal!$",
            "[NPC] Carnival Cowboy: Good luck, pal!");
    /** Source: SkyHanni CarnivalFruitDigging.kt fruitdigging.end and CarnivalZombieShootout.kt shootout.end; OBSERVED */
    static final TextPattern END = TextPattern.anchored("chat.everyday.carnival_end", "          ",
            "^ {10,}(?<game>Fruit Digging|Catch a Fish|Zombie Shootout)$",
            "                               Fruit Digging",
            "                             Zombie Shootout",
            "          Catch a Fish");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern GAME_COMPLETE = TextPattern.anchored("chat.everyday.carnival_game_complete", "game complete",
            "^ *(?<game>Fruit Digging|Catch a Fish|Zombie Shootout) game complete$",
            "Zombie Shootout game complete",
            "  Fruit Digging game complete");
    /** Source: SkyHanni CarnivalFruitDigging.kt fruitdigging.treasure; OBSERVED */
    static final TextPattern FRUIT_TREASURE = TextPattern.anchored("chat.everyday.carnival_fruit_treasure", "TREASURE!",
            "^TREASURE! There is an? (?<fruit>Bomb|Rum|Mango|Apple|Watermelon|Pomegranate|Coconut|Cherry|Durian|Dragonfruit) nearby[.]$",
            "TREASURE! There is a Durian nearby.",
            "TREASURE! There is an Apple nearby.");
    /** Source: SkyHanni CarnivalFruitDigging.kt fruitdigging.nofruitsnearby; OBSERVED */
    static final TextPattern FRUIT_NONE = TextPattern.anchored("chat.everyday.carnival_fruit_none", "no fruits nearby!",
            "^(?<kind>TREASURE|ANCHOR)! There are no fruits nearby!$",
            "TREASURE! There are no fruits nearby!",
            "ANCHOR! There are no fruits nearby!");
    /** Source: SkyHanni CarnivalFruitDigging.kt fruitdigging.mines; OBSERVED */
    static final TextPattern FRUIT_MINES = TextPattern.anchored("chat.everyday.carnival_fruit_mines", "MINES!",
            "^MINES! There (?:is|are) (?<bombs>[0-9][0-9,]*) bombs? hidden nearby[.]$",
            "MINES! There is 1 bomb hidden nearby.",
            "MINES! There are 2 bombs hidden nearby.",
            "MINES! There are 0 bombs hidden nearby.");
    /** Source: SkyHanni CarnivalFruitDigging.kt fruitdigging.reveal; OBSERVED */
    static final TextPattern FRUIT = TextPattern.of("nametag.everyday.carnival_fruit",
            "^(?<name>Bomb|Rum|Mango|Apple|Watermelon|Pomegranate|Coconut|Cherry|Durian|Dragonfruit)(?: [(][+](?<points>[0-9][0-9,]*)[)])?$",
            "Pomegranate (+300)",
            "Bomb",
            "Rum",
            "Dragonfruit (+1200)",
            "Apple (+100)");
    /** Source: SkyHanni CarnivalReminder.kt carnival.tickets.claimed; OBSERVED */
    static final TextPattern TICKETS_CLAIMED = TextPattern.anchored("chat.everyday.carnival_tickets_claimed", "Carnival",
            "^You claimed Carnival Ticket x(?<count>[0-9][0-9,]*)!$",
            "You claimed Carnival Ticket x25!",
            "You claimed Carnival Ticket x30!");
    /** Source: SkyHanni CarnivalReminder.kt carnival.tickets.already; OBSERVED */
    static final TextPattern TICKETS_ALREADY = TextPattern.anchored("chat.everyday.carnival_tickets_already", "Carnival",
            "^\\[NPC\\] Carnival Leader: You've already claimed your Carnival Tickets for today, but I'm happy to answer any questions you might have[.]$",
            "[NPC] Carnival Leader: You've already claimed your Carnival Tickets for today, but I'm happy to answer any questions you might have.");
    /** Source: SkyHanni CarnivalGoal.kt event.carnival.goals.inventory; OBSERVED */
    static final TextPattern GOALS = TextPattern.of("menu.everyday.carnival_goals",
            "^Carnival Goals$",
            "Carnival Goals");
    /** Source: SkyHanni CarnivalGoal.kt lore; OBSERVED */
    static final TextPattern GOAL_LORE = TextPattern.of("menu.everyday.carnival_goal_lore",
            "^(?<goal>Play 3 games of Fruit Digging[.]|"
            + "Reach 3,?000 score in a single game|"
            + "Dig up 3 Apples in a single game of|"
            + "Dig up 5 unique Fruits in a single|"
            + "Dig up a Dragonfruit[.]|"
            + "Play 3 games of Catch a Fish[.]|"
            + "Catch 30 Fish in a single game of|"
            + "Catch 5 Yellow Fish in a single game|"
            + "Reach a 5 Catch Streak in a single|"
            + "Play 3 games of Zombie Shootout[.]|"
            + "Shoot 60 Zombies in a single game of|"
            + "Shoot 5 Diamond Zombies in a single|"
            + "Shoot 5 Redstone Lamps in a single).*$",
            "Play 3 games of Fruit Digging.",
            "Reach 3,000 score in a single game",
            "Dig up 3 Apples in a single game of",
            "Dig up 5 unique Fruits in a single",
            "Dig up a Dragonfruit.",
            "Play 3 games of Catch a Fish.",
            "Catch 30 Fish in a single game of",
            "Catch 5 Yellow Fish in a single game",
            "Reach a 5 Catch Streak in a single",
            "Play 3 games of Zombie Shootout.",
            "Shoot 60 Zombies in a single game of",
            "Shoot 5 Diamond Zombies in a single",
            "Shoot 5 Redstone Lamps in a single");
    /** Source: SkyHanni CarnivalGoal.kt complete; OBSERVED */
    static final TextPattern GOAL_DONE = TextPattern.of("menu.everyday.carnival_goal_done",
            "^COMPLETE$",
            "COMPLETE");
    /** Source: SkyHanni CarnivalGoal.kt chat; OBSERVED */
    static final TextPattern GOAL = TextPattern.anchored("chat.everyday.carnival_goal", ".",
            "^(?: - )?(?<goal>Play 3 games of Fruit Digging[.]|"
            + "Reach 3,?000 score in a single game of Fruit Digging[.]|"
            + "Dig up 3 Apples in a single game of Fruit Digging[.]|"
            + "Dig up 5 unique Fruits in a single game of Fruit Digging[.]|"
            + "Dig up a Dragonfruit[.]|"
            + "Play 3 games of Catch a Fish[.]|"
            + "Reach 3,?000 score in a single game of Catch a Fish[.]|"
            + "Catch 30 Fish in a single game of Catch a Fish[.]|"
            + "Catch 5 Yellow Fish in a single game of Catch a Fish[.]|"
            + "Reach a 5 Catch Streak in a single game of Catch a Fish[.]|"
            + "Play 3 games of Zombie Shootout[.]|"
            + "Reach 3,?000 score in a single game of Zombie Shootout[.]|"
            + "Shoot 60 Zombies in a single game of Zombie Shootout[.]|"
            + "Shoot 5 Diamond Zombies in a single game of Zombie Shootout[.]|"
            + "Shoot 5 Redstone Lamps in a single game of Zombie Shootout[.])$",
            "Play 3 games of Fruit Digging.",
            " - Play 3 games of Fruit Digging.",
            "Reach 3,000 score in a single game of Fruit Digging.",
            " - Reach 3,000 score in a single game of Fruit Digging.",
            "Dig up 3 Apples in a single game of Fruit Digging.",
            " - Dig up 3 Apples in a single game of Fruit Digging.",
            "Dig up 5 unique Fruits in a single game of Fruit Digging.",
            " - Dig up 5 unique Fruits in a single game of Fruit Digging.",
            "Dig up a Dragonfruit.",
            " - Dig up a Dragonfruit.",
            "Play 3 games of Catch a Fish.",
            " - Play 3 games of Catch a Fish.",
            "Reach 3,000 score in a single game of Catch a Fish.",
            " - Reach 3,000 score in a single game of Catch a Fish.",
            "Catch 30 Fish in a single game of Catch a Fish.",
            " - Catch 30 Fish in a single game of Catch a Fish.",
            "Catch 5 Yellow Fish in a single game of Catch a Fish.",
            " - Catch 5 Yellow Fish in a single game of Catch a Fish.",
            "Reach a 5 Catch Streak in a single game of Catch a Fish.",
            " - Reach a 5 Catch Streak in a single game of Catch a Fish.",
            "Play 3 games of Zombie Shootout.",
            " - Play 3 games of Zombie Shootout.",
            "Reach 3,000 score in a single game of Zombie Shootout.",
            " - Reach 3,000 score in a single game of Zombie Shootout.",
            "Shoot 60 Zombies in a single game of Zombie Shootout.",
            " - Shoot 60 Zombies in a single game of Zombie Shootout.",
            "Shoot 5 Diamond Zombies in a single game of Zombie Shootout.",
            " - Shoot 5 Diamond Zombies in a single game of Zombie Shootout.",
            "Shoot 5 Redstone Lamps in a single game of Zombie Shootout.",
            " - Shoot 5 Redstone Lamps in a single game of Zombie Shootout.");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern GOALS_COMPLETE = TextPattern.anchored("chat.everyday.carnival_goals_complete", "CARNIVAL",
            "^ *CARNIVAL GOALS COMPLETE$",
            "CARNIVAL GOALS COMPLETE",
            "   CARNIVAL GOALS COMPLETE");
    static final List<TextPattern> ALL = List.of(
            AREA, GAME, TOKENS, SCORE, FRUITS, STREAK, ACCURACY, KILLS, TIME_LEFT,
            FRUIT_START, SHOOTOUT_START, END, GAME_COMPLETE, FRUIT_TREASURE, FRUIT_NONE,
            FRUIT_MINES, FRUIT, TICKETS_CLAIMED, TICKETS_ALREADY, GOALS, GOAL_LORE,
            GOAL_DONE, GOAL, GOALS_COMPLETE);
}
