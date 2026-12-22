package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ParkQuestReadTest {
    private final ParkQuestChain birch = ParkQuestChain.ALL.get(1);

    private Optional<ParkQuestRead> read(String... lines) {
        var game = new ReplayHarness();
        var state = game.kernel().services().get(SkyblockState.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
        return ParkQuestRead.read(state.sidebar(), game.session().values().get(SkyblockValues.OBJECTIVE), birch);
    }

    @Test
    void onlyRelevantObjectivesAndFirstProgressInSameSection() {
        assertTrue(read("Slayer Quest", "Revenant Horror V").isEmpty());
        assertTrue(read("Objective", "Revenant Horror V").isEmpty());
        assertTrue(read("Other", "Talk to Charlie").isEmpty());
        var talk = read("Objective", "Talk to CHARLIE", "", "(1/64)").orElseThrow();
        assertEquals("", talk.progress());
        assertFalse(talk.disagrees(birch));
        var logs = read("Objective ⬊", "Collect birch logs", "extra", "(1,024/2k)", "(1/64)").orElseThrow();
        assertEquals(1024, logs.have());
        assertEquals(2000, logs.need());
        assertTrue(logs.disagrees(birch));
        assertEquals(1_500_000, read("Objective ⬇", "Birch", "(1/1.5M)").orElseThrow().need());
        assertFalse(read("Objective", "Birch", "(41/64)").orElseThrow().disagrees(birch));
    }

    @Test
    void guideKeepsTheObjectiveTogether() {
        var game = new ReplayHarness();
        var state = game.kernel().services().get(SkyblockState.class);
        var capture = Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-guide-1.jsonl"));
        for (var frame : capture.facts()) {
            game.accept(frame.fact());
            if (game.session().values().get(SkyblockValues.OBJECTIVE).orElse("").equals("Break a log")) {
                assertTrue(state.sidebar().sections().stream().anyMatch(lines -> lines.size() >= 2
                        && lines.subList(0, 2).equals(List.of("Objective", "Break a log"))));
                return;
            }
        }
        fail("Missing guide objective");
    }
}
