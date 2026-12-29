package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Set;

/**
 * @param phase in a boss room the phase it shows in, empty for the whole fight
 * @param cls in a boss room the id of the class it is for, empty for everyone
 */
record RoomMark(String room, String kind, int x, int y, int z, String label, int hits, String source,
                RoomMarkLook look, String pack, String phase, String cls) {
    static final String WARP = "etherwarp";
    static final String MINE = "Mine", IMPORTED = "Imported";
    static final List<String> KINDS = List.of("mark", WARP, "chest", "essence", "lever", "item", "bat");
    /** A Redstone Key and the block it belongs on: built in only, nobody places or learns these. */
    static final String KEY = "key", KEYHOLE = "keyhole";

    /**
     * From a pack of another mod. While it is waiting, its height is the world's: the height of the roof, from which ours
     * count, is known once the player stands in the room.
     */
    static final String FOREIGN = "pack", WAITING = "waiting";

    private static final Set<String> SOURCES = Set.of("own", "learned", "imported", FOREIGN, WAITING);

    /** Boss rooms use world coordinates. */
    private static boolean inBoss(int x, int y, int z) {
        return Math.abs(x) <= 512 && Math.abs(z) <= 512 && y >= -64 && y <= 320;
    }

    static boolean inBounds(int x, int y, int z) {
        return x >= -140 && x <= 140 && z >= -140 && z <= 140 && y >= -140 && y <= 10;
    }

    private static boolean fits(String source, boolean boss, int x, int y, int z) {
        if (boss) return inBoss(x, y, z);
        return source.equals(WAITING) ? inBounds(x, 0, z) && y >= -64 && y <= 320 : inBounds(x, y, z);
    }

    RoomMark {
        boolean learned = source.equals("learned"), boss = BossRoom.is(room);
        if (boss ? learned || foreign(source) : !phase.isEmpty() || !cls.isEmpty()) throw new IllegalArgumentException("Invalid room mark");
        if (!phase.isEmpty() && !BossRoom.phases(room).contains(phase)) throw new IllegalArgumentException("No such phase here");
        if (!cls.isEmpty() && DungeonClass.of(cls).filter(c -> c.id.equals(cls)).isEmpty()) throw new IllegalArgumentException("No such class");
        if (room.isBlank() || !KINDS.contains(kind) && !(learned && extra(kind)) || !fits(source, boss, x, y, z) || hits < 0 || !SOURCES.contains(source)
                || learned && (kind.equals("mark") || kind.equals(WARP) || hits == 0 || !pack.isEmpty() || !look.equals(RoomMarkLook.PLAIN)))
            throw new IllegalArgumentException("Invalid room mark");
        label = clean(label, 24);
        if (!learned) pack = packName(pack);
    }

    RoomMark(String room, String kind, int x, int y, int z, String label, int hits, String source, RoomMarkLook look, String pack) {
        this(room, kind, x, y, z, label, hits, source, look, pack, "", "");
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

    static String clean(String text, int limit) {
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
    private static boolean foreign(String source) { return source.equals(FOREIGN) || source.equals(WAITING); }
    boolean foreign() { return foreign(source); }
    boolean waiting() { return source.equals(WAITING); }
    /** Whether it came from somebody else. */
    boolean imported() { return source.equals("imported") || foreign(); }
    boolean learned() { return source.equals("learned"); }
    boolean approximate() { return kind.equals("item") || kind.equals("bat"); }
    boolean known() { return learned() && (!approximate() || hits >= 2); }
    boolean secret() { return !kind.equals("mark") && !kind.equals(WARP) && !extra(kind); }
    /** In the game's own count. A lever only opens the way, a placed key is a secret. */
    boolean counts() { return secret() && !kind.equals("lever") || kind.equals(KEYHOLE); }
    static boolean extra(String kind) { return kind.equals(KEY) || kind.equals(KEYHOLE); }
    boolean warp() { return kind.equals(WARP); }
    /** Written in the short form that older versions read too. */
    boolean plain() { return learned() || look.equals(RoomMarkLook.PLAIN) && pack.equals(plainPack(source)) && kind.equals("mark") && !limited(); }

    /** Only for a phase or a class. */
    boolean limited() { return !phase.isEmpty() || !cls.isEmpty(); }

    /** Whether it shows now. While the class is not known yet, every class's marks do. */
    boolean fits(BossRoom.Place place, String mine) {
        return place != null && room.equals(place.room()) && (phase.isEmpty() || phase.equals(place.phase()))
                && (cls.isEmpty() || mine.isEmpty() || cls.equals(mine));
    }

    /** "Storm · Healer", empty for one that is always there. */
    String when() {
        String who = DungeonClass.of(cls).map(c -> c.display).orElse("");
        return phase.isEmpty() || who.isEmpty() ? (phase.isEmpty() ? who : phaseName(phase)) : phaseName(phase) + " · " + who;
    }

    static String phaseName(String phase) { return Character.toUpperCase(phase.charAt(0)) + phase.substring(1); }

    RoomMark during(String nextPhase) { return new RoomMark(room, kind, x, y, z, label, hits, source, look, pack, nextPhase, cls); }
    RoomMark by(String nextClass) { return new RoomMark(room, kind, x, y, z, label, hits, source, look, pack, phase, nextClass); }
    RoomMark labelled(String text) { return new RoomMark(room, kind, x, y, z, text, hits, source, look, pack, phase, cls); }
    RoomMark looking(RoomMarkLook next) { return new RoomMark(room, kind, x, y, z, label, hits, source, next, pack, phase, cls); }
    RoomMark as(String nextKind) { return new RoomMark(room, nextKind, x, y, z, label, hits, source, look, pack, phase, cls); }
    RoomMark in(String nextPack) { return new RoomMark(room, kind, x, y, z, label, hits, source, look, nextPack, phase, cls); }

    // Stable across hit updates and reloads.
    record Spot(String room, String kind, int x, int y, int z) {}
    Spot spot() { return new Spot(room, kind, x, y, z); }
}
