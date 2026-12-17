package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.net.NetworkWindow;
import net.minecraft.client.Minecraft;

public final class NetworkCapture {
    private final NetworkWindow window = new NetworkWindow();
    private final FactQueue queue;
    private long generation;
    private int ticks;

    public NetworkCapture(FactQueue queue) {
        this.queue = queue;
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
            queue.offer(window.close(now, latency, NetworkHooks.watches().getFirst().status() != HookWatch.Status.MISSING));
        }
    }
}
