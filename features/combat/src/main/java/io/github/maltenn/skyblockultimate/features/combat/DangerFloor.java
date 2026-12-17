package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class DangerFloor {
    // Unverified. A recording must decide the ids and their order before impact.
    private static final List<String> LADDER = List.of(
            "minecraft:green_terracotta", "minecraft:lime_terracotta", "minecraft:yellow_terracotta",
            "minecraft:orange_terracotta", "minecraft:pink_terracotta", "minecraft:red_terracotta");
    static final Set<String> IDS = Set.copyOf(LADDER);
    private static final int SCAN_RADIUS = 12;
    record Tile(Vec3 position, int level, long seenAt) {}

    private final LinkedHashMap<Vec3, Tile> tiles = new LinkedHashMap<>();

    /** True if the cap evicted a second position that may also need redrawing. */
    boolean change(String from, String to, Vec3 pos, long nowMillis) {
        int level = to == null ? 0 : LADDER.indexOf(to) + 1;
        if (level == 0) {
            tiles.remove(pos);
            return false;
        }
        tiles.putLast(pos, new Tile(pos, level, nowMillis));
        if (tiles.size() <= 4096) return false;
        tiles.pollFirstEntry();
        return true;
    }

    void seed(List<BlockSeen> blocks, Vec3 player, long nowMillis) {
        Vec3 center = new Vec3(Math.floor(player.x()), Math.floor(player.y()), Math.floor(player.z()));
        tiles.keySet().removeIf(p -> scanned(p, center));
        for (BlockSeen block : blocks) {
            if (block.holder() == BlockSeen.Holder.PLACED && IDS.contains(block.block())
                    && scanned(block.position(), center)) {
                change("", block.block(), block.position(), nowMillis);
            }
        }
    }

    private static boolean scanned(Vec3 p, Vec3 center) {
        return Math.abs(p.x() - center.x()) <= SCAN_RADIUS && Math.abs(p.y() - center.y()) <= SCAN_RADIUS
                && Math.abs(p.z() - center.z()) <= SCAN_RADIUS;
    }

    int under(Vec3 feet) {
        int highest = 0;
        int y = (int) Math.floor(feet.y());
        for (int x = (int) Math.floor(feet.x() - .3); x <= Math.floor(feet.x() + .3); x++) {
            for (int z = (int) Math.floor(feet.z() - .3); z <= Math.floor(feet.z() + .3); z++) {
                for (int depth = 1; depth <= 5; depth++) {
                    Tile tile = tiles.get(new Vec3(x, y - depth, z));
                    if (tile != null) highest = Math.max(highest, tile.level());
                }
            }
        }
        return highest;
    }

    List<Tile> near(Vec3 feet, double range) {
        return tiles.values().stream()
                .filter(t -> nearby(t.position(), feet, range))
                .sorted(Comparator.comparingDouble(t -> horizontalSquared(t.position(), feet)))
                .limit(64).toList();
    }

    static boolean nearby(Vec3 pos, Vec3 feet, double range) {
        return Math.abs(pos.y() - feet.y()) <= 6 && horizontalSquared(pos, feet) <= range * range;
    }

    private static double horizontalSquared(Vec3 pos, Vec3 feet) {
        double dx = pos.x() - feet.x(), dz = pos.z() - feet.z();
        return dx * dx + dz * dz;
    }

    void prune(Vec3 feet, long nowMillis) {
        tiles.values().removeIf(t -> nowMillis - t.seenAt() > 60_000 || t.position().distanceTo(feet) > 48);
    }

    void clear() {
        tiles.clear();
    }
}
