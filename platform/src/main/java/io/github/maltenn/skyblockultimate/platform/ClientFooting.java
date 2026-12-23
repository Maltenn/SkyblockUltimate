package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.world.Footing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import org.slf4j.LoggerFactory;

/** Tells the player's own steps from everything that moves them. Reads only; without it nothing is learned. */
final class ClientFooting implements Footing {
    private static final double STRIDE = 0.4;
    /** Knee, chest and eyes: a wall closes all three, a ledge to hop over or a low ceiling does not. */
    private static final double[] HEIGHTS = {0.6, 1.0, 1.5};
    private LocalPlayer last;
    private double lastX, lastY, lastZ;
    private boolean failed;

    @Override
    public boolean read(Step into) {
        if (failed) return false;
        try {
            var player = Minecraft.getInstance().player;
            if (player == null) {
                last = null;
                return false;
            }
            // The game notes where each tick began. A teleport between two ticks makes that differ from where the last one ended.
            boolean placed = player != last || player.xo != lastX || player.yo != lastY || player.zo != lastZ;
            last = player;
            lastX = player.getX();
            lastY = player.getY();
            lastZ = player.getZ();
            Kind kind;
            if (player.getAbilities().flying || player.isPassenger() || player.isFallFlying() || player.isSpectator()
                    || player.isAutoSpinAttack()) kind = Kind.CARRIED;
            else if (player.isInWater() || player.onClimbable()) kind = Kind.HELD;
            else kind = player.onGround() ? Kind.GROUND : Kind.AIR;
            // Vanilla legs: 2.16 blocks a tick per point of speed, sprinting included, plus the push of a sprint jump.
            double speed = player.getSpeed() * (player.isSprinting() ? 1 : 1.3);
            into.set(lastX, lastY, lastZ, kind, placed, speed * 2.2 + 0.45);
            return true;
        } catch (RuntimeException | LinkageError e) {
            return fail(e);
        }
    }

    @Override
    public boolean walkable(double x, double y, double z, double toX, double toY, double toZ) {
        if (failed) return false;
        try {
            var client = Minecraft.getInstance();
            if (client.level == null || client.player == null) return false;
            int parts = parts(x, y, z, toX, toY, toZ);
            for (int i = 0; i <= parts; i++) {
                double t = i / (double) parts;
                double px = x + (toX - x) * t, py = y + (toY - y) * t, pz = z + (toZ - z) * t;
                if (!client.level.noBlockCollision(client.player, box(px, py + 0.7, pz, 0.25, 1))
                        || client.level.noBlockCollision(client.player, box(px, py - 1.1, pz, 0.25, 1.7))) return false;
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            return fail(e);
        }
    }

    @Override
    public boolean blocked(double x, double y, double z, double toX, double toY, double toZ) {
        if (failed) return false;
        try {
            var client = Minecraft.getInstance();
            if (client.level == null || client.player == null) return false;
            int parts = parts(x, y, z, toX, toY, toZ);
            for (double height : HEIGHTS) {
                boolean hit = false;
                for (int i = 0; i <= parts && !hit; i++) {
                    double t = i / (double) parts;
                    hit = !client.level.noBlockCollision(client.player, box(x + (toX - x) * t,
                            y + (toY - y) * t + height, z + (toZ - z) * t, 0.05, 0.1));
                }
                if (!hit) return false;
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            return fail(e);
        }
    }

    private static int parts(double x, double y, double z, double toX, double toY, double toZ) {
        double dx = toX - x, dy = toY - y, dz = toZ - z;
        return Math.clamp((int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) / STRIDE), 1, 64);
    }

    private static AABB box(double x, double y, double z, double half, double height) {
        return new AABB(x - half, y, z - half, x + half, y + height, z + half);
    }

    private boolean fail(Throwable e) {
        failed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Walked paths disabled", e);
        return false;
    }
}
