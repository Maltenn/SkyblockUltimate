package io.github.maltenn.skyblockultimate.features.dungeons;

/**
 * Skill + exploration + speed + bonus, assuming the boss dies. Unfinished puzzles count like failed ones, as they do
 * when the run ends. Most of the skill part is earned room by room, and a puzzle costs 10 beside its uncleared room
 * (Skyblocker DungeonScore.java and Odin DungeonUtils.kt read it so live). The wiki's shorter form, 100 minus 14 per
 * failed puzzle, holds only once every room is cleared (docs/game/dungeons.md).
 */
record DungeonScore(int skill, int exploration, int speed, int bonus) {

    /** Rooms on a map whose size is not known yet (Odin DungeonUtils.kt). */
    private static final int USUAL_ROOMS = 36;

    /** What the run looks like now. Percentages are 0 to 100. {@code pendingRooms}: Blood and boss, which come anyway. */
    record Run(String floor, long seconds, double clearedPercent, int completedRooms, double secretsPercent,
            int secretsFound, int crypts, int deaths, int failedPuzzles, int openPuzzles, int specialBonus,
            int pendingRooms) {
    }

    int total() {
        return skill + exploration + speed + bonus;
    }

    static DungeonScore of(Run run) {
        double cleared = cleared(run);
        int skill = clamp(20 + (int) Math.floor(80 * cleared) - 2 * run.deaths()
                - 10 * (run.failedPuzzles() + run.openPuzzles()), 20, 100);
        double required = secretRequirement(run.floor());
        int rooms = (int) Math.floor(60 * cleared);
        int secrets = (int) Math.floor(40 * Math.min(1, run.secretsPercent() / 100 / required));
        int speed = speed(run.floor(), run.seconds());
        int bonus = Math.min(run.crypts(), 5) + run.specialBonus();
        return new DungeonScore(skill, rooms + secrets, speed, bonus);
    }

    /** Share of the rooms cleared, with those that come anyway. The sidebar's percentage is rounded, so rooms are counted. */
    private static double cleared(Run run) {
        double shown = run.clearedPercent() / 100;
        long rooms = shown > 0 ? Math.round(run.completedRooms() / shown) : 0;
        double share = rooms > 0 ? (double) (run.completedRooms() + run.pendingRooms()) / rooms
                : shown + (double) run.pendingRooms() / USUAL_ROOMS;
        return Math.min(1, share);
    }

    /** Share of the floor's secrets needed for full secret points. */
    static double secretRequirement(String floor) {
        if (floor.startsWith("M")) {
            return 1;
        }
        return switch (floor) {
            case "E", "F1" -> 0.3;
            case "F2" -> 0.4;
            case "F3" -> 0.5;
            case "F4" -> 0.6;
            case "F5" -> 0.7;
            case "F6" -> 0.85;
            default -> 1;
        };
    }

    /** Seconds of free time before the speed score starts to drop. */
    static int allowance(String floor) {
        return switch (floor) {
            case "F4", "F6" -> 240;
            case "F7", "M7" -> 360;
            case "M1", "M2", "M3", "M4", "M5" -> 0;
            default -> 120;
        };
    }

    static int speed(String floor, long seconds) {
        double t = seconds - allowance(floor);
        if (t < 480) {
            return 100;
        }
        if (t < 600) {
            return (int) Math.ceil(140 - t / 12);
        }
        if (t < 840) {
            return (int) Math.ceil(115 - t / 24);
        }
        if (t < 1140) {
            return (int) Math.ceil(108 - t / 30);
        }
        if (t < 3940) {
            return (int) Math.ceil(98.5 - t / 40);
        }
        return 0;
    }

    /** Seconds left before the speed score starts to drop; 0 once it has. */
    static long fullSpeedLeft(String floor, long seconds) {
        return Math.max(0, allowance(floor) + 480 - seconds);
    }

    /** Secrets still needed for full secret points; -1 while the total is not known yet. */
    static int secretsNeeded(Run run) {
        if (run.secretsPercent() <= 0 || run.secretsFound() <= 0) {
            return -1;
        }
        double total = run.secretsFound() / (run.secretsPercent() / 100);
        int needed = (int) Math.ceil(Math.round(total) * secretRequirement(run.floor()) - 1e-9);
        return Math.max(0, needed - run.secretsFound());
    }

    static String rank(int score) {
        if (score >= 300) {
            return "S+";
        }
        if (score >= 270) {
            return "S";
        }
        if (score >= 230) {
            return "A";
        }
        if (score >= 160) {
            return "B";
        }
        if (score >= 100) {
            return "C";
        }
        return "D";
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
