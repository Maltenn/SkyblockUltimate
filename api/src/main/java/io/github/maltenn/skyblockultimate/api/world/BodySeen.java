package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Visible body. The variant is real or npc for minecraft:player, own, npc or empty for
 * minecraft:fishing_bobber (both health fields empty), the dye for shulkers, or the parrot
 * variant (red_blue, blue, green, yellow_blue, gray). Empty otherwise or if unreadable.
 * Unknown bobber owners and other players both have an empty variant.
 * Client health may differ from the name tag. The client can clamp its max-health attribute,
 * so do not rely on that maximum for large bosses.
 */
@Experimental
public record BodySeen(int id, String type, String variant, Vec3 position, Box box,
        OptionalDouble health, OptionalDouble maxHealth) {
    public BodySeen(int id, String type, String variant, Vec3 position, Box box) {
        this(id, type, variant, position, box, OptionalDouble.empty(), OptionalDouble.empty());
    }

    public BodySeen {
        Objects.requireNonNull(type);
        Objects.requireNonNull(variant);
        Objects.requireNonNull(position);
        Objects.requireNonNull(box);
        Objects.requireNonNull(health);
        Objects.requireNonNull(maxHealth);
    }
}
