package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BerberisBookTest {
    @Test
    void roundTripSkipsJunk() {
        String a = "0,70,0;3,70,1;-6,70,1!";
        String b = "50,70,0;53,70,1;56,70,1";
        var orders = BerberisBook.decode(a + "|junk|1,2,3;1,2,3;4,5,6|x,2,3;0;1|" + b);
        assertEquals(2, orders.size());
        assertTrue(orders.getFirst().confirmed());
        assertFalse(orders.getLast().confirmed());
        assertEquals(a + "|" + b, BerberisBook.encode(orders));
    }

    @Test
    void bounded() {
        String full = IntStream.range(0, 40).mapToObj(x -> x + ",70,0").collect(Collectors.joining(";"));
        assertTrue(BerberisBook.decode(full + ";40,70,0").isEmpty());
        var orders = BerberisBook.decode((full + "|").repeat(10));
        assertEquals(8, orders.size());
        assertEquals(40, orders.getFirst().spots().size());
    }
}
