package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.slf4j.LoggerFactory;

final class ClientPosition implements PlayerPosition {
    private static final Identifier SPRINT = Identifier.withDefaultNamespace("sprinting");
    private boolean failed;

    @Override
    public Optional<Look> look() {
        if (failed) return Optional.empty();
        try {
            var player = Minecraft.getInstance().player;
            return player == null ? Optional.empty() : Optional.of(new Look(player.getYRot(), player.getXRot()));
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Player look disabled", e);
            return Optional.empty();
        }
    }

    @Override
    public OptionalDouble walkSpeed() {
        if (failed) return OptionalDouble.empty();
        try {
            var player = Minecraft.getInstance().player;
            if (player == null) return OptionalDouble.empty();
            var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed == null) return OptionalDouble.empty();
            var sprint = speed.getModifier(SPRINT);
            // Vanilla sprint multiplies the total, so undo it without changing the attribute.
            double walk = speed.getValue() / (sprint == null ? 1 : 1 + sprint.amount());
            return OptionalDouble.of(Math.round(walk * 1000));
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Player speed disabled", e);
            return OptionalDouble.empty();
        }
    }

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
