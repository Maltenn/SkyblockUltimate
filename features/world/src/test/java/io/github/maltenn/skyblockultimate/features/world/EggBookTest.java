package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.world.EggMeal.*;
import static io.github.maltenn.skyblockultimate.features.world.EggBook.State.*;
import static io.github.maltenn.skyblockultimate.features.world.EggClockTest.at;
import org.junit.jupiter.api.Test;

class EggBookTest {
    @Test void cycles() {
        var a = new EggBook();
        assertEquals(UNKNOWN, a.state(LUNCH, at(700)));
        assertTrue(a.spawn(LUNCH, at(660)));
        assertEquals(READY, a.state(LUNCH, at(660)));
        a.collect(LUNCH, at(670), true);
        String saved = a.encode();
        a = EggBook.decode(saved);
        assertEquals(saved, a.encode());
        assertEquals(FOUND, a.state(LUNCH, at(701)));
        assertEquals(UNKNOWN, new EggBook().state(LUNCH, at(701)));
        assertEquals(READY, a.state(LUNCH, at(3100)));
        for (var meal : EggMeal.values()) a.collect(meal, at(3101), false);
        for (var meal : EggMeal.values()) assertEquals(FOUND, a.state(meal, at(3102)));
        assertEquals(1, a.count(at(3102)));
    }
}
