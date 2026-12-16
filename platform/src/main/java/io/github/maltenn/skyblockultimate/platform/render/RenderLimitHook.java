package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan;
import io.github.maltenn.skyblockultimate.platform.world.FishingWatch;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The bridge between the render mixins and {@link RenderLimitRegistry} (architecture §18.2).
 * Rendering only: the mixins skip drawing an entity or creating a particle, nothing else. A few
 * times a second {@link #tick} plans which entity ids to skip; a frame then pays one set lookup
 * per entity. Off the SkyBlock server, before {@link #install}, and after any failure, everything
 * is drawn.
 */
public final class RenderLimitHook {
    /** Implemented by the mixin targets, so {@code /sbu status} can tell whether the hooks applied. */
    public interface Applied {
    }

    /** Ticks between plans. */
    private static final int EVERY = 5;
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    private static RenderLimitRegistry registry;
    private static BooleanSupplier onSkyblock = () -> false;
    private static volatile Set<Integer> hidden = Set.of();
    private static volatile Limits limits = Limits.NONE;
    private static int ticks;
    private static boolean failed;
    private static long planned;

    private RenderLimitHook() {
    }

    public static void install(RenderLimitRegistry limitRegistry, BooleanSupplier skyblock) {
        registry = limitRegistry;
        onSkyblock = skyblock;
    }

    public static boolean entityHookApplied() {
        return Applied.class.isAssignableFrom(net.minecraft.client.renderer.entity.EntityRenderDispatcher.class);
    }

    public static boolean particleHookApplied() {
        return Applied.class.isAssignableFrom(net.minecraft.client.particle.ParticleEngine.class);
    }

    /** Entities hidden by the last plan, for {@code /sbu status}. */
    public static int hiddenCount() {
        return hidden.size();
    }

    public static boolean failed() {
        return failed;
    }

    /** Called once per client tick. */
    public static void tick(Minecraft client) {
        if (registry == null || failed || ++ticks % EVERY != 0) {
            return;
        }
        try {
            Limits now = onSkyblock.getAsBoolean() ? registry.current() : Limits.NONE;
            limits = now;
            ClientLevel level = client.level;
            LocalPlayer player = client.player;
            if (level == null || player == null || (!now.hideDecorativeStands() && !now.hideOtherPlayers()
                    && now.nameTagDistance() == 0 && now.maxNameTags() == 0 && now.maxDamageNumbers() == 0
                    && now.maxItems() == 0)) {
                hidden = Set.of();
                return;
            }
            List<RenderPlan.Seen> seen = new ArrayList<>();
            for (Entity entity : level.entitiesForRendering()) {
                RenderPlan.Seen s = describe(entity, player);
                if (s != null) {
                    seen.add(s);
                }
            }
            hidden = Set.copyOf(RenderPlan.hidden(seen, now));
            planned++;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private static RenderPlan.Seen describe(Entity entity, LocalPlayer player) {
        if (entity == player) {
            return null;
        }
        double distance = Math.sqrt(entity.distanceToSqr(player));
        if (entity instanceof ArmorStand stand) {
            Component name = stand.getCustomName();
            boolean wears = false;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (!stand.getItemBySlot(slot).isEmpty()) {
                    wears = true;
                    break;
                }
            }
            return new RenderPlan.Seen(stand.getId(), RenderPlan.Kind.ARMOR_STAND, stand.isInvisible(),
                    name == null ? "" : name.getString(), name != null && stand.isCustomNameVisible(), wears, false,
                    distance);
        }
        if (entity instanceof ItemEntity item) {
            return new RenderPlan.Seen(item.getId(), RenderPlan.Kind.ITEM, false, "", false, false, false, distance);
        }
        if (entity instanceof Player other) {
            // Hypixel's NPCs are players with version-2 UUIDs; real players have version 4.
            boolean real = other.getUUID().version() == 4;
            return new RenderPlan.Seen(other.getId(), RenderPlan.Kind.PLAYER, other.isInvisible(), "", false, false,
                    real, distance);
        }
        return null;
    }

    /** False when the entity should not be drawn this frame. */
    public static boolean mayRender(Entity entity) {
        // Read the live selection each frame, even between five-tick render plans.
        if (!failed && registry != null && entity instanceof ArmorStand && registry.current().hideBiteMarker()) {
            int marker = FishingWatch.markerId();
            if (marker != -1 && entity.getId() == marker) {
                return false;
            }
        }
        Set<Integer> now = hidden;
        return now.isEmpty() || !now.contains(entity.getId());
    }

    /** False when the particle should not be created. */
    public static boolean mayCreate(ParticleOptions options) {
        Limits now = limits;
        if (failed || (now.hiddenParticles().isEmpty() && now.particlePercent() >= 100)) {
            return true;
        }
        try {
            String type = String.valueOf(BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType()));
            return RenderPlan.drawParticle(type, now, ThreadLocalRandom.current().nextDouble());
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    private static void fail(Throwable e) {
        failed = true;
        hidden = Set.of();
        limits = Limits.NONE;
        LOG.error("Skyblock Ultimate render limits failed; drawing everything from now on", e);
    }

    /** Plans made so far, for the self-test. */
    public static long planned() {
        return planned;
    }
}
