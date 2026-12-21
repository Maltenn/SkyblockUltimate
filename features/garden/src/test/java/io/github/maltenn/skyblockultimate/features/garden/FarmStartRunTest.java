package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Farm;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FarmStartRunTest {
    private final Farm farm = new Farm("Wheat", "1");
    private final Vec3 feet = new Vec3(1.2, 68, -96);
    private final FarmStartRun run = new FarmStartRun(farm, feet, Optional.of(new Look(45, 3)), 0);

    @Test
    void interruptions() {
        assertNull(run.change(farm, 1, 5000));
        assertEquals("plot", run.change(new Farm("Wheat", "3"), 1, 5000));
        assertEquals("crop", run.change(new Farm("Melon", "1"), 1, 5000));
        assertNull(run.sample(feet.add(4, 0, 0), 100, 5000));
        assertNull(run.sample(feet.add(16, 0, 0), 200, 5000));
        assertEquals("teleport", run.sample(feet.add(29, 0, 0), 300, 5000));
        assertEquals("gap", run.sample(null, 5000, 5000));
        run.tool(null, 100);
        assertEquals("tool", run.sample(null, 5101, 5000));
        assertEquals("world", run.finish("world", 1).orElseThrow().reason());
    }

    @Test
    void onlyQualifiedRunsUpdateTheStop() {
        for (int i = 1; i < 19; i++) run.hit(feet, i);
        assertTrue(run.finish("gap", 20).isEmpty());
        run.hit(feet.add(9, 0, 0), 1000);
        var result = run.finish("gap", 20).orElseThrow();
        assertEquals(new Vec3(1, 68, -96), result.start().feet());
        assertEquals(new Look(45, 3), result.start().look().orElseThrow());
        assertEquals(new Vec3(10, 68, -96), result.stop().feet());
        assertEquals(1000, result.stop().time());
        assertEquals(20, result.stop().blocks());
        var book = new FarmStartBook();
        book.store(farm, result.start(), result.stop());
        assertTrue(book.resumed(farm, result.stop().feet().add(4, 0, 0)));
        assertFalse(book.resumed(farm, result.stop().feet().add(5, 0, 0)));
    }
}
