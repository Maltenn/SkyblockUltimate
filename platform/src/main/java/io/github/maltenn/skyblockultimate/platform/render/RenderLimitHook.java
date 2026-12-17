package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan;
import io.github.maltenn.skyblockultimate.platform.world.FishingWatch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.entity.projectile.FishingHook;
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
    private static final Map<String, Long> LAST_PLAY = new HashMap<>();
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

    public static boolean soundHookApplied() {
        return Applied.class.isAssignableFrom(net.minecraft.client.sounds.SoundManager.class);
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
            if (!now.fishingFocus().equals(limits.fishingFocus())) {
                LAST_PLAY.clear();
            }
            limits = now;
            ClientLevel level = client.level;
            LocalPlayer player = client.player;
            if (level == null || player == null || (!now.hideDecorativeStands() && !now.hideOtherPlayers()
                    && now.nameTagDistance() == 0 && now.maxNameTags() == 0 && now.maxDamageNumbers() == 0
                    && !now.hideOtherBobbers() && !now.hideChum() && now.maxItems() == 0)) {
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
            hidden = Set.copyOf(RenderPlan.hidden(seen, now, player.getGameProfile().name()));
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
        if (entity instanceof FishingHook hook) {
            boolean own = hook == player.fishing || hook.getPlayerOwner() == player;
            return new RenderPlan.Seen(hook.getId(), RenderPlan.Kind.FISHING_HOOK, false, "", false, false,
                    !own, distance);
        }
        if (entity instanceof ArmorStand stand) {
            Component name = stand.getCustomName();
            boolean wears = false;
            List<String> equipment = List.of();
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                var stack = stand.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    wears = true;
                    if (!limits.hideChum()) {
                        break;
                    }
                    if (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) {
                        if (equipment.isEmpty()) {
                            equipment = new ArrayList<>();
                        }
                        equipment.add(stack.getHoverName().getString());
                    }
                }
            }
            return new RenderPlan.Seen(stand.getId(), RenderPlan.Kind.ARMOR_STAND, stand.isInvisible(),
                    name == null ? "" : name.getString(), name != null && stand.isCustomNameVisible(), wears, false,
                    distance, stand.getX(), stand.getZ(), equipment);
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
        return mayCreate(options, Double.NaN, 0, 0);
    }

    public static boolean mayCreate(ParticleOptions options, double x, double y, double z) {
        Limits now = limits;
        var focus = now.fishingFocus();
        boolean fishing = !Double.isNaN(x) && focus.radius() > 0 && !focus.particles().isEmpty();
        if (failed || (!fishing && now.hiddenParticles().isEmpty() && now.particlePercent() >= 100)) {
            return true;
        }
        try {
            String type = String.valueOf(BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType()));
            if (fishing && focus.particles().contains(type)
                    && !RenderPlan.drawFishingParticle(type, FishingWatch.focusDistance(x, y, z), now)) {
                return false;
            }
            return RenderPlan.drawParticle(type, now, ThreadLocalRandom.current().nextDouble());
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    public static boolean filteringSounds() {
        return !failed && !limits.fishingFocus().sounds().isEmpty();
    }

    public static boolean mayPlay(String id, double x, double y, double z) {
        Limits now = limits;
        var focus = now.fishingFocus();
        if (failed || focus.radius() == 0 || !focus.sounds().contains(id)) {
            return true;
        }
        try {
            Minecraft client = Minecraft.getInstance();
            if (!client.isSameThread() || client.player == null) {
                return true;
            }
            // Cast and retrieve can originate at the player even while the hook is far away.
            boolean near = client.player.distanceToSqr(x, y, z) <= focus.radius() * focus.radius()
                    || FishingWatch.focusDistance(x, y, z) <= focus.radius();
            long time = System.nanoTime() / 1_000_000L;
            if (!RenderPlan.playSound(id, time, LAST_PLAY.getOrDefault(id, Long.MIN_VALUE), near, now)) {
                return false;
            }
            LAST_PLAY.put(id, time);
            return true;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    public static void fail(Throwable e) {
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
