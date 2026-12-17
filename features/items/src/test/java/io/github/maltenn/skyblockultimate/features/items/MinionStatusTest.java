package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.List;
import org.junit.jupiter.api.Test;

class MinionStatusTest {
    @Test
    void onlyExplicitProblemsCount() {
        var data = MinionStatus.read(new TabWidget("Minions", "Minions: 20/25", List.of(
                "Snow Minion I", "2x Snow Minion XI [BLOCKED]", "Clay Minion II [Active]", "noise"), true))
                .orElseThrow();
        assertEquals(20, data.placed());
        assertEquals(25, data.slots());
        assertEquals(3, data.entries().size());
        assertEquals(List.of(new MinionStatus.Entry("Snow Minion", 11, 2, "BLOCKED")), data.attention("ACTIVE"));
        assertTrue(data.attention("active, blocked").isEmpty());
        assertTrue(MinionStatus.read(new TabWidget("Minions", "Minions: ?", List.of(), true)).isEmpty());
    }
}
