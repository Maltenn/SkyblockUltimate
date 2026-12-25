package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.performance.HeldItem;
import io.github.maltenn.skyblockultimate.platform.render.HeldItemHook;
import io.github.maltenn.skyblockultimate.platform.render.HeldStillHook;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

record HeldItemGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                        SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.held_item.enabled", false);

    private static final Setting<Boolean> STILL = Setting.toggle("performance.held_still.enabled", true);

    void run() {
        var server = world.getServer();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(save(settings, ENABLED), save(settings, STILL), save(settings, HeldItem.SIZE),
                save(settings, HeldItem.SPEED), save(settings, HeldItem.STEADY), save(settings, HeldItem.ABILITY)));
        var screen = context.computeOnClient(c -> c.gui.screen());
        var mode = context.computeOnClient(c -> c.gameMode.getPlayerMode());
        var camera = context.computeOnClient(c -> c.options.getCameraType());
        float yaw = context.computeOnClient(c -> c.player.getYRot());
        float pitch = context.computeOnClient(c -> c.player.getXRot());
        ItemStack[] saved = new ItemStack[1];
        BlockPos[] target = new BlockPos[1];
        try {
            context.runOnClient(c -> {
                c.gui.setScreen(null);
                c.options.setCameraType(CameraType.FIRST_PERSON);
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(HeldItem.SIZE, 80L);
                settings.override(HeldItem.SPEED, 200L);
                settings.override(HeldItem.STEADY, true);
                settings.override(HeldItem.ABILITY, true);
            });
            if (mode != GameType.SURVIVAL) server.runCommand("gamemode survival @a");
            context.waitTicks(10);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                saved[0] = player.getMainHandItem().copy();
                player.setItemInHand(InteractionHand.MAIN_HAND, SbuClientGameTest.skyblockItem(
                        Items.DIAMOND_PICKAXE, "DIAMOND_PICKAXE", "Diamond Pickaxe",
                        "Ability: Mining Speed Boost  RIGHT CLICK"));
                var eye = BlockPos.containing(player.getEyePosition());
                for (int i = 0; i < 4; i++) {
                    var direction = net.minecraft.core.Direction.fromYRot(i * 90);
                    var at = eye.relative(direction, 2);
                    if (s.overworld().isEmptyBlock(at) && s.overworld().isEmptyBlock(eye.relative(direction))) {
                        target[0] = at;
                        break;
                    }
                }
            });
            if (target[0] == null) throw new AssertionError("No space for held item mining test");
            enable(false);
            check.accept("pickaxe equipped", context.computeOnClient(c -> c.player.getMainHandItem().is(Items.DIAMOND_PICKAXE)));
            long before = draws();
            int vanilla = mine(target[0]);
            check.accept("no held item transform while off", draws() == before);
            enable(true);
            check.accept("held item transform on", draws() > before && context.computeOnClient(c -> HeldItemHook.available()));
            context.runOnClient(c -> c.player.setXRot(-90));
            context.waitTicks(4);
            long swings = context.computeOnClient(c -> HeldItemHook.visualSwings());
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(2);
            check.accept("ability animates without a player swing", context.computeOnClient(c ->
                    HeldItemHook.visualSwings() > swings && c.player.getCurrentSwing() == null));
            int changed = mine(target[0]);
            check.accept("stone mining ticks off " + vanilla + " on " + changed, vanilla > 1 && vanilla == changed);
            enable(false);
            before = draws();
            context.waitTicks(5);
            check.accept("held item transform withdrawn", draws() == before);
            still(false);
            give("a", 1);
            check.accept("vanilla dips when a counter changes", give("a", 2) < .9f);
            still(true);
            long kept = context.computeOnClient(c -> HeldStillHook.kept());
            check.accept("hand stays still when a counter changes", give("a", 3) == 1
                    && context.computeOnClient(c -> HeldStillHook.available() && HeldStillHook.kept() > kept
                    && c.player.getMainHandItem().get(DataComponents.LORE).lines().getFirst().getString().equals("Counter: 3")));
            check.accept("another item of the same kind still dips", give("b", 3) < .9f);
        } finally {
            context.runOnClient(c -> {
                c.options.keyAttack.setDown(false);
                c.player.setYRot(yaw);
                c.player.setXRot(pitch);
                c.options.setCameraType(camera);
                restore.forEach(Runnable::run);
                mod.session().accept(previous);
                mod.kernel().features().refresh();
                c.gui.setScreen(screen);
            });
            server.runOnServer(s -> {
                if (saved[0] != null) s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, saved[0]);
                if (target[0] != null) s.overworld().removeBlock(target[0], false);
            });
            if (mode != GameType.SURVIVAL) server.runCommand("gamemode " + mode.getName() + " @a");
            context.waitTicks(5);
        }
    }

    private void enable(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(ENABLED, on);
            mod.kernel().features().refresh();
        });
        context.waitTicks(12);
    }

    private void still(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(STILL, on);
            mod.kernel().features().refresh();
        });
        context.waitTicks(5);
    }

    /** Puts this version of the tool in the hand and returns the lowest the hand went. */
    private float give(String uuid, int counter) {
        world.getServer().runOnServer(s -> {
            var stack = SbuClientGameTest.skyblockItem(Items.DIAMOND_PICKAXE, "DIAMOND_PICKAXE", "Diamond Pickaxe",
                    "Counter: " + counter);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                tag.putString("uuid", uuid);
                tag.putInt("counter", counter);
            });
            s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, stack);
        });
        float lowest = 1;
        for (int i = 0; i < 30; i++) {
            context.waitTick();
            lowest = Math.min(lowest, context.computeOnClient(c -> handHeight(c.player)));
        }
        return lowest;
    }

    private static float handHeight(LocalPlayer player) {
        try {
            var hands = LocalPlayer.class.getDeclaredField("firstPersonHandsAndItems");
            hands.setAccessible(true);
            var height = FirstPersonHandsAndItems.class.getDeclaredField("mainHandHeight");
            height.setAccessible(true);
            return height.getFloat(hands.get(player));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private long draws() {
        return context.computeOnClient(c -> HeldItemHook.transformedHands());
    }

    // Count client ticks from first damage to the predicted break, independent of frame rate.
    private int mine(BlockPos at) {
        world.getServer().runOnServer(s -> s.overworld().setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
        context.runOnClient(c -> c.player.lookAt(EntityAnchorArgument.Anchor.EYES,
                new Vec3(at.getX() + .5, at.getY() + .5, at.getZ() + .5)));
        context.waitTicks(8);
        int[] ticks = {0};
        boolean[] running = {false};
        context.runOnClient(c -> {
            if (!(c.hitResult instanceof BlockHitResult hit) || !hit.getBlockPos().equals(at)
                    || !c.level.getBlockState(at).is(Blocks.STONE)) throw new AssertionError("Not aiming at test stone");
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (!running[0]) return;
                if (client.gameMode.isDestroying() || ticks[0] > 0) ticks[0]++;
                if (client.level.isEmptyBlock(at)) {
                    client.options.keyAttack.setDown(false);
                    running[0] = false;
                }
            });
            running[0] = true;
            c.options.keyAttack.setDown(true);
        });
        context.waitTicks(40);
        return context.computeOnClient(c -> {
            c.options.keyAttack.setDown(false);
            boolean complete = !running[0];
            running[0] = false;
            return complete ? ticks[0] : -1;
        });
    }

    private static <T> Runnable save(SettingsStore settings, Setting<T> key) {
        T value = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, value) : () -> settings.clearOverride(key);
    }
}
