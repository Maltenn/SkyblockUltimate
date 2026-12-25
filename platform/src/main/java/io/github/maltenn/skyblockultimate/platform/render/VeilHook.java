package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clear;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Veil;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.LoggerFactory;

/**
 * Bodies in the way and clear air. Client thread, drawing only. A see-through body is drawn by
 * {@link BodyFadeHook}, the one place that fades bodies, and a body left out is simply not drawn, so nothing
 * hidden can show.
 */
public final class VeilHook {
    public interface AirApplied {}

    private record Place(Set<EntityType<?>> types, double x, double y, double z, double square) {}

    private static final int WHOLE = 100;
    private static final Int2IntOpenHashMap BODIES = new Int2IntOpenHashMap();
    private static Place[] places = new Place[0];
    private static List<Veil> built = List.of();
    private static int air;
    private static boolean airFailed;

    private VeilHook() {}

    public static boolean available() {
        return !RenderLimitHook.failed() && RenderLimitHook.entityHookApplied() && BodyFadeHook.available();
    }

    public static boolean airAvailable() {
        return !airFailed && AirApplied.class.isAssignableFrom(AtmosphericFogEnvironment.class);
    }

    static void tick(RenderLimitRegistry registry, boolean inGame) {
        boolean ready = available();
        registry.reportView(ready, airAvailable());
        air = inGame && !airFailed ? registry.clearAir() : 0;
        var next = inGame && ready ? registry.veils() : List.<Veil>of();
        if (next == built) return;
        built = next;
        BODIES.clear();
        var clear = new ArrayList<Place>();
        for (Veil veil : next) {
            for (int id : veil.bodies()) BODIES.put(id, Math.min(BODIES.getOrDefault(id, WHOLE), veil.opacity()));
            for (Clear place : veil.clear()) clear.add(place(place));
        }
        places = clear.toArray(Place[]::new);
    }

    private static Place place(Clear clear) {
        Set<EntityType<?>> types = Collections.newSetFromMap(new IdentityHashMap<>());
        for (String id : clear.types()) {
            var key = Identifier.tryParse(id);
            if (key != null) BuiltInRegistries.ENTITY_TYPE.getOptional(key).ifPresent(types::add);
        }
        var at = clear.center();
        return new Place(types, at.x(), at.y(), at.z(), clear.radius() * clear.radius());
    }

    /** Whether this entity is left out. Never the player. */
    static boolean hides(Entity entity) {
        if (BODIES.isEmpty() && places.length == 0) return false;
        if (entity == Minecraft.getInstance().player) return false;
        if (!BODIES.isEmpty() && entity instanceof LivingEntity && BODIES.getOrDefault(entity.getId(), WHOLE) == 0) {
            return true;
        }
        for (Place place : places) {
            if (place.types().contains(entity.getType())
                    && entity.distanceToSqr(place.x(), place.y(), place.z()) <= place.square()) return true;
        }
        return false;
    }

    /** Whether any body is asked to be see-through or left out. */
    static boolean fades() {
        return !BODIES.isEmpty();
    }

    /**
     * Percent of this body that stays, 100 for one that is not named. Real players count here, unlike in
     * {@link io.github.maltenn.skyblockultimate.api.render.BodyFades}. Never the player, and never a body the game
     * draws invisible: that one keeps the game's own drawing.
     */
    public static int fade(Entity entity) {
        if (BODIES.isEmpty() || entity == Minecraft.getInstance().player || entity.isInvisible()) return WHOLE;
        int percent = BODIES.getOrDefault(entity.getId(), WHOLE);
        return percent == 0 ? WHOLE : percent;
    }

    /** Only ever moves the haze farther away. The render distance has its own fog, which FogRenderer sets later. */
    public static void clearAir(FogData fog, float distance) {
        if (air <= 0) return;
        try {
            // A boss fight that asks for world fog keeps it.
            if (Minecraft.getInstance().gui.hud.getBossOverlay().shouldCreateWorldFog()) return;
            if (fog.environmentalEnd >= air) return;
            fog.environmentalEnd = air;
            fog.environmentalStart = Math.max(fog.environmentalStart, air - Math.clamp(air * 0.25f, 8f, 64f));
            fog.skyEnd = Math.max(fog.skyEnd, Math.min(distance, air));
        } catch (RuntimeException | LinkageError error) {
            airFailed = true;
            air = 0;
            LoggerFactory.getLogger(VeilHook.class).warn("Using the game's own air fog", error);
        }
    }

    public static String status() {
        return (RenderLimitHook.failed() ? "failed" : available() ? "ready" : "missing") + ", " + BODIES.size() + " bodies";
    }
}
