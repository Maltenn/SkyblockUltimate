package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.render.BodyFades;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.ReeledItems;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.render.BodyFadeHook;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A see-through body with armor and a held item beside a solid one, and the name over a reeled-in item. */
final class FishViewGameTest {
    private static final Setting<Boolean> CATCH = Setting.toggle("fishing.catch_name.enabled", false);

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        var server = world.getServer();
        var settings = mod.kernel().settings();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var old = context.computeOnClient(c -> settings.isOverridden(CATCH) ? settings.get(CATCH) : null);
        var fade = context.computeOnClient(c -> mod.kernel().services().get(BodyFades.class).fade());
        String tag = "sbu_" + UUID.randomUUID();
        int[] ids = new int[3];
        ItemStack[] hand = new ItemStack[1];
        try {
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                double yaw = Math.toRadians(player.getYRot());
                for (int i = 0; i < 2; i++) {
                    double side = 2 * i - 1;
                    var body = new Zombie(EntityTypes.ZOMBIE, s.overworld());
                    body.setPos(player.getX() - 4 * Math.sin(yaw) + side * Math.cos(yaw), player.getY(),
                            player.getZ() + 4 * Math.cos(yaw) + side * Math.sin(yaw));
                    body.setNoAi(true);
                    body.setSilent(true);
                    body.addTag(tag);
                    body.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                    body.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                    body.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                    s.overworld().addFreshEntity(body);
                    ids[i] = body.getId();
                }
                hand[0] = player.getItemBySlot(EquipmentSlot.MAINHAND).copy();
                player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FISHING_ROD));
            });
            context.waitTicks(10);
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(CATCH, true);
                mod.kernel().features().refresh();
                fade.set(Set.of(ids[0]), 30);
            });
            long before = context.computeOnClient(c -> BodyFadeHook.parts());
            context.waitTicks(5);
            context.runOnClient(c -> {
                check.accept("Body fade hook available", mod.kernel().services().get(BodyFades.class).available());
                check.accept("Faded body drawn see-through", BodyFadeHook.parts() > before);
                check.accept("No fade left over between bodies", !BodyFadeHook.fading());
            });
            context.takeScreenshot("sbu-body-fade");
            context.runOnClient(c -> fade.set(Set.of(), 100));
            context.waitTicks(3);
            long after = context.computeOnClient(c -> BodyFadeHook.parts());
            context.waitTicks(3);
            context.runOnClient(c -> check.accept("Bodies solid again", BodyFadeHook.parts() == after));

            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                s.overworld().addFreshEntity(new FishingHook(player, s.overworld(), 0, 0));
            });
            for (int i = 0; i < 60 && !context.computeOnClient(c -> c.player.fishing != null); i++) context.waitTicks(1);
            context.waitTicks(3);
            boolean cast = context.computeOnClient(c -> c.player.fishing != null);
            check.accept("Own hook seen", cast);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                var hook = player.fishing;
                if (hook == null) return;
                var item = new ItemEntity(s.overworld(), hook.getX(), hook.getY(), hook.getZ(),
                        SbuClientGameTest.skyblockItem(Items.SALMON, "RAW_FISH:1", "Raw Salmon", "COMMON"), 0, 0, 0);
                item.setNeverPickUp();
                item.setNoGravity(true);
                item.addTag(tag);
                s.overworld().addFreshEntity(item);
                ids[2] = item.getId();
                hook.discard();
            });
            context.waitTicks(5);
            context.runOnClient(c -> {
                check.accept("Reeled-in item found", mod.kernel().services().get(ReeledItems.class).current().stream()
                        .anyMatch(item -> item.id() == ids[2]));
                check.accept("Name over the catch", mod.services().worldShapes().shapes().stream()
                        .anyMatch(shape -> shape instanceof Shape.Tag name && name.entityId() == ids[2]));
            });
            DrawnFrame.save(context, net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots/sbu-catch-name.png"));
        } finally {
            context.runOnClient(c -> {
                fade.close();
                if (old == null) settings.clearOverride(CATCH);
                else settings.override(CATCH, old);
                mod.session().accept(previous);
                mod.kernel().features().refresh();
            });
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                if (hand[0] != null) player.setItemSlot(EquipmentSlot.MAINHAND, hand[0]);
                s.overworld().getEntities(EntityTypes.ITEM, e -> e.entityTags().contains(tag))
                        .forEach(ItemEntity::discard);
                s.overworld().getEntities(EntityTypes.ZOMBIE, e -> e.entityTags().contains(tag))
                        .forEach(Zombie::discard);
            });
        }
    }
}
