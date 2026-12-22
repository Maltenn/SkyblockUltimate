package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Set;

record RoomMark(String room, String kind, int x, int y, int z, String label, int hits, String source) {
    private static final Set<String> KINDS = Set.of("mark", "chest", "essence", "lever", "item", "bat");

    private static final Set<String> SOURCES = Set.of("own", "learned", "imported");

    static boolean inBounds(int x, int y, int z) {
        return x >= -140 && x <= 140 && z >= -140 && z <= 140 && y >= -140 && y <= 10;
    }

    RoomMark {
        if (room.isBlank() || !KINDS.contains(kind) || !inBounds(x, y, z) || hits < 0 || !SOURCES.contains(source)
                || kind.equals("mark") == source.equals("learned") || (source.equals("learned") && hits == 0))
            throw new IllegalArgumentException("Invalid room mark");
        var clean = new StringBuilder();
        label.replace("Â§", "").codePoints()
                .filter(c -> c != ';' && c != '|' && c != '§' && !Character.isISOControl(c))
                .limit(24).forEach(clean::appendCodePoint);
        label = clean.toString().strip();
    }

    static Vec3 block(Vec3 p) {
        return new Vec3(Math.floor(p.x()), Math.floor(p.y()), Math.floor(p.z()));
    }

    Vec3 position() { return new Vec3(x, y, z); }
    boolean learned() { return source.equals("learned"); }
    boolean approximate() { return kind.equals("item") || kind.equals("bat"); }
    boolean known() { return learned() && (!approximate() || hits >= 2); }

    // Stable across hit updates and reloads.
    record Spot(String room, String kind, int x, int y, int z) {}
    Spot spot() { return new Spot(room, kind, x, y, z); }
}
