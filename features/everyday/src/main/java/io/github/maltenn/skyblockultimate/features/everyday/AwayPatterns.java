package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class AwayPatterns {
    /** Source: SkyHanni SkyBlockKickDuration.kt misc.kickduration.kicked, Odin DungeonQueue.kt kickedJoiningRegex; OBSERVED */
    static final TextPattern KICKED = TextPattern.anchored("chat.everyday.kicked", "were ",
            "You were kicked while joining that server!|(?:A|An) (?:exception|kick) occurred in your connection,"
                    + " so you were put in the SkyBlock [Ll]obby!",
            "You were kicked while joining that server!",
            "A kick occurred in your connection, so you were put in the SkyBlock lobby!",
            "An exception occurred in your connection, so you were put in the SkyBlock Lobby!");

    /** Source: SkyHanni SkyBlockKickDuration.kt misc.kickduration.problemjoining; OBSERVED */
    static final TextPattern JOIN_PROBLEM = TextPattern.anchored("chat.everyday.join_problem", "problem joining",
            "There was a problem joining SkyBlock, try again in a moment!",
            "There was a problem joining SkyBlock, try again in a moment!");

    private AwayPatterns() {}
}
