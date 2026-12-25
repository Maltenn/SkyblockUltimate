package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The community score formula (Dungeon Score on hypixelskyblock.minecraft.wiki, 2026-11-14, parts marked "confirmation
 * needed" there; Skyblocker's DungeonScore.java has other speed steps; docs/dungeons.md): skill + exploration + speed +
 * bonus, assuming the boss dies. Unfinished puzzles count like failed ones, as they do when the run ends.
 */
record DungeonScore(int skill, int exploration, int speed, int bonus) {
    /** Paul's perk EZPZ. */
    static final int EZPZ = 10;

    /**
     * What the run looks like now. Percentages are 0 to 100. Pending rooms are the Blood room and the boss room as long
     * as they are still ahead: a run that is won has cleared them.
     */
    record Run(String floor, long seconds, double clearedPercent, int completedRooms, int pendingRooms,
            double secretsPercent, int secretsFound, int crypts, int deaths, int failedPuzzles, int openPuzzles,
            int specialBonus) {

        /** Rooms on this floor, worked out from the two counts; 0 while unknown. */
        int totalRooms() {
            return clearedPercent > 0 ? (int) Math.round(completedRooms * 100 / clearedPercent) : 0;
        }

        /** Share of the rooms that counts, 0 to 1. */
        double rooms() {
            int total = totalRooms();
            double share = total > 0 ? (double) (completedRooms + pendingRooms) / total : clearedPercent / 100;
            return Math.clamp(share, 0, 1);
        }

        /** The same run with every room cleared, except those whose puzzle failed. */
        private Run cleared() {
            int total = totalRooms();
            if (total == 0) return new Run(floor, seconds, 100, 0, 0, secretsPercent, secretsFound, crypts, deaths,
                    failedPuzzles, 0, specialBonus);
            int done = Math.max(total - failedPuzzles, (int) Math.round(rooms() * total));
            return new Run(floor, seconds, clearedPercent, completedRooms, done - completedRooms, secretsPercent,
                    secretsFound, crypts, deaths, failedPuzzles, 0, specialBonus);
        }
    }

    int total() {
        return skill + exploration + speed + bonus;
    }

    static DungeonScore of(Run run) {
        double rooms = run.rooms();
        int skill = Math.clamp(20 + points(80 * rooms) - 10 * (run.failedPuzzles() + run.openPuzzles())
                - 2 * run.deaths(), 20, 100);
        int exploration = points(60 * rooms) + secretPoints(run);
        int speed = speed(run.floor(), run.seconds());
        int bonus = Math.min(run.crypts(), 5) + run.specialBonus();
        // Source: Skyblocker DungeonScore.java. The wiki does not name the Entrance.
        return run.floor().equals("E") ? new DungeonScore(entrance(skill), entrance(exploration), entrance(speed), entrance(bonus))
                : new DungeonScore(skill, exploration, speed, bonus);
    }

    private static int entrance(int points) {
        return Math.round(points * 0.7f);
    }

    private static int points(double exact) {
        return (int) Math.floor(exact + 1e-9);
    }

    private static int secretPoints(Run run) {
        return points(40 * Math.min(1, run.secretsPercent() / 100 / secretRequirement(run.floor())));
    }

    /** What keeps this run from full points, most points first. Rooms, secrets, deaths, puzzles and time. */
    static List<Loss> losses(Run run) {
        double rooms = run.rooms();
        return Stream.of(new Loss("secrets", 40 - secretPoints(run)),
                new Loss("rooms", 80 - points(80 * rooms) + 60 - points(60 * rooms)),
                new Loss("puzzles", 10 * (run.failedPuzzles() + run.openPuzzles())),
                new Loss("deaths", 2 * run.deaths()),
                new Loss("time", 100 - speed(run.floor(), run.seconds())),
                new Loss("crypts", 5 - Math.min(5, run.crypts())))
                .filter(l -> l.points() > 0).sorted(Comparator.comparingInt(Loss::points).reversed()).toList();
    }

    record Loss(String what, int points) {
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
            case "E" -> 720; // 20 minutes in Skyblocker, not on the wiki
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

    /**
     * Secrets still needed for S+ once the rooms are cleared and the open puzzles solved, with the crypts, deaths and bonus
     * points as they are now. When S+ needs more than that, all that count. -1 while the total is not known yet.
     */
    static int secretsNeeded(Run run) {
        if (run.secretsPercent() <= 0 || run.secretsFound() <= 0) {
            return -1;
        }
        long total = Math.round(run.secretsFound() / (run.secretsPercent() / 100));
        double full = total * secretRequirement(run.floor());
        Run cleared = run.cleared();
        int missing = 300 - (of(cleared).total() - secretPoints(cleared));
        int points = run.floor().equals("E") ? 40 : Math.clamp(missing, 0, 40);
        int needed = (int) Math.ceil(full * points / 40 - 1e-9);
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
}
