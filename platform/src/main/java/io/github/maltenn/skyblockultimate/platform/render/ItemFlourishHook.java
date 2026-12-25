package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.api.render.ItemFlourish.Request;
import io.github.maltenn.skyblockultimate.core.render.ItemFlourishQueue;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

public final class ItemFlourishHook {
    private static boolean failed;

    private ItemFlourishHook() {}

    public static boolean available() {
        return !failed;
    }

    public static void tick(Minecraft client, ItemFlourishQueue queue, Function<String, ItemStack> pictures,
                            ItemBridge bridge, boolean skyblock) {
        try {
            var request = queue.take();
            if (failed) return;
            queue.report(true);
            var player = client.player;
            if (request.isEmpty() || HudHost.calm() || !skyblock || player == null || client.level == null
                    || player.itemActivation().isActive()) return;
            var effect = request.get();
            if (effect.item()) {
                var stack = picture(player, effect, pictures, bridge);
                if (!stack.isEmpty()) player.displayItemActivation(stack);
            }
            if (effect.particles()) {
                client.particleEngine.createTrackingEmitter(player, ParticleTypes.TOTEM_OF_UNDYING, 30);
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            if (!failed) LoggerFactory.getLogger(ItemFlourishHook.class).warn("Item animation unavailable", error);
            failed = true;
            queue.report(false);
        }
    }

    private static ItemStack picture(LocalPlayer player, Request request, Function<String, ItemStack> pictures,
                                     ItemBridge bridge) {
        if (request.worn()) {
            var head = player.getItemBySlot(EquipmentSlot.HEAD);
            if (!head.isEmpty() && bridge.read(head).filter(i -> request.itemId().equals(i.id())).isPresent()) {
                return head;
            }
        }
        var stack = pictures.apply(request.itemId());
        return stack.isEmpty() ? pictures.apply(request.fallbackId()) : stack;
    }
}
