package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.*;
import java.util.regex.MatchResult;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRewardPatterns.*;

final class ContestRead {
    private ContestRead() {}

    enum Bracket {
        DIAMOND, PLATINUM, GOLD, SILVER, BRONZE;

        String title() {
            return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
        }
    }

    record Page(int number, int pages) {}
    record Date(int year, Season season, int day) {
        Date {
            if (year < 1 || day < 1 || day > 31) throw new IllegalArgumentException();
        }

        Instant start() {
            return SkyblockCalendar.startOf(year, new SkyblockDate(season, day));
        }

        long index() {
            return SkyblockCalendar.dayIndex(start());
        }
    }

    record Entry(Date date, String crop, OptionalLong score, Optional<Bracket> bracket,
                 Map<Bracket, Long> thresholds, boolean claimable, int slot) {
        Entry claimed() {
            return new Entry(date, crop, score, bracket, thresholds, false, slot);
        }
    }

    private static final TitleMatch CONTESTS = new TitleMatch(TITLE);

    static Optional<Page> page(String title) {
        // Two features ask for every menu's title.
        if (!CONTESTS.test(title)) return Optional.empty();
        var m = TITLE.compiled().matcher(title);
        if (!m.matches()) return Optional.empty();
        if (m.group("page") == null) return Optional.of(new Page(1, 1));
        try {
            int number = Integer.parseInt(m.group("page"));
            int pages = Integer.parseInt(m.group("pages"));
            return number > 0 && number <= pages ? Optional.of(new Page(number, pages)) : Optional.empty();
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }

    static String clean(String words) {
        while (words.contains("  ")) words = words.replace("  ", " ");
        return words;
    }

    static Date date(MatchResult match) {
        return new Date(Integer.parseInt(match.group("year").replace(",", "")),
                Season.byName(clean(match.group("season"))).orElseThrow(IllegalArgumentException::new),
                Integer.parseInt(match.group("day")));
    }

    static long amount(MatchResult match) {
        String raw = match.group("amount");
        return raw == null ? 1 : Long.parseLong(raw.replace(",", ""));
    }

    static Map<Bracket, Integer> percents(MenuItem item) {
        var result = new EnumMap<Bracket, Integer>(Bracket.class);
        for (String line : item.lore()) {
            var m = THRESHOLD.compiled().matcher(line);
            if (m.matches()) result.put(Bracket.valueOf(m.group("bracket")), Integer.parseInt(m.group("percent")));
        }
        return Map.copyOf(result);
    }

    /** Finnegan was mayor, so more players got each medal. */
    static boolean boosted(MenuItem item) {
        return item.lore().stream().anyMatch(line -> BOOSTED.compiled().matcher(line).matches());
    }

    static Optional<Entry> read(MenuItem item) {
        var name = DATE.compiled().matcher(item.name());
        if (!name.matches()) return Optional.empty();
        String crop = null;
        var score = OptionalLong.empty();
        var bracket = Optional.<Bracket>empty();
        var thresholds = new EnumMap<Bracket, Long>(Bracket.class);
        boolean waiting = false;
        try {
            for (var line : item.lore()) {
                var m = CROP.compiled().matcher(line);
                if (m.matches()) crop = clean(m.group("crop"));
                else if (m.usePattern(SCORE.compiled()).matches()) score = OptionalLong.of(amount(m));
                else if (m.usePattern(PLACED.compiled()).matches()) bracket = Optional.of(Bracket.valueOf(m.group("bracket")));
                else if (m.usePattern(THRESHOLD.compiled()).matches()) {
                    thresholds.put(Bracket.valueOf(m.group("bracket")), amount(m));
                } else if (m.usePattern(CLAIM.compiled()).matches()) waiting = true;
            }
            return crop == null ? Optional.empty() : Optional.of(new Entry(date(name), crop, score, bracket,
                    Map.copyOf(thresholds), waiting, item.slot()));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
