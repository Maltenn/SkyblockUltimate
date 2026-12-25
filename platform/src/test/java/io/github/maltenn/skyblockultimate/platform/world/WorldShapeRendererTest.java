package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.core.world.MarkerMath;
import org.junit.jupiter.api.Test;

class WorldShapeRendererTest {
    @Test
    void labelsKeepTheirSizeOnScreen() {
        double focal = 540 / Math.tan(Math.toRadians(35)); // 1080 pixels high, 70 degrees
        for (double depth : new double[]{0, 2, 4, 8, 64}) {
            assertEquals(2, MarkerMath.labelPixels(MarkerLook.KEEP, depth, focal, 1080));
        }
        assertEquals(1, MarkerMath.labelPixels(MarkerLook.KEEP, 500, focal, 1080));
    }
}
