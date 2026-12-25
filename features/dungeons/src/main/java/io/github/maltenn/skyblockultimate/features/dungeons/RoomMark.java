package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Set;

record RoomMark(String room, String kind, int x, int y, int z, String label, int hits, String source,
                RoomMarkLook look, String pack) {
    static final String WARP = "etherwarp";
    static final String MINE = "Mine", IMPORTED = "Imported";
    static final List<String> KINDS = List.of("mark", WARP, "chest", "essence", "lever", "item", "bat");
    /** A Redstone Key and the block it belongs on: built in only, nobody places or learns these. */
    static final String KEY = "key", KEYHOLE = "keyhole";

    private static final Set<String> SOURCES = Set.of("own", "learned", "imported");

    static boolean inBounds(int x, int y, int z) {
        return x >= -140 && x <= 140 && z >= -140 && z <= 140 && y >= -140 && y <= 10;
    }

    RoomMark {
        boolean learned = source.equals("learned");
        if (room.isBlank() || !KINDS.contains(kind) && !(learned && extra(kind)) || !inBounds(x, y, z) || hits < 0 || !SOURCES.contains(source)
                || learned && (kind.equals("mark") || kind.equals(WARP) || hits == 0 || !pack.isEmpty() || !look.equals(RoomMarkLook.PLAIN)))
            throw new IllegalArgumentException("Invalid room mark");
        label = clean(label, 24);
        if (!learned) pack = packName(pack);
    }

    /** A plain mark in the pack that fits its source. */
    RoomMark(String room, String kind, int x, int y, int z, String label, int hits, String source) {
        this(room, kind, x, y, z, label, hits, source, RoomMarkLook.PLAIN, plainPack(source));
    }

    static String plainPack(String source) {
        return source.equals("own") ? MINE : source.equals("imported") ? IMPORTED : "";
    }

    static String packName(String name) {
        String clean = clean(name, 16);
        if (clean.isEmpty()) throw new IllegalArgumentException("A pack needs a name");
        return clean;
    }

    private static String clean(String text, int limit) {
        var clean = new StringBuilder();
        text.replace("Â§", "").codePoints()
                .filter(c -> c != ';' && c != '|' && c != '§' && !Character.isISOControl(c))
                .limit(limit).forEach(clean::appendCodePoint);
        return clean.toString().strip();
    }

    static Vec3 block(Vec3 p) {
        return new Vec3(Math.floor(p.x()), Math.floor(p.y()), Math.floor(p.z()));
    }

    static String kindName(String kind) {
        return switch (kind) {
            case "mark" -> "Note";
            case WARP -> "Warp";
            case KEY -> "Redstone Key";
            case KEYHOLE -> "Key goes here";
            default -> Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
        };
    }

    Vec3 position() { return new Vec3(x, y, z); }
    boolean learned() { return source.equals("learned"); }
    boolean approximate() { return kind.equals("item") || kind.equals("bat"); }
    boolean known() { return learned() && (!approximate() || hits >= 2); }
    boolean secret() { return !kind.equals("mark") && !kind.equals(WARP) && !extra(kind); }
    /** In the game's own count. A lever only opens the way, a placed key is a secret. */
    boolean counts() { return secret() && !kind.equals("lever") || kind.equals(KEYHOLE); }
    static boolean extra(String kind) { return kind.equals(KEY) || kind.equals(KEYHOLE); }
    boolean warp() { return kind.equals(WARP); }
    /** Written in the short form that older versions read too. */
    boolean plain() { return learned() || look.equals(RoomMarkLook.PLAIN) && pack.equals(plainPack(source)) && kind.equals("mark"); }

    RoomMark labelled(String text) { return new RoomMark(room, kind, x, y, z, text, hits, source, look, pack); }
    RoomMark looking(RoomMarkLook next) { return new RoomMark(room, kind, x, y, z, label, hits, source, next, pack); }
    RoomMark as(String nextKind) { return new RoomMark(room, nextKind, x, y, z, label, hits, source, look, pack); }
    RoomMark in(String nextPack) { return new RoomMark(room, kind, x, y, z, label, hits, source, look, nextPack); }

    // Stable across hit updates and reloads.
    record Spot(String room, String kind, int x, int y, int z) {}
    Spot spot() { return new Spot(room, kind, x, y, z); }
}
