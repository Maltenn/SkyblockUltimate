package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class SuperpairsTierTest {
    @Test void grids() {
        assertEquals(List.of(14, 20, 20, 28, 28, 28, 0),
                Arrays.stream(SuperpairsTier.values()).map(t -> t.grid().size()).toList());
        var tier = SuperpairsTier.of("bEgInNeR");
        assertSame(SuperpairsTier.BEGINNER, tier);
        assertFalse(tier.grid().contains(18));
        assertFalse(tier.grid().contains(26));
        assertTrue(tier.grid().containsAll(List.of(19, 25, 28, 34)));
        assertEquals(SuperpairsTier.UNKNOWN, SuperpairsTier.of("New"));
    }
}
