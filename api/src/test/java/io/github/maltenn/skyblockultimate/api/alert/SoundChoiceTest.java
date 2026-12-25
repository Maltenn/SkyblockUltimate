package io.github.maltenn.skyblockultimate.api.alert;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class SoundChoiceTest {
    @Test void roundTrips() {
        for (String spec : List.of("PING", "level_up", "bell", "rare", "warning", "none", "game:other:a.b",
                "GAME:block.chime 0.7 1.5", "file:\"rare drop.ogg\" 70%", "file:a_(b)",
                "file:a.WAV", "file:a.Mp3", "bell 120% -1", "file:x 0 3")) {
            var choice = SoundChoice.parse(spec).orElseThrow();
            assertEquals(choice, SoundChoice.parse(choice.spec()).orElseThrow());
        }
        assertEquals("x.ogg", SoundChoice.parse("file:x").orElseThrow().name());
        assertEquals(0.6, SoundChoice.parse(" bell  60% ").orElseThrow().volume());
        assertEquals("bell 1.0 0.5", SoundChoice.parse("bell 2 0").orElseThrow().spec());
        assertEquals("minecraft:a", SoundChoice.parse("game:a").orElseThrow().name());
    }

    @Test void rejectsUnsafeOrInvalid() {
        for (String spec : List.of("file:../x.ogg", "file:a/b.ogg", "file:C:x.ogg", "file:.hidden.ogg",
                "file:x.flac", "game:Bad Id", "", "file:", "file:x\\y", "file:\"\"", "bell NaN", "bell 1 2%")) {
            assertTrue(SoundChoice.parse(spec).isEmpty(), spec);
        }
    }
}
