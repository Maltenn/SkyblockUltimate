package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class BlessingFooterTest {
    @Test
    void sections() {
        assertFalse(BlessingFooter.read(List.of()).section());
        assertFalse(BlessingFooter.read(List.of("Active Effects")).section());
        assertTrue(BlessingFooter.read(List.of("Dungeon Buffs")).section());
        assertEquals(new BlessingFooter.Reading(true, Map.of()), BlessingFooter.read(BlessingPatterns.NONE.examples()));
        var reading = BlessingFooter.read(List.of("Active Effects", "Dungeon Buffs", "Cookie Buff",
                " Blessing of Life V ", "Blessing of Life II", "Blessing of Time LI", "Blessing of Luck X extra"));
        assertEquals(Map.of("Life", 5, "Luck", 10), reading.levels());
        assertEquals(new BlessingFooter.Reading(true, Map.of("Power", 29)),
                BlessingFooter.read(List.of("Blessing of Power XXIX")));
    }
}
