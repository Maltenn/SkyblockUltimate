package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Since when each piece of gear is known and when it was last held or worn, per profile. Counted in days of playing: a
 * break of a month says nothing about an item. Whatever is unclear starts over, which only keeps an item longer.
 */
final class CleanDays {
    private static final String ITEMS = "items", DAYS = "days";
    /** Until this version: the calendar day of the last use alone. */
    private static final String OLD = "used";
    /** More than every storage page and the wardrobe hold. */
    static final int MOST = 1_500;
    /** Seen nowhere for this many days: sold, given away, or in a chest where nobody can tell it apart. */
    static final int GONE = 3;
    /** In front of an id: equipment that is worn does not say which copy it is. */
    private static final String WORN = "-";
    /** In front of what is only known by what it is called, so that there can be several. */
    private static final String CALLED = "?";
    private static final long HIGHEST = 1_000_000;

    /**
     * @param watched days of playing since it was first seen or last used, whichever is later
     * @param used days of playing since its last use, empty when nobody saw one
     */
    record Age(long watched, Optional<Long> used) {
        static final Age NEW = new Age(0, Optional.empty());
    }

    /** By days of playing, from 1. {@code used} is 0 for never, {@code count} tells when another copy came. */
    private record Entry(long first, long used, long seen, long count) {}

    private final Tracker tracker;
    private final Map<String, Entry> items = new HashMap<>();
    private long played, last = -1, version;

    CleanDays(Tracker tracker) {
        this.tracker = tracker;
        String[] days = tracker.label(DAYS).orElse("").split("=");
        if (days.length == 2 && number(days[0]) > 0 && number(days[1]) >= 0) {
            played = number(days[0]);
            last = number(days[1]);
        }
        for (String part : tracker.label(ITEMS).orElse("").split(";")) {
            int at = part.indexOf('=');
            String[] numbers = part.substring(at + 1).split(",");
            if (at <= 0 || numbers.length != 4) continue;
            var entry = new Entry(number(numbers[0]), number(numbers[1]), number(numbers[2]), number(numbers[3]));
            if (entry.first < 1 || entry.used < 0 || entry.count < 0 || entry.first > entry.seen || entry.used > entry.seen) continue;
            items.put(part.substring(0, at), entry);
        }
        for (var entry : items.values()) played = Math.max(played, entry.seen);
        if (played == 0) return;
        for (String part : tracker.label(OLD).orElse("").split(";")) {
            int at = part.indexOf('=');
            long day = at > 0 ? number(part.substring(at + 1)) : -1;
            // Not longer ago in days of playing than in days.
            if (day >= 0) items.putIfAbsent(part.substring(0, at), new Entry(played, Math.clamp(played - (last - day), 1, played), played, 1));
        }
    }

    private static long number(String text) {
        try {
            long number = Long.parseLong(text);
            return number > HIGHEST ? -1 : number;
        } catch (NumberFormatException broken) {
            return -1;
        }
    }

    /** Changes with what {@link #age} says. */
    long version() { return version; }

    /** What an item is kept under: its own id through moves and upgrades, else what it is called. Empty for what is no gear. */
    static Optional<String> key(Optional<String> print, SkyblockItem words) {
        if (print.isPresent()) return print;
        return GearFacts.kind(words).isEmpty() ? Optional.empty() : Optional.of(CALLED + StorageStock.fingerprint(words.id() + "|" + words.name()));
    }

    static Optional<String> key(SkyblockItem item) {
        return key(item.uuid().filter(id -> !id.isBlank()).map(StorageStock::fingerprint), item);
    }

    /** An item with its own id is one, also when an older page still remembers it. */
    static void add(Map<String, Integer> all, String key, int count) {
        if (key.startsWith(CALLED)) all.merge(key, Math.max(1, count), Integer::sum);
        else all.put(key, 1);
    }

    static String worn(String id) { return WORN + StorageStock.fingerprint(id); }

    Age age(Optional<String> key, String id) {
        var entry = key.map(items::get).orElse(null);
        if (entry == null) return Age.NEW;
        var worn = items.get(worn(id));
        long used = Math.max(entry.used, worn == null ? 0 : worn.used);
        return new Age(played - Math.max(entry.first, used), used == 0 ? Optional.empty() : Optional.of(played - used));
    }

    /** Counts a day of playing. True on a new one. */
    boolean day(long today) {
        if (today == last) return false;
        last = today;
        played++;
        items.entrySet().removeIf(e -> played - e.getValue().seen > (e.getKey().startsWith(WORN) ? CleanRules.RECENT : GONE));
        version++;
        tracker.setLabel(DAYS, played + "=" + last);
        save();
        return true;
    }

    /**
     * Notes what the player has. After a {@linkplain #day day} was counted.
     *
     * @param present how many there are by {@link #key}
     * @param whole whether that is everything known, so that fewer copies are fewer
     */
    void see(Map<String, Integer> present, boolean whole) {
        boolean changed = false;
        for (var each : present.entrySet()) {
            var old = items.get(each.getKey());
            int count = each.getValue();
            // Copies nobody can tell apart are as old as the newest of them.
            boolean fresh = old == null || count > old.count && old.count > 0;
            var next = new Entry(fresh ? played : old.first, old == null ? 0 : old.used, played, fresh || whole || old.count == 0 ? count : old.count);
            if (next.equals(old)) continue;
            items.put(each.getKey(), next);
            changed = true;
        }
        if (changed) save();
    }

    /** Notes what is in use now. Saves at most once a day for each item. */
    void use(Set<String> keys) {
        boolean changed = false;
        for (String key : keys) {
            var old = items.get(key);
            if (old != null && old.used == played) continue;
            items.put(key, new Entry(old == null ? played : old.first, played, played, old == null ? 0 : old.count));
            changed = true;
        }
        if (changed) save();
    }

    private void save() {
        version++;
        if (items.size() > MOST) {
            // Those not seen for longest, then the ones known for the shortest time: they lose least.
            var order = Comparator.comparingLong((Map.Entry<String, Entry> e) -> e.getValue().seen).thenComparing(e -> -e.getValue().first);
            List.copyOf(items.entrySet()).stream().sorted(order).limit(items.size() - MOST).map(Map.Entry::getKey).toList().forEach(items::remove);
        }
        tracker.setLabel(ITEMS, items.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue().first + "," + e.getValue().used + ","
                + e.getValue().seen + "," + e.getValue().count).collect(Collectors.joining(";")));
        if (tracker.label(OLD).isPresent()) tracker.removeLabel(OLD);
    }
}
