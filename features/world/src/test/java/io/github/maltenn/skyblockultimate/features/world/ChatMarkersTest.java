package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.ChatMarkers.Marker;
import io.github.maltenn.skyblockultimate.features.world.CoordinateParser.Found;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChatMarkersTest {
    private final ChatMarkers markers = new ChatMarkers(30, 2);

    private Marker add(String island, String sender, int x, long now) {
        return markers.add(island, sender, Channel.PARTY, new Found(x, 70, 20, ""), List.of(), now).orElseThrow();
    }

    @Test
    void replacesAcrossIslandsAndKeepsOtherCallers() {
        add("hub", "Alice", 12, 0);
        Marker moved = add("garden", "ALICE", 12, 100);
        assertEquals(List.of(moved), markers.current(100));
        add("garden", "Bob", 13, 200);
        add("hub", "alice", 50, 300);
        assertEquals("Bob", markers.current(300).getFirst().label());
    }

    @Test
    void mergeRefreshesAndProtectsFromEviction() {
        add("hub", "Alice", 12, 0);
        add("hub", "Carol", 50, 100);
        Marker merged = markers.add("hub", "Bob", Channel.PRIVATE, new Found(15, 70, 20, ""),
                List.of(), 200).orElseThrow();
        assertEquals("Alice + Bob", merged.label());
        assertEquals(12, merged.x());
        assertEquals(Channel.PARTY, merged.channel());
        assertEquals(200, merged.refreshedMillis());
        Marker third = add("hub", "Dan", 10, 300);
        assertEquals("Alice +2", third.label());
        Marker newest = add("hub", "Eve", 60, 400);
        assertEquals(List.of(third, newest), markers.current(400));
        markers.configure(30, 1, 400);
        assertEquals(List.of(newest), markers.current(400));
    }

    @Test
    void ignoresOtherWaypointsAndClipsWithoutSplittingEmoji() {
        Marker first = markers.add("hub", "Alice", Channel.PARTY, new Found(12, 70, 20, "x".repeat(23) + "🌍!"),
                List.of(), 0).orElseThrow();
        assertTrue(first.waypoint().name().endsWith("x…"));
        assertTrue(markers.add("hub", "Bob", Channel.GUILD, new Found(12, 73, 20, ""),
                List.of(first.waypoint()), 100).isEmpty());
        assertEquals(List.of(first), markers.current(100));
    }

    @Test
    void fadesAndExpiresFromRefresh() {
        add("hub", "Alice", 12, 0);
        Marker m = add("hub", "Bob", 12, 1000);
        assertEquals(1.0, markers.alpha(m, 21000));
        assertEquals(0.625, markers.alpha(m, 26000));
        assertEquals(0.25, markers.alpha(m, 31000));
        assertEquals(List.of(m), markers.current(30999));
        assertTrue(markers.current(31000).isEmpty());
    }

    @Test
    void arrivalNeedsGraceAndBothDistanceLimits() {
        Marker m = add("hub", "Alice", 12, 0);
        Vec3 c = m.waypoint().center();
        assertTrue(markers.refresh("hub", Optional.of(c), 2999).isEmpty());
        assertTrue(markers.refresh("hub", Optional.of(c.add(4, 0, 1)), 3000).isEmpty());
        assertTrue(markers.refresh("hub", Optional.of(c.add(0, -6.1, 0)), 3000).isEmpty());
        assertEquals(List.of(m), markers.refresh("hub", Optional.of(c.add(4, 6, 0)), 3000));
        assertTrue(markers.current(3000).isEmpty());
    }

    @Test
    void onlyInstancesAreLostOnDeparture() {
        Marker hub = add("hub", "Alice", 12, 0);
        markers.refresh("garden", Optional.of(hub.waypoint().center()), 4000);
        for (String instance : List.of("dungeon", "mineshaft", "kuudra")) {
            add(instance, "Bob", 12, 5000);
            markers.refresh("hub", Optional.empty(), 6000);
            assertEquals(List.of(hub), markers.current(6000));
        }
    }
}
