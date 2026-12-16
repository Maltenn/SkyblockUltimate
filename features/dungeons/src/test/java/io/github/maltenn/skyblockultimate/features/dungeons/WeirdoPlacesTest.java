package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class WeirdoPlacesTest {
    private WeirdoPlaces.Body body(String name, int x, int z) {
        Vec3 p = new Vec3(x + 0.5, 64, z + 0.5);
        return new WeirdoPlaces.Body(name, p, Box.around(p, 0.6, 1.8));
    }

    @Test
    void rotationsAndReversedOrder() {
        for (int[] axis : new int[][]{{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) {
            int x = axis[0];
            int z = axis[1];
            var bodies = List.of(body("Mira", -z, x), body("Hope", 2*x, 2*z), body("Evan", -2*x, -2*z));
            var boxes = WeirdoPlaces.chests(bodies);
            assertEquals(Box.block(x-z, 64, z+x), boxes.get("Mira"));
            assertEquals(Box.block(3*x, 64, 3*z), boxes.get("Hope"));
            assertEquals(Box.block(-x, 64, -z), boxes.get("Evan"));
            assertEquals(boxes, WeirdoPlaces.chests(bodies.reversed()));
        }
    }

    @Test
    void incompleteOrAmbiguous() {
        var row = List.of(body("Mira", 0, 0), body("Hope", 2, 0), body("Evan", -2, 0));
        assertTrue(WeirdoPlaces.chests(row).isEmpty());
        assertTrue(WeirdoPlaces.chests(row.subList(1, 3)).isEmpty());
    }
}
