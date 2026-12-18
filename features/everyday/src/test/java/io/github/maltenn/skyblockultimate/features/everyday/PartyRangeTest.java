package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.PartyRange.Mark.*;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PartyRangeTest {
    private final PartyRange range = new PartyRange();
    private final Optional<Vec3> origin = Optional.of(new Vec3(0, 0, 0));

    private PartyRange.Reading at(double y) {
        return range.update("Alex", origin, Optional.of(new Vec3(0, y, 0)), true, 30);
    }

    @Test void hysteresis() {
        assertEquals(OUT, at(30.4).mark());
        assertEquals(IN, at(12).mark());
        assertEquals(EDGE, at(27.5).mark());
        assertTrue(at(29.9).inside());
        assertTrue(at(30.4).inside());
        assertEquals(OUT, at(31.1).mark());
        assertEquals(29, at(29.9).distance());
        range.reset();
        assertEquals(OUT, at(30.4).mark());
    }

    @Test void missing() {
        assertEquals(UNSEEN, range.update("Alex", origin, Optional.empty(), true, 30).mark());
        assertEquals(AWAY, range.update("Alex", origin, origin, false, 30).mark());
    }
}
