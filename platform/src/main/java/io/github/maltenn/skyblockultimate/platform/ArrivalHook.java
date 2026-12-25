package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.PlayerPosition.Arrival;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.slf4j.LoggerFactory;

public final class ArrivalHook {
    private static final FirstArrival FIRST = new FirstArrival();
    private static boolean applied;
    private static boolean failed;

    private ArrivalHook() {}

    public static void capture(ClientboundPlayerPositionPacket packet) {
        if (failed) return;
        try {
            var client = Minecraft.getInstance();
            var change = packet.change();
            var p = change.position();
            FIRST.observe(client.getConnection(), client.level, packet.relatives().isEmpty(),
                    p.x(), p.y(), p.z(), change.yRot(), change.xRot());
            applied = true;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            disable(error);
        }
    }

    static Optional<Arrival> read() {
        if (!applied || failed) return Optional.empty();
        try {
            var client = Minecraft.getInstance();
            return FIRST.read(client.getConnection(), client.level);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            disable(error);
            return Optional.empty();
        }
    }

    private static void disable(Throwable error) {
        failed = true;
        LoggerFactory.getLogger("skyblockultimate").warn("Arrival capture disabled", error);
    }
}
