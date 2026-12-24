package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class MonolithSpotsTest {
    private final Vec3 springs = new Vec3(56, 214, -25);

    @Test void bundledPlacesAndTheirSource() throws Exception {
        assertNotNull(getClass().getResource("/data/mining/monolith_spots.LICENSE.txt"));
        try (var input = getClass().getResourceAsStream(MonolithSpots.PATH)) {
            String csv = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            var bundled = MonolithSpots.load(csv);
            assertEquals(14, bundled.size());
            assertEquals(14, bundled.stream().map(MonolithSpots.Spot::place).distinct().count());
            assertEquals(new MonolithSpots.Spot("Lava Springs", springs, true), bundled.get(2));
            assertEquals(14, csv.lines().filter(s -> s.contains(",OPEN_DATA,WaypointsTest.java line ")).count());
            assertTrue(MonolithSpots.load(MonolithSpots.HEADER + "\nmining_3,Test,1,2,3,GUESS,").isEmpty());
            var spots = MonolithSpots.load(MonolithSpots.HEADER + "\nmining_3,Test,1,2,3,RECORDED,\nmining_3,Bad,x,2,3,RECORDED,");
            assertEquals(1, spots.size());
            assertEquals("Test", spots.getFirst().place());
        }
    }

    @Test void ownFindTakesThePlaceOfABundledSpot() {
        var book = new MonolithSpots("");
        assertEquals(springs, book.learn(springs, "Lava Springs").cell());
        assertEquals("", book.save());
        for (Vec3 find : List.of(springs.add(1, 0, 0), springs.add(0, 0, 3))) {
            book = new MonolithSpots("");
            assertEquals(new MonolithSpots.Spot("Lava Springs", find, false), book.learn(find, "The Mist"));
            assertEquals(14, book.spots.size());
            assertEquals(1, book.takeFresh().size());
            assertTrue(book.takeFresh().isEmpty());
            var restored = new MonolithSpots(book.save());
            assertEquals(14, restored.spots.size());
            assertEquals(find, restored.at(find).cell());
            assertEquals(book.save(), restored.save());
        }
        book = new MonolithSpots("");
        assertEquals("Lava Springs 2", book.learn(springs.add(0, 0, 6), "Lava Springs").place());
        assertEquals(15, book.spots.size());
    }
}
