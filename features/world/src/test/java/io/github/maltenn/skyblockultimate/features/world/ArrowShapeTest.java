package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.world.BurrowParticles.ArrowBand.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArrowShapeTest {
    static final Vec3 START = new Vec3(10.5, 74, 20.5);
    static final Vec3 GREEN = new Vec3(0, 128, 0), RED = new Vec3(255, 0, 0);
    static final Vec3 SLOPE = unit(100, 2, -50), FLAT = unit(150, 0, 80);

    static Vec3 unit(double x, double y, double z) {
        double length = Math.sqrt(x*x + y*y + z*z);
        return new Vec3(x / length, y / length, z / length);
    }

    static ParticleSent dust(Vec3 p, Vec3 band, long now) {
        return new ParticleSent(BurrowParticles.DUST, p, band, 0, 1, false, now);
    }

    static List<ParticleSent> packets(Vec3 start, Vec3 d, Vec3 band, long now) {
        var list = new java.util.ArrayList<ParticleSent>();
        for (int i = 0; i < 20; i++)
            list.add(dust(start.add(i * d.x() / 10, i * d.y() / 10, i * d.z() / 10), band, now));
        Vec3 neck = list.get(18).position();
        Vec3 u = unit(-d.z(), 0, d.x());
        for (double h : new double[]{-.08, .08}) list.add(dust(neck.add(h * u.x(), 0, h * u.z()), band, now));
        return list;
    }

    private final ArrowShape shape = new ArrowShape();

    private ArrowShape.Ray read(List<ParticleSent> points, Vec3 feet) {
        shape.begin(null, feet, points.getFirst().atMillis());
        for (var packet : points) {
            var result = shape.accept(packet);
            if (result != null) return result;
        }
        return null;
    }

    @Test void directionAndRedraw() {
        var ray = read(packets(START, SLOPE, GREEN, 0), START);
        assertEquals(START.add(0, -1.5, 0), ray.origin());
        assertEquals(0, ray.direction().distanceTo(SLOPE), 1e-9);
        assertEquals(NEAR, ray.band());
        assertNull(read(packets(START, SLOPE, GREEN, 17_999), START));
        assertNotNull(read(packets(START, SLOPE, GREEN, 18_000), START));
    }

    @Test void incompleteOrReversed() {
        var points = packets(START, SLOPE, GREEN, 0);
        assertNull(read(points.subList(0, 20), START));
        points.remove(7);
        assertNull(read(points, START));
        points.add(points.getLast());
        assertNull(read(points, START));
        points = packets(START, SLOPE, GREEN, 0);
        points.set(20, dust(START.add(.08, 0, 0), GREEN, 0));
        points.set(21, dust(START.add(-.08, 0, 0), GREEN, 0));
        assertNull(read(points, START));
    }

    @Test void ownershipAndPacketFilters() {
        assertNull(read(packets(START.add(-.2, 0, 0), SLOPE, GREEN, 0), START));
        var points = packets(START, SLOPE, GREEN, 0);
        assertNull(read(points, START.add(7, 0, 0)));
        points.set(8, dust(points.get(8).position(), RED, 0));
        assertNull(read(points, START));
        assertFalse(BurrowParticles.arrow(dust(START, new Vec3(0, 0, 0), 0)));
        assertFalse(BurrowParticles.arrow(new ParticleSent(BurrowParticles.DUST, START, GREEN, 0, 0, false, 0)));
        shape.begin(null, START, 10);
        for (long now : new long[]{9, 4010}) assertNull(shape.accept(dust(START, GREEN, now)));
        for (int i = 0; i < 80; i++) shape.accept(dust(START, GREEN, 11));
        assertEquals(64, shape.size());
    }
}
