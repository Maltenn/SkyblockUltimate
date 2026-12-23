package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class IdSetTest {
    private final IdSet ids = new IdSet();

    private Set<Integer> take(int... next) {
        for (int id : next) ids.add(id);
        return ids.take();
    }

    @Test
    void sameIdsInAnyOrderAreTheSameSet() {
        var first = take(7, -3, 900);
        assertEquals(Set.of(-3, 7, 900), first);
        assertSame(first, take(900, 7, -3, 7));
    }

    @Test
    void everyChangeIsSeen() {
        assertEquals(Set.of(), take());
        assertEquals(Set.of(1, 2), take(1, 2));
        assertEquals(Set.of(1, 3), take(3, 1));
        assertEquals(Set.of(3), take(3));
        assertEquals(Set.of(), take());
        assertEquals(Set.of(3), take(3));
    }

    @Test
    void growsPastItsFirstSize() {
        assertEquals(IntStream.range(0, 100).boxed().collect(Collectors.toSet()), take(IntStream.range(0, 100).toArray()));
    }
}
