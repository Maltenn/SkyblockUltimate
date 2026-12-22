package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.render.ItemFlourish;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.dungeons.SaveAnimation;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class SaveAnimationGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("dungeons.save_animation.enabled", false);
    private static final Setting<Boolean> TIMER = Setting.toggle("dungeons.invincibility.enabled", true);
    private static final String ID = "STARRED_BONZO_MASK";

    static void run(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                    BiConsumer<String, Boolean> check) {
        var server = world.getServer();
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, ENABLED), restore(settings, TIMER),
                restore(settings, SaveAnimation.BONZO), restore(settings, SaveAnimation.SPIRIT),
                restore(settings, SaveAnimation.ITEM), restore(settings, SaveAnimation.PARTICLES)));
        var old = new AtomicReference<ItemStack>();
        var save = new Facts.Chat(GameText.of("Your Bonzo's Mask saved your life!"), false);
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
                settings.override(TIMER, false);
                mod.kernel().features().refresh();
            });
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                old.set(player.getItemBySlot(EquipmentSlot.HEAD).copy());
                player.setItemSlot(EquipmentSlot.HEAD,
                        SbuClientGameTest.skyblockItem(Items.LEATHER_HELMET, ID, "Bonzo's Mask"));
            });
            for (int i = 0; i < 100; i++) {
                if (context.computeOnClient(c -> mod.session().values().get(SkyblockValues.ARMOR_HELMET)
                        .filter(item -> ID.equals(item.id())).isPresent())) break;
                context.waitTicks(1);
            }
            context.runOnClient(c -> {
                check.accept("Bonzo helmet received", mod.session().values().get(SkyblockValues.ARMOR_HELMET)
                        .filter(item -> ID.equals(item.id())).isPresent());
                settings.override(SaveAnimation.BONZO, true);
                settings.override(SaveAnimation.SPIRIT, true);
                settings.override(SaveAnimation.ITEM, true);
                settings.override(SaveAnimation.PARTICLES, true);
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
                check.accept("Item animation available", mod.kernel().services().get(ItemFlourish.class).available());
                mod.session().accept(save);
            });
            context.waitTicks(8);
            int before = context.computeOnClient(c -> {
                var animation = c.player.itemActivation();
                check.accept("Bonzo animation active", animation.isActive());
                check.accept("Worn mask spins", ItemStack.matches(animation.item(), c.player.getItemBySlot(EquipmentSlot.HEAD)));
                mod.session().accept(new Facts.Chat(GameText.of("Second Wind Activated! Your Spirit Mask saved your life!"), false));
                return animation.ticks();
            });
            context.waitTicks(2);
            context.runOnClient(c -> {
                var animation = c.player.itemActivation();
                check.accept("Spirit save leaves Bonzo spinning", animation.isActive() && animation.ticks() < before
                        && ItemStack.matches(animation.item(), c.player.getItemBySlot(EquipmentSlot.HEAD)));
            });
            context.takeScreenshot("sbu-save-animation");
            context.waitTicks(41);
            context.runOnClient(c -> {
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
                mod.session().accept(save);
            });
            context.waitTicks(3);
            context.runOnClient(c -> check.accept("No animation when disabled", !c.player.itemActivation().isActive()));
        } finally {
            context.runOnClient(c -> {
                mod.session().accept(previous);
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
            });
            if (old.get() != null) server.runOnServer(s ->
                    s.getPlayerList().getPlayers().getFirst().setItemSlot(EquipmentSlot.HEAD, old.get()));
        }
    }

    private static <T> Runnable restore(SettingsStore settings, Setting<T> key) {
        T value = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, value) : () -> settings.clearOverride(key);
    }
}
