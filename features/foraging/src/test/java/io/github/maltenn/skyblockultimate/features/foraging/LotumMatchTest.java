package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.foraging.CritterSight.Sighting;
import java.util.*;
import org.junit.jupiter.api.Test;

class LotumMatchTest {
    private final LotumMatch match = new LotumMatch();
    private final BodySeen frog = frog(1, 0);

    private static BodySeen frog(int id, double x) {
        var p = new Vec3(x, 64, 0);
        return new BodySeen(id, "minecraft:frog", "", p, Box.around(p, .5, .5));
    }

    private static NameTag tag(int id, double x, double height) {
        return new NameTag(id, "Lotum", new Vec3(x, 64 + height, 0));
    }

    @Test void namedBodyReservesItsTag() {
        var mob = new Mob(1, "Lotum", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.empty(), false, List.of("Lotum"), frog.position(), Optional.of(frog.box()));
        assertEquals(List.of(new Sighting(1, CritterKind.LOTUM, frog.position(), mob.box(), true)),
                match.read(List.of(mob), List.of(tag(10, 0, 1)), List.of(frog, frog(2, .5))));
    }

    @Test void requiresBothAndChecksTheThreeDimensionalDistance() {
        assertEquals(1, match.read(List.of(), List.of(tag(10, 1.4, 5)), List.of(frog)).size());
        assertEquals(1, match.read(List.of(), List.of(tag(10, 0, 6)), List.of(frog)).size());
        for (var tag : List.of(tag(10, 1.6, 5), tag(10, 0, -1), tag(10, 1, 6))) {
            assertTrue(match.read(List.of(), List.of(tag), List.of(frog)).isEmpty());
        }
        assertTrue(match.read(List.of(), List.of(), List.of(frog)).isEmpty());
        assertTrue(match.read(List.of(), List.of(tag(10, 0, 1)), List.of()).isEmpty());
    }

    @Test void closestPairWinsEvenWhenReadLast() {
        var tags = List.of(tag(10, .7, 2), tag(11, 0, 1));
        var bodies = List.of(frog(2, 1.6), frog);
        assertEquals(List.of(1, 2), match.read(List.of(), tags, bodies).stream().map(Sighting::id).toList());
        assertEquals(1, match.read(List.of(), tags, List.of(frog)).size());
        assertEquals(1, match.read(List.of(), tags.subList(0, 1), bodies).size());
    }
}
