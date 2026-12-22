package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import org.junit.jupiter.api.Test;

class BossDeathCuesTest {
    private static void check(TextPattern pattern, String line, String... floors) {
        var matcher = pattern.compiled().matcher(line);
        assertTrue(matcher.matches(), line);
        var match = new TextMatch(pattern, line, matcher.toMatchResult());
        for (String floor : List.of("", "E", "F1", "F2", "F3", "F4", "F5", "F6", "F7",
                "M1", "M2", "M3", "M4", "M5", "M6", "M7")) {
            assertEquals(List.of(floors).contains(floor), BossDeathCues.ends(floor, match), floor + line);
        }
    }

    @Test
    void onlyTheFinalBossEndsEachFloor() {
        var death = BossDeathCues.DEATH;
        var lines = death.examples();
        check(death, lines.get(0), "F1", "M1");
        check(death, lines.get(1), "F2", "M2");
        check(death, lines.get(2), "F3", "M3");
        check(death, lines.get(3), "F6", "M6");
        check(death, "[BOSS] Sadan: NO! THIS IS IMPOSSIBLE!", "F6", "M6");
        check(SplitCues.NECRON.cue(), "[BOSS] Necron: All this, for nothing...", "F7");
        for (String line : LividPatterns.FOUND.examples()) check(LividPatterns.FOUND, line, "F5", "M5");
    }

    @Test
    void rejectPhasesPlayersAndWrongSpeakers() {
        for (String line : List.of("[BOSS] Bonzo: Oh I'm dead!",
                "[BOSS] Scarf: Don't get too excited though.",
                "[BOSS] The Professor: I see. You have forced me to use my ultimate technique.",
                "[BOSS] Sadan: You did it. I understand now, you have earned my respect.",
                "Bonzo: Alright, maybe I'm just weak after all..", "[BOSS] Bonzo: Whatever...")) {
            assertFalse(BossDeathCues.DEATH.compiled().matcher(line).matches(), line);
        }
    }
}
