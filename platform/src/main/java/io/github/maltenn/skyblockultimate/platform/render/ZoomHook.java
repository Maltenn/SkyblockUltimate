package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.core.render.ZoomMotion;
import io.github.maltenn.skyblockultimate.core.render.ZoomRegistry;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientLevel;

/** Client-thread bridge. A broken hook leaves the whole camera and wheel to vanilla. */
public final class ZoomHook {
    public interface FovApplied {}
    public interface MouseApplied {}

    private static ZoomRegistry registry;
    private static BooleanSupplier onSkyblock;
    private static KeyMapping key;
    private static ClientLevel world;
    private static boolean failed;
    private static boolean ready;
    private static double scale = 1;
    private static boolean smoothing;

    private ZoomHook() {}

    public static boolean fovHookApplied() {
        return !failed && FovApplied.class.isAssignableFrom(Camera.class);
    }

    public static boolean mouseHookApplied() {
        return !failed && MouseApplied.class.isAssignableFrom(MouseHandler.class);
    }

    public static void install(ZoomRegistry service, BooleanSupplier skyblock) {
        registry = service;
        onSkyblock = skyblock;
    }

    public static void register(KeyMapping.Category category) {
        try {
            key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.zoom",
                    InputConstants.UNKNOWN.getValue(), category));
        } catch (LinkageError | RuntimeException missing) {
            key = null;
            failed = true;
        }
    }

    public static void tick(Minecraft client) {
        try {
            ready = key != null && fovHookApplied() && mouseHookApplied();
            registry.report(ready);
            boolean changed = world != client.level;
            world = client.level;
            boolean clicked = false;
            while (key != null && key.consumeClick()) clicked = true;
            var screen = client.gui.screen();
            if (!ready || changed || world == null || client.player == null || !onSkyblock.getAsBoolean()
                    || (screen != null && !(screen instanceof ChatScreen))) {
                registry.cancel();
                smoothing = false;
                scale = 1;
                return;
            }
            long now = System.nanoTime();
            boolean down = key.isDown();
            // A short physical tap can start and finish between two end ticks.
            if (clicked && !down && screen == null) registry.key(true, now);
            registry.key(down, now);
            smoothing = registry.cinematic();
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
        }
    }

    private static boolean active() {
        return ready && !failed && onSkyblock.getAsBoolean();
    }

    public static float fov(float vanilla) {
        try {
            if (active()) {
                double level = registry.frame(System.nanoTime(), HudHost.calm());
                scale = registry.sensitivity();
                smoothing = registry.cinematic();
                return ZoomMotion.fov(vanilla, level);
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
        }
        return vanilla;
    }

    public static boolean scroll(double vertical) {
        try {
            return active() && registry.scroll(vertical);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            return false;
        }
    }

    public static double turn(double delta) {
        try {
            if (active()) return delta * scale;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
        }
        return delta;
    }

    public static boolean hidesHand() {
        try {
            return active() && registry.hidesHand();
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            return false;
        }
    }

    public static boolean cinematic(boolean vanilla) {
        try {
            return vanilla || (active() && smoothing);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
            return vanilla;
        }
    }
}
