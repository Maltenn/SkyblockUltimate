package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.ShulkerLookRegistry;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ShulkerRenderer;
import net.minecraft.client.renderer.entity.state.ShulkerRenderState;
import net.minecraft.world.item.DyeColor;
import org.slf4j.LoggerFactory;

/** Client thread only. Vanilla refills the state from the entity on every extraction. */
public final class ShulkerLookHook {
    public interface Applied {}

    private static ShulkerLookRegistry registry;
    private static Map<String, String> rules = Map.of();
    private static DyeColor[] targets;
    private static boolean failed;

    private ShulkerLookHook() {}

    public static boolean available() {
        return !failed && Applied.class.isAssignableFrom(ShulkerRenderer.class);
    }

    public static void tick(Minecraft client, ShulkerLookRegistry service, boolean skyblock) {
        if (failed) return;
        registry = service;
        try {
            boolean ready = available();
            registry.report(ready);
            Map<String, String> next = ready && skyblock && client.level != null ? registry.current() : Map.of();
            if (next.equals(rules)) return;
            targets = next.isEmpty() ? null : palette(next);
            rules = next;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    private static DyeColor[] palette(Map<String, String> dyes) {
        DyeColor[] result = new DyeColor[16];
        dyes.forEach((source, target) -> {
            DyeColor from = Objects.requireNonNull(DyeColor.byName(source, null));
            result[from.getId()] = Objects.requireNonNull(DyeColor.byName(target, null));
        });
        return result;
    }

    public static void apply(ShulkerRenderState state) {
        if (targets == null) return;
        try {
            if (state.isInvisible || state.color == null) return;
            DyeColor target = targets[state.color.getId()];
            if (target != null) state.color = target;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    private static void fail(Throwable error) {
        targets = null;
        failed = true;
        registry.report(false);
        LoggerFactory.getLogger(ShulkerLookHook.class).warn("Using vanilla shulker colours after {}", error.toString());
    }
}
