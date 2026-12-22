package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.CameraViews.View;
import io.github.maltenn.skyblockultimate.core.render.CameraViewRegistry;
import java.util.function.BooleanSupplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** Filters the next key-selected perspective without touching the current camera. */
public final class CameraViewHook {
    public interface Applied {}

    private static CameraViewRegistry registry;
    private static BooleanSupplier onSkyblock;
    private static boolean failed;

    private CameraViewHook() {}

    public static void install(CameraViewRegistry service, BooleanSupplier skyblock) {
        registry = service;
        onSkyblock = skyblock;
    }

    public static boolean applied() {
        return !failed && Applied.class.isAssignableFrom(Minecraft.class);
    }

    public static void tick() {
        try {
            registry.report(applied());
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
        }
    }

    public static CameraType next(CameraType vanilla) {
        try {
            if (failed || registry == null || !onSkyblock.getAsBoolean()) return vanilla;
            View skip = registry.skipped().orElse(null);
            if ((skip == View.FRONT && vanilla == CameraType.THIRD_PERSON_FRONT)
                    || (skip == View.BACK && vanilla == CameraType.THIRD_PERSON_BACK)) {
                return vanilla.cycle();
            }
        } catch (RuntimeException | LinkageError | AssertionError error) {
            failed = true;
        }
        return vanilla;
    }
}
