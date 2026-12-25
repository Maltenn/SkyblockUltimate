package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TeleportRayTest {
    private final TeleportRay ray = new TeleportRay();

    @BeforeAll
    static void vanilla() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Eyes 1.62 above a stone floor whose top is at y 1. */
    private Vec3 jump(Map<BlockPos, Block> blocks, double dx, double dy) {
        double length = Math.hypot(dx, dy);
        return ray.floor(EmptyBlockGetter.INSTANCE, p -> blocks.getOrDefault(p.immutable(),
                p.getY() == 0 ? Blocks.STONE : Blocks.AIR).defaultBlockState(),
                .5, 2.62, .5, dx / length, dy / length, 0, 8);
    }

    @Test
    void fullLengthWallsAndGaps() {
        assertEquals(new Vec3(8, 0, 0), jump(Map.of(), 1, 0));
        assertEquals(new Vec3(3, 0, 0), jump(Map.of(new BlockPos(4, 2, 0), Blocks.STONE), 1, 0));
        assertEquals(new Vec3(3, 0, 0), jump(Map.of(new BlockPos(4, 3, 0), Blocks.STONE), 1, 0), "no room for the head");
        assertEquals(new Vec3(8, 0, 0), jump(Map.of(new BlockPos(4, 2, 0), Blocks.DANDELION), 1, 0));
        assertNull(jump(Map.of(new BlockPos(1, 2, 0), Blocks.STONE), 1, 0), "against a wall");
        assertNull(jump(Map.of(new BlockPos(8, 0, 0), Blocks.AIR), 1, 0), "into a hole");
        assertNull(jump(Map.of(), 0, 1), "into the sky");
    }

    @Test
    void downwardEndsAtTheFloorAndInvisibleWallsStaySecret() {
        assertEquals(0, jump(Map.of(), 1, -1).y());
        assertTrue(jump(Map.of(), 1, -1).x() < 4);
        assertNull(jump(Map.of(new BlockPos(8, 0, 0), Blocks.BARRIER), 1, 0));
    }

    @Test
    void unloadedIsUnknown() {
        assertNull(ray.floor(EmptyBlockGetter.INSTANCE, p -> null, .5, 2.62, .5, 1, 0, 0, 8));
    }
}
