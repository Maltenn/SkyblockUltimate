package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;

final class CakeBook {
    private final Map<String, CakeYears> places = new HashMap<>();
    private CakeYears owned = CakeYears.EMPTY;
    int claimedYear;
    int remindedYear;
    int lastCallYear;
    int bagBonus = -1;

    static int newest(Instant now) {
        var time = SkyblockCalendar.at(now);
        var date = time.date();
        return date.season() == Season.LATE_WINTER && date.day() >= 29 ? time.year() : time.year() - 1;
    }

    CakeYears owned() {
        return owned;
    }

    CakeYears bag() {
        return places.getOrDefault("bag", CakeYears.EMPTY);
    }

    boolean bagSeen() {
        return places.containsKey("bag");
    }

    boolean bagOutOfDate() {
        return bagBonus >= 0 && (!bagSeen() || bagBonus != bag().size());
    }

    CakeYears missing(int newest) {
        var missing = new TreeSet<Integer>();
        for (int i = 1; i <= Math.min(newest, CakeYears.MAX); i++) {
            if (!owned.years().contains(i)) missing.add(i);
        }
        return new CakeYears(missing);
    }

    boolean unchanged(String place, CakeYears years) {
        var old = places.get(place);
        return years.equals(old) || ("chest".equals(place) && old != null && old.years().containsAll(years.years()));
    }

    CakeYears put(String place, CakeYears years) {
        var old = places.get(place);
        if (unchanged(place, years)) return CakeYears.EMPTY;
        var added = old == null ? CakeYears.EMPTY : years.minus(owned);
        if ("chest".equals(place) && old != null) {
            var merged = new TreeSet<>(old.years());
            merged.addAll(years.years());
            years = new CakeYears(merged);
        }
        places.put(place, years);
        rebuild();
        return added;
    }

    private void rebuild() {
        var union = new TreeSet<Integer>();
        places.values().forEach(set -> union.addAll(set.years()));
        owned = new CakeYears(union);
    }

    Map<String, String> encode() {
        var labels = new HashMap<String, String>();
        places.forEach((place, years) -> labels.put("cakes.place." + place, years.encode()));
        labels.put("cakes.meta", claimedYear + "|" + remindedYear + "|" + bagBonus + "|" + bagSeen()
                + "|" + lastCallYear);
        return labels;
    }

    /** Every place there can be with its label, made once: an island change asks for all of them. */
    private static final Map<String, String> PLACES = new LinkedHashMap<>();
    static {
        for (String place : List.of("inventory", "bag", "chest")) PLACES.put(place, "cakes.place." + place);
        for (int i = 1; i <= 99; i++) {
            PLACES.put("ender:" + i, "cakes.place.ender:" + i);
            PLACES.put("backpack:" + i, "cakes.place.backpack:" + i);
        }
    }

    static CakeBook decode(Function<String, Optional<String>> label) {
        var book = new CakeBook();
        var meta = label.apply("cakes.meta").orElse("").split("\\|");
        if (meta.length >= 4) {
            book.claimedYear = number(meta[0], 0);
            book.remindedYear = number(meta[1], 0);
            book.bagBonus = number(meta[2], -1);
            if (Boolean.parseBoolean(meta[3])) book.places.put("bag", CakeYears.EMPTY);
            if (meta.length >= 5) book.lastCallYear = number(meta[4], 0);
        }
        // Tracker has no label enumeration. The two title captures allow 1..99.
        PLACES.forEach((place, key) -> label.apply(key)
                .ifPresent(text -> book.places.put(place, CakeYears.decode(text))));
        book.rebuild();
        return book;
    }

    private static int number(String text, int fallback) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
