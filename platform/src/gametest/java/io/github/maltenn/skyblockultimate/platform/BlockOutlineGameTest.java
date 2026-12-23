package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.world.BlockOutline;
import io.github.maltenn.skyblockultimate.platform.world.BlockOutlineHook;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

final class BlockOutlineGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("world.block_outline.enabled", false);

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var pitch = context.computeOnClient(c -> c.player.getXRot());
        var pos = context.computeOnClient(c -> c.player.blockPosition().above(3));
        var original = context.computeOnClient(c -> c.level.getBlockState(pos));
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, ENABLED),
                restore(settings, BlockOutline.WHEN), restore(settings, BlockOutline.IDS),
                restore(settings, BlockOutline.STRENGTH), restore(settings, BlockOutline.FILL)));
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
                settings.override(BlockOutline.WHEN, "always");
                settings.override(BlockOutline.IDS, "");
                settings.override(BlockOutline.STRENGTH, 100L);
                settings.override(BlockOutline.FILL, 20L);
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
                c.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
                c.player.setXRot(-90);
            });
            context.waitTicks(5);
            check.accept("Outline targets placed stone", context.computeOnClient(c ->
                    c.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                            && hit.getBlockPos().equals(pos)));
            verify(context, check, "Custom outline cancels vanilla", true, false);
            context.runOnClient(c -> {
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            context.waitTicks(3);
            verify(context, check, "Disabled restores vanilla outline", false, true);
            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
                c.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            });
            context.waitTicks(5);
            verify(context, check, "Empty sky draws neither outline", false, false);
        } finally {
            context.runOnClient(c -> {
                c.level.setBlock(pos, original, 2);
                c.player.setXRot(pitch);
                mod.session().accept(previous);
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
            });
        }
    }

    private static void verify(ClientGameTestContext context, BiConsumer<String, Boolean> check,
                               String name, boolean custom, boolean vanilla) {
        long drawn = BlockOutlineHook.custom();
        long passed = BlockOutlineHook.vanilla();
        long empty = BlockOutlineHook.empty();
        context.waitTicks(5);
        check.accept(name, (BlockOutlineHook.custom() > drawn) == custom
                && (BlockOutlineHook.vanilla() > passed) == vanilla
                && (custom || vanilla || BlockOutlineHook.empty() > empty));
    }

    private static <T> Runnable restore(SettingsStore settings, Setting<T> key) {
        T value = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, value) : () -> settings.clearOverride(key);
    }
}
