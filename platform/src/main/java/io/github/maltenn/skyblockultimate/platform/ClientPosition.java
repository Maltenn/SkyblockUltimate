package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

final class ClientPosition implements PlayerPosition {
    private boolean failed;

    @Override
    public boolean available() {
        return !failed;
    }

    @Override
    public Optional<Vec3> feet() {
        if (failed) return Optional.empty();
        try {
            var player = Minecraft.getInstance().player;
            if (player == null) return Optional.empty();
            var p = player.position();
            return Optional.of(new Vec3(p.x(), p.y(), p.z()));
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Player position disabled", e);
            return Optional.empty();
        }
    }
}
