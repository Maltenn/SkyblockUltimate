package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.domain.world.BiteMarker;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.FishingHook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Your own fishing bobber, read each tick: how long it has been in water or lava
 * ({@code fishing.bobber_tenths}) and whether Hypixel's {@code !!!} bite marker floats over it
 * ({@code fishing.bite}). Reading only; nothing is sent. A failure is logged once and the values
 * are cleared.
 */
public final class FishingWatch {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static volatile int markerId = -1;

    private final PatternCatalog patterns;
    private final ValuePublisher<Long> countdown;
    private final ValuePublisher<Long> bobber;
    private final ValuePublisher<String> liquid;
    private final ValuePublisher<Boolean> bite;
    private final BooleanSupplier onSkyblock;
    private FishingHook hook;
    private long settledAtMillis = -1;
    private long lastTenths = -1;
    private boolean lastBite;
    private boolean failed;

    public FishingWatch(Values values, PatternCatalog patterns, BooleanSupplier onSkyblock) {
        this.patterns = patterns;
        this.countdown = values.publish(SkyblockValues.BITE_COUNTDOWN_TENTHS);
        this.bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        this.liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        this.bite = values.publish(SkyblockValues.BITE);
        this.onSkyblock = onSkyblock;
    }

    /** Read live between ticks, including the cast before the hook settles. */
    public static double focusDistance(double x, double y, double z) {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return 0;
        }
        FishingHook current = player.fishing;
        Entity center = current == null || current.isRemoved() ? player : current;
        return Math.sqrt(center.distanceToSqr(x, y, z));
    }

    public void tick(Minecraft client) {
        if (failed) {
            return;
        }
        try {
            FishingHook current = client.player == null || !onSkyblock.getAsBoolean() ? null : client.player.fishing;
            if (current == null || current.isRemoved()) {
                reset();
                return;
            }
            if (current != hook) {
                reset();
                hook = current;
                settledAtMillis = -1;
            }
            if (settledAtMillis < 0 && (current.isInWater() || current.isInLava())) {
                settledAtMillis = System.currentTimeMillis();
                liquid.set(current.isInLava() ? "lava" : "water");
            }
            long tenths = settledAtMillis < 0 ? 0 : (System.currentTimeMillis() - settledAtMillis) / 100;
            if (tenths != lastTenths) {
                lastTenths = tenths;
                bobber.set(tenths);
            }
            long remaining = settledAtMillis < 0 ? -1 : readMarker(client, current);
            if (remaining > 0) {
                countdown.set(remaining);
            } else {
                countdown.clear();
            }
            boolean biting = remaining == 0;
            if (biting != lastBite) {
                lastBite = biting;
                bite.set(biting);
            }
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            reset();
            LOG.error("Skyblock Ultimate could not read the fishing bobber; bobber timer is off", e);
        }
    }

    public static int markerId() {
        return markerId;
    }

    private long readMarker(Minecraft client, FishingHook current) {
        if (client.level == null) {
            markerId = -1;
            return -1;
        }
        List<Vec3> others = new ArrayList<>();
        List<BiteMarker.Candidate> stands = new ArrayList<>();
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof FishingHook other && other != current) {
                others.add(new Vec3(other.getX(), other.getY(), other.getZ()));
            } else if (entity instanceof ArmorStand stand && stand.distanceToSqr(current) <= 12) {
                // Cheap outer bound before flattening names. The domain checks the exact cylinder.
                Component name = stand.getCustomName();
                if (name != null) {
                    stands.add(new BiteMarker.Candidate(stand.getId(), stand.getX(), stand.getY(), stand.getZ(),
                            name.getString()));
                }
            }
        }
        Vec3 own = new Vec3(current.getX(), current.getY(), current.getZ());
        var marker = BiteMarker.pick(own, others, stands, patterns.compiled(BiteMarker.MARKER));
        if (marker.isEmpty()) {
            markerId = -1;
            return -1;
        }
        markerId = marker.get().id();
        return marker.get().tenths();
    }

    private void reset() {
        if (hook != null || lastTenths >= 0 || lastBite) {
            markerId = -1;
            bobber.clear();
            liquid.clear();
            bite.clear();
            countdown.clear();
        }
        hook = null;
        settledAtMillis = -1;
        lastTenths = -1;
        lastBite = false;
    }
}
