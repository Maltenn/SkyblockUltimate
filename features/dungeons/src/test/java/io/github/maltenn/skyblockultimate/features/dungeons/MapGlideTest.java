package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.dungeons.MapMarks.Spot;
import java.util.List;
import org.junit.jupiter.api.Test;

class MapGlideTest {
    private static List<Spot> at(String name, double x) { return List.of(new Spot(x, 10, name, null)); }

    @Test void walksInStepsAndRests() {
        var glide = new MapGlide();
        assertEquals(at("a", 10), glide.step(at("a", 10)));
        double last = 10;
        for (int i = 0; i < 4; i++) {
            double x = glide.step(at("a", 14)).getFirst().x();
            assertTrue(x > last && x <= 14);
            last = x;
        }
        for (int i = 0; i < 6; i++) glide.step(at("a", 14));
        var rest = glide.step(at("a", 14));
        assertEquals(at("a", 14), rest);
        assertSame(rest, glide.step(at("a", 14)));
    }

    @Test void leapsAndNewPeopleDoNotGlide() {
        var glide = new MapGlide();
        glide.step(at("a", 10));
        assertEquals(at("a", 60), glide.step(at("a", 60)));
        assertEquals(at("b", 62), glide.step(at("b", 62)));
        assertEquals(List.of(), glide.step(List.of()));
    }
}
