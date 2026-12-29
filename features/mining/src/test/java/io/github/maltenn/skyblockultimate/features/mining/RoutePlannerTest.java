package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.CommissionPlaces.Source;
import io.github.maltenn.skyblockultimate.features.mining.CommissionPlaces.Spot;
import io.github.maltenn.skyblockultimate.features.mining.RoutePlanner.Need;
import io.github.maltenn.skyblockultimate.features.mining.RoutePlanner.Stop;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoutePlannerTest {
    private static final Vec3 START = new Vec3(0, 0, 0);

    private Spot at(int x) {
        return new Spot(new Vec3(x, 0, 0), Source.SEED);
    }

    @Test
    void groupsAndReevaluatesVeinsAfterEachLeg() {
        var needs = List.of(new Need("Vein", List.of(at(-6), at(7)), "Collector"),
                new Need("Mine", List.of(at(4)), "Mithril"), new Need("Mine", List.of(at(4)), "Titanium"),
                new Need("Other", List.of(at(-5)), "Other"));
        var stops = RoutePlanner.plan(START, needs, 2, null);
        assertEquals(List.of(new Stop(1, "Mine", at(4).pos(), List.of("Mithril", "Titanium"), Source.SEED, 4),
                new Stop(2, "Vein", at(7).pos(), List.of("Collector"), Source.SEED, 3)), stops);
    }

    @Test
    void alphabeticalTiesAndEmptyInput() {
        assertEquals(List.of(), RoutePlanner.plan(START, List.of(), 3, null));
        var needs = List.of(new Need("B", List.of(at(1)), "B"), new Need("A", List.of(at(-1)), "A"));
        assertEquals("A", RoutePlanner.plan(START, needs, 1, null).getFirst().place());
    }
}
