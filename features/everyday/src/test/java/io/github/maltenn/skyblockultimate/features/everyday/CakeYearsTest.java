package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import java.util.*;

class CakeYearsTest {
    @Test void compact() {
        var set = CakeYears.decode("12-40,7,2,1-3");
        assertEquals("1-3,7,12-40", set.encode());
        assertEquals(set, CakeYears.decode(set.encode()));
        assertEquals("1–3, 7, 12–40", set.ranges(4));
        assertEquals("", CakeYears.decode("").encode());
        assertEquals("1–3, 7, 12–40, 42 +2 more", CakeYears.decode(set.encode() + ",42,44,46").ranges(4));
    }

    @Test void bounded() {
        assertEquals("5", CakeYears.decode("1-x,5,,9-3,0,-3,999999999999").encode());
        assertEquals(10_000, CakeYears.decode("1-2147483647").size());
        assertThrows(UnsupportedOperationException.class, () -> CakeYears.EMPTY.years().add(2));
    }
}
