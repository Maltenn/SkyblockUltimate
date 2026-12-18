package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.List;
import org.junit.jupiter.api.Test;

class KeepNameTest {
    @Test
    void avoidsOverwritingAndDuplicating() {
        var entry = new IncomingShares.Entry("hub", "Alice", Channel.PARTY, 1, 2, 3,
                "§b" + "x".repeat(40), 0, 1, false);
        String name = "Alice " + "x".repeat(26);
        assertEquals(name, KeepName.resolve(entry, List.of()).name());
        var saved = List.of(new Waypoint(name.toLowerCase(java.util.Locale.ROOT), 4, 2, 3, 0),
                new Waypoint(name.substring(0, 30) + " 2", 5, 2, 3, 0));
        assertEquals(name.substring(0, 30) + " 3", KeepName.resolve(entry, saved).name());
        assertTrue(KeepName.resolve(entry, List.of(new Waypoint("other", 1, 2, 3, 0))).already());
    }
}
