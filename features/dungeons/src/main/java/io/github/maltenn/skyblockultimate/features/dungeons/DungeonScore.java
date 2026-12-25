package io.github.maltenn.skyblockultimate.features.dungeons;

/**
 * What the run would score if the Blood room and the boss were done now: skill + exploration + speed + bonus.
 * Unfinished puzzles count like failed ones, as they do when the run ends.
 *
 * <p>Skill grows with the rooms done, and an unsolved puzzle costs 10 points, as Skyblocker (DungeonScore.java) and
 * Odin (DungeonUtils.kt) both have it. The wiki's 14 points for a puzzle already contain the room that stays open
 * (about 2 skill and 2 exploration), so with the wiki's number that room was counted twice. The Entrance has no
 * boss after the Watcher and gives 70 % (Skyblocker). Speed follows the wiki (docs/game/dungeons.md).
 */
record DungeonScore(int skill, int exploration, int speed, int bonus) {

    /** The least total for S+. */
    static final int S_PLUS = 300;

    /**
     * What the run looks like now. Percentages are 0 to 100. {@code pendingRooms} are the Blood and boss rooms
     * that are not in {@code completedRooms} yet.
     */
    record Run(String floor, long seconds, double clearedPercent, int completedRooms, int pendingRooms,
            double secretsPercent,
            int secretsFound, int crypts, int deaths, int failedPuzzles, int openPuzzles, int specialBonus) {
    }

    int total() {
        return skill + exploration + speed + bonus;
    }

    static DungeonScore of(Run run) {
        double done = roomShare(run);
        int skill = skill(done, run.failedPuzzles() + run.openPuzzles(), run.deaths());
        double required = secretRequirement(run.floor());
        int rooms = points(60, done);
        int secrets = points(40, Math.min(1, run.secretsPercent() / 100 / required));
        int speed = speed(run.floor(), run.seconds());
        int bonus = bonus(run);
        if (run.floor().equals("E")) {
            return new DungeonScore(entrance(skill), entrance(rooms + secrets), entrance(speed), entrance(bonus));
        }
        return new DungeonScore(skill, rooms + secrets, speed, bonus);
    }

    /** The share of rooms done, with the pending ones. The total is only known from the rounded percentage. */
    private static double roomShare(Run run) {
        long total = rooms(run);
        double share = total <= 0 ? run.clearedPercent() / 100 : (double) (run.completedRooms() + run.pendingRooms()) / total;
        return Math.min(1, share);
    }

    /** All rooms of the floor, 0 while not known. */
    private static long rooms(Run run) {
        return run.clearedPercent() <= 0 ? 0 : Math.round(run.completedRooms() / (run.clearedPercent() / 100));
    }

    /** The score without secrets once every room and open puzzle is done. The room of a failed puzzle stays open. */
    private static int rest(Run run) {
        long total = rooms(run);
        double share = total <= 0 ? 1 : Math.max(0, 1 - (double) run.failedPuzzles() / total);
        return skill(share, run.failedPuzzles(), run.deaths()) + points(60, share) + speed(run.floor(), run.seconds())
                + bonus(run);
    }

    /** Whether the open rooms and puzzles alone bring the run to {@code target}, with the secrets found until now. */
    static boolean roomsReach(Run run, int target) {
        return !run.floor().equals("E")
                && rest(run) + points(40, Math.min(1, run.secretsPercent() / 100 / secretRequirement(run.floor()))) >= target;
    }

    private static int skill(double rooms, int unsolved, int deaths) {
        return 20 + clamp(points(80, rooms) - 10 * unsolved - 2 * deaths, 0, 80);
    }

    private static int bonus(Run run) {
        return Math.min(run.crypts(), 5) + run.specialBonus();
    }

    /** Whole points only; the tiny extra keeps a full share full. */
    private static int points(int most, double share) {
        return (int) Math.floor(most * share + 1e-9);
    }

    private static int entrance(int points) {
        return Math.round(points * 0.7f);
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
            case "E" -> 720; // full speed for 20 minutes (Skyblocker)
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
     * Secrets still needed for {@code target} points once every room and open puzzle is done, so a crypt or the Mimic saves secrets.
     * When that is out of reach, the secrets left for full secret points. -1 while the total is not known yet.
     */
    static int secretsNeeded(Run run, int target) {
        if (run.secretsPercent() <= 0 || run.secretsFound() <= 0) {
            return -1;
        }
        double total = run.secretsFound() / (run.secretsPercent() / 100);
        double full = Math.round(total) * secretRequirement(run.floor());
        int points = target - rest(run);
        double wanted = run.floor().equals("E") || points > 40 ? full : full * Math.max(0, points) / 40;
        return Math.max(0, (int) Math.ceil(wanted - 1e-9) - run.secretsFound());
    }

    static int secretsNeeded(Run run) {
        return secretsNeeded(run, S_PLUS);
    }

    static String rank(int score) {
        if (score >= S_PLUS) {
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
