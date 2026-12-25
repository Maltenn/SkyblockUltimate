package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class FightPatternsTest {
    @Test
    void wholeCountdownOnly() {
        for (String example : FightPatterns.TIMER.examples()) {
            assertEquals(example.substring(example.lastIndexOf(' ') + 1),
                    FightPatterns.timer(List.of(example)).orElseThrow());
        }
        assertTrue(FightPatterns.timer(List.of("☠ Sven Packmaster 2M❤", "Spawned by: Me",
                "Time left 02:41", "02:41 left", "1:60")).isEmpty());
    }
}
