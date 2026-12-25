package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;

/** Two small choices about how entities look: no flames on them, and your own name in third person. */
public final class EntityLookHook {
    public interface FireApplied {}

    public interface NameApplied {}

    private static RenderLimitRegistry registry;
    /** The world is being prepared, not a character in a menu. */
    private static boolean world;

    private EntityLookHook() {}

    public static void install(RenderLimitRegistry limits) {
        registry = limits;
    }

    public static boolean hidesFire() {
        return registry != null && registry.hidesEntityFire();
    }

    public static void world(boolean preparing) {
        world = preparing;
    }

    /**
     * Whether the name of the entity the camera follows may show. Vanilla's other rules still count: hidden HUD,
     * invisible, or somebody riding.
     */
    public static boolean showsOwnName(Entity entity) {
        if (!world || registry == null || !registry.showsOwnName()) return false;
        var client = Minecraft.getInstance();
        return entity == client.player && !client.options.getCameraType().isFirstPerson();
    }

    public static String fireStatus() {
        return status(FireApplied.class.isAssignableFrom(EntityRenderer.class), hidesFire());
    }

    public static String ownNameStatus() {
        return status(NameApplied.class.isAssignableFrom(LivingEntityRenderer.class),
                registry != null && registry.showsOwnName());
    }

    private static String status(boolean applied, boolean on) {
        return !applied ? "missing" : on ? "on" : "off";
    }
}
