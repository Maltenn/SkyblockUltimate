package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Trail;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GateWatchTest {
    /** The Plaza's entrance at -10 70 -4, from 112 blocks away: 20 seconds. */
    private static final Vec3 FEET = new Vec3(-121.5, 70, -3.5), GATE = new Vec3(-9.5, 70, -3.5), BEHIND = new Vec3(20.5, 70, -3.5);
    private final GateWatch watch = new GateWatch(RiftGates.TIMES);

    private static Trail way(Vec3... points) {
        Route route = points.length == 0 ? Route.NONE : new Route(List.of(points), true, points[points.length - 1]);
        return new Trail() {
            @Override public Route to(Vec3 feet, Vec3 target) { return route; }
            @Override public Route to(Vec3 feet, double x, double z) { return route; }
        };
    }

    @Test
    void readsItsOwnListAndLeavesOutWhatItCannotRead() {
        var gates = new RiftGates(RiftGates.TIMES);
        assertEquals(480, gates.seconds("Village Plaza"));
        assertEquals(210, gates.seconds("Mirrorverse"));
        assertEquals(0, gates.seconds("Colosseum"));
        gates = new RiftGates("colosseum 15:00, nowhere 3:00, West Village, Living Cave 5:70");
        assertEquals(900, gates.seconds("Colosseum"));
        assertEquals(0, gates.seconds("Living Cave"));
        assertEquals(0, gates.seconds("Village Plaza"));
        for (String zone : List.of("Black Lagoon", "West Village", "Mirrorverse", "Village Plaza", "Living Cave", "Colosseum", "Mountaintop"))
            assertFalse(RiftGates.entrances(zone).isEmpty(), zone);
        assertEquals(Optional.of("Mountaintop"), RiftGates.zone("Time Chamber"));
        assertEquals(Optional.empty(), RiftGates.zone("Wyld Woods"));
        assertEquals(Set.of("Living Cave", "Village Plaza", "West Village", "Black Lagoon"), RiftGates.passed("Living Cave"));
    }

    @Test
    void countsTheWalkToAGateOnTheWay() {
        watch.lead(BEHIND, "Shen", way(FEET, GATE, BEHIND));
        assertEquals("Village Plaza needs about 8m 0s · about 7m 50s left when you get there", watch.ask(FEET, 490, 1).orElseThrow());
        assertFalse(watch.asking(), "said once");
        watch.lead(BEHIND, "Shen", way(FEET, GATE, BEHIND));
        assertEquals("Village Plaza needs about 8m 0s · you have 7m 40s", watch.ask(FEET, 460, 1).orElseThrow());
        watch.lead(BEHIND, "Shen", way(FEET, GATE, BEHIND));
        assertEquals(Optional.empty(), watch.ask(FEET, 501, 1), "enough");
        watch.lead(BEHIND, "Shen", way(FEET, GATE, BEHIND));
        assertEquals(Optional.empty(), watch.ask(FEET, 485, 0), "the time stands still");
        // Been in the Living Cave on this visit: the Plaza is behind us.
        watch.area("Living Stillness");
        watch.lead(BEHIND, "Shen", way(FEET, GATE, BEHIND));
        assertEquals(Optional.empty(), watch.ask(FEET, 100, 1));
    }

    @Test
    void withoutAWayOnlyTheZoneItselfCounts() {
        watch.lead(GATE, "Village Plaza", way());
        for (int i = 0; i < 5; i++) assertEquals(Optional.empty(), watch.ask(FEET, 400, 1), "ways load late");
        assertTrue(watch.ask(FEET, 400, 1).isPresent());
        watch.lead(BEHIND, "Shen", way());
        for (int i = 0; i < 6; i++) assertEquals(Optional.empty(), watch.ask(FEET, 400, 1));
        assertFalse(watch.asking());
        // No time is known for this one, also when the walk takes longer than what is left.
        watch.lead(BEHIND, "Colosseum", way());
        for (int i = 0; i < 6; i++) assertEquals(Optional.empty(), watch.ask(FEET, 10, 1));
    }

    private Optional<String> walk(double from, double to) {
        for (double x = from; x < to; x += 5) {
            var text = watch.approach(new Vec3(x, 70, -3.5), 300);
            if (text.isPresent()) return text;
        }
        return Optional.empty();
    }

    @Test
    void speaksOnceWhenWalkingUpToAKnownZone() {
        assertEquals(Optional.empty(), walk(-60, -9), "never been there");
        watch.known("Village Plaza,Nonsense");
        assertEquals("Village Plaza", watch.known());
        for (int i = 0; i < 10; i++) assertEquals(Optional.empty(), watch.approach(new Vec3(-20, 70, -3.5), 300), "standing beside it");
        assertEquals("Village Plaza needs about 8m 0s · you have 5m 0s", walk(-60, -9).orElseThrow());
        assertEquals(Optional.empty(), walk(-60, -9), "once for each visit");
    }
}
