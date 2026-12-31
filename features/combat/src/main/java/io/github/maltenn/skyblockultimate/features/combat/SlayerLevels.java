package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;
import java.util.Locale;

/**
 * Unverified thresholds, rewards and prices from docs/game/combat-slayers.md.
 * In particular Spider I might need 10 XP. Vampire V pays 150 since the Slayer page of the wiki and
 * Skyblocker SlayerType.java agree on it.
 */
enum SlayerLevels {
    ZOMBIE("Revenant Horror", 5, 15, 200, 1000),
    SPIDER("Tarantula Broodfather", 5, 25, 200, 1000),
    WOLF("Sven Packmaster", 10, 30, 250, 1500),
    ENDERMAN("Voidgloom Seraph", 10, 30, 250, 1500),
    BLAZE("Inferno Demonlord", 10, 30, 250, 1500),
    VAMPIRE("Riftstalker Bloodfiend", 20, 75, 240, 840);

    /** All three at level VII take 4% off every quest. Source: docs/game/guides/slayers.md. */
    static final List<SlayerLevels> CHEAPER = List.of(ZOMBIE, SPIDER, WOLF);
    private static final List<String> ROMAN = List.of("", "I", "II", "III", "IV", "V");
    private static final int[] NORMAL = {0, 5, 25, 100, 500, 1500};
    private static final int[] RIFT = {0, 10, 25, 60, 120, 150};
    private static final int[] COINS = {0, 2000, 7500, 20000, 50000, 100000};
    private static final int[] INFERNO = {0, 10000, 25000, 60000, 150000};
    private static final int[] MOTES = {0, 2000, 4000, 5000, 7000, 10000};

    final String boss;
    final String type = name().toLowerCase(Locale.ROOT);
    final String word = name().substring(0, 1) + type.substring(1);
    private final int[] thresholds;

    SlayerLevels(String boss, int first, int second, int third, int fourth) {
        this.boss = boss;
        thresholds = type.equals("vampire") ? new int[]{0, first, second, third, fourth, 2400}
                : new int[]{0, first, second, third, fourth, 5000, 20000, 100000, 400000, 1000000};
    }

    // Preserve the stored quest keys when the server displays a boss variant.
    static String canonical(String name) {
        return switch (name) {
            case "Atoned Horror" -> ZOMBIE.boss;
            case "Conjoined Brood" -> SPIDER.boss;
            case "Packmaster Soul" -> WOLF.boss;
            case "Bloodfiend" -> VAMPIRE.boss;
            default -> name;
        };
    }

    static SlayerLevels fromBoss(String boss) {
        boss = canonical(boss);
        for (var line : values()) {
            if (line.boss.equals(boss)) return line;
        }
        return null;
    }

    static SlayerLevels fromWord(String word) {
        for (var line : values()) {
            if (line.word.equals(word)) return line;
        }
        return null;
    }

    int maxLevel() {
        return thresholds.length - 1;
    }

    int maxTier() {
        return switch (this) {
            case ENDERMAN, BLAZE -> 4;
            default -> 5;
        };
    }

    /** Whether this Slayer level opens a tier: the fifth asks for level 7, except in the Rift. */
    boolean opens(int tier, int level) {
        return tier < 5 || this == VAMPIRE || level >= 7;
    }

    int levelFor(long xp) {
        int level = 0;
        while (level < maxLevel() && xp >= thresholds[level + 1]) level++;
        return level;
    }

    long cumulative(int level, long toNext) {
        if (level < 0 || level >= maxLevel() || toNext < 0 || toNext > gap(level)) return -1;
        return thresholds[level + 1] - toNext;
    }

    long menuXp(int next, long xp, long goal) {
        if (next < 1 || next > maxLevel()) return -1;
        if (goal != thresholds[next] && goal != gap(next - 1)) return -1;
        return cumulative(next - 1, goal - xp);
    }

    private int gap(int level) {
        return thresholds[level + 1] - thresholds[level];
    }

    double percentInLevel(long xp) {
        int level = levelFor(xp);
        return level == maxLevel() ? 100 : 100.0 * (xp - thresholds[level]) / gap(level);
    }

    static long bossesNeeded(long xpLeft, double xpPerBoss) {
        return (long) Math.ceil(xpLeft / xpPerBoss);
    }

    /** What only this boss drops, as its picture. */
    String icon() {
        return switch (this) {
            case ZOMBIE -> "REVENANT_FLESH";
            case SPIDER -> "TARANTULA_WEB";
            case WOLF -> "WOLF_TOOTH";
            case ENDERMAN -> "NULL_SPHERE";
            case BLAZE -> "DERELICT_ASHE";
            case VAMPIRE -> "COVEN_SEAL";
        };
    }

    /** Its picture in Maddox's menu. */
    String menuIcon() {
        return switch (this) {
            case ZOMBIE -> "minecraft:rotten_flesh";
            case SPIDER -> "minecraft:cobweb";
            case WOLF -> "minecraft:mutton";
            case ENDERMAN -> "minecraft:ender_pearl";
            case BLAZE -> "minecraft:blaze_powder";
            case VAMPIRE -> "minecraft:redstone";
        };
    }

    /** The first word of the boss: Revenant, Sven. */
    String shortName() {
        return boss.substring(0, boss.indexOf(' '));
    }

    String unit() {
        return this == VAMPIRE ? "Motes" : "coins";
    }

    record Tier(SlayerLevels line, int number) {
        Tier {
            if (number < 1 || number > line.maxTier()) throw new IllegalArgumentException("Invalid tier");
        }

        String roman() {
            return ROMAN.get(number);
        }

        int base() {
            return (line == VAMPIRE ? RIFT : NORMAL)[number];
        }

        int cost() {
            return switch (line) {
                case BLAZE -> INFERNO[number];
                case VAMPIRE -> MOTES[number];
                default -> COINS[number];
            };
        }

        String key() {
            return line.type + "|" + number;
        }

        static Tier parse(String name) {
            int space = name.lastIndexOf(' ');
            if (space < 0) return null;
            int tier = ROMAN.indexOf(name.substring(space + 1));
            if (tier <= 0) return null;
            var line = fromBoss(name.substring(0, space));
            return line != null && tier <= line.maxTier() ? new Tier(line, tier) : null;
        }
    }
}
