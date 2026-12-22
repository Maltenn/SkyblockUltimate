package io.github.maltenn.skyblockultimate.features.dungeons;

/** OBSERVED Skyblocker DungeonMapUtils / DungeonManager and Odin RoomData / DungeonDoor. */
final class MapColors {
    static final int GREEN = 30, WHITE = 34, RED = 18, BLACK = 119;
    enum Kind {
        ENTRANCE(GREEN), NORMAL(63), PUZZLE(66), TRAP(62), MINIBOSS(74), FAIRY(82), BLOOD(RED), UNOPENED(85);

        final int pixel;
        Kind(int pixel) { this.pixel = pixel; }
    }
    enum State { UNOPENED, DISCOVERED, WHITE, GREEN, FAILED }
    enum Edge { JOIN, NORMAL, WITHER, BLOOD, FAIRY }

    private static final Kind[] TYPES = new Kind[256];
    static {
        for (var kind : Kind.values()) TYPES[kind.pixel] = kind;
    }

    static Kind kind(int color) { return TYPES[color]; }

    /** Fairy door UNVERIFIED, Odin DungeonDoor only. */
    static Edge door(int color) {
        return switch (color) {
            case BLACK -> Edge.WITHER;
            case RED -> Edge.BLOOD;
            case 82 -> Edge.FAIRY;
            default -> Edge.NORMAL;
        };
    }
}
