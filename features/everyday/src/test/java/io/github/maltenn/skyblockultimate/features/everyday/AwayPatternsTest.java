package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.AwayPatterns.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class AwayPatternsTest {
    @Test void observed() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni SkyBlockKickDuration.kt misc.kickduration.kicked, Odin DungeonQueue.kt kickedJoiningRegex", KICKED);
        catalog.observed("SkyHanni SkyBlockKickDuration.kt misc.kickduration.problemjoining", JOIN_PROBLEM);
        for (var pattern : List.of(KICKED, JOIN_PROBLEM)) {
            for (String example : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(example).matches());
            for (String line : List.of("[MVP+] Alex: You were kicked while joining that server!",
                    "You have been kicked from the party by [MVP+] Alex",
                    "You are no longer allowed to access this instance!",
                    "Exception Connecting:ReadTimeoutException : null")) {
                assertFalse(catalog.compiled(pattern).matcher(line).matches(), line);
            }
        }
    }

    @Test void variants() {
        for (String article : List.of("A", "An")) {
            for (String reason : List.of("kick", "exception")) {
                for (String lobby : List.of("lobby", "Lobby")) {
                    String line = article + " " + reason + " occurred in your connection, so you were put in the SkyBlock " + lobby + "!";
                    assertTrue(KICKED.compiled().matcher(line).matches());
                }
            }
        }
    }
}
