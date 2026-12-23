package io.github.maltenn.skyblockultimate.platform;

import static io.github.maltenn.skyblockultimate.api.world.EtherwarpHit.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.EtherwarpHit;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EtherwarpRayTest {
    private final EtherwarpRay ray = new EtherwarpRay();

    @BeforeAll
    static void vanilla() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private EtherwarpHit aim(Block target, Block above, int height) {
        return ray.walk(EmptyBlockGetter.INSTANCE, p -> {
            if (p.getX() == 4) return Blocks.STONE.defaultBlockState();
            if (p.getX() != 2) return Blocks.AIR.defaultBlockState();
            return (p.getY() == 0 ? target : p.getY() == height ? above : Blocks.AIR).defaultBlockState();
        }, .5, .5, .5, 1, 0, 0, 57, true);
    }

    @Test
    void outlineAndClearanceUseDifferentHeights() {
        var slab = aim(Blocks.STONE_SLAB, Blocks.AIR, 1);
        assertEquals(.5, slab.outline().max().y());
        assertEquals(1.5, slab.distance());
        assertTrue(slab.sneaking());
        assertEquals(1.0 / 16, aim(Blocks.CARPET.asList().getFirst(), Blocks.AIR, 1).outline().max().y());
        assertEquals(LANDS, aim(Blocks.OAK_FENCE, Blocks.STONE, 1).outcome());
        assertEquals(NO_ROOM, aim(Blocks.OAK_FENCE, Blocks.STONE, 3).outcome());
    }

    @Test
    void targetAndHeadRoom() {
        for (var block : new Block[]{Blocks.STONE_SLAB, Blocks.CARPET.asList().getFirst(), Blocks.OAK_FENCE, Blocks.OAK_SIGN,
                Blocks.BANNER.asList().getFirst(), Blocks.STONE_PRESSURE_PLATE, Blocks.TRIPWIRE_HOOK}) {
            assertEquals(2, aim(block, Blocks.AIR, 1).corner().x(), block.toString());
        }
        for (var block : new Block[]{Blocks.STONE_BUTTON, Blocks.DANDELION, Blocks.LADDER, Blocks.PLAYER_HEAD,
                Blocks.FLOWER_POT, Blocks.REPEATER, Blocks.COMPARATOR, Blocks.PISTON_HEAD}) {
            assertEquals(4, aim(block, Blocks.AIR, 1).corner().x(), block.toString());
        }
        for (int h : new int[]{1, 2}) {
            for (var block : new Block[]{Blocks.STONE_BUTTON, Blocks.DANDELION, Blocks.OAK_SIGN, Blocks.PISTON_HEAD}) {
                assertEquals(LANDS, aim(Blocks.STONE, block, h).outcome(), block.toString());
            }
            for (var block : new Block[]{Blocks.STONE_SLAB, Blocks.CARPET.asList().getFirst(), Blocks.OAK_FENCE, Blocks.LADDER,
                    Blocks.FLOWER_POT, Blocks.PLAYER_HEAD, Blocks.REPEATER, Blocks.COMPARATOR}) {
                assertEquals(NO_ROOM, aim(Blocks.STONE, block, h).outcome(), block.toString());
            }
        }
    }

    @Test
    void invisibleWallIsNeverRevealed() {
        var hit = aim(Blocks.BARRIER, Blocks.AIR, 1);
        assertEquals(UNKNOWN, hit.outcome());
        assertNull(hit.outline());
        assertEquals(NO_ROOM, aim(Blocks.STONE, Blocks.BARRIER, 1).outcome());
    }

    @Test
    void diagonalAndNarrowCornerAcrossZero() {
        double d = Math.sqrt(.5);
        for (double z : new double[]{.5, .499}) {
            var hit = ray.walk(EmptyBlockGetter.INSTANCE, p ->
                    (p.getX() == -2 ? Blocks.STONE : Blocks.AIR).defaultBlockState(),
                    .5, 0, z, -d, 0, d, 57, false);
            assertEquals(new Vec3(-2, 0, z == .5 ? 2 : 1), hit.corner());
        }
    }

    @Test
    void verticalInclusiveLimitAndUnloaded() {
        for (int sign : new int[]{-1, 1}) {
            EtherwarpRay.Cells cells = p -> (p.getY() == (sign > 0 ? 57 : -58)
                    ? Blocks.STONE : Blocks.AIR).defaultBlockState();
            var level = EmptyBlockGetter.INSTANCE;
            assertEquals(57, ray.walk(level, cells, 0, 0, 0, 0, sign, 0, 57, false).distance());
            assertEquals(TOO_FAR, ray.walk(level, cells, 0, 0, 0, 0, sign, 0, 56, false).outcome());
            var unknown = ray.walk(level, p -> p.getY() == sign ? null : cells.read(p),
                    0, 0, 0, 0, sign, 0, 57, false);
            assertEquals(UNKNOWN, unknown.outcome());
            assertNull(unknown.corner());
        }
    }
}
