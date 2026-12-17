package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaSharePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DianaSharePatternsTest {
    @Test
    void catalogue() {
        for (var pattern : ALL)
            for (String example : pattern.examples())
                assertTrue(pattern.compiled().matcher(example).matches(), example);
        for (String note : NOTE.examples()) {
            var match = NOTE.compiled().matcher(note);
            assertTrue(match.matches());
            assertEquals(RareKind.of(note).orElse(RareKind.INQUISITOR), kind(match.group("kind")));
        }
        for (String text : List.of("Vanquisher", "Minos Hunter", "Minos Champion", "boss at",
                "Gaia Construct", "Sphinxes", "NotInquisitor"))
            assertFalse(NOTE.compiled().matcher(text).matches(), text);
        for (String text : List.of("Inquisitor dead?", "is the inquisitor dead",
                "x: 1, y: 2, z: 3 | Minos Inquisitor", "[SBO] Sphinx!"))
            assertFalse(DEAD.compiled().matcher(text).matches(), text);
        for (String text : List.of("☠ Defeated Minos Inquisitor", "☠ Voidgloom Seraph 15M❤"))
            assertFalse(PLAYER_DEATH.compiled().matcher(text).matches(), text);
    }

    @Test
    void channels() {
        for (String line : List.of("Party > [MVP+] Alice: [SBO] Minos Inquisitor died ~k3pq",
                "Party > User Name: Inquisitor dead!", "Party > Alice: [SBO] Took 1m 12s to kill the Minos Inquisitor!")) {
            var chat = ChatCoordPatterns.CHANNEL.compiled().matcher(line);
            assertTrue(chat.matches());
            var dead = DEAD.compiled().matcher(chat.group("message"));
            assertTrue(dead.matches());
            assertEquals(RareKind.INQUISITOR, kind(dead.group("kind")));
        }
    }
}
