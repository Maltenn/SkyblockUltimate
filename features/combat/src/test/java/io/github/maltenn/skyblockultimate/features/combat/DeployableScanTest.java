package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.DeployablePatterns;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class DeployableScanTest {
    private final DeployableScan scan = new DeployableScan(DeployablePatterns.TIMER.compiled(),
            DeployablePatterns.OWNER.compiled());
    private final Vec3 origin = new Vec3(0, 0, 0);

    @Test
    void timersAreWholeLinesWithOptionalMinutesAndVerticalRange() {
        var tags = List.of(new NameTag(1, "Plasmaflux 1m 5s", new Vec3(0, 20, 0)),
                new NameTag(2, "Spawned by: Alex", new Vec3(0, 19.5, 0)),
                new NameTag(3, "Umberella 298s", new Vec3(0, 31, 0)),
                new NameTag(4, "Radiant 999999999999s", origin),
                new NameTag(5, "Chat Radiant 29s", origin));
        var result = scan.read(tags, List.of(), List.of(), origin, Instant.EPOCH);
        assertEquals(2, result.size());
        assertEquals("", result.getFirst().owner()); // an orb has no owner line: that is a boss in it
        assertEquals("", result.getLast().owner());
        assertTrue(result.getFirst().inRange());
        assertFalse(result.getLast().inRange());
        assertEquals(Instant.ofEpochSecond(65), result.getFirst().end());
        assertEquals(Instant.ofEpochSecond(298), result.getLast().end());
    }

    @Test
    void theFirstLanternHasTwoNames() {
        for (String name : List.of("Golemheart Lantern", "Dwarven Lantern")) {
            var seen = scan.read(List.of(new NameTag(1, name + " 298s", origin)), List.of(), List.of(), origin, Instant.EPOCH);
            assertEquals("Golemheart Lantern", seen.getFirst().kind().label);
        }
    }

    @Test
    void orbHeadOnlyFillsAMissingTimerAndFlaresUseTicks() {
        var heads = List.of(new HeadStand(1, Optional.of("RADIANT_POWER_ORB"), "", origin, OptionalLong.empty()),
                new HeadStand(2, Optional.of("ALERT_FLARE"), "", origin, OptionalLong.of(1000)),
                new HeadStand(3, Optional.empty(), "abc", origin, OptionalLong.empty()),
                new HeadStand(4, Optional.of("WARNING_FLARE"), "", origin, OptionalLong.empty()));
        var result = scan.read(List.of(new NameTag(7, "Radiant 29s", origin)), heads, List.of(), origin, Instant.EPOCH);
        assertEquals(3, result.size());
        assertEquals(Instant.ofEpochSecond(29), result.getFirst().end());
        assertEquals(Instant.ofEpochSecond(130), result.get(1).end());
        assertTrue(result.getLast().estimated());
        assertEquals(Instant.ofEpochSecond(180), result.getLast().end());
    }

    @Test
    void everyTimedKindHasAMatchingName() {
        for (var kind : DeployableKind.values()) {
            if (!kind.category.equals("flare")) {
                var tag = new NameTag(1, kind.label + " 12s", origin);
                assertEquals(kind, scan.read(List.of(tag), List.of(), List.of(), origin, Instant.EPOCH).getFirst().kind());
            }
        }
    }

    @Test
    void flaresAreKnownByTheirSkinInEitherSlot() {
        var worn = List.of(stand(1, "22e2bf6c1ec330247927ba63479e5872ac66b06903c86c82b52dac9f1c971458", 100),
                stand(2, "9d2bf9864720d87fd06b84efa80b795c48ed539b16523c3b1f1990b40c003f6b", 0),
                stand(3, "0123456789abcdef", 0));
        var held = List.of(stand(4, "c0062cc98ebda72a6a4b89783adcef2815b483a01d73ea87b3df76072a89d13b", 3600),
                stand(1, "22e2bf6c1ec330247927ba63479e5872ac66b06903c86c82b52dac9f1c971458", 100),
                new HeadStand(5, Optional.of("OVERFLUX_POWER_ORB"), "orb", origin, OptionalLong.of(0)));
        var result = scan.read(List.of(), worn, held, origin, Instant.EPOCH);
        assertEquals(List.of(DeployableKind.WARNING, DeployableKind.ALERT, DeployableKind.SOS),
                result.stream().map(DeployableScan.Seen::kind).toList());
        assertEquals(List.of(175L, 180L, 0L), result.stream().map(seen -> seen.end().getEpochSecond()).toList());
    }

    private static HeadStand hole(int id, double y) {
        return new HeadStand(id, Optional.of("MEDIUM_POCKET_BLACK_HOLE"), "hole", new Vec3(0, y, 0), OptionalLong.of(2));
    }

    private static NameTag line(int id, String text, double y) {
        return new NameTag(id, text, new Vec3(0, y, 0));
    }

    @Test
    void aBlackHoleIsKnownBeforeItsTimeAndByItsOwnLine() {
        var bare = scan.read(List.of(line(2, "Spawned by: Alex", 2.19), line(3, "Black Hole", 2.69)),
                List.of(hole(1, 0)), List.of(), origin, Instant.EPOCH);
        assertEquals(1, bare.size());
        assertEquals(1, bare.getFirst().id());
        assertEquals(DeployableKind.BLACK_HOLE, bare.getFirst().kind());
        assertEquals("Alex", bare.getFirst().owner());
        assertEquals(null, bare.getFirst().end());
        // A boss under the hole has the same words lower down, or almost where the hole's own line hangs.
        var timed = scan.read(List.of(line(7, "Spawned by: Boss_Owner", 2.4), line(8, "Spawned by: Boss_Owner", 1.2),
                line(2, "Spawned by: Alex", 2.14), line(3, "Black Hole 179s", 2.69)),
                List.of(hole(1, 0)), List.of(), origin, Instant.EPOCH);
        assertEquals("Alex", timed.getFirst().owner());
        assertEquals(Instant.ofEpochSecond(179), timed.getFirst().end());
        assertEquals("", scan.read(List.of(line(8, "Spawned by: Boss_Owner", 1.2), line(3, "Black Hole 179s", 2.69)),
                List.of(), List.of(), origin, Instant.EPOCH).getFirst().owner());
    }

    @Test
    void aNewBlackHoleDoesNotTakeTheTimerOfTheOldOneAboveIt() {
        // Recorded: for one read both stand there, the new one without its tag.
        var old = List.of(line(5, "Spawned by: Alex", 3.07), line(6, "Black Hole 145s", 3.57));
        var result = scan.read(old, List.of(hole(9, 0), hole(4, .76)), List.of(), origin, Instant.EPOCH);
        assertEquals(List.of(9, 4), result.stream().map(DeployableScan.Seen::id).toList());
        assertEquals(null, result.getFirst().end());
        assertEquals("", result.getFirst().owner());
        assertEquals(Instant.ofEpochSecond(145), result.getLast().end());
    }

    @Test
    void theItemInYourHandNamesTheKind() {
        for (var kind : DeployableKind.values()) {
            assertEquals(kind, DeployableKind.of(kind.item));
        }
        for (String size : List.of("SMALL", "MEDIUM", "LARGE")) {
            assertEquals(DeployableKind.BLACK_HOLE, DeployableKind.of(size + "_POCKET_BLACK_HOLE"));
        }
        assertEquals(null, DeployableKind.of("ASPECT_OF_THE_END"));
    }

    private HeadStand stand(int id, String texture, long age) {
        return new HeadStand(id, Optional.empty(), texture, origin, OptionalLong.of(age));
    }
}
