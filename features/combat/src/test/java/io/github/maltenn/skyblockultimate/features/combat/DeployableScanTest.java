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
        var result = scan.read(tags, List.of(), List.of(), origin, Instant.EPOCH);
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

    private HeadStand stand(int id, String texture, long age) {
        return new HeadStand(id, Optional.empty(), texture, origin, OptionalLong.of(age));
    }
}
