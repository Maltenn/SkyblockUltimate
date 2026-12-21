package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatCoordPatternsTest {
    @Test
    void examplesAndPlayerFields() {
        for (TextPattern pattern : ChatCoordPatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        for (String prefix : List.of("Party > [MVP+] Alice", "Guild > [VIP] Alice [Rank]", "Officer > Alice",
                "Guild > ⚔ [MVP++] Alice", "[42] ♫ [✌] [Buddy ツ] [MVP+] Alice",
                "Co-op > Alice", "From Alice", "From [MVP+] Alice", "[287] ♲ [MVP+] Alice", "[12] Alice")) {
            String line = prefix + ": 12 70 -30";
            var matches = ChatCoordPatterns.ALL.stream().map(p -> p.compiled().matcher(line))
                    .filter(m -> m.matches()).toList();
            assertEquals(1, matches.size(), line);
            var match = matches.getFirst();
            if (prefix.contains(" > ")) assertEquals(prefix.split(" ")[0], match.group("channel"));
            assertEquals("Alice", match.group("sender"));
            assertEquals("12 70 -30", match.group("message"));
        }
    }

    @Test
    void stashLinesAreNotWhispers() {
        assertFalse(ChatCoordPatterns.PRIVATE.compiled().matcher("From stash: Pufferfish").matches());
        assertFalse(ChatCoordPatterns.PRIVATE.compiled().matcher("From stash: Wheat").matches());
    }

    @Test
    void levelHiddenRequiresAxesAndRejectsNonPlayers() {
        for (String prefix : List.of("Alice", "[MVP++] Alice")) {
            var match = ChatCoordPatterns.PUBLIC.compiled().matcher(prefix + ": x: 12, y: 70, z: -30");
            assertTrue(match.matches());
            assertEquals("Alice", match.group("sender"));
        }
        for (String prefix : List.of("Server", "[NPC] Alice", "[BOSS] Alice", "To Alice"))
            assertTrue(ChatCoordPatterns.ALL.stream().noneMatch(p ->
                    p.compiled().matcher(prefix + ": x: 12, y: 70, z: -30").matches()));
    }

    @Test
    void excludesServerMessagesAndOutgoingWhispers() {
        for (String prefix : List.of("[NPC] Name", "[BOSS] Name", "[23] [NPC] Name", "[1] ♲ [BOSS] Name",
                "To [MVP+] Name", "Server", "[MVP+] Name", "Party > NameTooLongForChat")) {
            String line = prefix + ": 12 70 -30";
            assertTrue(ChatCoordPatterns.ALL.stream().noneMatch(p -> p.compiled().matcher(line).matches()), line);
        }
    }
}
