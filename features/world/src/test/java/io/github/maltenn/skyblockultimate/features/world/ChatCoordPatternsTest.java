package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    void excludesServerMessagesAndOutgoingWhispers() {
        for (String prefix : List.of("[NPC] Name", "[BOSS] Name", "[23] [NPC] Name", "[1] ♲ [BOSS] Name",
                "To [MVP+] Name", "Server", "[MVP+] Name", "Party > NameTooLongForChat")) {
            String line = prefix + ": 12 70 -30";
            assertTrue(ChatCoordPatterns.ALL.stream().noneMatch(p -> p.compiled().matcher(line).matches()), line);
        }
    }
}
