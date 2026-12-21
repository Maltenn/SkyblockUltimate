package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class PuzzlePatterns {
    /** Source: Skyblocker DungeonPuzzleWidget.java and DungeonScore.java, Odin DungeonListener.kt; OBSERVED */
    public static final TextPattern STATUS = TextPattern.of("tab.dungeon.puzzle_status",
            "(?i)^(?!(?:Dungeon )?Puzzles *:)(?<name>[a-z0-9?][a-z0-9 ?'-]*): *"
                    + "\\[(?<glyph>[^\\[\\]])\\](?: *\\((?<player>\\w*)\\))? *$",
            "Tic Tac Toe: [✦]", "Water Board: [✔] (Alex)", "Teleport Maze: [✦] ",
            "???: [✖]", "Higher Or Lower: [✔] (Player_1)");
    /** Source: SkyHanni TabWidget.kt and Skyblocker DungeonScore.java; OBSERVED */
    public static final TextPattern COUNT = TextPattern.of("tab.dungeon.puzzle_count",
            "(?:Dungeon )?Puzzles: *\\((?<count>[0-9]+)\\)", "Puzzles: (3)", "Puzzles: (0)");
    /** Source: SkyHanni CrashOnTttFail.kt and DungeonArchitectFeatures.kt; OBSERVED */
    public static final TextPattern LOST = TextPattern.anchored("chat.dungeon.puzzle_lost", "PUZZLE FAIL!",
            "^PUZZLE FAIL! (?<player>\\w+) (?<what>.+)$",
            DungeonCallouts.PUZZLE_FAIL.examples().toArray(String[]::new));
    /** Source: SkyHanni DungeonArchitectFeatures.kt, Odin PuzzleSolvers.kt; OBSERVED */
    public static final TextPattern QUIZ_LOST = TextPattern.anchored("chat.dungeon.puzzle_quiz_lost",
            "Oruo the Omniscient", "^\\[STATUE\\] Oruo the Omniscient: (?<player>\\w+) chose the wrong .+$",
            "[STATUE] Oruo the Omniscient: Player1 chose the wrong answer! I shall never forget this moment of misrememberance.");
    /** Source: SkyHanni DungeonChatFilter.kt; OBSERVED */
    public static final TextPattern TTT = TextPattern.anchored("chat.dungeon.puzzle_solved_ttt",
            "PUZZLE SOLVED!", "^PUZZLE SOLVED! (?<player>\\w+) tied Tic Tac Toe!(?: Good job!)?$",
            "PUZZLE SOLVED! Player1 tied Tic Tac Toe! Good job!");
    public static final List<TextPattern> ALL = List.of(STATUS, COUNT, LOST, QUIZ_LOST, TTT);

    private PuzzlePatterns() {}
}
