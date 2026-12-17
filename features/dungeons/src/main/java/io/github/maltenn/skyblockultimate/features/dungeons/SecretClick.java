package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.Set;

record SecretClick(String block, Vec3 position) {
    static final Set<String> SECRET_BLOCKS = Set.of("minecraft:chest", "minecraft:trapped_chest",
            "minecraft:player_head", "minecraft:lever");
    static final double REACH = 6.0;
    static final double RADIUS = 0.8;

    static Optional<SecretClick> target(Vec3 eye, Vec3 look, List<BlockSeen> blocks) {
        double length = Math.hypot(look.x(), Math.hypot(look.y(), look.z()));
        if (length == 0) return Optional.empty();
        double x = look.x() / length, y = look.y() / length, z = look.z() / length;
        SecretClick nearest = null;
        double distance = REACH;
        for (BlockSeen seen : blocks) {
            if (seen.holder() != BlockSeen.Holder.PLACED || !SECRET_BLOCKS.contains(seen.block())) continue;
            Vec3 center = seen.position().add(.5, .5, .5);
            double along = (center.x() - eye.x()) * x + (center.y() - eye.y()) * y + (center.z() - eye.z()) * z;
            if (along > 0 && along <= distance && eye.add(x * along, y * along, z * along).distanceTo(center) <= RADIUS) {
                nearest = new SecretClick(seen.block(), seen.position());
                distance = along;
            }
        }
        return Optional.ofNullable(nearest);
    }
}
