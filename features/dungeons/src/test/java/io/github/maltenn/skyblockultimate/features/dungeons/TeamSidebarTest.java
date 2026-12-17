package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TeamSidebarTest {
    @Test
    void filtersScoreAndPreservesOrder() {
        var rows = TeamSidebar.read(List.of("The Catacombs (F3)", "[H] Ash 5000❤", "[B] Oak 3,120",
                "Cleared: 15%", "[M] Elm 1.1M", "Time Elapsed: 40s", "[T] Bay 10k"));
        assertEquals(List.of("Ash", "Oak", "Elm", "Bay"), rows.stream().map(TeamSidebar.Row::name).toList());
        assertEquals(List.of("healer", "berserk", "mage", "tank"),
                rows.stream().map(r -> r.cls().orElseThrow().id).toList());
        assertEquals(List.of(5000L, 3120L, 1100000L, 10000L),
                rows.stream().map(r -> r.health().orElseThrow()).toList());
        var unknown = TeamSidebar.read(List.of("[X] Ash 100,000,001")).getFirst();
        assertTrue(unknown.cls().isEmpty());
        assertTrue(unknown.health().isEmpty());
    }
}
