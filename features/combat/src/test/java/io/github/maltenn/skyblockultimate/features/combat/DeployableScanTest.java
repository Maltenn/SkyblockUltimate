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
                new NameTag(2, "Alex's", new Vec3(0, 21, 0)),
                new NameTag(3, "Umberella 298s", new Vec3(0, 31, 0)),
                new NameTag(4, "Radiant 999999999999s", origin),
                new NameTag(5, "Chat Radiant 29s", origin));
        var result = scan.read(tags, List.of(), origin, Instant.EPOCH);
        assertEquals(2, result.size());
        assertEquals("Alex", result.getFirst().owner());
        assertEquals("", result.getLast().owner());
        assertTrue(result.getFirst().inRange());
        assertFalse(result.getLast().inRange());
        assertEquals(Instant.ofEpochSecond(65), result.getFirst().end());
        assertEquals(Instant.ofEpochSecond(298), result.getLast().end());
    }

    @Test
    void orbHeadOnlyFillsAMissingTimerAndFlaresUseTicks() {
        var heads = List.of(new HeadStand(1, Optional.of("RADIANT_POWER_ORB"), "", origin, OptionalLong.empty()),
                new HeadStand(2, Optional.of("ALERT_FLARE"), "", origin, OptionalLong.of(1000)),
                new HeadStand(3, Optional.empty(), "abc", origin, OptionalLong.empty()),
                new HeadStand(4, Optional.of("WARNING_FLARE"), "", origin, OptionalLong.empty()));
        var result = scan.read(List.of(new NameTag(7, "Radiant 29s", origin)), heads, origin, Instant.EPOCH);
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
                assertEquals(kind, scan.read(List.of(tag), List.of(), origin, Instant.EPOCH).getFirst().kind());
            }
        }
    }
}
