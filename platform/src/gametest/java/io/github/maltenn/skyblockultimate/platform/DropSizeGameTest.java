package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.render.DropSizes;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.performance.DropSize;
import io.github.maltenn.skyblockultimate.platform.render.DropSizeHook;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class DropSizeGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.drop_size.enabled", false);

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        var server = world.getServer();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, ENABLED),
                restore(settings, DropSize.LEGENDARY), restore(settings, DropSize.COMMON),
                restore(settings, DropSize.MYTHIC)));
        String tag = "sbu_" + UUID.randomUUID();
        int[] ids = new int[3];
        try {
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                double yaw = Math.toRadians(player.getYRot());
                var stacks = List.of(SbuClientGameTest.skyblockItem(Items.DIAMOND_SWORD, "ASPECT_OF_THE_DRAGONS",
                                "Aspect of the Dragons", "LEGENDARY SWORD"),
                        SbuClientGameTest.skyblockItem(Items.WOODEN_SWORD, "WOOD_SWORD", "Wooden Sword", "COMMON"),
                        new ItemStack(Items.IRON_SWORD));
                for (int i = 0; i < ids.length; i++) {
                    double side = i - 1;
                    var item = new ItemEntity(s.overworld(), player.getX() - 4 * Math.sin(yaw) + side * Math.cos(yaw),
                            player.getY(), player.getZ() + 4 * Math.cos(yaw) + side * Math.sin(yaw),
                            stacks.get(i), 0, 0, 0);
                    item.setNeverPickUp();
                    item.setNoGravity(true);
                    item.addTag(tag);
                    s.overworld().addFreshEntity(item);
                    ids[i] = item.getId();
                }
            });
            for (int i = 0; i < 100; i++) {
                if (context.computeOnClient(c -> c.level.getEntity(ids[0]) instanceof ItemEntity
                        && c.level.getEntity(ids[1]) instanceof ItemEntity
                        && c.level.getEntity(ids[2]) instanceof ItemEntity)) break;
                context.waitTicks(1);
            }
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(DropSize.LEGENDARY, 150L);
                settings.override(DropSize.COMMON, 100L);
                settings.override(DropSize.MYTHIC, 175L);
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(5);
            context.runOnClient(c -> {
                check.accept("Drop size hook available", mod.kernel().services().get(DropSizes.class).available());
                check.accept("Legendary drop enlarged", scale(c, ids[0]) == 1.5f);
                check.accept("Common drop unchanged", scale(c, ids[1]) == 1f);
                check.accept("Vanilla drop unchanged", scale(c, ids[2]) == 1f);
            });
            context.takeScreenshot("sbu-drop-size-on");
            context.runOnClient(c -> {
                if (c.level.getEntity(ids[0]) instanceof ItemEntity drop
                        && c.level.getEntity(ids[1]) instanceof ItemEntity common) {
                    var original = drop.getItem();
                    try {
                        drop.setItem(common.getItem().copy());
                        check.accept("Replacement stack resets size", scale(c, ids[0]) == 1f);
                        drop.setItem(withStyle(original, "minecraft:mythic"));
                        check.accept("Foreign style falls back to lore", scale(c, ids[0]) == 1.5f);
                        drop.setItem(withStyle(original, "hypixel_skyblock:unknown"));
                        check.accept("Unknown style falls back to lore", scale(c, ids[0]) == 1.5f);
                        drop.setItem(withStyle(original, "hypixel_skyblock:mythic"));
                        check.accept("Recognised style wins over lore", scale(c, ids[0]) == 1.75f);
                        var styled = new ItemStack(Items.DIAMOND_SWORD);
                        styled.set(DataComponents.TOOLTIP_STYLE, Identifier.parse("hypixel_skyblock:mythic"));
                        drop.setItem(styled);
                        check.accept("Tooltip style alone identifies mythic", scale(c, ids[0]) == 1.75f);
                    } finally {
                        drop.setItem(original);
                    }
                }
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            // One vanilla bob cycle is about 63 ticks.
            context.waitTicks(63);
            context.runOnClient(c -> check.accept("Legendary drop restored", scale(c, ids[0]) == 1f));
            context.takeScreenshot("sbu-drop-size-off");
            DropOutlineGameTest.run(context, world, mod, check, ids);
        } finally {
            context.runOnClient(c -> {
                mod.session().accept(previous);
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
            });
            server.runOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> e.entityTags().contains(tag))
                    .forEach(ItemEntity::discard));
        }
    }

    private static ItemStack withStyle(ItemStack original, String id) {
        var copy = original.copy();
        copy.set(DataComponents.TOOLTIP_STYLE, Identifier.parse(id));
        return copy;
    }

    private static float scale(Minecraft client, int id) {
        if (!(client.level.getEntity(id) instanceof ItemEntity item)) return Float.NaN;
        var state = client.getEntityRenderDispatcher().getRenderer(item).createRenderState(item, 1f);
        return state instanceof DropSizeHook.State sized ? sized.sbu$dropSize() : Float.NaN;
    }

    private static <T> Runnable restore(SettingsStore settings, Setting<T> key) {
        T value = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, value) : () -> settings.clearOverride(key);
    }
}
