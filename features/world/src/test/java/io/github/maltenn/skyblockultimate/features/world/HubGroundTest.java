package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class HubGroundTest {
    static BlockArea column(Vec3 corner, String base, String above) {
        return new BlockArea(corner, 1, 2, 1, List.of("minecraft:" + base, "minecraft:" + above));
    }

    @Test void surfaces() {
        Vec3 p = new Vec3(10, 72, 20);
        for (String id : List.of("air", "short_grass", "tall_grass", "fern", "dandelion", "spruce_fence", "oak_leaves"))
            assertEquals(HubGround.VALID, HubGround.check(column(p, "grass_block", id)));
        assertEquals(HubGround.INVALID, HubGround.check(column(p, "stone", "air")));
        assertEquals(HubGround.INVALID, HubGround.check(column(p, "grass_block", "stone")));
        assertEquals(HubGround.UNKNOWN, HubGround.check(null));
    }
}
