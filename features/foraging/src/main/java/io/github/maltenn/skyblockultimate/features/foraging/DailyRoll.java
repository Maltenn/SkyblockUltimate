package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.Set;

record DailyRoll(String kind, String text, long day, boolean off, boolean locked) {
    static final DailyRoll EMPTY = new DailyRoll("unknown", "", -1, false, false);
    private static final Set<String> BEES = Set.of("refill", "critter_speed", "honeycomb", "second_critter");
    private static final Set<String> STATS = Set.of("sweep", "fig", "mangrove", "helix");

    boolean bee() { return BEES.contains(kind); }

    static long chatDay(Instant now) {
        long today = SkyblockCalendar.dayIndex(now);
        return now.isBefore(SkyblockCalendar.startOfDay(today + 1).minusSeconds(90)) ? today : today + 1;
    }

    String state(Instant now) {
        if (off) return "off";
        if (locked) return "locked";
        if (day == -1 || day > chatDay(now)) return "unknown";
        return day < SkyblockCalendar.dayIndex(now) ? "stale" : "active";
    }

    DailyRoll menu(DailyRoll next) {
        return day > next.day ? this : next;
    }

    boolean helps(String island) {
        return switch (kind) {
            case "sweep" -> foraging(island);
            case "fig", "mangrove" -> island.equals("galatea");
            case "helix" -> island.equals("torrhus_canyon");
            default -> false;
        };
    }

    static boolean foraging(String island) {
        return island.equals("galatea") || island.equals("torrhus_canyon") || island.equals("the_park");
    }

    String save() {
        return day + "|" + kind + "|" + off + "|" + locked + "|" + text;
    }

    static DailyRoll restore(String saved) {
        if (saved == null) return EMPTY;
        String[] fields = saved.split("\\|", 5);
        if (fields.length != 5) return EMPTY;
        try {
            var roll = new DailyRoll(fields[1], fields[4], Long.parseLong(fields[0]),
                    Boolean.parseBoolean(fields[2]), Boolean.parseBoolean(fields[3]));
            if (!saved.equals(roll.save()) || roll.off && roll.locked || roll.day < -1
                    || roll.day > SkyblockCalendar.dayIndex(Instant.MAX)
                    || (roll.day == -1) != roll.text.isBlank()
                    || (!roll.kind.equals("unknown") && (roll.day == -1 || !roll.bee() && !STATS.contains(roll.kind))))
                return EMPTY;
            return roll;
        } catch (NumberFormatException ignored) {
            return EMPTY;
        }
    }
}
