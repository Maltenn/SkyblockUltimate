package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.OptionalLong;

/**
 * UNVERIFIED numbers of the Fandom wiki (Class Milestones, revision 486981; docs/game/dungeons.md), not checked live, worked
 * out from the damage of each floor. The page's Mage F2 milestone 3 says 1M, against its own pattern: ours is 2M.
 */
final class MilestoneTargets {
    private static final long[] DAMAGE = {60_000, 100_000, 150_000, 250_000, 350_000, 500_000, 750_000};
    /** What a Healer heals for milestones 1, 2, 3 and 9: a 200th of the floor's damage, times these. */
    private static final int[] HEALER = {1, 4, 16, 120};

    /** Tank and Healer on Master floors: rounded wiki numbers, the even floors halfway between, none of it checked live. */
    static boolean estimated(String floor, DungeonClass cls) {
        return floor != null && floor.startsWith("M") && (cls == DungeonClass.TANK || cls == DungeonClass.HEALER);
    }

    static OptionalLong next(String floor, DungeonClass cls, int step) {
        if (cls == null || floor == null || floor.length() != 2) return OptionalLong.empty();
        int i = floor.charAt(1) - '1';
        boolean master = floor.startsWith("M");
        if (i < 0 || i >= DAMAGE.length || (!master && !floor.startsWith("F"))) return OptionalLong.empty();
        if (cls == DungeonClass.HEALER) {
            // docs/game/guides/master-mode.md, What opens each floor. Only the second and third milestone are listed.
            if (master) return step == 1 || step == 2 ? OptionalLong.of((17_000L + i * 2_000) * (step == 1 ? 1 : 4))
                    : OptionalLong.empty();
            if (step < 0 || step > 2 && step != 8) return OptionalLong.empty();
            return OptionalLong.of(DAMAGE[i] / 200 * HEALER[step == 8 ? 3 : step]);
        }
        long base = master ? 850_000 + i * 100_000 : DAMAGE[i];
        if (cls == DungeonClass.TANK) {
            if (master ? step != 1 && step != 2 : step == 3) return OptionalLong.empty();
            base = base * 3 / 5;
        }
        return switch (step) {
            case 0 -> OptionalLong.of(base);
            case 1 -> OptionalLong.of(base * 5);
            case 2 -> OptionalLong.of(base * 20);
            case 3 -> OptionalLong.of(base * 50);
            case 8 -> OptionalLong.of(base * 300);
            default -> OptionalLong.empty();
        };
    }

    private MilestoneTargets() {}
}
