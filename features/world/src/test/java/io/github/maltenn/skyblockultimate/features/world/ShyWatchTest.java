package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class ShyWatchTest {
    private final ShyWatch watch = new ShyWatch();
    private final Vec3 origin = new Vec3(0, 0, 0);
    private final Vec3 front = new Vec3(0, 0, 4);
    private final ShyWatch.Cue first = new ShyWatch.Cue(1, front, Optional.empty(), 4, true);
    private final ShyWatch.Cue away = new ShyWatch.Cue(1, front, Optional.empty(), 4, false);
    private final ShyWatch.Cue second = new ShyWatch.Cue(2, front, Optional.empty(), 5, true);

    @Test
    void coneIncludesBoundary() {
        var forward = new Look(0, 0);
        assertTrue(ShyWatch.faces(origin, front, forward, 40));
        assertFalse(ShyWatch.faces(origin, new Vec3(0, 0, -4), forward, 40));
        assertFalse(ShyWatch.faces(origin, new Vec3(4, 0, 0), forward, 40));
        assertTrue(ShyWatch.faces(origin, new Vec3(4, 0, 0), new Look(-90, 0), 10));
        assertFalse(ShyWatch.faces(origin, front, new Look(0, 90), 40));
        assertTrue(ShyWatch.faces(origin, new Vec3(0, -4, 0), new Look(0, 90), 10));
        for (int sign : List.of(-1, 1)) {
            assertTrue(ShyWatch.faces(origin, front, new Look(sign * 40, 0), 40));
            assertFalse(ShyWatch.faces(origin, front, new Look(sign * 40.1f, 0), 40));
        }
    }

    private Mob mob(int id, double x, String name, String line) {
        Vec3 feet = front.add(x, 0, 0);
        return new Mob(id, name, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(name, line), feet, Optional.of(Box.around(feet, 1, 2)));
    }

    @Test
    void ownLineWinsAndRawStandKeepsItsId() {
        var own = mob(8, .2, "Unknown", "Eek!");
        var other = mob(7, 0, "Shy", "");
        var tag = new NameTag(3, "Eek!", front.add(0, 3, 0));
        var cues = watch.find(List.of(tag), List.of(other, own), origin, Optional.of(new Look(0, 0)), 8, 10);
        assertEquals(1, cues.size());
        assertEquals(3, cues.getFirst().id());
        assertEquals(own.box().orElseThrow(), cues.getFirst().box());
        assertTrue(cues.getFirst().facing());
        assertEquals(own, watch.find(List.of(), List.of(other, own), origin, Optional.empty(), 8, 40)
                .getFirst().body().orElseThrow());
    }

    @Test
    void horizontalPairingAndInclusiveRange() {
        var tag = new NameTag(3, "Eek!", front);
        var edge = mob(9, 3, "Shy", "");
        var nearer = mob(10, 2, "Shy", "");
        var far = mob(11, 3.01, "Shy", "");
        var cues = watch.find(List.of(new NameTag(4, "Look away", front.add(0, 0, 4)),
                new NameTag(5, "Eek!", front.add(0, 0, 4.01)), tag, tag),
                List.of(edge, nearer, mob(6, 0, "Shyguy", "")), origin, Optional.empty(), 8, 40);
        assertEquals(2, cues.size());
        assertEquals(nearer, cues.getFirst().body().orElseThrow());
        assertTrue(cues.getLast().body().isEmpty());
        assertEquals(8, cues.getLast().distance());
        assertTrue(cues.getLast().facing());
        assertEquals(edge, watch.find(List.of(tag), List.of(far, edge), origin, Optional.empty(), 8, 40)
                .getFirst().body().orElseThrow());
        assertTrue(watch.find(List.of(tag), List.of(far), origin, Optional.empty(), 8, 40)
                .getFirst().body().isEmpty());
    }

    private ShyWatch.Reading read(long now, ShyWatch.Cue... cues) {
        return watch.read(List.of(cues), now, true);
    }

    @Test
    void firstFacingAndSustainedTurnOnly() {
        assertTrue(read(0, away).warning().isEmpty());
        assertEquals(first, read(10, first).warning().orElseThrow());
        assertTrue(read(2000, first).warning().isEmpty());
        read(2100, away);
        assertTrue(read(3099, first).warning().isEmpty());
        read(3200, away);
        assertEquals(first, read(4200, first).warning().orElseThrow());
    }

    @Test
    void globalGapAndEpisodeExpiry() {
        assertEquals(first, read(0, first).warning().orElseThrow());
        assertTrue(read(1499, first, second).warning().isEmpty());
        assertTrue(read(1500, first, second).warning().isEmpty());
        read(1600);
        assertTrue(read(2999, first).warning().isEmpty());
        assertEquals(second, read(3000, first, second).warning().orElseThrow());
    }

    @Test
    void lateLossCanNeverAlsoBeADodge() {
        read(0, first);
        assertEquals(0, read(1500).dodges());
        assertTrue(watch.loss(3000));
        assertFalse(watch.loss(3001));
        assertEquals(0, read(3100).dodges());
    }

    @Test
    void nearestTakesTheDropAndOnlyOtherFacedCueIsDodged() {
        read(0, first, second);
        assertTrue(watch.loss(2000));
        assertEquals(1, read(3100).dodges());
        read(3200, away);
        assertFalse(watch.loss(3300));
        assertEquals(0, read(7000).dodges());
        read(7100, first);
        assertFalse(watch.loss(10101));
        assertEquals(1, read(10101).dodges());
        assertEquals(0, read(10102).dodges());
    }
}
