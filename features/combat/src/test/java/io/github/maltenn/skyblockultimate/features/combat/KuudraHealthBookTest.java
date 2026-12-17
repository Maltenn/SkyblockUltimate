package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class KuudraHealthBookTest {
    private final KuudraHealthBook book = new KuudraHealthBook();
    private static final List<Integer> STEPS = List.of(75, 50, 25, 10);

    @Test
    void attributeMustCoverTheWholeRun() {
        book.update(1, 50_000, OptionalDouble.of(1024));
        assertEquals(100, book.percent());
        assertFalse(book.exact());
        book.update(2, 500, OptionalDouble.of(1024));
        assertEquals(50_000, book.max());
        assertEquals(1, book.percent());
        assertFalse(book.exact());
        book.update(2, 600, OptionalDouble.of(60_000));
        assertTrue(book.exact());
        assertEquals(60_000, book.max());
        book.update(2, -1, OptionalDouble.empty());
        assertEquals(0, book.percent());
        assertFalse(book.exact());
    }

    @Test
    void dropsAcrossSeveralStepsAndHealing() {
        book.update(1, 100, OptionalDouble.of(100));
        assertTrue(book.exact());
        assertTrue(book.crossed(STEPS).isEmpty());
        book.update(1, 50, OptionalDouble.empty());
        assertEquals(List.of(75, 50), book.crossed(STEPS));
        book.update(1, 90, OptionalDouble.empty());
        assertTrue(book.crossed(STEPS).isEmpty());
        book.update(2, 10, OptionalDouble.empty());
        assertEquals(List.of(25, 10), book.crossed(STEPS));
        assertTrue(book.crossed(STEPS).isEmpty());
        book.reset();
        assertEquals(0, book.max());
        assertFalse(book.exact());
        book.update(1, 30, OptionalDouble.of(40));
        assertEquals(List.of(75), book.crossed(STEPS));
    }
}
