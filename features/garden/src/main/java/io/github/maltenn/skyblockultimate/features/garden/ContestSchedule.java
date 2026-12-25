package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.*;

/** The contests that the player has seen in the calendar, by SkyBlock day. A contest lasts that whole day. */
final class ContestSchedule {
    /** One calendar year holds 124. Two years are room enough and keep the save small. */
    private static final int LIMIT = 248;

    /** @param boosted the crop that Anita's accessory helps with, or empty */
    record Contest(long day, List<String> crops, String boosted) {
        Contest {
            crops = List.copyOf(crops);
        }

        Instant start() { return SkyblockCalendar.startOfDay(day); }

        /** Which of these the player chose, all of them without a choice. */
        List<String> mine(Set<String> chosen) {
            return chosen.isEmpty() ? crops : crops.stream().filter(c -> chosen.contains(ContestWatch.key(c))).toList();
        }
    }

    private final NavigableMap<Long, Contest> days = new TreeMap<>();

    /** The contests on a month page by slot. Empty for any other menu. */
    static Map<Integer, Contest> read(Menu menu) {
        if (!menu.type().equals("calendar_month")) return Map.of();
        var month = MenuItemPatterns.CALENDAR_MONTH.compiled().matcher(menu.title());
        if (!month.matches()) return Map.of();
        var season = SkyblockDate.Season.byName(month.group("month")).orElse(null);
        if (season == null) return Map.of();
        int year = Integer.parseInt(month.group("year"));
        var found = new HashMap<Integer, Contest>();
        var contest = new LineMatcher(ContestCalendarPatterns.CONTEST);
        var crop = new LineMatcher(ContestCalendarPatterns.CROP);
        for (var item : menu.items()) {
            var name = MenuItemPatterns.CALENDAR_DAY.compiled().matcher(item.name());
            if (!name.matches()) continue;
            int day = Integer.parseInt(name.group("day"));
            // The number of the icon is the day too. Never guess when the two differ.
            if (item.count() != 1 && item.count() != day) continue;
            var crops = new ArrayList<String>(3);
            String boosted = "";
            boolean inside = false;
            for (String raw : item.lore()) {
                String line = raw.strip();
                if (contest.matches(line)) {
                    inside = true;
                    continue;
                }
                if (!inside) continue;
                var match = crop.of(line);
                String known = match == null ? "" : ContestPace.crop(match.group("crop"));
                if (known.isEmpty()) break;
                crops.add(known);
                if (match.group("plain") == null) boosted = known;
            }
            if (crops.isEmpty() || crops.size() > 3) continue;
            long index = SkyblockCalendar.dayIndex(SkyblockCalendar.startOf(year, new SkyblockDate(season, day)));
            found.put(item.slot(), new Contest(index, crops, boosted));
        }
        return found;
    }

    boolean put(Contest contest) {
        if (contest.equals(days.put(contest.day, contest))) return false;
        while (days.size() > LIMIT) days.pollLastEntry();
        return true;
    }

    /** Forgets contests that are over. True when there were any. */
    boolean prune(Instant now) {
        var past = days.headMap(SkyblockCalendar.dayIndex(now), false);
        if (past.isEmpty()) return false;
        past.clear();
        return true;
    }

    /** Contests that have not begun yet, the next one first. */
    Collection<Contest> ahead(Instant now) {
        return days.tailMap(SkyblockCalendar.dayIndex(now), false).values();
    }

    /** How many contests the rest of this SkyBlock year still has. */
    static long left(Instant now) {
        long today = SkyblockCalendar.dayIndex(now);
        long end = (Math.floorDiv(today, (long) SkyblockCalendar.DAYS_PER_YEAR) + 1) * SkyblockCalendar.DAYS_PER_YEAR;
        // Days 2, 5, 8 and so on since the first one, see SkyblockEvent.JACOBS_CONTEST.
        return Math.floorDiv(end - 2, 3L) - Math.floorDiv(today - 1, 3L);
    }

    long knownThisYear(Instant now) {
        long today = SkyblockCalendar.dayIndex(now);
        long year = Math.floorDiv(today, (long) SkyblockCalendar.DAYS_PER_YEAR);
        return ahead(now).stream().filter(c -> Math.floorDiv(c.day, (long) SkyblockCalendar.DAYS_PER_YEAR) == year).count();
    }

    /** {@code day:crop.crop.crop:boosted}, crops as their places in ContestPace.CROPS. */
    String encode() {
        var text = new StringJoiner(";");
        for (var c : days.values()) {
            var crops = new StringJoiner(".");
            c.crops.forEach(crop -> crops.add(Integer.toString(ContestPace.CROPS.indexOf(crop))));
            text.add(c.day + ":" + crops + ":" + ContestPace.CROPS.indexOf(c.boosted));
        }
        return text.toString();
    }

    void restore(String text) {
        int number = 0;
        for (String row : text.split(";")) {
            if (++number > LIMIT) return;
            try {
                String[] parts = row.split(":");
                if (parts.length != 3) continue;
                var crops = new ArrayList<String>(3);
                for (String crop : parts[1].split("[.]")) crops.add(ContestPace.CROPS.get(Integer.parseInt(crop)));
                int boosted = Integer.parseInt(parts[2]);
                var contest = new Contest(Long.parseLong(parts[0]), crops, boosted < 0 ? "" : ContestPace.CROPS.get(boosted));
                // What was read since the start is newer.
                if (crops.size() <= 3 && contest.day >= 0) days.putIfAbsent(contest.day, contest);
            } catch (IllegalArgumentException | IndexOutOfBoundsException damaged) {
                // Every contest stands on its own.
            }
        }
    }
}
