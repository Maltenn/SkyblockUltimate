package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalLong;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PinListTest {
    @Test
    void amountsAndOrder() {
        var list = PinList.parse(" ; Enchanted Diamond:1.5K<1,200, COAL<2m:3B; coal:5,,;Gold<500");
        assertEquals(0, list.errors());
        assertEquals(3, list.pins().size());
        assertEquals(new PinList.Pin("Enchanted Diamond", OptionalLong.of(1500), OptionalLong.of(1200)),
                list.pins().getFirst());
        assertEquals(new PinList.Pin("COAL", OptionalLong.of(3000000000L), OptionalLong.of(2000000)),
                list.pins().get(1));
        assertTrue(list.pins().getLast().goal().isEmpty());
    }

    @Test
    void invalidPartsAndLimit() {
        var list = PinList.parse("Coal:no<10;Iron:20<;Gold:99999999999999999999b;Wood:0");
        assertEquals(4, list.errors());
        assertEquals(4, list.pins().size());
        assertEquals(10, list.pins().getFirst().low().orElseThrow());
        assertTrue(list.pins().getFirst().goal().isEmpty());
        assertEquals(20, list.pins().get(1).goal().orElseThrow());
        assertEquals(12, PinList.parse(IntStream.range(0, 20).mapToObj(i -> "item" + i)
                .collect(Collectors.joining(","))).pins().size());
        assertTrue(PinList.parse("").pins().isEmpty());
    }
}
