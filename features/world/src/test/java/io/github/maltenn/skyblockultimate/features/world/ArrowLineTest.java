package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.world.BurrowParticles.ArrowBand.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArrowLineTest {
    static List<Fit> line(Vec3 d, BurrowParticles.ArrowBand band) {
        return ArrowLine.candidates(new ArrowShape.Ray(new Vec3(10.5, 72.5, 20.5), d, band));
    }

    @Test void slope() {
        Vec3 d = ArrowShapeTest.SLOPE;
        assertEquals(List.of(new Fit(60, 73, -5), new Fit(110, 74, -30)), line(d, NEAR));
        assertEquals(List.of(new Fit(160, 75, -55)), line(d, MID));
        assertTrue(line(d, FAR).isEmpty());
    }

    @Test void flat() {
        Vec3 d = ArrowShapeTest.FLAT;
        for (int i = 0; i < 2; i++) {
            var blocks = line(d, i == 0 ? NEAR : MID);
            assertEquals(6, blocks.size());
            assertFalse(blocks.contains(new Fit(18, 72, 24)));
            for (int j = 0; j < 6; j++) {
                int m = 6*i + j + 1;
                assertEquals(new Fit(10 + 15*m, 72, 20 + 8*m), blocks.get(j));
            }
        }
    }

    @Test void edges() {
        Vec3 east = new Vec3(1, 0, 0);
        for (double x : new double[]{-299.5, 203.5})
            assertTrue(ArrowLine.candidates(new ArrowShape.Ray(new Vec3(x, 72.5, .5), east, NEAR)).isEmpty());
        assertTrue(HubBounds.contains(new Fit(204, 101, 193)));
        assertFalse(HubBounds.contains(new Fit(-282, 71, 0)));
        assertFalse(HubBounds.contains(new Fit(0, 70, 0)));
        assertEquals(117, line(east, NEAR).size());
        assertEquals(122, line(east, MID).getFirst().x());
    }
}
