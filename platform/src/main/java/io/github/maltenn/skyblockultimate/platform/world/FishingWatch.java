package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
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
    private static final double BITE_RANGE_SQR = 4;

    private final ValuePublisher<Long> bobber;
    private final ValuePublisher<String> liquid;
    private final ValuePublisher<Boolean> bite;
    private final BooleanSupplier onSkyblock;
    private FishingHook hook;
    private long settledAtMillis = -1;
    private long lastTenths = -1;
    private boolean lastBite;
    private boolean failed;

    public FishingWatch(Values values, BooleanSupplier onSkyblock) {
        this.bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        this.liquid = values.publish(SkyblockValues.BOBBER_LIQUID);
        this.bite = values.publish(SkyblockValues.BITE);
        this.onSkyblock = onSkyblock;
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
            boolean biting = settledAtMillis >= 0 && biteMarker(client, current);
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

    private static boolean biteMarker(Minecraft client, FishingHook hook) {
        if (client.level == null) {
            return false;
        }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof ArmorStand stand && stand.distanceToSqr(hook) <= BITE_RANGE_SQR) {
                Component name = stand.getCustomName();
                if (name != null && name.getString().contains("!!!")) {
                    return true;
                }
            }
        }
        return false;
    }

    private void reset() {
        if (hook != null || lastTenths >= 0 || lastBite) {
            bobber.clear();
            liquid.clear();
            bite.clear();
        }
        hook = null;
        settledAtMillis = -1;
        lastTenths = -1;
        lastBite = false;
    }
}
