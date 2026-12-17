package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class LeapRosterMembersTest {
    @Test
    void snapshotKeepsOrderAndGhostDetails() {
        var roster = new LeapRoster();
        roster.tab(List.of("Zen (Mage XLII)", "Ash (Tank XL)"));
        var before = roster.members();
        roster.tab(List.of("Ash (Tank XL)", "Zen (DEAD)"));
        assertEquals("Zen", before.getFirst().name());
        assertFalse(before.getFirst().dead());
        var ghost = roster.members().getLast();
        assertEquals("Zen", ghost.name());
        assertTrue(ghost.dead());
        assertEquals(DungeonClass.MAGE, ghost.cls().orElseThrow());
        assertEquals(42, ghost.level().orElseThrow());
    }
}
