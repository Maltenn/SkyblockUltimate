package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.garden.SteadyCrops;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SteadyCropsGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.steady_crops.enabled", false);
    private static final List<Block> PLANTS = List.of(Blocks.SUNFLOWER, Blocks.ROSE_BUSH, Blocks.POPPY);
    // The row stands on coarse dirt: grass from beside it never grows over that while the test runs.
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private record Reading(Vec3 offset, List<AABB> shape) {
        static Reading at(Level level, BlockPos pos) {
            var state = level.getBlockState(pos);
            return new Reading(state.getOffset(pos), state.getShape(level, pos).toAabbs());
        }
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        var previous = context.computeOnClient(c -> {
            Map<Setting<Boolean>, Boolean> saved = new LinkedHashMap<>();
            for (var key : List.of(ENABLED, SteadyCrops.CENTER, SteadyCrops.VARIANTS)) {
                saved.put(key, settings.isOverridden(key) ? settings.get(key) : null);
            }
            return saved;
        });
        float yaw = context.computeOnClient(c -> c.player.getYRot());
        float pitch = context.computeOnClient(c -> c.player.getXRot());
        Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
        var server = world.getServer();
        try {
            context.runOnClient(c -> {
                settings.override(ENABLED, false);
                settings.override(SteadyCrops.CENTER, true);
                settings.override(SteadyCrops.VARIANTS, true);
                mod.kernel().features().refresh();
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden"));
                c.player.setYRot(0);
                c.player.setXRot(9);
            });
            context.waitTicks(4);
            var middle = context.computeOnClient(c -> findRow(c.player.blockPosition()));
            var row = row(middle);
            server.runOnServer(s -> {
                var level = s.overworld();
                row.forEach((pos, state) -> {
                    saved.put(pos, level.getBlockState(pos));
                    level.setBlock(pos, state, FLAGS);
                });
            });
            context.waitFor(c -> row.entrySet().stream()
                    .allMatch(e -> c.level.getBlockState(e.getKey()).equals(e.getValue())), 100);
            waitForRebuild(context);
            var before = context.computeOnClient(c -> {
                Map<BlockPos, Reading> readings = new LinkedHashMap<>();
                row.forEach((pos, state) -> {
                    if (!state.is(Blocks.COARSE_DIRT)) readings.put(pos, Reading.at(c.level, pos));
                });
                return readings;
            });
            var wheat = Blocks.WHEAT.defaultBlockState();
            long first = context.computeOnClient(c -> wheat.getSeed(middle));
            long second = context.computeOnClient(c -> wheat.getSeed(middle.east()));
            check.accept("different vanilla wheat seeds", first != second);
            context.takeScreenshot("sbu-crops-vanilla");
            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            waitForRebuild(context);
            context.runOnClient(c -> {
                check.accept("steady blocks available", mod.services().steadyBlocks().available());
                before.forEach((pos, old) -> {
                    var now = Reading.at(c.level, pos);
                    check.accept("vanilla shift " + pos, !old.offset.equals(Vec3.ZERO));
                    check.accept("unchanged outline " + pos, old.shape.equals(now.shape));
                    var expected = pos.equals(middle.east()) ? old.offset : Vec3.ZERO;
                    check.accept("crop or poppy offset " + pos, expected.equals(now.offset));
                });
                check.accept("uniform wheat", wheat.getSeed(middle) == 0 && wheat.getSeed(middle.east()) == 0);
            });
            context.takeScreenshot("sbu-crops-straight");
            context.runOnClient(c -> {
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            waitForRebuild(context);
            context.runOnClient(c -> {
                before.forEach((pos, old) -> check.accept("restored plant " + pos, old.equals(Reading.at(c.level, pos))));
                check.accept("restored wheat", first == wheat.getSeed(middle) && second == wheat.getSeed(middle.east()));
            });
        } finally {
            context.runOnClient(c -> {
                previous.forEach((key, value) -> {
                    if (value == null) settings.clearOverride(key);
                    else settings.override(key, value);
                });
                mod.session().accept(location);
                mod.kernel().features().refresh();
                c.player.setYRot(yaw);
                c.player.setXRot(pitch);
            });
            server.runOnServer(s -> saved.forEach((pos, state) -> s.overworld().setBlock(pos, state, FLAGS)));
            context.waitTicks(4);
        }
    }

    private static BlockPos findRow(BlockPos player) {
        for (int distance = 4; distance <= 9; distance++) {
            BlockPos middle = player.south(distance);
            if (PLANTS.stream().allMatch(b -> !b.defaultBlockState().getOffset(middle).equals(Vec3.ZERO))
                    && row(middle).entrySet().stream().allMatch(e -> e.getValue().is(Blocks.COARSE_DIRT)
                    || !e.getValue().getOffset(e.getKey()).equals(Vec3.ZERO))) return middle;
        }
        throw new AssertionError("No shifted crop row");
    }

    private static Map<BlockPos, BlockState> row(BlockPos middle) {
        Map<BlockPos, BlockState> row = new LinkedHashMap<>();
        for (int i = 0; i < PLANTS.size(); i++) {
            var pos = middle.offset(i - 1, 0, 0);
            var state = PLANTS.get(i).defaultBlockState();
            row.put(pos.below(), Blocks.COARSE_DIRT.defaultBlockState());
            row.put(pos, state);
            if (!state.is(Blocks.POPPY)) {
                row.put(pos.above(), state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
            }
        }
        return row;
    }

    private static void waitForRebuild(ClientGameTestContext context) {
        context.waitTicks(3);
        long start = System.nanoTime();
        while (System.nanoTime() - start < 2_100_000_000L) context.waitTicks(2);
        context.waitTicks(6);
    }
}
