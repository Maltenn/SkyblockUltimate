package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;

/** What features learn of real blocks: the ones in sight, and nothing of one behind a wall. */
record BlockSightGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                          BiConsumer<String, Boolean> check) {
    private static final int Y = 180;
    private static final Vec3 GOLD = new Vec3(0, Y + 1, 6);
    private static final Vec3 CORNER = new Vec3(0, Y + 1, 4);

    void run() {
        var back = context.computeOnClient(c -> c.player.position());
        float yaw = context.computeOnClient(c -> c.player.getYRot());
        float pitch = context.computeOnClient(c -> c.player.getXRot());
        try {
            command("fill -5 " + (Y - 1) + " -2 5 " + (Y + 5) + " 9 air");
            command("fill -5 " + (Y - 1) + " -2 5 " + (Y - 1) + " 2 stone");
            command("fill -4 " + Y + " 4 4 " + (Y + 4) + " 4 stone");
            command("setblock 2 " + (Y + 1) + " 3 emerald_block");
            command("setblock 0 " + (Y + 1) + " 6 gold_block");
            look(0);
            shown("gold_block", new BlockPos(0, Y + 1, 6));
            wall();
            aim();
            opening();
        } finally {
            command("fill -5 " + (Y - 1) + " -2 5 " + (Y + 5) + " 9 air");
            command("tp @a " + back.x + " " + back.y + " " + back.z + " " + yaw + " " + pitch);
            context.waitTicks(10);
        }
    }

    private void wall() {
        var seen = cube();
        check.accept("the wall and the block in front of it are in sight " + seen.size(), has(seen, "stone", CORNER)
                && has(seen, "emerald_block", new Vec3(2, Y + 1, 3)));
        check.accept("the gold behind the wall is not reported", none(seen, "gold_block"));
        check.accept("nothing behind the wall is", seen.stream().allMatch(b -> b.position().z() <= 4));
        check.accept("near does not tell of it either", context.computeOnClient(c ->
                blocks().near(Set.of("minecraft:gold_block"), 8).isEmpty()
                        && blocks().near(Set.of("minecraft:emerald_block"), 8).size() == 1));
        // The same answer with and without the gold: its absence cannot be read from anything else.
        command("setblock 0 " + (Y + 1) + " 6 air");
        shown("air", new BlockPos(0, Y + 1, 6));
        check.accept("the answer is the same without the gold", cube().equals(seen));
        command("setblock 0 " + (Y + 1) + " 6 gold_block");
        shown("gold_block", new BlockPos(0, Y + 1, 6));

        // Set into the wall, with stone in front of it: touching the wall is not enough.
        command("setblock 1 " + (Y + 1) + " 5 diamond_block");
        shown("diamond_block", new BlockPos(1, Y + 1, 5));
        check.accept("nor a block right behind it", none(cube(), "diamond_block"));
    }

    private void aim() {
        check.accept("aimed gives the wall, not what is behind it", context.computeOnClient(c -> blocks().aimed(0, 24)
                .filter(b -> b.equals(new TargetBlock("minecraft:stone", CORNER))).isPresent()));
        check.accept("from higher up the block above", context.computeOnClient(c -> blocks().aimed(1, 24)
                .filter(b -> b.position().equals(CORNER.add(0, 1, 0))).isPresent()));
        check.accept("nothing within two blocks", context.computeOnClient(c -> blocks().aimed(0, 2).isEmpty()));
        check.accept("a broken height is no block", context.computeOnClient(c -> blocks().aimed(Double.NaN, 24).isEmpty()));
        look(-90);
        check.accept("nor is the sky", context.computeOnClient(c -> blocks().aimed(0, 24).isEmpty()));
        look(0);
        check.accept("a place that is not loaded has no answer", context.computeOnClient(c ->
                blocks().cube(new Vec3(100_000, Y, 100_000), 1, 1).isEmpty()));
    }

    /** Through glass and through a hole the same gold is there at once. */
    private void opening() {
        command("setblock 0 " + (Y + 1) + " 4 glass");
        shown("glass", new BlockPos(0, Y + 1, 4));
        check.accept("glass is in sight and so is the gold behind it", has(cube(), "glass", CORNER) && has(cube(), "gold_block", GOLD));
        check.accept("aimed stops at the glass", context.computeOnClient(c -> blocks().aimed(0, 24)
                .filter(b -> b.block().equals("minecraft:glass")).isPresent()));
        command("setblock 0 " + (Y + 1) + " 4 air");
        shown("air", new BlockPos(0, Y + 1, 4));
        check.accept("so it is through a hole", has(cube(), "gold_block", GOLD));
        check.accept("and aimed reaches it", context.computeOnClient(c -> blocks().aimed(0, 24)
                .filter(b -> b.equals(new TargetBlock("minecraft:gold_block", GOLD))).isPresent()));
        command("setblock 0 " + (Y + 1) + " 4 stone");
        shown("stone", new BlockPos(0, Y + 1, 4));
        check.accept("closed again it is gone", none(cube(), "gold_block"));
    }

    private List<TargetBlock> cube() {
        return context.computeOnClient(c -> blocks().cube(CORNER, 2, 2).orElseThrow().visible());
    }

    private VisibleBlocks blocks() {
        return mod.kernel().services().get(VisibleBlocks.class);
    }

    private static boolean has(List<TargetBlock> seen, String block, Vec3 at) {
        return seen.contains(new TargetBlock("minecraft:" + block, at));
    }

    private static boolean none(List<TargetBlock> seen, String block) {
        return seen.stream().noneMatch(b -> b.block().equals("minecraft:" + block));
    }

    private void command(String text) {
        world.getServer().runCommand(text);
    }

    /** Stands in front of the wall, looking at it, and waits until the client does. */
    private void look(int pitch) {
        command("tp @a 0.5 " + Y + " 0.5 0 " + pitch);
        for (int i = 0; i < 60 && !context.computeOnClient(c -> c.player.position().distanceTo(
                new net.minecraft.world.phys.Vec3(.5, Y, .5)) < .01 && c.player.getXRot() == pitch && c.player.getYRot() % 360 == 0); i++) {
            context.waitTick();
        }
    }

    /** Waits until the client has this block. */
    private void shown(String block, BlockPos at) {
        for (int i = 0; i < 60; i++) {
            if (context.computeOnClient(c -> BuiltInRegistries.BLOCK.getKey(c.level.getBlockState(at).getBlock()).getPath().equals(block))) return;
            context.waitTick();
        }
        check.accept("the client has " + block + " at " + at.toShortString(), false);
    }
}
