package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.net.NetworkWindow;
import java.lang.ref.WeakReference;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;

public final class NetworkCapture {
    // Client thread only. Vanilla creates a ticking day-zero clock even before its first update.
    private static WeakReference<ClientLevel> synced = new WeakReference<>(null);

    public static void clockUpdate(ClientLevel level, ClientboundSetTimePacket packet) {
        if (level == null || synced.refersTo(level)) return;
        try {
            var clock = level.dimensionType().defaultClock();
            if (clock.isPresent() && packet.clockUpdates().containsKey(clock.get())) {
                synced = new WeakReference<>(level);
            }
        } catch (RuntimeException | LinkageError unavailable) {
            // Keep the optional reading absent if the packet format changes.
        }
    }

    private static Long clockTicks(ClientLevel level) {
        if (level == null || !synced.refersTo(level)) return null;
        try {
            return level.getDefaultClockTime();
        } catch (RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    private final NetworkWindow window = new NetworkWindow();
    private final FactQueue queue;
    private long generation;
    private int ticks;

    /** @param heartbeatsWanted whether anything needs single server ticks right now */
    public NetworkCapture(FactQueue queue, BooleanSupplier heartbeatsWanted) {
        this.queue = queue;
        NetworkHooks.heartbeats((count, at) -> {
            if (heartbeatsWanted.getAsBoolean()) queue.offer(new Facts.Heartbeat(count, at));
        });
    }

    public void tick(Minecraft client) {
        var connection = client.getConnection();
        if (connection == null) return;
        if (generation != NetworkHooks.generation()) {
            generation = NetworkHooks.generation();
            window.reset();
            ticks = 0;
        }
        NetworkHooks.drain(window);
        long now = System.nanoTime();
        window.clientTick(now);
        if (++ticks == 20) {
            ticks = 0;
            var self = client.player == null ? null : connection.getPlayerInfo(client.player.getUUID());
            Integer latency = self != null && self.getLatency() > 0 ? self.getLatency() : null;
            queue.offer(window.close(now, latency,
                    NetworkHooks.watches().getFirst().status() != HookWatch.Status.MISSING, clockTicks(client.level)));
        }
    }
}
