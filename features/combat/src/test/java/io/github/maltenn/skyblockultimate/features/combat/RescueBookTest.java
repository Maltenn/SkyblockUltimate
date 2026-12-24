package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class RescueBookTest {
    private final RescueBook book = new RescueBook();
    private final RescueRoutes routes = new RescueRoutes();

    /** A stop: a block's corner. */
    private Vec3 at(double x) { return new Vec3(x, 90, 0); }

    /** A player in the middle of that block. */
    private Vec3 feet(double x) { return new Vec3(x + .5, 90, .5); }

    /** With the smallest reach too, all of the stop's own block counts, and as much on one side as on the other. */
    @Test void reachIsMeasuredFromTheMiddle() {
        for (var at : List.of(new Vec3(.05, 90, .05), new Vec3(.95, 90, .95), new Vec3(1.45, 90, .5), new Vec3(-.45, 90, .5))) {
            book.recruit(1);
            book.start();
            book.follow(new RescueRoutes.Path(List.of(at(0), at(20)), "learned"));
            book.sample(at, 1, false);
            assertEquals(2, book.stop(), at.toString());
        }
    }

    @Test void follow() {
        book.start();
        assertEquals(RescueBook.Phase.NONE, book.phase());
        book.recruit(1);
        assertEquals(RescueBook.Phase.AGENT, book.phase());
        book.start();
        assertEquals(RescueBook.Phase.ROUTE, book.phase());
        book.follow(new RescueRoutes.Path(List.of(at(0), at(10), at(20), at(30), at(40)), "learned"));
        book.sample(feet(-3.1), 3, true);
        assertEquals(1, book.stop());
        book.sample(feet(-3), 3, true);
        assertEquals(2, book.stop());
        book.sample(feet(26), 3, true);
        assertEquals(4, book.stop());
        book.sample(feet(30), 3, true);
        book.sample(feet(40), 3, true);
        assertEquals(5, book.stop());
        book.capture();
        assertEquals(1, book.stop());
        assertEquals(1, book.caught());
        assertFalse(book.save(routes, "mage_A", false, false));
        book.end();
        assertEquals(RescueBook.Phase.NONE, book.phase());
    }

    @Test void anotherWayNeedsThreeLaterStops() {
        var stops = new java.util.ArrayList<Vec3>();
        for (int i = 0; i < 20; i++) stops.add(at(i * 10));
        book.recruit(1);
        book.start();
        book.follow(new RescueRoutes.Path(stops, "bundled"));
        assertTrue(book.toStart());
        book.sample(feet(100), 3, false);
        assertEquals(1, book.stop(), "Passing by a later stop is not enough");
        book.sample(feet(100), 3, false);
        book.sample(feet(110), 3, false);
        assertEquals(1, book.stop());
        book.sample(feet(120), 3, false);
        assertEquals(14, book.stop());
        assertFalse(book.toStart());
        book.capture();
        assertTrue(book.toStart());
        book.sample(feet(130), 3, false);
        assertEquals(1, book.stop());
    }

    @Test void cleanRetryOnly() {
        book.recruit(1);
        book.start();
        for (int i = 0; i <= 150; i++) book.sample(feet(i * 3), 3, true);
        assertFalse(book.save(routes, "mage_A", true, true));
        book.capture();
        for (int i = 0; i < 9; i++) book.sample(feet(i), 3, true);
        assertFalse(book.save(routes, "mage_A", false, true));
        book.sample(feet(9), 3, true);
        assertFalse(book.save(routes, "mage_", true, true));
        assertTrue(book.save(routes, "mage_A", false, true));
        assertEquals(4, routes.get("mage_A", false).stops().size());
    }
}
