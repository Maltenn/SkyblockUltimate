package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SupplyGuideTest {
    private static final Vec3 PLAYER = new Vec3(0, 64, 0);
    private static final Vec3 NEAR = PLAYER.add(3, 0, 0);
    private static final Vec3 FAR = PLAYER.add(20, 0, 0);
    private static final SupplyGuide.Options ALL = options(false, false);

    private static SupplyGuide.Options options(boolean nearest, boolean line) {
        return new SupplyGuide.Options(true, nearest, true, true, line, 1, 2, 3);
    }

    private static SupplyRun.Snapshot state(SupplyRun.Phase phase, boolean carrying) {
        return new SupplyRun.Snapshot(phase, 2, 6, carrying, List.of(FAR, NEAR),
                List.of(FAR, NEAR));
    }

    @Test
    void closestFirstAndOptionalLine() {
        var run = state(SupplyRun.Phase.SUPPLIES, false);
        var guide = SupplyGuide.draw(run, PLAYER, ALL);
        assertEquals(new SupplyGuide.Target(SupplyGuide.Kind.PILE, NEAR, 3), guide.target());
        assertEquals(List.of(new Shape.Beam(NEAR, 2), new Shape.Label(NEAR, "Supply", 2, true, true),
                new Shape.Beam(FAR, 1), new Shape.Label(FAR, "Supply", 1, true, true)), guide.shapes());
        var nearest = SupplyGuide.draw(run, PLAYER, options(true, true));
        assertEquals(3, nearest.shapes().size());
        assertTrue(nearest.shapes().contains(new Shape.Line(PLAYER.add(0, 1.5, 0), NEAR, 2, true)));
    }

    @Test
    void onlyOpenDestinationsWhenCarrying() {
        var run = new SupplyRun(new SupplyRun.Arena(List.of()));
        run.picked(Instant.EPOCH);
        run.scan(List.of(), List.of(new NameTag(1, "✔", PLAYER),
                new NameTag(2, "Supply here", NEAR),
                new NameTag(3, "Supply here", FAR)), PLAYER, Instant.EPOCH);
        var guide = SupplyGuide.draw(run.snapshot(), PLAYER, ALL);
        assertEquals(new SupplyGuide.Target(SupplyGuide.Kind.DROP, NEAR, 3), guide.target());
        assertEquals(List.of(new Shape.Beam(NEAR, 2), new Shape.Label(NEAR, "Drop here", 2, true, true),
                new Shape.Label(FAR, "Drop here", 3, true, false)), guide.shapes());
    }

    @Test
    void fuelGoesToTheBallistaAndOtherPhasesAreEmpty() {
        var fuel = SupplyRun.Phase.FUEL;
        assertTrue(SupplyGuide.draw(state(fuel, false), PLAYER, ALL).shapes()
                .contains(new Shape.Label(NEAR, "Fuel", 2, true, true)));
        assertEquals(CrateSpot.BALLISTA, SupplyGuide.draw(state(fuel, true), PLAYER, ALL).target().position());
        for (var phase : List.of(SupplyRun.Phase.BUILD, SupplyRun.Phase.BOSS)) {
            var guide = SupplyGuide.draw(state(phase, true), PLAYER, ALL);
            assertTrue(guide.shapes().isEmpty());
            assertEquals(SupplyGuide.Kind.NONE, guide.target().kind());
        }
    }

    @Test
    void boundedShapesAndColorFallback() {
        var piles = IntStream.range(0, 40).mapToObj(i -> PLAYER.add(i, 0, 0)).toList();
        var run = new SupplyRun.Snapshot(SupplyRun.Phase.SUPPLIES, 0, 6, false, piles, List.of());
        assertEquals(12, SupplyGuide.draw(run, PLAYER, options(false, true)).shapes().size());
        assertEquals(0xFF55FFFF, ColorCode.of("bad", KuudraSupplies.COLOR_TARGET));
        assertEquals(0x12345678, ColorCode.of("12345678", KuudraSupplies.COLOR_TARGET));
    }

    @Test
    void thePileOfTheCallComesFirst() {
        var run = state(SupplyRun.Phase.SUPPLIES, true);
        assertEquals(NEAR, SupplyGuide.draw(run, PLAYER, ALL, null).target().position());
        assertEquals(FAR, SupplyGuide.draw(run, PLAYER, ALL, FAR.add(1, 9, 0)).target().position());
        assertEquals(NEAR, SupplyGuide.draw(run, PLAYER, ALL, FAR.add(30, 0, 0)).target().position(), "Already full");
        var looking = state(SupplyRun.Phase.SUPPLIES, false);
        assertEquals(NEAR, SupplyGuide.draw(looking, PLAYER, ALL, FAR).target().position(), "Only for a crate in hand");
    }
}
