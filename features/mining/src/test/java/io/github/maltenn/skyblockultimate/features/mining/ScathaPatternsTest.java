package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScathaPatternsTest {
    @Test
    void pets() {
        var names = List.of("Baby Yeti", "Baby Yeti", "Scatha", "Slug", "Rat", "Scatha", "Scatha", "Scatha");
        int i = 0;
        for (String example : ScathaPatterns.PET_DROP.examples()) {
            var match = ScathaPatterns.PET_DROP.compiled().matcher(example);
            assertTrue(match.matches());
            assertEquals(names.get(i), match.group("pet"));
            assertEquals(i < 2 ? "168" : i == 2 || i == 5 || i == 7 ? "124" : null, match.group("mf"));
            i++;
        }
        for (String line : List.of("RARE DROP! Scatha", "PET DROP!", "GREAT CATCH! You caught a [Lvl 1] Squid!")) {
            assertFalse(ScathaPatterns.PET_DROP.compiled().matcher(line).matches());
        }
    }

    @Test
    void tags() {
        for (String line : ScathaPatterns.WORM.examples()) {
            var match = ScathaPatterns.WORM.compiled().matcher(line);
            assertTrue(match.matches());
            boolean worm = !line.contains("Scatha");
            assertEquals(worm ? (line.contains("Stoneworm") ? "Stoneworm" : "Worm") : "Scatha", match.group("kind"));
            assertEquals(line.startsWith("[") ? (worm ? "5" : "10") : null, match.group("level"));
        }
        for (String line : List.of("[Lvl 100] Scatha", "Flaming Worm", "[Lv20] Water Worm 50,000/50,000❤",
                "Poisoned Water Worm", "Pyroclastic Worm", "Silk Worm", "Scatha-in-a-Bottle I", "Worm Membrane")) {
            assertFalse(ScathaPatterns.WORM.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void stonewormIsTheWorm() {
        assertEquals(java.util.Optional.of(WormKind.WORM), WormRead.kind("[Lv5] Stoneworm 5/5❤"));
        assertEquals(java.util.Optional.of(WormKind.SCATHA), WormRead.kind("[Lv10] Scatha 10/10❤"));
    }
}
