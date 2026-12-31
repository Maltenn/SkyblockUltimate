package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;

/** The floors in the order they open, the Catacombs level each needs, and what the levels cost. */
final class FloorLadder {
    static final List<String> FLOORS = List.of("E", "F1", "F2", "F3", "F4", "F5", "F6", "F7",
            "M1", "M2", "M3", "M4", "M5", "M6", "M7");
    /**
     * Catacombs level each floor asks for. F1 to M3: the floors' pages of the Fandom wiki. M4 to M7: four single facts, read on
     * the Minecraft Wiki on 2026-12-25; no open data has them.
     */
    private static final int[] LEVELS = {0, 1, 3, 5, 9, 14, 19, 24, 24, 26, 28, 30, 32, 34, 36};
    /** XP from each level to the next, 1 to 50. Hypixel's numbers, as constants/leveling.json of NotEnoughUpdates-REPO (MIT) gives them. */
    private static final int[] XP = {50, 75, 110, 160, 230, 330, 470, 670, 950, 1_340, 1_890, 2_665, 3_760, 5_260,
            7_380, 10_300, 14_400, 20_000, 27_600, 38_000, 52_500, 71_500, 97_000, 132_000, 180_000, 243_000, 328_000,
            445_000, 600_000, 800_000, 1_065_000, 1_410_000, 1_900_000, 2_500_000, 3_300_000, 4_300_000, 5_600_000,
            7_200_000, 9_200_000, 12_000_000, 15_000_000, 19_000_000, 24_000_000, 30_000_000, 38_000_000, 48_000_000,
            60_000_000, 75_000_000, 93_000_000, 116_250_000};

    private FloorLadder() {}

    /** Place of a floor such as {@code M3}, or -1. */
    static int index(String floor) {
        return floor == null ? -1 : FLOORS.indexOf(floor);
    }

    static int level(int index) {
        return LEVELS[index];
    }

    /** All XP needed to reach a level. */
    static double total(int level) {
        double sum = 0;
        for (int i = 0; i < Math.min(level, XP.length); i++) sum += XP[i];
        return sum;
    }

    static double at(int level, double percent) {
        return total(level) + (level < XP.length ? XP[level] * percent / 100 : 0);
    }

    static int levelAt(double xp) {
        int level = 0;
        while (level < XP.length && xp >= XP[level]) xp -= XP[level++];
        return level;
    }

    /** The first floor whose level is above this one, or -1 when every floor is open by level. */
    static int locked(int level) {
        for (int i = 0; i < LEVELS.length; i++) if (LEVELS[i] > level) return i;
        return -1;
    }
}
