package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;

// docs/game/guides/dragons-and-the-end.md, Loot Quality. SkyHanni's 200/175/150 is the Protector table.
record DragonWeight(long base, long eyes, long share, boolean minimum) {
    static long base(long place, double damage) {
        if (damage < 1 || place == 0) return 10;
        if (place == 1) return 300;
        if (place == 2) return 250;
        if (place == 3) return 200;
        if (place == 4) return 125;
        if (place == 5) return 110;
        if (place <= 8) return 100;
        if (place <= 10) return 90;
        return place <= 12 ? 80 : 70;
    }

    /** The fewest own eyes that are enough for a gate at this place, however far behind the first place. */
    static long eyesFor(int gate, long place) {
        long sure = base(place, 1) + (place == 1 ? 100 : 0);
        return Math.max(0, Math.ceilDiv(gate - sure, 100L));
    }

    static DragonWeight of(long place, long eyes, double damage, double top) {
        if (place == 1 && top == 0) top = damage;
        return new DragonWeight(base(place, damage), eyes * 100,
                place > 0 && top > 0 ? Math.round(100 * damage / top) : 0,
                place == 0 || (damage > 0 && top == 0));
    }

    long total() { return base + eyes + share; }

    record Gate(String id, String name, int cost, DragonKind only) {
        boolean armor() {
            return switch (id) {
                case "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS" -> true;
                default -> false;
            };
        }

        boolean allows(DragonKind kind) {
            if (only != null) return only == kind;
            return !id.equals("ASPECT_OF_THE_DRAGON") || kind != DragonKind.SUPERIOR;
        }
    }

    static final List<Gate> GATES = List.of(
            new Gate("DRAGON_NEST_TRAVEL_SCROLL", "Nest scroll", 250, DragonKind.UNSTABLE),
            new Gate("BOOTS", "Boots", 290, null),
            new Gate("HELMET", "Helmet", 295, null),
            new Gate("DRAGON_SCALE", "Scale", 296, DragonKind.YOUNG),
            new Gate("LEGGINGS", "Leggings", 360, null),
            new Gate("CHESTPLATE", "Chestplate", 410, null),
            new Gate("DRAGON_CLAW", "Claw", 446, null),
            new Gate("ASPECT_OF_THE_DRAGON", "Aspect", 447, null),
            new Gate("DRAGON_HORN", "Horn", 448, DragonKind.SUPERIOR),
            new Gate("ENDER_DRAGON;3", "Epic pet", 449, null),
            new Gate("ENCHANTMENT_POWER_7", "Power VII", 450, DragonKind.SUPERIOR),
            new Gate("ENDER_DRAGON;4", "Legendary pet", 500, null));

    List<Gate> qualified(DragonKind kind) {
        return GATES.stream().filter(g -> g.allows(kind) && total() >= g.cost).toList();
    }

    record Left(long fragments, long enchanted, long pearls) {}

    Left leftover(long highest) {
        long rest = Math.max(0, total() - highest);
        return new Left(rest / 22, rest % 22 / 15, rest % 22 % 15 / 5);
    }
}
