package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.*;

class PhantomleafFieldTest {
    static final PhantomleafField.Spot TARGET = new PhantomleafField.Spot(100, -41);
    static final Vec3 A = new Vec3(110.5, 75, -40.5);
    static final Vec3 B = new Vec3(100.5, 74, -32.5);
    static final Vec3 C = new Vec3(103.5, 74, -35.5);

    static SoundHeard drum(Vec3 p, long time) {
        return new SoundHeard(PhantomleafHunt.DRUM, 0.61f, 1 - (float) TARGET.distance(p) / 30,
                new Vec3(0, 0, 0), false, time);
    }

    @Test void walking() {
        var hunt = new PhantomleafHunt();
        hunt.start(0);
        assertTrue(hunt.hear(drum(A, 0), Optional.of(A), .01));
        assertFalse(hunt.hear(drum(A, 79), Optional.of(A), .01));
        assertTrue(hunt.hear(drum(A, 80), Optional.of(A), .01));
        assertTrue(hunt.spots().contains(TARGET));
        assertTrue(hunt.spots().size() > 1);
        assertTrue(hunt.hear(drum(B, 81), Optional.of(B), .01));
        assertTrue(hunt.hear(drum(B, 161), Optional.of(B), .01));
        assertTrue(hunt.hear(drum(C, 162), Optional.of(C), .01));
        assertTrue(hunt.hear(drum(C, 242), Optional.of(C), .01));
        assertEquals(Set.of(TARGET), hunt.spots());
        assertEquals(drum(C, 242).position(), hunt.reading().sound());
        assertTrue(hunt.firstLocation());
        assertFalse(hunt.firstLocation());
        hunt.hear(drum(A, 300), Optional.of(new Vec3(0.5, 1, 0.5)), .01);
        assertEquals(Set.of(TARGET), hunt.spots());
        hunt.hear(drum(A, 380), Optional.of(new Vec3(0.5, 1, 0.5)), .01);
        assertFalse(hunt.spots().contains(TARGET));
        assertFalse(hunt.spots().isEmpty());
        assertTrue(hunt.restarted(5379));
        assertFalse(hunt.restarted(5380));
    }

    @Test void ringMatchesFullSquare() {
        var random = new Random(74);
        for (int sample = 0; sample < 100; sample++) {
            var feet = new Vec3(random.nextDouble() - 1, 70, random.nextDouble());
            double radius = random.nextDouble() * 30;
            double tolerance = sample % 2 == 0 ? 0.001 : 0.2;
            var expected = new HashSet<PhantomleafField.Spot>();
            for (int x = -32; x <= 30; x++) for (int z = -31; z <= 31; z++) {
                var spot = new PhantomleafField.Spot(x, z);
                if (Math.abs(spot.distance(feet) - radius) <= tolerance) expected.add(spot);
            }
            var field = new PhantomleafField();
            field.narrow(feet, radius, tolerance);
            assertEquals(expected, field.spots());
        }
    }

    @Test void filters() {
        var hunt = new PhantomleafHunt();
        hunt.start(0);
        assertFalse(hunt.hear(drum(A, 0), Optional.empty(), .01));
        for (float pitch : new float[]{.60f, .63f})
            assertFalse(hunt.hear(new SoundHeard(PhantomleafHunt.DRUM, pitch, .5f, A, false, 0), Optional.of(A), .01));
        for (float volume : new float[]{0, 1})
            assertFalse(hunt.hear(new SoundHeard(PhantomleafHunt.DRUM, .62f, volume, A, false, 0), Optional.of(A), .01));
        assertFalse(hunt.hear(new SoundHeard("other", .62f, .5f, A, false, 0), Optional.of(A), .01));
        assertNull(hunt.reading());
    }
}
