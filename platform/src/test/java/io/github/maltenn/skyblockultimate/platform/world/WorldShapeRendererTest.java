package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WorldShapeRendererTest {
    @Test
    void labelsKeepTheirSizeOnScreen() {
        assertEquals(.25f, WorldShapeRenderer.labelScale(0));
        assertEquals(.25f, WorldShapeRenderer.labelScale(2));
        assertEquals(.5f, WorldShapeRenderer.labelScale(4));
        assertEquals(1f, WorldShapeRenderer.labelScale(8));
        assertEquals(8f, WorldShapeRenderer.labelScale(64));
        assertEquals(8f, WorldShapeRenderer.labelScale(500));
    }
}
