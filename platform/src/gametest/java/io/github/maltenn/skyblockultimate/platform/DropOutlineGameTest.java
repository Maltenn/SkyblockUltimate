package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.render.DropOutlines;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.features.performance.DropOutline;
import io.github.maltenn.skyblockultimate.platform.render.DropOutlineHook;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;

/** Shares the legendary, common and unrecognised drops from the size scene. */
final class DropOutlineGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.drop_outline.enabled", false);

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check, int[] ids) {
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> {
            var old = settings.isOverridden(ENABLED) ? settings.get(ENABLED) : null;
            var min = settings.isOverridden(DropOutline.MIN_RARITY) ? settings.get(DropOutline.MIN_RARITY) : null;
            return (Runnable) () -> {
                if (old == null) settings.clearOverride(ENABLED);
                else settings.override(ENABLED, old);
                if (min == null) settings.clearOverride(DropOutline.MIN_RARITY);
                else settings.override(DropOutline.MIN_RARITY, min);
                mod.kernel().features().refresh();
            };
        });
        try {
            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                settings.override(DropOutline.MIN_RARITY, "rare");
                mod.kernel().features().refresh();
            });
            context.waitTicks(6);
            context.runOnClient(c -> {
                check.accept("Drop outline hooks fired", mod.kernel().services().get(DropOutlines.class).available());
                check.accept("Legendary outline is gold", color(c, ids[0]) == 0xFFFFAA00);
                check.accept("Common below threshold", color(c, ids[1]) == 0);
                check.accept("Unknown drop unmarked", color(c, ids[2]) == 0);
                var camera = c.gameRenderer.mainCamera().position();
                var item = c.level.getEntity(ids[0]);
                var wall = BlockPos.containing(camera.lerp(item.position().add(0, 0.125, 0), 0.5));
                var before = c.level.getBlockState(wall);
                try {
                    c.level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
                    check.accept("Wall invalidates cached sight immediately", color(c, ids[0]) == 0);
                } finally {
                    c.level.setBlock(wall, before, 2);
                }
            });
            context.waitTicks(5);
            context.takeScreenshot("sbu-drop-outline");
            world.getServer().runOnServer(s -> s.overworld().getEntity(ids[0]).setGlowingTag(true));
            for (int i = 0; i < 60; i++) {
                if (context.computeOnClient(c -> c.level.getEntity(ids[0]).isCurrentlyGlowing())) break;
                context.waitTicks(1);
            }
            context.runOnClient(c -> {
                check.accept("Server white glow preserved", color(c, ids[0]) == 0xFFFFFFFF);
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            world.getServer().runOnServer(s -> s.overworld().getEntity(ids[0]).setGlowingTag(false));
            context.waitTicks(6);
            context.runOnClient(c -> check.accept("Outlines off restores vanilla", color(c, ids[0]) == 0));
        } finally {
            context.runOnClient(c -> restore.run());
        }
    }

    private static int color(Minecraft client, int id) {
        var item = (ItemEntity) client.level.getEntity(id);
        var state = client.getEntityRenderDispatcher().getRenderer(item).createRenderState(item, 1f);
        DropOutlineHook.collect(item, state);
        DropOutlineHook.finish(client.gameRenderer.mainCamera());
        return state.outlineColor;
    }
}
