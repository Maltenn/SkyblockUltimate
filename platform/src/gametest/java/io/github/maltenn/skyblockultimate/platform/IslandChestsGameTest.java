package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

record IslandChestsGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                            SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var board = context.computeOnClient(c -> mod.session().scoreboard());
        var profile = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE));
        var uuid = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE_ID));
        var single = context.computeOnClient(c -> c.player.blockPosition().above(2).north(2));
        var left = single.south(4);
        var right = left.east();
        var positions = List.of(single, left, right);
        context.waitFor(c -> positions.stream().allMatch(p -> c.level.isEmptyBlock(p)), 40);
        try {
            place(single, "single");
            place(left, "left");
            place(right, "right");
            context.waitFor(c -> positions.stream().allMatch(p -> c.level.getBlockState(p).is(Blocks.CHEST)), 80);
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "dynamic", null));
                chat("You are playing on profile: Lemon");
                chat("Profile ID: 00000000-0000-0000-0000-000000001234");
                mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
                if (!testProfile()) throw new AssertionError("Missing chest test profile");
                forgetChests();
            });
            open(single, 27);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
            open(right, 54);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
            check.accept("Both chest corners from real clicks", context.computeOnClient(c -> {
                var stock = mod.session().values().get(IslandChestStock.STOCK).orElseThrow().chests();
                return stock.size() == 2 && stock.getFirst().min().equals(corner(single))
                        && stock.getFirst().size() == 27 && stock.getLast().min().equals(corner(left))
                        && stock.getLast().max().equals(corner(right));
            }));
            context.runOnClient(c -> c.getConnection().sendCommand("sbu find diamond"));
            context.waitTicks(4);
            check.accept("Find outlines both halves", context.computeOnClient(c ->
                    mod.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Outline outline
                            && outline.box().min().equals(corner(left))
                            && outline.box().max().equals(corner(right).add(1, 1, 1)))));
            open(single, 27);
            context.runOnClient(c -> {
                var menu = c.player.containerMenu;
                // Move the stack inside the chest and merge with the second slot, then close in this tick.
                for (int slot : List.of(0, 1)) {
                    c.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.PICKUP, c.player);
                }
                c.player.closeContainer();
            });
            context.waitTicks(5);
            check.accept("Final stack merge captured", context.computeOnClient(c ->
                    mod.session().values().get(IslandChestStock.STOCK).orElseThrow().chests().stream()
                            .anyMatch(chest -> chest.includes(corner(single)) && chest.free() == 26
                                    && chest.entries().getFirst().count() == 2)));
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                if (testProfile()) forgetChests();
                mod.session().accept(location);
                mod.session().accept(board);
                profile.ifPresent(name -> chat("You are playing on profile: " + name));
                uuid.ifPresent(id -> chat("Profile ID: " + id));
            });
            for (var pos : positions) world.getServer().runCommand("setblock " + coords(pos) + " air");
        }
    }

    /** It asks first, so it takes two. */
    private void forgetChests() {
        for (int i = 0; i < 2; i++) mod.services().modCommands().run("find forget all");
    }

    private boolean testProfile() {
        return mod.session().values().get(SkyblockValues.PROFILE_ID)
                .filter("00000000-0000-0000-0000-000000001234"::equals).isPresent();
    }

    private void chat(String text) {
        mod.session().accept(new Facts.Chat(GameText.of(text), false));
    }

    private void place(BlockPos pos, String type) {
        world.getServer().runCommand("setblock " + coords(pos) + " chest[facing=north,type=" + type + "]");
        for (int slot = 0; slot < 2; slot++) world.getServer().runCommand("item replace block " + coords(pos)
                + " container." + slot + " with diamond");
    }

    private void open(BlockPos pos, int size) {
        context.runOnClient(c -> c.gameMode.useItemOn(c.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        context.waitFor(c -> c.player.containerMenu instanceof ChestMenu menu && menu.getRowCount() * 9 == size
                && menu.getSlot(0).hasItem(), 80);
        context.waitTicks(3);
    }

    private static String coords(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static Vec3 corner(BlockPos pos) {
        return new Vec3(pos.getX(), pos.getY(), pos.getZ());
    }
}
