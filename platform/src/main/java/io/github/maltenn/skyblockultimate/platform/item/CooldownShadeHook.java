package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.core.render.CooldownShadeRegistry;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/**
 * The game's white cooldown shade, drawn by one method for the hotbar and every menu. Asked about a
 * stack only while the game would shade it. After an error the game's own shade is back for good.
 */
public final class CooldownShadeHook {
    private static CooldownShadeRegistry registry;
    private static ItemBridge bridge;
    private static BooleanSupplier onSkyblock;
    private static boolean seen;
    private static boolean failed;

    private CooldownShadeHook() {}

    public static void install(CooldownShadeRegistry shades, ItemBridge items, BooleanSupplier skyblock) {
        registry = shades;
        bridge = items;
        onSkyblock = skyblock;
    }

    public static String status() {
        return failed ? "failed, the game draws its own" : seen ? "ok" : "missing or not drawn yet";
    }

    /** The share of the slot to shade: what the game worked out, or nothing for a hidden shade. */
    public static float shade(ItemStack stack, float vanilla) {
        seen = true;
        if (vanilla <= 0 || failed || registry == null || registry.isEmpty()) return vanilla;
        try {
            if (!Minecraft.getInstance().isSameThread() || !onSkyblock.getAsBoolean()) return vanilla;
            var item = bridge.read(stack);
            return item.isPresent() && registry.hides(item.get()) ? 0 : vanilla;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            LoggerFactory.getLogger(CooldownShadeHook.class).warn("Using the game's cooldown shade", error);
            return vanilla;
        }
    }
}
