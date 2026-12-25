package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HollowsEdgeTest {
    private final HollowsEdge edge = new HollowsEdge();
    private final List<Integer> said = new ArrayList<>();
    private long now = 100_000;

    private void go(Vec3 from, double dx, double dz, int steps, boolean digging) {
        for (int i = 0; i <= steps; i++) {
            if (digging) edge.mined(now);
            edge.walk(from.add(dx * i, 0, dz * i), now, 8).ifPresent(said::add);
            now += 250;
        }
    }

    @Test
    void everyWallOnceFromTheRightSide() {
        go(new Vec3(230.5, 40, 400.5), -1, 0, 28, true);
        go(new Vec3(202.5, 40, 402.5), 1, 0, 28, true);
        go(new Vec3(790.5, 40, 402.5), 1, 0, 33, true);
        go(new Vec3(400.5, 40, 230.5), 0, -1, 28, true);
        go(new Vec3(400.5, 40, 790.5), 0, 1, 33, true);
        assertEquals(List.of(8, 8, 8, 8), said);
    }

    @Test
    void backToTheSameWallIsNewsOnlyFromAfar() {
        go(new Vec3(230.5, 40, 400.5), -1, 0, 28, true);
        go(new Vec3(202.5, 40, 402.5), 1, 0, 10, true);
        go(new Vec3(212.5, 40, 403.5), -1, 0, 10, true);
        assertEquals(List.of(8), said);
        go(new Vec3(202.5, 40, 402.5), 1, 0, 20, true);
        go(new Vec3(222.5, 40, 403.5), -1, 0, 20, true);
        assertEquals(List.of(8, 8), said);
    }

    @Test
    void quietWithoutDiggingOrAWay() {
        go(new Vec3(230.5, 40, 400.5), -1, 0, 28, false);
        go(new Vec3(205.5, 40, 300.5), 0, 0, 40, true);
        go(new Vec3(230.5, 40, 400.5), -.7, -.7, 38, true);
        assertEquals(List.of(), said);
    }

    @Test
    void aTeleportIsNoWay() {
        go(new Vec3(500.5, 40, 400.5), 0, 0, 3, true);
        go(new Vec3(209.5, 90, 300.5), 0, 0, 40, true);
        assertEquals(List.of(), said);
    }

    @Test
    void oneSmallLineInTheGame(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var feet = new Vec3[] {new Vec3(225.5, 40, 400.5)};
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet[0]); }
        });
        game.warp("mini12B", MiningTab.CRYSTAL_HOLLOWS, "Apple", "691d6a3b-23ea-4541-80b5-771facc73b16");
        dig(game, feet);
        assertEquals(List.of("mining.scatha line: Edge in 8 blocks"), game.said());
        game.kernel().settings().set(Scatha.EDGE, 0L);
        feet[0] = new Vec3(225.5, 40, 402.5);
        dig(game, feet);
        assertEquals(1, game.said().size());
        assertEquals(List.of(), game.errors());
    }

    private void dig(ReplayHarness game, Vec3[] feet) {
        for (int i = 0; i < 20; i++) {
            game.kernel().events().post(new BlockMined("minecraft:stone", feet[0].add(-1, 1, 0), now));
            game.ticks(5);
            feet[0] = feet[0].add(-1, 0, 0);
            now += 250;
        }
    }
}
