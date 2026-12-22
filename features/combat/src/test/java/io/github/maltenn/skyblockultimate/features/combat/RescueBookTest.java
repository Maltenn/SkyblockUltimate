package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class RescueBookTest {
    private final RescueBook book = new RescueBook();
    private final RescueRoutes routes = new RescueRoutes();

    private Vec3 at(double x) { return new Vec3(x, 90, 0); }

    @Test void follow() {
        book.start();
        assertEquals(RescueBook.Phase.NONE, book.phase());
        book.recruit(1);
        assertEquals(RescueBook.Phase.AGENT, book.phase());
        book.start();
        assertEquals(RescueBook.Phase.ROUTE, book.phase());
        book.follow(new RescueRoutes.Path(List.of(at(0), at(10), at(20), at(30), at(40)), "learned"));
        book.sample(at(-3.1), 3, true);
        assertEquals(1, book.stop());
        book.sample(at(-3), 3, true);
        assertEquals(2, book.stop());
        book.sample(at(26), 3, true);
        assertEquals(4, book.stop());
        book.sample(at(30), 3, true);
        book.sample(at(40), 3, true);
        assertEquals(5, book.stop());
        book.capture();
        assertEquals(1, book.stop());
        assertEquals(1, book.caught());
        assertFalse(book.save(routes, "mage_A", false, false));
        book.end();
        assertEquals(RescueBook.Phase.NONE, book.phase());
    }

    @Test void cleanRetryOnly() {
        book.recruit(1);
        book.start();
        for (int i = 0; i <= 150; i++) book.sample(at(i * 3), 3, true);
        assertFalse(book.save(routes, "mage_A", true, true));
        book.capture();
        for (int i = 0; i < 9; i++) book.sample(at(i), 3, true);
        assertFalse(book.save(routes, "mage_A", false, true));
        book.sample(at(9), 3, true);
        assertFalse(book.save(routes, "mage_", true, true));
        assertTrue(book.save(routes, "mage_A", false, true));
        assertEquals(4, routes.get("mage_A", false).stops().size());
    }
}
