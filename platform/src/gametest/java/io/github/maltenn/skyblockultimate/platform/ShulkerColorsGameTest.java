package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.render.ShulkerLooks;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.foraging.ShulkerColors;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ShulkerRenderState;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.item.DyeColor;

final class ShulkerColorsGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("foraging.shulker_colors.enabled", false);

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        var server = world.getServer();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, ENABLED),
                restore(settings, ShulkerColors.HIDEONLEAF)));
        String tag = "sbu_" + UUID.randomUUID();
        String summon = "execute at @p rotated ~ 0 run summon minecraft:shulker ";
        String data = " {NoAI:1b,Silent:1b,Tags:[\"" + tag + "\"],Color:";
        var green = new AtomicInteger(-1);
        var purple = new AtomicInteger(-1);
        try {
            server.runCommand(summon + "^1 ^ ^4" + data + "13b}");
            server.runCommand(summon + "^-1 ^ ^4" + data + "10b}");
            server.runOnServer(s -> {
                for (var mob : s.overworld().getEntities(EntityTypes.SHULKER, e -> e.entityTags().contains(tag))) {
                    if (mob.getColor() == DyeColor.GREEN) green.set(mob.getId());
                    if (mob.getColor() == DyeColor.PURPLE) purple.set(mob.getId());
                }
            });
            for (int i = 0; i < 100; i++) {
                if (context.computeOnClient(c -> c.level.getEntity(green.get()) instanceof Shulker
                        && c.level.getEntity(purple.get()) instanceof Shulker)) break;
                context.waitTicks(1);
            }
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "foraging_2", "Galatea"));
                settings.override(ShulkerColors.HIDEONLEAF, "magenta");
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
            context.runOnClient(c -> {
                check.accept("Shulker renderer available", mod.kernel().services().get(ShulkerLooks.class).available());
                check.accept("Green shulker draws magenta and stays green",
                        drawn(c, green.get(), DyeColor.GREEN, DyeColor.MAGENTA));
                check.accept("Purple shulker unchanged", drawn(c, purple.get(), DyeColor.PURPLE, DyeColor.PURPLE));
            });
            context.takeScreenshot("sbu-shulker-colors-on");
            context.runOnClient(c -> {
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
            context.runOnClient(c -> check.accept("Green shulker restored",
                    drawn(c, green.get(), DyeColor.GREEN, DyeColor.GREEN)));
            context.takeScreenshot("sbu-shulker-colors-off");
        } finally {
            context.runOnClient(c -> {
                mod.session().accept(previous);
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
            });
            server.runOnServer(s -> s.overworld().getEntities(EntityTypes.SHULKER, e -> e.entityTags().contains(tag))
                    .forEach(Shulker::discard));
        }
    }

    private static boolean drawn(Minecraft client, int id, DyeColor original, DyeColor expected) {
        if (!(client.level.getEntity(id) instanceof Shulker shulker)) return false;
        var state = client.getEntityRenderDispatcher().getRenderer(shulker).createRenderState(shulker, 1f);
        return state instanceof ShulkerRenderState look && look.color == expected && shulker.getColor() == original;
    }

    private static <T> Runnable restore(SettingsStore settings, Setting<T> key) {
        T value = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, value) : () -> settings.clearOverride(key);
    }
}
