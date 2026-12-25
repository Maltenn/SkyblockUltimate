package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class PickobulusModelTest {
    private static final Vec3 ORIGIN = new Vec3(0, 0, 0);
    private static final Map<String, Integer> DEFAULT = PityModel.parseWeights(PityModel.DEFAULTS);

    private static BlockCube visible(Map<String, Integer> ids) {
        var blocks = new ArrayList<TargetBlock>();
        ids.forEach((id, count) -> {
            for (int i = 0; i < count; i++) {
                int n = blocks.size();
                blocks.add(new TargetBlock(id, ORIGIN.add(n % 5, n / 5, 0)));
            }
        });
        return new BlockCube(ORIGIN, blocks);
    }

    @Test
    void islandLimitsApplyToVisibleBlocks() {
        var face = Map.of("minecraft:stone", 3, "minecraft:air", 2, "minecraft:bedrock", 8, "minecraft:dirt", 4);
        var cube = visible(face);
        for (String island : List.of("mining_1", "gold_mine", "mining_2", "deep_caverns", "mining_3", "dwarven_mines")) {
            var result = PickobulusModel.at(island, "").estimate(cube, DEFAULT);
            assertEquals(3, result.blocks());
            assertEquals(result.blocks(), result.positions().size());
            assertNull(result.pity());
        }
        for (String island : List.of("mineshaft", "glacite_mineshafts", "crystal_hollows")) {
            var result = PickobulusModel.at(island, "").estimate(cube, DEFAULT);
            assertEquals(7, result.blocks());
            assertEquals(result.blocks(), result.positions().size());
            assertEquals("Other", result.materials().getFirst().name());
        }
        assertEquals(0, PickobulusModel.at("mineshaft", "").estimate(
                new BlockCube(ORIGIN, List.of()), DEFAULT).blocks());
    }

    @Test
    void tunnelAliasesAndWeightedPityIncludeMaterialsOutsideTopThree() {
        var ids = Map.of("minecraft:clay", 1, "minecraft:cobblestone", 2, "minecraft:infested_cobblestone", 3,
                "minecraft:stone", 1, "minecraft:infested_stone", 1, "minecraft:light_gray_carpet", 2,
                "minecraft:gray_wool", 2, "minecraft:red_stained_glass", 1);
        var cube = visible(ids);
        var model = PickobulusModel.at("dwarven_mines", "Glacite Tunnels");
        var result = model.estimate(cube, DEFAULT);
        assertEquals(13, result.blocks());
        assertEquals(18L, result.pity());
        assertEquals(3, result.materials().size());
        assertEquals(new PickobulusModel.Material("Tungsten", 6), result.materials().get(0));
        assertEquals(new PickobulusModel.Material("Hard Stone", 4), result.materials().get(1));
        assertEquals(8L, model.estimate(cube, PityModel.parseWeights("mithril=7, gemstone=1")).pity());
        var outside = PickobulusModel.at("mining_3", "Royal Mines").estimate(cube, DEFAULT);
        assertNull(outside.pity());
        assertEquals(7, outside.blocks());
    }

    @Test
    void mithrilPowderFollowsTheKindOfMithril() {
        var ids = Map.of("minecraft:gray_wool", 2, "minecraft:prismarine", 3, "minecraft:light_blue_wool", 1);
        assertEquals(16, PickobulusModel.at("mining_3", "Royal Mines").estimate(visible(ids), DEFAULT).powder());
        // Grey wool is rock in the Hollows.
        assertEquals(14, PickobulusModel.at("crystal_hollows", "Mithril Deposits").estimate(visible(ids), DEFAULT).powder());
    }

    @Test
    void tunnelGemsFillThePityFaster() {
        var model = PickobulusModel.at("dwarven_mines", "Glacite Tunnels");
        for (String colour : List.of("blue", "brown", "black", "green")) {
            var cube = visible(Map.of("minecraft:" + colour + "_stained_glass_pane", 4));
            assertEquals(20L, model.estimate(cube, DEFAULT).pity());
            assertEquals(6L, model.estimate(cube, PityModel.parseWeights("gemstone=3")).pity());
        }
        assertEquals(16L, model.estimate(visible(Map.of("minecraft:red_stained_glass", 4)), DEFAULT).pity());
    }
}
